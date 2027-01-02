"""이식 장부 도구의 시험. 지어낸 두 판(9.1 → 9.2)의 토큰으로 돌므로 바닐라 jar 가 필요 없다.

  python3 -I tools/mcup/test_ledger.py
"""
import contextlib
import gzip
import io
import os
import sys
import tempfile
import unittest

TEMP = tempfile.TemporaryDirectory()
os.environ["FURNACE_VANILLA_CACHE"] = os.path.join(TEMP.name, "cache")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ledger
import packs  # noqa: E402
import mcup  # noqa: E402

BODY = "m1:Pig.a m2:Pig.b f3:Pig.c c:7 i1 i2 i3 i4"
OLD = {
    "Pig": {"tick()V": BODY + " same", "grow(I)V": BODY + " old", "call(I)V": BODY + " args", "drop()V": BODY + " drop",
            "ride()V": "x lambda$ride$0", "lambda$ride$0()V": BODY + " inside"},
    "Cow": {"moo()V": BODY + " moo", "eat()V": BODY + " eat"},
}
NEW = {
    "Pig": {"tick()V": BODY + " same", "grow(I)V": BODY + " new", "call(ILnet/minecraft/Rider;)V": BODY + " args2", "fly()V": BODY + " fly",
            "ride()V": "x lambda$ride$1", "lambda$ride$1()V": BODY + " inside2"},
    "Cow": {"moo()V": BODY + " moo", "eat()V": BODY + " eat2"},
}
CHANGED = {("본문", "grow"), ("본문", "ride"), ("본문", "eat"), ("인자", "call"), ("사라짐", "drop"), ("새로", "fly")}


def write_version(name, classes):
    path = mcup.token_path(name)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.open(path, "wt", encoding="utf-8") as f:
        for owner, methods in classes.items():
            for method, tokens in methods.items():
                name_, _, desc = method.partition("(")
                lambdas = ",".join(t for t in tokens.split() if t.startswith("lambda$"))
                body = " ".join(t for t in tokens.split() if not t.startswith("lambda$"))
                f.write("\t".join((f"net/minecraft/{owner}", name_, "(" + desc, body, body, lambdas)) + "\n")


def run(*args):
    """명령 하나를 돌려 (끝난 값, 출력)을 돌려준다. sys.exit 의 글도 출력에 넣는다."""
    out, code = io.StringIO(), 0
    argv, sys.argv = sys.argv, ["mcup.py", *args]
    try:
        with contextlib.redirect_stdout(out):
            mcup.main()
    except SystemExit as e:
        code = e.code if isinstance(e.code, int) else 1
        out.write("" if isinstance(e.code, (int, type(None))) else str(e.code))
    finally:
        sys.argv = argv
    return code or 0, out.getvalue()


class LedgerTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        write_version("9.1", OLD)
        write_version("9.2", NEW)
        source = os.path.join(self.temp.name, "src", "org", "domi", "furnace", "server", "entity")
        os.makedirs(source)
        for name in ("Pig", "Cow"):
            with open(os.path.join(source, name + ".java"), "w", encoding="utf-8") as f:
                f.write(f"package org.domi.furnace.server.entity;\nclass {name} {{ void grow() {{}} void call() {{}} void eat() {{}} }}\n")
        self.dir = os.path.join(self.temp.name, "ledger")
        os.makedirs(self.dir)
        with open(os.path.join(self.dir, "BASE"), "w", encoding="utf-8") as f:
            f.write("9.1\n")
        saved = ledger.DIR, ledger.SRC, ledger.ported
        self.addCleanup(lambda: [setattr(ledger, n, v) for n, v in zip(("DIR", "SRC", "ported"), saved)])
        ledger.DIR, ledger.SRC = self.dir, os.path.join(self.temp.name, "src")
        ledger.ported = lambda: {"net/minecraft/Pig": ["org/domi/furnace/server/entity/Pig"]}

    def done(self, *args):
        code, out = run("done", *args)
        self.assertEqual(0, code, out)

    def rows(self):
        return {r.key: r for r in ledger.Ledger().rows.values()}

    def test_diff_kinds(self):
        """본문·람다 속·서술자가 달라진 것, 사라진 것, 새로 생긴 것을 저마다 센다. 그대로인 것은 안 센다."""
        changes = ledger.Work("9.2").todo
        self.assertEqual(CHANGED, {(c.kind, (c.new or c.old)[1]) for c in changes})

    def test_base_row_is_guide_not_done(self):
        """옛 본문을 보고 적은 줄은 어디를 고칠지만 알려 준다. 새 본문의 지문이 적혀야 끝난다."""
        self.done("Pig.grow", "--at", "entity.Pig#grow")
        self.assertEqual((0, True), (run("check")[0], "남은 일 6" in run("check", "9.2")[1]))
        self.assertIn("grow\t(I)V\t옮김\tentity.Pig#grow", run("todo", "9.2")[1])
        self.done("Pig.grow", "--mc", "9.2")
        self.assertIn("남은 일 5", run("check", "9.2")[1])

    def test_keep_needs_a_row(self):
        code, out = run("done", "Pig.fly", "--mc", "9.2")
        self.assertEqual(1, code)
        self.assertIn("물려받을 줄이 없", out)

    def test_wrong_names_are_refused_and_nothing_is_written(self):
        batch = os.path.join(self.temp.name, "batch.tsv")
        with open(batch, "w", encoding="utf-8") as f:
            f.write("Pig.grow\t옮김\tentity.Pig#grow\nPig.nope\t옮김\tentity.Pig#grow\nPig.tick\t옮김\tentity.Pig#missing\n")
        code, out = run("done", "--batch", batch)
        self.assertEqual(1, code)
        self.assertIn("없는 바닐라 메서드: Pig.nope", out)
        self.assertIn("없는 Furnace 위치: entity.Pig#missing", out)
        self.assertEqual({}, self.rows())

    def test_class_row_covers_its_methods(self):
        self.done("Cow.*", "--at", "entity.Cow")
        self.assertIn("eat\t()V\t옮김\tentity.Cow", run("todo", "9.2")[1])
        self.done("Cow.*", "--mc", "9.2")
        self.assertNotIn("Cow", run("todo", "9.2")[1])

    def test_whole_hop(self):
        """1.21.3 으로 옮길 때 할 순서 그대로: 안내 줄 → 새 본문을 보고 적기 → 남은 일 0 → 기준 판 옮기기."""
        for name in ("grow", "call"):
            self.done("Pig." + name, "--at", "entity.Pig#" + name)
        self.done("Pig.drop", "Pig.ride", "--na", "시험")
        self.done("Pig.tick", "--na", "그대로인 메서드의 줄")
        self.done("Cow.*", "--at", "entity.Cow")
        self.assertEqual(1, run("advance", "9.2")[0])
        self.done("Pig.grow", "Pig.call", "Pig.ride", "Cow.*", "--mc", "9.2")
        self.done("Pig.fly", "--mc", "9.2", "--missing", "L-1 날지 않는다")
        self.assertIn("남은 일 1", run("check", "9.2")[1])
        self.done("Pig.drop", "--mc", "9.2", "--gone")
        self.assertEqual(0, run("check", "9.2")[0])
        self.assertEqual(0, run("advance", "9.2")[0])
        self.assertEqual("9.2", ledger.Ledger().base)
        self.assertEqual(0, run("check")[0])
        self.assertEqual(["entity.Cow", "entity.Pig#call", "entity.Pig#grow"], sorted(r.where for r in self.rows().values() if r.state == "옮김"))
        self.assertEqual(6, len(self.rows()))                      # 사라진 drop 의 줄은 없어지고 나머지만 남는다

    def test_missing_source_place_fails_only_for_a_new_version(self):
        """메서드 이름을 고친 다른 스레드의 CI 를 막지 않는다. 판을 올릴 때만 틀린 위치를 고치게 한다."""
        self.done("Pig.grow", "--at", "entity.Pig#grow")
        with open(os.path.join(ledger.SRC, "org/domi/furnace/server/entity/Pig.java"), "w", encoding="utf-8") as f:
            f.write("class Pig { void bigger() {} }\n")
        self.assertEqual(0, run("check")[0])
        self.assertIn("소스에 없는 위치: entity.Pig#grow", run("check", "9.2")[1])
        self.assertIn("entity.Pig#grow", run("status")[1])

    def test_limit_allows_only_the_listed_number(self):
        left = len(ledger.Work("9.2").todo)
        path = os.path.join(ledger.DIR, "REMAINING")
        with open(path, "w", encoding="utf-8") as f:
            f.write(f"# 설명\n9.2\t{left - 1}\n")
        self.assertEqual(run("check", "9.2")[0], 1)                      # 하나라도 많으면 실패
        with open(path, "w", encoding="utf-8") as f:
            f.write(f"# 설명\n9.2\t{left + 2}\n")
        self.assertEqual(run("check", "9.2", "--lower")[0], 0)
        with open(path, encoding="utf-8") as f:
            self.assertEqual(f.read(), f"# 설명\n9.2\t{left}\n")        # 남은 수로 낮춘다
        os.remove(path)
        self.assertEqual(run("check", "9.2")[0], 1)                      # 파일이 없으면 0 이어야 한다

    def test_edited_print_is_caught(self):
        self.done("Pig.grow", "--at", "entity.Pig#grow")
        row = next(iter(self.rows().values()))
        self.rewrite(lambda text: text.replace(row.print, "0" * 12))
        code, out = run("check")
        self.assertEqual(1, code)
        self.assertIn("어느 쪽 본문의 지문도 아니다", out)

    def test_union_merge_leftovers_are_tidied(self):
        """두 가지에서 같은 메서드를 적고 병합하면 줄이 겹친다. 더 새 본문을 본 줄이 남는다."""
        self.done("Pig.grow", "--at", "entity.Pig#grow")
        old = next(iter(self.rows().values()))
        self.done("Pig.grow", "--mc", "9.2")
        self.rewrite(lambda text: text + "\t".join(old) + "\n")
        self.assertIn("같은 열쇠가 두 번", run("lint")[1])
        self.assertEqual(0, run("tidy")[0])
        self.assertEqual(0, run("lint")[0])
        self.assertNotEqual(old.print, self.rows()[old.key].print)

    def test_vanilla_names_are_refused(self):
        self.done("Pig.grow", "--at", "entity.Pig#grow")
        self.rewrite(lambda text: text.replace("entity.Pig#grow", "net.minecraft.Pig#grow"))
        self.assertIn("Mojang 패키지 이름", run("lint")[1])

    def rewrite(self, change):
        """줄이 든 장부 파일 하나의 글을 바꾼다."""
        for name in os.listdir(self.dir):
            path = os.path.join(self.dir, name)
            with open(path, encoding="utf-8") as f:
                text = f.read()
            if name.endswith(".tsv") and text != ledger.HEADER:
                with open(path, "w", encoding="utf-8") as f:
                    f.write(change(text))


class CommittedLedgerTest(unittest.TestCase):
    def test_format(self):
        """저장소에 든 장부의 형식·겹친 열쇠·Mojang 이름."""
        self.assertEqual([], ledger.Ledger().problems)


class PackTest(unittest.TestCase):
    def test_every_class_has_one_pack(self):
        for owner, name in (("server/jsonrpc/ManagementServer", "management"), ("util/debug/DebugPathInfo", "debug"),
                            ("world/entity/animal/coppergolem/CopperGolem", "copper"), ("world/level/block/ChestBlock", "copper"),
                            ("world/item/component/ResolvableProfile", "profile"), ("world/entity/player/Player", "profile"),
                            ("server/network/config/PrepareSpawnTask", "world"), ("world/level/border/WorldBorder", "world"),
                            ("world/level/storage/loot/LootContext", "data"), ("world/entity/monster/Zombie", "entity"),
                            ("world/item/BundleItem", "block"), ("world/level/ServerExplosion", "block"),
                            ("server/network/ServerGamePacketListenerImpl", "server"), ("core/MappedRegistry", "server")):
            self.assertEqual(name, packs.pack("net/minecraft/" + owner), owner)


if __name__ == "__main__":
    unittest.main()
