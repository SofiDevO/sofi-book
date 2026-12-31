package com.sofi.book.feature.bookactions

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookCollection
import com.sofi.book.core.model.BookMetadataUpdate
import com.sofi.book.core.model.Bookmark
import com.sofi.book.core.model.ReadStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookActionsHost(
    viewModel: BookActionsViewModel,
    onRead: (Book) -> Unit = {},
    onOpenDetails: (Book) -> Unit = {},
    onBookChanged: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.changes) {
        if (state.changes > 0) onBookChanged()
    }
    LaunchedEffect(state.message) {
        state.message?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    state.selectedBook?.let { book ->
        ModalBottomSheet(
            onDismissRequest = viewModel::closeMenu,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            if (state.statusPickerOpen) {
                Text(
                    text = stringResource(R.string.actions_set_status),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                ReadStatus.entries.forEach { status ->
                    ActionRow(
                        icon = status.icon(),
                        label = status.label(),
                        onClick = { viewModel.setStatus(status) },
                    )
                }
            } else {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                if (book.readable) {
                    ActionRow(
                        icon = Icons.Filled.MenuBook,
                        label = stringResource(R.string.actions_read),
                        onClick = {
                            viewModel.closeMenu()
                            onRead(book)
                        },
                    )
                }
                ActionRow(
                    icon = Icons.Filled.Info,
                    label = stringResource(R.string.actions_details),
                    onClick = {
                        viewModel.closeMenu()
                        onOpenDetails(book)
                    },
                )
                if (!book.downloaded && book.fileId != null) {
                    ActionRow(
                        icon = Icons.Filled.Download,
                        label = stringResource(R.string.actions_download),
                        enabled = !state.busy,
                        onClick = { viewModel.download(book) },
                    )
                }
                if (book.downloaded) {
                    ActionRow(
                        icon = Icons.Filled.Delete,
                        label = stringResource(R.string.actions_remove_download),
                        enabled = !state.busy,
                        onClick = { viewModel.removeDownload(book) },
                    )
                }
                ActionRow(
                    icon = Icons.Filled.CheckCircle,
                    label = stringResource(R.string.actions_set_status),
                    onClick = viewModel::openStatusPicker,
                )
                ActionRow(
                    icon = Icons.Filled.Folder,
                    label = stringResource(R.string.actions_organize),
                    onClick = { viewModel.openOrganize(book) },
                )
                ActionRow(
                    icon = Icons.Filled.Edit,
                    label = stringResource(R.string.actions_metadata),
                    onClick = { viewModel.openMetadata(book) },
                )
                ActionRow(
                    icon = Icons.Filled.Bookmarks,
                    label = stringResource(R.string.actions_bookmarks),
                    onClick = { viewModel.openBookmarks(book) },
                )
                ActionRow(
                    icon = Icons.Filled.Email,
                    label = stringResource(R.string.actions_send_email),
                    enabled = !state.busy,
                    onClick = { viewModel.sendEmail(book) },
                )
                ActionRow(
                    icon = Icons.Filled.DeleteForever,
                    label = stringResource(R.string.actions_delete_server),
                    onClick = { viewModel.requestDelete(book) },
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    state.organizeBook?.let { book ->
        OrganizeDialog(
            book = book,
            collections = state.collections,
            loading = state.collectionsLoading,
            onDismiss = viewModel::dismissOrganize,
            onAdd = viewModel::addToCollection,
            onCreate = { name, done -> viewModel.createAndAddCollection(name, onResult = done) },
        )
    }

    if (state.metadataBookId != null) {
        MetadataDialog(
            loading = state.metadataLoading,
            draft = state.metadataDraft,
            saving = state.metadataSaving,
            onDismiss = viewModel::dismissMetadata,
            onSave = viewModel::saveMetadata,
        )
    }

    state.bookmarksBookId?.let {
        BookmarksDialog(
            bookmarks = state.bookmarks,
            loading = state.bookmarksLoading,
            onDismiss = viewModel::dismissBookmarks,
            onEdit = viewModel::startEditBookmark,
            onDelete = viewModel::deleteBookmark,
        )
    }

    state.editingBookmark?.let { bookmark ->
        BookmarkEditDialog(
            bookmark = bookmark,
            onDismiss = viewModel::cancelEditBookmark,
            onSave = { title, note -> viewModel.saveBookmark(bookmark.id, title, note) },
        )
    }

    state.confirmDeleteBook?.let { book ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text(stringResource(R.string.delete_server_title)) },
            text = {
                Text(stringResource(R.string.delete_server_message, book.title))
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(stringResource(R.string.actions_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDelete) {
                    Text(stringResource(R.string.actions_cancel))
                }
            },
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ReadStatus.label(): String = stringResource(
    when (this) {
        ReadStatus.UNREAD -> R.string.status_unread
        ReadStatus.WANT_TO_READ -> R.string.status_want_to_read
        ReadStatus.READING -> R.string.status_reading
        ReadStatus.ON_HOLD -> R.string.status_on_hold
        ReadStatus.REREADING -> R.string.status_rereading
        ReadStatus.READ -> R.string.status_read
        ReadStatus.SKIMMED -> R.string.status_skimmed
        ReadStatus.ABANDONED -> R.string.status_abandoned
    },
)

private fun ReadStatus.icon(): ImageVector = when (this) {
    ReadStatus.UNREAD -> Icons.Filled.MenuBook
    ReadStatus.WANT_TO_READ -> Icons.Filled.BookmarkBorder
    ReadStatus.READING -> Icons.Filled.MenuBook
    ReadStatus.ON_HOLD -> Icons.Filled.CheckCircle
    ReadStatus.REREADING -> Icons.Filled.DriveFileRenameOutline
    ReadStatus.READ -> Icons.Filled.CheckCircle
    ReadStatus.SKIMMED -> Icons.Filled.MenuBook
    ReadStatus.ABANDONED -> Icons.Filled.Delete
}

@Composable
private fun OrganizeDialog(
    book: Book,
    collections: List<BookCollection>,
    loading: Boolean,
    onDismiss: () -> Unit,
    onAdd: (Long) -> Unit,
    onCreate: (String, (Boolean) -> Unit) -> Unit,
) {
    var newName by remember(book.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.organize_title)) },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp)) {
                if (loading && collections.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                } else if (collections.isEmpty()) {
                    Text(
                        text = stringResource(R.string.organize_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(collections, key = { it.id }) { collection ->
                            val member = (collection.memberCount ?: 0) > 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !member) { onAdd(collection.id) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = collection.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = collection.bookCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (member) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = stringResource(R.string.organize_member),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.organize_new_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onCreate(newName) { ok ->
                            if (ok) newName = ""
                        }
                    },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.organize_create))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.actions_cancel))
            }
        },
    )
}

