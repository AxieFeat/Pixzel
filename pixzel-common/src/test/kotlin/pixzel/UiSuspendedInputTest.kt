package pixzel

import org.junit.jupiter.api.Test
import pixzel.input.Key
import pixzel.input.KeyAction
import pixzel.input.KeyEvent
import pixzel.input.PointerAction
import pixzel.input.PointerEvent
import pixzel.input.WheelEvent
import pixzel.input.WindowFocus
import pixzel.surface.Vec2
import kotlin.time.Duration

/**
 * A suspended viewport can retain raw input observations but cannot recreate geometric gestures.
 */
class UiSuspendedInputTest {

    @Test
    fun suspendedFramesRefuseCapture() {
        UiSuspendedInputFixture().use { fixture ->
            val host = fixture.host
            val ui = fixture.ui
            val inside = fixture.inside
            host.queue(PointerEvent(PointerAction.DOWN, inside))
            ui.frame(Duration.ZERO)
            check(fixture.downs == 1 && fixture.button.state.pressed && ui.capturedPointers.isNotEmpty())

            host.resize(400, 300, 0, 0)
            check(host.metrics.logicalSize.width > 0f && !host.metrics.drawable)
            host.queue(PointerEvent(PointerAction.UP, inside))
            host.queue(PointerEvent(PointerAction.DOWN, inside))
            host.queue(WheelEvent(inside, Vec2(0f, 1f)))
            ui.frame(Duration.ZERO)
            check(ui.lifecycle == UiLifecycle.SUSPENDED)
            fixture.expectWithdrawn()

            host.queue(PointerEvent(PointerAction.UP, inside))
            host.queue(PointerEvent(PointerAction.DOWN, inside))
            host.queue(PointerEvent(PointerAction.UP, inside))
            host.queue(PointerEvent(PointerAction.MOVE, Vec2(390f, 290f)))
            ui.frame(Duration.ZERO)
            fixture.expectWithdrawn()

            host.resize(400, 300)
            ui.frame(Duration.ZERO)
            check(ui.lifecycle == UiLifecycle.ACTIVE && !fixture.button.state.hovered)
            host.queue(PointerEvent(PointerAction.DOWN, inside))
            host.queue(PointerEvent(PointerAction.UP, inside))
            ui.frame(Duration.ZERO)
            fixture.expectFreshClick()
        }
    }

    @Test
    fun directDrainClearsCapture() {
        UiSuspendedInputFixture().use { fixture ->
            val host = fixture.host
            val ui = fixture.ui
            val inside = fixture.inside
            host.queue(PointerEvent(PointerAction.DOWN, inside))
            host.drainEvents()
            check(ui.capturedPointers.isNotEmpty() && fixture.button.state.pressed)
            check(ui.focus.focused === fixture.button)

            host.resize(400, 300, 0, 0)
            host.queue(WheelEvent(inside, Vec2(0f, 1f)))
            host.drainEvents()
            fixture.expectWithdrawn()

            host.queue(PointerEvent(PointerAction.UP, inside))
            host.queue(PointerEvent(PointerAction.DOWN, inside))
            host.queue(PointerEvent(PointerAction.UP, inside))
            host.queue(KeyEvent(Key.C, KeyAction.DOWN))
            host.queue(KeyEvent(Key.C, KeyAction.UP))
            host.queue(WindowFocus(false))
            host.drainEvents()
            fixture.expectWithdrawn()
            check(fixture.keys == 2 && ui.focus.focused == null)

            host.resize(400, 300)
            host.queue(WindowFocus(true))
            host.queue(PointerEvent(PointerAction.DOWN, inside))
            host.queue(PointerEvent(PointerAction.UP, inside))
            host.drainEvents()
            fixture.expectFreshClick()
        }
    }
}
