package pixzel.arc.graphics

import arc.graphics.RenderContext
import pixzel.arc.text.ArcTextService
import pixzel.graphics.BackendCapabilities
import pixzel.graphics.BackendLimits
import pixzel.graphics.Capability
import pixzel.graphics.RenderSession
import pixzel.graphics.TargetFormat
import pixzel.graphics.TextRenderMode
import pixzel.graphics.UiBackend

/**
 * Rendering through Arc's neutral graphics contracts. Arc bootstrap selects the backend.
 * One reusable UI composition target owns stencil; positioned Surfaces do not allocate targets.
 * Two-times supersampling antialiases tessellated path/clip edges. Intermediate textures use premultiplied alpha.
 */
class ArcUiBackend private constructor(
    private val context: RenderContext,
    private val text: ArcTextService,
    private val options: ArcUiOptions,
    private val customRenderers: ArcCustomRenderers,
) : UiBackend {

    override val resourceGeneration get() = context.resourceGeneration
    override val capabilities
        get() = BackendCapabilities(
            setOf(
                Capability.RECT_CLIP, Capability.SHAPE_CLIP, Capability.PATH,
                Capability.GRADIENT, Capability.IMAGE, Capability.TEXT, Capability.GROUP_OPACITY, Capability.SHADOW
            ) +
                    if (customRenderers.entries.isEmpty()) emptySet() else setOf(Capability.CUSTOM), "Arc scoped graphics",
            BackendLimits(
                context.capabilities.maxTextureDimension, 255, 64, 4096, ShapeTessellator.MAX_VERTICES,
                setOf(TargetFormat.RGBA8, TargetFormat.RGBA8_DEPTH24_STENCIL8), TextRenderMode.GRAYSCALE_GLYPH_MASK
            )
        )

    init {
        require(context.capabilities.let { it.scopedPass && it.typedState && it.renderTargets && it.stencilMasks }) {
            "Arc UI requires scoped passes, typed state, owned render targets and stencil masks"
        }
    }

    override fun openSession(): RenderSession =
        ArcRenderSession(context, text, options, customRenderers, capabilities)

    companion object {

        fun of(
            context: RenderContext, text: ArcTextService, options: ArcUiOptions,
            customRenderers: ArcCustomRenderers = ArcCustomRenderers.EMPTY,
        ) = ArcUiBackend(context, text, options, customRenderers)

        // Preserve the published six-argument factory and its default-argument bridge for existing callers.
        @Suppress("LongParameterList")
        fun of(
            context: RenderContext, text: ArcTextService, supersampling: Int = 2, customRenderers: ArcCustomRenderers = ArcCustomRenderers.EMPTY,
            targetBudgetBytes: Long = DEFAULT_TARGET_BYTES, meshBudgetBytes: Long = DEFAULT_MESH_BYTES
        ): ArcUiBackend {
            val options = ArcUiOptions(
                supersampling = supersampling,
                targetBudgetBytes = targetBudgetBytes,
                meshBudgetBytes = meshBudgetBytes
            )
            return of(context, text, options, customRenderers)
        }
    }
}

data class ArcRenderStatistics(
    val drawCalls: Int = 0, val uploadedBytes: Long = 0, val ownedTargets: Int = 0, val geometryEntries: Int = 0,
    val textBytes: Long = 0, val ownedTargetBytes: Long = 0, val meshBytes: Long = 0, val cpuGeometryBytes: Long = 0
)
