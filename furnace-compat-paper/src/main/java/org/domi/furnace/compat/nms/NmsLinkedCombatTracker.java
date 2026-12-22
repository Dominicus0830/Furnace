package org.domi.furnace.compat.nms;

import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * 바닐라 {@code LivingEntity.combatTracker}(2026-12-22): 최근 피해 기록은 서버 생물(플레이어 포함)이 들고 있고, 이 보기는 메서드를 그 기록에서 돌린다
 * ({@code EntityEdit.OnCombat} — 주인 스레드). 월드 밖 엔티티는 UnsupportedNmsCall.
 */
public final class NmsLinkedCombatTracker extends CombatTracker {

    private final LivingEntity owner;

    private NmsLinkedCombatTracker(LivingEntity owner) {
        super(owner);
        this.owner = owner;
    }

    /** 필드 읽기: 생물마다 같은 보기. */
    public static CombatTracker of(LivingEntity self) { return self.furnacePaperValue("LivingEntity#combatTracker", () -> new NmsLinkedCombatTracker(self)); }

    private Object call(String op, org.domi.furnace.api.internal.EntityOverrides.Hurt source, float amount) {
        NmsEntityOwner.write(owner, "CombatTracker#" + op);
        return owner.furnaceEffectEdit("CombatTracker#" + op, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnCombat(op, source, amount));
    }

    /** 원인·직접 엔티티는 이 region 이 보는 것만(아니면 UnsupportedNmsCall). */
    @Override
    public void recordDamage(DamageSource source, float amount) {
        var h = NmsEntityOverrides.hurtOf(source, amount);
        if (source.getEntity() != null && h.causing() == null || source.getDirectEntity() != null && h.direct() == null) {
            throw new UnsupportedNmsCall("CombatTracker#recordDamage", "the damage source names an entity that is not in a world");
        }
        call("recordDamage", h, amount);
    }

    @Override
    public Component getDeathMessage() { return Component.fromFurnace((org.domi.furnace.api.text.Text) call("getDeathMessage", null, 0.0F)); }

    @Override
    public int getCombatDuration() { return (Integer) call("getCombatDuration", null, 0.0F); }

    @Override
    public void recheckStatus() { call("recheckStatus", null, 0.0F); }
}
