package pixzel.component.value

import pixzel.component.AbstractElement
import pixzel.component.Invalidation
import pixzel.component.RangedValue
import pixzel.resource.Subscription
import kotlin.math.round

internal abstract class SimpleRangedElement(id: String) : AbstractElement(id), RangedValue {

    private var lower = MIN_FRACTION
    private var upper = MAX_FRACTION
    private var interval = CONTINUOUS
    private var current = MIN_FRACTION
    private val listeners = linkedMapOf<Any, (Float) -> Unit>()

    override var min: Float
        get() = lower
        set(value) {
            setRange(value, upper)
        }

    override var max: Float
        get() = upper
        set(value) {
            setRange(lower, value)
        }

    override var step: Float
        get() = interval
        set(value) {
            require(value.isFinite() && value >= CONTINUOUS) { INVALID_STEP }
            if (interval == value) return

            invalidate(Invalidation.SEMANTICS)
            interval = value
            this.value = current
        }

    override var value: Float
        get() = current
        set(value) {
            require(value.isFinite()) { INVALID_VALUE }
            val resolved = resolve(value.toDouble())
            if (current == resolved) return

            invalidate(Invalidation.SEMANTICS)
            current = resolved
            refreshSemantics()

            // A callback may close its subscription or dispose the element during delivery.
            for ((token, listener) in listeners.toList()) {
                if (!isDisposed && listeners[token] === listener) {
                    listener(resolved)
                }
            }
        }

    protected val fraction: Float
        get() {
            if (upper == lower) return MIN_FRACTION

            // The difference between two finite Float endpoints can overflow a Float.
            return ((current.toDouble() - lower) / (upper.toDouble() - lower)).toFloat().coerceIn(MIN_FRACTION, MAX_FRACTION)
        }

    protected val increment: Double
        get() = if (interval > CONTINUOUS) interval.toDouble() else (upper.toDouble() - lower) / DEFAULT_STEPS

    override fun setRange(min: Float, max: Float) {
        require(min.isFinite() && max.isFinite() && min <= max) { INVALID_RANGE }
        if (lower == min && upper == max) return

        invalidate(Invalidation.SEMANTICS)
        lower = min
        upper = max
        value = current
        refreshSemantics()
    }

    override fun onValueChange(handler: (Float) -> Unit): Subscription {
        invalidate(Invalidation.INPUT)
        val token = Any()
        listeners[token] = handler

        return Subscription { listeners.remove(token) }
    }

    override fun close() {
        if (isDisposed) return

        listeners.clear()
        super.close()
    }

    protected fun moveValue(delta: Double) {
        value = (current.toDouble() + delta).coerceIn(lower.toDouble(), upper.toDouble()).toFloat()
    }

    protected fun setFraction(fraction: Float) {
        value = (lower.toDouble() + (upper.toDouble() - lower) * fraction.coerceIn(MIN_FRACTION, MAX_FRACTION)).toFloat()
    }

    protected open fun refreshSemantics() {
        semantics = semantics.copy(value = current.toString())
    }

    private fun resolve(value: Double): Float {
        // Preserve the endpoints even when the interval does not evenly divide the range.
        if (value <= lower) return lower
        if (value >= upper) return upper

        val snapped = if (interval == CONTINUOUS) value else lower + round((value - lower) / interval) * interval

        return snapped.coerceIn(lower.toDouble(), upper.toDouble()).toFloat()
    }

    private companion object {

        const val CONTINUOUS = 0f
        const val MIN_FRACTION = 0f
        const val MAX_FRACTION = 1f
        const val DEFAULT_STEPS = 100
        const val INVALID_STEP = "Step must be finite and nonnegative"
        const val INVALID_VALUE = "Value must be finite"
        const val INVALID_RANGE = "Range must have finite bounds and min <= max"
    }
}
