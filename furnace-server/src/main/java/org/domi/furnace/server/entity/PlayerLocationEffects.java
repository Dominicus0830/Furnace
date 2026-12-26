// 플레이어의 영혼 가속·차가운 걸음. 규칙은 LocationEffects 가 하고, 여기는 플레이어 값(틱마다 다시 맞추는 속성 수정자)을 잇는다.
// 소유권: 플레이어를 가진 region 스레드에서만 부른다. 발밑 블록 판정은 호출자가 넘긴다.
package org.domi.furnace.server.entity;

import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;

public final class PlayerLocationEffects {
    private PlayerLocationEffects() {}

    /** 플레이어별 상태: 바닐라 lastPos 와 지금 붙어 있는 영혼 가속 수정자(없으면 null). */
    public static final class State {
        private Pos lastPos;
        private int version;
        private AttributeModifier soulSpeed;

        /** 수정자가 바뀔 때마다 오른다(Player.syncAttributes 가 맵을 다시 맞출 신호). */
        public int version() { return version; }

        public List<AttributeModifier> modifiers(Attribute attr) {
            return attr == Attribute.MOVEMENT_SPEED && soulSpeed != null ? List.of(soulSpeed) : List.of();
        }

        private void set(AttributeModifier m) {
            soulSpeed = m;
            version++;
        }
    }

    /** 발밑 블록(필요할 때만 본다): 영혼 블록 위인가, 0.2 아래 칸이 공기인가. */
    public record Ground(BooleanSupplier soulBlock, BooleanSupplier air) {}

    private record Host(Player p, Ground ground) implements LocationEffects.Host {
        @Override public Targetable self() { return p; }
        @Override public Rider rider() { return p; }
        @Override public boolean fliesOffSoulBlock() { return p.vitals().isFlying() || p.isFallFlying(); }
        @Override public boolean onGround() { return p.onGround(); }
        @Override public boolean onSoulBlock() { return !p.vitals().isFlying() && ground.soulBlock().getAsBoolean(); }   // Player.onSoulSpeedBlock
        @Override public boolean standsOnAir() { return ground.air().getAsBoolean(); }
        @Override public boolean hasSpeedModifier(UUID id) { return p.locationEffects.soulSpeed != null; }
        @Override public void addSpeedModifier(AttributeModifier modifier) { p.locationEffects.set(modifier); }
        @Override public void removeSpeedModifier(UUID id) { p.locationEffects.set(null); }
        @Override public double vx() { return p.motion().velocity()[0]; }
        @Override public double vz() { return p.motion().velocity()[2]; }
        @Override public int tickCount() { return p.combatTicks(); }
        @Override public org.domi.furnace.server.block.RandomSource random() { return p.random(); }

        @Override
        public void playSound(String sound, float volume, float pitch) {
            if (p.currentLevel != null) Shields.playSoundExceptSelf(p, p.currentLevel, sound, volume, pitch);
        }
    }

    /** 새 플레이어(리스폰)처럼 처음부터. */
    public static void reset(Player p) {
        State st = p.locationEffects;
        st.lastPos = null;
        if (st.soulSpeed != null) st.set(null);
    }

    /** baseTick: 영혼 가속 소리, 블록 칸이 바뀌었으면 onChangedBlock. */
    public static void tick(Player p, ChunkLevel level, Ground ground) {
        if (level == null) return;
        var host = new Host(p, ground);
        if (!p.isSpectator()) LocationEffects.tick(host);
        if (!p.isAlive()) return;
        Pos cur = new Pos((int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()));
        if (!cur.equals(p.locationEffects.lastPos)) {
            p.locationEffects.lastPos = cur;
            LocationEffects.changedBlock(level, host);
        }
    }

    /** LivingEntity.checkFallDamage 머리: 떨어진 뒤 땅에 닿으면 영혼 가속을 다시 맞춘다. */
    public static void landed(Player p, ChunkLevel level, Ground ground) { LocationEffects.landed(level, new Host(p, ground)); }
}
