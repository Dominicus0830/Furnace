// Furnace 전용 명령 /version, /plugins — 바닐라에 없는 명령이라 BuiltinCommands(바닐라 트리 순서·대조 대상)에 넣지 않고
// 플러그인 명령처럼 서버 기동 때 따로 등록한다(Paper 의 /version·/plugins 와 같은 쓰임, 권한 제한 없음).
// /plugins reload <이름> 은 권한 3 이 필요하다(/reload plugin <이름> 과 같다).
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.domi.furnace.api.BuildVersion;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.plugin.PluginManager;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.HoverEvent;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.LegacyTextSerializer;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.i18n.Lang;

public final class FurnaceCommands {

    private FurnaceCommands() {}

    public static void register(CommandDispatcher<CommandSource> d, Furnace server) {
        // Paper 처럼 바닐라 /version(권한 2)은 누구나 쓰는 /version 이 덮는다
        d.getRoot().removeChild("version");
        // Paper 와 같은 별칭: /ver·/about, /pl
        for (String name : new String[] {"version", "ver", "about"}) d.register(literal(name).executes(c -> {
            CommandSource source = c.getSource();
            source.sendSuccess(() -> Text.text(versionLine(server)), false);
            var running = BuildVersion.current();
            UpdateCheck.newerThan(running).thenAccept(newer -> newer.ifPresent(v -> source.sendSuccess(
                    () -> Text.text(Lang.t("cmd.furnace.version-outdated", versionName(v), v.number() - running.orElseThrow().number())), false)));
            return 1;
        })
                // Paper·Bukkit 의 /version <플러그인>: 이름이 같은 플러그인(없으면 이름에 그 글자가 든 플러그인 전부)의 버전·설명·웹사이트·작성자
                .then(argument("plugin", Arguments.greedyString())
                        .suggests((c, b) -> SharedSuggestions.suggest(pluginNames(server), b))
                        .executes(c -> {
                            List<org.domi.furnace.api.plugin.PluginDescription> descs = new ArrayList<>();
                            for (FurnacePlugin p : server.plugins().plugins()) descs.add(p.description());
                            List<Text> lines = pluginInfo(descs, c.getArgument("plugin", String.class));
                            for (Text line : lines) c.getSource().sendSuccess(() -> line, false);
                            return lines.isEmpty() ? 0 : 1;
                        })));
        for (String name : new String[] {"plugins", "pl"}) d.register(literal(name).executes(c -> {
            PluginManager pm = server.plugins();
            List<FurnacePlugin> list = new ArrayList<>(pm.plugins());
            list.sort(Comparator.comparing(p -> p.name().toLowerCase(Locale.ROOT)));
            c.getSource().sendSuccess(() -> Text.text(pluginsLine(list, pm)), false);
            return list.size();
        })
                // 플러그인 하나 다시 읽기(권한 3) — /reload plugin <이름> 과 같다
                .then(literal("reload").requires(CommandSource.needs(3))
                        .then(argument("plugin", Arguments.word())
                                .suggests((c, b) -> SharedSuggestions.suggest(pluginNames(server), b))
                                .executes(c -> reload(c.getSource(), server, c.getArgument("plugin", String.class))))));
    }

    private static final LegacyTextSerializer CHAT_STRING = LegacyTextSerializer.builder().character('§').hexColors()
            .useUnusualXRepeatedCharacterHexFormat().extractUrls().urlScheme("http://").build();

    /**
     * Bukkit {@code VersionCommand} 와 같은 찾기·출력: 이름이 정확히(대소문자 무시, 공백은 '_' 로 본다) 같은 플러그인이 있으면 그것만,
     * 없으면 이름에 입력이 든(소문자) 플러그인 전부, 하나도 없으면 안내 두 줄. 빈 목록이면 안내 줄을 돌려준다.
     */
    public static List<Text> pluginInfo(List<org.domi.furnace.api.plugin.PluginDescription> plugins, String query) {
        String exact = query.replace(' ', '_');
        List<org.domi.furnace.api.plugin.PluginDescription> found = new ArrayList<>();
        for (var p : plugins) {
            if (p.name().replace(' ', '_').equalsIgnoreCase(exact)) {
                found.add(p);
                break;
            }
        }
        if (found.isEmpty()) {
            String lower = query.toLowerCase(Locale.ROOT);
            for (var p : plugins) if (p.name().toLowerCase(Locale.ROOT).contains(lower)) found.add(p);
        }
        List<Text> out = new ArrayList<>();
        if (found.isEmpty()) {
            for (String line : Lang.t("cmd.furnace.version-none").split("\n")) out.add(Text.text(line));
            return out;
        }
        for (var p : found) describe(p, out);
        return out;
    }

