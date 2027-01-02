// 바닐라 TestCommand: /test run·verify·locate·reset·clear·stop·pos·create. export 계열은 개발 환경 전용이라 등록하지 않는다.
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Clip;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.TestInstanceBlockEntity;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.EntityOps;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.arguments.ResourceLocationArgument;
import org.domi.furnace.server.command.arguments.ResourceSelectorArgument;
import org.domi.furnace.server.command.brigadier.ArgumentBuilder;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.Dynamic3CommandExceptionType;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.gametest.FailedTests;
import org.domi.furnace.server.gametest.GameTestInfo;
import org.domi.furnace.server.gametest.GameTestRunner;
import org.domi.furnace.server.gametest.TestArea;
import org.domi.furnace.server.gametest.TestDefinitions;
import org.domi.furnace.server.gametest.TestRegistry;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;

@VanillaPort({"net.minecraft.server.commands.TestCommand", "net.minecraft.gametest.framework.TestFinder"})
public final class TestCommand {

    private TestCommand() {}

    private static final SimpleCommandExceptionType CLEAR_NO_TESTS =
            new SimpleCommandExceptionType(Text.translatable("commands.test.clear.error.no_tests"));
    private static final SimpleCommandExceptionType NO_TEST_INSTANCES =
            new SimpleCommandExceptionType(Text.translatable("commands.test.error.no_test_instances"));
    private static final Dynamic3CommandExceptionType NO_TEST_CONTAINING =
            new Dynamic3CommandExceptionType((x, y, z) -> Text.translatable("commands.test.error.no_test_containing_pos", x, y, z));
    private static final DynamicCommandExceptionType TOO_LARGE =
            new DynamicCommandExceptionType(max -> Text.translatable("commands.test.error.too_large", max));

    /** 명령이 고른 대상: 이미 놓인 시험 블록 위치들과 시험 id 들. */
    private record Found(List<Pos> positions, List<String> tests) {
        static Found at(List<Pos> positions) { return new Found(positions, List.of()); }

        static Found of(List<String> tests) { return new Found(List.of(), tests); }
    }

    private interface Finder {
        Found find(CommandContext<CommandSource> c, RegionLevel level) throws CommandSyntaxException;
    }

    private interface Action {
        int run(RegionLevel level) throws CommandSyntaxException;
    }

    /** 명령 위치의 region 에서 한다. */
    private static int atSource(CommandSource source, Action action) throws CommandSyntaxException {
        return EntityOps.result(source, EntityOps.atRegionQuick(source.level(), source.x(), source.z(), region -> {
            try {
                return action.run((RegionLevel) region.level());
            } catch (CommandSyntaxException e) {
                throw new java.util.concurrent.CompletionException(e);
            }
        }));
    }

    private static Pos sourcePos(CommandSource s) {
        return new Pos((int) Math.floor(s.x()), (int) Math.floor(s.y()), (int) Math.floor(s.z()));
    }

    private static Pos testPositionAround(CommandSource s, RegionLevel level) {
        Pos p = sourcePos(s);
        return new Pos(p.x(), level.getWorldSurfaceHeight(p.x(), p.z()), p.z() + 3);
    }

    /** byResourceSelection. copies 가 있으면 고른 목록을 그 횟수만큼 담는다(0 이하면 빈 목록). */
    private static Finder selected(Integer copies) {
        return (c, level) -> {
            List<String> ids = c.getArgument("tests", List.class);
            if (copies == null) return Found.of(ids);
            List<String> out = new ArrayList<>();
            for (int i = 0; i < copies; i++) out.addAll(ids);
            return Found.of(out);
        };
    }

    private static final Finder NEARBY = (c, level) -> Found.at(TestArea.findTestBlocks(level, sourcePos(c.getSource()), 200));

    private static final Finder CLOSEST = (c, level) -> {
        Pos p = TestArea.findNearest(level, sourcePos(c.getSource()), 15);
        return Found.at(p == null ? List.of() : List.of(p));
    };

