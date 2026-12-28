"""Negative mutation controls for the publication guard; they never execute Gradle or upload."""
import unittest

from verify_local_layout import read, verify_arc_resolution_scope, verify_detekt_target, verify_remote_boundary


class DetektToolchainBoundaryTest(unittest.TestCase):
    def setUp(self):
        self.convention = read("build-logic/src/main/kotlin/pixzel.detekt.gradle.kts")
        self.base = read("build-logic/src/main/kotlin/pixzel.base.gradle.kts")
        self.metadata = read("gradle.properties")

    def test_separate_detekt_and_application_targets(self):
        verify_detekt_target(self.convention, self.base, self.metadata)

    def test_rejects_jvm25_detekt_and_application_downgrade(self):
        with self.assertRaises(ValueError):
            verify_detekt_target(self.convention.replace('jvmTarget = "21"', 'jvmTarget = "25"'),
                                 self.base, self.metadata)
        with self.assertRaises(ValueError):
            verify_detekt_target(self.convention, self.base, self.metadata.replace("javaVersion=25", "javaVersion=21"))


class ArcResolutionCatalogScopeTest(unittest.TestCase):
    def setUp(self):
        self.convention = read("build-logic/src/main/kotlin/pixzel.verification.gradle.kts")

    def test_project_catalog_is_captured_before_task_action(self):
        verify_arc_resolution_scope(self.convention)

    def test_rejects_the_original_task_extension_receiver(self):
        original = self.convention.replace(
            'val arcCatalog = rootProject.extensions.getByType<VersionCatalogsExtension>().named("libs")\n\n', ""
        ).replace(
            '        val version = if (mode == "local") arcCatalog.findVersion("arc").get().requiredVersion',
            '        val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")\n'
            '        val version = if (mode == "local") catalog.findVersion("arc").get().requiredVersion'
        )
        with self.assertRaises(ValueError):
            verify_arc_resolution_scope(original)

    def test_rejects_bypassed_actual_version_or_classpath_guard(self):
        with self.assertRaises(ValueError):
            verify_arc_resolution_scope(self.convention.replace(
                "check(resolved.all { it.version == version })", "check(true)"))
        with self.assertRaises(ValueError):
            verify_arc_resolution_scope(self.convention.replace(
                '"testRuntimeClasspath"', '"wrongRuntimeClasspath"'))


class RemotePublicationBoundaryTest(unittest.TestCase):
    def setUp(self):
        self.publishing = read("build-logic/src/main/kotlin/pixzel.publishing.gradle.kts")
        self.workflow = read(".github/workflows/publish.yml")

    def test_selected_destinations(self):
        verify_remote_boundary(self.publishing, self.workflow)

    def test_rejects_unconditional_repository(self):
        for marker in ("if (github)", "if (reposilite)"):
            with self.subTest(marker=marker), self.assertRaises(ValueError):
                verify_remote_boundary(self.publishing.replace(marker, "if (remote)"), self.workflow)

    def test_rejects_aggregate_tasks(self):
        with self.assertRaises(ValueError):
            verify_remote_boundary(self.publishing.replace("requested.all { it in githubTasks || it in reposiliteTasks }",
                                                           "requested.isNotEmpty()"), self.workflow)
        with self.assertRaises(ValueError):
            verify_remote_boundary(self.publishing, self.workflow.replace(
                '-PpublishRemote=true "${tasks[@]}"', "-PpublishRemote=true publish"))

    def test_rejects_wrong_repository_secret_or_url(self):
        with self.assertRaises(ValueError):
            verify_remote_boundary(self.publishing.replace("GITHUB_TOKEN", "REPOSILITE_TOKEN"), self.workflow)
        with self.assertRaises(ValueError):
            verify_remote_boundary(self.publishing.replace("https://repo.arial.su/$channel", "https://other.invalid/$channel"),
                                   self.workflow)

    def test_rejects_implicit_destination_and_automatic_trigger(self):
        with self.assertRaises(ValueError):
            verify_remote_boundary(self.publishing, self.workflow.replace(
                "github) tasks+=(publishAllPublicationsToGitHubPackagesRepository) ;;",
                "github) tasks+=(publishAllPublicationsToReposiliteRepository) ;;"))
        with self.assertRaises(ValueError):
            verify_remote_boundary(self.publishing, self.workflow.replace("  workflow_dispatch:", "  push:\n  workflow_dispatch:"))


if __name__ == "__main__":
    unittest.main()
