"""작업 카드의 시험. 지어낸 두 판의 토큰·원문·Furnace 소스로 돌므로 바닐라 jar 도 디컴파일러도 필요 없다.

  python3 -I tools/mcup/test_cards.py
"""
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import test_ledger  # noqa: E402  (캐시 위치를 임시 폴더로 잡는다)
import cards  # noqa: E402
import ledger  # noqa: E402

SOURCE = """package a;

public class Outer {
   private static final int[] TABLE = new int[]{1, 2};
   static final Runnable HOOK = new Runnable() {
      @Override
      public void run() {
         go(1);
      }
   };

   static {
      register("x");
   }

   public Outer(int x) {
      this.a(new Slot(x) {
         @Override
         public boolean mayPickup(Player p) {
            return "}".isEmpty();
         }
      }, y -> {
         if (new Pos(y).equals(x)) {
            y.run();
         }
      });
   }

   /** 안내 주석 */
   @SuppressWarnings({"a", "b"})
   public <T> void add(final List<T> list, int... more) {
   }

   public void add(String name) {
   }

   public record Spot<T>(T b, int c) implements Runnable {
      private final T left;
      final int right;

      public void run() {
      }
   }

   enum Kind {
      A(1),
      B(2) {
         int extra() {
            return 3;
         }
      };

      abstract int size();
   }
}
"""


class ParseTest(unittest.TestCase):
    def setUp(self):
        self.members = cards.parse_java(SOURCE)
        self.lines = SOURCE.split("\n")

    def text(self, parts, name, desc):
        return ["\n".join(self.lines[m.start - 1:m.end]) for m in cards.pick(self.members, parts, name, desc)]

    def test_overloads_are_told_apart_by_parameter_types(self):
        found = self.text([], "add", "(Ljava/util/List;[I)V")
        self.assertEqual(1, len(found))
        self.assertTrue(found[0].strip().startswith("/** 안내 주석"))
        self.assertIn("int... more", found[0])
        self.assertIn("String name", self.text([], "add", "(Ljava/lang/String;)V")[0])

    def test_anonymous_classes_inside_calls_and_fields(self):
        self.assertIn('return "}".isEmpty();', self.text(["2"], "mayPickup", "(La/Player;)Z")[0])
        self.assertIn("go(1);", self.text(["1"], "run", "()V")[0])
        constructor = self.text([], "<init>", "(I)V")[0]
        self.assertIn("y.run();", constructor)                                  # 람다와 if (new …) 뒤까지 생성자다
        self.assertEqual(2, len([m for m in self.members if m.name == "add"]))

    def test_static_initializer_is_the_fields_and_the_block(self):
        found = "\n".join(self.text([], "<clinit>", "()V"))
        for piece in ("TABLE", "HOOK", "go(1);", 'register("x");'):
            self.assertIn(piece, found)

    def test_record_accessors_come_from_the_fields(self):
        self.assertIn("private final T left;", self.text(["Spot"], "left", "()Ljava/lang/Object;")[0])
        self.assertIn("final int right;", self.text(["Spot"], "right", "()I")[0])
        self.assertIn("record Spot", self.text(["Spot"], "<init>", "(Ljava/lang/Object;I)V")[0])

    def test_enum_constant_bodies(self):
        self.assertIn("return 3;", self.text(["Kind", "1"], "extra", "()I")[0])
        self.assertIn("A(1)", "\n".join(self.text(["Kind"], "<clinit>", "()V")))


