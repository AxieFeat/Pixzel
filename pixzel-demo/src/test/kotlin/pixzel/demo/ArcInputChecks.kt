package pixzel.demo

import arc.Application
import arc.ArcObjectProvider
import arc.ArcRuntime
import arc.gl.OpenGL
import arc.input.KeyCode
import arc.window.FocusEvent
import arc.window.KeyAction
import arc.window.KeyModifiers
import arc.window.PointerButton
import arc.window.defaultWindowDriver
import pixzel.arc.platform.ArcUiHost
import pixzel.input.PointerAction
import pixzel.input.PointerEvent

object ArcInputChecks {
    @JvmStatic
    fun main(args: Array<String>) {
        ArcObjectProvider.install()
        ArcObjectProvider.bootstrap()
        ArcRuntime.configure {
            window(defaultWindowDriver("glfw"))
            graphics(OpenGL)
        }
        val app = Application.find()
        app.init()
        try {
            app.window.isHidden = true
            val events = app.window.events
            val host = ArcUiHost.of(app.window)
            val count = events.listenerCount
            val observed = mutableListOf<Pair<Int, PointerAction>>()
            val listener = host.subscribe { event ->
                if (event !is PointerEvent) return@subscribe false
                observed.add(event.button to event.action)
                true
            }
            try {
                events.enqueue(FocusEvent(true, events.nextSequence(), 0, 1))
                val buttons = listOf(KeyCode.MOUSE_LEFT, KeyCode.MOUSE_RIGHT, KeyCode.MOUSE_MIDDLE, KeyCode.MOUSE_BACK, KeyCode.MOUSE_FORWARD)
                for ((index, key) in buttons.withIndex()) {
                    for (action in listOf(KeyAction.PRESS, KeyAction.RELEASE)) {
                        events.enqueue(PointerButton(key.id, action, 32.0, 48.0, KeyModifiers(), events.nextSequence(), 0, 1))
                        host.drainEvents()
                        check(!events.gameplayButtonDown(key.id))
                    }
                    check(observed.takeLast(2) == listOf(index to PointerAction.DOWN, index to PointerAction.UP))
                }
            } finally {
                listener.close()
            }
            check(events.listenerCount == count)
        } finally {
            app.close()
        }
    }
}