    private static final Finder LOOKED_AT = (c, level) -> {
        Player player = c.getSource().getPlayerOrException();
        double[] v = Clip.viewVector(player.pitch(), player.yaw());
        return Found.at(TestArea.lookedAt(level, sourcePos(c.getSource()), player.x(), player.eyeY(), player.z(), v[0], v[1], v[2]));
    };

    private static Finder radius(int radius) {
        return (c, level) -> Found.at(TestArea.findTestBlocks(level, sourcePos(c.getSource()), radius));
    }

    private static Finder failed(boolean onlyRequired) {
        return (c, level) -> Found.of(FailedTests.last().stream()
                .filter(id -> TestRegistry.instance(id).map(t -> !onlyRequired || t.required()).orElse(false)).toList());
    }

    /** "numberOfTimes [untilFailed [rotationSteps [testsPerRow]]]" 가지를 붙인다. */
    private static <T extends ArgumentBuilder<CommandSource, T>> T runOptions(T node, Function<CommandContext<CommandSource>, Finder> finder,
                                                                              boolean buildInfo) {
        var untilFailed = argument("untilFailed", Arguments.bool())
                .executes(c -> run(c, finder.apply(c), retry(c, c.getArgument("untilFailed", Boolean.class)), 0, 8));
        if (buildInfo) {
            untilFailed.then(argument("rotationSteps", Arguments.integer())
                    .executes(c -> run(c, finder.apply(c), retry(c, c.getArgument("untilFailed", Boolean.class)),
                            c.getArgument("rotationSteps", Integer.class), 8))
                    .then(argument("testsPerRow", Arguments.integer())
                            .executes(c -> run(c, finder.apply(c), retry(c, c.getArgument("untilFailed", Boolean.class)),
                                    c.getArgument("rotationSteps", Integer.class), c.getArgument("testsPerRow", Integer.class)))));
        }
        return node.executes(c -> run(c, finder.apply(c), GameTestInfo.Retry.NONE, 0, 8))
                .then(argument("numberOfTimes", Arguments.integer(0))
                        .executes(c -> run(c, finder.apply(c), retry(c, false), 0, 8))
                        .then(untilFailed));
    }

    private static GameTestInfo.Retry retry(CommandContext<CommandSource> c, boolean untilFailed) {
        return new GameTestInfo.Retry(c.getArgument("numberOfTimes", Integer.class), untilFailed);
    }

    private static ResourceSelectorArgument testSelector() {
        return new ResourceSelectorArgument("minecraft:test_instance", TestRegistry::ids);
    }

