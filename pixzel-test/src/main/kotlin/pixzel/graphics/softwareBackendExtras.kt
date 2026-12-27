@file:JvmSynthetic

package pixzel.graphics

/**
 * Reads a pixel from the most recently submitted software frame without exposing its desktop image.
 *
 * @param x Horizontal framebuffer coordinate.
 * @param y Vertical framebuffer coordinate.
 *
 * @return Packed ARGB pixel value.
 *
 * @throws IllegalStateException If no frame has been submitted.
 * @throws IllegalArgumentException If a coordinate lies outside the frame.
 */
@JvmSynthetic
@Throws(IllegalStateException::class, IllegalArgumentException::class)
fun SoftwareBackend.pixelAt(x: Int, y: Int): Int {
    val frame = checkNotNull(lastImage) { "Submit a frame before reading its pixels." }
    require(x in 0 until frame.width && y in 0 until frame.height) { "Pixel coordinates outside the frame." }

    return frame.getRGB(x, y)
}
