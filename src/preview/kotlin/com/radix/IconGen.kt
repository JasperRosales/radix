package com.radix

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.radix.ui.components.LogoGeometry
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/*
 * ./gradlew icons: draws the mark with the same code the app uses (LogoGeometry.drawLogo) and writes
 * src/main/resources/radix.png, packaging/radix.ico (multi-size) and docs/radix-512.png.
 * No image tools needed.
 */
fun renderIcon(size: Int): ByteArray {
    val bitmap = ImageBitmap(size, size)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(size.toFloat(), size.toFloat())) {
        with(LogoGeometry) { drawLogo(size.toFloat()) }
    }
    return Image.makeFromBitmap(bitmap.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
}

fun main() {
    File("src/main/resources/radix.png").writeBytes(renderIcon(256))
    File("docs").mkdirs()
    File("docs/radix-512.png").writeBytes(renderIcon(512))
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
    File("packaging/radix.ico").writeBytes(out.toByteArray())
    writeSizeSheet(sizes.zip(images))
    println("icons written; build/icon-sizes.png shows every size enlarged, to check the small ones")
}

/** Each size blown up to 128 px with nearest-neighbour scaling, on light and dark strips, so blur shows. */
private fun writeSizeSheet(images: List<Pair<Int, ByteArray>>) {
    val cell = 136
    val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(cell * images.size, cell * 2)
    val c = surface.canvas
    c.drawRect(org.jetbrains.skia.Rect.makeWH(cell * images.size.toFloat(), cell.toFloat()), org.jetbrains.skia.Paint().apply { color = 0xFFEEF2EF.toInt() })
    c.drawRect(org.jetbrains.skia.Rect.makeXYWH(0f, cell.toFloat(), cell * images.size.toFloat(), cell.toFloat()), org.jetbrains.skia.Paint().apply { color = 0xFF1A1A1A.toInt() })
    images.forEachIndexed { i, (_, bytes) ->
        val img = Image.makeFromEncoded(bytes)
        for (row in 0..1) {
            c.drawImageRect(img, org.jetbrains.skia.Rect.makeWH(img.width.toFloat(), img.height.toFloat()),
                org.jetbrains.skia.Rect.makeXYWH(i * cell + 4f, row * cell + 4f, 128f, 128f),
                org.jetbrains.skia.SamplingMode.DEFAULT, null, true)
        }
    }
    File("build").mkdirs()
    File("build/icon-sizes.png").writeBytes(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes)
}
