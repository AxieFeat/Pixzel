package pixzel

import org.junit.jupiter.api.Test
import pixzel.component.Painter
import pixzel.graphics.FrameInfo
import pixzel.graphics.RecordingBackend
import pixzel.graphics.UiBackend
import pixzel.input.PointerAction
import pixzel.input.PointerEvent
import pixzel.layout.ChildPlacement
import pixzel.layout.Constraints
import pixzel.layout.LayoutPlan
import pixzel.layout.LayoutPolicy
import pixzel.layout.unit.dp
import pixzel.platform.HostMetrics
import pixzel.platform.TestHost
import pixzel.platform.UiHost
import pixzel.surface.Insets
import pixzel.surface.Placement
import pixzel.surface.Rect
import pixzel.surface.Size
import pixzel.surface.Vec2
import pixzel.text.FixedFontTextService
import kotlin.time.Duration

/**
 * Exercises actual frame, input, layout and renderer lifecycle with deterministic host observations.
 */
class UiViewportConsistencyTest {

    @Test
    fun changingHostObservationsNeverMixFrameGeometry() {
        val delegate = TestHost.of()
        val observations = listOf(
            HostMetrics(Size(320f, 200f), Size(640f, 400f), Insets(10f, 4f, 12f, 6f), generation = 1),
            HostMetrics(Size(340f, 220f), Size(680f, 440f), Insets(20f, 8f, 14f, 10f), generation = 2),
            HostMetrics(Size(360f, 240f), Size(720f, 480f), generation = 3),
            HostMetrics(Size(400f, 260f), Size(1200f, 520f), Insets(24f, 12f, 8f, 4f), generation = 4)
        )
        var reads = 0
        val host = object : UiHost by delegate {
            override val metrics: HostMetrics
                get() = observations[(reads++).coerceAtMost(observations.lastIndex)]
        }
        val backend = RecordingBackend.of()
        val ui = ui(host, backend, FixedFontTextService.of(), UiSettings(uiScale = 2f))
        reads = 0

        ui.frame(Duration.ZERO)
        check(reads == 3 && backend.frames.isEmpty())
        ui.frame(Duration.ZERO)
        check(reads == 6 && backend.frames.size == 1)
        check(backend.lastFrame?.info == FrameInfo(Size(200f, 130f), Size(1200f, 520f), Vec2(6f, 4f), 4))
        check(ui.root.surface.bounds.size == Size(200f, 130f))
        check(ui.root.surface.contentBox == Rect(12f, 6f, 184f, 122f))
        ui.close()
    }

    @Test
    fun scaleChangeReprojectsLastHostPointerAndFreshInputUsesActualPlacement() {
        val host = TestHost.of(400, 300, 800, 600)
        val backend = RecordingBackend.of()
        val ui = ui(host, backend, FixedFontTextService.of())
        var clicks = 0
        val button = ui.components.button().apply {
            layout.width = 40.dp
            layout.height = 30.dp
            placement = Placement(offset = Vec2(100f, 80f))
            onClick { clicks++ }
        }
        ui.root.add(button)
        ui.frame(Duration.ZERO)
        host.queue(PointerEvent(PointerAction.MOVE, Vec2(110f, 90f)))
        ui.frame(Duration.ZERO)
        check(button.state.hovered)
        ui.root.frameUpdates.add {
            if (ui.settings.uiScale == 1f) ui.settings = ui.settings.copy(uiScale = 2f)
            false
        }

        ui.frame(Duration.ZERO)
        check(!button.state.hovered && ui.hitTest(Vec2(55f, 45f)) !== button)
        check(ui.root.surface.bounds.size == Size(200f, 150f))
        check(backend.lastFrame?.info?.pixelsPerDp == Vec2(4f, 4f))

        host.resize(Size(480f, 320f), Size(960f, 640f), Insets(20f, 10f, 6f, 4f))
        check(ui.hitTest(Vec2(115f, 90f)) === button)
        check(ui.root.surface.contentBox == Rect(10f, 5f, 227f, 153f))
        host.queue(PointerEvent(PointerAction.DOWN, Vec2(230f, 180f)))
        host.queue(PointerEvent(PointerAction.UP, Vec2(230f, 180f)))
        ui.frame(Duration.ZERO)
        check(clicks == 1 && button.state.hovered)
        ui.close()
    }

