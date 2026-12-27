package pixzel.verification

import java.nio.file.Files
import java.nio.file.Path
import javax.tools.ToolProvider
import kotlin.io.path.inputStream
import kotlin.io.path.writeText

/**
 * Compiles real classes so descriptors, signatures, control flow and constant-pool entries are exercised together.
 */
internal object ClassPolicyChecks {

    fun compileFixtures(root: Path) {
        val fixtures = mapOf(
            "oshi.SystemInfo" to "package oshi; public class SystemInfo {}",
            "fixture.Hardware" to "package fixture; public class Hardware { public oshi.SystemInfo leaked; }",
            "fixture.HardwareName" to "package fixture; public class HardwareName { String name() {return \"oshi.SystemInfo\";} }",
            "org.lwjgl.Raw" to "package org.lwjgl; public class Raw { public static void call() {} }",
            "arc.graphics.GraphicsDriver" to "package arc.graphics; public interface GraphicsDriver {}",
            "arc.DriverConfiguration" to "package arc; public class DriverConfiguration { public void graphics(arc.graphics.GraphicsDriver d) {} }",
            "arc.gl.OpenGL" to ("package arc.gl; public class OpenGL implements arc.graphics.GraphicsDriver { " +
                    "public static final OpenGL INSTANCE = new OpenGL(); }"),
            "arc.font.FontProvider" to "package arc.font; public interface FontProvider {}",
            "arc.font.NativeFontProvider" to ("package arc.font; public class NativeFontProvider { " +
                    "public static final NativeFontProvider INSTANCE = new NativeFontProvider(); " +
                    "public FontProvider of() { return null; } }"),
            "arc.font.BackendFace" to "package arc.font; public class BackendFace {}",
            "arc.graphics.RenderContext" to "package arc.graphics; public interface RenderContext {}",
            "arc.vk.Vulkan" to ("package arc.vk; public class Vulkan implements arc.graphics.GraphicsDriver { " +
                    "public static final Vulkan INSTANCE = new Vulkan(); }"),
            "fixture.Safe" to "package fixture; public class Safe { public arc.graphics.RenderContext context; }",
            "fixture.Invoke" to "package fixture; public class Invoke { private void use() { org.lwjgl.Raw.call(); } }",
            "fixture.Generic" to "package fixture; public class Generic { public java.util.List<org.lwjgl.Raw> leaked; }",
            "fixture.ArrayType" to "package fixture; public class ArrayType { public org.lwjgl.Raw[] leaked() {return null;} }",
            "fixture.ReflectiveName" to "package fixture; public class ReflectiveName { public String name() {return \"org.lwjgl.Raw\";} }",
            "fixture.Prose" to "package fixture; public class Prose { public String name() {return \"Docs mention org.lwjgl.Raw.\";} }",
            "fixture.DescriptorProse" to ("package fixture; public class DescriptorProse { String note() {" +
                    "return \"Docs use Lorg/lwjgl/Raw; in a signature.\";} }"),
            "fixture.Mixed" to ("package fixture; public record Mixed(java.util.List<arc.gl.OpenGL> names) { " +
                    "void select(arc.DriverConfiguration c) {" +
                    "c.graphics(arc.gl.OpenGL.INSTANCE);} }"),
            "fixture.Bootstrap" to ("package fixture; public class Bootstrap { public void select(arc.DriverConfiguration c) { " +
                    "c.graphics(arc.gl.OpenGL.INSTANCE); } }"),
            "fixture.DirectConditional" to ("package fixture; public class DirectConditional { " +
                    "public void choose(arc.DriverConfiguration c, boolean v) {" +
                    "c.graphics(v ? arc.gl.OpenGL.INSTANCE : arc.vk.Vulkan.INSTANCE); } }"),
            "fixture.StoredConditional" to ("package fixture; public class StoredConditional { arc.graphics.GraphicsDriver driver; " +
                    "void choose(boolean v) {" +
                    "driver = v ? arc.gl.OpenGL.INSTANCE : arc.vk.Vulkan.INSTANCE; } }"),
            "fixture.ReturnedConditional" to ("package fixture; public class ReturnedConditional { arc.graphics.GraphicsDriver choose(boolean v) {" +
                    "return v ? arc.gl.OpenGL.INSTANCE : arc.vk.Vulkan.INSTANCE; } }"),
            "fixture.WrongCallee" to ("package fixture; public class WrongCallee { void graphics(arc.graphics.GraphicsDriver d) {} " +
                    "void choose() {graphics(arc.gl.OpenGL.INSTANCE);} }"),
            "fixture.FontBootstrap" to ("package fixture; public class FontBootstrap { public arc.font.FontProvider open() { " +
                    "return arc.font.NativeFontProvider.INSTANCE.of(); } }"),
            "fixture.BackendField" to "package fixture; public class BackendField { public arc.gl.OpenGL driver; }",
            "fixture.BackendReturn" to "package fixture; public class BackendReturn { public arc.gl.OpenGL get() { return null; } }",
            "fixture.Stored" to ("package fixture; public class Stored { public arc.graphics.GraphicsDriver get() { " +
                    "return arc.gl.OpenGL.INSTANCE; } }"),
            "fixture.BackendLiteral" to "package fixture; public class BackendLiteral { public String name() {return \"arc.gl.OpenGL\";} }",
            "fixture.HiddenBackend" to "package fixture; public class HiddenBackend { public arc.font.BackendFace type; }",
        )
        val files = fixtures.map { (name, code) ->
            val file = root.resolve(name.replace('.', '/') + ".java")
            Files.createDirectories(file.parent)
            file.writeText(code)
            file.toString()
        }

        val compiler = checkNotNull(ToolProvider.getSystemJavaCompiler()) { "Run the fixture with a JDK" }
        val arguments = listOf("-d", root.toString(), "--release", "21", "-proc:none", "-g") + files
        check(compiler.run(null, null, null, *arguments.toTypedArray()) == 0) { "Could not compile control fixtures" }
    }

