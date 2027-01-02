package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 몹·발사체·주민 값(2026-12-22, docs/compat/mob-values-2026-12-22.md) — 전체 껍데기 쪽({@link MobValuesShellTest}). */
public final class ShimMobValuesProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimMobValuesProbe() {}

    private static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static RuntimeException rethrow(InvocationTargetException e) {
        return e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
    }

    /** 플러그인의 GETFIELD 가 바뀌어 부르는 접근자. */
    private static Object get(Object self, String field) {
        try {
            for (Method m : FieldRedirects.class.getMethods()) {
                if (m.getName().equals("get$" + field) && m.getParameterCount() == 1) return m.invoke(null, self);
            }
            throw new IllegalStateException("no accessor get$" + field);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Object self, String field, Object value) {
        try {
            for (Method m : FieldRedirects.class.getMethods()) {
                if (m.getName().equals("set$" + field) && m.getParameterCount() == 2) {
                    m.invoke(null, self, value);
                    return;
                }
            }
            throw new IllegalStateException("no accessor set$" + field);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 이름과 인자 수로 찾은 메서드(하위 → 상위). */
    private static Object call(Object self, String name, Object... args) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(self, args);
                } catch (InvocationTargetException e) {
                    throw rethrow(e);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no method " + name + " in " + self.getClass());
    }

    /** 보기가 든 필드(접근자가 없다)를 읽는다. 값을 주면 먼저 쓴다. */
    private static Object field(Object self, String name, Object... value) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (var f : c.getDeclaredFields()) {
                if (!f.getName().equals(name)) continue;
                try {
                    f.setAccessible(true);
                    if (value.length == 1) f.set(self, value[0]);
                    return f.get(self);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no field " + name + " in " + self.getClass());
    }

    private static Entity make(EntityType<?> type, double dx, double dz) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z() + dz, 0.0F, 0.0F);
        return m;
    }

    private static Entity spawn(EntityType<?> type, double dx, double dz) {
        Entity m = make(type, dx, dz);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Values");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            check(out, "no fishing hook", null, on(() -> get(sp, "Player$fishing")));
            arrow(out);
            rolesAndRecords(out, sp);
            curedVillager(out, sp);
            motions(out);
        } finally {
            server.close();
        }
        return out;
    }

    private static void arrow(List<String> out) {
        Entity arrow = spawn(EntityType.ARROW, 0.5, 0.5), cow = spawn(EntityType.COW, 2.5, 0.5);
        check(out, "pierced ids start empty", null, on(() -> get(arrow, "AbstractArrow$piercingIgnoreEntityIds")));
        on(() -> {
            check(out, "a fresh arrow can hit the cow", true, call(arrow, "canHitEntity", cow));
            set(arrow, "AbstractArrow$piercingIgnoreEntityIds", new it.unimi.dsi.fastutil.ints.IntOpenHashSet(5));
            var ids = (it.unimi.dsi.fastutil.ints.IntOpenHashSet) get(arrow, "AbstractArrow$piercingIgnoreEntityIds");
            ids.add(cow.getId());
            check(out, "the server arrow skips a pierced cow", false, call(arrow, "canHitEntity", cow));
            set(arrow, "AbstractArrow$piercedAndKilledEntities", new ArrayList<Entity>());
            @SuppressWarnings("unchecked")
            var killed = (List<Entity>) get(arrow, "AbstractArrow$piercedAndKilledEntities");
            killed.add(cow);
            check(out, "killed list", List.of(cow), get(arrow, "AbstractArrow$piercedAndKilledEntities"));
            call(arrow, "resetPiercedEntities");
            check(out, "reset clears the ids", 0, ((java.util.Set<?>) get(arrow, "AbstractArrow$piercingIgnoreEntityIds")).size());
            check(out, "reset clears the killed", List.of(), get(arrow, "AbstractArrow$piercedAndKilledEntities"));
            return null;
        });
    }

    private static void rolesAndRecords(List<String> out, ServerPlayer sp) {
        Entity box = spawn(EntityType.INTERACTION, 0.5, 2.5);
        on(() -> {
            check(out, "nobody attacked", null, call(box, "getLastAttacker"));
            call(box, "interact", sp, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(out, "interaction target", sp, call(box, "getTarget"));
            var record = (net.minecraft.world.entity.Interaction.PlayerAction) get(box, "Interaction$interaction");
            check(out, "interaction time", call(level, "getGameTime"), record.timestamp());
            set(box, "Interaction$attack", record);
            check(out, "last attacker", sp, call(box, "getLastAttacker"));
            return null;
        });
        Mob cow = (Mob) spawn(EntityType.COW, 2.5, 2.5);
        on(() -> {
            var own = call(cow, "getLootTable");
            check(out, "own loot table", "minecraft:entities/cow", ((net.minecraft.resources.ResourceKey<?>) ((java.util.Optional<?>) own).orElseThrow()).location().toString());
            var pig = java.util.Optional.of(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.parse("minecraft:entities/pig")));
            set(cow, "Mob$lootTable", pig);
            set(cow, "Mob$lootTableSeed", 77L);
            check(out, "loot table", pig, call(cow, "getLootTable"));
            check(out, "loot seed", 77L, call(cow, "getLootTableSeed"));
            CompoundTag saved = cow.furnaceSaveWithoutId(new CompoundTag());
            check(out, "saved loot table", "minecraft:entities/pig", saved.getString("DeathLootTable"));
            set(cow, "Mob$lootTable", java.util.Optional.empty());
            check(out, "own loot table again", own, call(cow, "getLootTable"));
            return null;
        });
        Entity creeper = spawn(EntityType.CREEPER, 4.5, 2.5);
        on(() -> {
            set(creeper, "Creeper$entityIgniter", sp);
            check(out, "igniter", sp, get(creeper, "Creeper$entityIgniter"));
            return null;
        });
        Entity rocket = make(EntityType.FIREWORK_ROCKET, 0.5, 4.5);
        var who = java.util.UUID.randomUUID();
        set(rocket, "FireworkRocketEntity$spawningEntity", who);
        check(out, "a detached rocket keeps its shooter", who, get(rocket, "FireworkRocketEntity$spawningEntity"));
        on(() -> level.addFreshEntity(rocket, SpawnReason.CUSTOM));
        check(out, "the server rocket has it", who, on(() -> get(rocket, "FireworkRocketEntity$spawningEntity")));
        Entity mooshroom = spawn(EntityType.MOOSHROOM, 6.5, 2.5);
        on(() -> {
            check(out, "no stew yet", null, get(mooshroom, "MushroomCow$stewEffects"));
            var stew = new net.minecraft.world.item.component.SuspiciousStewEffects(List.of(
                    new net.minecraft.world.item.component.SuspiciousStewEffects.Entry(net.minecraft.world.effect.MobEffects.BLINDNESS, 140)));
            set(mooshroom, "MushroomCow$stewEffects", stew);
            check(out, "stew", stew, get(mooshroom, "MushroomCow$stewEffects"));
            return null;
        });
        Entity bolt = spawn(EntityType.LIGHTNING_BOLT, 20.5, 20.5);
        on(() -> {
            check(out, "nothing struck", 0L, ((java.util.stream.Stream<?>) call(bolt, "getHitEntities")).count());
            set(bolt, "LightningBolt$isEffect", true);
            check(out, "effect bolt", true, get(bolt, "LightningBolt$isEffect"));
            return null;
        });
    }

    private static void curedVillager(List<String> out, ServerPlayer sp) {
        Entity z = spawn(EntityType.ZOMBIE_VILLAGER, 0.5, 6.5);
        on(() -> {
            var price = new ItemStack(Items.EMERALD, 3);
            var cost = new net.minecraft.world.item.trading.ItemCost(price.getItemHolder(), 3, net.minecraft.core.component.DataComponentExactPredicate.EMPTY, price);
            var offers = new net.minecraft.world.item.trading.MerchantOffers();
            offers.add(new net.minecraft.world.item.trading.MerchantOffer(cost, java.util.Optional.empty(), new ItemStack(Items.BREAD, 6), 0, 16, 2, 0.05F, 0));
            call(z, "setTradeOffers", offers);
            var kept = (net.minecraft.world.item.trading.MerchantOffers) get(z, "ZombieVillager$tradeOffers");
            check(out, "kept offers", 1, kept.size());
            check(out, "kept result", 6, kept.get(0).getResult().getCount());
            var gossip = new CompoundTag();
            gossip.putIntArray("Target", org.domi.furnace.compat.nms.NbtUuids.ints(sp.getUUID()));
            gossip.putString("Type", "trading");
            gossip.putInt("Value", 5);
            var list = new net.minecraft.nbt.ListTag();
            list.add(gossip);
            call(z, "setGossips", list);
            check(out, "gossips", list, get(z, "ZombieVillager$gossips"));
            var data = (net.minecraft.world.entity.npc.VillagerData) call(z, "getVillagerData");
            // 직업은 태어날 때 무작위라 지금과 다른 것으로 바꾼다(같으면 거래를 버리지 않는다)
            var librarian = net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN;
            call(z, "setVillagerData", data.withProfession(net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(data.profession().is(librarian) ? net.minecraft.world.entity.npc.VillagerProfession.FARMER : librarian)));
            check(out, "a new profession drops the offers", null, get(z, "ZombieVillager$tradeOffers"));
            return null;
        });
    }

    private static void motions(List<String> out) {
        Entity panda = spawn(EntityType.PANDA, 8.5, 0.5);
        on(() -> {
            call(panda, "handleRoll");
            call(panda, "handleRoll");
            var d = (net.minecraft.world.phys.Vec3) get(panda, "Panda$rollDelta");
            check(out, "roll speed", true, Math.abs(d.horizontalDistance() - 0.2) < 1.0E-3);
            return null;
        });
        Entity squid = spawn(EntityType.SQUID, 8.5, 4.5);
        on(() -> {
            set(squid, "Squid$xBodyRotO", 90.0F);
            var v = (net.minecraft.world.phys.Vec3) call(squid, "rotateVector", new net.minecraft.world.phys.Vec3(0.0, -1.0, 0.0));
            check(out, "a level squid squirts sideways", true, Math.abs(v.y) < 1.0E-3 && Math.abs(v.length() - 1.0) < 1.0E-3);
            return null;
        });
        Entity slime = spawn(EntityType.SLIME, 8.5, 6.5), breeze = spawn(EntityType.BREEZE, 8.5, 8.5), parrot = spawn(EntityType.PARROT, 8.5, 10.5);
        on(() -> {
            field(slime, "targetSquish", 1.0F);
            call(slime, "decreaseSquish");
            check(out, "squish shrinks", 0.6F, field(slime, "targetSquish"));
            check(out, "jump trail", breeze, call(breeze, "resetJumpTrail"));
            check(out, "a new parrot waits", false, call(parrot, "canSitOnShoulder"));
            set(parrot, "ShoulderRidingEntity$rideCooldownCounter", 101);
            check(out, "then it may sit", true, call(parrot, "canSitOnShoulder"));
            return null;
        });
    }
}