    @Test
    fun layoutCallbackSettlesSelectedScaleAndRootEnvironmentInvalidatesFixedChildCache() {
        val host = TestHost.of(320, 200)
        val backend = RecordingBackend.of()
        val ui = ui(host, backend, FixedFontTextService.of())
        val seen = mutableListOf<Size>()
        val parent = ui.components.surface()
        val child = ui.components.surface()
        parent.layout.width = 50.dp
        parent.layout.height = 40.dp
        val fixedChild = Size(20f, 20f)
        parent.layoutPolicy = LayoutPolicy { children, constraints, _ ->
            val measured = children.single().measure(Constraints.fixed(fixedChild))
            LayoutPlan(constraints.constrain(Size(50f, 40f)), listOf(ChildPlacement(measured, Vec2.ZERO)))
        }
        val base = child.layoutPolicy
        child.layoutPolicy = LayoutPolicy { children, constraints, environment ->
            check(constraints == Constraints.fixed(fixedChild))
            seen += environment.availableRoot
            if (ui.settings.uiScale == 1f) ui.settings = ui.settings.copy(uiScale = 2f)
            base.measure(children, constraints, environment)
        }
        parent.add(child)
        ui.root.add(parent)

        ui.frame(Duration.ZERO)
        check(seen.first() == Size(320f, 200f) && seen.last() == Size(160f, 100f))
        check(ui.statistics.layoutPasses >= 2 && backend.frames.size == 1)
        check(backend.lastFrame?.info?.logicalSize == Size(160f, 100f))
        val before = seen.size
        host.resize(360, 220)
        ui.frame(Duration.ZERO)
        check(seen.size > before && seen.last() == Size(180f, 110f))
        check(child.surface.bounds.size == fixedChild)
        ui.close()
    }

    @Test
    fun hostAndRendererChangesDuringPaintSkipSubmissionAndRecoverOnNextFrame() {
        val host = TestHost.of(320, 200)
        val recording = RecordingBackend.of()
        val backend = object : UiBackend by recording {
            override var resourceGeneration = 1L
        }
        val ui = ui(host, backend, FixedFontTextService.of())
        var changes = 0
        ui.root.background = Painter { _, _ ->
            when (changes++) {
                0 -> host.resize(Size(400f, 240f), Size(800f, 480f), Insets(12f, 6f, 10f, 4f))
                1 -> backend.resourceGeneration = 2
                else -> Unit
            }
        }

        ui.frame(Duration.ZERO)
        check(recording.frames.isEmpty())
        ui.frame(Duration.ZERO)
        check(recording.frames.isEmpty())
        ui.frame(Duration.ZERO)
        val frame = checkNotNull(recording.lastFrame)
        check(recording.frames.size == 1 && frame.sessionId == 2L)
        check(frame.info == FrameInfo(Size(400f, 240f), Size(800f, 480f), Vec2(2f, 2f), host.metrics.generation))
        check(ui.root.surface.contentBox == Rect(12f, 6f, 378f, 230f))
        ui.close()
    }

    @Test
    fun imeCaretSkipsDirtyGeometryAndUsesNextPlacedScale() {
        val delegate = TestHost.of(800, 600)
        val carets = mutableListOf<Rect>()
        val host = object : UiHost by delegate {
            override fun setImeCaret(bounds: Rect): Result<Unit> {
                carets += bounds
                return delegate.setImeCaret(bounds)
            }
        }
        val ui = ui(host, RecordingBackend.of(), FixedFontTextService.of())
        val field = ui.components.textField().apply { placement = Placement(offset = Vec2(90f, 80f)) }
        ui.root.add(field)
        ui.frame(Duration.ZERO)
        check(ui.focus.request(field))
        ui.frame(Duration.ZERO)
        val first = carets.single()
        ui.root.frameUpdates.add {
            if (ui.settings.uiScale == 1f) ui.settings = ui.settings.copy(uiScale = 2f)
            false
        }

        ui.frame(Duration.ZERO)
        check(carets.size == 2)
        check(carets.last() == Rect(first.x * 2, first.y * 2, first.width * 2, first.height * 2))
        ui.close()
    }
}
