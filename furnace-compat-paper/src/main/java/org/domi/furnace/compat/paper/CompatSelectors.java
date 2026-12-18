package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandParseException;
import org.domi.furnace.api.command.CommandSourceView;
import org.domi.furnace.api.command.VanillaArg;

/** Paper CraftServer#selectEntities 의 몸통: 선택자를 읽고 보내는 쪽의 자리·실행 엔티티로 푼다. */
public final class CompatSelectors {

    private CompatSelectors() {}

    public static List<org.bukkit.entity.Entity> select(org.bukkit.command.CommandSender sender, String selector) {
        com.google.common.base.Preconditions.checkArgument(selector != null, "selector cannot be null");
        com.google.common.base.Preconditions.checkArgument(sender != null, "CommandSender sender cannot be null");
        final int[] cursor = {0};
        CommandBuilder.ArgReader reader = new CommandBuilder.ArgReader() {
            public String input() { return selector; }
            public int cursor() { return cursor[0]; }
            public void cursor(int c) { cursor[0] = c; }
        };
        List<org.domi.furnace.api.entity.Entity> found;
        try {
            var parsed = (VanillaArg.Selector) org.domi.furnace.api.Furnace.server().commands()
                    .parseVanilla(new CommandBuilder.ArgType.Vanilla(VanillaArg.ENTITIES, 0), reader);
            found = parsed.resolve(source(sender));
        } catch (CommandParseException e) {
            throw new IllegalArgumentException("Could not parse selector: " + selector, e);
        }
        com.google.common.base.Preconditions.checkArgument(cursor[0] >= selector.length(), "Spurious trailing data in selector: %s", selector);
        List<org.bukkit.entity.Entity> out = new ArrayList<>();
        for (var e : found) out.add(Compat.entity(e));
        return out;
    }

    /**
     * Paper PaperAdventure#resolveWithContext 의 몸통: 보내는 쪽(VanillaCommandWrapper#getListener 의 자리)으로 글 안의 선택자·점수·NBT 를 풀어 쓴다.
     * 선택자는 bypassPermissions 이거나 Paper CommandSourceStack#hasPermission(2, "minecraft.command.selector") — 권한 단계 2 이상 또는 그 Bukkit 권한 — 일 때만.
     * 명령 오류는 IOException(Paper 와 같다).
     */
    public static net.kyori.adventure.text.Component resolveText(net.kyori.adventure.text.Component component, org.bukkit.command.CommandSender context,
                                                                 org.bukkit.entity.Entity scoreboardSubject, boolean bypassPermissions) throws java.io.IOException {
        CommandSourceView view = null;
        boolean selectors = false;
        if (context != null) {
            view = source(context);
            selectors = bypassPermissions || permissionLevel(context) >= 2 || context.hasPermission("minecraft.command.selector");
        }
        org.domi.furnace.api.entity.Entity subject = scoreboardSubject == null ? null
                : ((org.bukkit.craftbukkit.entity.CraftEntity) scoreboardSubject).furnaceHandle();
        try {
            return AdventureBridge.component(org.domi.furnace.compat.nms.NmsChunks.bridge()
                    .resolveText(AdventureBridge.text(component), view, subject, selectors));
        } catch (CommandParseException e) {
            throw new java.io.IOException(e);
        }
    }

    /** 바닐라 CommandSourceStack 권한 단계(NmsServerFields.stackPermissionLevel 과 같다): 플레이어는 op 단계, 콘솔 4, 명령 블록 2, 엔티티 0. */
    private static int permissionLevel(org.bukkit.command.CommandSender sender) {
        if (sender instanceof org.bukkit.entity.Player p) return Compat.furnace().offlinePlayer(p.getUniqueId()).opLevel();
        if (sender instanceof org.bukkit.command.ConsoleCommandSender || sender instanceof org.bukkit.command.RemoteConsoleCommandSender) return 4;
        if (sender instanceof org.bukkit.command.BlockCommandSender) return 2;
        if (sender instanceof org.bukkit.entity.Entity) return 0;
        throw new IllegalArgumentException("Cannot make " + sender + " a vanilla command listener");
    }

    /**
     * Paper VanillaCommandWrapper#getListener 의 자리: 엔티티는 그 자리·그 엔티티로, 명령 블록은 블록 자리로, 콘솔은 주 월드 기본 스폰으로.
     * Paper 는 EntityArgument.parse(reader, allowSelectors=true, overridePermissions=true) 로 읽어 보내는 쪽 권한을 보지 않으므로(비플레이어 엔티티도
     * 보낼 수 있다) 권한은 콘솔(모두 허용)로 둔다.
     */
    private static CommandSourceView source(org.bukkit.command.CommandSender sender) {
        org.domi.furnace.api.command.CommandSender fsender = Compat.furnace().console();
        org.bukkit.Location l;
        org.domi.furnace.api.entity.Entity executor = null;
        if (sender instanceof org.bukkit.craftbukkit.entity.CraftEntity ce) {
            l = ce.getLocation();
            executor = ce.furnaceHandle();
        } else if (sender instanceof org.bukkit.command.BlockCommandSender b) {
            l = b.getBlock().getLocation().add(0.5, 0, 0.5);
        } else {
            l = org.bukkit.Bukkit.getWorlds().get(0).getSpawnLocation();
            l.setX(l.getBlockX());
            l.setZ(l.getBlockZ());
        }
        final org.domi.furnace.api.world.World world = Compat.furnaceWorld(((org.bukkit.craftbukkit.CraftWorld) l.getWorld()).furnaceHandle().dimension());
        return new View(fsender, world, l, executor);
    }

    private record View(org.domi.furnace.api.command.CommandSender sender, org.domi.furnace.api.world.World world, org.bukkit.Location at,
                        org.domi.furnace.api.entity.Entity executor) implements CommandSourceView {
        public double x() { return at.getX(); }
        public double y() { return at.getY(); }
        public double z() { return at.getZ(); }
        public float yaw() { return at.getYaw(); }
        public float pitch() { return at.getPitch(); }
    }
}
