"""Configuration generation tests use only disposable directories."""
import importlib.util
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("setup_local", Path(__file__).with_name("setup-local.py"))
setup = importlib.util.module_from_spec(spec)
spec.loader.exec_module(setup)


class SetupTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        for relative in ["backend/planogram-backend/.env.example", "backend/ai-worker/.env.example",
                         "backend/planogram-backend/database/schema.sql",
                         "backend/planogram-backend/docker-compose.local.example.yml"]:
            target = self.root / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text((setup.ROOT / relative).read_text())

    def test_fresh_setup_shares_credentials_and_uses_development_database(self):
        self.assertEqual(len(setup.initialize(self.root)), 4)
        backend = setup.read_properties(self.root / "backend/planogram-backend/.env")
        worker = setup.read_properties(self.root / "backend/ai-worker/.env")
        self.assertEqual(backend["AI_CALLBACK_SECRET"], worker["AI_CALLBACK_SECRET"])
        self.assertGreaterEqual(len(worker["AI_CALLBACK_SECRET"]), 32)
        self.assertEqual(backend["MARIADB_PASSWORD"], backend["CANONICAL_MARIADB_PASSWORD"])
        self.assertIn("USE retailvision_dev;", (self.root / "backend/planogram-backend/database/schema.local.sql").read_text())
        self.assertFalse(any(value.startswith("<") for value in backend.values()))

    def test_rerun_preserves_every_generated_file_and_secret(self):
        paths = setup.initialize(self.root)
        before = {path: path.read_bytes() for path in paths}
        self.assertEqual(setup.initialize(self.root), [])
        self.assertEqual(before, {path: path.read_bytes() for path in paths})

    def test_mismatch_is_reported_without_overwriting_owner_files(self):
        setup.initialize(self.root)
        worker = self.root / "backend/ai-worker/.env"
        owner = "AI_CALLBACK_SECRET=" + "different-owner-value-" * 3 + "\n"
        worker.write_text(owner)
        with self.assertRaisesRegex(ValueError, "secrets differ"):
            setup.initialize(self.root)
        self.assertEqual(worker.read_text(), owner)


if __name__ == "__main__":
    unittest.main()
