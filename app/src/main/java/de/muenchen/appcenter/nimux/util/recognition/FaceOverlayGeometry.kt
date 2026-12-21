package de.muenchen.appcenter.nimux.util.recognition

data class MappedFaceBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Transforms a face bounding box from rotated ML Kit image coordinates into view coordinates,
 * handling center-crop scaling and front-camera mirroring. ML Kit already returns boxes in the
 * upright rotated image space, so the coordinates must not be rotated a second time.
 */
object FaceOverlayGeometry {

    fun mapFaceBox(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        imageWidth: Int,
        imageHeight: Int,
        rotationDegrees: Int,
        viewWidth: Float,
        viewHeight: Float,
        isFrontCamera: Boolean,
    ): MappedFaceBox {
        val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
        val rotatedWidth: Float
        val rotatedHeight: Float
        if (normalizedRotation == 90 || normalizedRotation == 270) {
            rotatedWidth = imageHeight.toFloat()
            rotatedHeight = imageWidth.toFloat()
        } else {
            rotatedWidth = imageWidth.toFloat()
            rotatedHeight = imageHeight.toFloat()
        }

        val scale = maxOf(viewWidth / rotatedWidth, viewHeight / rotatedHeight)
        val scaledWidth = rotatedWidth * scale
        val scaledHeight = rotatedHeight * scale
        val dx = (viewWidth - scaledWidth) / 2f
        val dy = (viewHeight - scaledHeight) / 2f

        fun mapX(x: Float): Float {
            val scaled = x * scale + dx
            return if (isFrontCamera) viewWidth - scaled else scaled
        }

        fun mapY(y: Float): Float = y * scale + dy

        var mappedLeft = mapX(left)
        var mappedRight = mapX(right)
        if (mappedLeft > mappedRight) {
            val swap = mappedLeft
            mappedLeft = mappedRight
            mappedRight = swap
        }
        val mappedTop = mapY(top)
        val mappedBottom = mapY(bottom)
        return MappedFaceBox(mappedLeft, mappedTop, mappedRight, mappedBottom)
    }
}
