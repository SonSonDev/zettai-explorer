package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageEditTest {
    private val landscape = PixelSize(4000, 3000)

    private fun assertRect(expected: CropRect, actual: CropRect) {
        assertEquals(expected.left, actual.left, 0.001f)
        assertEquals(expected.top, actual.top, 0.001f)
        assertEquals(expected.right, actual.right, 0.001f)
        assertEquals(expected.bottom, actual.bottom, 0.001f)
    }

    private fun assertEdit(expected: ImageEdit, actual: ImageEdit) {
        assertEquals(expected.quarterTurns, actual.quarterTurns)
        assertEquals(expected.mirrored, actual.mirrored)
        assertEquals(expected.resize, actual.resize)
        assertRect(expected.crop, actual.crop)
    }

    // Turns and flips ---------------------------------------------------------------------------------------------------

    @Test
    fun aQuarterTurnMovesTheCropWithThePicture() {
        assertRect(CropRect(0.1f, 0.1f, 0.8f, 0.5f), CropRect(0.1f, 0.2f, 0.5f, 0.9f).rotatedRight())
    }

    @Test
    fun turningRightThenLeftGivesTheSamePictureAndCrop() {
        val edit = ImageEdit(crop = CropRect(0.1f, 0.2f, 0.5f, 0.9f))

        assertEdit(edit, edit.rotatedRight().rotatedLeft())
        assertEdit(edit, edit.rotatedRight().rotatedRight().rotatedRight().rotatedRight())
    }

    @Test
    fun flippingTwiceIsTheIdentityInBothDirections() {
        val edit = ImageEdit(quarterTurns = 1, mirrored = true, crop = CropRect(0.1f, 0.2f, 0.5f, 0.9f))

        assertEdit(edit, edit.flippedHorizontally().flippedHorizontally())
        assertEdit(edit, edit.flippedVertically().flippedVertically())
    }

    @Test
    fun aFlipThenAFlipTheOtherWayIsAHalfTurn() {
        val flipped = ImageEdit().flippedHorizontally().flippedVertically()

        assertEquals(2, flipped.quarterTurns)
        assertFalse(flipped.mirrored)
        assertEquals(ImageEdit().rotatedRight().rotatedRight(), flipped)
    }

    @Test
    fun aFlipMirrorsTheCrop() {
        assertRect(CropRect(0.5f, 0.2f, 0.9f, 0.9f), ImageEdit(crop = CropRect(0.1f, 0.2f, 0.5f, 0.9f)).flippedHorizontally().crop)
        assertRect(CropRect(0.1f, 0.1f, 0.5f, 0.8f), ImageEdit(crop = CropRect(0.1f, 0.2f, 0.5f, 0.9f)).flippedVertically().crop)
    }

    @Test
    fun anUntouchedEditIsRecognisedAndAnyChangeEndsIt() {
        assertTrue(ImageEdit().isUntouched)
        assertFalse(ImageEdit().rotatedRight().isUntouched)
        assertFalse(ImageEdit(resize = ResizeSpec.Percent(50)).isUntouched)
    }

    // Sizes -------------------------------------------------------------------------------------------------------------

    @Test
    fun aQuarterTurnSwapsTheSidesOfTheOutput() {
        assertEquals(PixelSize(3000, 4000), outputSize(landscape, ImageEdit().rotatedRight()))
        assertEquals(landscape, outputSize(landscape, ImageEdit().rotatedRight().rotatedRight()))
    }

    @Test
    fun theCropSetsTheOutputSize() {
        val edit = ImageEdit(crop = CropRect(0f, 0f, 0.5f, 0.5f))

        assertEquals(PixelSize(2000, 1500), outputSize(landscape, edit))
        assertEquals(PixelSize(1500, 2000), outputSize(landscape, edit.rotatedRight().copy(crop = CropRect(0f, 0f, 0.5f, 0.5f))))
    }

    @Test
    fun aPercentageScalesTheCroppedPicture() {
        assertEquals(PixelSize(2000, 1500), outputSize(landscape, ImageEdit(resize = ResizeSpec.Percent(50))))
        assertEquals(PixelSize(1000, 750), outputSize(landscape, ImageEdit(resize = ResizeSpec.Percent(25))))
    }

    @Test
    fun aLongSideScalesToThatManyPixelsAndKeepsTheShape() {
        assertEquals(PixelSize(1000, 750), outputSize(landscape, ImageEdit(resize = ResizeSpec.LongSide(1000))))
        assertEquals(PixelSize(750, 1000), outputSize(landscape, ImageEdit(quarterTurns = 1, resize = ResizeSpec.LongSide(1000))))
    }

    @Test
    fun aResizeNeverMakesThePictureBigger() {
        assertEquals(landscape, outputSize(landscape, ImageEdit(resize = ResizeSpec.LongSide(8000))))
        assertEquals(landscape, outputSize(landscape, ImageEdit(resize = ResizeSpec.Percent(200))))
    }

    @Test
    fun theOutputIsNeverEmpty() {
        val tiny = outputSize(PixelSize(10, 10), ImageEdit(crop = CropRect(0f, 0f, 0.05f, 0.05f), resize = ResizeSpec.Percent(1)))

        assertEquals(PixelSize(1, 1), tiny)
    }

    // Aspect ratios -----------------------------------------------------------------------------------------------------

    @Test
    fun aRatioIsTurnedToThePicturesWay() {
        assertEquals(4f / 3f, aspectValue(CropAspect.Ratio(4, 3), landscape)!!, 0.001f)
        assertEquals(3f / 4f, aspectValue(CropAspect.Ratio(4, 3), PixelSize(3000, 4000))!!, 0.001f)
        assertEquals(4f / 3f, aspectValue(CropAspect.Original, landscape)!!, 0.001f)
        assertNull(aspectValue(CropAspect.Free, landscape))
    }

    @Test
    fun theBiggestSquareOfALandscapePictureIsCentred() {
        val square = cropForAspect(CropRect.Full, 1f, landscape)

        assertRect(CropRect(0.125f, 0f, 0.875f, 1f), square)
        assertEquals(3000, croppedSize(landscape, ImageEdit(crop = square)).width)
        assertEquals(3000, croppedSize(landscape, ImageEdit(crop = square)).height)
    }

    @Test
    fun aChosenRatioKeepsWhatItCanOfTheCurrentCentre() {
        val near = cropForAspect(CropRect(0f, 0f, 0.3f, 0.3f), 1f, landscape)

        assertTrue(near.left >= 0f && near.top >= 0f && near.right <= 1f && near.bottom <= 1f)
        assertEquals(0f, near.left, 0.001f) // pushed against the left edge, as far as the frame can go
    }

    // Dragging the crop -------------------------------------------------------------------------------------------------

    @Test
    fun aFreeCornerMovesTwoSides() {
        val crop = draggedCrop(CropRect.Full, CropHandle.TopLeft, 0.1f, 0.2f, null, landscape)

        assertRect(CropRect(0.1f, 0.2f, 1f, 1f), crop)
    }

    @Test
    fun aFreeSideMovesOneSide() {
        assertRect(CropRect(0f, 0f, 0.7f, 1f), draggedCrop(CropRect.Full, CropHandle.Right, -0.3f, 0.4f, null, landscape))
    }

    @Test
    fun theFrameStaysInsideThePictureAndKeepsAMinimumSize() {
        val shrunk = draggedCrop(CropRect.Full, CropHandle.TopLeft, 2f, 2f, null, landscape)
        assertTrue(shrunk.width >= 0.05f && shrunk.height >= 0.05f)
        assertTrue(shrunk.right <= 1f && shrunk.bottom <= 1f)

        val outside = draggedCrop(CropRect(0.2f, 0.2f, 0.6f, 0.6f), CropHandle.BottomRight, 5f, 5f, null, landscape)
        assertEquals(1f, outside.right, 0.001f)
        assertEquals(1f, outside.bottom, 0.001f)
    }

    @Test
    fun movingTheFrameStopsAtTheEdges() {
        val crop = CropRect(0.2f, 0.2f, 0.6f, 0.6f)

        assertRect(CropRect(0.6f, 0.2f, 1f, 0.6f), draggedCrop(crop, CropHandle.Move, 5f, 0f, null, landscape))
        assertRect(CropRect(0f, 0f, 0.4f, 0.4f), draggedCrop(crop, CropHandle.Move, -5f, -5f, null, landscape))
    }

    @Test
    fun aCornerKeepsTheChosenShapeAndTheOppositeCorner() {
        val square = 1f
        val crop = draggedCrop(CropRect.Full, CropHandle.BottomRight, -0.25f, 0f, square, landscape)

        assertRect(CropRect(0f, 0f, 0.75f, 1f), crop) // 3000 x 3000 pixels
        val size = croppedSize(landscape, ImageEdit(crop = crop))
        assertEquals(size.width, size.height)
    }

    @Test
    fun aTopLeftCornerWithAShapeKeepsTheBottomRightCornerFixed() {
        val before = CropRect(0.1f, 0.1f, 0.9f, 0.9f)
        val crop = draggedCrop(before, CropHandle.TopLeft, 0.2f, 0f, 16f / 9f, landscape)

        assertEquals(before.right, crop.right, 0.001f)
        assertEquals(before.bottom, crop.bottom, 0.001f)
        val size = croppedSize(landscape, ImageEdit(crop = crop))
        assertEquals(16f / 9f, size.width.toFloat() / size.height, 0.02f)
    }

    @Test
    fun aShapedCropNeverLeavesThePictureNorGetsTooSmall() {
        for (handle in CropHandle.entries.filter { it != CropHandle.Move }) {
            for (aspect in listOf(1f, 4f / 3f, 16f / 9f, 3f / 4f)) {
                for ((dx, dy) in listOf(0.3f to 0.3f, -0.4f to 0.2f, 3f to -3f, -3f to 3f)) {
                    val crop = draggedCrop(CropRect(0.1f, 0.2f, 0.8f, 0.9f), handle, dx, dy, aspect, landscape)

                    assertTrue("$handle $aspect $dx $dy $crop", crop.left >= -0.001f && crop.top >= -0.001f && crop.right <= 1.001f && crop.bottom <= 1.001f)
                    assertTrue("$handle $aspect $dx $dy $crop", crop.width >= 0.049f && crop.height >= 0.049f)
                }
            }
        }
    }

    // History -----------------------------------------------------------------------------------------------------------

    @Test
    fun undoAndRedoWalkThroughTheSteps() {
        val one = ImageEdit().rotatedRight()
        val two = one.flippedHorizontally()
        var history = EditHistory().push(one).push(two)

        history = history.undo()
        assertEquals(one, history.present)
        history = history.undo()
        assertEquals(ImageEdit(), history.present)
        assertFalse(history.canUndo)
        history = history.redo().redo()
        assertEquals(two, history.present)
        assertFalse(history.canRedo)
    }

    @Test
    fun aNewStepClearsWhatCouldBeRedone() {
        val history = EditHistory().push(ImageEdit().rotatedRight()).undo()
        assertTrue(history.canRedo)

        assertFalse(history.push(ImageEdit().flippedVertically()).canRedo)
    }

    @Test
    fun aStepIdenticalToTheCurrentOneAddsNothing() {
        val history = EditHistory().push(ImageEdit())

        assertFalse(history.canUndo)
        assertEquals(history, history.push(ImageEdit()))
    }

    @Test
    fun undoAndRedoWithNothingToDoChangeNothing() {
        assertEquals(EditHistory(), EditHistory().undo())
        assertEquals(EditHistory(), EditHistory().redo())
    }
}
