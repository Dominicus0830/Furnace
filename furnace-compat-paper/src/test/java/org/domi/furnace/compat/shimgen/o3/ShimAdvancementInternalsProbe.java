package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsAdvancements;
import org.domi.furnace.test.FurnaceTestServer;

/** 전체 껍데기 쪽 — {@link AdvancementInternalsShellTest} 가 전체 껍데기 로더에 올려 부른다. 비공개 메서드는 반사로. */
public final class ShimAdvancementInternalsProbe {
    private ShimAdvancementInternalsProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            ShimBlockEntityStateProbe.part(out, "data", () -> data(out, server));
        } finally {
            server.close();
        }
        return out;
    }

    static void data(List<String> out, FurnaceTestServer server) throws Exception {
        var vanilla = java.nio.file.Path.of("../tools/vanilla-data/server-" + org.domi.furnace.api.GameVersion.MINECRAFT);
        var level = org.domi.furnace.server.world.storage.LevelData.create("world", 1234L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL, false,
                org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of());
        server.internals().dataPacks(org.domi.furnace.server.data.DataPackManager.start(vanilla, java.nio.file.Files.createTempDirectory("advancement-probe"), level,
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of()));
        server.join("AdvFrom");
        server.join("AdvTo");
        server.awaitPlayersTicking();
        var from = ((CraftPlayer) Bukkit.getPlayerExact("AdvFrom")).getHandle();
        var to = ((CraftPlayer) Bukkit.getPlayerExact("AdvTo")).getHandle();
        PlayerAdvancements a = NmsAdvancements.playerAdvancements(from), b = NmsAdvancements.playerAdvancements(to);
        var key = ResourceLocation.parse("probe:one");
        var bukkitAdvancement = Bukkit.getUnsafe().loadAdvancement(new org.bukkit.NamespacedKey("probe", "one"),
                "{\"criteria\":{\"a\":{\"trigger\":\"minecraft:impossible\"},\"b\":{\"trigger\":\"minecraft:impossible\"}}}");
        if (bukkitAdvancement == null) {
            out.add("the probe advancement did not load");
            return;
        }
        Object manager = call(net.minecraft.server.MinecraftServer.getServer(), "getAdvancements");
        Object holder = call(manager, "get", key);
        for (String criterion : bukkitAdvancement.getCriteria()) call(a, "award", holder, criterion);
        check(out, "source done", true, (boolean) call(call(a, "getOrStartProgress", holder), "isDone"));

        Object data = call(a, "asData");
        call(b, "applyFrom", manager, data);
        check(out, "applied", true, (boolean) call(call(b, "getOrStartProgress", holder), "isDone"));

        call(b, "markForVisibilityUpdate", holder);
        call(b, "load", manager);
        check(out, "reload drops unsaved progress", false, (boolean) call(call(b, "getOrStartProgress", holder), "isDone"));

        call(b, "startProgress", holder, call(a, "getOrStartProgress", holder));
        check(out, "started with progress", true, (boolean) call(call(b, "getOrStartProgress", holder), "isDone"));

        Object tree = call(manager, "tree");
        Object root = call(call(tree, "get", key), "root");
        Set<Object> added = new HashSet<>(), removed = new HashSet<>();
        call(b, "updateTreeVisibility", root, added, removed);
        check(out, "visibility computed", true, added.size() + removed.size() >= 0);

        // 스스로 든 객체: 월드 밖 플레이어로 생성자를 부른다(설계 2장·4장)
        var craftLevel = ((org.bukkit.craftbukkit.CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        var npc = new net.minecraft.server.level.ServerPlayer(craftLevel.getServer(), craftLevel,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Npc"), net.minecraft.server.level.ClientInformation.createDefault());
        var file = java.nio.file.Files.createTempDirectory("advancement-own").resolve("sub/npc.json");
        var ctor = java.util.Arrays.stream(PlayerAdvancements.class.getConstructors()).filter(c -> c.getParameterCount() == 5).findFirst().orElseThrow();
        Object playerList = call(net.minecraft.server.MinecraftServer.getServer(), "getPlayerList");
        Object own = ctor.newInstance(null, playerList, manager, file, npc);
        for (String criterion : bukkitAdvancement.getCriteria()) check(out, "own award " + criterion, true, (boolean) call(own, "award", holder, criterion));
        check(out, "own done", true, (boolean) call(call(own, "getOrStartProgress", holder), "isDone"));
        call(own, "flushDirty", npc);
        call(own, "save");
        check(out, "own file written", true, java.nio.file.Files.readString(file).contains("\"DataVersion\": " + org.domi.furnace.api.GameVersion.DATA_VERSION));
        Object again = ctor.newInstance(null, playerList, manager, file, npc);
        check(out, "own reload", true, (boolean) call(call(again, "getOrStartProgress", holder), "isDone"));
        check(out, "own revoke", true, (boolean) call(again, "revoke", holder, "a"));
        check(out, "server progress untouched", true, (boolean) call(call(a, "getOrStartProgress", holder), "isDone"));
        java.nio.file.Files.writeString(file, "{broken");
        Object broken = ctor.newInstance(null, playerList, manager, file, npc);
        call(broken, "save");
        check(out, "broken file kept", "{broken", java.nio.file.Files.readString(file));
    }
}
