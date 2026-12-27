// Bukkit Command 를 Furnace 명령 트리에 붙이는 다리. H2 의 LegacyCommands(트리 등록·스레드 규칙) 위에 얹는다.
//
//  - 소유 플러그인: PluginIdentifiableCommand 면 그 플러그인, 아니면 명령 클래스를 올린 클래스로더의 플러그인. 둘 다 아니면 서버 주인
//    (Furnace 명령 트리의 모든 명령은 주인 플러그인이 있어야 꺼질 때 치울 수 있다).
//  - 실행·권한·사용법은 Bukkit Command 의 execute 가 한다(PluginCommand.execute 도 Bukkit 규칙 그대로) — 코어는 "통과 모드"로 부르기만 한다.
//    트리에 보일지는 Command#testPermissionSilent 가 정한다(권한이 없으면 트리에서 숨는다 — H2 문서의 알려진 차이 1).
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import org.bukkit.command.Command;
import org.bukkit.command.CommandException;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.entity.Player;
import org.domi.furnace.compat.command.LegacyCommand;
import org.domi.furnace.compat.command.LegacyCommandException;

public final class CompatCommands {

    private CompatCommands() {}

    /** 명령 하나가 Furnace 트리에 올라간 모습. */
    public static final class Attached {
        private final BukkitPluginAdapter owner;
        private final LegacyCommand core;
        private final Collection<String> names;

        Attached(BukkitPluginAdapter owner, LegacyCommand core, Collection<String> names) {
            this.owner = owner;
            this.core = core;
            this.names = names;
        }

        public BukkitPluginAdapter owner() { return owner; }

        /** 트리에 실제로 올라간 이름들(이름·별칭·"플러그인:이름"). */
        public Collection<String> names() { return names; }

        /** 이 플러그인의 이름 접두어("플러그인:이름" 의 앞). */
        public String namespace() { return owner.name().toLowerCase(Locale.ROOT).replace(' ', '_'); }
    }

    /** 명령을 트리에 올린다. 별칭 중 쓸 수 없는 것(빈 문자열·공백·':' 포함)은 활성 별칭에서 뺀다. */
    public static Attached attach(Command command, String label) { return attach(command, label, true); }

    /** 명령을 이름 하나로만 트리에 올린다(별칭 없이 — Bukkit 에서 knownCommands 에 아직 없는 명령을 직접 넣는 것). */
    public static Attached attachName(Command command, String label) { return attach(command, label, false); }

    /** 이미 올라간 명령에 이름 하나를 더 붙인다. 새로 올라간 이름들(이름, "플러그인:이름")을 돌려준다. */
    public static Collection<String> attachExtraName(Attached a, String name) { return Compat.commands().registerName(a.core, name); }

    private static Attached attach(Command command, String label, boolean withAliases) {
        BukkitPluginAdapter owner = ownerOf(command);
        List<String> aliases = new ArrayList<>();
        if (withAliases) for (java.util.Iterator<String> it = command.getAliases().iterator(); it.hasNext(); ) {
            String a = it.next();
            String n = a == null ? "" : a.toLowerCase(Locale.ROOT).trim();
            if (n.isEmpty() || n.indexOf(' ') >= 0 || n.indexOf(':') >= 0) {
                owner.logger().log(Level.WARNING, org.domi.furnace.compat.i18n.CompatLang.t("compat.alias-skipped", label, a));
                it.remove();
            } else {
                aliases.add(n);
            }
        }
        LegacyCommand core = new LegacyCommand(owner, label);
        core.setAliases(aliases);
        core.setDescription(command.getDescription());
        core.setPassthrough(sender -> command.testPermissionSilent(Compat.sender(sender)));
        core.setExecutor((sender, c, l, args) -> {
            try {
                return command.execute(Compat.sender(sender), l, args);
            } catch (CommandException e) {
                throw new LegacyCommandException(e.getMessage(), e.getCause());
            }
        });
        core.setCompleter((sender, c, alias, args) -> {
            try {
                var who = Compat.sender(sender);
                return tabCompleteEvent(who, alias, args, command.tabComplete(who, alias, args));
            } catch (CommandException e) {
                throw new LegacyCommandException(e.getMessage(), e.getCause());
            }
        });
        Collection<String> names = Compat.commands().register(owner, core);
        return new Attached(owner, core, names);
    }

    /**
     * Paper BukkitCommandNode 의 완성: Bukkit 명령의 후보를 구한 뒤 TabCompleteEvent 로 플러그인이 고치거나 비운다(듣는 처리기가 있을 때만).
     * buffer 는 플레이어가 친 한 줄("/" 포함)이다.
     */
    private static List<String> tabCompleteEvent(org.bukkit.command.CommandSender who, String alias, String[] args, List<String> found) {
        if (org.bukkit.event.server.TabCompleteEvent.getHandlerList().getRegisteredListeners().length == 0) return found;
        var ev = new org.bukkit.event.server.TabCompleteEvent(who, "/" + alias + " " + String.join(" ", args), found == null ? new ArrayList<>() : found, true,
                who instanceof org.bukkit.entity.Entity e ? e.getLocation() : null);
        return ev.callEvent() ? ev.getCompletions() : List.of();
    }

