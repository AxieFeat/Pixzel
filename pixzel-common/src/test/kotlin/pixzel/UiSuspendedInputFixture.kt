package pixzel

import pixzel.graphics.RecordingBackend
import pixzel.input.EventPhase
import pixzel.input.Key
import pixzel.input.KeyEvent
import pixzel.input.PointerAction
import pixzel.input.PointerEvent
import pixzel.input.WheelEvent
import pixzel.platform.TestHost
import pixzel.surface.Vec2
import pixzel.text.FixedFontTextService
import kotlin.time.Duration

/**
 * Actual initialized UI and ordered event counters shared by suspension lifecycle controls.
 */
internal class UiSuspendedInputFixture : AutoCloseable {

    val host = TestHost.of(400, 300)
    val ui = ui(host, RecordingBackend.of(), FixedFontTextService.of())
    val button = ui.components.button()
    val inside = Vec2(10f, 10f)
    var downs = 0
        private set
    var keys = 0
        private set
    private var cancellations = 0
    private var wheels = 0
    private var clicks = 0

    init {
        button.onClick { clicks++ }
        button.onEvent(EventPhase.TARGET) {
            when (val input = it.event) {
                is PointerEvent -> when (input.action) {
                    PointerAction.DOWN -> downs++
                    PointerAction.CANCEL -> cancellations++
                    else -> Unit
                }
                is WheelEvent -> wheels++
                is KeyEvent -> if (input.key == Key.C) keys++
                else -> Unit
            }
        }
        ui.root.add(button)
        ui.frame(Duration.ZERO)
    }

    /**
     * The old gesture was canceled once and no queued hidden gesture has reached the button.
     */
    fun expectWithdrawn() {
        check(cancellations == 1 && downs == 1)
        check(clicks == 0 && wheels == 0)
        check(ui.capturedPointers.isEmpty() && !button.state.pressed)
    }

    /**
     * Exactly one new genuine gesture has activated after the host becomes drawable again.
     */
    fun expectFreshClick() {
        check(downs == 2 && cancellations == 1 && clicks == 1)
        check(ui.capturedPointers.isEmpty() && !button.state.pressed)
    }

    override fun close() {
        ui.close()
    }
}
