package pixzel.arc.graphics

internal const val DEFAULT_TARGET_BYTES = 512L * 1024 * 1024
internal const val DEFAULT_MESH_BYTES = 32L * 1024 * 1024

/**
 * Render-session settings shared by all surfaces of one UI.
 * Select the embedded shader profile for OpenGL ES.
 */
data class ArcUiOptions(
    val supersampling: Int = 2,
    val embedded: Boolean = false,
    val targetBudgetBytes: Long = DEFAULT_TARGET_BYTES,
    val meshBudgetBytes: Long = DEFAULT_MESH_BYTES,
) {
    init {
        require(supersampling in 1..4)
        require(targetBudgetBytes > 0)
        require(meshBudgetBytes > 0)
    }
}
