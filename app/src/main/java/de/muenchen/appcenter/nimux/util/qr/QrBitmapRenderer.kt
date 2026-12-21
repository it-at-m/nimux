package de.muenchen.appcenter.nimux.util.qr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

object QrBitmapRenderer {
    private const val DEFAULT_QUIET_ZONE_MODULES = 4

    /**
     * Renders QR modules on an opaque white background with a quiet zone so the
     * code stays scannable in both light and dark app themes.
     */
    fun render(
        qrCode: QrCode,
        targetSizePx: Int,
        quietZoneModules: Int = DEFAULT_QUIET_ZONE_MODULES,
    ): Bitmap {
        val moduleCount = qrCode.size + quietZoneModules * 2
        val scale = (targetSizePx / moduleCount).coerceAtLeast(1)
        val bitmapSize = moduleCount * scale
        val bitmap = Bitmap.createBitmap(bitmapSize, bitmapSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        for (row in 0 until qrCode.size) {
            for (column in 0 until qrCode.size) {
                if (qrCode.isDark(row, column)) {
                    val left = (column + quietZoneModules) * scale
                    val top = (row + quietZoneModules) * scale
                    canvas.drawRect(
                        left.toFloat(),
                        top.toFloat(),
                        (left + scale).toFloat(),
                        (top + scale).toFloat(),
                        paint,
                    )
                }
            }
        }
        return bitmap
    }
}
