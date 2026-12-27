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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 남은 엔티티 메서드(2026-12-23): 자리·상자, 표시 엔티티, 피해·책 이벤트, 플레이어 공격 — 전체 껍데기 쪽({@link EntityRestShellTest}). */
public final class ShimEntityRestProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimEntityRestProbe() {}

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

    /** 서버에 잇지 않은(처음 값 그대로인) 껍데기 필드. */
    private static Object field(Object self, String name) {
        try {
            return self.getClass().getField(name).get(self);
        } catch (ReflectiveOperationException e) {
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

    /** 이름과 인자 수로 찾은 정적 메서드. */
    private static Object callStatic(Class<?> owner, String name, Object... args) {
        for (Method m : owner.getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length || !java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
            try {
                m.setAccessible(true);
                return m.invoke(null, args);
            } catch (InvocationTargetException e) {
                throw rethrow(e);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("no static method " + name + " in " + owner);
    }

    /** 앞 인자들의 형이 맞는 생성자. */
    private static Object construct(Class<?> type, Object... args) {
        for (var c : type.getDeclaredConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length != args.length) continue;
            boolean fits = true;
            for (int i = 0; i < p.length; i++) fits &= p[i].isPrimitive() || p[i].isInstance(args[i]);
            if (!fits) continue;
            try {
                c.setAccessible(true);
                return c.newInstance(args);
            } catch (InvocationTargetException e) {
                throw rethrow(e);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("no constructor of " + type + " takes " + List.of(args));
    }

    public static List<String> run() throws Exception {
        var jar = org.domi.furnace.compat.paper.fixtures.Jars.bukkit(java.nio.file.Files.createTempDirectory("rest").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.20'
                """, org.domi.furnace.compat.paper.fixtures.OrderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Parts");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            guarded(out, "positions", () -> positions(out));
            guarded(out, "displays", () -> displays(out));
            guarded(out, "damage events", () -> damageEvents(out));
            guarded(out, "books", () -> books(out, sp));
            guarded(out, "texts", () -> texts(out));
            guarded(out, "player", () -> player(out, sp));
        } finally {
            server.close();
        }
        return out;
    }

    /** 한 묶음이 던져도 나머지를 마저 본다. */
    private static void guarded(List<String> out, String what, Runnable part) {
        try {
            part.run();
        } catch (RuntimeException | LinkageError e) {
            var at = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(at));
            out.add(what + " threw " + at);
        }
    }

    /** 자리만 바꾸는 setPosRaw 도 Paper 처럼 충돌 상자를 옮기고, 청크 단계와 단단한 충돌 여부를 읽는다. */
    private static void positions(List<String> out) {
        Entity cow = spawn(EntityType.COW, 2.5, 0.5);
        on(() -> {
            call(cow, "setPosRaw", at.x() + 3.5, (double) at.y(), at.z() + 0.5, true);
            check(out, "x", at.x() + 3.5, cow.getX());
            check(out, "box follows", at.x() + 3.5, (cow.getBoundingBox().minX + cow.getBoundingBox().maxX) / 2);
            check(out, "chunk status", net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING, get(cow, "Entity$chunkStatus"));
            check(out, "updating section status", false, get(cow, "Entity$updatingSectionStatus"));
            check(out, "a cow is soft", false, call(cow, "hardCollides"));
            cow.discard();
            return null;
        });
        check(out, "a boat is hard", true, call(make(EntityType.BOAT, 0.5, 0.5), "hardCollides"));
    }

    private static void displays(List<String> out) {
        Entity item = spawn(EntityType.ITEM_DISPLAY, 1.5, 1.5);
        on(() -> {
            var slot = call(item, "getSlot", 0);
            check(out, "slot set", true, call(slot, "set", new ItemStack(Items.DIAMOND, 1)));
            check(out, "slot get", Items.DIAMOND, ((ItemStack) call(slot, "get")).getItem());
            check(out, "the entity holds it", org.bukkit.Material.DIAMOND, ((org.bukkit.entity.ItemDisplay) item.getBukkitEntity()).getItemStack().getType());
            check(out, "render state is client only", null, call(item, "renderState"));
            var bukkit = (org.bukkit.entity.Display) item.getBukkitEntity();
            bukkit.setDisplayWidth(2.0F);
            bukkit.setDisplayHeight(3.0F);
            check(out, "culling box", new net.minecraft.world.phys.AABB(at.x() + 0.5, at.y(), at.z() + 0.5, at.x() + 2.5, at.y() + 3.0, at.z() + 2.5),
                    call(item, "getBoundingBoxForCulling"));
            item.discard();
            return null;
        });
        Entity crystal = spawn(EntityType.END_CRYSTAL, 1.5, 1.5);
        on(() -> {
            check(out, "a placed crystal is not from the fight", false, get(crystal, "EndCrystal$generatedByDragonFight"));
            set(crystal, "EndCrystal$generatedByDragonFight", true);
            check(out, "the server crystal holds the mark", true, get(crystal, "EndCrystal$generatedByDragonFight"));
            crystal.discard();
            return null;
        });
    }

    /** 이벤트 하나를 잠깐 듣는다. */
    private static <E extends org.bukkit.event.Event> void listen(Class<E> type, java.util.function.Consumer<E> handler, Runnable during) {
        var listener = new org.bukkit.event.Listener() {};
        Bukkit.getPluginManager().registerEvent(type, listener, org.bukkit.event.EventPriority.NORMAL, (l, e) -> { if (type.isInstance(e)) handler.accept(type.cast(e)); },
                Bukkit.getPluginManager().getPlugin("Order"));
        try {
            during.run();
        } finally {
            org.bukkit.event.HandlerList.unregisterAll(listener);
        }
    }

    /** NMS 몸통이 부르는 피해 이벤트 공장: 까닭·때린 것·단계 값, 취소 기록. */
    private static void damageEvents(List<String> out) {
        Entity stand = spawn(EntityType.ARMOR_STAND, 2.5, 2.5);
        Entity zombie = spawn(EntityType.ZOMBIE, 3.5, 2.5);
        on(() -> {
            var seen = new ArrayList<org.bukkit.event.entity.EntityDamageEvent>();
            var sources = level.damageSources();
            boolean[] cancel = {false};
            listen(org.bukkit.event.entity.EntityDamageEvent.class, e -> {
                seen.add(e);
                if (cancel[0]) e.setCancelled(true);
            }, () -> {
                check(out, "not cancelled", false, org.bukkit.craftbukkit.event.CraftEventFactory.handleNonLivingEntityDamageEvent(stand, sources.lava(), 4.0));
                check(out, "cause", org.bukkit.event.entity.EntityDamageEvent.DamageCause.LAVA, seen.get(0).getCause());
                check(out, "damage", 4.0, seen.get(0).getDamage());
                check(out, "last cause", true, stand.getBukkitEntity().getLastDamageCause() == seen.get(0));
                check(out, "zero cancels", true, org.bukkit.craftbukkit.event.CraftEventFactory.handleNonLivingEntityDamageEvent(stand, sources.lava(), 0.0));
                set(stand, "Entity$lastDamageCancelled", false);
                cancel[0] = true;
                check(out, "cancelled", true, org.bukkit.craftbukkit.event.CraftEventFactory.handleNonLivingEntityDamageEvent(stand,
                        sources.mobAttack((net.minecraft.world.entity.LivingEntity) zombie), 3.0));
                check(out, "remembered", true, get(stand, "Entity$lastDamageCancelled"));
                var last = seen.get(seen.size() - 1);
                check(out, "by entity", true, last instanceof org.bukkit.event.entity.EntityDamageByEntityEvent by && by.getDamager().getUniqueId().equals(zombie.getUUID()));
                check(out, "attack", org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK, last.getCause());
            });
            stand.discard();
            zombie.discard();
            return null;
        });
    }

    /** 엔티티 설명 글의 줄(이름·종류·UUID)은 Paper 몸통이 만들어 둔다. */
    private static void texts(List<String> out) {
        var id = java.util.UUID.randomUUID();
        var info = new net.minecraft.network.chat.HoverEvent.EntityTooltipInfo(EntityType.PIG, id, net.minecraft.network.chat.Component.literal("Babe"));
        var lines = (List<?>) call(info, "getTooltipLines");
        check(out, "tooltip lines", 3, lines.size());
        check(out, "tooltip name", "Babe", ((net.minecraft.network.chat.Component) lines.get(0)).getString());
        check(out, "tooltip id", id.toString(), ((net.minecraft.network.chat.Component) lines.get(2)).getString());
        check(out, "made once", true, lines == call(info, "getTooltipLines"));
    }

    private static void books(List<String> out, ServerPlayer sp) {
        on(() -> {
            var held = new ItemStack(Items.WRITABLE_BOOK);
            var signed = new ItemStack(Items.WRITTEN_BOOK);
            listen(org.bukkit.event.player.PlayerEditBookEvent.class, e -> {
                check(out, "signing", true, e.isSigning());
                check(out, "slot", 2, e.getSlot());
                var meta = e.getNewBookMeta();
                meta.setTitle("바꾼 제목");
                meta.setAuthor("Parts");
                e.setNewBookMeta(meta);
            }, () -> {
                var back = org.bukkit.craftbukkit.event.CraftEventFactory.handleEditBookEvent(sp, 2, held, signed);
                check(out, "same stack", true, back == held);
                check(out, "signed", Items.WRITTEN_BOOK, held.getItem());
                check(out, "title", "바꾼 제목", ((org.bukkit.inventory.meta.BookMeta) org.bukkit.craftbukkit.inventory.CraftItemStack.getItemMeta(held)).getTitle());
            });
            var kept = new ItemStack(Items.WRITABLE_BOOK);
            listen(org.bukkit.event.player.PlayerEditBookEvent.class, e -> e.setCancelled(true),
                    () -> org.bukkit.craftbukkit.event.CraftEventFactory.handleEditBookEvent(sp, 2, kept, signed));
            check(out, "cancelled signing keeps the book", Items.WRITABLE_BOOK, kept.getItem());
            return null;
        });
    }

    private static void player(List<String> out, ServerPlayer sp) {
        Entity pig = spawn(EntityType.PIG, 1.5, 0.5);
        on(() -> {
            float before = ((net.minecraft.world.entity.LivingEntity) pig).getHealth();
            sp.attack(pig);
            check(out, "the pig was hit", true, ((net.minecraft.world.entity.LivingEntity) pig).getHealth() < before);
            pig.discard();
            set(sp.connection, "ServerGamePacketListenerImpl$clientBrandName", "probe");
            check(out, "brand on the listener", "probe", call(sp.connection, "getClientBrandName"));
            check(out, "brand", "probe", sp.getBukkitEntity().getClientBrandName());
            check(out, "patrol delay", 0, field(sp, "patrolSpawnDelay"));
            return null;
        });
    }
}
