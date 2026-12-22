"""Run: python3 pc/test_pc.py   (needs node for the window rules)"""
import importlib.machinery
import importlib.util
import json
import os
import subprocess
import tempfile
import time
import unittest
import urllib.error
import urllib.request

here = os.path.dirname(os.path.abspath(__file__))
conf = tempfile.mkdtemp()
os.environ["XDG_CONFIG_HOME"] = conf
os.environ["LOCKEDIN_PC_PORT"] = "48610"
load = importlib.machinery.SourceFileLoader("lockedin_pc", os.path.join(here, "lockedin-pc"))
pc = importlib.util.module_from_spec(importlib.util.spec_from_loader("lockedin_pc", load))
load.exec_module(pc)


VECTOR = "2 AAECAwQFBgcICQoLDA0OD7cvohdO2QTp89M4kicWVqktu6IFEyFRcPpCW2UpZ5QXGFkwhmKH5XFIsmK3zZpIUy6VUBA+WxOahXA="


class Signed(unittest.TestCase):
    def test_same_as_the_phone(self):
        # The same numbers are in PcLinkTest.kt.
        key = pc.key_of("abcde-fghjk")
        self.assertEqual(key, "bb6ad2f62a792b915318ba90a7e576e907f85aac07834094d3b70e67b1289615")
        self.assertEqual(pc.seal(key, {"n": 5, "on": True}).decode(), '2bded3c9dc2379614bf00504c0ace4af869b2452cff36b9d4d6f75e7327195ea {"n":5,"on":true}\n')

    def test_messages(self):
        got = []
        if os.path.exists(pc.STATE):
            os.remove(pc.STATE)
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


class Hidden(unittest.TestCase):
    KEY = "bb6ad2f62a792b915318ba90a7e576e907f85aac07834094d3b70e67b1289615"

    def test_same_as_the_phone(self):
        # The same line is in PcLineTest.kt.
        line = pc.hide(self.KEY, {"n": 5, "t": "Größe 🌍"}, nonce=bytes(range(16)))
        self.assertEqual(line.decode(), VECTOR + "\n")
        self.assertEqual(pc.show(self.KEY, line), {"n": 5, "t": "Größe 🌍"})

    def test_wrong_lines_are_nothing(self):
        line = pc.hide(self.KEY, {"n": 5, "t": "x" * 100})
        self.assertNotIn(b"xxxx", line)
        self.assertIsNone(pc.show(self.KEY, line, True))  # a question is not an answer
        self.assertIsNone(pc.show(pc.key_of("ZZZZZZZZZZ"), line))
        raw = bytearray(pc.base64.b64decode(line[2:]))
        raw[30] ^= 1
        self.assertIsNone(pc.show(self.KEY, b"2 " + pc.base64.b64encode(raw)))
        for bad in (b"2 ", b"2 ???", b"2 AAAA", b"2 " + b"A" * 80):
            self.assertIsNone(pc.show(self.KEY, bad))


