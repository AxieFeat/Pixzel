package pixzel

/**
 * Preserves the first input failure and all distinct later failures while mandatory cleanup continues.
 */
internal class UiInputFailures {

    private var failure: Throwable? = null

    /**
     * Attempt one cleanup or delivery operation without suppressing a later required operation.
     */
    fun capture(action: () -> Unit) {
        try {
            action()
        } catch (error: Throwable) {
            val previous = failure
            if (previous == null) failure = error else if (previous !== error) previous.addSuppressed(error)
        }
    }

    /**
     * Rethrow the original failure after all required operations have been attempted.
     */
    fun rethrow() {
        failure?.let { throw it }
    }
}
