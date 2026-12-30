package pixzel.graphics

/**
 * Raster pixels and bearings are in pixels at the requested pixels-per-dp scale.
 *
 * @param width Pixel width of the mask.
 * @param height Pixel height of the mask.
 * @param left Horizontal bearing relative to the glyph origin.
 * @param top Vertical bearing above the glyph baseline.
 * @param alpha Coverage pixels copied into this mask.
 */
class SoftwareGlyph(val width: Int, val height: Int, val left: Int, val top: Int, alpha: ByteArray) {

    val alpha: ByteArray = alpha.copyOf()

    init {
        require(width >= 0 && height >= 0 && width.toLong() * height == alpha.size.toLong())
    }
}
