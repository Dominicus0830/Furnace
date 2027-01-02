// 바닐라 EyeOfEnder: 던지면 목표(요새) 방향으로 12칸 안까지 떠올라 80틱 뒤 떨어지는 엔더의 눈. 5분의 4는 아이템으로 떨어지고 나머지는 깨진다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.EyeOfEnder")
public class EyeOfEnder extends Entity {
    @Override public boolean isAttackable() { return false; }

    public static final int DATA_ITEM_STACK = EntityDataIds.EyeOfEnder_DATA_ITEM_STACK;
    private double tx, ty, tz;
    private boolean hasTarget;
    private int life;
    private boolean surviveAfterDeath;

    public EyeOfEnder(ChunkLevel level, int id) { super(EntityType.EYE_OF_ENDER, level, id); }

    public EyeOfEnder(ChunkLevel level, int id, double x, double y, double z) {
        this(level, id);
        setPos(x, y, z);
    }

    private static ItemStack defaultItem() { return new ItemStack(ItemContext.id("minecraft:item", "minecraft:ender_eye"), 1); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ITEM_STACK, SetEntityData.SERIALIZER_ITEM, defaultItem());
    }

    public void setItem(ItemStack stack) { entityData.set(DATA_ITEM_STACK, stack.isEmpty() ? defaultItem() : stack.withCount(1)); }

    public ItemStack getItem() { return (ItemStack) entityData.get(DATA_ITEM_STACK); }

    /** 날아갈 목표(signalTo 가 정한 값) — 시험·관측용. */
    public double targetX() { return tx; }

    public double targetY() { return ty; }

    public double targetZ() { return tz; }

    public int life() { return life; }

    /** signalTo(pos): 12칸보다 멀면 그 방향 12칸 + 위 8칸을 향하고, 아니면 그 자리를 향한다. */
    public void signalTo(Pos pos) { signalTo(pos, true); }

    /** Paper signalTo(pos, resetLife): 켜면 수명 0 으로 되돌리고 떨어뜨릴지를 다시 굴린다(끄면 목표만 바꾼다). */
    public void signalTo(Pos pos, boolean resetLife) {
        double dx = pos.x() - x(), dz = pos.z() - z();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len > 12.0) {
            tx = x() + dx / len * 12.0;
            tz = z() + dz / len * 12.0;
            ty = y() + 8.0;
        } else {
            tx = pos.x();
            ty = pos.y();
            tz = pos.z();
        }
        hasTarget = true;
        if (resetLife) {
            life = 0;
            surviveAfterDeath = random.nextInt(5) > 0;
        }
    }

    /** Paper 필드 life·surviveAfterDeath 접근(CraftEnderSignal 의 despawnTimer·dropItem). */
    public void setLife(int v) { life = v; }

    public boolean surviveAfterDeath() { return surviveAfterDeath; }

    public void setSurviveAfterDeath(boolean v) { surviveAfterDeath = v; }

    @Override
    public void tick() {
        super.tick();
        double mx = vx(), my = vy(), mz = vz();
        double nx = x() + mx, ny = y() + my, nz = z() + mz;
        if (hasTarget) {
            double ddx = tx - nx, ddz = tz - nz;
            double dist = Math.sqrt(ddx * ddx + ddz * ddz);
            double h = Math.sqrt(mx * mx + mz * mz);
            double speed = h + 0.0025 * (dist - h);
            double vyy = my;
            if (dist < 1.0) {
                speed *= 0.8;
                vyy *= 0.8;
            }
            double dir = ny - my < ty ? 1.0 : -1.0;
            double k = speed / dist;
            setDeltaMovement(ddx * k, vyy + (dir - vyy) * 0.015, ddz * k);
        }
        setPos(nx, ny, nz);
        life++;
        if (life > 80) {
            playSound("minecraft:entity.ender_eye.death", 1.0F, 1.0F);
            discard(surviveAfterDeath ? org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP : org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);   // Paper
            if (surviveAfterDeath) {
                var ie = new ItemEntity(level, level.nextEntityId(), x(), y(), z(), getItem());
                level.addFreshEntity(ie);
            } else {
                level.levelEvent(null, 2003, blockPosition(), 0);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) { tag.putCompound("Item", ItemStackNbt.write(getItem())); }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        setItem(tag.tags().get("Item") instanceof NbtCompound c ? ItemStackNbt.read(c) : defaultItem());
    }
}