    /** Paper 1.20.1 VersionCommand 와 같은 구성·색·클릭(색을 안 준 조각은 색 없음). 기여자 줄은 설명 정보에 없어 뺀다. */
    private static void describe(org.domi.furnace.api.plugin.PluginDescription d, List<Text> out) {
        Text version = Text.text(d.version(), NamedTextColor.GREEN).style(st -> st
                .hoverEvent(HoverEvent.showText(Text.text("Click to copy to clipboard", NamedTextColor.WHITE)))
                .clickEvent(ClickEvent.copyToClipboard(d.version())));
        out.add(Text.join(Text.text(d.name().replace(' ', '_'), NamedTextColor.GREEN), Text.text(Lang.t("cmd.furnace.version-of")), version));
        if (d.description() != null && !d.description().isEmpty()) chatLines(d.description(), out);
        if (d.website() != null && !d.website().isEmpty()) {
            chatLines(Lang.t("cmd.furnace.version-website") + "§a" + d.website(), out);
            out.set(out.size() - 1, tailAfterUrl(out.get(out.size() - 1)));   // 색 코드 바로 뒤의 주소라 Paper 는 빈 조각을 남긴다
        }
        List<String> authors = d.authors();
        if (!authors.isEmpty()) {
            List<Text> parts = new ArrayList<>();
            parts.add(Text.text(Lang.t(authors.size() == 1 ? "cmd.furnace.version-author" : "cmd.furnace.version-authors")));
            for (int i = 0; i < authors.size(); i++) {
                if (i > 0) parts.add(Text.text(i < authors.size() - 1 ? ", " : Lang.t("cmd.furnace.version-and"), NamedTextColor.WHITE));
                parts.add(Text.text(authors.get(i), NamedTextColor.GREEN));
            }
            out.add(Text.join(parts.toArray(new Text[0])));
        }
    }

    /** CraftBukkit sendMessage(String): 줄마다 따로 보내고 § 색과 주소(클릭하면 열림)를 푼다. */
    private static void chatLines(String message, List<Text> out) {
        for (String line : message.split("\n")) out.add(CHAT_STRING.deserialize(line));
    }

    /** 주소로 끝나는 줄 뒤에 같은 색의 빈 조각을 붙인다(CraftChatMessage 는 색 코드 바로 뒤의 주소일 때 남긴다). */
    private static Text tailAfterUrl(Text line) {
        Text last = line;
        while (!last.children().isEmpty()) last = last.children().get(last.children().size() - 1);
        return last.clickEvent() == null ? line : Text.join(line, Text.text("").color(last.color()));
    }

    static List<String> pluginNames(Furnace server) {
        List<String> out = new ArrayList<>();
        for (FurnacePlugin p : server.plugins().plugins()) out.add(p.name());
        return out;
    }

    static int reload(CommandSource src, Furnace server, String name) {
        src.sendSuccess(() -> Text.text(Lang.t("cmd.furnace.reloading", name)), true);
        server.plugins().reload(name).whenComplete((names, err) -> {
            if (err != null) {
                Throwable t = err instanceof java.util.concurrent.CompletionException && err.getCause() != null ? err.getCause() : err;
                src.sendFailure(Text.text(Lang.t("cmd.furnace.reload-failed", t.getMessage())));
            } else {
                src.sendSuccess(() -> Text.text(reloadLine(name, names)), true);
            }
        });
        return 1;
    }

    /** 다시 읽기 결과 한 줄. */
    public static String reloadLine(String name, List<String> enabled) {
        if (enabled.isEmpty()) return Lang.t("cmd.furnace.unloaded", name);
        return Lang.t("cmd.furnace.reloaded", String.join(", ", enabled));
    }

    public static String versionLine(Furnace server) {
        return server.name() + " " + server.version() + " (Minecraft " + server.minecraftVersion()
                + BuildVersion.gitCommit().filter(c -> !c.isEmpty()).map(c -> ", " + c).orElse("") + ")";
    }

    private static String versionName(BuildVersion v) {
        String stage = v.stage() == BuildVersion.Stage.STABLE ? "" : v.stage().name().toLowerCase(Locale.ROOT) + ".";
        return v.minecraft() + "-" + stage + v.number();
    }

    /** "플러그인 (2): A, B" 한 줄. 꺼진 플러그인은 이름 뒤에 (꺼짐). */
    public static String pluginsLine(List<FurnacePlugin> list, PluginManager pm) {
        StringBuilder sb = new StringBuilder(Lang.t("cmd.furnace.plugins-head", list.size()));
        for (int i = 0; i < list.size(); i++) {
            FurnacePlugin p = list.get(i);
            sb.append(i == 0 ? ": " : ", ").append(p.name());
            if (!pm.isEnabled(p.name())) sb.append(Lang.t("cmd.furnace.plugin-disabled"));
        }
        return sb.toString();
    }
}
