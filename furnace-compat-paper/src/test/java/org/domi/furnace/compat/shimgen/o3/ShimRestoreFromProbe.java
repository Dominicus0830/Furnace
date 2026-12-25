package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/** {@link RestoreFromShellTest} 의 shim 쪽. */
public final class ShimRestoreFromProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimRestoreFromProbe() {}

    private static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 이름과 인자 수로 찾은 메서드(하위 → 상위) — 전체 껍데기에만 있는 것. */
    private static Object call(Object self, String name, Object... args) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(self, args);
                } catch (InvocationTargetException e) {
                    if (e.getCause() instanceof RuntimeException r) throw r;
                    throw new IllegalStateException(e.getCause());
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no method " + name + " in " + self.getClass());
    }

    private static Entity make(EntityType<?> type, double dx) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z(), 30.0F, 0.0F);
        return m;
    }

    private static Entity spawn(EntityType<?> type, double dx) {
        Entity m = make(type, dx);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    /** 한 시나리오의 예외를 결과에 싣고 다음으로 간다. */
    private static void scenario(List<String> out, String name, Runnable body) {
        try {
            body.run();
        } catch (Throwable t) {
            Throwable c = t;
            while (c.getCause() != null) c = c.getCause();
            var trace = c.getStackTrace();
            out.add(name + " threw " + c + " at " + java.util.Arrays.toString(java.util.Arrays.copyOf(trace, Math.min(12, trace.length))));
        }
    }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            TestPlayer a = server.join("FromA"), b = server.join("ToB");
            server.awaitPlayersTicking();
            var loc = Bukkit.getPlayer(a.uuid()).getLocation();
            at = new org.domi.furnace.api.world.BlockPos(loc.getBlockX() + 3, loc.getBlockY(), loc.getBlockZ());

            scenario(out, "clone", () -> clone(out));
            scenario(out, "owners", () -> owners(out));
            scenario(out, "players", () -> players(out, a, b));
            scenario(out, "section", () -> section(out, a));
            scenario(out, "outside player", () -> outside(out, a));
        } finally {
            server.close();
        }
        return out;
    }

    /** 플러그인의 차원 이동 흉내: 새로 만들어 restoreFrom, 옛 것을 지우고 넣는다. Paper 처럼 쥐고 있던 Bukkit 객체가 새 엔티티를 따라온다. */
    private static void clone(List<String> out) {
        Entity old = spawn(EntityType.COW, 0);
        var held = (org.bukkit.entity.Cow) on(old::getBukkitEntity);
        var key = new org.bukkit.NamespacedKey("probe", "mark");
        on(() -> {
            held.setCustomName("Bessie");
            held.setHealth(4.0);
            held.setBaby();
            held.setFireTicks(200);
            held.getPersistentDataContainer().set(key, org.bukkit.persistence.PersistentDataType.INTEGER, 7);
            call(old, "setPortalCooldown", 123);
            return null;
        });
        var uuid = old.getUUID();
        Entity copy = make(EntityType.COW, 2);
        on(() -> { copy.restoreFrom(old); return null; });
        check(out, "uuid", uuid, copy.getUUID());
        check(out, "bukkit object follows", true, on(() -> copy.getBukkitEntity() == held));
        check(out, "old handle keeps its own object", true, on(() -> old.getBukkitEntity() != held && old.getBukkitEntity().getUniqueId().equals(uuid)));
        check(out, "held points at the copy", true, ((org.bukkit.craftbukkit.entity.CraftEntity) held).getHandle() == copy);
        on(() -> { call(old, "discard"); return null; });
        on(() -> { level.addDuringTeleport(copy); return null; });
        server.tickUntil(() -> on(() -> level.getEntity(uuid) != null), "copy added");
        check(out, "Bukkit.getEntity gives the held object", true, on(() -> Bukkit.getEntity(uuid) == held));
        on(() -> {
            check(out, "name", "Bessie", held.getCustomName());
            check(out, "health", 4.0, held.getHealth());
            check(out, "baby", false, held.isAdult());
            check(out, "fire", true, held.getFireTicks() > 0);
            check(out, "pdc", 7, held.getPersistentDataContainer().get(key, org.bukkit.persistence.PersistentDataType.INTEGER));
            check(out, "portal cooldown", true, (int) call(copy, "getPortalCooldown") > 100);
            // 저장에 든 자리가 옮겨 온다(Paper load)
            check(out, "position", at.x() + 0.0, held.getLocation().getX());
            check(out, "yaw", 30.0F, held.getLocation().getYaw());
            return null;
        });
        // 월드의 다른 UUID 엔티티에는 못 옮긴다(서버 색인) — 아무것도 바뀌지 않고 거절한다
        Entity other = spawn(EntityType.COW, 4);
        var otherId = other.getUUID();
        boolean refused = on(() -> {
            try {
                other.restoreFrom(copy);
                return false;
            } catch (UnsupportedOperationException e) {
                return true;
            }
        });
        check(out, "another uuid in a world is refused", true, refused);
        check(out, "refused copy changes nothing", true, on(() -> other.getUUID().equals(otherId) && copy.getBukkitEntity() == held));
    }

    private static void owners(List<String> out) {
        var cow = spawn(EntityType.COW, 6);
        var thrower = on(cow::getBukkitEntity);

        Entity item = make(EntityType.ITEM, 7);
        var bItem = (org.bukkit.entity.Item) item.getBukkitEntity();
        bItem.setItemStack(new ItemStack(Material.STONE, 3));
        if (!on(() -> level.addFreshEntity(item, SpawnReason.CUSTOM))) throw new IllegalStateException("item not added");
        on(() -> { bItem.setThrower(thrower.getUniqueId()); return null; });
        Entity item2 = make(EntityType.ITEM, 7);
        on(() -> { item2.restoreFrom(item); return null; });
        check(out, "item object follows", true, on(() -> item2.getBukkitEntity() == bItem));
        on(() -> { call(item, "discard"); return null; });
        on(() -> { level.addDuringTeleport(item2); return null; });
        on(() -> {
            check(out, "item stack", new ItemStack(Material.STONE, 3), bItem.getItemStack());
            check(out, "item thrower", thrower.getUniqueId(), bItem.getThrower());
            return null;
        });

        Entity arrow = spawn(EntityType.ARROW, 8);
        var bArrow = (org.bukkit.entity.Arrow) on(arrow::getBukkitEntity);
        on(() -> { bArrow.setShooter((org.bukkit.entity.LivingEntity) thrower); return null; });
        Entity arrow2 = make(EntityType.ARROW, 8);
        on(() -> { arrow2.restoreFrom(arrow); return null; });
        on(() -> { call(arrow, "discard"); return null; });
        on(() -> { level.addDuringTeleport(arrow2); return null; });
        check(out, "arrow shooter", true, on(() -> bArrow.getShooter() != null && ((org.bukkit.entity.Entity) bArrow.getShooter()).getUniqueId().equals(thrower.getUniqueId())));

        Entity tnt = spawn(EntityType.TNT, 9);
        var bTnt = (org.bukkit.entity.TNTPrimed) on(tnt::getBukkitEntity);
        on(() -> { bTnt.setSource(thrower); bTnt.setFuseTicks(999); return null; });
        Entity tnt2 = make(EntityType.TNT, 9);
        on(() -> { tnt2.restoreFrom(tnt); return null; });
        on(() -> { call(tnt, "discard"); return null; });
        on(() -> { level.addDuringTeleport(tnt2); return null; });
        on(() -> {
            check(out, "tnt source", thrower.getUniqueId(), bTnt.getSource() == null ? null : bTnt.getSource().getUniqueId());
            check(out, "tnt fuse", true, bTnt.getFuseTicks() > 900);
            bTnt.remove();
            return null;
        });

        Entity vex = spawn(EntityType.VEX, 10);
        Entity zombie = spawn(EntityType.ZOMBIE, 11);
        on(() -> { call(vex, "setOwner", zombie); return null; });
        Entity vex2 = make(EntityType.VEX, 10);
        on(() -> { call(vex2, "restoreFrom", vex); return null; });
        on(() -> { call(vex, "discard"); return null; });
        on(() -> { level.addDuringTeleport(vex2); return null; });
        check(out, "vex owner", true, on(() -> call(vex2, "getOwner") == zombie));
        on(() -> { call(zombie, "discard"); call(vex2, "discard"); return null; });
    }

    private static void players(List<String> out, TestPlayer a, TestPlayer b) {
        CraftPlayer from = (CraftPlayer) Bukkit.getPlayer(a.uuid()), to = (CraftPlayer) Bukkit.getPlayer(b.uuid());
        ServerPlayer src = from.getHandle(), dst = to.getHandle();
        var death = new org.bukkit.Location(from.getWorld(), 10, 20, 30);
        on(() -> {
            from.setGameMode(GameMode.ADVENTURE);
            from.getInventory().setItem(2, new ItemStack(Material.DIAMOND, 5));
            from.getInventory().setHelmet(new ItemStack(Material.IRON_HELMET));
            from.getInventory().setHeldItemSlot(2);
            from.getEnderChest().setItem(4, new ItemStack(Material.EMERALD, 2));
            from.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).setBaseValue(30);
            from.setFoodLevel(11);
            from.setSaturation(3);
            from.exhaustionLevel = 1.5F;
            from.setLevel(12);
            from.setExp(0.5F);
            from.setTotalExperience(345);
            call(src, "setScore", 77);
            from.setEnchantmentSeed(4242);
            from.setLastDeathLocation(death);
            return null;
        });
        server.tickUntil(() -> on(() -> from.getInventory().getHeldItemSlot() == 2 && from.getMaxHealth() == 30.0), "held slot and max health");
        on(() -> { from.setHealth(25); return null; });
        on(() -> { dst.restoreFrom(src, true); return null; });
        server.tickUntil(() -> on(() -> to.getInventory().getHeldItemSlot() == 2), "copied held slot");
        for (int i = 0; i < 3; i++) server.tick();
        on(() -> {
            check(out, "game mode", GameMode.ADVENTURE, to.getGameMode());
            check(out, "item", new ItemStack(Material.DIAMOND, 5), to.getInventory().getItem(2));
            check(out, "helmet", new ItemStack(Material.IRON_HELMET), to.getInventory().getHelmet());
            check(out, "ender chest", new ItemStack(Material.EMERALD, 2), to.getEnderChest().getItem(4));
            check(out, "max health base", 30.0, to.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getBaseValue());
            check(out, "health", 25.0, to.getHealth());
            check(out, "food", 11, to.getFoodLevel());
            check(out, "saturation", 3.0F, to.getSaturation());
            check(out, "exhaustion", 1.5F, to.getExhaustion());
            check(out, "level", 12, to.getLevel());
            check(out, "exp", 0.5F, to.getExp());
            check(out, "total exp", 345, to.getTotalExperience());
            check(out, "score", 77, ((org.domi.furnace.server.plugin.PlayerHandle) b.player()).handle().vitals().score());
            check(out, "enchantment seed", 4242, to.getEnchantmentSeed());
            check(out, "death location", death, to.getLastDeathLocation());
            return null;
        });

        // alive=false, keepInventory 끔: 소지품·경험치는 그대로, 나머지는 옮긴다
        on(() -> {
            to.getInventory().clear();
            to.setLevel(1);
            to.setHealth(10);
            from.setGameMode(GameMode.SURVIVAL);
            return null;
        });
        on(() -> { dst.restoreFrom(src, false); return null; });
        on(() -> {
            check(out, "dead copy keeps inventory", null, to.getInventory().getItem(2));
            check(out, "dead copy keeps level", 1, to.getLevel());
            check(out, "dead copy keeps health", 10.0, to.getHealth());
            check(out, "dead copy game mode", GameMode.SURVIVAL, to.getGameMode());
            return null;
        });
        on(() -> { from.getWorld().setGameRule(org.bukkit.GameRule.KEEP_INVENTORY, true); return null; });
        on(() -> { dst.restoreFrom(src, false); return null; });
        on(() -> {
            check(out, "keepInventory item", new ItemStack(Material.DIAMOND, 5), to.getInventory().getItem(2));
            check(out, "keepInventory level", 12, to.getLevel());
            return null;
        });
    }

    /** 플러그인이 만든 월드 밖 플레이어가 접속한 플레이어의 값을 베낀다(NPC 플러그인). */
    private static void outside(List<String> out, TestPlayer a) {
        ServerPlayer src = ((CraftPlayer) Bukkit.getPlayer(a.uuid())).getHandle();
        ServerPlayer npc = on(() -> new ServerPlayer(net.minecraft.server.MinecraftServer.getServer(), level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Npc"), net.minecraft.server.level.ClientInformation.createDefault()));
        on(() -> { npc.restoreFrom(src, true); return null; });
        check(out, "npc level", 12, on(() -> npc.getBukkitEntity().getLevel()));
        check(out, "npc item", new ItemStack(Material.DIAMOND, 5), on(() -> npc.getBukkitEntity().getInventory().getItem(2)));
    }

    private static void section(List<String> out, TestPlayer a) {
        ServerPlayer p = ((CraftPlayer) Bukkit.getPlayer(a.uuid())).getHandle();
        var l = Bukkit.getPlayer(a.uuid()).getLocation();
        var here = net.minecraft.core.SectionPos.of(l.getBlockX() >> 4, l.getBlockY() >> 4, l.getBlockZ() >> 4);
        check(out, "last section is where the player is", here, on(p::getLastSectionPos));
        var fake = net.minecraft.core.SectionPos.of(5, 6, 7);
        on(() -> { p.setLastSectionPos(fake); return null; });
        check(out, "written section", fake, on(p::getLastSectionPos));
        on(() -> { p.absMoveTo(l.getX() + 0.25, l.getY(), l.getZ(), 0, 0); return null; });
        check(out, "moving records the real section again", here, on(p::getLastSectionPos));
    }
}