    public static void register(CommandDispatcher<CommandSource> d) {
        d.register(literal("test").requires(CommandSource.needs(2))
                .then(literal("run").then(runOptions(argument("tests", testSelector()), c -> selected(null), true)))
                .then(literal("runmultiple").then(argument("tests", testSelector())
                        .executes(c -> run(c, selected(null), GameTestInfo.Retry.NONE, 0, 8))
                        .then(argument("amount", Arguments.integer())
                                .executes(c -> run(c, selected(c.getArgument("amount", Integer.class)), GameTestInfo.Retry.NONE, 0, 8)))))
                .then(runOptions(literal("runthese"), c -> NEARBY, false))
                .then(runOptions(literal("runclosest"), c -> CLOSEST, false))
                .then(runOptions(literal("runthat"), c -> LOOKED_AT, false))
                .then(runOptions(literal("runfailed")
                        .then(runOptions(argument("onlyRequiredTests", Arguments.bool()),
                                c -> failed(c.getArgument("onlyRequiredTests", Boolean.class)), true)), c -> failed(false), true))
                .then(literal("verify").then(argument("tests", testSelector()).executes(c -> verify(c, selected(null)))))
                .then(literal("locate").then(argument("tests", testSelector()).executes(c -> locate(c, selected(null)))))
                .then(literal("resetclosest").executes(c -> reset(c, CLOSEST)))
                .then(literal("resetthese").executes(c -> reset(c, NEARBY)))
                .then(literal("resetthat").executes(c -> reset(c, LOOKED_AT)))
                .then(literal("clearthat").executes(c -> clear(c, LOOKED_AT)))
                .then(literal("clearthese").executes(c -> clear(c, NEARBY)))
                .then(literal("clearall").executes(c -> clear(c, radius(200)))
                        .then(argument("radius", Arguments.integer())
                                .executes(c -> clear(c, radius(Math.max(0, Math.min(1024, c.getArgument("radius", Integer.class))))))))
                .then(literal("stop").executes(c -> {
                    GameTestRunner.stopCurrent();
                    return 1;
                }))
                .then(literal("pos").executes(c -> showPos(c.getSource(), "pos"))
                        .then(argument("var", Arguments.word()).executes(c -> showPos(c.getSource(), c.getArgument("var", String.class)))))
                .then(literal("create").then(argument("id", ResourceLocationArgument.id())
                        .suggests((c, b) -> org.domi.furnace.server.command.SharedSuggestions.suggest(List.of("minecraft:always_pass"), b))
                        .executes(c -> create(c, 5, 5, 5))
                        .then(argument("width", Arguments.integer())
                                .executes(c -> {
                                    int w = c.getArgument("width", Integer.class);
                                    return create(c, w, w, w);
                                })
                                .then(argument("height", Arguments.integer()).then(argument("depth", Arguments.integer())
                                        .executes(c -> create(c, c.getArgument("width", Integer.class), c.getArgument("height", Integer.class),
                                                c.getArgument("depth", Integer.class)))))))));
    }

    private static boolean structureExists(CommandSource source, TestDefinitions.Instance test) {
        ResourceId id = ResourceId.tryParse(test.structure());
        var world = source.level();
        if (id != null && TemplateManager.forWorld(world.worldDir(), world.blockRegistry()).get(id).isPresent()) return true;
        source.sendFailure(Text.translatable("commands.test.error.structure_not_found", test.structure()));
        return false;
    }

    /** 놓여 있는 시험 블록들의 실행 정보. */
    private static List<GameTestInfo> placed(CommandSource source, RegionLevel level, List<Pos> positions, GameTestInfo.Retry retry) {
        List<GameTestInfo> out = new ArrayList<>();
        for (Pos p : positions) {
            if (!(level.getBlockEntity(p) instanceof TestInstanceBlockEntity be)) {
                source.sendFailure(Text.translatable("commands.test.error.test_instance_not_found.position", p.x(), p.y(), p.z()));
                continue;
            }
            TestDefinitions.Instance test = be.definition();
            if (test == null) {
                source.sendFailure(Text.translatable("commands.test.error.non_existant_test", be.testName()));
                continue;
            }
            GameTestInfo info = new GameTestInfo(test, be.rotation(), source.level(), retry);
            info.testBlockPos(p);
            if (structureExists(source, test)) out.add(info);
        }
        return out;
    }

    private static List<GameTestInfo> fresh(CommandSource source, List<String> ids, GameTestInfo.Retry retry, int rotationSteps) {
        if (rotationSteps < 0 || rotationSteps > 3) {
            if (!ids.isEmpty()) throw new IllegalArgumentException("rotationSteps must be a value from 0-3. Got value " + rotationSteps);
        }
        List<GameTestInfo> out = new ArrayList<>();
        for (String id : ids) {
            TestDefinitions.Instance test = TestRegistry.instance(id).orElse(null);
            if (test != null && structureExists(source, test)) out.add(new GameTestInfo(test, rotationSteps, source.level(), retry));
        }
        return out;
    }

