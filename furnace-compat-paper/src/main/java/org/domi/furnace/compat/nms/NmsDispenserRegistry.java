package org.domi.furnace.compat.nms;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.AbstractMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.internal.ChunkInternals;

/**
 * {@code DispenserBlock.DISPENSER_REGISTRY}(2026-12-20): 아이템 → 발사기 동작 표. Paper 는 부트스트랩이 채운 바닐라 동작 위에 플러그인이
 * {@code registerBehavior}(곧 put)로 덮어쓰는데, 여기서는 서버 발사기가 서버 쪽 표({@code DispenseBehaviors})를 쓰므로 두 방향을 잇는다.
 * <ul>
 *   <li>put(item, 동작): 서버 표에 "그 칸·그 스택으로 이 동작을 부르는" 후크를 얹는다({@link ChunkInternals#registerDispense}). 서버 발사기가 쏠 때
 *       플러그인 동작(NMS BlockSource·ItemStack 을 받는다)이 불리고 돌려준 스택이 그 칸에 남는다.</li>
 *   <li>get(item): 플러그인이 얹은 것이 있으면 그것, 없으면 서버의 지금 동작을 NMS DispenseItemBehavior 로 감싼 것 — 부르면 서버 동작이 돈다
 *       ({@link ChunkInternals#dispenseNow}: 발사기를 가진 region 스레드에서만, 칸은 같은 스택이 든 칸).</li>
 * </ul>
 * 얇은 껍데기로 컴파일돼 BlockSource·DispenseItemBehavior 는 실행 때 전체 껍데기 클래스로 반사해 쓴다. 값 형은 Paper 의
 * {@code Map<Item, DispenseItemBehavior>} 와 같은 원시 Map 이다(지우면 서버 기본으로 돌아간다).
 */
public final class NmsDispenserRegistry extends AbstractMap<Item, Object> {

    private static final String BEHAVIOR = "net.minecraft.core.dispenser.DispenseItemBehavior";
    private static final String SOURCE = "net.minecraft.core.BlockSource", SOURCE_IMPL = "net.minecraft.core.BlockSourceImpl";

    private final ConcurrentHashMap<Item, Object> plugin = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Item, Object> wrapped = new ConcurrentHashMap<>();

    /** 명세의 정적 값({@code DISPENSER_REGISTRY = ...create()})이 부른다. */
    @SuppressWarnings({"rawtypes"})
    public static Map create() { return new NmsDispenserRegistry(); }

    private static Class<?> behaviorType() {
        try { return Class.forName(BEHAVIOR, false, Item.class.getClassLoader()); }
        catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
    }

    private static String key(Item item) { return item.furnaceKey(); }

    @Override public Object get(Object k) {
        if (!(k instanceof Item item)) return null;
        Object p = plugin.get(item);
        return p != null ? p : wrapped.computeIfAbsent(item, NmsDispenserRegistry::serverBehavior);
    }

    @Override public boolean containsKey(Object k) { return k instanceof Item; }

    @Override public Object put(Item item, Object behavior) {
        Object old = get(item);
        plugin.put(item, behavior);
        NmsChunks.bridge().registerDispense(key(item), (world, pos, slot, stack) -> call(behavior, world, pos, slot, stack));
        return old;
    }

    @Override public Object remove(Object k) {
        if (!(k instanceof Item item)) return null;
        Object old = plugin.remove(item);
        if (old != null) NmsChunks.bridge().unregisterDispense(key(item));
        return old;
    }

    @Override public Set<Entry<Item, Object>> entrySet() { return plugin.entrySet(); }

    /** 서버 동작을 NMS DispenseItemBehavior 로 감싼다(dispense(BlockSource, ItemStack) 만 있는 인터페이스). */
    private static Object serverBehavior(Item item) {
        InvocationHandler h = (self, m, args) -> {
            if (m.getName().equals("dispense") && args != null && args.length == 2) return dispenseOnServer(args[0], (ItemStack) args[1]);
            if (m.isDefault()) return InvocationHandler.invokeDefault(self, m, args);
            return switch (m.getName()) {
                case "toString" -> "ServerDispenseBehavior[" + key(item) + "]";
                case "hashCode" -> System.identityHashCode(self);
                case "equals" -> self == args[0];
                default -> throw new UnsupportedOperationException(m.getName());
            };
        };
        return Proxy.newProxyInstance(behaviorType().getClassLoader(), new Class<?>[] {behaviorType()}, h);
    }

    private static Object accessor(Object source, String name) throws ReflectiveOperationException {
        return Class.forName(SOURCE, false, Item.class.getClassLoader()).getMethod(name).invoke(source);   // 플러그인이 구현한 BlockSource 도 된다
    }

    private static ItemStack dispenseOnServer(Object source, ItemStack stack) throws ReflectiveOperationException {
        ServerLevel level = (ServerLevel) accessor(source, "getLevel");
        BlockPos pos = (BlockPos) accessor(source, "getPos");
        org.domi.furnace.api.world.World world = level.getWorld().furnaceHandle();
        var out = NmsChunks.bridge().dispenseNow(world, new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ()), -1, stack.furnaceValue());
        return ItemStack.fromFurnace(out, out.amount());
    }

    /** 서버 발사기가 쏠 때: NMS BlockSource·ItemStack 을 만들어 플러그인 동작을 부르고 돌려준 스택을 API 값으로. */
    private static org.domi.furnace.api.item.ItemStack call(Object behavior, org.domi.furnace.api.world.World world,
                                                            org.domi.furnace.api.world.BlockPos apiPos, int slot, org.domi.furnace.api.item.ItemStack stack) {
        try {
            ServerLevel level = ((org.bukkit.craftbukkit.CraftWorld) org.domi.furnace.compat.paper.Compat.world(world)).getHandle();
            BlockPos pos = new BlockPos(apiPos.x(), apiPos.y(), apiPos.z());
            Class<?> src = Class.forName(SOURCE, false, Item.class.getClassLoader());
            Constructor<?> c = Class.forName(SOURCE_IMPL, false, Item.class.getClassLoader()).getConstructors()[0];
            Object source = c.newInstance(level, pos);
            Method dispense = behaviorType().getMethod("dispense", src, ItemStack.class);
            ItemStack in = ItemStack.fromFurnace(stack, stack.amount());
            ItemStack out = (ItemStack) dispense.invoke(behavior, source, in);
            return out == null ? stack : out.furnaceValue();
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error r) throw r;
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