@Composable
private fun MetadataDialog(
    loading: Boolean,
    draft: BookMetadataUpdate?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (BookMetadataUpdate) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp).heightIn(max = 600.dp)) {
                Text(
                    text = stringResource(R.string.metadata_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(12.dp))
                when {
                    loading || draft == null -> Box(
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                    else -> MetadataForm(
                        initial = draft,
                        saving = saving,
                        onSave = onSave,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.actions_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataForm(
    initial: BookMetadataUpdate,
    saving: Boolean,
    onSave: (BookMetadataUpdate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var title by remember(initial) { mutableStateOf(initial.title) }
    var subtitle by remember(initial) { mutableStateOf(initial.subtitle.orEmpty()) }
    var authors by remember(initial) { mutableStateOf(initial.authors.joinToString(", ")) }
    var description by remember(initial) { mutableStateOf(initial.description.orEmpty()) }
    var publisher by remember(initial) { mutableStateOf(initial.publisher.orEmpty()) }
    var year by remember(initial) { mutableStateOf(initial.publishedYear?.toString().orEmpty()) }
    var language by remember(initial) { mutableStateOf(initial.language.orEmpty()) }
    var series by remember(initial) { mutableStateOf(initial.seriesName.orEmpty()) }
    var seriesIndex by remember(initial) { mutableStateOf(initial.seriesIndex.orEmpty()) }
    var isbn by remember(initial) { mutableStateOf(initial.isbn.orEmpty()) }
    var pages by remember(initial) { mutableStateOf(initial.pageCount?.toString().orEmpty()) }
    var genres by remember(initial) { mutableStateOf(initial.genres.joinToString(", ")) }
    var tags by remember(initial) { mutableStateOf(initial.tags.joinToString(", ")) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetadataField(stringResource(R.string.metadata_title_label), title) { title = it }
        MetadataField(stringResource(R.string.metadata_subtitle_label), subtitle) { subtitle = it }
        MetadataField(stringResource(R.string.metadata_authors_label), authors) { authors = it }
        MetadataField(
            label = stringResource(R.string.metadata_description_label),
            value = description,
            onValueChange = { description = it },
            singleLine = false,
        )
        MetadataField(stringResource(R.string.metadata_publisher_label), publisher) { publisher = it }
        MetadataField(stringResource(R.string.metadata_year_label), year) { value ->
            year = value.filter { it.isDigit() }.take(4)
        }
        MetadataField(stringResource(R.string.metadata_language_label), language) { language = it }
        MetadataField(stringResource(R.string.metadata_series_label), series) { series = it }
        MetadataField(stringResource(R.string.metadata_series_index_label), seriesIndex) { seriesIndex = it }
        MetadataField(stringResource(R.string.metadata_isbn_label), isbn) { isbn = it }
        MetadataField(stringResource(R.string.metadata_pages_label), pages) { value ->
            pages = value.filter { it.isDigit() }.take(5)
        }
        MetadataField(stringResource(R.string.metadata_genres_label), genres) { genres = it }
        MetadataField(stringResource(R.string.metadata_tags_label), tags) { tags = it }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                onSave(
                    BookMetadataUpdate(
                        title = title.trim(),
                        subtitle = subtitle.trim().ifBlank { null },
                        authors = splitCsv(authors),
                        description = description.trim().ifBlank { null },
                        publisher = publisher.trim().ifBlank { null },
                        publishedYear = year.toIntOrNull(),
                        language = language.trim().ifBlank { null },
                        seriesName = series.trim().ifBlank { null },
                        seriesIndex = seriesIndex.trim().ifBlank { null },
                        isbn = isbn.trim().ifBlank { null },
                        pageCount = pages.toIntOrNull(),
                        genres = splitCsv(genres),
                        tags = splitCsv(tags),
                    ),
                )
            },
            enabled = title.isNotBlank() && !saving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (saving) {
                    stringResource(R.string.actions_save)
                } else {
                    stringResource(R.string.actions_save)
                },
            )
        }
    }
}

private fun splitCsv(raw: String): List<String> =
    raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }

@Composable
private fun MetadataField(
    label: String,
    value: String,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun BookmarksDialog(
    bookmarks: List<Bookmark>,
    loading: Boolean,
    onDismiss: () -> Unit,
    onEdit: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bookmarks_title)) },
        text = {
            when {
                loading && bookmarks.isEmpty() -> Box(
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
                bookmarks.isEmpty() -> Text(
                    text = stringResource(R.string.bookmarks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(bookmarks, key = { it.id }) { bookmark ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bookmark.title.ifBlank { bookmark.cfi.orEmpty() },
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                bookmark.note?.takeIf { it.isNotBlank() }?.let { note ->
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(onClick = { onEdit(bookmark) }) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.actions_edit),
                                )
                            }
                            IconButton(onClick = { onDelete(bookmark) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.actions_delete),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.actions_cancel))
            }
        },
    )
}

@Composable
private fun BookmarkEditDialog(
    bookmark: Bookmark,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
) {
    var title by remember(bookmark.id) { mutableStateOf(bookmark.title) }
    var note by remember(bookmark.id) { mutableStateOf(bookmark.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bookmark_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.bookmark_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.bookmark_note_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title.trim(), note.trim().ifBlank { null }) },
                enabled = title.isNotBlank(),
            ) {
                Text(stringResource(R.string.actions_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.actions_cancel))
            }
        },
    )
}
