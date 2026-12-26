package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.loottable.NmsLinkedLootableData;
import com.destroystokyo.paper.loottable.PaperLootableInventory;
import com.destroystokyo.paper.loottable.PaperLootableInventoryData;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 필드 리다이렉트 대상(명세 {@code lootableData =>} 줄, 2026-12-22): {@code RandomizableContainerBlockEntity}·{@code AbstractMinecartContainer}·{@code ChestBoat} 의
 * {@code lootableData}(final). 바닐라는 생성자에서 한 번 만든 같은 객체를 늘 주므로 블록 엔티티(약한 맵)·엔티티(자기 칸)마다 보기({@link NmsLinkedLootableData}) 하나를
 * 만들어 둔다. 월드에 있으면 서버 용기의 다시 채우기 기록에 묶인다.
 */
public final class NmsLootables {

    private NmsLootables() {}

    private static final Map<BlockEntity, PaperLootableInventoryData> BLOCKS = Collections.synchronizedMap(new WeakHashMap<>());

    public static PaperLootableInventoryData blockEntity(BlockEntity self) {
        return BLOCKS.computeIfAbsent(self, be -> {
            java.lang.ref.WeakReference<BlockEntity> ref = new java.lang.ref.WeakReference<>(be);
            return new NmsLinkedLootableData(container(ref),
                    () -> ref.get() != null && ref.get().furnaceViewChunk() != null, (what, op) -> {
                BlockEntity b = ref.get();
                if (b == null || b.furnaceViewChunk() == null) throw new UnsupportedNmsCall(what, "the container is not in a world");
                return b.furnaceViewChunk().furnaceBlockEntityLootable(b, what, op);
            });
        });
    }

    /** 엔티티는 월드에 들어가며 해시가 바뀌므로(떨어진 것은 신원, 들어간 것은 UUID) 맵이 아니라 엔티티 자신의 칸에 둔다. */
    public static PaperLootableInventoryData entity(Entity self) {
        return (PaperLootableInventoryData) self.furnaceLootableView(e -> {
            java.lang.ref.WeakReference<Entity> ref = new java.lang.ref.WeakReference<>(e);
            return new NmsLinkedLootableData(container(ref),
                    () -> ref.get() != null && !ref.get().furnaceCommandBlockDetached(), (what, op) -> {
                Entity x = ref.get();
                if (x == null || x.furnaceCommandBlockDetached()) throw new UnsupportedNmsCall(what, "the container is not in a world");
                return x.furnaceLootableEdit(what, op);
            });
        });
    }

    /**
     * 1.20.1 의 기록 객체가 들고 있는 용기({@code PaperLootableInventory}) — 표·씨앗·월드를 서버 용기에서 읽는다. 용기를 곧바로 붙잡으면 블록 쪽 약한
     * 맵의 열쇠가 풀리지 않아 약한 참조를 거친다. (Paper 의 용기 클래스는 껍데기에서 초기화가 막혀 쓰지 않는다.)
     */
    private static PaperLootableInventory container(java.lang.ref.WeakReference<?> ref) {
        return (PaperLootableInventory) java.lang.reflect.Proxy.newProxyInstance(PaperLootableInventory.class.getClassLoader(),
                new Class<?>[] {PaperLootableInventory.class}, (proxy, method, args) -> {
                    Object target = ref.get();
                    String name = method.getName();
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (name) {
                            case "equals" -> proxy == args[0];
                            case "hashCode" -> System.identityHashCode(proxy);
                            default -> "lootable of " + target;
                        };
                    }
                    if (target == null) throw new UnsupportedNmsCall("PaperLootableInventory#" + name, "the container is gone");
                    Entity entity = target instanceof Entity e ? e : null;
                    BlockEntity block = entity == null ? (BlockEntity) target : null;
                    switch (name) {
                        case "getNMSWorld":
                            return entity != null ? entity.level() : block.getLevel();
                        case "getLootTable": {
                            var table = entity != null ? NmsEntityItems.lootTable(entity) : NmsBlockLoot.table(block);
                            return table == null ? null : org.bukkit.Bukkit.getLootTable(org.bukkit.NamespacedKey.fromString(table.toString()));
                        }
                        case "getSeed":
                            return entity != null ? NmsMenuCalls.call(entity, "getLootTableSeed") : NmsBlockLoot.seed(block);
                        case "setSeed":
                            if (entity != null) NmsMenuCalls.call(entity, "setLootTableSeed", long.class, args[0]);
                            else NmsBlockLoot.seed(block, (Long) args[0]);
                            return null;
                        case "clearLootTable":
                            if (entity != null) NmsEntityItems.lootTable(entity, null);
                            else NmsBlockLoot.table(block, null);
                            return null;
                        default:
                            if (method.isDefault()) return java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, args);
                            throw new UnsupportedNmsCall("PaperLootableInventory#" + name, "not reachable from the refill record");
                    }
                });
    }
}
