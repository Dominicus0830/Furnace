package org.domi.furnace.compat.nms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ItemBasedSteering;
import net.minecraft.world.entity.Mob;

/**
 * 바닐라 {@code Pig.steering}·{@code Strider.steering}(2026-12-19): 월드에 있는 돼지·스트라이더의 막대 가속 상태(안장·가속 시간·{@code boosting}·{@code boostTime})는
 * 서버 ItemBasedSteering 가 들고 있고, 이 보기는 공개 메서드를 전부 그 서버 객체로 넘긴다({@code EntityEdit.OnSteering} — 몹 주인 스레드에서 한 번에 하나).
 * 공개 필드 {@code boosting}·{@code boostTime} 은 명세 {@code => bound} 줄로 서버 필드에 닿는다. 생성자는 껍데기의 Paper 몸통(칸 세 개를 저장만 한다 — 쓰지 않는다).
 * 월드 밖 돼지·스트라이더는 샌드박스 엔티티의 상태를 읽고, 쓰기는 기록해 넣을 때 다시 한다.
 */
public final class NmsLinkedSteering extends ItemBasedSteering implements NmsBoundView {

    private final Mob mob;

    public NmsLinkedSteering(Mob mob) {
        super(null, null, null);
        this.mob = mob;
    }

    private Object edit(String what, String op, int value) { return mob.furnaceSteeringEdit("ItemBasedSteering#" + what, op, value); }

    private static final String KEY = "ItemBasedSteering#";

    @Override
    public boolean furnaceBound() { return mob != null; }

    @Override
    public Object furnaceBoundField(String key) {
        return switch (key) {
            case KEY + "boosting" -> edit("boosting", "boosting", 0);
            case KEY + "boostTime" -> edit("boostTime", "boostTime", 0);
            default -> throw new UnsupportedNmsCall(key, "no such steering field");
        };
    }

    @Override
    public void furnaceSetBoundField(String key, Object value) {
        switch (key) {
            case KEY + "boosting" -> edit("boosting", "setBoosting", (Boolean) value ? 1 : 0);
            case KEY + "boostTime" -> edit("boostTime", "setBoostTime", (Integer) value);
            default -> throw new UnsupportedNmsCall(key, "no such steering field");
        }
    }

    @Override
    public void onSynced() { edit("onSynced", "onSynced", 0); }

    /** 바닐라 순서 그대로: 가속 중이면 난수를 뽑지 않고 거짓, 아니면 {@code nextInt(841) + 140} 한 번 뽑아 시작한다. */
    @Override
    public boolean boost(RandomSource random) {
        if ((Boolean) edit("boost", "boosting", 0)) return false;
        return (Boolean) edit("boost", "boost", random.nextInt(841) + 140);
    }

    @Override
    public void tickBoost() { edit("tickBoost", "tick", 0); }

    @Override
    public float boostFactor() { return (Float) edit("boostFactor", "factor", 0); }

    @Override
    public int boostTimeTotal() { return (Integer) edit("boostTimeTotal", "total", 0); }

    @Override
    public void setBoostTicks(int ticks) { edit("setBoostTicks", "setTicks", ticks); }

    /** 바닐라 {@code addAdditionalSaveData}: {@code Saddle} 불리언. */
    @Override
    public void addAdditionalSaveData(CompoundTag tag) { tag.putBoolean("Saddle", hasSaddle()); }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) { setSaddle(tag.getBoolean("Saddle")); }

    @Override
    public void setSaddle(boolean saddled) { edit("setSaddle", "setSaddle", saddled ? 1 : 0); }

    @Override
    public boolean hasSaddle() { return (Boolean) edit("hasSaddle", "saddle", 0); }
}
