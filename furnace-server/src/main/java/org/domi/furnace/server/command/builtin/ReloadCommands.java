// /reload — Paper 처럼 전체 다시 읽기(확인: /reload confirm, 별칭 /rl)이고, 하위 명령으로 조각만 다시 읽는다(도미니코 결정 2026-12-18).
//   /reload confirm            설정 → 데이터 팩 → 플러그인 전체 → ServerLoadEvent(다시 읽기)
//   /reload config             server.properties·furnace.properties·furnace.yml
//   /reload datapacks          바닐라 /reload 와 같다(바닐라 것 그대로는 /minecraft:reload)
//   /reload plugins            플러그인 전체
//   /reload plugin <이름>      플러그인 하나(기대는 플러그인 포함)
// 바닐라 reload 노드는 BuiltinCommands 가 만들고 minecraft:reload 별칭이 그것을 가리킨다 — 여기서는 루트의 reload 만 바꿔 끼운다.
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.ServerReload;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.i18n.Lang;

public final class ReloadCommands {

    private ReloadCommands() {}

    public static void register(CommandDispatcher<CommandSource> d, ServerCore core, Path furnaceProps) {
        d.getRoot().removeChild("reload");
        var node = d.register(literal("reload").requires(s -> s.hasPermission(2))
                .executes(c -> confirmOrWarn(c.getSource(), core, furnaceProps, System.getProperty("LetMeReload") != null))
                .then(literal("confirm").requires(s -> s.hasPermission(3)).executes(c -> confirmOrWarn(c.getSource(), core, furnaceProps, true)))
                .then(literal("config").requires(s -> s.hasPermission(3)).executes(c -> config(c.getSource(), core, furnaceProps)))
                .then(literal("datapacks").executes(c -> dataPacks(c.getSource(), core)))
                .then(literal("plugins").requires(s -> s.hasPermission(3)).executes(c -> plugins(c.getSource(), core)))
                .then(literal("plugin").requires(s -> s.hasPermission(3))
                        .then(argument("plugin", Arguments.word())
                                .suggests((c, b) -> SharedSuggestions.suggest(FurnaceCommands.pluginNames(core.plugins()), b))
                                .executes(c -> FurnaceCommands.reload(c.getSource(), core.plugins(), c.getArgument("plugin", String.class))))));
        d.register(literal("rl").requires(node.getRequirement()).executes(node.getCommand()).redirect(node));   // Bukkit 별칭
    }

    /** Paper ReloadCommand: 확인 없이는 경고만, 확인하면 알림 두 줄 → 다시 읽기 → "Reload complete."(문구는 Paper 그대로). */
    private static int confirmOrWarn(CommandSource s, ServerCore core, Path furnaceProps, boolean confirmed) {
        if (!confirmed) {
            s.sendSuccess(() -> Text.text("Are you sure you wish to reload your server? Doing so may cause bugs and memory leaks. It is recommended to restart instead of using /reload. To confirm, please type ", NamedTextColor.RED)
                    .append(Text.text("/reload confirm", NamedTextColor.YELLOW)), true);
            return 0;
        }
        s.sendSuccess(() -> Text.text("Please note that this command is not supported and may cause issues when using some plugins.", NamedTextColor.RED), true);
        s.sendSuccess(() -> Text.text("If you encounter any issues please use the /stop command to restart your server.", NamedTextColor.RED), true);
        report(s, ServerReload.all(core, furnaceProps).thenApply(r -> {
            sendConfig(s, r);
            return Text.text("Reload complete.", NamedTextColor.GREEN);
        }));
        return 1;
    }

    private static int config(CommandSource s, ServerCore core, Path furnaceProps) {
        sendConfig(s, ServerReload.config(core, furnaceProps));
        return 1;
    }

    private static void sendConfig(CommandSource s, ServerReload.ConfigResult r) {
        s.sendSuccess(() -> Text.text(Lang.t("cmd.reload.config-applied", r.applied().size(), String.join(", ", r.applied()))), true);
        if (!r.needRestart().isEmpty()) {
            s.sendSuccess(() -> Text.text(Lang.t("cmd.reload.config-restart", r.needRestart().size(), String.join(", ", r.needRestart())), NamedTextColor.YELLOW), true);
        }
        for (String p : r.problems()) s.sendSuccess(() -> Text.text(p, NamedTextColor.RED), true);
    }

    private static int dataPacks(CommandSource s, ServerCore core) {
        s.sendSuccess(() -> Text.translatable("commands.reload.success"), true);
        report(s, ServerReload.dataPacks(core, org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause.COMMAND).thenApply(v -> null));
        return 1;
    }

    private static int plugins(CommandSource s, ServerCore core) {
        s.sendSuccess(() -> Text.text(Lang.t("cmd.reload.plugins-start")), true);
        report(s, core.plugins().plugins().reloadAll().thenApply(names -> Text.text(Lang.t("cmd.reload.plugins-done", names.size(), String.join(", ", names)))));
        return 1;
    }

    /** 끝나면 결과 한 줄(null 이면 없음), 실패하면 이유. */
    private static void report(CommandSource s, CompletableFuture<Text> f) {
        f.whenComplete((line, err) -> {
            if (err != null) {
                Throwable t = err instanceof java.util.concurrent.CompletionException && err.getCause() != null ? err.getCause() : err;
                s.sendFailure(Text.text(Lang.t("cmd.reload.failed", String.valueOf(t.getMessage()))));
            } else if (line != null) {
                s.sendSuccess(() -> line, true);
            }
        });
    }
}
