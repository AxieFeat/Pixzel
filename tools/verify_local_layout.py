"""Check the local Maven migration source contracts without running Gradle or publishing."""
from pathlib import Path
import hashlib
import re
import tomllib

ROOT = Path(__file__).resolve().parents[1]
MODULES = {"pixzel-core", "pixzel-common", "pixzel-arc", "pixzel-test", "pixzel-samples", "pixzel-demo"}
PUBLISHED = {"pixzel-core", "pixzel-common", "pixzel-arc"}


def read(relative):
    return (ROOT / relative).read_text(encoding="utf-8")


def require(ok, text):
    if not ok:
        raise ValueError(text)


def verify_detekt_target(convention, base, metadata):
    require(re.search(r'tasks\.withType<Detekt>\(\)\.configureEach\s*\{\s*jvmTarget = "21"\s*\}', convention),
            "Detekt 1.23.8 must analyze JVM 21, not the application JVM 25 target")
    require("jvmToolchain(" in base and 'findProperty("javaVersion")' in base and "javaVersion=25" in metadata,
            "The application compile and test toolchain must remain JDK 25")


def verify_arc_resolution_scope(convention):
    marker = 'tasks.register("verifyArcResolution")'
    require(convention.count(marker) == 1, "Missing or duplicate Arc resolution verification task")
    declaration, task = convention.split(marker, 1)
    task = task.split("val verifyCodeStyle", 1)[0]
    require('val arcCatalog = rootProject.extensions.getByType<VersionCatalogsExtension>().named("libs")'
            in declaration and "VersionCatalogsExtension" not in task,
            "Capture the project version catalog outside the task action, never from Task.extensions")
    require('if (mode == "local") arcCatalog.findVersion("arc").get().requiredVersion' in task and
            'else providers.gradleProperty("arcVersion").get()' in task,
            "Arc resolution verification must use the pinned local or selected remote version")
    require('listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")' in task and
            "configuration.incoming.resolutionResult.allComponents" in task and
            "check(foreignArc.isEmpty())" in task and "check(resolved.all { it.version == version })" in task,
            "Arc resolution verification must retain all actual classpaths and identity/version guards")


def verify_remote_boundary(publishing, workflow):
    for marker in ('publishRemote").orElse("false")', "gradle.startParameter.taskNames",
                   "requested.all { it in githubTasks || it in reposiliteTasks }",
                   "aggregate publish is not allowed", "publishToMavenLocal",
                   "Remote Pixzel publications must use an explicitly published Arc dependency.",
                   "GitHubPackages", "Reposilite"):
        require(marker in publishing, "Publication convention missing: " + marker)
    require(publishing.count("if (github)") == 1 and publishing.count("if (reposilite)") == 1,
            "Remote repositories must be individually selected")
    github = publishing.split("if (github)", 1)[1].split("if (reposilite)", 1)[0]
    reposilite = publishing.split("if (reposilite)", 1)[1]
    require('name = "GitHubPackages"' in github and "GITHUB_TOKEN" in github and
            "REPOSILITE_TOKEN" not in github and "REPOSILITE_USERNAME" not in github and
            'requireNotNull(githubToken.orNull' in github,
            "GitHub credentials must belong only to selected GitHub publication")
    require('name = "Reposilite"' in reposilite and "REPOSILITE_TOKEN" in reposilite and
            "REPOSILITE_USERNAME" in reposilite and "GITHUB_TOKEN" not in reposilite and
            'requireNotNull(reposiliteToken.orNull' in reposilite and
            'url = uri("https://repo.arial.su/$channel")' in reposilite,
            "Reposilite credentials must belong only to selected Reposilite publication")
    require("workflow_dispatch:" in workflow and "inputs.publishRemote" in workflow and
            not re.search(r"^  (?:push|pull_request):", workflow, re.M),
            "Remote publication has an automatic trigger")
    for marker in ("          - github", "          - reposilite", "          - both",
                   "github) tasks+=(publishAllPublicationsToGitHubPackagesRepository) ;;",
                   "reposilite) tasks+=(publishAllPublicationsToReposiliteRepository) ;;",
                   "both) tasks+=(publishAllPublicationsToGitHubPackagesRepository publishAllPublicationsToReposiliteRepository) ;;",
                   ' -PpublishRemote=true "${tasks[@]}"'):
        require(marker in workflow, "Wrong explicit publication dispatch: " + marker)
    require(not re.search(r"gradlew(?:\.bat)?\s+.*\bpublish\b", workflow),
            "Aggregate remote publication command is forbidden")


