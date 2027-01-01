// 바닐라 TimeCommand·WeatherCommand·DifficultyCommand·GameRuleCommand. 모두 명령을 친 월드의 값을 보고 바꾼다(source.getLevel()).
// 네더·엔드는 갈라지지 않았으면 오버월드와 값을 함께 쓴다(바닐라 DerivedLevelData).
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.arguments.TimeArgument;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.LiteralArgumentBuilder;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameRules;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.WorldClock;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.commands.TimeCommand", "net.minecraft.server.commands.WeatherCommand", "net.minecraft.server.commands.DifficultyCommand", "net.minecraft.server.commands.GameRuleCommand"})
public final class WorldCommands {

    private static final DynamicCommandExceptionType ERROR_ALREADY_DIFFICULT =
            new DynamicCommandExceptionType(d -> Text.translatable("commands.difficulty.failure", d));

    private WorldCommands() {}

    // ------------------------------------------------------------------ time

    public static void registerTime(CommandDispatcher<CommandSource> d) {
        d.register(literal("time").requires(s -> s.hasPermission(2))
                .then(literal("set")
                        .then(literal("day").executes(c -> setTime(c.getSource(), 1000)))
                        .then(literal("noon").executes(c -> setTime(c.getSource(), 6000)))
                        .then(literal("night").executes(c -> setTime(c.getSource(), 13000)))
                        .then(literal("midnight").executes(c -> setTime(c.getSource(), 18000)))
                        .then(argument("time", TimeArgument.time()).executes(c -> setTime(c.getSource(), c.getArgument("time", Integer.class)))))
                .then(literal("add").then(argument("time", TimeArgument.time())
                        .executes(c -> addTime(c.getSource(), c.getArgument("time", Integer.class)))))
                .then(literal("query")
                        .then(literal("daytime").executes(c -> queryTime(c.getSource(), dayTime(c.getSource()))))
                        .then(literal("gametime").executes(c -> queryTime(c.getSource(),
                                (int) (c.getSource().level().clock().gameTime() % Integer.MAX_VALUE))))
                        .then(literal("day").executes(c -> queryTime(c.getSource(),
                                (int) (c.getSource().level().clock().dayTime() / 24000L % Integer.MAX_VALUE))))));
    }

    private static int dayTime(CommandSource s) { return (int) (s.level().clock().dayTime() % 24000L); }

    private static int queryTime(CommandSource source, int time) {
        source.sendSuccess(() -> Text.translatable("commands.time.query", time), false);
        return time;
    }

    private static int setTime(CommandSource source, int time) {
        // Paper TimeCommand.setTime: 그 월드의 TimeSkipEvent(COMMAND, 건너뛸 양 = 새 시각 - 지금), 취소하지 않았으면 지금 + 건너뛸 양
        for (World w : timeTargets(source)) {
            WorldClock clock = w.clock();
            clock.timeSkip(w.dimension(), WorldClock.SKIP_COMMAND, time - clock.dayTime())
                    .ifPresent(skip -> clock.setDayTime(clock.dayTime() + skip));
            clock.requestSync();
        }
        source.sendSuccess(() -> Text.translatable("commands.time.set", time), true);
        return dayTime(source);
    }

    /** commands.time-command-affects-all-worlds 를 켜면 모든 월드(시계를 같이 쓰는 월드는 한 번), 아니면 명령한 곳의 월드. */
    private static java.util.Collection<World> timeTargets(CommandSource source) {
        if (!org.domi.furnace.server.config.PaperSettings.current().timeAllWorlds()) return java.util.List.of(source.level());
        var byClock = new java.util.LinkedHashMap<WorldClock, World>();
        byClock.put(source.level().clock(), source.level());
        for (World w : source.getServer().worlds()) byClock.putIfAbsent(w.clock(), w);
        return byClock.values();
    }

    private static int addTime(CommandSource source, int amount) {
        for (World w : timeTargets(source)) {
            WorldClock clock = w.clock();
            clock.timeSkip(w.dimension(), WorldClock.SKIP_COMMAND, amount).ifPresent(skip -> clock.setDayTime(clock.dayTime() + skip));
            clock.requestSync();
        }
        int t = dayTime(source);
        source.sendSuccess(() -> Text.translatable("commands.time.set", t), true);
        return t;
    }

    // ------------------------------------------------------------------ weather

    public static void registerWeather(CommandDispatcher<CommandSource> d) {
        d.register(literal("weather").requires(s -> s.hasPermission(2))
                .then(literal("clear").executes(c -> setClear(c.getSource(), -1))
                        .then(argument("duration", TimeArgument.time(1)).executes(c -> setClear(c.getSource(), c.getArgument("duration", Integer.class)))))
                .then(literal("rain").executes(c -> setRain(c.getSource(), -1))
                        .then(argument("duration", TimeArgument.time(1)).executes(c -> setRain(c.getSource(), c.getArgument("duration", Integer.class)))))
                .then(literal("thunder").executes(c -> setThunder(c.getSource(), -1))
                        .then(argument("duration", TimeArgument.time(1)).executes(c -> setThunder(c.getSource(), c.getArgument("duration", Integer.class))))));
    }

    private static int duration(CommandSource s, int time, int[] range) {
        return time == -1 ? WorldClock.sample(s.level().clock().random(), range) : time;
    }

