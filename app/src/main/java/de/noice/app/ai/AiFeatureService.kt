package de.noice.app.ai

import android.content.Context
import de.noice.app.AppError
import de.noice.app.AppErrorException
import de.noice.app.Limits
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.EntryEntity
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.NoiceDatabase
import de.noice.app.data.NoteChatMessageEntity
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.WorkspaceEntity
import de.noice.app.data.DerivedTextPersistencePolicy
import de.noice.app.data.RoomDerivedTextStore
import de.noice.app.text.TextMarkAnchors
import de.noice.app.search.HybridSearchEngine
import de.noice.app.search.SearchConfig
import de.noice.app.search.SearchDocument
import java.io.Closeable
import java.util.UUID
import androidx.room.withTransaction

data class AiFeatureResult(
    val title: String,
    val content: String,
)

class AiFeatureService(
    context: Context,
    private val database: NoiceDatabase,
) : Closeable {
    private val gemmaEngine = LocalGemmaEngine(context)
    private val core = AiFeatureCore(
        GemmaTextGenerationAdapter(gemmaEngine),
    )
    private val derivedTextStore = RoomDerivedTextStore(database)
    private val cloudAiClient = CloudAiClient()

    suspend fun discussNote(
        entry: EntryEntity,
        question: String,
        cloud: Boolean,
        cloudConfiguration: CloudAiConfiguration,
        cloudApiKey: String,
    ): NoteChatMessageEntity {
        val normalizedQuestion = question.trim()
        requireValid(normalizedQuestion.isNotBlank()) { "Bitte eine Frage eingeben." }
        requireValid(normalizedQuestion.length <= Limits.MAX_CHAT_MESSAGE_CHARS) {
            "Die Frage darf höchstens ${Limits.MAX_CHAT_MESSAGE_CHARS} Zeichen enthalten."
        }
        val history = database.featureDao().noteChatMessages(entry.id)
            .takeLast(Limits.MAX_CHAT_HISTORY_MESSAGES)
            .map { it.asChatTurn() }
        val language = entry.language.asContentLanguage()
        val answer: String
        val backend: String
        val provider: String
        val model: String
        if (cloud) {
            provider = cloudConfiguration.provider.name
            model = cloudConfiguration.model.trim()
            backend = "CLOUD"
            answer = cloudAiClient.answer(
                provider = cloudConfiguration.provider,
                model = model,
                apiKey = cloudApiKey,
                system = NoteChatPrompt.system(entry.title, entry.transcript, language),
                history = history,
                question = normalizedQuestion,
            )
        } else {
            provider = "LOCAL"
            model = "gemma-4-E2B-it"
            backend = "LOCAL"
            answer = gemmaEngine.generate(
                systemInstruction =
                    "You are a proactive note discussion partner. Respect the supplied note " +
                        "boundary, separate source facts from general knowledge, and give a " +
                        "useful direct answer.",
                prompt = NoteChatPrompt.local(
                    noteTitle = entry.title,
                    noteText = entry.transcript,
                    history = history,
                    question = normalizedQuestion,
                    language = language,
                ),
                // Gemma 4 E2B runs CPU-only on the target phone. A concise chat
                // budget finishes reliably inside the interactive timeout.
                maxOutputTokens = 160,
            )
        }
        if (answer.isBlank()) throw AppErrorException(AppError.EmptyAnswer)
        val createdAt = System.currentTimeMillis()
        val userMessage = NoteChatMessageEntity(
            entryId = entry.id,
            role = "user",
            content = normalizedQuestion,
            backend = backend,
            provider = provider,
            model = model,
            createdAt = createdAt,
        )
        val assistantMessage = NoteChatMessageEntity(
            entryId = entry.id,
            role = "assistant",
            content = answer.trim().take(Limits.MAX_CHAT_ANSWER_CHARS),
            backend = backend,
            provider = provider,
            model = model,
            createdAt = createdAt + 1,
        )
        database.withTransaction {
            database.featureDao().insertNoteChatMessage(userMessage)
            database.featureDao().insertNoteChatMessage(assistantMessage)
        }
        return assistantMessage
    }

    suspend fun summarize(entry: EntryEntity): AiFeatureResult {
        val source = entry.asSource()
        val result = core.summarize(listOf(source), entry.language.asContentLanguage())
        val markdown = buildString {
            appendLine("# Zusammenfassung")
            result.bullets.forEach { appendLine("- ${it.text}") }
            if (result.taskSuggestions.isNotEmpty()) {
                appendLine()
                appendLine("## Mögliche Tasks")
                result.taskSuggestions.forEach { appendLine("- ${it.text}") }
            }
        }.trim()
        saveDerived(entry, "SUMMARY", markdown, listOf(source), result.promptVersion)
        return AiFeatureResult("Zusammenfassung", markdown)
    }

    suspend fun suggestions(entry: EntryEntity): AiFeatureResult {
        val source = entry.asSource()
        val result = core.suggestions(listOf(source), entry.language.asContentLanguage())
        val markdown = AiMarkdownExporter.suggestions(result)
        saveDerived(entry, "SUGGESTIONS", markdown, listOf(source), result.promptVersion)
        return AiFeatureResult(result.title, markdown)
    }

    suspend fun brainstorm(entry: EntryEntity): AiFeatureResult {
        val source = entry.asSource()
        val graph = core.brainstorm(listOf(source), entry.language.asContentLanguage())
        val workspaceId = UUID.randomUUID().toString()
        val nodeIds = graph.nodes.associate { it.id to "$workspaceId:${it.id}" }
        database.featureDao().saveWorkspace(
            workspace = WorkspaceEntity(
                id = workspaceId,
                title = graph.title,
                kind = "BRAINSTORM",
                sourceEntryIds = source.id,
            ),
            nodes = graph.nodes.mapIndexed { index, node ->
                IdeaNodeEntity(
                    id = nodeIds.getValue(node.id),
                    workspaceId = workspaceId,
                    type = node.type.name,
                    content = node.text,
                    sourceEntryIds = node.sourceIds.joinToString(DerivedTextPersistencePolicy.SOURCE_SEPARATOR),
                    generated = true,
                    sortOrder = index,
                )
            },
            edges = graph.edges.map { edge ->
                IdeaEdgeEntity(
                    workspaceId = workspaceId,
                    fromNodeId = nodeIds.getValue(edge.fromNodeId),
                    toNodeId = nodeIds.getValue(edge.toNodeId),
                    type = edge.type,
                )
            },
        )
        return AiFeatureResult(graph.title, AiMarkdownExporter.brainstorm(graph))
    }

    suspend fun refineBrainstormNode(
        workspace: WorkspaceEntity,
        selectedNode: IdeaNodeEntity,
    ) {
        requireValid(workspace.kind == "BRAINSTORM") {
            "Nur Gedankenlandkarten können raffiniert werden."
        }
        requireValid(selectedNode.accepted) {
            "Bitte nimm den Knoten zuerst an."
        }
        val sourceIds = workspace.sourceEntryIds
            .split(DerivedTextPersistencePolicy.SOURCE_SEPARATOR)
            .filter(String::isNotBlank)
        requireValid(sourceIds.isNotEmpty()) {
            "Der Workspace enthält keine Quellen."
        }
        val entriesById = sourceIds
            .mapNotNull { database.entryDao().getById(it) }
            .associateBy { it.id }
        val missingSourceIds = sourceIds.filterNot(entriesById::containsKey)
        requireValid(missingSourceIds.isEmpty()) {
            "Mindestens eine Workspace-Quelle ist nicht mehr vorhanden."
        }
        val entries = sourceIds.map(entriesById::getValue)
        val sources = entries.map { it.asSource() }
        val selectedSourceIds = selectedNode.sourceEntryIds
            .split(DerivedTextPersistencePolicy.SOURCE_SEPARATOR)
            .filter(String::isNotBlank)
            .ifEmpty { sourceIds }
        val selected = BrainstormNode(
            id = selectedNode.id,
            type = BrainstormNodeType.valueOf(selectedNode.type),
            text = selectedNode.content,
            sourceIds = selectedSourceIds,
        )
        val expansion = core.refineBrainstormNode(
            selectedNode = selected,
            sources = sources,
            language = entries.first().language.asContentLanguage(),
        )
        val featureDao = database.featureDao()
        val currentWorkspace = featureDao.workspace(workspace.id)
            ?: throw AppErrorException(AppError.ValidationFailed("Workspace wurde nicht gefunden."))
        val currentNodes = featureDao.nodes(workspace.id)
        val currentSelected = currentNodes.firstOrNull { it.id == selectedNode.id }
            ?: throw AppErrorException(
                AppError.ValidationFailed("Der ausgewählte Knoten wurde nicht gefunden."),
            )
        val currentEdges = featureDao.edges(workspace.id)
        val mapped = WorkspaceInteractions.mapBrainstormExpansion(
            workspace = currentWorkspace,
            selectedNode = currentSelected,
            existingNodes = currentNodes,
            existingEdges = currentEdges,
            expansion = expansion,
        )
        featureDao.appendWorkspaceExpansion(
            workspace = currentWorkspace.copy(updatedAt = System.currentTimeMillis()),
            nodes = mapped.nodes,
            edges = mapped.edges,
        )
    }

    suspend fun decision(entry: EntryEntity): AiFeatureResult {
        val source = entry.asSource()
        val tree = core.decisionTree(listOf(source), entry.language.asContentLanguage())
        val workspaceId = UUID.randomUUID().toString()
        val nodes = mutableListOf<IdeaNodeEntity>()
        val edges = mutableListOf<IdeaEdgeEntity>()
        fun addNode(
            localId: String,
            type: String,
            text: String,
            sourceIds: List<String>,
            parentId: String? = null,
            edgeType: String = "CONTAINS",
        ): String {
            val id = "$workspaceId:$localId"
            nodes += IdeaNodeEntity(
                id = id,
                workspaceId = workspaceId,
                type = type,
                content = text,
                sourceEntryIds = sourceIds.joinToString(DerivedTextPersistencePolicy.SOURCE_SEPARATOR),
                generated = true,
                sortOrder = nodes.size,
            )
            if (parentId != null) {
                edges += IdeaEdgeEntity(
                    workspaceId = workspaceId,
                    fromNodeId = parentId,
                    toNodeId = id,
                    type = edgeType,
                )
            }
            return id
        }
        val root = addNode("root", "QUESTION", tree.rootQuestion.text, tree.rootQuestion.sourceIds)
        tree.options.forEachIndexed { optionIndex, option ->
            val optionId = addNode(
                "option-$optionIndex",
                "OPTION",
                option.text,
                option.sourceIds,
                root,
                "OPTION",
            )
            option.consequences.forEachIndexed { itemIndex, statement ->
                addNode(
                    "option-$optionIndex-consequence-$itemIndex",
                    if (statement.assumption) "ASSUMPTION" else "CONSEQUENCE",
                    statement.text,
                    statement.sourceIds,
                    optionId,
                    "CONSEQUENCE",
                )
            }
            option.risks.forEachIndexed { itemIndex, statement ->
                addNode(
                    "option-$optionIndex-risk-$itemIndex",
                    if (statement.assumption) "ASSUMPTION" else "RISK",
                    statement.text,
                    statement.sourceIds,
                    optionId,
                    "RISK",
                )
            }
        }
        tree.criteria.forEachIndexed { index, criterion ->
            addNode(
                "criterion-$index",
                "CRITERION",
                criterion.text,
                criterion.sourceIds,
                root,
                "CRITERION",
            )
        }
        tree.openAssumptions.forEachIndexed { index, assumption ->
            addNode(
                "assumption-$index",
                "ASSUMPTION",
                assumption.text,
                assumption.sourceIds,
                root,
                "ASSUMPTION",
            )
        }
        database.featureDao().saveWorkspace(
            WorkspaceEntity(
                id = workspaceId,
                title = tree.rootQuestion.text,
                kind = "DECISION",
                sourceEntryIds = source.id,
            ),
            nodes,
            edges,
        )
        return AiFeatureResult("Entscheidungsbaum", AiMarkdownExporter.decision(tree))
    }

    suspend fun cleanup(
        selected: EntryEntity,
        candidates: List<EntryEntity>,
        rankedCandidateIds: List<String>? = null,
    ): AiFeatureResult {
        val compatible = candidates.filter {
            it.id != selected.id && it.kind == selected.kind &&
                it.transcript.isNotBlank() && it.archivedAt == null
        }
        val compatibleIds = compatible.mapTo(hashSetOf()) { it.id }
        val semanticRankedIds = rankedCandidateIds
            ?.filter { it in compatibleIds }
            ?.distinct()
            ?.take(Limits.MAX_CLEANUP_ADDITIONAL_SOURCES)
            .orEmpty()
        val rankedIds = semanticRankedIds.takeIf { it.isNotEmpty() }
            ?: HybridSearchEngine.search(
                query = "${selected.title} ${selected.transcript}",
                documents = compatible.asSequence().map {
                    SearchDocument(
                        id = it.id,
                        title = it.title,
                        text = it.transcript,
                        updatedAt = it.updatedAt,
                    )
                },
                config = SearchConfig(
                    resultLimit = Limits.MAX_CLEANUP_ADDITIONAL_SOURCES,
                    candidateLimit = maxOf(Limits.MAX_CLEANUP_ADDITIONAL_SOURCES, 16),
                    documentScanLimit = maxOf(16, compatible.size),
                ),
            ).results.map { it.document.id }
        val byId = compatible.associateBy { it.id }
        val sources = buildList {
            add(selected)
            rankedIds.mapNotNullTo(this) { byId[it] }
        }.map { it.asSource() }
        requireValid(sources.size >= 2) {
            "Zum Verdichten wird mindestens eine weitere Notiz desselben Typs benötigt."
        }
        return createCleanup(selected, sources)
    }

    suspend fun cleanupSelected(
        selected: EntryEntity,
        additionalSources: List<EntryEntity>,
    ): AiFeatureResult {
        requireValid(additionalSources.size in 1..Limits.MAX_CLEANUP_ADDITIONAL_SOURCES) {
            "Wähle eine bis ${Limits.MAX_CLEANUP_ADDITIONAL_SOURCES} weitere Quellen."
        }
        requireValid(additionalSources.map { it.id }.distinct().size == additionalSources.size) {
            "Jede Quelle darf nur einmal gewählt werden."
        }
        requireValid(additionalSources.none { it.id == selected.id }) {
            "Die Ausgangsnotiz ist bereits enthalten."
        }
        requireValid(additionalSources.all { it.transcript.isNotBlank() && it.archivedAt == null }) {
            "Leere oder archivierte Einträge können nicht verdichtet werden."
        }
        return createCleanup(
            selected = selected,
            sources = (listOf(selected) + additionalSources).map { it.asSource() },
        )
    }

    private suspend fun createCleanup(
        selected: EntryEntity,
        sources: List<SourceDocument>,
    ): AiFeatureResult {
        val result = core.cleanup(sources, selected.language.asContentLanguage())
        val markdown = AiMarkdownExporter.cleanup(result)
        saveDerived(selected, "ESSENCE", markdown, sources, result.promptVersion)
        return AiFeatureResult(result.suggestedTitle, markdown)
    }

    private suspend fun saveDerived(
        entry: EntryEntity,
        kind: String,
        content: String,
        sources: List<SourceDocument>,
        promptVersion: String,
    ) {
        derivedTextStore.persist(
            DerivedTextEntity(
                entryId = entry.id,
                kind = kind,
                content = content,
                sourceEntryIds = DerivedTextPersistencePolicy.encodeSourceIds(
                    sources.map { it.id },
                ),
                sourceHash = TextMarkAnchors.sha256(
                    sources.joinToString("\u0000") { "${it.id}\u0000${it.text}" },
                ),
                modelHash = GEMMA_MODEL_SHA256,
                runtimeVersion = "LiteRT-LM 0.14.0",
                promptVersion = promptVersion,
            ),
        )
    }

    private fun EntryEntity.asSource() = SourceDocument(id, transcript)

    private fun SpeechLanguage.asContentLanguage() = when (this) {
        SpeechLanguage.GERMAN -> ContentLanguage.GERMAN
        SpeechLanguage.ENGLISH -> ContentLanguage.ENGLISH
    }

    override fun close() = gemmaEngine.close()

    private companion object {
        const val GEMMA_MODEL_SHA256 =
            "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c"
    }
}

private inline fun requireValid(value: Boolean, lazyMessage: () -> String) {
    if (!value) throw AppErrorException(AppError.ValidationFailed(lazyMessage()))
}
