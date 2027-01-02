// 바닐라 LeashFenceKnotEntity: 울타리에 묶는 밧줄 매듭. 울타리 칸에 붙어 있고, 울타리가 없어지면 떨어진다(100틱마다 확인).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.decoration.LeashFenceKnotEntity")
public class LeashFenceKnotEntity extends Entity {

    /** BlockAttachedEntity.thunderHit: 번개에 맞아도 아무 일 없다. */
    @Override
    public void thunderHit(org.domi.furnace.server.block.ChunkLevel level, LightningBolt bolt) {}

    private Pos blockPos;
    private int checkInterval;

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
    }

    public Pos pos() { return blockPos; }

    @Override public boolean isPickable() { return true; }

    @Override
    public void tick() {
        if (checkInterval++ == 100) {
            checkInterval = 0;
            if (!isRemoved() && !survives()) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP);
        }
    }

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

    /** 스폰 패킷은 가운데가 아니라 붙은 블록 자리를 싣는다. */
    @Override public double spawnX(double base) { return blockPos == null ? base : blockPos.x(); }

    @Override public double spawnY(double base) { return blockPos == null ? base : blockPos.y(); }

    @Override public double spawnZ(double base) { return blockPos == null ? base : blockPos.z(); }

    /** BlockAttachedEntity.hurt: 맞으면 죽고(매인 몹은 다음 틱에 끈이 풀려 끈 아이템을 떨군다) 깨지는 소리. */
    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (isInvulnerableTo(source)) return false;
        if (!isRemoved()) {
            kill();
            markHurt();
            playSound("entity.leash_knot.break", 1.0F, 1.0F);
        }
        return true;
    }

    @Override protected boolean hurtBody(Damage source, float amount) { return hurtBy(source, amount, null); }

    @Override
    public boolean skipAttackInteraction(Player attacker) {
        if (attacker.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return true;
        hurtBy(Damage.playerAttack(attacker), 0.0F, attacker);
        return true;
    }

    public void playPlacementSound() { playSound("entity.leash_knot.place", 1.0F, 1.0F); }

    /**
     * LeadItem.bindPlayerMobs(cuz.a): 플레이어가 끌던 몹을 이 칸 매듭에 묶는다. 하나라도 묶으면 true.
     * Paper 처럼 매듭 놓기를 취소하면 (이미 있던 것이라도) 매듭을 없애고 그만두며, 몹마다 매기를 취소할 수 있고 하나도 안 묶였으면 매듭을 없앤다.
     */
    public static boolean bindPlayerMobs(Player player, ChunkLevel level, Pos pos, int hand) {
        LeashFenceKnotEntity knot = null;
        boolean bound = false;
        for (Leashable m : Leashable.leashableInArea(level, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, m -> m.getLeashHolder() == player)) {
            if (knot == null) {
                knot = getOrCreateKnot(level, pos);
                if (!level.gameEvents().leashKnotPlace(knot, player, level.dimension(), pos, hand)) {
                    knot.discard(null);
                    return false;
                }
                knot.playPlacementSound();
            }
            if (!m.canHaveALeashAttachedTo(knot) || !level.gameEvents().playerLeashEntity((Entity) m, knot, player, hand)) continue;
            m.setLeashedTo(knot, true);
            bound = true;
        }
        if (!bound && knot != null) knot.discard(null);
        return bound;
    }

    /**
     * LeashFenceKnotEntity.interact: 내가 끌던 것을 매듭에 옮긴다. 옮길 것이 없고 웅크리지 않았으면 매듭에 맨 것을 내 손으로 가져온다
     * (비면 {@link #notifyLeasheeRemoved} 가 매듭을 없앤다). 플러그인이 취소하면 그 몹은 그대로다.
     */
    public boolean interact(Player p, int hand) {
        boolean attached = false;
        for (Leashable m : Leashable.leashableInArea(level, p.x(), p.y() + p.bbHeight() / 2.0, p.z(), m -> m.getLeashHolder() == p)) {
            if (!m.canHaveALeashAttachedTo(this)) continue;
            if (level.gameEvents().playerLeashEntity((Entity) m, this, p, hand)) m.setLeashedTo(this, true);
            else m.resendLeash(p);
            attached = true;
        }
        boolean taken = false;
        if (!attached && !p.sneaking()) {
            for (Leashable m : Leashable.leashableLeashedTo(this)) {
                if (!m.canHaveALeashAttachedTo(p)) continue;
                if (level.gameEvents().playerLeashEntity((Entity) m, p, p, hand)) {
                    m.setLeashedTo(p, true);
                    taken = true;
                } else {
                    m.resendLeash(p);
                }
            }
        }
        if (!attached && !taken) return false;
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.BLOCK_ATTACH, p);
        playSound("minecraft:item.lead.tied", 1.0F, 1.0F);
        return true;
    }

    @Override
    public void notifyLeasheeRemoved(Leashable leashed) {
        if (!isRemoved() && Leashable.leashableLeashedTo(this).isEmpty()) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP);
    }

    @Override protected void addAdditionalSaveData(NbtCompound tag) {}

    @Override protected void readAdditionalSaveData(NbtCompound tag) {}

    /** getPickResult: 그 아이템. */
    @Override public ItemStack pickResult() { return plainItem("minecraft:lead"); }
}
