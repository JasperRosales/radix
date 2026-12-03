package com.radix.service

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import java.awt.Color
import java.io.File

/** A tiny flowing-text PDF writer with the app's own fonts embedded. */
class PdfWriter : AutoCloseable {
    private val doc = PDDocument()
    private val regular = font("fonts/SchibstedGrotesk-400.ttf")
    private val bold = font("fonts/SchibstedGrotesk-700.ttf")
    private val serif = font("fonts/SourceSerif4-700.ttf")
    private val pageSize = PDRectangle.A4
    private val margin = 54f
    private val width = pageSize.width - margin * 2
    private var stream: PDPageContentStream? = null
    private var y = 0f
    private var pageNo = 0
    private val encodable = HashMap<Char, Boolean>()

    val ink = Color(0x13, 0x23, 0x3A)
    val muted = Color(0x55, 0x65, 0x7A)
    val teal = Color(0x1E, 0x6F, 0x68)

    init { newPage() }

    private fun font(path: String): PDFont = PDType0Font.load(doc, javaClass.classLoader.getResourceAsStream(path) ?: error("Missing $path"))

    private fun newPage() {
        stream?.close()
        val page = PDPage(pageSize)
        doc.addPage(page)
        stream = PDPageContentStream(doc, page)
        pageNo++
        y = pageSize.height - margin
        text("Radix", margin, 28f, regular, 8f, muted)
        text("Page $pageNo", pageSize.width - margin - 30f, 28f, regular, 8f, muted)
    }

    private fun ensure(height: Float) { if (y - height < margin) newPage() }

    /** Replaces characters the embedded fonts can't draw. */
    private fun clean(s: String, font: PDFont): String = s.replace("→", "->").replace("—", "-").replace("≥", ">=").map { c ->
        if (encodable.getOrPut(c) { runCatching { font.encode(c.toString()); true }.getOrDefault(false) }) c else '?'
    }.joinToString("")

    private fun text(s: String, x: Float, yPos: Float, font: PDFont, size: Float, color: Color) {
        stream!!.apply {
            beginText(); setFont(font, size); setNonStrokingColor(color); newLineAtOffset(x, yPos); showText(clean(s, font)); endText()
        }
    }

    private fun widthOf(s: String, font: PDFont, size: Float) = font.getStringWidth(clean(s, font)) / 1000f * size

    private fun wrap(s: String, font: PDFont, size: Float, max: Float): List<String> = s.split("\n").flatMap { para ->
        val lines = mutableListOf<String>()
        var line = ""
        para.split(" ").forEach { word ->
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (widthOf(candidate, font, size) <= max || line.isEmpty()) line = candidate else { lines += line; line = word }
        }
        lines += line
        lines
    }

    fun title(s: String) = block(s, serif, 22f, ink, after = 6f)
    fun heading(s: String) { space(10f); block(s, serif, 14f, ink, after = 4f); rule() }
    fun paragraph(s: String, color: Color = ink, size: Float = 10f) = block(s, regular, size, color, after = 4f)
    fun strong(s: String, color: Color = ink, size: Float = 10.5f) = block(s, bold, size, color, after = 2f)
    fun small(s: String) = block(s, regular, 8.5f, muted, after = 3f)

    private fun block(s: String, font: PDFont, size: Float, color: Color, indent: Float = 0f, after: Float = 0f) {
        val lead = size * 1.35f
        wrap(s, font, size, width - indent).forEach { line ->
            ensure(lead)
            y -= lead
            text(line, margin + indent, y, font, size, color)
        }
        y -= after
    }

    /** A status label in colour followed by wrapped text. */
    fun item(label: String, labelColor: Color, s: String, detail: String? = null) {
        val labelWidth = 96f
        val lead = 10f * 1.35f
        ensure(lead)
        y -= lead
        text(label, margin, y, bold, 8.5f, labelColor)
        val lines = wrap(s, regular, 10f, width - labelWidth)
        lines.forEachIndexed { i, line ->
            if (i > 0) { ensure(lead); y -= lead }
            text(line, margin + labelWidth, y, regular, 10f, ink)
        }
        detail?.let { d -> wrap(d, regular, 8.5f, width - labelWidth).forEach { ensure(12f); y -= 12f; text(it, margin + labelWidth, y, regular, 8.5f, muted) } }
        y -= 3f
    }

    /** Simple table; [widths] are fractions of the text width. */
    fun table(headers: List<String>, rows: List<List<String>>, widths: List<Float>) {
        fun row(cells: List<String>, font: PDFont, color: Color) {
            val wrapped = cells.mapIndexed { i, c -> wrap(c, font, 9f, width * widths[i] - 6f) }
            val height = wrapped.maxOf { it.size } * 12f + 4f
            ensure(height)
            var x = margin
            wrapped.forEachIndexed { i, lines ->
                lines.forEachIndexed { li, l -> text(l, x, y - 11f - li * 12f, font, 9f, color) }
                x += width * widths[i]
            }
            y -= height
        }
        row(headers, bold, muted)
        rule()
        rows.forEach { row(it, regular, ink) }
    }

    fun rule() {
        ensure(6f)
        y -= 3f
        stream!!.apply { setStrokingColor(Color(0xCB, 0xD7, 0xD1)); setLineWidth(0.6f); moveTo(margin, y); lineTo(margin + width, y); stroke() }
        y -= 3f
    }

    fun space(h: Float) { y -= h }

    fun save(file: File): File {
        stream?.close(); stream = null
        file.parentFile?.mkdirs()
        doc.save(file)
        return file
    }

    override fun close() { stream?.close(); doc.close() }
}
