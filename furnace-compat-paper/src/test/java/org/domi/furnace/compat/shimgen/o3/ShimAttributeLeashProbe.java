package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 속성 모음·효과·끈(2026-12-22, docs/compat/entity-attributes-leash-2026-12-22.md) — 전체 껍데기 쪽({@link AttributeLeashShellTest}). */
public final class ShimAttributeLeashProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimAttributeLeashProbe() {}

    private static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static RuntimeException rethrow(InvocationTargetException e) {
        return e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
    }

    /** 이름과 인자 수로 찾은 메서드(하위 → 상위). */
    private static Object call(Object self, String name, Object... args) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            Method m = find(c, name, args.length);
            if (m != null) return invoke(m, self, args);
        }
        throw new IllegalStateException("no method " + name + " in " + self.getClass());
    }

    private static Method find(Class<?> c, String name, int count) {
        for (Method m : c.getDeclaredMethods()) if (m.getName().equals(name) && m.getParameterCount() == count && !m.isBridge()) return m;
        return null;
    }

    private static Object invoke(Method m, Object self, Object... args) {
        try {
            m.setAccessible(true);
            return m.invoke(self, args);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Entity make(EntityType<?> type, double dx, double dz) {
        Entity m = type.create(level);
        m.moveTo(at.x() + dx, at.y(), at.z() + dz, 0.0F, 0.0F);
        return m;
    }

    private static Entity spawn(EntityType<?> type, double dx, double dz) {
        Entity m = make(type, dx, dz);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Holder");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            supplier(out);
            attributes(out, sp);
            effects(out);
            leash(out, sp);
            leashFromSave(out);
            leashHolderGone(out);
        } finally {
            server.close();
        }
        return out;
    }

    /** 플러그인이 만든 기본 속성 묶음과 거기서 만든 모음(엔티티와 이어지지 않는다). */
    private static void supplier(List<String> out) {
        Method get = find(type("net.minecraft.world.entity.ai.attributes.DefaultAttributes"), "getSupplier", 1);
        var zombie = (AttributeSupplier) invoke(get, null, EntityType.ZOMBIE);
        check(out, "zombie health", 20.0, zombie.getBaseValue(Attributes.MAX_HEALTH));
        check(out, "zombie armor", 2.0, zombie.getBaseValue(Attributes.ARMOR));
        Object builder = invoke(find(AttributeSupplier.class, "builder", 0), null);
        Method add = find(builder.getClass(), "add", 2);
        invoke(add, builder, Attributes.MAX_HEALTH, 7.0);
        invoke(add, builder, Attributes.ATTACK_DAMAGE, 3.0);
        var mine = (AttributeSupplier) invoke(find(builder.getClass(), "build", 0), builder);
        check(out, "built health", 7.0, mine.getValue(Attributes.MAX_HEALTH));
        check(out, "built has armor", false, mine.hasAttribute(Attributes.ARMOR));
        var map = new net.minecraft.world.entity.ai.attributes.AttributeMap(mine);
        check(out, "map value before use", 7.0, map.getValue(Attributes.MAX_HEALTH));
        check(out, "nothing to save yet", 0, map.save().size());
        check(out, "no armor", null, map.getInstance(Attributes.ARMOR));
        map.getInstance(Attributes.ATTACK_DAMAGE).setBaseValue(4.0);
        check(out, "attack damage is not synced", 0, map.getDirtyAttributes().size());
        map.getInstance(Attributes.MAX_HEALTH).setBaseValue(9.0);
        check(out, "to sync", 1, map.getDirtyAttributes().size());
        check(out, "supplier keeps its value", 7.0, mine.getValue(Attributes.MAX_HEALTH));
        try {
            ((AttributeInstance) call(mine, "getAttributeInstance", Attributes.MAX_HEALTH)).setBaseValue(1.0);
            out.add("a built supplier must be frozen");
        } catch (UnsupportedOperationException expected) {
            // 바닐라: Tried to change value for default attribute instance
        }
    }

    private static List<String> names(java.util.Set<AttributeInstance> set) {
        return set.stream().map(i -> net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getKey(i.getAttribute()).toString()).sorted().toList();
    }

    private static void attributes(List<String> out, ServerPlayer sp) {
        var made = (LivingEntity) make(EntityType.COW, 2.5, 0.5);
        made.getAttributes().getInstance(Attributes.MAX_HEALTH).setBaseValue(12.0);
        check(out, "outside the world", 12.0, made.getAttributes().getValue(Attributes.MAX_HEALTH));
        on(() -> level.addFreshEntity(made, SpawnReason.CUSTOM));
        check(out, "after joining", 12.0, on(() -> made.getAttributes().getValue(Attributes.MAX_HEALTH)));
        var cow = (LivingEntity) spawn(EntityType.COW, 3.5, 0.5);
        server.tick(8);   // 첫 틱이 이동 속도를 만든다(바닐라 removeFrost 의 getAttribute) — 추적기가 보낼 때까지
        on(() -> {
            var map = cow.getAttributes();
            check(out, "settled", List.of(), names(map.getDirtyAttributes()));
            var health = map.getInstance(Attributes.MAX_HEALTH);
            call(health, "setDirty");
            check(out, "marked", List.of("minecraft:generic.max_health"), names(map.getDirtyAttributes()));
            map.getDirtyAttributes().clear();
            check(out, "cleared", 0, map.getDirtyAttributes().size());
            var id = java.util.UUID.fromString("5d1f0b5e-6b0a-4a55-9b2f-2d1c6a3e9f01");
            call(health, "addTransientModifier", new AttributeModifier(id, "probe:more", 4.0, AttributeModifier.Operation.ADDITION));
            check(out, "calculated", 14.0, call(health, "calculateValue"));
            check(out, "by operation", 1, ((java.util.Collection<?>) call(health, "getModifiersOrEmpty", AttributeModifier.Operation.ADDITION)).size());
            health.removeModifier(id);
            health.setBaseValue(6.0);
            call(cow, "setAbsorptionAmount", 7.0F);
            return null;
        });
        server.tick(2);
        on(() -> {
            check(out, "health stays above the lowered maximum", 10.0F, cow.getHealth());   // 1.20.1 은 최대 체력이 줄어도 깎지 않는다(다음 setHealth 때 맞춘다)
            check(out, "absorption", 7.0F, call(cow, "getAbsorptionAmount"));
            check(out, "player marked", true, dirty(sp));
            return null;
        });
    }

    private static boolean dirty(ServerPlayer sp) {
        call(sp.getAttribute(Attributes.LUCK), "setDirty");
        return names(sp.getAttributes().getDirtyAttributes()).contains("minecraft:generic.luck");
    }

    private static void effects(List<String> out) {
        var cow = (LivingEntity) spawn(EntityType.COW, 4.5, 0.5);
        on(() -> {
            var dark = new MobEffectInstance(MobEffects.DARKNESS, 100);
            check(out, "ticks", true, call(dark, "tick", cow, (Runnable) () -> { }));
            check(out, "one tick less", 99, dark.getDuration());
            call(cow, "forceAddEffect", new MobEffectInstance(MobEffects.LUCK, 60, 1), null);
            check(out, "forced effect", 1, cow.getEffect(MobEffects.LUCK).getAmplifier());
            return null;
        });
    }

    private static void leash(List<String> out, ServerPlayer sp) {
        var pig = (Mob) spawn(EntityType.PIG, 1.5, 0.5);
        var made = (Mob) make(EntityType.SHEEP, 1.5, 1.5);
        call(made, "setLeashedTo", sp, true);
        check(out, "holder outside the world", sp, call(made, "getLeashHolder"));
        on(() -> level.addFreshEntity(made, SpawnReason.CUSTOM));
        on(() -> {
            check(out, "leashed after joining", sp, call(made, "getLeashHolder"));
            check(out, "bukkit agrees", true, ((org.bukkit.entity.LivingEntity) made.getBukkitEntity()).isLeashed());
            check(out, "no leash", false, call(pig, "isLeashed"));
            call(pig, "setLeashedTo", sp, true);
            check(out, "field", sp, FieldRedirects.get$Mob$leashHolder(pig));
            var tag = new CompoundTag();
            pig.saveWithoutId(tag);
            check(out, "saved holder", sp.getUUID(), tag.getCompound("Leash").getUUID("UUID"));
            return null;
        });
        server.tick(1);
        on(() -> {
            check(out, "still leashed", true, call(pig, "isLeashed"));
            pig.dropLeash(true, false);
            check(out, "dropped", null, call(pig, "getLeashHolder"));
            return null;
        });
    }

    /** 저장에서 읽은 울타리 끈(1.20.1 leashInfoTag {X,Y,Z}): 다음 틱에 서버가 매듭에 잇는다. */
    private static void leashFromSave(List<String> out) {
        var pig = (Mob) spawn(EntityType.PIG, 0.5, 3.5);
        on(() -> {
            var tag = new CompoundTag();
            tag.putInt("X", at.x());
            tag.putInt("Y", at.y());
            tag.putInt("Z", at.z() + 4);
            FieldRedirects.set$Mob$leashInfoTag(pig, tag);
            check(out, "not yet a holder", false, call(pig, "isLeashed"));
            return null;
        });
        server.tick(2);
        on(() -> {
            var holder = (Entity) call(pig, "getLeashHolder");
            check(out, "knot", EntityType.LEASH_KNOT, holder == null ? null : holder.getType());
            check(out, "nothing pending", null, FieldRedirects.get$Mob$leashInfoTag(pig));
            return null;
        });
    }

    /** 붙잡은 엔티티가 사라지면 끈 아이템이 떨어진다(1.20.1 Paper 는 플러그인이 지워도 떨어뜨린다). */
    private static void leashHolderGone(List<String> out) {
        for (boolean plugin : new boolean[] {true, false}) {
            var pig = (Mob) spawn(EntityType.PIG, -2.5, 0.5);
            var holder = spawn(EntityType.COW, -3.5, 0.5);
            on(() -> {
                call(pig, "setLeashedTo", holder, true);
                return null;
            });
            server.tick(2);
            int before = on(ShimAttributeLeashProbe::leads);
            on(() -> {
                if (plugin) holder.getBukkitEntity().remove();
                else holder.discard();
                return null;
            });
            server.tick(2);
            check(out, "unleashed", false, on(() -> call(pig, "isLeashed")));
            check(out, "leads dropped, removed by plugin " + plugin, 1, on(ShimAttributeLeashProbe::leads) - before);
        }
    }

    private static int leads() {
        int n = 0;
        for (var i : level.getWorld().getEntitiesByClass(org.bukkit.entity.Item.class)) if (i.getItemStack().getType() == org.bukkit.Material.LEAD) n++;
        return n;
    }
}
