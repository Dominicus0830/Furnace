// 바닐라 ThrowableProjectile / ThrowableItemProjectile: 중력 0.03·공기 0.99(물 0.8)로 날아가다 맞으면 onHit. 던진 아이템은 기본 아이템이 아니거나 태그가 있을 때만 데이터(8)에 둔다.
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
        entityData.define(DATA_ITEM_STACK, SetEntityData.SERIALIZER_ITEM, ItemStack.EMPTY);
    }

    private int defaultItemId() { return org.domi.furnace.server.item.ItemContext.id("minecraft:item", defaultItem().replace("minecraft:", "")); }

    /** ThrowableItemProjectile.setItem: 기본 아이템이고 태그가 없으면 아무것도 바꾸지 않는다. 아니면 1개로 줄여 둔다. */
    public void setItem(ItemStack stack) {
        if (stack.isEmpty() || stack.itemId() != defaultItemId() || stack.tag().present()) entityData.set(DATA_ITEM_STACK, stack.withCount(1));
    }

    /** getItemRaw: 데이터에 든 그대로(기본 아이템이면 빈 스택). */
    public ItemStack getItemRaw() { return (ItemStack) entityData.get(DATA_ITEM_STACK); }

    public ItemStack getItem() {
        ItemStack s = getItemRaw();
        return s.isEmpty() ? new ItemStack(defaultItemId(), 1) : s;
    }

    /** ThrowableProjectile(type, owner, level): 소유자의 눈높이 - 0.1 위치에서 시작. */
    public void startAt(Targetable owner) {
        setPos(owner.x(), owner.eyeY() - 0.1F, owner.z());
        setOwner(owner);
    }

    @Override protected double defaultGravity() { return 0.03F; }

    @Override
    public void tick() {
        super.tick();
        Hit hit = findHit(x(), y(), z(), x() + vx(), y() + vy(), z() + vz());
        if (hit != null) preOnHit(hit);
        checkInsideBlocks();   // 바닐라 ThrowableProjectile.tick: 맞음 처리 뒤, 움직이기 전 — 관문·지옥문 등 entityInside
        double dx = vx(), dy = vy(), dz = vz();
        double nx = x() + dx, ny = y() + dy, nz = z() + dz;
        double h = Math.sqrt(dx * dx + dz * dz);
        setYRot(lerpRotation(yRotO, (float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(dx, dz) * (double) (180.0F / (float) Math.PI))));
        setXRot(lerpRotation(xRotO, (float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(dy, h) * (double) (180.0F / (float) Math.PI))));
        float inertia = isInWater() ? 0.8F : 0.99F;
        setDeltaMovement(dx * inertia, dy * inertia, dz * inertia);
        applyGravity();
        setPos(nx, ny, nz);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        if (!getItemRaw().isEmpty()) tag.putCompound("Item", ItemStackNbt.write(getItemRaw()));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setItem(tag.tags().get("Item") instanceof NbtCompound c ? ItemStackNbt.read(c) : ItemStack.EMPTY);
    }
}
