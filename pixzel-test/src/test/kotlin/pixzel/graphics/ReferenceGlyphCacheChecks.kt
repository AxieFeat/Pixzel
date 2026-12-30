package pixzel.graphics

import pixzel.surface.Vec2
import pixzel.text.FontFace
import pixzel.text.TextLayout

internal fun checkReferenceGlyphCache(frame: FrameInfo, layout: TextLayout) {
    var rasterizations = 0
    val fixture = Bitmap5x7GlyphProvider()
    val counted = SoftwareBackend.of(object : SoftwareGlyphProvider {
        override fun supports(providerId: String) = fixture.supports(providerId)
        override fun rasterize(providerId: String, face: FontFace, glyphId: Int, fontSize: Float, pixelsPerDp: Float): SoftwareGlyph {
            rasterizations++
            return fixture.rasterize(providerId, face, glyphId, fontSize, pixelsPerDp)
        }
    })
    val cacheSession = counted.openSession()
    cacheSession.submit(frame, listOf(DrawText(layout, Vec2.ZERO, Color.WHITE)))
    cacheSession.submit(frame, listOf(DrawText(layout, Vec2.ZERO, Color.WHITE)))
    check(rasterizations == 3) { "Unchanged glyphs were rasterized again." }
    cacheSession.close()
    check(counted.cachedGlyphBytes == 0 && counted.cachedGlyphCount == 0)
    var largeRasters = 0
    val byteBudget = SoftwareBackend.of(object : SoftwareGlyphProvider {
        override fun supports(providerId: String) = providerId == layout.providerId
        override fun rasterize(providerId: String, face: FontFace, glyphId: Int, fontSize: Float, pixelsPerDp: Float): SoftwareGlyph {
            check(supports(providerId))
            largeRasters++
            return SoftwareGlyph(32, 32, 0, 32, ByteArray(1024))
        }
    }, maxGlyphBytes = 2048)
    val budgetSession = byteBudget.openSession()
    budgetSession.submit(frame, listOf(DrawText(layout, Vec2.ZERO, Color.WHITE)))
    check(largeRasters == 3 && byteBudget.cachedGlyphBytes == 2048 && byteBudget.cachedGlyphCount == 2)
    budgetSession.close()
    check(byteBudget.cachedGlyphBytes == 0)
}