class DiffTest(unittest.TestCase):
    def test_new_lines_are_laid_over_the_old_body(self):
        old = ["int i = a();", "use(i);", "gone();", "keep();"]
        new = ["int i1 = a();", "use(i1);", "keep();", "added();"]
        self.assertEqual(["~int i1 = a();", "~use(i1);", "-gone();", " keep();", "+added();"], cards.diff_lines(old, new))

    def test_signature_is_the_named_difference(self):
        a = cards.signature("v25 m:getMin i1 m:other", "v25 m:getMinY i1 m:other")
        b = cards.signature("m:x c:5 v21 m:getMin", "m:x c:5 v21 m:getMinY i96")
        self.assertEqual(a, b)
        self.assertEqual(frozenset(), cards.signature("i1 i2", "i1 i3"))

    def test_constants_missing_from_furnace(self):
        self.assertEqual(['"saddle"', "0.25"], cards.missing_constants(['x("saddle", 0.25F, 10.0, 1);'], ["add(10);"]))


class BuildTest(unittest.TestCase):
    def setUp(self):
        self.case = test_ledger.LedgerTest("test_diff_kinds")
        self.case.setUp()
        self.addCleanup(self.case.doCleanups)
        self.roots = []
        for version, extra in (("9.1", "old();"), ("9.2", "new_();")):
            root = os.path.join(self.case.temp.name, "java-" + version)
            os.makedirs(os.path.join(root, "net", "minecraft"))
            for owner, names in (("Pig", ("tick", "grow", "call", "drop", "ride", "fly")), ("Cow", ("moo", "eat"))):
                with open(os.path.join(root, "net", "minecraft", owner + ".java"), "w", encoding="utf-8") as f:
                    f.write(f"public class {owner} {{\n" + "".join(f"   void {n}() {{\n      {extra}\n   }}\n" for n in names) + "}\n")
            self.roots.append(root)

    def build(self):
        work = ledger.Work("9.2")
        return work, cards.build(work, *self.roots)

    def test_every_change_is_on_exactly_one_card(self):
        self.case.done("Pig.grow", "--at", "entity.Pig#grow")
        self.case.done("Cow.*", "--na", "시험")
        work, out = self.build()
        held = [c for card in out for c in card[3]]
        self.assertEqual(sorted(map(repr, work.todo)), sorted(map(repr, held)))
        kinds = {card[0]: card[1] for card in out}
        self.assertEqual("확인", next(k for name, k in kinds.items() if name.startswith("check/")))
        pig = next(card[4] for card in out if card[0] == "entity/Pig.md" or card[0].endswith("/Pig.md"))
        self.assertIn("-   old();\n+   new_();", pig)
        self.assertIn("class Pig { void grow() {}", pig)                        # 지금 Furnace 코드
        self.assertIn("done 'Pig.grow(I)V' --mc 9.2", pig)

    def test_same_fix_is_bundled(self):
        same = {"Pig": {f"m{i}()V": test_ledger.BODY + f" k{i} m:getMin" for i in range(3)}}
        newer = {"Pig": {f"m{i}()V": test_ledger.BODY + f" k{i} m:getMinY" for i in range(3)}}
        test_ledger.write_version("9.1", same)
        test_ledger.write_version("9.2", newer)
        work, out = self.build()
        self.assertEqual(["bundle/B001.md"], [c[0] for c in out])
        self.assertIn("| `getMin` | `getMinY` |", out[0][4])
        self.assertEqual(3, len(out[0][3]))

    def test_cards_are_never_written_into_the_repository(self):
        work, out = self.build()
        for bad in (os.path.join(cards.mcup.REPO, "build", "cards"), "/mnt/project-files/cards"):
            with self.assertRaises(SystemExit):
                cards.write(bad, work, out)
        folder = os.path.join(self.case.temp.name, "cards")
        cards.write(folder, work, out)
        cards.write(folder, work, out)                                          # 카드 폴더는 다시 만든다
        self.assertTrue(os.path.isfile(os.path.join(folder, "index.md")))
        with tempfile.TemporaryDirectory() as other:
            open(os.path.join(other, "mine.txt"), "w").close()
            with self.assertRaises(SystemExit):
                cards.write(other, work, out)


if __name__ == "__main__":
    unittest.main(defaultTest=["ParseTest", "DiffTest", "BuildTest"])