class OnThePage(unittest.TestCase):
    def setUp(self):
        for f in (pc.STATE, pc.WAITING):
            if os.path.exists(f):
                os.remove(f)
        self.key = pc.key_of("ABCDEFGHJK")
        pc.store({"key": self.key, "n": 0, "phone": "S25"})
        self.page = pc.Page()
        self.n = 0

    def phone(self, **m):
        self.n += 1
        back = pc.answer(pc.hide(self.key, {"n": self.n, "on": False, **m}), lambda m: None, "test", self.page)
        return pc.show(self.key, back, True)

    def day(self, **more):
        return {"date": time.strftime("%Y-%m-%d"), "timer": {"on": False}, "list": [{"id": "task:a", "t": "Essay", "tick": True, "done": False}], "study": [], "decks": [], **more}

    def test_a_card_reaches_the_phone_one_time(self):
        self.assertIsNone(self.page.do({"op": "cards", "exam": "", "deck": "My cards", "cards": [{"f": " What? ", "b": "That"}]}))
        ops = self.phone(got=0, day=self.day())["ops"]
        self.assertEqual([(o["op"], o["f"], o["b"]) for o in ops], [("card", "What?", "That")])
        self.assertEqual(self.phone(got=0)["ops"], ops)  # the answer got lost: the same card again
        self.assertFalse(self.page.view()["cards"][0]["sent"])
        self.assertIsNotNone(self.page.do({"op": "undo", "i": ops[0]["i"]}))  # too late to take it back
        self.assertEqual(self.phone(got=ops[0]["i"])["ops"], [])
        self.assertTrue(self.page.view()["cards"][0]["sent"])

    def test_cards_survive_a_restart(self):
        self.page.do({"op": "cards", "cards": [{"f": "a", "b": "b"}, {"f": "c", "b": "d"}]})
        self.assertEqual(os.stat(pc.WAITING).st_mode & 0o777, 0o600)
        again = pc.Page()
        self.assertEqual([o["f"] for o in again.next()], ["a", "c"])
        self.assertEqual(again.token, self.page.token)

    def test_undo_and_wrong_cards(self):
        self.page.do({"op": "cards", "cards": [{"f": "a", "b": "b"}]})
        self.assertIsNone(self.page.do({"op": "undo", "i": self.page.ops[0]["i"]}))
        self.assertEqual((self.page.ops, self.page.cards), ([], []))
        for bad in ({"op": "cards", "cards": []}, {"op": "cards", "cards": [{"f": "a", "b": " "}]}, {"op": "start", "min": 999}, {"op": "tick", "id": "x"}, {}):
            self.assertIsNotNone(self.page.do(bad))
        self.assertEqual(self.page.ops, [])

    def test_ticks_show_at_once(self):
        self.phone(got=0, day=self.day())
        self.page.do({"op": "tick", "id": "task:a", "on": True})
        self.assertTrue(self.page.view()["day"]["list"][0]["done"])
        self.page.do({"op": "tick", "id": "task:a", "on": False})
        self.assertEqual([o["on"] for o in self.page.next()], [False])

    def test_an_old_start_never_locks_the_phone(self):
        self.page.do({"op": "start", "key": "task:a", "min": 25})
        self.assertEqual(self.page.next()[0]["min"], 25)
        self.page.ops[0]["at"] -= 200
        self.assertEqual(self.page.next(), [])
        self.assertEqual(self.page.ops, [])

    def test_the_clock_goes_on_between_messages(self):
        self.phone(got=0, day=self.day(timer={"on": True, "left": 100, "rest": 0, "total": 1500}))
        self.page.at -= 30
        self.assertIn(self.page.view()["day"]["timer"]["left"], (69, 70))
        self.page.at -= 100
        self.assertFalse(self.page.view()["day"]["timer"]["on"])
        self.page.day["date"] = "2020-01-01"
        self.assertIsNone(self.page.view()["day"])

    def test_the_big_answer_comes_in_parts(self):
        self.page.do({"op": "cards", "cards": [{"f": "q" * 300, "b": "a" * 300}] * 100})
        got, rounds = 0, 0
        while ops := self.phone(got=got)["ops"]:
            self.assertLess(len(json.dumps(ops)), 30_000)
            got, rounds = ops[-1]["i"], rounds + 1
        self.assertGreater(rounds, 3)
        self.assertEqual(self.page.ops, [])

    def test_only_this_pc_gets_in(self):
        pc.web(self.page)
        at = f"http://127.0.0.1:{pc.WEB}"

        def ask(path, body=None, **head):
            r = urllib.request.Request(at + path, json.dumps(body).encode() if body is not None else None, {k.replace("_", "-"): v for k, v in head.items()})
            try:
                with urllib.request.urlopen(r, timeout=5) as a:
                    return a.status, a.read()
            except urllib.error.HTTPError as e:
                with e:
                    return e.code, e.read()

        j = {"Content_Type": "application/json"}
        self.assertEqual(ask("/")[0], 200)
        self.assertEqual(ask("/albert.ttf")[0], 200)
        self.assertEqual(ask("/../state.json")[0], 404)
        self.assertEqual(ask("/", Host="evil.example")[0], 403)
        self.assertEqual(ask("/api/day")[0], 401)
        self.assertEqual(ask("/api/in", {"ticket": "guess"}, **j)[0], 401)
        t = self.page.ticket()
        code, body = ask("/api/in", {"ticket": t}, **j)
        self.assertEqual(code, 200)
        self.assertEqual(ask("/api/in", {"ticket": t}, **j)[0], 401)  # one time only
        k = {"X_LockedIn": json.loads(body)["token"]}
        self.assertEqual(ask("/api/day", **k)[0], 200)
        self.assertTrue(self.page.open())
        self.assertEqual(ask("/api/do", {"op": "cards", "cards": [{"f": "a", "b": "b"}]}, Origin="https://evil.example", **j, **k)[0], 403)
        self.assertEqual(ask("/api/do", {"op": "cards", "cards": [{"f": "a", "b": "b"}]}, Content_Type="text/plain", **k)[0], 403)
        self.assertEqual(ask("/api/do", {"op": "cards", "cards": [{"f": "a", "b": "b"}]}, **j, **k)[0], 200)
        self.assertEqual(len(self.page.ops), 1)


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