    private static int run(CommandContext<CommandSource> c, Finder finder, GameTestInfo.Retry retry, int rotationSteps, int perRow)
            throws CommandSyntaxException {
        CommandSource source = c.getSource();
        return atSource(source, level -> {
            GameTestRunner.stopCurrent();
            Pos origin = testPositionAround(source, level);
            Found found = finder.find(c, level);
            List<GameTestInfo> infos = placed(source, level, found.positions(), retry);
            infos.addAll(fresh(source, found.tests(), retry, rotationSteps));
            if (infos.isEmpty()) {
                source.sendSuccess(() -> Text.translatable("commands.test.no_tests"), false);
                return 0;
            }
            FailedTests.forget();
            source.sendSuccess(() -> Text.translatable("commands.test.run.running", infos.size()), false);
            GameTestRunner.of(source.getServer(), source.level(), infos, new GameTestRunner.Grid(origin, perRow, false)).startAndReport(source);
            return 1;
        });
    }

    /** 시험마다 네 방향으로 100번씩 돌리고, 하나라도 실패하면 멈춘다. */
    private static int verify(CommandContext<CommandSource> c, Finder finder) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        return atSource(source, level -> {
            GameTestRunner.stopCurrent();
            Pos origin = testPositionAround(source, level);
            List<GameTestInfo> infos = fresh(source, finder.find(c, level).tests(), GameTestInfo.Retry.NONE, 0);
            FailedTests.forget();
            List<List<GameTestInfo>> groups = new ArrayList<>();
            for (GameTestInfo info : infos) {
                for (int rotation = 0; rotation < 4; rotation++) {
                    List<GameTestInfo> group = new ArrayList<>(100);
                    for (int i = 0; i < 100; i++) group.add(new GameTestInfo(info.test, rotation, source.level(), new GameTestInfo.Retry(1, true)));
                    groups.add(group);
                }
            }
            GameTestRunner.verify(source.getServer(), source.level(), groups, new GameTestRunner.Grid(origin, 10, true)).startAndReport(source);
            return 1;
        });
    }

    private static int reset(CommandContext<CommandSource> c, Finder finder) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        return atSource(source, level -> {
            GameTestRunner.stopCurrent();
            List<GameTestInfo> infos = placed(source, level, finder.find(c, level).positions(), GameTestInfo.Retry.NONE);
            for (GameTestInfo info : infos) {
                if (level.getBlockEntity(info.testBlockPos()) instanceof TestInstanceBlockEntity be) be.resetTest(level, source::sendSystemMessage);
            }
            if (infos.isEmpty()) throw CLEAR_NO_TESTS.create();
            source.sendSuccess(() -> Text.translatable("commands.test.reset.success", infos.size()), true);
            return infos.size();
        });
    }

    private static int clear(CommandContext<CommandSource> c, Finder finder) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        return atSource(source, level -> {
            GameTestRunner.stopCurrent();
            List<int[]> boxes = new ArrayList<>();
            for (Pos p : finder.find(c, level).positions())
                if (level.getBlockEntity(p) instanceof TestInstanceBlockEntity be) boxes.add(be.structureBox());
            boxes.forEach(box -> TestArea.clearSpace(level, box));
            if (boxes.isEmpty()) throw CLEAR_NO_TESTS.create();
            source.sendSuccess(() -> Text.translatable("commands.test.clear.success", boxes.size()), true);
            return boxes.size();
        });
    }

    /** 고른 시험(id)을 가진, 반경 200 안의 시험 블록을 알려 준다. */
    private static int locate(CommandContext<CommandSource> c, Finder finder) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        return atSource(source, level -> {
            source.sendSystemMessage(Text.translatable("commands.test.locate.started"));
            Pos origin = sourcePos(source);
            int count = 0;
            // 바닐라 TestFinder.byResourceSelection 은 위치를 내놓지 않는다 — locate 는 늘 찾은 것이 없다
            for (Pos p : finder.find(c, level).positions()) {
                if (!(level.getBlockEntity(p) instanceof TestInstanceBlockEntity be)) continue;
                int r = be.rotation();
                int[][] ahead = {{0, -2}, {2, 0}, {0, 2}, {-2, 0}};
                String tp = "/tp @s " + (p.x() + ahead[r][0]) + " " + p.y() + " " + (p.z() + ahead[r][1]) + " " + r * 90 + " 0";
                int dx = origin.x() - p.x(), dz = origin.z() - p.z();
                int distance = (int) Math.floor((float) Math.sqrt(dx * dx + dz * dz));
                Text coords = Text.translatable("chat.square_brackets", Text.translatable("chat.coordinates", p.x(), p.y(), p.z()))
                        .color(NamedTextColor.GREEN)
                        .clickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                        .hoverText(Text.translatable("chat.coordinates.tooltip"));
                source.sendSuccess(() -> Text.translatable("commands.test.locate.found", coords, distance), false);
                count++;
            }
            if (count == 0) throw NO_TEST_INSTANCES.create();
            int n = count;
            source.sendSuccess(() -> Text.translatable("commands.test.locate.done", n), true);
            return n;
        });
    }

    private static int showPos(CommandSource source, String var) throws CommandSyntaxException {
        Player player = source.getPlayerOrException();
        return atSource(source, level -> {
            double[] v = Clip.viewVector(player.pitch(), player.yaw());
            double ex = player.x(), ey = player.eyeY(), ez = player.z();
            Pos hit = Clip.clip(level, ex, ey, ez, ex + v[0] * 10, ey + v[1] * 10, ez + v[2] * 10, Clip.FluidMode.NONE).pos();
            Pos test = TestArea.findContaining(level, hit, 15);
            if (test == null) test = TestArea.findContaining(level, hit, 200);
            if (test == null || !(level.getBlockEntity(test) instanceof TestInstanceBlockEntity be))
                throw NO_TEST_CONTAINING.create(hit.x(), hit.y(), hit.z());
            Pos base = be.structurePos();
            int x = hit.x() - base.x(), y = hit.y() - base.y(), z = hit.z() - base.z();
            Text coords = Text.translatable("commands.test.coordinates", x, y, z)
                    .color(NamedTextColor.GREEN)
                    .decorate(TextDecoration.BOLD)
                    .hoverText(Text.translatable("commands.test.coordinates.copy"))
                    .clickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD,
                            "final BlockPos " + var + " = new BlockPos(" + x + ", " + y + ", " + z + ");"));
            source.sendSuccess(() -> Text.translatable("commands.test.relative_position", be.testName().getString(), coords), false);
            return 1;
        });
    }

    private static int create(CommandContext<CommandSource> c, int width, int height, int depth) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        String id = ResourceLocationArgument.getId(c, "id").toString();
        if (width > 48 || height > 48 || depth > 48) throw TOO_LARGE.create(48);
        return atSource(source, level -> {
            Pos pos = testPositionAround(source, level);
            Pos base = TestInstanceBlockEntity.structurePos(pos);
            int x = base.x() + width - 1, y = base.y() + height - 1, z = base.z() + depth - 1;
            TestArea.clearSpace(level, new int[] {Math.min(base.x(), x), Math.min(base.y(), y), Math.min(base.z(), z),
                    Math.max(base.x(), x), Math.max(base.y(), y), Math.max(base.z(), z)});
            level.setBlockAndUpdate(pos, B.defaultState(B.id("test_instance_block")));
            if (!(level.getBlockEntity(pos) instanceof TestInstanceBlockEntity be)) return 0;
            be.set(new TestInstanceBlockEntity.Data(id, width, height, depth, 0, false, TestInstanceBlockEntity.Status.CLEARED, null), level);
            int bedrock = B.defaultState(B.id("bedrock"));
            for (int bz = Math.min(0, depth - 1); bz <= Math.max(0, depth - 1); bz++)
                for (int bx = Math.min(0, width - 1); bx <= Math.max(0, width - 1); bx++)
                    level.setBlockAndUpdate(new Pos(base.x() + bx, base.y(), base.z() + bz), bedrock);
            source.sendSuccess(() -> Text.translatable("commands.test.create.success", be.testName()), true);
            return 1;
        });
    }
}
