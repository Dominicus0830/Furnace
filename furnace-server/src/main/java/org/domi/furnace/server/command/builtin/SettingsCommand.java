// /furnace settings — furnace.yml 게임 설정을 서버를 끄지 않고 보고 바꾼다.
//   settings                                       묶음 목록(켜짐·꺼짐, 바꾼 키 수)
//   settings get <묶음|키> [in <월드>] [for <종류>]   지금 값과 그 값을 정한 곳
//   settings set <키> <값> [in <월드>] [for <종류>]   파일에 적고 바로 적용(값 default = 기본으로)
//   settings reset <키> [in <월드>] [for <종류>]      적은 값을 지운다
//   settings reload                                파일을 다시 읽는다
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.ArgumentBuilder;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.LiteralArgumentBuilder;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.config.game.GameFile;
import org.domi.furnace.server.config.game.GameGroup;
import org.domi.furnace.server.config.game.GameKey;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameSettings;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.world.World;

final class SettingsCommand {

    private SettingsCommand() {}

    private interface Run { int run(CommandSource s, String key, String world, String type, CommandContext<CommandSource> c); }

    static LiteralArgumentBuilder<CommandSource> node() {
        return literal("settings").executes(c -> overview(c.getSource()))
                .then(literal("reload").executes(c -> report(c.getSource(), GameSettings.current().reload())))
                .then(literal("get").then(where(argument("key", Arguments.word()).suggests((c, b) -> SharedSuggestions.suggest(names(true, false), b)), SettingsCommand::get)))
                .then(literal("set").then(argument("key", Arguments.word()).suggests((c, b) -> SharedSuggestions.suggest(names(false, true), b))
                        .then(where(argument("value", Arguments.string()).suggests(SettingsCommand::values),
                                (s, key, world, type, c) -> edit(s, () -> GameSettings.current().set(key, world, type, c.getArgument("value", String.class)), key, world, type)))))
                .then(literal("reset").then(where(argument("key", Arguments.word()).suggests((c, b) -> SharedSuggestions.suggest(names(false, true), b)),
                        (s, key, world, type, c) -> edit(s, () -> GameSettings.current().reset(key, world, type), key, world, type))));
    }

    /** 끝에 [in <월드>] [for <종류>] 를 붙인다. */
    private static <T extends ArgumentBuilder<CommandSource, T>> T where(T node, Run run) {
        return node.executes(c -> run.run(c.getSource(), key(c), null, null, c))
                .then(literal("in").then(argument("world", Arguments.string()).suggests((c, b) -> SharedSuggestions.suggest(quoted(worldNames(c.getSource().getServer())), b))
                        .executes(c -> run.run(c.getSource(), key(c), c.getArgument("world", String.class), null, c))
                        .then(literal("for").then(argument("type", Arguments.string()).suggests(SettingsCommand::types)
                                .executes(c -> run.run(c.getSource(), key(c), c.getArgument("world", String.class), c.getArgument("type", String.class), c))))))
                .then(literal("for").then(argument("type", Arguments.string()).suggests(SettingsCommand::types)
                        .executes(c -> run.run(c.getSource(), key(c), null, c.getArgument("type", String.class), c))));
    }

    private static String key(CommandContext<CommandSource> c) { return c.getArgument("key", String.class); }

    // ------------------------------------------------------------------ 제안

    private static List<String> names(boolean groups, boolean switches) {
        List<String> out = new ArrayList<>();
        for (GameGroup g : GameKeys.groups()) {
            if (groups) out.add(g.name());
            if (switches && !g.feature()) out.add(g.name() + "." + GameGroup.SWITCH);
        }
        for (GameKey k : GameKeys.all()) out.add(k.path());
        return out;
    }

    private static CompletableFuture<Suggestions> values(CommandContext<CommandSource> c, SuggestionsBuilder b) {
        GameKey k = GameKeys.byPath(key(c));
        List<String> out = new ArrayList<>();
        if (k == null || k.kind() == GameKey.Kind.BOOL) out.addAll(List.of("true", "false"));
        else if (k.kind() == GameKey.Kind.CHOICE) out.addAll(k.choices());
        else if (k.kind() != GameKey.Kind.LIST) out.add(GameKey.show(k.defaultValue()));
        if (k != null) out.add("default");
        return SharedSuggestions.suggest(quoted(out), b);
    }

    private static CompletableFuture<Suggestions> types(CommandContext<CommandSource> c, SuggestionsBuilder b) {
        GameKey k = GameKeys.byPath(key(c));
        if (k == null || k.scope() == null) return b.buildFuture();
        List<String> out = new ArrayList<>();
        for (String n : k.scope().names()) out.add(n.startsWith("minecraft:") ? n.substring(10) : n);
        return SharedSuggestions.suggest(quoted(out), b);
    }

    private static List<String> worldNames(ServerCore core) {
        List<String> out = new ArrayList<>();
        for (World w : core.worlds()) out.add(core.worldName(w));
        return out;
    }

    /** 따옴표 없이 칠 수 없는 이름은 따옴표를 붙여 제안한다. */
    private static List<String> quoted(List<String> names) {
        return names.stream().map(n -> n.matches("[0-9A-Za-z_.+-]+") ? n : '"' + n.replace("\\", "\\\\").replace("\"", "\\\"") + '"').toList();
    }