    private static int setClear(CommandSource s, int time) {
        s.level().clock().setWeatherParameters(s.level().dimension(), duration(s, time, WorldClock.RAIN_DELAY), 0, false, false);
        s.sendSuccess(() -> Text.translatable("commands.weather.set.clear"), true);
        return time;
    }

    private static int setRain(CommandSource s, int time) {
        s.level().clock().setWeatherParameters(s.level().dimension(), 0, duration(s, time, WorldClock.RAIN_DURATION), true, false);
        s.sendSuccess(() -> Text.translatable("commands.weather.set.rain"), true);
        return time;
    }

    private static int setThunder(CommandSource s, int time) {
        s.level().clock().setWeatherParameters(s.level().dimension(), 0, duration(s, time, WorldClock.THUNDER_DURATION), true, true);
        s.sendSuccess(() -> Text.translatable("commands.weather.set.thunder"), true);
        return time;
    }

    // ------------------------------------------------------------------ difficulty

    public static void registerDifficulty(CommandDispatcher<CommandSource> d) {
        LiteralArgumentBuilder<CommandSource> l = literal("difficulty");
        for (Difficulty diff : Difficulty.values()) l.then(literal(diff.key()).executes(c -> setDifficulty(c.getSource(), diff)));
        d.register(l.requires(s -> s.hasPermission(2)).executes(c -> {
            Difficulty cur = c.getSource().getServer().difficultyOf(c.getSource().level()).get();   // Paper: 명령을 친 월드의 난이도
            c.getSource().sendSuccess(() -> Text.translatable("commands.difficulty.query", displayName(cur)), false);
            return cur.id();
        }));
    }

    public static Text displayName(Difficulty d) { return Text.translatable("options.difficulty." + d.key()); }

    private static int setDifficulty(CommandSource source, Difficulty d) throws CommandSyntaxException {
        // Paper DifficultyCommand: 명령을 친 월드만 바꾼다(MinecraftServer.setDifficulty(level, d, true))
        if (source.getServer().difficultyOf(source.level()).get() == d) throw ERROR_ALREADY_DIFFICULT.create(d.key());
        source.getServer().setDifficulty(source.level(), d, true);
        source.sendSuccess(() -> Text.translatable("commands.difficulty.success", displayName(d)), true);
        return 0;
    }

    // ------------------------------------------------------------------ gamerule

    public static void registerGameRule(CommandDispatcher<CommandSource> d) {
        LiteralArgumentBuilder<CommandSource> l = literal("gamerule").requires(s -> s.hasPermission(2));
        for (GameRules.Rule rule : GameRules.RULES.values()) if (rule.available()) l.then(ruleNode(rule));
        d.register(l);
    }

    private static LiteralArgumentBuilder<CommandSource> ruleNode(GameRules.Rule rule) {
        var value = rule.isBoolean()
                ? argument("value", Arguments.bool()).executes(c -> setRule(c.getSource(), rule, c.getArgument("value", Boolean.class) ? 1 : 0))
                : argument("value", rule.min() == Integer.MIN_VALUE ? Arguments.integer() : Arguments.integer(rule.min(), rule.max()))
                        .executes(c -> setRule(c.getSource(), rule, c.getArgument("value", Integer.class)));
        return literal(rule.name()).executes(c -> queryRule(c.getSource(), rule)).then(value);
    }

    /** 플러그인 규칙을 /gamerule 아래에 붙인다(바닐라 규칙 뒤). 트리 재전송은 부르는 쪽 몫. */
    public static void addGameRule(CommandDispatcher<CommandSource> d, GameRules.Rule rule) {
        d.register(literal("gamerule").requires(s -> s.hasPermission(2)).then(ruleNode(rule)));
    }

    /** /gamerule 아래의 그 규칙을 뗀다. */
    public static void removeGameRule(CommandDispatcher<CommandSource> d, String name) {
        var node = d.getRoot().getChild("gamerule");
        if (node != null) node.removeChild(name);
    }

    private static int setRule(CommandSource source, GameRules.Rule rule, int value) {
        GameRules rules = source.getServer().rulesOf(source.level());
        // Paper WorldGameRuleChangeEvent: 플러그인이 값(문자열)을 바꾸거나 취소한다. 취소돼도 값 바뀜 처리(onChanged)는 그대로 돌고 성공 알림은 지금 값으로 간다.
        String v = source.getServer().gameEvents().gameRuleChange(source, rule.name(), GameRules.serialize(rule, value));
        if (v == null) rules.set(rule.name(), rules.raw(rule.name()));
        else rules.set(rule.name(), rule.isBoolean() ? (Boolean.parseBoolean(v) ? 1 : 0) : Integer.parseInt(v));
        int now = rules.raw(rule.name());
        String shown = GameRules.serialize(rule, now);
        source.sendSuccess(() -> Text.translatable("commands.gamerule.set", rule.name(), shown), true);
        return now;
    }

    private static int queryRule(CommandSource source, GameRules.Rule rule) {
        int v = source.getServer().rulesOf(source.level()).raw(rule.name());
        String shown = GameRules.serialize(rule, v);
        source.sendSuccess(() -> Text.translatable("commands.gamerule.query", rule.name(), shown), false);
        return v;
    }
}
