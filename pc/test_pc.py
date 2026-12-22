"""Run: python3 pc/test_pc.py   (needs node for the window rules)"""
import importlib.machinery
import importlib.util
import json
import os
import subprocess
import tempfile
import unittest

here = os.path.dirname(os.path.abspath(__file__))
conf = tempfile.mkdtemp()
os.environ["XDG_CONFIG_HOME"] = conf
load = importlib.machinery.SourceFileLoader("lockedin_pc", os.path.join(here, "lockedin-pc"))
pc = importlib.util.module_from_spec(importlib.util.spec_from_loader("lockedin_pc", load))
load.exec_module(pc)


class Signed(unittest.TestCase):
    def test_same_as_the_phone(self):
        # The same numbers are in PcLinkTest.kt.
        key = pc.key_of("abcde-fghjk")
        self.assertEqual(key, "bb6ad2f62a792b915318ba90a7e576e907f85aac07834094d3b70e67b1289615")
        self.assertEqual(pc.seal(key, {"n": 5, "on": True}).decode(), '2bded3c9dc2379614bf00504c0ace4af869b2452cff36b9d4d6f75e7327195ea {"n":5,"on":true}\n')

    def test_messages(self):
        got = []
        key = pc.key_of("ABCDEFGHJK")
        self.assertIsNone(pc.answer(pc.seal(key, {"n": 1}), got.append))  # no phone yet
        pc.store({"key": key, "n": 0})
        back = pc.unseal(key, pc.answer(pc.seal(key, {"n": 7, "on": True, "left": 60, "from": "S25"}), got.append), True)
        self.assertTrue(back["ok"])
        old = pc.unseal(key, pc.answer(pc.seal(key, {"n": 7, "on": False}), got.append), True)
        self.assertEqual((old["ok"], old["last"]), (False, 7))  # the same line again does nothing
        self.assertIsNone(pc.answer(pc.seal(pc.key_of("ZZZZZZZZZZ"), {"n": 9}), got.append))
        self.assertIsNone(pc.answer(pc.seal(key, {"n": 9}, True), got.append))  # an answer is not a question
        self.assertIsNone(pc.answer(b"", got.append))
        self.assertIsNone(pc.answer(b"x" * 5000, got.append))
        self.assertEqual(len(got), 1)
        self.assertEqual(os.stat(pc.STATE).st_mode & 0o777, 0o600)
        self.assertEqual(pc.load()["phone"], "S25")


class Windows(unittest.TestCase):
    WORDS = ["youtube", "reddit", "x", "instagram", "tiktok", "facebook", "netflix", "twitch", "steam", "discord", "chess.com"]
    CASES = [
        ("(3) How to sleep - YouTube - Google Chrome", "google-chrome", "youtube"),
        ("YouTube — Mozilla Firefox", "firefox", "youtube"),
        ("Home / X - Google Chrome", "google-chrome", "x"),
        ("Someone on X: \"hello\" / X — Mozilla Firefox", "org.mozilla.firefox", "x"),
        ("Reddit - The heart of the internet - Google Chrome", "google-chrome", "reddit"),
        ("What is this? : r/whatisthis - Google Chrome", "google-chrome", "reddit"),
        ("(1) Instagram • Direct - Google Chrome", "google-chrome", "instagram"),
        ("name | TikTok - Brave", "brave-browser", "tiktok"),
        ("Portal 2 on Steam - Google Chrome", "google-chrome", "steam"),
        ("Play Chess Online - Chess.com - Google Chrome", "google-chrome", "chess.com"),
        ("Portal 2", "steam_app_620", "steam"),
        ("Friends - Discord", "com.discordapp.Discord", "discord"),
        # These must stay.
        ("how to block youtube on kde - Google Search - Google Chrome", "google-chrome", ""),
        ("YouTube notes.md - Kate", "org.kde.kate", ""),
        ("Solve for x - Khan Academy - Google Chrome", "google-chrome", ""),
        ("Build the YouTube app - T3 Code", "t3-code", ""),
        ("Steam engines - Wikipedia - Google Chrome", "google-chrome", ""),
        ("Biology chapter 4.pdf - Okular", "org.kde.okular", ""),
    ]

    def test_rules(self):
        js = pc.RULES + f"\nconst C = {json.dumps(self.CASES)}, W = {json.dumps(self.WORDS)};\nconsole.log(JSON.stringify(C.map(c => match(c[0], c[1], W))));"
        out = json.loads(subprocess.run(["node", "-e", js], capture_output=True, text=True, check=True).stdout)
        for (title, _, want), got in zip(self.CASES, out):
            self.assertEqual(got, want, title)


if __name__ == "__main__":
    unittest.main()
