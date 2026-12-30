package id.eparkir.rayns.ui.template

import android.graphics.Bitmap
import android.graphics.Color

object QrPreviewGenerator {

    fun generateBitmap(content: String, sizePx: Int): Bitmap? {
        val text = content.trim()
        if (text.isEmpty()) return null
        val safeSize = sizePx.coerceIn(96, 512)

        zxingBitmap(text, safeSize)?.let { return it }
        return fallbackPatternBitmap(text, safeSize)
    }

    private fun zxingBitmap(text: String, sizePx: Int): Bitmap? {
        return runCatching {
            val writerClass = Class.forName("com.google.zxing.MultiFormatWriter")
            val formatEnum = Class.forName("com.google.zxing.BarcodeFormat")
            val qrCodeValue = formatEnum.getField("QR_CODE").get(null)
            val writer = writerClass.getDeclaredConstructor().newInstance()
            val encodeMethod = writerClass.getMethod(
                "encode",
                String::class.java,
                formatEnum,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            val matrix = encodeMethod.invoke(writer, text, qrCodeValue, sizePx, sizePx)
            val getMethod = matrix.javaClass.getMethod(
                "get",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )

            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (y in 0 until sizePx) {
                for (x in 0 until sizePx) {
                    val dark = getMethod.invoke(matrix, x, y) as Boolean
                    bmp.setPixel(x, y, if (dark) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    private fun fallbackPatternBitmap(text: String, sizePx: Int): Bitmap {
        val modules = 21
        val cell = (sizePx / modules).coerceAtLeast(4)
        val total = modules * cell
        val bmp = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)

        fun drawFinder(startX: Int, startY: Int) {
            for (dy in 0 until 7) {
                for (dx in 0 until 7) {
                    val border = dx == 0 || dx == 6 || dy == 0 || dy == 6
                    val core = dx in 2..4 && dy in 2..4
                    if (border || core) {
                        fillCell(bmp, startX + dx, startY + dy, cell, Color.BLACK)
                    }
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(modules - 7, 0)
        drawFinder(0, modules - 7)

        var seed = text.fold(17L) { acc, ch -> acc * 31L + ch.code }
        for (y in 0 until modules) {
            for (x in 0 until modules) {
                val inFinder = (x < 8 && y < 8) || (x >= modules - 8 && y < 8) || (x < 8 && y >= modules - 8)
                if (inFinder) continue
                seed = seed * 6364136223846793005L + 1442695040888963407L
                if (((seed ushr 33) and 1L) == 1L) {
                    fillCell(bmp, x, y, cell, Color.BLACK)
                }
            }
        }
        return bmp
    }

    private fun fillCell(bmp: Bitmap, cx: Int, cy: Int, cell: Int, color: Int) {
        val x0 = cx * cell
        val y0 = cy * cell
        for (y in y0 until (y0 + cell).coerceAtMost(bmp.height)) {
            for (x in x0 until (x0 + cell).coerceAtMost(bmp.width)) {
                bmp.setPixel(x, y, color)
            }
        }
    }
}
