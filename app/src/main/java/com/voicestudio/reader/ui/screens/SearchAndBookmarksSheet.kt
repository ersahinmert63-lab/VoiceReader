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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicestudio.reader.model.Bookmark
import com.voicestudio.reader.model.SearchResultItem
import com.voicestudio.reader.ui.components.VoiceReaderEasing
import com.voicestudio.reader.ui.components.pressBounce
import com.voicestudio.reader.ui.theme.LocalReaderPalette
import java.util.Locale

private val BookmarkGold = Color(0xFFF5B73B)

@Composable
fun SearchAndBookmarksSheet(
    bookTitle: String,
    bookmarks: List<Bookmark>,
    onSearch: (String) -> List<SearchResultItem>,
    onJumpToSearchResult: (SearchResultItem) -> Unit,
    onJumpToBookmark: (Bookmark) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Arama, 1 = Yer İmleri
    var query by rememberSaveable { mutableStateOf("") }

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
                .heightIn(max = 620.dp)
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
                        text = "Arama & Yer İmleri",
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

            // 2-tab selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfacePill)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TabPillButton(
                    label = "Arama",
                    selected = selectedTab == 0,
                    accent = palette.accent,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                TabPillButton(
                    label = "Yer İmleri (${bookmarks.size})",
                    selected = selectedTab == 1,
                    accent = BookmarkGold,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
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
                if (tab == 0) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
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
                                            .clickable { query = "" }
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
                            query.trim().length < 2 -> {
                                EmptySheetNotice(
                                    icon = Icons.Rounded.Search,
                                    iconTint = palette.textMuted,
                                    title = "Kitapta hızlı arama",
                                    subtitle = "En az 2 karakter yazarak tüm bölümlerde arama yapabilirsiniz."
                                )
                            }
                            searchResults.isEmpty() -> {
                                EmptySheetNotice(
                                    icon = Icons.Rounded.Search,
                                    iconTint = palette.textMuted,
                                    title = "Sonuç bulunamadı",
                                    subtitle = "\"${query.trim()}\" için eşleşme yok."
                                )
                            }
                            else -> {
                                Text(
                                    text = if (searchResults.size >= 80) {
                                        "İlk 80 sonuç gösteriliyor"
                                    } else {
                                        "${searchResults.size} sonuç bulundu"
                                    },
                                    color = palette.textMuted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 390.dp),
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
                                                .clickable(rowI, null) {
                                                    onJumpToSearchResult(item)
                                                    onClose()
                                                }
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
                } else {
                    if (bookmarks.isEmpty()) {
                        EmptySheetNotice(
                            icon = Icons.Rounded.Bookmark,
                            iconTint = BookmarkGold,
                            title = "Henüz yer imi yok",
                            subtitle = "Paragrafa uzun basarak yer imi ekleyebilirsiniz"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 440.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(
                                items = bookmarks,
                                key = { it.id },
                                contentType = { "bookmark" }
                            ) { bm ->
                                val rowI = remember { MutableInteractionSource() }
                                val delI = remember { MutableInteractionSource() }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressBounce(rowI, 0.96f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.surfacePill)
                                        .border(1.dp, BookmarkGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                        .clickable(rowI, null) {
                                            onJumpToBookmark(bm)
                                            onClose()
                                        }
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
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .pressBounce(delI, 0.86f)
                                            .clip(CircleShape)
                                            .clickable(delI, null) { onDeleteBookmark(bm.id) }
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Yer imini sil",
                                            tint = palette.danger,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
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
            .padding(vertical = 9.dp, horizontal = 8.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 12.5.sp,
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
