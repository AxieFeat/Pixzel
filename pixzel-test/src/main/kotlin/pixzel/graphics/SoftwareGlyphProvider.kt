package pixzel.graphics

import pixzel.text.FontFace

/**
 * Explicit raster boundary. A demo can adapt a real font service without adding Arc here.
 * Glyph IDs are meaningful only in their originating layout provider's namespace.
 */
interface SoftwareGlyphProvider {

    /**
     * Reports whether this raster provider can interpret the requested layout namespace.
     *
     * @param providerId Exact provider identifier of the positioned text layout.
     *
     * @return True only for a supported namespace.
     */
    fun supports(providerId: String): Boolean

    /**
     * Rasterizes one glyph in its originating layout namespace, never an assumed shared glyph-ID space.
     *
     * @param providerId Exact provider identifier of the positioned text layout.
     * @param face Actual font face used for this glyph.
     * @param glyphId Glyph identity in that provider's namespace.
     * @param fontSize Requested logical font size.
     * @param pixelsPerDp Actual target pixel scale.
     *
     * @return Coverage mask and bearings at the requested scale.
     *
     * @throws IllegalArgumentException If the provider namespace is unsupported or raster arguments are invalid.
     */
    fun rasterize(providerId: String, face: FontFace, glyphId: Int, fontSize: Float, pixelsPerDp: Float): SoftwareGlyph
}
