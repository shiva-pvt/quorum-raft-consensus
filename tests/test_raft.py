"""Compiles and verifies Java RaftNode election safety and quorum commit invariants."""

from pathlib import Path
import subprocess
import tempfile
import unittest


class TestQuorumRaft(unittest.TestCase):
    def test_election_and_quorum_commit_invariants(self) -> None:
        root = Path(__file__).resolve().parent.parent
        src = root / "src" / "dev" / "shiva" / "quorum" / "RaftNode.java"
        with tempfile.TemporaryDirectory() as tmpdir:
            subprocess.run(["javac", "-d", tmpdir, str(src)], check=True)
            out = subprocess.check_output(
                ["java", "-cp", tmpdir, "dev.shiva.quorum.RaftNode"],
                text=True,
            ).strip()
        self.assertIn("QUORUM_VERIFIED term=1 role=LEADER commitIndex=0", out)
        self.assertIn("stepDown=true", out)
        self.assertIn("termGuard=true", out)


if __name__ == "__main__":
    unittest.main()
