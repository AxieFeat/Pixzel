"""Negative mutation controls for the publication guard; they never execute Gradle or upload."""
import unittest

from verify_local_layout import read, verify_remote_boundary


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