    fun verifyClasses(root: Path) {
        val backend = setOf("arc.font.BackendFace")
        for (name in listOf("Invoke", "Generic", "ArrayType", "ReflectiveName")) {
            check("org.lwjgl.Raw" in violations(root, name, BoundaryRole.DEMO, backend)) { "Missed $name" }
        }

        check(violations(root, "Hardware", BoundaryRole.DEMO, backend) == setOf("oshi.SystemInfo"))
        check(violations(root, "HardwareName", BoundaryRole.DEMO, backend) == setOf("oshi.SystemInfo"))
        check(violations(root, "Safe", BoundaryRole.ADAPTER, backend).isEmpty())
        check(violations(root, "Safe", BoundaryRole.INDEPENDENT, backend).isNotEmpty())
        check(violations(root, "Prose", BoundaryRole.DEMO, backend).isEmpty())
        check(violations(root, "DescriptorProse", BoundaryRole.DEMO, backend).isEmpty())
        check("arc.gl.OpenGL" in violations(root, "Mixed", BoundaryRole.DEMO, backend)) { "Record identity survived a legal bootstrap" }
        check(violations(root, "Bootstrap", BoundaryRole.DEMO, backend).isEmpty())
        check(violations(root, "Bootstrap", BoundaryRole.ADAPTER, backend).isNotEmpty())
        check("arc.font.BackendFace" in violations(root, "HiddenBackend", BoundaryRole.DEMO, backend))
        check(violations(root, "FontBootstrap", BoundaryRole.ADAPTER_TEST, backend).isEmpty())
        check(violations(root, "FontBootstrap", BoundaryRole.ADAPTER, backend).isNotEmpty())
        check(violations(root, "DirectConditional", BoundaryRole.DEMO, backend).isEmpty())
        for (name in listOf("StoredConditional", "ReturnedConditional")) {
            check(violations(root, name, BoundaryRole.DEMO, backend) == setOf("arc.gl.OpenGL", "arc.vk.Vulkan")) { "Missed $name" }
        }
        check("arc.gl.OpenGL" in violations(root, "WrongCallee", BoundaryRole.DEMO, backend))
        for (name in listOf("BackendField", "BackendReturn", "Stored", "BackendLiteral")) {
            check("arc.gl.OpenGL" in violations(root, name, BoundaryRole.DEMO, backend)) { "Missed bootstrap escape: $name" }
        }
    }

    private fun violations(root: Path, name: String, role: BoundaryRole, backend: Set<String>): Set<String> =
        root.resolve("fixture/$name.class").inputStream().use { stream ->
            ConsumerClasses.violations(stream, role, backend)
        }
}
