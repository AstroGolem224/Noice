package de.noice.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.SpeechLanguage
import de.noice.app.ui.NoiceBackdrop
import de.noice.app.ui.SearchUiState
import de.noice.app.ui.glass
import de.noice.app.ui.search.SearchScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    snackbarHostState: SnackbarHostState,
    section: HomeSection,
    onSectionChange: (HomeSection) -> Unit,
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    searchState: SearchUiState,
    onSearch: (String) -> Unit,
    selectedLanguage: SpeechLanguage,
    onLanguageChange: (SpeechLanguage) -> Unit,
    onCapture: (EntryKind) -> Unit,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    onBackupExport: () -> Unit,
    onBackupImport: () -> Unit,
    onOpenSettings: () -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
) {
    NoiceBackdrop(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.glass(0.84f),
                    ),
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.home_tagline),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onBackupExport) {
                        Icon(
                            Icons.Default.Upload,
                            contentDescription = stringResource(R.string.cd_backup_export),
                        )
                    }
                    IconButton(onClick = onBackupImport) {
                        Icon(
                            Icons.Default.SettingsBackupRestore,
                            contentDescription = stringResource(R.string.backup_restore_title),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                    IconButton(onClick = { onCapture(EntryKind.DREAM) }) {
                        Icon(
                            Icons.Default.Bedtime,
                            contentDescription = stringResource(R.string.cd_record_dream),
                        )
                    }
                    LanguageSelector(selectedLanguage, onLanguageChange)
                },
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.glass(0.92f),
                    tonalElevation = 4.dp,
                ) {
                    HomeSection.entries.forEach { item ->
                        NavigationBarItem(
                            selected = section == item,
                            onClick = { onSectionChange(item) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.labelRes)) },
                        )
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { onCapture(EntryKind.INBOX) },
                    icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                    text = { Text(stringResource(R.string.action_record)) },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(6.dp),
                )
            },
        ) { padding ->
            AnimatedContent(
                targetState = section,
                label = "home-section",
                modifier = Modifier.padding(padding),
            ) { target ->
                when (target) {
                HomeSection.INBOX -> EntryList(
                    title = stringResource(R.string.inbox_title),
                    subtitle = stringResource(R.string.inbox_subtitle),
                    entries = entries.filter { it.kind == EntryKind.INBOX },
                    marks = marks,
                    emptyText = stringResource(R.string.inbox_empty),
                    onSetKind = onSetKind,
                    onToggleDone = onToggleDone,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onExport = onExport,
                    expandedDateSections = expandedDateSections,
                    onToggleDateSection = onToggleDateSection,
                )
                HomeSection.COLLECTION -> CollectionScreen(
                    entries = entries.filter {
                        it.kind == EntryKind.NOTE || it.kind == EntryKind.TASK
                    },
                    marks = marks,
                    onSetKind = onSetKind,
                    onToggleDone = onToggleDone,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onExport = onExport,
                    expandedDateSections = expandedDateSections,
                    onToggleDateSection = onToggleDateSection,
                )
                HomeSection.DREAMS -> EntryList(
                    title = stringResource(R.string.dreams_title),
                    subtitle = stringResource(R.string.dreams_subtitle),
                    entries = entries.filter { it.kind == EntryKind.DREAM },
                    marks = marks,
                    emptyText = stringResource(R.string.dreams_empty),
                    onSetKind = onSetKind,
                    onToggleDone = onToggleDone,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onExport = onExport,
                    expandedDateSections = expandedDateSections,
                    onToggleDateSection = onToggleDateSection,
                )
                HomeSection.SEARCH -> SearchScreen(
                    entries = entries,
                    marks = marks,
                    searchState = searchState,
                    onSearch = onSearch,
                    onSetKind = onSetKind,
                    onToggleDone = onToggleDone,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onExport = onExport,
                    expandedDateSections = expandedDateSections,
                    onToggleDateSection = onToggleDateSection,
                )
                }
            }
        }
    }
}
