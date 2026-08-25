package de.noice.app.ai

/**
 * Deterministic, offline exports for derived AI artifacts. Source relationships
 * remain structured metadata and are not exposed as internal database IDs.
 */
object AiMarkdownExporter {
    fun suggestions(result: ContextSuggestionResult): String = buildString {
        append("# ")
        appendLine(result.title)
        appendLine()
        appendLine(
            "_Lokale KI-Vorschläge aus Notizkontext und allgemeinem Modellwissen; " +
                "bitte prüfen. Die Quellnotiz bleibt unverändert._",
        )
        result.suggestions.forEach { suggestion ->
            appendLine()
            append("## ")
            appendLine(suggestion.title)
            append("- **")
            append(
                when (suggestion.type) {
                    ContextSuggestionType.QUESTION -> "Rückfrage"
                    ContextSuggestionType.CHECKLIST -> "Checkliste"
                    ContextSuggestionType.NEXT_STEP -> "Nächster Schritt"
                },
            )
            append(":** ")
            appendLine(suggestion.text)
        }
    }.trimEnd()

    fun brainstorm(graph: BrainstormGraph): String = buildString {
        append("# ")
        appendLine(graph.title)
        appendLine()
        val nodesById = graph.nodes.associateBy { it.id }
        graph.nodes.forEach { node ->
            append("- **")
            append(node.type.displayName())
            append(":** ")
            append(node.text)
            appendLine(" _(KI-Vorschlag)_")
            graph.edges.filter { it.fromNodeId == node.id }.forEach { edge ->
                append("  - → ")
                append(nodesById[edge.toNodeId]?.text ?: edge.toNodeId)
                append(" [")
                append(edge.type)
                appendLine("]")
            }
        }
    }.trimEnd()

    fun decision(tree: DecisionTree): String = buildString {
        append("# ")
        appendLine(tree.rootQuestion.text)
        appendLine()
        appendLine("_KI-erzeugte Entscheidungsstruktur; keine automatische Entscheidung._")
        appendLine()
        appendLine("## Optionen")
        tree.options.forEach { option ->
            append("- **")
            append(option.text)
            appendLine("**")
            appendStatements("Folgen", option.consequences)
            appendStatements("Risiken", option.risks)
        }
        if (tree.criteria.isNotEmpty()) {
            appendLine()
            appendLine("## Kriterien")
            tree.criteria.forEach {
                append("- ")
                appendLine(it.text)
            }
        }
        if (tree.openAssumptions.isNotEmpty()) {
            appendLine()
            appendLine("## Offene Annahmen")
            tree.openAssumptions.forEach { appendStatement(it) }
        }
    }.trimEnd()

    fun cleanup(proposal: CleanupProposal): String = buildString {
        append("# ")
        appendLine(proposal.suggestedTitle)
        appendLine()
        appendLine("_Separate KI-Essenz; die Quellen bleiben unverändert._")
        appendLine()
        proposal.essence.forEach {
            append("- ")
            appendLine(it.text)
        }
    }.trimEnd()

    private fun StringBuilder.appendStatements(
        label: String,
        statements: List<DecisionStatement>,
    ) {
        if (statements.isEmpty()) return
        append("  - ")
        appendLine(label)
        statements.forEach {
            append("    ")
            appendStatement(it)
        }
    }

    private fun StringBuilder.appendStatement(statement: DecisionStatement) {
        append("- ")
        append(statement.text)
        if (statement.assumption) append(" _(Annahme)_")
        appendLine()
    }

    private fun BrainstormNodeType.displayName(): String = when (this) {
        BrainstormNodeType.QUESTION -> "Frage"
        BrainstormNodeType.SUB_IDEA -> "Teilidee"
        BrainstormNodeType.COUNTERARGUMENT -> "Gegenargument"
        BrainstormNodeType.NEXT_STEP -> "Nächster Schritt"
    }
}
