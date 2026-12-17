package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 전리품 레지스트리 정답기의 shim 쪽(껍데기 로더 안). 바닐라 내장 팩으로 데이터 팩을 걸고, Paper 몸통
 * ({@code MinecraftServer#reloadableRegistries} → {@code ReloadableServerRegistries$Holder#getKeys·getLootTable·lookup})이 보는 값을 줄로 낸다.
 */
public final class ShimLootProbe {
    static FurnaceTestServer server;
    static DataPackManager packs;

    /** 바닐라 1.21.1 전리품 매개변수 집합 이름(손 LootContextParamSets 의 등록 이름). */
    static final List<String> SETS = List.of("empty", "chest", "command", "selector", "fishing", "entity", "equipment", "archaeology", "gift", "barter",
            "vault", "advancement_reward", "advancement_entity", "advancement_location", "block_use", "generic", "block", "shearing",
            "enchanted_damage", "enchanted_item", "enchanted_location", "enchanted_entity", "hit_block");

    private ShimLootProbe() {}

    public static void init(String vanillaRoot) throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
        Path world = Files.createTempDirectory("o3-loot-world");
        packs = DataPackManager.start(Path.of(vanillaRoot), world,
                LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of()),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
        server.internals().dataPacks(packs);
    }

    public static void close() {
        if (packs != null) packs.close();
        packs = null;
        if (server != null) server.close();
        server = null;
    }

    /** 전리품 표 줄 "id 매개변수집합"(id 순) — 열쇠 목록은 Paper getKeys, 표는 Paper getLootTable. */
    public static String tables() throws Exception {
        var holder = MinecraftServer.getServer().reloadableRegistries();
        StringBuilder sb = new StringBuilder();
        @SuppressWarnings({"unchecked", "rawtypes"})
        var keys = new TreeSet<String>(((java.util.Collection<ResourceLocation>) (java.util.Collection) holder.getKeys((ResourceKey) key("loot_table"))).stream().map(ResourceLocation::toString).toList());
        for (String id : keys) {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object table = holder.getLootTable((ResourceKey) ResourceKey.create((ResourceKey) key("loot_table"), ResourceLocation.parse(id)));
            Object set = table.getClass().getMethod("getParamSet").invoke(table);
            sb.append(id).append(' ').append(setName(set)).append('\n');
        }
        return sb.toString();
    }

    /** 조건·아이템 수정자 줄 "registry id <다시 쓴 JSON>" — lookup() 으로 꺼낸 값을 Paper 코덱으로 다시 JSON 에. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String decoded(String registry, String id, String codecOwner, String codecField) throws Exception {
        var holder = MinecraftServer.getServer().reloadableRegistries();
        net.minecraft.core.HolderGetter.Provider lookup = holder.lookup();
        var h = (java.util.Optional<?>) lookup.get((ResourceKey) key(registry), ResourceKey.create((ResourceKey) key(registry), ResourceLocation.parse(id)));
        if (h.isEmpty()) return registry + " " + id + " -";
        Object value = ((net.minecraft.core.Holder<?>) h.get()).value();
        var codec = (com.mojang.serialization.Codec<Object>) Class.forName(codecOwner).getField(codecField).get(null);
        var json = (com.mojang.serialization.DynamicOps<Object>) Class.forName("com.mojang.serialization.JsonOps").getField("INSTANCE").get(null);
        var ops = net.minecraft.resources.RegistryOps.create(json, net.minecraft.core.RegistryAccess.SERVER);
        return registry + " " + id + " " + codec.encodeStart(ops, value).getOrThrow(IllegalStateException::new);
    }

    private static ResourceKey<?> key(String name) { return ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace(name)); }

    private static String setName(Object set) {
        for (String n : SETS) {
            if (net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.furnaceByName("minecraft:" + n) == set) return n;
        }
        return "?";
    }
}
