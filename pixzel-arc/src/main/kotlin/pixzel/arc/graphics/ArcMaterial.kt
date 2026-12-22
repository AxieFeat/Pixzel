package pixzel.arc.graphics

import arc.graphics.RenderContext
import arc.shader.ShaderInstance
import arc.shader.UniformBuffer
import arc.texture.Texture
import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector4F
import pixzel.graphics.Brush
import pixzel.graphics.Color
import pixzel.graphics.ColorStop
import pixzel.graphics.ImageBrush
import pixzel.graphics.LinearGradient
import pixzel.graphics.RadialGradient
import pixzel.graphics.Sampling
import pixzel.graphics.Solid
import pixzel.surface.Size
import pixzel.surface.Transform

/**
 * Maps independent brushes to shader uniforms; textures and the program remain session-owned.
 */
internal class ArcMaterial(
    private val context: RenderContext,
    private val shader: ShaderInstance,
    private val bindImage: (Texture, Sampling) -> Unit,
) : AutoCloseable {

    private val white = lazy { context.createRgbaTexture(1, 1, byteArrayOf(-1, -1, -1, -1)) }
    private val gradient = UniformBuffer.of(MAX_STOPS * STOP_BYTES)

    private fun Transform.matrix() = Matrix4.fromRows(
        a, c, 0f, tx,
        b, d, 0f, ty,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f
    )

    override fun close() {
        if (white.isInitialized()) white.value.cleanup()
        gradient.close()
    }

    fun bind(viewport: Size, transform: Transform) {
        context.bindShader(shader)
        shader.setUniform("viewportSize", Vector2F(viewport.width, viewport.height))
        shader.uploadUniformBuffer("Gradient", gradient)
        shader.setUniform("uiTransform", transform.matrix())
        shader.setUniform("blurStep", Vector2F(0f, 0f))
        shader.setUniform("vertexColors", false)
        shader.setUniform("imageTexture", 0)
    }

    fun prepare(brush: Brush, viewport: Size, transform: Transform) {
        bind(viewport, transform)

        // All descriptors must be valid even when paintMode only reads vertex colors.
        if (brush !is ImageBrush) {
            bindImage(white.value, Sampling.NEAREST)
        }

        when (brush) {
            is Solid -> {
                shader.setUniform("paintMode", 0)
                setColor("baseColor", brush.color)
            }

            is LinearGradient -> {
                shader.setUniform("paintMode", 1)
                shader.setUniform("gradientFrom", Vector2F(brush.from.x, brush.from.y))
                shader.setUniform("gradientTo", Vector2F(brush.to.x, brush.to.y))
                stops(brush.stops)
            }

            is RadialGradient -> {
                shader.setUniform("paintMode", 2)
                shader.setUniform("gradientFrom", Vector2F(brush.center.x, brush.center.y))
                shader.setUniform("gradientRadius", brush.radius)
                stops(brush.stops)
            }

            is ImageBrush -> {
                val image = brush.image as? ArcImageHandle ?: throw IllegalArgumentException("Image brush requires an Arc image")
                check(!image.isClosed) { "Image '${image.id}' is closed" }
                val inverse = brush.transform.inverse() ?: error("Image brush transform is singular")
                shader.setUniform("paintMode", 4)
                setColor("baseColor", Color.WHITE)
                shader.setUniform(
                    "brushMapping",
                    inverse.matrix()
                )
                shader.setUniform("brushImageSize", Vector2F(image.size.width, image.size.height))
                shader.setUniform(
                    "brushSource", Vector4F(
                        brush.source.x / image.size.width, brush.source.y / image.size.height,
                        brush.source.width / image.size.width, brush.source.height / image.size.height
                    )
                )
                shader.setUniform("brushFlip", image.flipVertically)
                shader.setUniform("imagePremultiplied", image.premultiplied)
                bindImage(image.resolve(context), brush.sampling)
            }

            else -> throw UnsupportedOperationException("Brush ${brush::class.qualifiedName} has no Arc material")
        }
    }

    private fun stops(stops: List<ColorStop>) {
        require(stops.size <= MAX_STOPS) { "Arc gradient supports up to 64 color stops" }
        require(stops.zipWithNext().all { it.first.offset <= it.second.offset }) { "Gradient stops must be ordered" }
        shader.setUniform("stopCount", stops.size)
        gradient.update(stops.size * STOP_BYTES) {
            for (stop in stops) {
                val color = stop.color
                writeFloat(color.red / 255f)
                writeFloat(color.green / 255f)
                writeFloat(color.blue / 255f)
                writeFloat(color.alpha / 255f)
                writeFloat(stop.offset)
                repeat(3) { writeFloat(0f) }
            }
        }
    }

    fun setColor(name: String, color: Color, opacity: Float = 1f) {
        shader.setUniform(name, Vector4F(color.red / 255f, color.green / 255f, color.blue / 255f, color.alpha / 255f * opacity))
    }

    companion object {

        private const val MAX_STOPS = 64
        private const val STOP_BYTES = 8 * Float.SIZE_BYTES

        val VERTEX = """
            #version 410 core
            layout(location = 0) in vec3 position;
            layout(location = 1) in vec2 coordinates;
            layout(location = 2) in vec4 color;
            uniform vec2 viewportSize;
            uniform mat4 uiTransform;
            out vec2 localPoint;
            out vec4 paintColor;

            void main() {
                vec4 p = uiTransform * vec4(position, 1);
                gl_Position = vec4(
                    p.x * 2.0 / viewportSize.x - 1.0,
                    1.0 - p.y * 2.0 / viewportSize.y,
                    0,
                    1
                );
                localPoint = coordinates;
                paintColor = color;
            }
        """.trimIndent()
        val FRAGMENT = """
            #version 410 core
            in vec2 localPoint;
            in vec4 paintColor;
            out vec4 result;
            uniform int paintMode;
            uniform vec4 baseColor;
            uniform bool vertexColors;
            uniform vec2 gradientFrom;
            uniform vec2 gradientTo;
            uniform float gradientRadius;
            uniform int stopCount;
            struct Stop { vec4 color; vec4 position; };
            layout(std140) uniform Gradient { Stop stops[64]; };
            uniform sampler2D imageTexture;
            uniform bool imagePremultiplied;
            uniform vec2 blurStep;
            uniform mat4 brushMapping;
            uniform vec2 brushImageSize;
            uniform vec4 brushSource;
            uniform bool brushFlip;

            vec4 gradient(float t) {
                vec4 c = stops[0].color;

                for (int i = 1; i < stopCount; i++) {
                    if (t <= stops[i].position.x) {
                        float span = stops[i].position.x - stops[i - 1].position.x;
                        return mix(
                            stops[i - 1].color,
                            stops[i].color,
                            span > 0.0 ? clamp((t - stops[i - 1].position.x) / span, 0.0, 1.0) : 1.0
                        );
                    }

                    c = stops[i].color;
                }

                return c;
            }

            void main() {
                if (paintMode == 3 || paintMode == 4) {
                    vec2 uv = localPoint;

                    if (paintMode == 4) {
                        vec2 q = (brushMapping * vec4(localPoint, 0, 1)).xy;
                        vec2 halfPixel = min(vec2(.5) / brushImageSize, brushSource.zw * .5);
                        uv = clamp(
                            brushSource.xy + q / brushImageSize,
                            brushSource.xy + halfPixel,
                            brushSource.xy + brushSource.zw - halfPixel
                        );

                        if (brushFlip)
                            uv.y = 1.0 - uv.y;
                    }

                    vec4 c = texture(imageTexture, uv);

                    if (dot(blurStep, blurStep) > 0.0) {
                        c *= 0.2270270270;
                        c += (texture(imageTexture, uv + blurStep) + texture(imageTexture, uv - blurStep)) * 0.1945945946;
                        c += (texture(imageTexture, uv + 2.0 * blurStep) + texture(imageTexture, uv - 2.0 * blurStep)) * 0.1216216216;
                        c += (texture(imageTexture, uv + 3.0 * blurStep) + texture(imageTexture, uv - 3.0 * blurStep)) * 0.0540540541;
                        c += (texture(imageTexture, uv + 4.0 * blurStep) + texture(imageTexture, uv - 4.0 * blurStep)) * 0.0162162162;
                    }

                    result = vec4(
                        (imagePremultiplied ? c.rgb : c.rgb * c.a) * baseColor.rgb * baseColor.a,
                        c.a * baseColor.a
                    );
                    return;
                }

                vec4 c = vertexColors ? paintColor : baseColor;

                if (paintMode == 1) {
                    vec2 d = gradientTo - gradientFrom;
                    float q = dot(d, d);
                    c = gradient(q > 0.0 ? clamp(dot(localPoint - gradientFrom, d) / q, 0.0, 1.0) : 0.0);
                }

                if (paintMode == 2)
                    c = gradient(clamp(length(localPoint - gradientFrom) / gradientRadius, 0.0, 1.0));

                result = vec4(c.rgb * c.a, c.a);
            }
        """.trimIndent()
    }
}
