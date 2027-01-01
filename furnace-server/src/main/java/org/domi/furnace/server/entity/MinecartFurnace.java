// 바닐라 MinecartFurnace: 석탄·숯 하나로 3600 틱(최대 32000) 연료. 연료가 있으면 플레이어 반대쪽으로 민다(PushX·PushZ).
// 최고 속도는 보통 수레의 절반(물속은 물속 속도의 3/4). 연기 입자 난수(4 분의 1)는 서버에서도 쓴다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.vehicle.MinecartFurnace")
public class MinecartFurnace extends AbstractMinecart {

    /** 14: 연료 있음(불 켜진 화로 표시). */
    public static final int DATA_ID_FUEL = EntityDataIds.MinecartFurnace_DATA_ID_FUEL;

    private int fuel;
    public Vec3 push = Vec3.ZERO;

    public MinecartFurnace(ChunkLevel level, int id) { super(EntityType.FURNACE_MINECART, level, id); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ID_FUEL, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    @Override public Type getMinecartType() { return Type.FURNACE; }

    @Override protected String dropItem() { return "minecraft:furnace_minecart"; }

    public int fuel() { return fuel; }

    public void setFuel(int v) { fuel = v; }

    protected boolean hasFuel() { return (Boolean) entityData.get(DATA_ID_FUEL); }

    protected void setHasFuel(boolean v) { entityData.set(DATA_ID_FUEL, v); }

    @Override
    public void tick() {
        super.tick();
        if (fuel > 0) fuel--;
        if (fuel <= 0) push = Vec3.ZERO;
        setHasFuel(fuel > 0);
        if (hasFuel() && random.nextInt(4) == 0) {
            // addParticle(LARGE_SMOKE) — 서버에서는 보이지 않지만 난수는 쓴다
        }
    }

    @Override
    protected double getMaxSpeed() { return isInWater() ? super.getMaxSpeed() * 0.75 : super.getMaxSpeed() * 0.5; }

    /** applyNaturalSlowdown: 미는 중이면 미는 방향을 지금 가는 쪽으로 돌려 0.8 배 + 미는 힘(물속 0.1 배), 아니면 0.98 배 — 그 뒤 기본 감속. */
    @Override
    protected Vec3 applyNaturalSlowdown(Vec3 v) {
        Vec3 out;
        if (push.lengthSqr() > 1.0E-7) {
            push = calculateNewPushAlong(v);
            out = new Vec3(v.x() * 0.8 + push.x(), v.y() * 0.0 + push.y(), v.z() * 0.8 + push.z());
            if (isInWater()) out = out.scale(0.1);
        } else {
            out = v.multiply(0.98, 0.0, 0.98);
        }
        return super.applyNaturalSlowdown(out);
    }

    /** calculateNewPushAlong: 움직이는 중이면 세기는 그대로 두고 속도의 축을 따라 민다. */
    private Vec3 calculateNewPushAlong(Vec3 v) {
        return push.horizontalDistanceSqr() > 1.0E-4 && v.horizontalDistanceSqr() > 0.001 ? push.projectedOn(v).normalize().scale(push.length()) : push;
    }

    /** interact: 석탄·숯이면 하나 써서(크리에이티브 제외) 연료 +3600, 연료가 있으면 플레이어 반대쪽으로 민다. */
    public boolean interact(Player p, int hand) {
        var inv = p.inventory();
        int slot = hand == 0 ? inv.heldWindowSlot() : 45;
        ItemStack s = inv.get(slot);
        if (B.holdsTag(s, "minecraft:furnace_minecart_fuel") && fuel + 3600 <= 32000) {
            if (!p.hasInfiniteMaterials()) inv.update(slot, s, s.withCount(s.count() - 1));
            fuel += 3600;
        }
        if (fuel > 0) push = new Vec3(x() - p.x(), 0.0, z() - p.z());
        return true;
    }

    @Override
    public int getDefaultDisplayBlockState() {
        int s = B.prop("facing").with(B.defaultState("furnace"), "north");
        return B.prop("lit").with(s, hasFuel());
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("PushX", push.x());
        tag.putDouble("PushZ", push.z());
        tag.putShort("Fuel", (short) fuel);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        push = new Vec3(tag.getDouble("PushX"), 0.0, tag.getDouble("PushZ"));
        fuel = tag.getShort("Fuel");
    }
}
