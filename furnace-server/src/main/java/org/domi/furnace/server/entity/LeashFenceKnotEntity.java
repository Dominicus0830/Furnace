// 바닐라 LeashFenceKnotEntity: 울타리에 묶는 밧줄 매듭. 울타리 칸에 붙어 있고, 울타리가 없어지면 떨어진다(100틱마다 확인).
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.UnleashReason;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.decoration.LeashFenceKnotEntity")
public class LeashFenceKnotEntity extends HangingEntity {

    public LeashFenceKnotEntity(ChunkLevel level, int id) { super(EntityType.LEASH_KNOT, level, id); }

    public LeashFenceKnotEntity(ChunkLevel level, int id, Pos pos) {
        this(level, id);
        setPos(pos.x(), pos.y(), pos.z());
    }

    @Override
    protected AABB makeBb(double px, double py, double pz) {
        double hw = 0.375 / 2.0;
        return new AABB(px - hw, py, pz - hw, px + hw, py + 0.5, pz + hw);
    }

    /** setPos: 칸 가운데, 높이는 칸 아래에서 0.375. */
    @Override
    public void setPos(double nx, double ny, double nz) {
        blockPos = new Pos((int) Math.floor(nx), (int) Math.floor(ny), (int) Math.floor(nz));
        double cx = blockPos.x() + 0.5, cy = blockPos.y() + 0.375, cz = blockPos.z() + 0.5;
        setPosRaw(cx, cy, cz);
        refreshBoundingBox();
        hasImpulse = true;
    }

    @Override protected AABB calculateBoundingBox(Pos pos, int direction) { return makeBb(pos.x() + 0.5, pos.y() + 0.375, pos.z() + 0.5); }

    @Override protected void setDirection(int dir) {}

    @Override public void dropItem(Targetable attacker) { playSound("entity.leash_knot.break", 1.0F, 1.0F); }

    @Override
    public boolean survives() { return B.isTag(level.getBlockState(blockPos), "minecraft:fences"); }

    /** LeashFenceKnotEntity.getOrCreateKnot: 그 칸에 이미 있으면 그것, 없으면 만들어 넣는다. */
    public static LeashFenceKnotEntity getOrCreateKnot(ChunkLevel level, Pos pos) {
        for (LeashFenceKnotEntity k : level.getEntitiesOfClass(LeashFenceKnotEntity.class,
                new AABB(pos.x() - 1.0, pos.y() - 1.0, pos.z() - 1.0, pos.x() + 1.0, pos.y() + 1.0, pos.z() + 1.0), t -> true)) {
            if (k.blockPos.equals(pos)) return k;
        }
        LeashFenceKnotEntity knot = new LeashFenceKnotEntity(level, level.nextEntityId(), pos);
        level.addFreshEntity(knot);
        return knot;
    }

    @Override public int spawnData() { return 0; }

    @Override
    public void playPlacementSound() { playSound("entity.leash_knot.place", 1.0F, 1.0F); }

    /** 자리 둘레 ±7 안의 몹 가운데 조건에 맞는 것(매듭은 제 위치, 끈 아이템은 칸 모서리에서 잰다). */
    private static java.util.List<Leashable> leashableInArea(ChunkLevel level, double px, double py, double pz, java.util.function.Predicate<Leashable> test) {
        AABB box = new AABB(px - 7.0, py - 7.0, pz - 7.0, px + 7.0, py + 7.0, pz + 7.0);
        var out = new java.util.ArrayList<Leashable>();
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, x -> x instanceof Leashable l && test.test(l))) out.add((Leashable) e);
        return out;
    }

    /**
     * LeadItem.bindPlayerMobs: 플레이어가 끌던 몹을 이 칸 매듭에 묶는다. 하나라도 묶으면 true.
     * Paper 처럼 매듭 놓기를 취소하면 (이미 있던 것이라도) 매듭을 없애고 그만두며, 몹마다 매기를 취소할 수 있고 하나도 안 묶였으면 매듭을 없앤다.
     */
    public static boolean bindPlayerMobs(Player player, ChunkLevel level, Pos pos, int hand) {
        LeashFenceKnotEntity knot = null;
        boolean bound = false;
        for (Leashable m : leashableInArea(level, pos.x(), pos.y(), pos.z(), m -> m.getLeashHolder() == player)) {
            if (knot == null) {
                knot = getOrCreateKnot(level, pos);
                if (!level.gameEvents().leashKnotPlace(knot, player, level.dimension(), pos, hand)) {
                    knot.discard(null);
                    return false;
                }
                knot.playPlacementSound();
            }
            if (!level.gameEvents().playerLeashEntity((Entity) m, knot, player, hand)) continue;
            m.setLeashedTo(knot, true);
            bound = true;
        }
        if (!bound && knot != null) knot.discard(null);
        return bound;
    }

    /**
     * LeashFenceKnotEntity.interact: 내 끈을 매듭에 옮긴다. 옮길 것이 없으면 매인 것을 모두 풀고 매듭을 없앤다(Paper 처럼 크리에이티브가 아니어도
     * 여기서 바로 풀고 끈을 떨군다). 풀기를 하나라도 취소하면 매듭이 남는다.
     */
    @Override
    public boolean interact(Player p, int hand) {
        boolean attached = false;
        var list = leashableInArea(level, x(), y(), z(), m -> m.getLeashHolder() == p || m.getLeashHolder() == this);
        for (Leashable m : list) {
            if (m.getLeashHolder() == p) {
                if (level.gameEvents().playerLeashEntity((Entity) m, this, p, hand)) {
                    m.setLeashedTo(this, true);
                    attached = true;
                } else {
                    m.resendLeash(p);   // Paper 1.20.1: 취소된 것은 "맸다"로 치지 않는다 — 하나도 못 맸으면 아래에서 매인 것을 푼다
                }
            }
        }
        boolean dropped = false;
        if (!attached) {
            boolean remove = true;
            for (Leashable m : list) {
                if (m.isLeashed() && m.getLeashHolder() == this) {
                    var r = level.gameEvents().entityUnleash((Entity) m, UnleashReason.PLAYER_UNLEASH, !p.hasInfiniteMaterials(), p, hand);
                    if (r.cancelled()) {
                        remove = false;
                        continue;
                    }
                    m.dropLeash(true, r.dropLead());
                    dropped = true;
                }
            }
            if (remove) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP);
        }
        if (attached || dropped) gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.BLOCK_ATTACH, p);
        return true;   // CONSUME
    }

    @Override protected void addAdditionalSaveData(NbtCompound tag) {}

    @Override protected void readAdditionalSaveData(NbtCompound tag) {}

    @Override
    protected float getEyeHeight(int pose, EntityDimensions d) { return 0.0625F; }
}