def main():
    settings = read("settings.gradle.kts")
    catalog = tomllib.loads(read("gradle/libs.versions.toml"))
    metadata = read("gradle.properties")
    require(set(re.findall(r'^project\("([a-z]+)"\)', settings, re.M)) ==
            {module.removeprefix("pixzel-") for module in MODULES}, "Normal settings lost a Pixzel module")
    require(re.findall(r'includeBuild\("([^"]+)"\)', settings) == ["build-logic"], "Foreign composite build")
    require("mavenLocal {" in settings and 'includeGroup("arc.engine")' in settings and "exclusiveContent" in settings,
            "Arc is not exclusively routed to the selected Maven repository")
    require(catalog["versions"]["arc"] == "1.0-layout-SNAPSHOT", "Unexpected Arc layout pin")
    require(catalog["versions"]["kotlin"] == "2.4.21" and "javaVersion=25" in metadata, "Toolchain mismatch")
    verify_detekt_target(read("build-logic/src/main/kotlin/pixzel.detekt.gradle.kts"),
                         read("build-logic/src/main/kotlin/pixzel.base.gradle.kts"), metadata)
    verify_arc_resolution_scope(read("build-logic/src/main/kotlin/pixzel.verification.gradle.kts"))
    require("group=pixzel.engine" in metadata and "version=0.1.0-layout-SNAPSHOT" in metadata, "Layout coordinates changed")
    require("org.lwjgl:" not in read("gradle/libs.versions.toml"), "Direct native artifact")

    wrapper = (ROOT / "gradle/wrapper/gradle-wrapper.jar").read_bytes()
    require(hashlib.sha256(wrapper).hexdigest() == "621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8",
            "Wrong reviewed Gradle wrapper JAR")
    reviewed = {
        "gradle/wrapper/gradle-wrapper.properties": "e76e8ccb3b50e48b81b6f1df09909d95dda3ce69c9e9166df2fcf4f237dd4cb5",
        "gradlew": "a5a5c199ba02189ae8c46a334223371a20599d9c298ef65e7540ede4a3f72d59",
        "gradlew.bat": "f17917f8dbe61182b149273ee78090fec1197442c3f38276af907bfa5190db16",
    }
    for name, digest in reviewed.items():
        require(hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == digest, "Changed reviewed wrapper input: " + name)
    properties = read("gradle/wrapper/gradle-wrapper.properties")
    require("gradle-9.9.4-bin.zip" in properties and
            "distributionSha256Sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b" in properties,
            "Unreviewed Gradle distribution")

    sources = 0
    tests = 0
    for module in sorted(MODULES):
        build = read(module + "/build.gradle.kts")
        require(('id("pixzel.publishing")' in build) == (module in PUBLISHED), "Wrong publication role: " + module)
        require("org.lwjgl:" not in build and "libs.lwjgl" not in build, "Direct raw native dependency: " + module)
        source = ROOT / module / "src"
        junit = False
        for file in sorted(source.rglob("*.kt")):
            text = file.read_text(encoding="utf-8")
            require(re.search(r"^package pixzel(?:\.|$)", text, re.M) is not None, "Unexpected package: " + str(file))
            require(not re.search(r"^import org\.lwjgl\.", text, re.M), "Raw backend direct import: " + str(file))
            if module not in {"pixzel-arc", "pixzel-demo"}:
                require(not re.search(r"^import arc\.", text, re.M), "Arc leaked into independent layer: " + str(file))
            if module == "pixzel-arc":
                require(not re.search(r"^import arc\.(?:gl|vk|window\.glfw)\.", text, re.M),
                        "Concrete technology leaked into adapter: " + str(file))
            require(not re.search(r"^[\t ]*/\*\*[^\r\n]*\*/", text, re.M), "Single-line KDoc: " + str(file))
            sources += 1
            if "test" in file.relative_to(source).parts and "import org.junit." in text:
                junit = True
                tests += 1
        if junit:
            require('id("pixzel.testing")' in build, "JUnit source module lacks shared testing convention: " + module)

    publishing = read("build-logic/src/main/kotlin/pixzel.publishing.gradle.kts")
    workflow = read(".github/workflows/publish.yml")
    verify_remote_boundary(publishing, workflow)
    verification = read(".github/workflows/verify.yml")
    require("push:" in verification and "pull_request:" in verification and
            not re.search(r"gradlew(?:\.bat)?\s+.*\bpublish(?:ToMavenLocal)?\b", verification), "Unexpected upload in verification")
    print(f"Verified {len(MODULES)} modules, {len(PUBLISHED)} publication roles, {sources} Kotlin sources, "
          f"{tests} JUnit-bearing files, exact wrapper and manual upload boundary. No Gradle or publication.")


if __name__ == "__main__":
    main()
