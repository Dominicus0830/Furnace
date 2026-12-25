package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 위치에 따라 켜지는 마법 부여(2026-12-22, docs/compat/entity-location-enchantments-2026-12-22.md) — 전체 껍데기 쪽({@link LocationEnchantShellTest}). */
public final class ShimLocationEnchantProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimLocationEnchantProbe() {}

    private static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** EnchantmentHelper 의 (…, 엔티티[, 칸]) 정적 메서드 — 얇은 껍데기에 없는 이름이라 반사로 부른다. */
    private static void helper(String name, Object... args) {
        try {
            for (Method m : Class.forName("net.minecraft.world.item.enchantment.EnchantmentHelper").getMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
                m.invoke(null, args);
                return;
            }
            throw new IllegalStateException("no EnchantmentHelper." + name + "/" + args.length);
        } catch (InvocationTargetException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Watcher");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            var before = org.domi.furnace.server.data.DynamicRegistries.current();
            org.domi.furnace.server.data.DynamicRegistries.install(definitions());
            try {
                soulSpeed(out);
            } finally {
                org.domi.furnace.server.data.DynamicRegistries.install(before);
            }
        } finally {
            server.close();
        }
        return out;
    }

    /** 시험 서버는 데이터 팩을 싣지 않으므로 마법 부여 정의를 넣은 레지스트리를 잠깐 건다. 영혼 가속은 앞의 두 효과만, 조건 없이 적는다. */
    private static org.domi.furnace.server.data.DynamicRegistries definitions() throws Exception {
        var base = org.domi.furnace.server.net.registry.RegistrySet.current();
        var defs = new ArrayList<org.domi.furnace.server.data.DynamicRegistries.Contribution>();
        for (String id : base.entries("minecraft:enchantment")) {
            String effects = id.equals("minecraft:soul_speed") ? "'minecraft:location_changed':[{effect:{type:'minecraft:all_of',effects:["
                    + attribute("movement_speed", 0.05) + "," + attribute("movement_efficiency", 1.0) + "]}}]" : "";
            defs.add(new org.domi.furnace.server.data.DynamicRegistries.Contribution("test", "minecraft:enchantment", id, com.google.gson.JsonParser.parseString(
                    "{description:'test',supported_items:'minecraft:diamond_boots',weight:1,max_level:3,anvil_cost:1,slots:['feet'],"
                            + "min_cost:{base:1,per_level_above_first:1},max_cost:{base:9,per_level_above_first:1},effects:{" + effects + "}}").getAsJsonObject()));
        }
        return org.domi.furnace.server.data.DynamicRegistries.load(base, null, defs);
    }

    private static String attribute(String name, double amount) {
        return "{type:'minecraft:attribute',attribute:'minecraft:" + name + "',id:'minecraft:enchantment.soul_speed',amount:" + amount + ",operation:'add_value'}";
    }

    private static void soulSpeed(List<String> out) {
        var mob = (LivingEntity) on(() -> {
            for (int x = -1; x <= 3; x++) for (int z = -1; z <= 1; z++) {
                level.getWorld().getBlockAt(at.x() + x, at.y() - 1, at.z() + z).setType(Material.SOUL_SAND);
                level.getWorld().getBlockAt(at.x() + x, at.y(), at.z() + z).setType(Material.AIR);
            }
            Entity m = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            m.moveTo(at.x() + 1.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
            check(out, "outside the world", Map.of(), ((LivingEntity) m).activeLocationDependentEnchantments(net.minecraft.world.entity.EquipmentSlot.FEET));
            if (!level.addFreshEntity(m, SpawnReason.CUSTOM)) throw new IllegalStateException("not added");
            var bukkit = (org.bukkit.entity.LivingEntity) m.getBukkitEntity();
            bukkit.setAI(false);
            m.setOnGround(true);
            var boots = new org.bukkit.inventory.ItemStack(Material.DIAMOND_BOOTS);
            boots.addUnsafeEnchantment(Enchantment.SOUL_SPEED, 2);
            bukkit.getEquipment().setBoots(boots);
            return m;
        });
        server.tick(3);
        on(() -> {
            var stack = mob.getItemBySlot(EquipmentSlot.FEET);
            var map = mob.activeLocationDependentEnchantments(net.minecraft.world.entity.EquipmentSlot.FEET);
            check(out, "one enchantment is on", 1, map.size());
            Set<?> effects = map.isEmpty() ? Set.of() : map.values().iterator().next();
            // 1.21.3 부터 속도와 움직임 효율이 all_of 하나로 묶여 함께 켜지고 꺼진다(둘째 효과는 확률로 켜지는 닳기)
            check(out, "speed and efficiency are one effect", true, effects.size() >= 1 && effects.iterator().next().getClass().getName().endsWith("AllOf$LocationBasedEffects"));
            check(out, "same map every time", true, map == mob.activeLocationDependentEnchantments(net.minecraft.world.entity.EquipmentSlot.FEET));
            check(out, "efficiency", 1.0, mob.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY));

            // Paper 몸통으로 끄면 서버의 수정자가 빠지고 목록도 빈다. 다시 돌리면 켜진다.
            helper("stopLocationBasedEffects", stack, mob, EquipmentSlot.FEET);
            check(out, "stopped", 0.0, mob.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY));
            check(out, "nothing on", Map.of(), mob.activeLocationDependentEnchantments(net.minecraft.world.entity.EquipmentSlot.FEET));
            helper("runLocationChangedEffects", level, stack, mob, EquipmentSlot.FEET);
            check(out, "running again", 1.0, mob.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY));
            check(out, "on again", 1, mob.activeLocationDependentEnchantments(net.minecraft.world.entity.EquipmentSlot.FEET).size());
            return null;
        });
        on(() -> {
            ((org.bukkit.entity.LivingEntity) mob.getBukkitEntity()).getEquipment().setBoots(null);
            return null;
        });
        server.tick(3);
        on(() -> {
            check(out, "boots off", 0.0, mob.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY));
            check(out, "nothing on without boots", Map.of(), mob.activeLocationDependentEnchantments(net.minecraft.world.entity.EquipmentSlot.FEET));
            return null;
        });
    }
}
