package de.muenchen.appcenter.nimux.util

import de.muenchen.appcenter.nimux.util.recognition.utils.FaceValidations
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceValidationsTest {

    private fun isValid(
        left: Int = 20,
        top: Int = 20,
        right: Int = 80,
        bottom: Int = 100,
        imageWidth: Int = 100,
        imageHeight: Int = 120,
        hasLeftEye: Boolean = true,
        hasRightEye: Boolean = true
    ) = FaceValidations.isValidFaceGeometry(
        left, top, right, bottom, imageWidth, imageHeight, hasLeftEye, hasRightEye
    )

    @Test
    fun acceptsValidCenteredFace() {
        assertTrue(isValid())
    }

    @Test
    fun rejectsInvalidAspectRatio() {
        assertFalse(isValid(left = 0, top = 0, right = 90, bottom = 50))
        assertFalse(isValid(left = 0, top = 0, right = 50, bottom = 100))
    }

    @Test
    fun rejectsTooSmallOrDegenerateFace() {
        assertFalse(isValid(left = 10, top = 10, right = 20, bottom = 20, imageWidth = 200, imageHeight = 200))
        assertFalse(isValid(left = 10, top = 10, right = 10, bottom = 20))
        assertFalse(isValid(left = 10, top = 10, right = 20, bottom = 10))
    }

    @Test
    fun rejectsOutOfBoundsFace() {
        assertFalse(isValid(left = -1, top = 10, right = 50, bottom = 60))
        assertFalse(isValid(left = 10, top = -1, right = 50, bottom = 60))
        assertFalse(isValid(left = 10, top = 10, right = 101, bottom = 60))
        assertFalse(isValid(left = 10, top = 10, right = 50, bottom = 121))
    }

    @Test
    fun rejectsFaceWithoutBothEyes() {
        assertFalse(isValid(hasLeftEye = false))
        assertFalse(isValid(hasRightEye = false))
    }
}
