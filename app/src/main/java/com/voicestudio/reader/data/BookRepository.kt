package com.voicestudio.reader.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.voicestudio.reader.model.Book
import com.voicestudio.reader.model.Chapter
import com.voicestudio.reader.model.LibraryBookSummary
import com.voicestudio.reader.model.Paragraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

class BookRepository(private val context: Context) {

    private val libraryDir = File(context.filesDir, "library").apply { mkdirs() }
    private val indexFile = File(libraryDir, "index.json")

    @Volatile
    private var pdfBoxReady = false

    suspend fun loadBundledBook(): Book = withContext(Dispatchers.IO) {
        val raw = context.assets.open("book.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        parseBookJson(JSONObject(raw), defaultFormat = "DAHİLİ")
    }

    suspend fun listLibrary(): List<LibraryBookSummary> = withContext(Dispatchers.IO) {
        val items = mutableListOf<LibraryBookSummary>()
        runCatching {
            val bundled = loadBundledBook()
            val totalWords = bundled.chapters.sumOf { it.wordCount }
            items += LibraryBookSummary(
                id = bundled.id,
                title = bundled.title,
                author = bundled.author,
                format = "DAHİLİ",
                chapterCount = bundled.chapters.size,
                wordCount = totalWords,
                isBundled = true
            )
        }
        items.addAll(readLibraryIndex().filter { it.id != "dark-matter" })
        items
    }

    suspend fun loadBookById(bookId: String): Result<Book> = withContext(Dispatchers.IO) {
        runCatching {
            if (bookId == "dark-matter") {
                return@runCatching loadBundledBook()
            }
            val file = File(libraryDir, "$bookId.json")
            if (!file.exists()) {
                return@runCatching loadBundledBook()
            }
            parseBookJson(JSONObject(file.readText(Charsets.UTF_8)))
        }
    }

    suspend fun importBook(uri: Uri): Result<Book> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "İçe Aktarılan Kitap"
            val lower = displayName.lowercase(Locale.ROOT)
            val book = when {
                lower.endsWith(".epub") -> importEpub(uri, displayName)
                lower.endsWith(".pdf") -> importPdf(uri, displayName)
                else -> importTxt(uri, displayName)
            }
            saveBookToLibrary(book)
            book
        }
    }

    suspend fun importPastedText(title: String, rawText: String): Result<Book> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleaned = rawText.trim()
                require(cleaned.isNotEmpty()) { "Lütfen okunacak bir metin yapıştırın." }
                val bookTitle = title.trim().ifEmpty { "Yapıştırılan Metin" }
                val bookId = slugId(bookTitle)
                val chapters = chunkRawTextIntoChapters(cleaned, bookId)
                val book = Book(
                    id = bookId,
                    title = bookTitle,
                    author = "Özel Metin",
                    language = "tr",
                    format = "METİN",
                    chapters = chapters
                )
                saveBookToLibrary(book)
                book
            }
        }

    suspend fun deleteImportedBook(bookId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (bookId == "dark-matter") return@runCatching
            File(libraryDir, "$bookId.json").delete()
            val remaining = readLibraryIndex().filterNot { it.id == bookId }
            writeLibraryIndex(remaining)
        }
    }

    private fun importTxt(uri: Uri, displayName: String): Book {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: throw IllegalStateException("Metin dosyası açılamadı.")
        require(text.isNotBlank()) { "Seçilen dosya boş." }

        val title = displayName.substringBeforeLast('.').replace('_', ' ').trim()
            .ifEmpty { "Metin Kitabı" }
        val bookId = slugId(title)
        val chapters = chunkRawTextIntoChapters(text, bookId)
        return Book(
            id = bookId,
            title = title,
            author = "TXT Kitabı",
            language = "auto",
            format = "TXT",
            chapters = chapters
        )
    }

    private fun importPdf(uri: Uri, displayName: String): Book {
        if (!pdfBoxReady) {
            PDFBoxResourceLoader.init(context.applicationContext)
            pdfBoxReady = true
        }
        val title = displayName.substringBeforeLast('.').replace('_', ' ').trim()
            .ifEmpty { "PDF Kitabı" }
        val bookId = slugId(title)

        val extracted = context.contentResolver.openInputStream(uri)?.use { stream ->
            PDDocument.load(stream).use { doc ->
                val stripper = PDFTextStripper().apply { sortByPosition = true }
                stripper.getText(doc)
            }
        } ?: throw IllegalStateException("PDF dosyası okunamadı.")

        val cleaned = extracted.replace("\r\n", "\n").trim()
        require(cleaned.isNotEmpty()) {
            "Bu PDF seçilebilir metin içermiyor (taranmış görüntü PDF olabilir)."
        }

        val chapters = chunkRawTextIntoChapters(cleaned, bookId)
        return Book(
            id = bookId,
            title = title,
            author = "PDF Kitabı",
            language = "auto",
            format = "PDF",
            chapters = chapters
        )
    }

    private fun importEpub(uri: Uri, displayName: String): Book {
        val entries = mutableMapOf<String, ByteArray>()
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory && entry.size < 15_000_000L) {
                        val bos = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        while (true) {
                            val r = zis.read(buf)
                            if (r <= 0) break
                            bos.write(buf, 0, r)
                        }
                        entries[entry.name] = bos.toByteArray()
                    }
                    zis.closeEntry()
                }
            }
        } ?: throw IllegalStateException("EPUB dosyası okunamadı.")

        val containerXml = entries["META-INF/container.xml"]?.toString(Charsets.UTF_8).orEmpty()
        val opfPath = Regex("full-path\\s*=\\s*\"([^\"]+)\"")
            .find(containerXml)?.groupValues?.getOrNull(1)
        val opfBytes = opfPath?.let { entries[it] }
        val opfDir = opfPath?.substringBeforeLast('/', "").orEmpty()

        var title = displayName.substringBeforeLast('.').replace('_', ' ').trim()
            .ifEmpty { "EPUB Kitabı" }
        var author = "EPUB Kitabı"
        val orderedHtmlPaths = mutableListOf<String>()

        if (opfBytes != null) {
            val opfXml = opfBytes.toString(Charsets.UTF_8)
            Regex("<dc:title[^>]*>(.*?)</dc:title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(opfXml)?.groupValues?.getOrNull(1)?.let {
                    val clean = stripHtml(it).trim()
                    if (clean.isNotEmpty()) title = clean
                }
            Regex("<dc:creator[^>]*>(.*?)</dc:creator>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(opfXml)?.groupValues?.getOrNull(1)?.let {
                    val clean = stripHtml(it).trim()
                    if (clean.isNotEmpty()) author = clean
                }

            val manifest = mutableMapOf<String, String>()
            Regex("<item\\s+([^>]+)>", RegexOption.IGNORE_CASE).findAll(opfXml).forEach { m ->
                val attrs = m.groupValues[1]
                val id = Regex("id\\s*=\\s*\"([^\"]+)\"").find(attrs)?.groupValues?.getOrNull(1)
                val href = Regex("href\\s*=\\s*\"([^\"]+)\"").find(attrs)?.groupValues?.getOrNull(1)
                if (id != null && href != null) {
                    val full = if (opfDir.isNotEmpty()) "$opfDir/$href" else href
                    manifest[id] = full.substringBefore('#')
                }
            }
            Regex("<itemref\\s+([^>]+)>", RegexOption.IGNORE_CASE).findAll(opfXml).forEach { m ->
                val idref = Regex("idref\\s*=\\s*\"([^\"]+)\"").find(m.groupValues[1])?.groupValues?.getOrNull(1)
                val path = idref?.let { manifest[it] }
                if (path != null && entries.containsKey(path)) {
                    orderedHtmlPaths += path
                }
            }
        }

        if (orderedHtmlPaths.isEmpty()) {
            orderedHtmlPaths += entries.keys
                .filter {
                    val l = it.lowercase(Locale.ROOT)
                    l.endsWith(".xhtml") || l.endsWith(".html") || l.endsWith(".htm")
                }
                .sorted()
        }

        val bookId = slugId(title)
        val chapters = mutableListOf<Chapter>()
        var chIdx = 0
        for (path in orderedHtmlPaths) {
            val html = entries[path]?.toString(Charsets.UTF_8) ?: continue
            val (chTitle, paragraphs) = parseHtmlChapter(html, chIdx)
            if (paragraphs.isEmpty()) continue
            val words = paragraphs.sumOf { it.text.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
            if (words < 8) continue
            chapters += Chapter(
                id = "${bookId}_ch${String.format(Locale.US, "%02d", chIdx + 1)}",
                index = chIdx,
                title = chTitle ?: "Bölüm ${chIdx + 1}",
                wordCount = words,
                paragraphs = paragraphs
            )
            chIdx++
        }

        require(chapters.isNotEmpty()) { "EPUB içinde okunabilir bölüm bulunamadı." }

        return Book(
            id = bookId,
            title = title,
            author = author,
            language = "auto",
            format = "EPUB",
            chapters = chapters
        )
    }

    private fun parseHtmlChapter(rawHtml: String, chapterIndex: Int): Pair<String?, List<Paragraph>> {
        val noScripts = rawHtml.replace(
            Regex("(?is)<(script|style|head).*?</\\1>"), " "
        ).replace(Regex("(?i)<br\\s*/?>"), "\n")

        val headingTitle = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>")
            .find(noScripts)?.groupValues?.getOrNull(1)
            ?.let { stripHtml(it).trim() }
            ?.takeIf { it.isNotEmpty() && it.length < 90 }

        val blocks = Regex("(?is)<(p|div|h1|h2|h3|blockquote|li)[^>]*>(.*?)</\\1>")
            .findAll(noScripts)
            .map { match ->
                val tag = match.groupValues[1].lowercase(Locale.ROOT)
                val clean = stripHtml(match.groupValues[2]).replace(Regex("\\s+"), " ").trim()
                tag to clean
            }
            .filter { (_, text) -> text.isNotEmpty() }
            .toList()

        val paragraphs = mutableListOf<Paragraph>()
        val sourceList = if (blocks.isNotEmpty()) blocks else {
            stripHtml(noScripts).split(Regex("\\n{2,}"))
                .map { "p" to it.replace(Regex("\\s+"), " ").trim() }
                .filter { it.second.isNotEmpty() }
        }

        sourceList.forEachIndexed { idx, (tag, text) ->
            if (text == "***" || text == "* * *" || text == "---") {
                paragraphs += Paragraph(
                    id = "ch${chapterIndex + 1}_p${String.format(Locale.US, "%03d", idx)}",
                    text = text,
                    isBreak = true
                )
            } else {
                val isHeading = tag == "h1" || tag == "h2" || tag == "h3"
                paragraphs += Paragraph(
                    id = "ch${chapterIndex + 1}_p${String.format(Locale.US, "%03d", idx)}",
                    text = text,
                    isHeading = isHeading
                )
            }
        }

        return headingTitle to paragraphs
    }

    private fun chunkRawTextIntoChapters(rawText: String, bookId: String): List<Chapter> {
        val lines = rawText.replace("\r\n", "\n")
            .split(Regex("\\n{2,}"))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter {
                it.isNotEmpty() &&
                    !Regex("^(?:page\\s*)?\\d{1,4}(?:\\s*/\\s*\\d{1,4})?$", RegexOption.IGNORE_CASE)
                        .matches(it)
            }

        val normalized = if (lines.isEmpty()) listOf(rawText.trim()) else lines
        val expanded = mutableListOf<String>()
        for (block in normalized) {
            if (block.length <= 700) {
                expanded += block
            } else {
                val sentences = block.split(Regex("(?<=[.?!…])\\s+"))
                val buf = StringBuilder()
                for (s in sentences) {
                    if (buf.length + s.length > 520 && buf.isNotEmpty()) {
                        expanded += buf.toString().trim()
                        buf.setLength(0)
                    }
                    if (buf.isNotEmpty()) buf.append(' ')
                    buf.append(s)
                }
                if (buf.isNotEmpty()) expanded += buf.toString().trim()
            }
        }

        val chunkSize = 40
        val chunks = expanded.chunked(chunkSize)
        return chunks.mapIndexed { chIdx, paras ->
            val pList = paras.mapIndexed { pIdx, text ->
                val isBreak = text == "***" || text == "* * *" || text == "---"
                val isHeading = !isBreak && pIdx == 0 && text.length < 75 &&
                    (text.startsWith("Chapter ", true) || text.startsWith("Bölüm ", true) || !text.endsWith('.'))
                Paragraph(
                    id = "${bookId}_ch${String.format(Locale.US, "%02d", chIdx + 1)}_p${String.format(Locale.US, "%03d", pIdx)}",
                    text = text,
                    isHeading = isHeading,
                    isBreak = isBreak
                )
            }
            val words = pList.sumOf { it.text.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
            val title = pList.firstOrNull { it.isHeading }?.text
                ?: if (chunks.size == 1) "Tam Metin" else "Bölüm ${chIdx + 1}"
            Chapter(
                id = "${bookId}_ch${String.format(Locale.US, "%02d", chIdx + 1)}",
                index = chIdx,
                title = title.take(64),
                wordCount = words,
                paragraphs = pList
            )
        }
    }

    private fun stripHtml(html: String): String =
        html.replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&rsquo;", "’")
            .replace("&lsquo;", "‘")
            .replace("&rdquo;", "”")
            .replace("&ldquo;", "“")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")

    private fun saveBookToLibrary(book: Book) {
        val json = serializeBook(book)
        File(libraryDir, "${book.id}.json").writeText(json.toString(), Charsets.UTF_8)

        val totalWords = book.chapters.sumOf { it.wordCount }
        val summary = LibraryBookSummary(
            id = book.id,
            title = book.title,
            author = book.author,
            format = book.format,
            chapterCount = book.chapters.size,
            wordCount = totalWords,
            isBundled = false
        )
        val updated = readLibraryIndex().filterNot { it.id == book.id } + summary
        writeLibraryIndex(updated)
    }

    private fun parseBookJson(obj: JSONObject, defaultFormat: String = "JSON"): Book {
        val chArr = obj.optJSONArray("chapters") ?: JSONArray()
        val chapters = mutableListOf<Chapter>()
        for (i in 0 until chArr.length()) {
            val ch = chArr.optJSONObject(i) ?: continue
            val pArr = ch.optJSONArray("paragraphs") ?: JSONArray()
            val paras = mutableListOf<Paragraph>()
            for (j in 0 until pArr.length()) {
                val p = pArr.optJSONObject(j) ?: continue
                paras += Paragraph(
                    id = p.optString("id", "ch${i + 1}_p$j"),
                    text = p.optString("text"),
                    isHeading = p.optBoolean("isHeading", false),
                    isBreak = p.optBoolean("isBreak", false)
                )
            }
            val words = ch.optInt("wordCount").takeIf { it > 0 }
                ?: paras.sumOf { it.text.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
            chapters += Chapter(
                id = ch.optString("id", "ch${i + 1}"),
                index = ch.optInt("index", i),
                title = ch.optString("title", "Bölüm ${i + 1}"),
                wordCount = words,
                paragraphs = paras
            )
        }
        return Book(
            id = obj.optString("id", "book"),
            title = obj.optString("title", "Adsız Kitap"),
            author = obj.optString("author", "Bilinmeyen Yazar"),
            language = obj.optString("language", "en"),
            format = obj.optString("format", defaultFormat),
            defaultVoiceId = obj.optString("defaultVoiceId", "Sulafat"),
            defaultVoiceName = obj.optString("defaultVoiceName", "Sulafat"),
            chapters = chapters
        )
    }

    private fun serializeBook(book: Book): JSONObject {
        val chArr = JSONArray()
        for (ch in book.chapters) {
            val pArr = JSONArray()
            for (p in ch.paragraphs) {
                pArr.put(
                    JSONObject()
                        .put("id", p.id)
                        .put("text", p.text)
                        .put("isHeading", p.isHeading)
                        .put("isBreak", p.isBreak)
                )
            }
            chArr.put(
                JSONObject()
                    .put("id", ch.id)
                    .put("index", ch.index)
                    .put("title", ch.title)
                    .put("wordCount", ch.wordCount)
                    .put("paragraphs", pArr)
            )
        }
        return JSONObject()
            .put("id", book.id)
            .put("title", book.title)
            .put("author", book.author)
            .put("language", book.language)
            .put("format", book.format)
            .put("defaultVoiceId", book.defaultVoiceId)
            .put("defaultVoiceName", book.defaultVoiceName)
            .put("chapters", chArr)
    }

    private fun readLibraryIndex(): List<LibraryBookSummary> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        LibraryBookSummary(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            author = o.optString("author"),
                            format = o.optString("format", "KITAP"),
                            chapterCount = o.optInt("chapterCount", 0),
                            wordCount = o.optInt("wordCount", 0),
                            isBundled = o.optBoolean("isBundled", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeLibraryIndex(items: List<LibraryBookSummary>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("author", item.author)
                    .put("format", item.format)
                    .put("chapterCount", item.chapterCount)
                    .put("wordCount", item.wordCount)
                    .put("isBundled", item.isBundled)
            )
        }
        indexFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private fun slugId(title: String): String {
        val slug = title.lowercase(Locale.ROOT)
            .replace('ç', 'c').replace('ğ', 'g').replace('ı', 'i')
            .replace('ö', 'o').replace('ş', 's').replace('ü', 'u')
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(40)
            .ifEmpty { "kitap" }
        return "$slug-${System.currentTimeMillis() % 10000}"
    }
}
