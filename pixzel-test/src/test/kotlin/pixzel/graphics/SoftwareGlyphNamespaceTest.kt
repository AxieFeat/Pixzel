package pixzel.graphics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import pixzel.surface.Size
import pixzel.surface.Vec2
import pixzel.text.FixedFontTextService
import pixzel.text.FontFace
import pixzel.text.TextLayout
import pixzel.text.TextRequest
import java.awt.image.BufferedImage

class SoftwareGlyphNamespaceTest {

    @Test
    fun rejectsForeignProvider() {
        val provider = Bitmap5x7GlyphProvider()
        val layout = FixedFontTextService.of().layout(TextRequest("A"))
        val run = layout.runs.single()
        val glyphId = run.glyphs.single().glyphId
        assertTrue(provider.supports(layout.providerId))
        val real = provider.rasterize(layout.providerId, run.face, glyphId, run.fontSize, 1f)
        assertTrue(real.alpha.any { it != 0.toByte() })
        assertThrows(IllegalArgumentException::class.java) {
            provider.rasterize("fixture.foreign", run.face, glyphId, run.fontSize, 1f)
        }
    }

    @Test
    fun cachesGlyphsByExactProvider() {
        val first = FixedFontTextService.of().layout(TextRequest("A"))
        val second = inNamespace(first, SECOND)
        val unsupported = inNamespace(first, UNSUPPORTED)
        val run = first.runs.single()
        val requested = mutableListOf<String>()
        val provider = object : SoftwareGlyphProvider {

            override fun supports(providerId: String) = providerId == first.providerId || providerId == SECOND

            override fun rasterize(providerId: String, face: FontFace, glyphId: Int, fontSize: Float, pixelsPerDp: Float): SoftwareGlyph {
                assertTrue(supports(providerId))
                assertEquals(run.face, face)
                assertEquals(run.glyphs.single().glyphId, glyphId)
                requested.add(providerId)
                val width = if (providerId == first.providerId) 1 else 2

                return SoftwareGlyph(width, 1, 0, 1, ByteArray(width) { -1 })
            }
        }
        val backend = SoftwareBackend.of(provider)
        val frame = FrameInfo(Size(32f, 24f), Size(32f, 24f), Vec2(1f, 1f))
        backend.openSession().use { session ->
            session.submit(frame, listOf(DrawText(first, Vec2.ZERO, Color.WHITE)))
            assertEquals(1, visiblePixels(checkNotNull(backend.lastImage)))
            session.submit(frame, listOf(DrawText(second, Vec2.ZERO, Color.WHITE)))
            assertEquals(2, visiblePixels(checkNotNull(backend.lastImage)))
            session.submit(frame, listOf(DrawText(first, Vec2.ZERO, Color.WHITE)))
            assertEquals(1, visiblePixels(checkNotNull(backend.lastImage)))
            session.submit(frame, listOf(DrawText(second, Vec2.ZERO, Color.WHITE)))
            assertEquals(2, visiblePixels(checkNotNull(backend.lastImage)))
            assertEquals(listOf(first.providerId, SECOND), requested)
            assertEquals(2, backend.cachedGlyphCount)
            val previous = backend.lastImage
            val rejected = assertThrows(IllegalArgumentException::class.java) {
                session.submit(frame, listOf(DrawText(unsupported, Vec2.ZERO, Color.WHITE)))
            }
            assertTrue(rejected.message?.contains(UNSUPPORTED) == true)
            assertSame(previous, backend.lastImage)
            assertEquals(listOf(first.providerId, SECOND), requested)
        }
        assertEquals(0, backend.cachedGlyphCount)
    }

    private fun inNamespace(source: TextLayout, providerId: String): TextLayout =
        TextLayout(source.text, source.size, source.lines, source.runs, source.clusters, source.direction, providerId, source.isTruncated)

    private fun visiblePixels(image: BufferedImage): Int =
        (0 until image.width).sumOf { x -> (0 until image.height).count { y -> image.getRGB(x, y) != 0 } }

    private companion object {

        private const val SECOND = "fixture.second"
        private const val UNSUPPORTED = "fixture.unsupported"
    }
}
