package org.domi.furnace.compat.paper;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.EntityScheduler;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.persistence.PersistentDataView;
import org.domi.furnace.api.sched.TaskScheduler;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Aabb;
import org.domi.furnace.api.world.Location;

/**
 * 엔더 드래곤 몸통 한 칸(바닐라 EnderDragonPart)을 가리키는 핸들. 파트는 월드 목록에 없으므로 본체 핸들로 위치를 읽는다:
 * 본체 소유 스레드면 지금 상자, 아니면 마지막으로 읽은 상자. 번호는 바닐라처럼 본체 id + 1 + 순번.
 */
public final class DragonPartHandle implements Entity {

    private final Entity parent;
    private final int index;
    private volatile Aabb box;
    /** Paper 파트는 만들 때 무작위 UUID 를 받는다(Entity 생성자) — 같은 파트 객체 동안 그대로. */
    private final UUID uuid = UUID.randomUUID();

    public DragonPartHandle(Entity parent, int index, Aabb box) {
        this.parent = parent;
        this.index = index;
        this.box = box;
    }

    public Entity parent() { return parent; }

    public int index() { return index; }

    @Override public UUID uniqueId() { return uuid; }

    @Override public int entityId() { return parent.entityId() + 1 + index; }

    /** 바닐라 파트의 종류는 본체와 같다(ENDER_DRAGON). */
    @Override public String type() { return parent.type(); }

    @Override
    public Aabb boundingBox() {
        if (EntityStates.live(parent)) {
            try {
                var boxes = EntityStates.read(parent, MobState.class, MobState::dragonPartBoxes, null, "EnderDragonPart#getBoundingBox");
                if (boxes != null && index < boxes.size()) box = boxes.get(index);
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException | UnsupportedFeature stale) {
                // 마지막 값
            }
        }
        return box;
    }

    @Override
    public Location location() {
        Aabb b = boundingBox();
        Location p = parent.location();
        return new Location(p.world(), (b.minX() + b.maxX()) / 2.0, b.minY(), (b.minZ() + b.maxZ()) / 2.0, p.yaw(), p.pitch());
    }

    @Override public Text customName() { return null; }

    @Override public boolean isValid() { return parent.isValid(); }

    @Override public boolean isOwnedByCurrentThread() { return parent.isOwnedByCurrentThread(); }

    @Override public TaskScheduler scheduler() { return parent.scheduler(); }

    @Override public EntityScheduler entityScheduler() { return parent.entityScheduler(); }

    @Override public PersistentDataView persistentData() { return parent.persistentData(); }

    @Override public CompletableFuture<Boolean> editPersistentData(Consumer<PersistentDataContainer> edit) { return CompletableFuture.completedFuture(false); }

    @Override public CompletableFuture<Optional<Inventory>> container() { return CompletableFuture.completedFuture(Optional.empty()); }

    @Override public CompletableFuture<? extends Entity> refresh() { return CompletableFuture.completedFuture(this); }

    /** 바닐라 파트는 독립 엔티티가 아니라 옮겨도 다음 틱에 본체가 되돌린다. */
    @Override public CompletableFuture<Boolean> teleport(Location to) { return CompletableFuture.completedFuture(false); }

    @Override public CompletableFuture<Boolean> remove() { return CompletableFuture.completedFuture(false); }

    @Override public CompletableFuture<NbtCompound> readNbt() { return CompletableFuture.failedFuture(new UnsupportedOperationException("EnderDragonPart has no NBT")); }

    @Override public CompletableFuture<Boolean> editNbt(Consumer<NbtCompound> edit) { return CompletableFuture.completedFuture(false); }

    @Override public Optional<org.domi.furnace.api.entity.EntityState> stateNow() { throw new UnsupportedOperationException("stateNow"); }
}
