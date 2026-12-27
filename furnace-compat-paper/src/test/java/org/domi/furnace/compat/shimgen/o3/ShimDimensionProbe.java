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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 다른 레벨로 옮기기·지움 표시·갑옷 거치대 부수기(2026-12-22, docs/compat/entity-dimension-2026-12-22.md) — 전체 껍데기 쪽({@link DimensionShellTest}). */
public final class ShimDimensionProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimDimensionProbe() {}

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
        Entity m = type.create(level);
        m.moveTo(at.x() + dx, at.y(), at.z() + dz, 0.0F, 0.0F);
        return m;
    }

    private static Entity spawn(EntityType<?> type, double dx, double dz) {
        Entity m = make(type, dx, dz);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    /** 호환 계층이 스스로 부르는 Bukkit 이벤트를 듣는다(플러그인 자리는 이름만 있는 대역). 서버가 내는 이벤트는 {@link Heard}. */
    @SuppressWarnings("unchecked")
    private static <E extends org.bukkit.event.Event> void listen(Class<E> type, java.util.function.Consumer<E> body) {
        var plugin = (org.bukkit.plugin.Plugin) java.lang.reflect.Proxy.newProxyInstance(ShimDimensionProbe.class.getClassLoader(),
                new Class<?>[] {org.bukkit.plugin.Plugin.class}, (p, m, a) -> switch (m.getName()) {
                    case "isEnabled" -> true;
                    case "getName", "toString" -> "Probe";
                    case "hashCode" -> 7;
                    case "equals" -> p == a[0];
                    default -> null;
                });
        try {
            var handlers = (org.bukkit.event.HandlerList) type.getMethod("getHandlerList").invoke(null);
            handlers.register(new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
                if (type.isInstance(e)) body.accept((E) e);
            }, org.bukkit.event.EventPriority.NORMAL, plugin, false));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 서버가 내는 이벤트. */
    public static final class Heard implements org.domi.furnace.api.event.Listener {
        final List<String> removed = new java.util.concurrent.CopyOnWriteArrayList<>();
        final List<String> teleports = new java.util.concurrent.CopyOnWriteArrayList<>();

        @org.domi.furnace.api.event.Subscribe
        public void removed(org.domi.furnace.api.event.entity.EntityRemoveEvent e) { removed.add(e.entity().type() + " " + e.cause()); }

        final List<String> spawned = new java.util.concurrent.CopyOnWriteArrayList<>();

        @org.domi.furnace.api.event.Subscribe
        public void spawn(org.domi.furnace.api.event.entity.CreatureSpawnEvent e) { spawned.add(e.entity().type() + " " + e.reason()); }

        @org.domi.furnace.api.event.Subscribe
        public void teleport(org.domi.furnace.api.event.entity.EntityTeleportEvent e) {
            if (e.entity().type().endsWith("sheep")) e.setCancelled(true);
        }

        @org.domi.furnace.api.event.Subscribe
        public void teleport(org.domi.furnace.api.event.player.PlayerTeleportEvent e) { teleports.add(e.cause() + " " + e.to().world()); }
    }

    private static final Heard HEARD = new Heard();

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).multiWorld(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Mover");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            server.api().events().register(server.plugin(CompatTestPlugin.class), HEARD);
            removal(out);
            shoulder(out, sp);
            armorStand(out);
            ServerLevel nether = ((CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("below").environment(org.bukkit.World.Environment.NETHER)
                    .type(org.bukkit.WorldType.FLAT))).getHandle();
            dimensions(out, nether);
        } finally {
            server.close();
        }
        return out;
    }

    /** 지움 표시: 하위 종류의 remove 를 거치지 않는다. */
    private static void removal(List<String> out) {
        var cow = spawn(EntityType.COW, 2.5, 0.5);
        var pig = spawn(EntityType.PIG, 3.5, 0.5);
        on(() -> {
            cow.setRemoved(Entity.RemovalReason.DISCARDED);
            check(out, "removed", true, cow.isRemoved());
            check(out, "reason", Entity.RemovalReason.DISCARDED, call(cow, "getRemovalReason"));
            pig.setRemoved(Entity.RemovalReason.DISCARDED);
            check(out, "pig removed", true, pig.isRemoved());
            return null;
        });
    }

    /** 어깨 앵무새 내려놓기(Paper releaseLeftShoulderEntity·removeEntitiesOnShoulder)와 addWithUUID·addDuringTeleport. */
    private static void shoulder(List<String> out, ServerPlayer sp) {
        server.tick(30);   // removeEntitiesOnShoulder 는 앉힌 지 20틱 뒤부터
        HEARD.spawned.clear();
        on(() -> {
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.putString("id", "minecraft:parrot");
            call(sp, "setShoulderEntityLeft", tag.copy());
            call(sp, "setShoulderEntityRight", tag.copy());
            Entity left = (Entity) call(sp, "releaseLeftShoulderEntity");
            check(out, "left parrot in the world", true, level.getWorld().getEntity(left.getUUID()) != null);
            check(out, "parrot belongs to the player", sp.getUUID(), ((org.bukkit.entity.Tameable) left.getBukkitEntity()).getOwnerUniqueId());
            check(out, "parrot reason (Paper load: 이유 없는 저장 동물)", org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.NATURAL, left.getBukkitEntity().getEntitySpawnReason());
            check(out, "left shoulder empty", true, ((net.minecraft.nbt.CompoundTag) call(sp, "getShoulderEntityLeft")).isEmpty());
            int before = level.getWorld().getEntitiesByClass(org.bukkit.entity.Parrot.class).size();
            call(sp, "removeEntitiesOnShoulder");
            check(out, "right parrot released", before + 1, level.getWorld().getEntitiesByClass(org.bukkit.entity.Parrot.class).size());
            check(out, "right shoulder empty", true, ((net.minecraft.nbt.CompoundTag) call(sp, "getShoulderEntityRight")).isEmpty());
            Entity cow = make(EntityType.COW, 2.5, 6.5);
            check(out, "addWithUUID", true, call(level, "addWithUUID", cow));
            check(out, "cow in the world", true, cow.furnaceInWorld());
            Entity pig = make(EntityType.PIG, 2.5, 6.5);
            level.addDuringTeleport(pig);
            check(out, "addDuringTeleport", true, pig.furnaceInWorld());
            return null;
        });
        check(out, "spawn events", List.of("minecraft:parrot SHOULDER_ENTITY", "minecraft:parrot SHOULDER_ENTITY", "minecraft:cow DEFAULT"), List.copyOf(HEARD.spawned));
    }

    private static void armorStand(List<String> out) {
        List<String> seen = new java.util.concurrent.CopyOnWriteArrayList<>();
        boolean[] cancel = {true};
        listen(org.bukkit.event.entity.EntityDeathEvent.class, e -> {
            StringBuilder b = new StringBuilder();
            for (var d : e.getDrops()) b.append(d.getType()).append(' ');
            seen.add(e.getEntityType() + " " + b + e.shouldPlayDeathSound() + " " + e.getDeathSound());
            if (cancel[0]) e.setCancelled(true);
            else e.getDrops().add(new org.bukkit.inventory.ItemStack(org.bukkit.Material.GOLD_INGOT, 3));
        });
        var stand = (net.minecraft.world.entity.LivingEntity) spawn(EntityType.ARMOR_STAND, 4.5, 2.5);
        on(() -> {
            ((org.bukkit.entity.ArmorStand) stand.getBukkitEntity()).setItem(org.bukkit.inventory.EquipmentSlot.HEAD, new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND_HELMET));
            call(stand, "kill");
            check(out, "cancelled kill keeps it", false, stand.isRemoved());
            cancel[0] = false;
            call(stand, "brokenByPlayer", level.damageSources().generic());
            check(out, "helmet slot emptied", true, stand.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty());
            call(stand, "kill");
            check(out, "killed", true, stand.isRemoved());
            return null;
        });
        check(out, "death events", List.of("ARMOR_STAND true ENTITY_ARMOR_STAND_BREAK",
                "ARMOR_STAND ARMOR_STAND DIAMOND_HELMET true ENTITY_ARMOR_STAND_BREAK",
                "ARMOR_STAND true ENTITY_ARMOR_STAND_BREAK"), List.copyOf(seen));
        server.tick(2);
        var items = on(() -> level.getWorld().getNearbyEntities(new org.bukkit.Location(level.getWorld(), at.x() + 4.5, at.y(), at.z() + 2.5), 4, 4, 4).stream()
                .filter(e -> e instanceof org.bukkit.entity.Item).map(e -> ((org.bukkit.entity.Item) e).getItemStack())
                .map(i -> i.getType() + "x" + i.getAmount()).sorted().toList());
        check(out, "dropped", List.of("ARMOR_STANDx1", "DIAMOND_HELMETx1", "GOLD_INGOTx3", "GOLD_INGOTx3"), items);
    }

    private static boolean await(java.util.function.BooleanSupplier done) {
        long end = System.nanoTime() + 20_000_000_000L;   // 목적지 청크를 만드는 동안(벽시계)
        while (!done.getAsBoolean() && System.nanoTime() < end) server.tick(1);
        return done.getAsBoolean();
    }

    /** 목적지 region 에서 본 그 레벨에 같은 UUID 의 엔티티가 있고, 옮긴 객체가 그것을 가리키는가. */
    private static boolean there(ServerLevel target, double x, Entity e) {
        return server.await(target.getWorld().furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos((int) Math.floor(x), 80, 0))
                .submit(() -> target.getWorld().getEntity(e.getUUID()) != null && e.level() == target));
    }

    /** 1.20.1 {@code Entity#teleportTo(ServerLevel, …)}: 다른 레벨로 옮긴 객체가 그 레벨에서 보인다. */
    private static void dimensions(List<String> out, ServerLevel nether) {
        var cow = spawn(EntityType.COW, 1.5, 4.5);
        boolean moved = on(() -> cow.teleportTo(nether, 120.5, 80.0, 0.5, java.util.Set.of(), 10.0F, 0.0F));
        check(out, "teleportTo another level", true, moved);
        check(out, "teleported cow arrives", true, await(() -> there(nether, 120.5, cow)));
        // changeDimension: 닿을 자리는 Paper 몸통(findDimensionEntryPoint)이 정한다. 엔드는 돌 발판, 지옥은 포털이 있어야 한다(플레이어가 아니면 만들지 않는다)
        List<String> asked = new java.util.concurrent.CopyOnWriteArrayList<>();
        listen(org.bukkit.event.entity.EntityPortalEvent.class, e -> asked.add(e.getEntityType() + " " + e.getTo().getWorld().getEnvironment() + " " + e.getSearchRadius()));
        ServerLevel end = ((CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("far").environment(org.bukkit.World.Environment.THE_END)
                .type(org.bukkit.WorldType.FLAT))).getHandle();
        var pig = spawn(EntityType.PIG, 2.5, 4.5);
        check(out, "changeDimension to the end", pig, on(() -> pig.changeDimension(end)));
        check(out, "pig arrives on the end platform", true, await(() -> there(end, 100.5, pig)));
        var goat = spawn(EntityType.GOAT, 3.5, 4.5);
        check(out, "no portal in the nether", null, on(() -> goat.changeDimension(nether)));
        check(out, "goat stays", true, on(() -> goat.level() == level && !goat.isRemoved()));
        check(out, "portal events", List.of("PIG THE_END 0", "GOAT NETHER 16"), List.copyOf(asked));
    }
}
