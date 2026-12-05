package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.enchantment.Enchantment;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsEnchantments;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 마법 부여 정답기의 shim 쪽(껍데기 로더 안). 실제 서버처럼 바닐라 내장 팩(서버 jar 의 data/)으로 데이터 팩을 시작해 정의를 건 뒤,
 * 손 Enchantment 접근자를 거친 Paper 몸통(getMaxLevel·getMinCost·isSupportedItem·areCompatible …)과 Bukkit Enchantment 값을 줄로 낸다.
 * 줄 꼴은 {@link EnchantmentOracleTest#expected} 와 같다.
 */
public final class ShimEnchantmentProbe {
    static FurnaceTestServer server;
    static DataPackManager packs;

    private ShimEnchantmentProbe() {}

    public static void init(String vanillaRoot) throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
        Path world = Files.createTempDirectory("o3-enchant-world");
        packs = DataPackManager.start(Path.of(vanillaRoot), world,
                LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of()),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
    }

    public static void close() {
        if (packs != null) packs.close();
        packs = null;
        if (server != null) server.close();
        server = null;
    }

    /** NMS 마법 부여(손 접근자 + Paper 몸통) 줄들. ids·items 는 바닐라 쪽이 정한 순서. */
    public static String nms(List<String> ids, List<String> items) throws Exception {
        var registry = NmsEnchantments.registry();
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            Holder<Enchantment> h = registry.getHolder(ResourceLocation.parse(id)).orElseThrow();
            Enchantment e = h.value();
            int max = (int) call(e, "getMaxLevel");
            StringBuilder min = new StringBuilder(), mx = new StringBuilder(), slots = new StringBuilder();
            for (int l = 1; l <= max; l++) {
                min.append(l > 1 ? "," : "").append(call(e, "getMinCost", l));
                mx.append(l > 1 ? "," : "").append(call(e, "getMaxCost", l));
            }
            for (EquipmentSlotGroup g : e.definition().slots()) slots.append(slots.isEmpty() ? "" : ",").append(g.getSerializedName());
            @SuppressWarnings("unchecked")
            HolderSet<net.minecraft.world.item.Item> supported = (HolderSet<net.minecraft.world.item.Item>) call(e, "getSupportedItems");
            StringBuilder bits = new StringBuilder();
            for (String item : items) {
                var stack = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)));
                bits.append((boolean) call(e, "isSupportedItem", stack) ? 1 : 0).append((boolean) call(e, "isPrimaryItem", stack) ? 1 : 0);
            }
            StringBuilder compat = new StringBuilder();
            for (String other : ids) {
                Holder<Enchantment> o = registry.getHolder(ResourceLocation.parse(other)).orElseThrow();
                compat.append((boolean) call(Enchantment.class, "areCompatible", h, o) ? 1 : 0);
            }
            sb.append(id).append(" max=").append(max).append(" minLevel=").append(call(e, "getMinLevel"))
                    .append(" weight=").append(call(e, "getWeight")).append(" anvil=").append(call(e, "getAnvilCost"))
                    .append(" min=[").append(min).append("] max=[").append(mx).append("] slots=[").append(slots)
                    .append("] supported=").append(set(supported))
                    .append(" primary=").append(e.definition().primaryItems().map(ShimEnchantmentProbe::set).orElse("-"))
                    .append(" exclusive=").append(set(e.exclusiveSet()))
                    .append(" desc=").append(JsonTextSerializer.json().serialize(Component.furnace(e.description())))
                    .append(" items=").append(bits).append(" compat=").append(compat).append('\n');
        }
        return sb.toString();
    }

    /** Bukkit Enchantment(서버 정의 API) 줄들 — Paper CraftEnchantment 가 NMS 정의에서 읽는 값. */
    public static String bukkit(List<String> ids, List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            var e = org.bukkit.enchantments.Enchantment.getByKey(org.bukkit.NamespacedKey.fromString(id));
            int max = e.getMaxLevel();
            StringBuilder min = new StringBuilder(), mx = new StringBuilder(), bits = new StringBuilder(), compat = new StringBuilder();
            for (int l = 1; l <= max; l++) {
                min.append(l > 1 ? "," : "").append(e.getMinModifiedCost(l));
                mx.append(l > 1 ? "," : "").append(e.getMaxModifiedCost(l));
            }
            for (String item : items) bits.append(e.canEnchantItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.matchMaterial(item))) ? 1 : 0);
            for (String other : ids) {
                compat.append(e.conflictsWith(org.bukkit.enchantments.Enchantment.getByKey(org.bukkit.NamespacedKey.fromString(other))) ? 0 : 1);
            }
            sb.append(id).append(" max=").append(max).append(" start=").append(e.getStartLevel()).append(" weight=").append(e.getWeight())
                    .append(" anvil=").append(e.getAnvilCost()).append(" min=[").append(min).append("] max=[").append(mx)
                    .append("] treasure=").append(e.isTreasure()).append(" curse=").append(e.isCursed())
                    .append(" items=").append(bits).append(" compat=").append(compat).append('\n');
        }
        return sb.toString();
    }

    private static <T> String set(HolderSet<T> s) {
        var tag = s.unwrapKey();
        if (tag.isPresent()) return "#" + tag.get().location();
        StringBuilder sb = new StringBuilder("[");
        for (Holder<T> h : s) sb.append(sb.length() > 1 ? "," : "").append(h.unwrapKey().orElseThrow().location());
        return sb.append(']').toString();
    }

    /** 껍데기에만 있는 멤버(복사 몸통): 이름으로 찾아 부른다(컴파일 때 손 shim 에는 없다). */
    private static Object call(Object target, String name, Object... args) throws Exception {
        Class<?> c = target instanceof Class<?> k ? k : target.getClass();
        for (java.lang.reflect.Method m : c.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(target instanceof Class<?> ? null : target, args);
        }
        throw new NoSuchMethodException(c.getName() + "." + name);
    }

    /** 손 Enchantment#effects(서버 정의 → 바닐라 코덱) 를 같은 코덱으로 JSON 에 다시 쓴 줄들: "id <json>" 또는 "id !<오류>". */
    @SuppressWarnings("unchecked")
    public static String effects(List<String> ids) throws Exception {
        var registry = NmsEnchantments.registry();
        var json = (com.mojang.serialization.DynamicOps<Object>) Class.forName("com.mojang.serialization.JsonOps").getField("INSTANCE").get(null);
        var ops = net.minecraft.resources.RegistryOps.create(json, net.minecraft.core.RegistryAccess.SERVER);
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            try {
                Enchantment e = registry.getHolder(ResourceLocation.parse(id)).orElseThrow().value();
                var back = NmsEnchantments.effectsCodec().encodeStart(ops, e.effects());
                sb.append(id).append(String.valueOf(back.error().isPresent() ? " !encode " + back.error().get().message().replace('\n', ' ') : " " + back.result().orElseThrow())).append('\n');
            } catch (Throwable t) {
                sb.append(id).append(" !throw ").append(String.valueOf(t).replace('\n', ' ')).append('\n');
            }
        }
        return sb.toString();
    }
}