    // ------------------------------------------------------------------ 실행

    private static int overview(CommandSource s) {
        GameSettings g = GameSettings.current();
        line(s, Lang.t("cmd.settings.header"), NamedTextColor.GOLD);
        for (GameGroup group : GameKeys.groups()) {
            int changed = 0;
            for (GameKey k : group.keys()) if (!g.written(k).isEmpty()) changed++;
            boolean on = group.feature() ? (Boolean) g.explain(group.name() + "." + GameGroup.SWITCH, null, null).value() : g.on(group, null);
            line(s, Lang.t("cmd.settings.group", group.name(), Lang.t(group.helpKey()), Lang.t(on ? "cmd.settings.on" : "cmd.settings.off"), changed, group.keys().size()),
                    on ? NamedTextColor.WHITE : NamedTextColor.GRAY);
        }
        line(s, Lang.t("cmd.settings.footer"), NamedTextColor.GRAY);
        return GameKeys.groups().size();
    }

    private static int get(CommandSource s, String key, String world, String type, CommandContext<CommandSource> c) {
        GameGroup group = GameKeys.group((CharSequence) key);
        try {
            if (group != null) {
                if (!group.feature()) value(s, group.name() + "." + GameGroup.SWITCH, world, null);
                for (GameKey k : group.keys()) {
                    if (type == null ? !k.typedOnly() : k.scope() != null) value(s, k.path(), world, type);
                }
                return group.keys().size();
            }
            GameKey k = GameKeys.byPath(key);
            if (k != null && k.typedOnly() && type == null) written(s, k);
            else value(s, key, world, type);
            if (k != null) {
                line(s, Lang.t(k.helpKey()), NamedTextColor.GRAY);
                line(s, GameFile.facts(Lang.language(), k), NamedTextColor.GRAY);
                if (!k.typedOnly() && type == null) written(s, k);
            }
            return 1;
        } catch (IllegalArgumentException e) {
            s.sendFailure(Text.text(e.getMessage()));
            return 0;
        }
    }

    private static void value(CommandSource s, String key, String world, String type) {
        GameSettings.Explained e = GameSettings.current().explain(key, world, type);
        String from = e.where() == null ? Lang.t("cmd.settings.from-default") : e.slot() + ", " + e.where();
        line(s, key + scope(world, type) + " = " + GameKey.show(e.value()) + " (" + from + ")" + (e.off() ? " " + Lang.t("cmd.settings.group-off") : ""),
                e.where() == null ? NamedTextColor.WHITE : NamedTextColor.GREEN);
    }

    private static final int MAX_WRITTEN = 20;

    private static void written(CommandSource s, GameKey k) {
        List<String[]> all = GameSettings.current().written(k);
        if (all.isEmpty()) return;
        line(s, Lang.t("cmd.settings.written", all.size()), NamedTextColor.GRAY);
        for (String[] w : all.subList(0, Math.min(MAX_WRITTEN, all.size()))) line(s, "  " + w[0] + " = " + w[1] + " (" + w[2] + ")", NamedTextColor.WHITE);
        if (all.size() > MAX_WRITTEN) line(s, Lang.t("cmd.settings.more", all.size() - MAX_WRITTEN), NamedTextColor.GRAY);
    }

    private interface Change { GameSettings.Reload apply() throws IOException; }

    private static int edit(CommandSource s, Change change, String key, String world, String type) {
        GameSettings.Reload r;
        try {
            r = change.apply();
        } catch (IllegalArgumentException | IOException e) {
            s.sendFailure(Text.text(e.getMessage()));
            return 0;
        }
        if (world != null && world.indexOf('*') < 0 && !worldNames(s.getServer()).contains(world)) line(s, Lang.t("game.warn.unknown-world", world), NamedTextColor.YELLOW);
        boolean oneType = type == null || type.indexOf('*') < 0 && !type.startsWith("#");
        if (oneType && (type != null || GameKeys.byPath(key) == null || !GameKeys.byPath(key).typedOnly())) value(s, key, world, type);
        return report(s, r);
    }

    private static int report(CommandSource s, GameSettings.Reload r) {
        for (String p : r.problems()) s.sendFailure(Text.text(p));
        if (!r.ok()) return 0;
        for (String w : r.warnings()) line(s, w, NamedTextColor.YELLOW);
        Set<String> a = r.applied();
        s.sendSuccess(() -> Text.text(a.isEmpty() ? Lang.t("cmd.settings.nothing-changed") : Lang.t("cmd.settings.applied", a.size(), String.join(", ", a))), true);
        if (!r.needRestart().isEmpty()) line(s, Lang.t("cmd.settings.restart", r.needRestart().size(), String.join(", ", r.needRestart())), NamedTextColor.YELLOW);
        return 1;
    }

    private static String scope(String world, String type) { return (world == null ? "" : " in " + world) + (type == null ? "" : " for " + type); }

    private static void line(CommandSource s, String text, org.domi.furnace.api.text.TextColor color) { s.sendSuccess(() -> Text.text(text, color), false); }
}
