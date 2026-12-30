package pixzel.arc.platform

import arc.input.KeyCode
import arc.window.KeyAction
import arc.window.KeyModifiers
import arc.window.PointerBoundary
import arc.window.PointerButton
import arc.window.PointerMotion
import arc.window.PointerWheel
import arc.window.Window
import arc.window.WindowEvents
import java.lang.reflect.Proxy
import kotlin.time.Duration.Companion.nanoseconds
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import pixzel.input.InputEvent
import pixzel.input.PointerAction
import pixzel.input.PointerEvent
import pixzel.input.WheelEvent
import pixzel.surface.Vec2

class ArcUiHostPointerBoundaryTest {

    @Test
    fun `button before first motion supplies the last known boundary position`() {
        WindowEvents().use { events ->
            val host = ArcUiHost.of(window(events))
            val observed = ArrayList<InputEvent>()
            host.subscribe {
                observed.add(it)
                false
            }.use {
                events.enqueue(PointerButton(KeyCode.MOUSE_LEFT.id, KeyAction.PRESS, 19.25, 30.75,
                    KeyModifiers(shift = true), events.nextSequence(), 11L, 7L))
                events.enqueue(PointerBoundary(false, events.nextSequence(), 12L, 7L))
                events.enqueue(PointerBoundary(true, events.nextSequence(), 13L, 7L))
                host.drainEvents()

                val button = observed[0] as PointerEvent
                val left = observed[1] as PointerEvent
                val entered = observed[2] as PointerEvent
                assertEquals(PointerAction.DOWN, button.action)
                assertEquals(0, button.button)
                assertTrue(button.modifiers.shift)
                assertEquals(Vec2(19.25f, 30.75f), button.position)
                assertEquals(PointerAction.LEAVE, left.action)
                assertEquals(button.position, left.position)
                assertEquals(PointerAction.ENTER, entered.action)
                assertEquals(button.position, entered.position)
                assertEquals(listOf(1L, 2L, 3L), observed.map { it.sequence })
                assertEquals(listOf(11L.nanoseconds, 12L.nanoseconds, 13L.nanoseconds), observed.map { it.timestamp })
                assertEquals(listOf(host.hostId, host.hostId, host.hostId), observed.map { it.hostId })
            }
        }
    }

    @Test
    fun `fractional wheel replaces older motion position without altering its deltas`() {
        WindowEvents().use { events ->
            val host = ArcUiHost.of(window(events))
            val observed = ArrayList<InputEvent>()
            host.subscribe {
                observed.add(it)
                false
            }.use {
                events.enqueue(PointerMotion(2.0, 3.0, events.nextSequence(), 11L, 7L))
                events.enqueue(PointerWheel(41.5, 62.25, 0.375, -1.25, events.nextSequence(), 12L, 7L))
                events.enqueue(PointerBoundary(false, events.nextSequence(), 13L, 7L))
                host.drainEvents()

                val motion = observed[0] as PointerEvent
                val wheel = observed[1] as WheelEvent
                val boundary = observed[2] as PointerEvent
                assertEquals(Vec2(2f, 3f), motion.position)
                assertEquals(Vec2(41.5f, 62.25f), wheel.position)
                assertEquals(Vec2(0.375f, -1.25f), wheel.delta)
                assertEquals(PointerAction.LEAVE, boundary.action)
                assertEquals(wheel.position, boundary.position)
                assertEquals(listOf(1L, 2L, 3L), observed.map { it.sequence })
                assertEquals(13L.nanoseconds, boundary.timestamp)
                assertEquals(host.hostId, boundary.hostId)
            }
        }
    }

    @Test
    fun `unmapped button contributes position without inventing a press`() {
        WindowEvents().use { events ->
            val host = ArcUiHost.of(window(events))
            val observed = ArrayList<InputEvent>()
            host.subscribe {
                observed.add(it)
                false
            }.use {
                events.enqueue(PointerButton(Int.MAX_VALUE, KeyAction.PRESS, 21.0, 32.5,
                    KeyModifiers(), events.nextSequence(), 11L, 7L))
                events.enqueue(PointerBoundary(true, events.nextSequence(), 12L, 7L))
                host.drainEvents()

                val boundary = observed.single() as PointerEvent
                assertEquals(PointerAction.ENTER, boundary.action)
                assertEquals(Vec2(21f, 32.5f), boundary.position)
                assertEquals(2L, boundary.sequence)
                assertEquals(12L.nanoseconds, boundary.timestamp)
            }
        }
    }

    private fun window(events: WindowEvents): Window =
        Proxy.newProxyInstance(Window::class.java.classLoader, arrayOf(Window::class.java)) { _, method, _ ->
            when (method.name) {
                "getEvents" -> events
                else -> error("Unexpected window method: ${method.name}")
            }
        } as Window
}
