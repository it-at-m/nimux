package de.muenchen.appcenter.nimux.util

import de.muenchen.appcenter.nimux.util.recognition.FaceOverlayGeometry
import org.junit.Assert.assertEquals
import org.junit.Test

class FaceOverlayGeometryTest {

    @Test
    fun mapsUnrotatedUnmirroredBoxWithLetterboxing() {
        val box = FaceOverlayGeometry.mapFaceBox(
            left = 10f, top = 20f, right = 50f, bottom = 60f,
            imageWidth = 100, imageHeight = 100,
            rotationDegrees = 0, viewWidth = 200f, viewHeight = 100f,
            isFrontCamera = false
        )
        assertEquals(20f, box.left, 0.001f)
        assertEquals(-10f, box.top, 0.001f)
        assertEquals(100f, box.right, 0.001f)
        assertEquals(70f, box.bottom, 0.001f)
    }

    @Test
    fun mapsAlreadyRotatedBoxesUsingRotatedImageDimensions() {
        // ML Kit returns the box in upright/rotated coordinates; do not rotate it again.
        val box90 = FaceOverlayGeometry.mapFaceBox(
            left = 10f, top = 20f, right = 50f, bottom = 60f,
            imageWidth = 100, imageHeight = 200,
            rotationDegrees = 90, viewWidth = 200f, viewHeight = 100f,
            isFrontCamera = false
        )
        assertEquals(10f, box90.left, 0.001f)
        assertEquals(20f, box90.top, 0.001f)
        assertEquals(50f, box90.right, 0.001f)
        assertEquals(60f, box90.bottom, 0.001f)

        val box270 = FaceOverlayGeometry.mapFaceBox(
            left = 10f, top = 20f, right = 50f, bottom = 60f,
            imageWidth = 100, imageHeight = 200,
            rotationDegrees = 270, viewWidth = 200f, viewHeight = 100f,
            isFrontCamera = false
        )
        assertEquals(10f, box270.left, 0.001f)
        assertEquals(20f, box270.top, 0.001f)
        assertEquals(50f, box270.right, 0.001f)
        assertEquals(60f, box270.bottom, 0.001f)

        val box180 = FaceOverlayGeometry.mapFaceBox(
            left = 10f, top = 20f, right = 50f, bottom = 60f,
            imageWidth = 100, imageHeight = 100,
            rotationDegrees = 180, viewWidth = 100f, viewHeight = 100f,
            isFrontCamera = false
        )
        assertEquals(10f, box180.left, 0.001f)
        assertEquals(20f, box180.top, 0.001f)
        assertEquals(50f, box180.right, 0.001f)
        assertEquals(60f, box180.bottom, 0.001f)
    }

    @Test
    fun mapsRotatedBoxWithCenterCropOffset() {
        val box = FaceOverlayGeometry.mapFaceBox(
            left = 10f, top = 20f, right = 50f, bottom = 60f,
            imageWidth = 100, imageHeight = 200,
            rotationDegrees = 90, viewWidth = 100f, viewHeight = 100f,
            isFrontCamera = false
        )
        // Rotated image is 200x100; scale = 1, cropped width = 200, dx = -50.
        assertEquals(-40f, box.left, 0.001f)
        assertEquals(20f, box.top, 0.001f)
        assertEquals(0f, box.right, 0.001f)
        assertEquals(60f, box.bottom, 0.001f)
    }

    @Test
    fun frontCameraMirrorsHorizontally() {
        val box = FaceOverlayGeometry.mapFaceBox(
            left = 10f, top = 20f, right = 50f, bottom = 60f,
            imageWidth = 100, imageHeight = 200,
            rotationDegrees = 90, viewWidth = 200f, viewHeight = 100f,
            isFrontCamera = true
        )
        assertEquals(150f, box.left, 0.001f)
        assertEquals(20f, box.top, 0.001f)
        assertEquals(190f, box.right, 0.001f)
        assertEquals(60f, box.bottom, 0.001f)
    }
}
