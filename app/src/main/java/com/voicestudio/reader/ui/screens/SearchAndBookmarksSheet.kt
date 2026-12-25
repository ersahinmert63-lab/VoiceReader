package com.voicestudio.reader.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.voicestudio.reader.model.Bookmark
import com.voicestudio.reader.model.ReadingStats
import com.voicestudio.reader.model.SearchResultItem
import com.voicestudio.reader.ui.components.VoiceReaderEasing
import com.voicestudio.reader.ui.components.pressBounce
import com.voicestudio.reader.ui.theme.LocalReaderPalette
import java.util.Locale

private val BookmarkGold = Color(0xFFF5B73B)

@Composable
fun SearchAndBookmarksSheet(
    bookTitle: String,
    chapterTitle: String,
    bookmarks: List<Bookmark>,
    readingStats: ReadingStats,
    remainingChapterMinutes: Int,
    remainingBookMinutes: Int,
    recapText: String?,
    isLoadingRecap: Boolean,
    recapError: String?,
    onSearch: (String) -> List<SearchResultItem>,
    onJumpToSearchResult: (SearchResultItem) -> Unit,
    onJumpToBookmark: (Bookmark) -> Unit,
    onUpdateBookmarkNote: (String, String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onExportNotesMarkdown: () -> Unit,
    onShareNotesMarkdown: () -> Unit,
    onRequestRecap: (Boolean) -> Unit,
    onSetDailyGoalMinutes: (Int) -> Unit,
    onEnterFocusMode: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Arama, 1 = Yer İmleri, 2 = Özet & İstatistik
    var query by rememberSaveable { mutableStateOf("") }
    var editingBookmark by remember { mutableStateOf<Bookmark?>(null) }

    val searchResults = remember(query, bookTitle) {
        onSearch(query)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, palette.borderStrong),
        shadowElevation = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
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

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Arama, Notlar & Özet",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = bookTitle,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Kapat",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 3-tab selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfacePill)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                TabPillButton(
                    label = "Arama",
                    selected = selectedTab == 0,
                    accent = palette.accent,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                TabPillButton(
                    label = "Notlar (${bookmarks.size})",
                    selected = selectedTab == 1,
                    accent = BookmarkGold,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
                TabPillButton(
                    label = "Özet & İstatistik",
                    selected = selectedTab == 2,
                    accent = palette.accentSecondary,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.weight(1.25f)
                )
            }

            Spacer(Modifier.height(12.dp))

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(190, easing = VoiceReaderEasing))
                        .togetherWith(fadeOut(tween(140)))
                },
                label = "searchBookmarksTab"
            ) { tab ->
                when (tab) {
                    0 -> SearchTabContent(
                        query = query,
                        onQueryChange = { query = it },
                        searchResults = searchResults,
                        onJump = {
                            onJumpToSearchResult(it)
                            onClose()
                        }
                    )

                    1 -> BookmarksTabContent(
                        bookmarks = bookmarks,
                        onJump = {
                            onJumpToBookmark(it)
                            onClose()
                        },
                        onEditNote = { editingBookmark = it },
                        onDelete = onDeleteBookmark,
                        onShare = onShareNotesMarkdown,
                        onExport = onExportNotesMarkdown
                    )

                    else -> RecapAndStatsTabContent(
                        chapterTitle = chapterTitle,
                        readingStats = readingStats,
                        remainingChapterMinutes = remainingChapterMinutes,
                        remainingBookMinutes = remainingBookMinutes,
                        recapText = recapText,
                        isLoadingRecap = isLoadingRecap,
                        recapError = recapError,
                        onRequestRecap = onRequestRecap,
                        onSetDailyGoalMinutes = onSetDailyGoalMinutes,
                        onEnterFocusMode = {
                            onEnterFocusMode()
                            onClose()
                        }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    editingBookmark?.let { target ->
        BookmarkNoteDialog(
            bookmark = target,
            onDismiss = { editingBookmark = null },
            onSave = { newNote ->
                onUpdateBookmarkNote(target.id, newNote)
                editingBookmark = null
            }
        )
    }
}

@Composable
private fun SearchTabContent(
    query: String,
    onQueryChange: (String) -> Unit,
    searchResults: List<SearchResultItem>,
    onJump: (SearchResultItem) -> Unit
) {
    val palette = LocalReaderPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Kitap içinde kelime veya cümle ara…", fontSize = 12.5.sp) },
            leadingIcon = {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Temizle",
                        tint = palette.textMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onQueryChange("") }
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.borderStrong,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                cursorColor = palette.accent
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        when {
            query.trim().length < 2 -> EmptySheetNotice(
                icon = Icons.Rounded.Search,
                iconTint = palette.textMuted,
                title = "Kitapta hızlı arama",
                subtitle = "En az 2 karakter yazarak tüm bölümlerde arama yapabilirsiniz."
            )
            searchResults.isEmpty() -> EmptySheetNotice(
                icon = Icons.Rounded.Search,
                iconTint = palette.textMuted,
                title = "Sonuç bulunamadı",
                subtitle = "\"${query.trim()}\" için eşleşme yok."
            )
            else -> {
                Text(
                    text = if (searchResults.size >= 80) "İlk 80 sonuç gösteriliyor" else "${searchResults.size} sonuç bulundu",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 410.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(
                        items = searchResults,
                        key = { idx, r -> "${r.chapterIndex}_${r.paragraphIndex}_$idx" },
                        contentType = { _, _ -> "search_result" }
                    ) { _, item ->
                        val rowI = remember { MutableInteractionSource() }
                        val highlighted = remember(item.snippet, query, palette.accent) {
                            buildHighlightedSnippet(item.snippet, query, palette.accent, palette.textPrimary)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressBounce(rowI, 0.96f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surfacePill)
                                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                .clickable(rowI, null) { onJump(item) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "${item.chapterIndex + 1}. ${item.chapterTitle} · P${item.paragraphIndex + 1}",
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = highlighted,
                                color = palette.textPrimary,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarksTabContent(
    bookmarks: List<Bookmark>,
    onJump: (Bookmark) -> Unit,
    onEditNote: (Bookmark) -> Unit,
    onDelete: (String) -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit
) {
    val palette = LocalReaderPalette.current
    if (bookmarks.isEmpty()) {
        EmptySheetNotice(
            icon = Icons.Rounded.Bookmark,
            iconTint = BookmarkGold,
            title = "Henüz yer imi yok",
            subtitle = "Paragrafa uzun basarak yer imi ve kişisel not ekleyebilirsiniz"
        )
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 390.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(
                items = bookmarks,
                key = { it.id },
                contentType = { "bookmark" }
            ) { bm ->
                val rowI = remember { MutableInteractionSource() }
                val noteI = remember { MutableInteractionSource() }
                val delI = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressBounce(rowI, 0.96f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfacePill)
                        .border(1.dp, BookmarkGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .clickable(rowI, null) { onJump(bm) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BookmarkGold.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = BookmarkGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${bm.chapterIndex + 1}. ${bm.chapterTitle} · P${bm.paragraphIndex + 1}",
                            color = BookmarkGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = bm.excerpt,
                            color = palette.textPrimary,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (bm.note.isNotBlank()) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = "Not: ${bm.note}",
                                color = palette.textSecondary,
                                fontSize = 11.5.sp,
                                fontStyle = FontStyle.Italic,
                                lineHeight = 16.sp
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .pressBounce(noteI, 0.86f)
                                .clip(CircleShape)
                                .clickable(noteI, null) { onEditNote(bm) }
                        ) {
                            Icon(
                                Icons.Rounded.EditNote,
                                contentDescription = "Not düzenle",
                                tint = BookmarkGold,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .pressBounce(delI, 0.86f)
                                .clip(CircleShape)
                                .clickable(delI, null) { onDelete(bm.id) }
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Yer imini sil",
                                tint = palette.danger,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        // Opposite-corner footer buttons (Sol: Paylaş, Sağ: Markdown Kaydet)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val shareI = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .pressBounce(shareI, 0.92f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfacePill)
                    .border(1.dp, palette.borderStrong, RoundedCornerShape(12.dp))
                    .clickable(shareI, null, onClick = onShare)
                    .padding(horizontal = 13.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Paylaş", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            val expI = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .pressBounce(expI, 0.92f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BookmarkGold)
                    .clickable(expI, null, onClick = onExport)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = Color(0xFF10131C), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Markdown Kaydet", color = Color(0xFF10131C), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RecapAndStatsTabContent(
    chapterTitle: String,
    readingStats: ReadingStats,
    remainingChapterMinutes: Int,
    remainingBookMinutes: Int,
    recapText: String?,
    isLoadingRecap: Boolean,
    recapError: String?,
    onRequestRecap: (Boolean) -> Unit,
    onSetDailyGoalMinutes: (Int) -> Unit,
    onEnterFocusMode: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val todayMin = readingStats.todayListeningSec / 60
    val totalMin = readingStats.totalListeningSec / 60
    val goalMin = readingStats.dailyGoalMinutes.coerceAtLeast(5)
    val goalProgress = (readingStats.todayListeningSec.toFloat() / (goalMin * 60f)).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // AI Recap card ("Nerede Kaldım?")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surfacePill)
                .border(1.dp, palette.accentSecondary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.accentSecondary, modifier = Modifier.size(17.dp))
                    Text("Nerede Kaldım?", color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
                Text("gemini-helium", color = palette.textMuted, fontSize = 10.sp)
            }
            Text(
                text = "Aktif bölüm: $chapterTitle (spoiler olmadan 3 madde)",
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            when {
                isLoadingRecap -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.accentSecondary)
                        Text("Özet hazırlanıyor…", color = palette.textSecondary, fontSize = 12.sp)
                    }
                }
                !recapError.isNullOrBlank() -> {
                    Text(recapError, color = palette.danger, fontSize = 12.sp)
                }
                !recapText.isNullOrBlank() -> {
                    Text(
                        text = recapText,
                        color = palette.textPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp
                    )
                }
                else -> {
                    Text(
                        text = "Kaldığınız yeri hızlıca hatırlamak için tek dokunuşla özet çıkarabilirsiniz.",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            val recapI = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.End)
                    .pressBounce(recapI, 0.92f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(palette.accentSecondary.copy(alpha = 0.2f))
                    .border(1.dp, palette.accentSecondary.copy(alpha = 0.6f), RoundedCornerShape(11.dp))
                    .clickable(recapI, null) {
                        if (!isLoadingRecap) onRequestRecap(!recapText.isNullOrBlank())
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.accentSecondary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (recapText.isNullOrBlank()) "Özeti Oluştur" else "Özeti Yenile",
                    color = palette.accentSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Stats & Daily Goal card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surfacePill)
                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Okuma İstatistikleri", color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(BookmarkGold.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = BookmarkGold, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "${readingStats.streakDays} gün seri",
                        color = BookmarkGold,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bugün: $todayMin / $goalMin dk", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("%${(goalProgress * 100f).toInt()}", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(
                progress = { goalProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = palette.accent,
                trackColor = palette.borderStrong
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(10, 20, 30, 45).forEach { target ->
                    val selected = goalMin == target
                    val gSrc = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .pressBounce(gSrc, 0.92f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) palette.accentSoft else palette.elevated)
                            .border(1.dp, if (selected) palette.accent else palette.borderStrong, RoundedCornerShape(10.dp))
                            .clickable(gSrc, null) { onSetDailyGoalMinutes(target) }
                            .padding(vertical = 7.dp)
                    ) {
                        Text(
                            text = "$target dk",
                            color = if (selected) palette.accent else palette.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatChip("Toplam Dinleme", "$totalMin dk", palette.textPrimary)
                StatChip("Bu Bölüm", "~$remainingChapterMinutes dk", palette.accent)
                StatChip("Kalan Kitap", formatHoursMin(remainingBookMinutes), palette.accentSecondary)
            }
        }

        // Quick Focus Mode button
        val focusI = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .pressBounce(focusI, 0.95f)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.accentSoft)
                .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .clickable(focusI, null, onClick = onEnterFocusMode)
                .padding(vertical = 12.dp)
        ) {
            Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text("Odak Modu (Dikkatsiz Okuma)", color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun StatChip(label: String, value: String, valueColor: Color) {
    val palette = LocalReaderPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = valueColor, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        Text(label, color = palette.textMuted, fontSize = 10.sp)
    }
}

private fun formatHoursMin(totalMinutes: Int): String {
    if (totalMinutes < 60) return "~$totalMinutes dk"
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (m == 0) "~$h sa" else "~${h}s ${m}d"
}

@Composable
private fun BookmarkNoteDialog(
    bookmark: Bookmark,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val palette = LocalReaderPalette.current
    var noteDraft by rememberSaveable(bookmark.id) { mutableStateOf(bookmark.note) }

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
                Text("Kişisel Not", color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = bookmark.excerpt,
                    color = palette.textMuted,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text("Bu paragraf hakkında düşünceniz…", fontSize = 12.sp) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BookmarkGold,
                        unfocusedBorderColor = palette.borderStrong,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = BookmarkGold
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
                            .background(BookmarkGold)
                            .clickable(okI, null) { onSave(noteDraft) }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text("Kaydet", color = Color(0xFF10131C), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPillButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val iSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
        label = "tabBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) accent else palette.textSecondary,
        label = "tabText"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressBounce(iSource, 0.94f)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .clickable(iSource, null, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptySheetNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String
) {
    val palette = LocalReaderPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint.copy(alpha = 0.75f),
            modifier = Modifier.size(34.dp)
        )
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            color = palette.textMuted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun buildHighlightedSnippet(
    snippet: String,
    rawQuery: String,
    accent: Color,
    textPrimary: Color
) = buildAnnotatedString {
    append(snippet)
    val trLocale = Locale("tr", "TR")
    val q = rawQuery.trim().lowercase(trLocale)
    if (q.length < 2) return@buildAnnotatedString
    val lowered = snippet.lowercase(trLocale)
    var startIndex = 0
    while (startIndex < lowered.length) {
        val found = lowered.indexOf(q, startIndex)
        if (found < 0) break
        val end = (found + q.length).coerceAtMost(snippet.length)
        addStyle(
            style = SpanStyle(
                background = accent.copy(alpha = 0.28f),
                color = textPrimary,
                fontWeight = FontWeight.Bold
            ),
            start = found,
            end = end
        )
        startIndex = end
    }
}
