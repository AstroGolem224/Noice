package de.noice.app.ui.home

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector
import de.noice.app.R

internal enum class HomeSection(@StringRes val labelRes: Int, val icon: ImageVector) {
    INBOX(R.string.kind_inbox, Icons.Default.Inbox),
    COLLECTION(R.string.nav_collection, Icons.Default.Note),
    DREAMS(R.string.nav_dreams, Icons.Default.Bedtime),
    SEARCH(R.string.nav_search, Icons.Default.Search),
    ARCHIVE(R.string.entry_archived_badge, Icons.Default.Archive),
}
