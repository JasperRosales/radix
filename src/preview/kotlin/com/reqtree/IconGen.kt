package com.reqtree

import androidx.compose.ui.graphics.toArgb
import com.reqtree.ui.components.LogoGeometry
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.Path
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Surface
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/*
 * ./gradlew icons: draws the tree mark (LogoGeometry) with Skia and writes
 * src/main/resources/requirement-tree.png, packaging/requirement-tree.ico (multi-size)
 * and docs/requirement-tree-512.png. No image tools needed.
 */
fun renderIcon(size: Int): ByteArray {
    val surface = Surface.makeRasterN32Premul(size, size)
    val c = surface.canvas
    c.clear(0x00000000)
    val s = size.toFloat()
    c.drawRRect(RRect.makeXYWH(0f, 0f, s, s, s * LogoGeometry.CORNER), Paint().apply { color = LogoGeometry.tile.toArgb(); isAntiAlias = true })
    // Small sizes get thicker strokes so the branches survive downscaling.
    val width = s * LogoGeometry.EDGE_WIDTH * if (size <= 32) 1.6f else 1f
    val stem = Paint().apply {
        color = LogoGeometry.stem.copy(alpha = 0.7f).toArgb(); isAntiAlias = true
        mode = PaintMode.STROKE; strokeWidth = width; strokeCap = PaintStrokeCap.ROUND
    }
    LogoGeometry.edges.forEach { (ci, pi) ->
        val a = LogoGeometry.nodes[ci]; val b = LogoGeometry.nodes[pi]
        val midY = (a.y + b.y) / 2 * s
        c.drawPath(Path().moveTo(a.x * s, a.y * s).cubicTo(a.x * s, midY, b.x * s, midY, b.x * s, b.y * s), stem)
    }
    LogoGeometry.nodes.forEach { n ->
        val r = n.r * s * if (size <= 32) 1.15f else 1f
        c.drawCircle(n.x * s, n.y * s, r, Paint().apply { color = LogoGeometry.color(n.role).toArgb(); isAntiAlias = true })
    }
    return surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
}

fun main() {
    File("src/main/resources/requirement-tree.png").writeBytes(renderIcon(256))
    File("docs").mkdirs()
    File("docs/requirement-tree-512.png").writeBytes(renderIcon(512))
    val sizes = listOf(16, 24, 32, 48, 64, 128, 256)
    val images = sizes.map(::renderIcon)
    val header = ByteBuffer.allocate(6 + 16 * sizes.size).order(ByteOrder.LITTLE_ENDIAN)
    header.putShort(0).putShort(1).putShort(sizes.size.toShort())
    var offset = 6 + 16 * sizes.size
    sizes.forEachIndexed { i, sz ->
        val b = (if (sz >= 256) 0 else sz).toByte()
        header.put(b).put(b).put(0).put(0).putShort(1).putShort(32).putInt(images[i].size).putInt(offset)
        offset += images[i].size
    }
    val out = ByteArrayOutputStream()
    out.write(header.array())
    images.forEach(out::write)
    File("packaging").mkdirs()
    File("packaging/requirement-tree.ico").writeBytes(out.toByteArray())
    println("icons written")
}
