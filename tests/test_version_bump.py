import os
from pathlib import Path
import subprocess
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "scripts/version_bump.sh"
VERSION = b"# App\r\nversion.app=0099\r\nversion.major=7\r\nversion.app.extra=800"
ENVIRONMENT = {
    **os.environ,
    "GIT_AUTHOR_NAME": "Version Test",
    "GIT_AUTHOR_EMAIL": "test@example.invalid",
    "GIT_COMMITTER_NAME": "Version Test",
    "GIT_COMMITTER_EMAIL": "test@example.invalid",
    "GIT_CONFIG_NOSYSTEM": "1",
    "GIT_CONFIG_GLOBAL": os.devnull,
    "GIT_TERMINAL_PROMPT": "0",
}


class VersionBumpTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.remote = self.root / "remote.git"
        self.work = self.root / "work"
        self.git("init", "--bare", "--initial-branch=main", self.remote, cwd=self.root)
        self.git("clone", self.remote, self.work, cwd=self.root)
        self.version = self.work / "version.properties"
        self.version.write_bytes(VERSION)
        self.git("add", "version.properties")
        self.git("commit", "-m", "Initial versions")
        self.git("push", "origin", "main")
        self.original = self.head()

    def git(self, *args, cwd=None):
        return subprocess.run(
            ["git", *map(os.fspath, args)], cwd=cwd or self.work,
            env=ENVIRONMENT, capture_output=True, check=True, text=True,
        ).stdout.strip()

    def head(self):
        return self.git("rev-parse", "HEAD")

    def remote_head(self):
        return self.git("--git-dir", self.remote, "rev-parse", "refs/heads/main")

    def bump(self, *args):
        return subprocess.run(
            ["bash", str(SCRIPT), *args], cwd=self.work, env=ENVIRONMENT,
            text=True, capture_output=True, check=False,
        )

    def assert_rejected(self, result, message):
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(message, result.stderr)
        self.assertEqual(self.head(), self.original)
        self.assertEqual(self.remote_head(), self.original)

    def test_default_bump_is_decimal_and_preserves_every_other_byte(self):
        result = self.bump()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.version.read_bytes(), VERSION.replace(b"version.app=0099", b"version.app=100"))
        self.assertEqual(self.head(), self.remote_head())
        self.assertEqual(self.git("log", "-1", "--format=%s"), "Version bump to `100`")

    def test_custom_property_with_different_key_length(self):
        result = self.bump("version.major")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.version.read_bytes(), VERSION.replace(b"version.major=7", b"version.major=8"))
        self.assertEqual(self.head(), self.remote_head())

    def test_dirty_tracked_and_untracked_files_are_not_discarded(self):
        changed = VERSION + b"\n# local edit\n"
        self.version.write_bytes(changed)
        self.assert_rejected(self.bump(), "Working tree is not clean")
        self.assertEqual(self.version.read_bytes(), changed)
        self.git("checkout", "--", "version.properties")
        untracked = self.work / "local-note.txt"
        untracked.write_text("A local note")
        self.assert_rejected(self.bump(), "Working tree is not clean")
        self.assertEqual(untracked.read_text(), "A local note")

    def test_staged_changes_are_not_discarded(self):
        changed = VERSION + b"\n# staged edit\n"
        self.version.write_bytes(changed)
        self.git("add", "version.properties")
        self.assert_rejected(self.bump(), "Working tree is not clean")
        self.assertEqual(self.version.read_bytes(), changed)
        self.assertIn("staged edit", self.git("diff", "--cached"))

    def test_refuses_wrong_branch_and_detached_head(self):
        self.git("checkout", "-b", "feature")
        self.assert_rejected(self.bump(), "must be run on main")
        self.git("checkout", "--detach")
        self.assert_rejected(self.bump(), "must be run on main")

    def test_refuses_ahead_commits_without_pushing_them(self):
        self.git("commit", "--allow-empty", "-m", "Local work")
        ahead = self.head()
        result = self.bump()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("ahead of or diverged", result.stderr)
        self.assertEqual(self.head(), ahead)
        self.assertEqual(self.remote_head(), self.original)

    def test_fast_forwards_when_remote_has_advanced(self):
        other = self.root / "other"
        self.git("clone", self.remote, other, cwd=self.root)
        (other / "version.properties").write_bytes(VERSION.replace(b"version.app=0099", b"version.app=105"))
        self.git("add", "version.properties", cwd=other)
        self.git("commit", "-m", "Remote change", cwd=other)
        self.git("push", "origin", "main", cwd=other)
        result = self.bump()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn(b"version.app=106", self.version.read_bytes())
        self.assertEqual(self.head(), self.remote_head())

    def test_missing_and_non_numeric_properties_leave_file_unchanged(self):
        for key in ("version.missing", "version.*"):
            with self.subTest(key=key):
                result = self.bump(key)
                self.assertNotEqual(result.returncode, 0)
                self.assertEqual(self.version.read_bytes(), VERSION)
                self.assertEqual(self.head(), self.original)
                self.assertEqual(self.remote_head(), self.original)

    def test_duplicate_property_is_rejected(self):
        duplicate = VERSION + b"\nversion.app=4\n"
        self.version.write_bytes(duplicate)
        self.git("add", "version.properties")
        self.git("commit", "-m", "Duplicate property fixture")
        self.git("push", "origin", "main")
        self.original = self.head()
        self.assert_rejected(self.bump(), "exactly one occurrence")
        self.assertEqual(self.version.read_bytes(), duplicate)

    def test_non_numeric_value_is_rejected(self):
        invalid = VERSION.replace(b"version.app=0099", b"version.app=1.2")
        self.version.write_bytes(invalid)
        self.git("add", "version.properties")
        self.git("commit", "-m", "Non-numeric fixture")
        self.git("push", "origin", "main")
        self.original = self.head()
        self.assert_rejected(self.bump(), "unsigned decimal integer")
        self.assertEqual(self.version.read_bytes(), invalid)


if __name__ == "__main__":
    unittest.main()