    /** 그 명령 주인 플러그인의 로거. */
    public static java.util.logging.Logger ownerLogger(Command command) { return ownerOf(command).logger(); }

    /** 이 명령이 올라갈 때 붙는 이름 접두어(소유 플러그인 이름). */
    public static String namespaceOf(Command command) { return ownerOf(command).name().toLowerCase(Locale.ROOT).replace(' ', '_'); }

    /** 이미 올라간 명령을 key 그대로("다른접두어:이름") 하나 더 붙인다. */
    public static Collection<String> attachExactName(Attached a, String key) { return Compat.commands().registerExactName(a.core, key); }

    /** 이름 하나만 트리에서 뺀다. */
    public static boolean detachName(Attached a, String name) { return Compat.commands().unregisterName(a.core, name); }

    /** 이 명령의 이름을 모두 트리에서 뺀다. */
    public static void detachAll(Attached a) { Compat.commands().unregister(a.core); }

    /**
     * 서버가 직접 올리는 명령(commands.yml 별칭 — Paper 는 knownCommands 에 바로 넣는다)의 주인. Furnace 명령 트리에는 주인이 있어야 하므로
     * 플러그인 목록에 오르지 않는 "minecraft" 이름의 껍데기 하나를 쓴다. 바닐라 이름과 겹치면 별칭이 이긴다(Paper — 바닐라는 {@code minecraft:이름}).
     */
    private static BukkitPluginAdapter serverOwner() {
        return Compat.serverCommandOwner(CompatCommands::newServerOwner);
    }

    private static BukkitPluginAdapter newServerOwner() {
        {
            var furnace = org.domi.furnace.api.Furnace.server();
            var description = new org.domi.furnace.api.plugin.PluginDescription("minecraft", org.domi.furnace.api.GameVersion.MINECRAFT, "none", "", List.of(), null, null,
                    List.of(), List.of(), List.of(), null, java.util.Map.of(), List.of(), null);
            var adapter = new BukkitPluginAdapter(new org.bukkit.plugin.PluginDescriptionFile("minecraft", org.domi.furnace.api.GameVersion.MINECRAFT, "none"));
            java.nio.file.Path dir = java.nio.file.Path.of("");
            try {
                dir = org.domi.furnace.compat.CompatInternals.of(furnace).serverDirectory();
            } catch (UnsupportedOperationException ignored) {
                // 서버 폴더를 모르면 작업 폴더
            }
            final java.nio.file.Path root = dir;
            adapter.init(new org.domi.furnace.api.plugin.PluginContext() {
                public org.domi.furnace.api.plugin.PluginDescription description() { return description; }
                public org.domi.furnace.api.Furnace server() { return furnace; }
                public java.util.logging.Logger logger() { return java.util.logging.Logger.getLogger("Minecraft"); }
                public java.nio.file.Path configFolder() { return root; }
                public java.nio.file.Path dataFolder() { return root; }
                public java.nio.file.Path file() { return root.resolve("commands.yml"); }
                public ClassLoader classLoader() { return CompatCommands.class.getClassLoader(); }
                public org.domi.furnace.api.registry.PluginRegistries registries() { return null; }
            });
            return adapter;
        }
    }

    static BukkitPluginAdapter ownerOf(Command command) {
        if (command instanceof org.bukkit.command.FormattedCommandAlias) return serverOwner();
        if (command instanceof PluginIdentifiableCommand pic) return CompatPluginManager.adapter(pic.getPlugin());
        BukkitPluginAdapter byLoader = PluginLoaders.of(command.getClass().getClassLoader());
        if (byLoader != null) return byLoader;
        // 플러그인을 알 수 없는 클래스(빌려 쓴 라이브러리·서버 쪽 클래스)의 명령: Paper 처럼 받고 서버 주인으로 올린다
        return serverOwner();
    }

    /** 보낸 사람이 대상을 볼 수 있는가(숨은 플레이어는 이름을 새지 않는다). 이 서버가 보이기 규칙을 모르면 보인다고 본다. */
    public static boolean canSee(Player viewer, Player target) {
        if (viewer == target) return true;
        if (!(viewer instanceof org.bukkit.craftbukkit.entity.CraftPlayer v) || !(target instanceof org.bukkit.craftbukkit.entity.CraftPlayer t)) return true;
        try {
            return v.furnaceHandle().canSee(t.furnaceHandle());
        } catch (UnsupportedOperationException e) {
            return true;
        }
    }
}
