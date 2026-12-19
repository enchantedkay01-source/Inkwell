package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportedFile(
    val file: File,
    val format: ExportFormat,
    val contentUri: android.net.Uri
)

object ExportEngine {

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun sanitizeFileName(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\-_]+"), "_")
            .trim('_')
            .take(48)
            .ifEmpty { "inkwell_novel" }

    suspend fun exportToCache(
        context: Context,
        novel: Novel,
        chapters: List<Chapter>,
        authorName: String,
        format: ExportFormat,
        includeCover: Boolean,
        includeSynopsis: Boolean
    ): Result<ExportedFile> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "${sanitizeFileName(novel.title)}.${format.extension}"
            val outFile = File(exportDir, fileName)
            FileOutputStream(outFile).use { fos ->
                writeFormat(novel, chapters, authorName, format, includeCover, includeSynopsis, fos)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            ExportedFile(outFile, format, uri)
        }
    }

    suspend fun writeToOutputStream(
        novel: Novel,
        chapters: List<Chapter>,
        authorName: String,
        format: ExportFormat,
        includeCover: Boolean,
        includeSynopsis: Boolean,
        outputStream: OutputStream
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            writeFormat(novel, chapters, authorName, format, includeCover, includeSynopsis, outputStream)
        }
    }

    private fun writeFormat(
        novel: Novel,
        chapters: List<Chapter>,
        authorName: String,
        format: ExportFormat,
        includeCover: Boolean,
        includeSynopsis: Boolean,
        outputStream: OutputStream
    ) {
        when (format) {
            ExportFormat.EPUB -> writeEpub(novel, chapters, authorName, includeCover, includeSynopsis, outputStream)
            ExportFormat.PDF -> writePdf(novel, chapters, authorName, includeCover, includeSynopsis, outputStream)
            ExportFormat.DOCX -> writeDocx(novel, chapters, authorName, includeSynopsis, outputStream)
        }
    }

    private fun writeEpub(
        novel: Novel,
        chapters: List<Chapter>,
        authorName: String,
        includeCover: Boolean,
        includeSynopsis: Boolean,
        outputStream: OutputStream
    ) {
        val bookUid = "urn:uuid:${UUID.randomUUID()}"
        val modified = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
        val coverBytes = if (includeCover) {
            novel.coverLocalPath?.let { path ->
                val f = File(path)
                if (f.exists()) f.readBytes() else null
            }
        } else null

        ZipOutputStream(outputStream).use { zip ->
            // 1. mimetype MUST be first and stored uncompressed per EPUB spec
            val mimeBytes = "application/epub+zip".toByteArray(StandardCharsets.US_ASCII)
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                crc = CRC32().apply { update(mimeBytes) }.value
            }
            zip.putNextEntry(mimeEntry)
            zip.write(mimeBytes)
            zip.closeEntry()

            fun putText(entryPath: String, content: String) {
                zip.putNextEntry(ZipEntry(entryPath))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }

            // 2. container.xml
            putText(
                "META-INF/container.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>"""
            )

            // 3. CSS
            putText(
                "OEBPS/style.css",
                """body { font-family: Georgia, serif; line-height: 1.65; margin: 1.2em; color: #1f1b16; }
h1, h2 { font-family: Georgia, serif; text-align: center; margin-top: 1.8em; margin-bottom: 1em; }
p { text-indent: 1.4em; margin: 0 0 0.6em 0; }
p.first { text-indent: 0; }
.title-page { text-align: center; margin-top: 25%; }
.cover-img { max-width: 100%; height: auto; display: block; margin: 0 auto; }"""
            )

            // 4. Optional Cover Image
            if (coverBytes != null) {
                zip.putNextEntry(ZipEntry("OEBPS/cover.jpg"))
                zip.write(coverBytes)
                zip.closeEntry()
            }

            val manifestItems = StringBuilder()
            val spineItems = StringBuilder()
            val navItems = StringBuilder()
            val ncxPoints = StringBuilder()
            var playOrder = 1

            manifestItems.append("""<item id="style" href="style.css" media-type="text/css"/>""").append("\n")
            manifestItems.append("""<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""").append("\n")
            manifestItems.append("""<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>""").append("\n")

            if (coverBytes != null) {
                manifestItems.append("""<item id="cover-img" href="cover.jpg" media-type="image/jpeg" properties="cover-image"/>""").append("\n")
                manifestItems.append("""<item id="cover-page" href="cover.xhtml" media-type="application/xhtml+xml"/>""").append("\n")
                spineItems.append("""<itemref idref="cover-page"/>""").append("\n")
                putText(
                    "OEBPS/cover.xhtml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Cover</title><link rel="stylesheet" href="style.css"/></head>
<body><img class="cover-img" src="cover.jpg" alt="${escapeXml(novel.title)}"/></body></html>"""
                )
            }

            // Title page
            manifestItems.append("""<item id="title" href="title.xhtml" media-type="application/xhtml+xml"/>""").append("\n")
            spineItems.append("""<itemref idref="title"/>""").append("\n")
            val synopsisHtml = if (includeSynopsis && novel.synopsis.isNotBlank()) {
                "<p class=\"first\" style=\"margin-top:2em;font-style:italic;\">${escapeXml(novel.synopsis)}</p>"
            } else ""
            putText(
                "OEBPS/title.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>${escapeXml(novel.title)}</title><link rel="stylesheet" href="style.css"/></head>
<body><div class="title-page"><h1>${escapeXml(novel.title)}</h1><p class="first">${escapeXml(authorName)}</p><p class="first">${escapeXml(novel.genre)}</p>$synopsisHtml</div></body></html>"""
            )

            // Chapters
            chapters.forEachIndexed { index, ch ->
                val chId = "ch${index + 1}"
                val fileName = "$chId.xhtml"
                manifestItems.append("""<item id="$chId" href="$fileName" media-type="application/xhtml+xml"/>""").append("\n")
                spineItems.append("""<itemref idref="$chId"/>""").append("\n")
                navItems.append("""<li><a href="$fileName">${escapeXml(ch.title)}</a></li>""").append("\n")
                ncxPoints.append(
                    """<navPoint id="np-${playOrder}" playOrder="${playOrder}"><navLabel><text>${escapeXml(ch.title)}</text></navLabel><content src="$fileName"/></navPoint>"""
                ).append("\n")
                playOrder++

                val paragraphs = ch.content.split(Regex("\\n\\s*\\n|\\n"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                val bodyHtml = if (paragraphs.isEmpty()) {
                    "<p class=\"first\"><em>(${escapeXml(ch.summary.ifBlank { "Draft in progress" })})</em></p>"
                } else {
                    paragraphs.mapIndexed { pIdx, p ->
                        val cls = if (pIdx == 0) " class=\"first\"" else ""
                        "<p$cls>${escapeXml(p)}</p>"
                    }.joinToString("\n")
                }

                putText(
                    "OEBPS/$fileName",
                    """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>${escapeXml(ch.title)}</title><link rel="stylesheet" href="style.css"/></head>
<body><h2>${escapeXml(ch.title)}</h2>
$bodyHtml
</body></html>"""
                )
            }

            // nav.xhtml
            putText(
                "OEBPS/nav.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head><title>Table of Contents</title></head>
<body><nav epub:type="toc"><h1>Contents</h1><ol>$navItems</ol></nav></body></html>"""
            )

            // toc.ncx
            putText(
                "OEBPS/toc.ncx",
                """<?xml version="1.0" encoding="UTF-8"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
  <head><meta name="dtb:uid" content="$bookUid"/></head>
  <docTitle><text>${escapeXml(novel.title)}</text></docTitle>
  <navMap>$ncxPoints</navMap>
</ncx>"""
            )

            // content.opf
            putText(
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="uid">$bookUid</dc:identifier>
    <dc:title>${escapeXml(novel.title)}</dc:title>
    <dc:creator>${escapeXml(authorName)}</dc:creator>
    <dc:language>en</dc:language>
    <meta property="dcterms:modified">$modified</meta>
  </metadata>
  <manifest>$manifestItems</manifest>
  <spine toc="ncx">$spineItems</spine>
</package>"""
            )
        }
    }

    private fun writePdf(
        novel: Novel,
        chapters: List<Chapter>,
        authorName: String,
        includeCover: Boolean,
        includeSynopsis: Boolean,
        outputStream: OutputStream
    ) {
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val marginX = 56f
        val marginTop = 64f
        val marginBottom = 60f
        val contentWidth = (pageWidth - marginX * 2).toInt()

        val pdf = PdfDocument()
        var pageNum = 1

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 20, 16)
            textSize = 26f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 88, 72)
            textSize = 13f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 20, 16)
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 30, 26)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 114, 106)
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        // Cover / Title Page
        val coverInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum++).create()
        val coverPage = pdf.startPage(coverInfo)
        val cCanvas = coverPage.canvas
        cCanvas.drawColor(Color.WHITE)

        val coverBitmap: Bitmap? = if (includeCover) {
            novel.coverLocalPath?.let { path ->
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            }
        } else null

        if (coverBitmap != null) {
            val targetH = 380
            val targetW = (targetH * (coverBitmap.width.toFloat() / coverBitmap.height.coerceAtLeast(1))).toInt()
                .coerceAtMost((pageWidth - 120))
            val left = (pageWidth - targetW) / 2
            val destRect = Rect(left, 110, left + targetW, 110 + targetH)
            cCanvas.drawBitmap(coverBitmap, null, destRect, null)
            coverBitmap.recycle()
            cCanvas.drawText(novel.title.take(40), pageWidth / 2f, 545f, titlePaint)
            cCanvas.drawText("by $authorName", pageWidth / 2f, 578f, subtitlePaint)
            if (novel.genre.isNotBlank()) {
                cCanvas.drawText(novel.genre, pageWidth / 2f, 604f, subtitlePaint)
            }
        } else {
            cCanvas.drawText(novel.title.take(40), pageWidth / 2f, 320f, titlePaint)
            cCanvas.drawText("by $authorName", pageWidth / 2f, 360f, subtitlePaint)
            if (novel.genre.isNotBlank()) {
                cCanvas.drawText(novel.genre, pageWidth / 2f, 390f, subtitlePaint)
            }
        }
        if (includeSynopsis && novel.synopsis.isNotBlank()) {
            val synLayout = StaticLayout.Builder.obtain(novel.synopsis.take(600), 0, novel.synopsis.take(600).length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(3f, 1.25f)
                .build()
            cCanvas.save()
            cCanvas.translate(marginX, 650f)
            synLayout.draw(cCanvas)
            cCanvas.restore()
        }
        pdf.finishPage(coverPage)

        // Chapters
        chapters.forEach { ch ->
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum++).create()
            var page = pdf.startPage(pageInfo)
            var canvas = page.canvas
            var cursorY = marginTop

            val chTitle = ch.title.ifBlank { "Untitled Chapter" }
            val hLayout = StaticLayout.Builder.obtain(chTitle, 0, chTitle.length, headingPaint, contentWidth)
                .setLineSpacing(2f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(marginX, cursorY)
            hLayout.draw(canvas)
            canvas.restore()
            cursorY += hLayout.height + 24f

            val paragraphs = ch.content.split(Regex("\\n\\s*\\n|\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf(ch.summary.ifBlank { "(Draft in progress)" }) }

            paragraphs.forEach { para ->
                val layout = StaticLayout.Builder.obtain(para, 0, para.length, bodyPaint, contentWidth)
                    .setLineSpacing(3.5f, 1.32f)
                    .build()
                if (cursorY + layout.height > pageHeight - marginBottom && cursorY > marginTop + 20f) {
                    canvas.drawText("${pageNum - 1}", pageWidth / 2f, pageHeight - 28f, footerPaint)
                    pdf.finishPage(page)
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum++).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    cursorY = marginTop
                }
                canvas.save()
                canvas.translate(marginX, cursorY)
                layout.draw(canvas)
                canvas.restore()
                cursorY += layout.height + 12f
            }

            canvas.drawText("${pageNum - 1}", pageWidth / 2f, pageHeight - 28f, footerPaint)
            pdf.finishPage(page)
        }

        val buffer = ByteArrayOutputStream()
        pdf.writeTo(buffer)
        pdf.close()
        outputStream.write(buffer.toByteArray())
    }

    private fun writeDocx(
        novel: Novel,
        chapters: List<Chapter>,
        authorName: String,
        includeSynopsis: Boolean,
        outputStream: OutputStream
    ) {
        fun paragraphXml(text: String, styleId: String? = null, spaceAfter: Int = 160): String {
            val pStyle = if (styleId != null) "<w:pStyle w:val=\"$styleId\"/>" else ""
            return """<w:p><w:pPr>$pStyle<w:spacing w:after="$spaceAfter" w:line="320" w:lineRule="auto"/></w:pPr><w:r><w:t xml:space="preserve">${escapeXml(text)}</w:t></w:r></w:p>"""
        }

        val bodyXml = StringBuilder()
        bodyXml.append(paragraphXml(novel.title, "Title", 120))
        bodyXml.append(paragraphXml("by $authorName", "Subtitle", 240))
        if (novel.genre.isNotBlank()) bodyXml.append(paragraphXml(novel.genre, null, 240))
        if (includeSynopsis && novel.synopsis.isNotBlank()) {
            bodyXml.append(paragraphXml("Synopsis", "Heading1", 120))
            bodyXml.append(paragraphXml(novel.synopsis, null, 320))
        }

        chapters.forEachIndexed { idx, ch ->
            if (idx > 0 || includeSynopsis) {
                bodyXml.append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
            }
            bodyXml.append(paragraphXml(ch.title, "Heading1", 180))
            val paragraphs = ch.content.split(Regex("\\n\\s*\\n|\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (paragraphs.isEmpty()) {
                bodyXml.append(paragraphXml(ch.summary.ifBlank { "(Draft in progress)" }))
            } else {
                paragraphs.forEach { bodyXml.append(paragraphXml(it)) }
            }
        }

        ZipOutputStream(outputStream).use { zip ->
            fun putText(name: String, xml: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }

            putText(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""
            )

            putText(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
            )

            putText(
                "word/_rels/document.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            putText(
                "word/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:b/><w:sz w:val="52"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Subtitle"><w:name w:val="Subtitle"/><w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:i/><w:sz w:val="26"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:b/><w:sz w:val="36"/></w:rPr></w:style>
</w:styles>"""
            )

            putText(
                "word/document.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $bodyXml
    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr>
  </w:body>
</w:document>"""
            )
        }
    }
}
