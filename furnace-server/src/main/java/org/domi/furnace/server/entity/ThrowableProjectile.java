// 바닐라 ThrowableProjectile / ThrowableItemProjectile: 중력 0.03·공기 0.99(물 0.8)로 날아가다 맞으면 맞은 자리에 서서 onHit. 던진 아이템을 데이터(8)로 가진다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort({"net.minecraft.world.entity.projectile.ThrowableProjectile", "net.minecraft.world.entity.projectile.ThrowableItemProjectile"})
public abstract class ThrowableProjectile extends Projectile {
    public static final int DATA_ITEM_STACK = EntityDataIds.ThrowableItemProjectile_DATA_ITEM_STACK;

    protected ThrowableProjectile(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    protected abstract String defaultItem();

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ITEM_STACK, SetEntityData.SERIALIZER_ITEM,
                new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", defaultItem().replace("minecraft:", "")), 1));
    }

    /** ThrowableItemProjectile.setItem: 빈 스택이면 기본 아이템, 아니면 1개로 줄인다. */
    public void setItem(ItemStack stack) {
        entityData.set(DATA_ITEM_STACK, stack.isEmpty()
                ? new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", defaultItem().replace("minecraft:", "")), 1)
                : stack.withCount(1));
    }

    public ItemStack getItem() { return (ItemStack) entityData.get(DATA_ITEM_STACK); }

    /** ThrowableProjectile(type, owner, level): 소유자의 눈높이 - 0.1 위치에서 시작. */
    public void startAt(Targetable owner) {
        setPos(owner.x(), owner.eyeY() - 0.1F, owner.z());
        setOwner(owner);
    }

    @Override protected double defaultGravity() { return 0.03; }

    /** 중력·감속을 먼저 하고 맞은 자리(없으면 간 자리)로 옮긴 뒤, 공통 틱이 끝나고 나서 맞은 것을 처리한다. */
    @Override
    public void tick() {
        handleFirstTickBubbleColumn();
        applyGravity();
        float inertia = isInWater() ? 0.8F : 0.99F;
        setDeltaMovement(vx() * inertia, vy() * inertia, vz() * inertia);
        Hit hit = findHitOnMove();
        if (hit != null) setPos(hit.x(), hit.y(), hit.z());
        else setPos(x() + vx(), y() + vy(), z() + vz());
        updateRotation();
        applyEffectsFromBlocks();
        super.tick();
        if (hit != null && isAlive()) hitTargetOrDeflectSelf(hit);
    }

    /** 거품 기둥 안에서 던져지면 첫 틱부터 기둥이 민다. */
    private void handleFirstTickBubbleColumn() {
        if (!firstTick) return;
        AABB b = boundingBox();
        for (int bz = floor(b.minZ()); bz <= floor(b.maxZ()); bz++) for (int by = floor(b.minY()); by <= floor(b.maxY()); by++) for (int bx = floor(b.minX()); bx <= floor(b.maxX()); bx++) {
            var pos = new org.domi.furnace.server.block.Pos(bx, by, bz);
            int state = level.getBlockState(pos);
            if (org.domi.furnace.server.block.B.is(state, "minecraft:bubble_column")) org.domi.furnace.server.block.B.behavior(state).entityInside(state, level, pos, this);
        }
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putCompound("Item", ItemStackNbt.write(getItem()));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.tags().get("Item") instanceof NbtCompound c) {
            ItemStack s = ItemStackNbt.read(c);
            if (!s.isEmpty()) setItem(s);
        }
    }
}
