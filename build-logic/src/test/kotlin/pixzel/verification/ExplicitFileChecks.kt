package pixzel.verification

import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Neutral file and class names cannot conceal a forbidden signature in a declared JAR.
 */
internal object ExplicitFileChecks {

    fun verify(root: Path) {
        val generic = archiveClass(root, "neutral.jar", "Generic")
        val owner = archiveClass(root, "library.jar", "Invoke")
        val good = archiveClass(root, "independent.jar", "Prose")
        val neutralArc = archiveClass(root, "adapter-api.jar", "Safe")
        val backend = archiveClass(root, "library-two.jar", "HiddenBackend")
        val binary = archive(root, "support.jar", "lib/sample.so.1", byteArrayOf())
        val hardware = archiveClass(root, "hardware.jar", "Hardware")

        for (role in BoundaryRole.entries) {
            reject(generic, role, "org.lwjgl.Raw")
            reject(owner, role, "org.lwjgl.Raw")
            reject(binary, role, "Direct native file dependency")
            reject(hardware, role, "oshi.SystemInfo")
            ConsumerClasses.verifyExplicitFile(good.toFile(), role)
        }

        ConsumerClasses.verifyExplicitFile(neutralArc.toFile(), BoundaryRole.ADAPTER)
        reject(neutralArc, BoundaryRole.INDEPENDENT, "arc.graphics.RenderContext")
        reject(backend, BoundaryRole.DEMO, "arc.font.BackendFace", setOf("arc.font.BackendFace"))
    }

    private fun reject(file: Path, role: BoundaryRole, message: String, owners: Set<String> = emptySet()) {
        val failure = runCatching { ConsumerClasses.verifyExplicitFile(file.toFile(), role, owners) }.exceptionOrNull()
        check(failure is IllegalStateException && message in failure.message.orEmpty()) {
            "Expected $message for ${file.fileName}, observed $failure"
        }
    }

    private fun archiveClass(root: Path, file: String, type: String): Path {
        val entry = "fixture/$type.class"

        return archive(root, file, entry, Files.readAllBytes(root.resolve(entry)))
    }

    private fun archive(root: Path, file: String, name: String, bytes: ByteArray): Path {
        val target = root.resolve(file)
        ZipOutputStream(Files.newOutputStream(target)).use { output ->
            output.putNextEntry(ZipEntry(name))
            output.write(bytes)
            output.closeEntry()
        }

        return target
    }
}
