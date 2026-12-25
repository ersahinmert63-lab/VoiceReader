package com.voicestudio.reader.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.voicestudio.reader.model.Chapter
import com.voicestudio.reader.model.LibraryBookSummary
import com.voicestudio.reader.ui.components.pressBounce
import com.voicestudio.reader.ui.theme.LocalReaderPalette

@Composable
fun LibrarySheet(
    books: List<LibraryBookSummary>,
    activeBookId: String,
    bookProgressMap: Map<String, Float> = emptyMap(),
    isImporting: Boolean,
    onSelectBook: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onAddBookFile: () -> Unit,
    onImportPastedText: (String, String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    var showPasteDialog by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, palette.borderStrong),
        shadowElevation = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.borderStrong)
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Kütüphane",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${books.size} kitap · EPUB, PDF ve TXT desteklenir",
                        color = palette.textMuted,
                        fontSize = 11.5.sp
                    )
                }
                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .pressBounce(closeInteraction, 0.88f)
                        .clip(CircleShape)
                        .background(palette.surfacePill)
                        .border(1.dp, palette.borderStrong, CircleShape)
                        .clickable(closeInteraction, null, onClick = onClose)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(
                    items = books,
                    key = { it.id },
                    contentType = { "book" }
                ) { item ->
                    val isActive = item.id == activeBookId
                    val rowInteraction = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressBounce(rowInteraction, 0.96f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isActive) palette.accentSoft else palette.surfacePill)
                            .border(
                                1.dp,
                                if (isActive) palette.accent else palette.border,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable(rowInteraction, null) {
                                onSelectBook(item.id)
                                onClose()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isActive) palette.accent.copy(alpha = 0.22f) else palette.elevated)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = if (isActive) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        val progress = (bookProgressMap[item.id] ?: 0f).coerceIn(0f, 1f)
                        val percent = (progress * 100f).toInt()
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.title,
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (percent > 0) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "%$percent",
                                        color = if (isActive) palette.accent else palette.textSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "${item.author} · ${item.format} · ${item.chapterCount} bölüm",
                                color = palette.textMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = if (isActive) palette.accent else palette.textSecondary.copy(alpha = 0.7f),
                                trackColor = palette.borderStrong
                            )
                        }
                        if (!item.isBundled) {
                            val delInteraction = remember { MutableInteractionSource() }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .pressBounce(delInteraction, 0.86f)
                                    .clip(CircleShape)
                                    .clickable(delInteraction, null) { onDeleteBook(item.id) }
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Kitabı sil",
                                    tint = palette.danger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isImporting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Kitap içe aktarılıyor…", color = palette.textSecondary, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Opposite-corner footer buttons (Sol alt: Metin Yapıştır, Sağ alt: Kitap Ekle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pasteInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .pressBounce(pasteInteraction, 0.92f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfacePill)
                        .border(1.dp, palette.borderStrong, RoundedCornerShape(14.dp))
                        .clickable(pasteInteraction, null) { showPasteDialog = true }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Metin Yapıştır", color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }

                val addInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .pressBounce(addInteraction, 0.92f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accent)
                        .clickable(addInteraction, null, onClick = onAddBookFile)
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.accentOnAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Kitap Ekle", color = palette.accentOnAccent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    if (showPasteDialog) {
        PasteTextDialog(
            onDismiss = { showPasteDialog = false },
            onConfirm = { title, text ->
                showPasteDialog = false
                onImportPastedText(title, text)
                onClose()
            }
        )
    }
}

@Composable
private fun PasteTextDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val palette = LocalReaderPalette.current
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.elevated,
            border = BorderStroke(1.dp, palette.borderStrong),
            modifier = Modifier.imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Metin Yapıştır",
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Başlık (isteğe bağlı)", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderStrong,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Okunacak metin", fontSize = 12.sp) },
                    placeholder = { Text("Herhangi bir makale, özet veya paragrafı buraya yapıştırın…", fontSize = 12.sp) },
                    minLines = 5,
                    maxLines = 9,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderStrong,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val cancelI = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressBounce(cancelI, 0.92f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfacePill)
                            .clickable(cancelI, null, onClick = onDismiss)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text("Vazgeç", color = palette.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    val okI = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressBounce(okI, 0.92f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent)
                            .clickable(okI, null) {
                                if (body.isNotBlank()) onConfirm(title, body)
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text("Ekle ve Oku", color = palette.accentOnAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ChaptersSheet(
    chapters: List<Chapter>,
    activeChapterIndex: Int,
    onSelectChapter: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, palette.borderStrong),
        shadowElevation = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.borderStrong)
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bölümler (${chapters.size})",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                val closeI = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .pressBounce(closeI, 0.88f)
                        .clip(CircleShape)
                        .background(palette.surfacePill)
                        .border(1.dp, palette.borderStrong, CircleShape)
                        .clickable(closeI, null, onClick = onClose)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                items(
                    items = chapters,
                    key = { it.id },
                    contentType = { "chapter" }
                ) { ch ->
                    val isActive = ch.index == activeChapterIndex
                    val rowI = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressBounce(rowI, 0.96f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isActive) palette.accentSoft else palette.surfacePill)
                            .border(
                                1.dp,
                                if (isActive) palette.accent else palette.border,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(rowI, null) {
                                onSelectChapter(ch.index)
                                onClose()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "${ch.index + 1}",
                            color = if (isActive) palette.accent else palette.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ch.title,
                                color = palette.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${ch.paragraphs.size} paragraf · ${ch.wordCount} kelime",
                                color = palette.textMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
