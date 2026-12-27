// 바닐라 MobEffectInstance: 걸린 효과 하나(지속시간·증폭·환경(비콘)·입자·아이콘·덮어써진 약한 효과).
package org.domi.furnace.server.effect;

import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.effect.MobEffectInstance")
public final class MobEffectInstance implements Comparable<MobEffectInstance> {

    public static final int INFINITE_DURATION = -1;

    private final MobEffect effect;
    private int duration;
    private int amplifier;
    private boolean ambient;
    private boolean visible;
    private boolean showIcon;
    private MobEffectInstance hiddenEffect;
    /** 어둠 효과의 밝기 변화 상태(바닐라 FactorData). 어둠이 아니면 null. */
    private final FactorData factorData;

    public MobEffectInstance(MobEffect effect) { this(effect, 0, 0); }

    public MobEffectInstance(MobEffect effect, int duration) { this(effect, duration, 0); }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier) { this(effect, duration, amplifier, false, true); }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible) { this(effect, duration, amplifier, ambient, visible, visible); }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon) {
        this(effect, duration, amplifier, ambient, visible, showIcon, null);
    }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon, MobEffectInstance hidden) {
        this(effect, duration, amplifier, ambient, visible, showIcon, hidden, effect.createFactorData());
    }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon, MobEffectInstance hidden, FactorData factorData) {
        this.effect = effect;
        this.duration = duration;
        this.amplifier = amplifier;
        this.ambient = ambient;
        this.visible = visible;
        this.showIcon = showIcon;
        this.hiddenEffect = hidden;
        this.factorData = factorData;
    }

    public MobEffectInstance(MobEffectInstance o) {
        this.effect = o.effect;
        this.factorData = effect.createFactorData();
        setDetailsFrom(o);
    }

    /** 숨은 효과까지 복사(복사 생성자는 바닐라처럼 숨은 효과를 버린다). */
    public MobEffectInstance deepCopy() {
        MobEffectInstance c = new MobEffectInstance(this);
        c.hiddenEffect = hiddenEffect == null ? null : hiddenEffect.deepCopy();
        return c;
    }

    void setDetailsFrom(MobEffectInstance o) {
        duration = o.duration;
        amplifier = o.amplifier;
        ambient = o.ambient;
        visible = o.visible;
        showIcon = o.showIcon;
    }

    public MobEffect effect() { return effect; }

    /** 어둠 효과의 밝기 변화 상태. 어둠이 아니거나 저장에 없었으면 null. */
    public FactorData factorData() { return factorData; }

    /**
     * 엔티티 데이터에 싣는 효과 색(LivingEntity): 효과가 없으면 0(removeEffectParticles), 있으면 PotionUtils.getColor —
     * 입자를 보이는 효과들의 색을 (증폭 + 1) 로 무게를 두어 섞는다(걸린 순서, float 합산까지 바닐라와 같다). 보이는 것이 없으면 0.
     */
    public static int particleColor(java.util.Collection<MobEffectInstance> effects) {
        float r = 0.0F, g = 0.0F, b = 0.0F;
        int total = 0;
        for (MobEffectInstance e : effects) {
            if (!e.visible) continue;
            int c = e.effect.color(), w = e.amplifier + 1;
            r += (float) (w * (c >> 16 & 255)) / 255.0F;
            g += (float) (w * (c >> 8 & 255)) / 255.0F;
            b += (float) (w * (c & 255)) / 255.0F;
            total += w;
        }
        if (total == 0) return 0;
        r = r / (float) total * 255.0F;
        g = g / (float) total * 255.0F;
        b = b / (float) total * 255.0F;
        return (int) r << 16 | (int) g << 8 | (int) b;
    }

    /** 바닐라 LivingEntity.areAllEffectsAmbient: 입자를 보이는 효과가 모두 환경 효과인가(비어 있으면 true). */
    public static boolean allAmbient(java.util.Collection<MobEffectInstance> effects) {
        for (MobEffectInstance e : effects) if (e.visible && !e.ambient) return false;
        return true;
    }

    public int duration() { return duration; }

    public int amplifier() { return amplifier; }

    public boolean ambient() { return ambient; }

    public boolean visible() { return visible; }

    public boolean showIcon() { return showIcon; }

    public MobEffectInstance hiddenEffect() { return hiddenEffect; }

    public boolean isInfiniteDuration() { return duration == INFINITE_DURATION; }

    public boolean endsWithin(int ticks) { return !isInfiniteDuration() && duration <= ticks; }

    /**
     * update(other): 같은 효과가 또 걸렸다 — 더 센 쪽이 이기고 약한 쪽은 숨은 효과로 남는다. 바뀐 게 있으면 true.
     */
    public boolean update(MobEffectInstance other) {
        boolean changed = false;
        if (other.amplifier > amplifier) {
            if (other.isShorterDurationThan(this)) {
                MobEffectInstance old = hiddenEffect;
                hiddenEffect = new MobEffectInstance(this);
                hiddenEffect.hiddenEffect = old;
            }
            amplifier = other.amplifier;
            duration = other.duration;
            changed = true;
        } else if (isShorterDurationThan(other)) {
            if (other.amplifier == amplifier) {
                duration = other.duration;
                changed = true;
            } else if (hiddenEffect == null) {
                hiddenEffect = new MobEffectInstance(other);
            } else {
                hiddenEffect.update(other);
            }
        }
        if (!other.ambient && ambient || changed) {
            ambient = other.ambient;
            changed = true;
        }
        if (other.visible != visible) {
            visible = other.visible;
            changed = true;
        }
        if (other.showIcon != showIcon) {
            showIcon = other.showIcon;
            changed = true;
        }
        return changed;
    }

    private boolean isShorterDurationThan(MobEffectInstance o) { return !isInfiniteDuration() && (duration < o.duration || o.isInfiniteDuration()); }

    private boolean isActive() { return isInfiniteDuration() || duration > 0; }

    /**
     * tick(host, onRefresh): 이번 틱에 효과를 적용하고 지속시간을 줄인다. 아직 살아 있으면 true.
     * @param entityTickCount 무한 효과의 주기 판단에 쓰는 엔티티 틱 수
     */
    public boolean tick(MobEffect.Host host, int entityTickCount, Runnable onRefresh) {
        if (isActive()) {
            int d = isInfiniteDuration() ? entityTickCount : duration;
            if (effect.shouldApplyEffectTickThisTick(d, amplifier)) effect.applyEffectTick(host, amplifier);
            tickDownDuration();
            if (duration == 0 && hiddenEffect != null) {
                setDetailsFrom(hiddenEffect);
                hiddenEffect = hiddenEffect.hiddenEffect;
                onRefresh.run();
            }
        }
        if (factorData != null) factorData.tick(this);
        return isActive();
    }

    private void tickDownDuration() {
        if (hiddenEffect != null) hiddenEffect.tickDownDuration();
        if (!isInfiniteDuration() && duration != 0) duration--;
    }

    /** 표시 순서: 둘 다 32147 틱보다 길거나 둘 다 환경 효과면 색으로만, 아니면 환경 아닌 것 먼저 → 무한 뒤 → 지속 짧은 순 → 색. */
    @Override
    public int compareTo(MobEffectInstance o) {
        if (duration > 32147 && o.duration > 32147 || ambient && o.ambient) {
            int c = Boolean.compare(ambient, o.ambient);
            return c != 0 ? c : Integer.compare(effect.color(), o.effect.color());
        }
        int c = Boolean.compare(ambient, o.ambient);
        if (c != 0) return c;
        c = Boolean.compare(isInfiniteDuration(), o.isInfiniteDuration());
        if (c != 0) return c;
        c = Integer.compare(duration, o.duration);
        return c != 0 ? c : Integer.compare(effect.color(), o.effect.color());
    }

    /** 바닐라처럼 입자·아이콘 표시는 견주지 않는다. */
    @Override
    public boolean equals(Object o) {
        return o instanceof MobEffectInstance i && duration == i.duration && amplifier == i.amplifier && ambient == i.ambient && effect == i.effect;
    }

    @Override
    public int hashCode() {
        int h = effect.hashCode();
        h = 31 * h + duration;
        h = 31 * h + amplifier;
        return 31 * h + (ambient ? 1 : 0);
    }

    // ------------------------------------------------------------------ NBT(ActiveEffects 의 한 항목)

    /** 모든 값을 늘 쓴다. Id 는 레지스트리 번호(1부터). */
    public NbtCompound save() {
        NbtCompound t = new NbtCompound();
        t.putInt("Id", effect.registryId());
        t.putByte("Amplifier", (byte) amplifier);
        t.putInt("Duration", duration);
        t.putBoolean("Ambient", ambient);
        t.putBoolean("ShowParticles", visible);
        t.putBoolean("ShowIcon", showIcon);
        if (hiddenEffect != null) t.putCompound("HiddenEffect", hiddenEffect.save());
        if (factorData != null) t.putCompound("FactorCalculationData", factorData.save());
        return t;
    }

    public static MobEffectInstance load(NbtCompound t) {
        MobEffect e = MobEffect.byId(t.getIntOr0("Id"));
        return e == null ? null : loadDetails(e, t);
    }

    private static MobEffectInstance loadDetails(MobEffect e, NbtCompound t) {
        int amp = t.tags().get("Amplifier") instanceof Number n ? Byte.toUnsignedInt(n.byteValue()) : 0;   // Paper: 부호 없이
        boolean visible = !(t.tags().get("ShowParticles") instanceof Byte b) || b != 0;
        boolean icon = t.tags().get("ShowIcon") instanceof Byte b ? b != 0 : visible;
        MobEffectInstance hidden = t.tags().get("HiddenEffect") instanceof NbtCompound h ? loadDetails(e, h) : null;
        FactorData factor = t.tags().get("FactorCalculationData") instanceof NbtCompound f ? FactorData.load(f) : null;
        return new MobEffectInstance(e, t.getIntOr0("Duration"), amp, t.getBoolean("Ambient"), visible, icon, hidden, factor);
    }

    @Override
    public String toString() {
        return effect.translationKey() + (amplifier > 0 ? " x " + (amplifier + 1) : "") + ", Duration: " + (isInfiniteDuration() ? "infinite" : Integer.toString(duration))
                + (visible ? "" : ", Particles: false") + (showIcon ? "" : ", Show Icon: false");
    }

    /** 바닐라 MobEffectInstance.FactorData: 어둠이 짙어지고 걷히는 정도. 매 틱 진행하고 효과와 함께 저장·전송한다. */
    public static final class FactorData {
        private final int paddingDuration;
        private float factorStart, factorTarget, factorCurrent;
        private int ticksActive;
        private float factorPreviousFrame;
        private boolean hadEffectLastTick;

        public FactorData(int paddingDuration) { this(paddingDuration, 0.0F, 1.0F, 0.0F, 0, 0.0F, false); }

        public FactorData(int paddingDuration, float start, float target, float current, int ticksActive, float previousFrame, boolean hadEffectLastTick) {
            this.paddingDuration = paddingDuration;
            this.factorStart = start;
            this.factorTarget = target;
            this.factorCurrent = current;
            this.ticksActive = ticksActive;
            this.factorPreviousFrame = previousFrame;
            this.hadEffectLastTick = hadEffectLastTick;
        }

        public int paddingDuration() { return paddingDuration; }

        public float factorStart() { return factorStart; }

        public float factorTarget() { return factorTarget; }

        public float factorCurrent() { return factorCurrent; }

        public int ticksActive() { return ticksActive; }

        public float factorPreviousFrame() { return factorPreviousFrame; }

        public boolean hadEffectLastTick() { return hadEffectLastTick; }

        void tick(MobEffectInstance e) {
            factorPreviousFrame = factorCurrent;
            boolean on = !e.endsWithin(paddingDuration);
            ticksActive++;
            if (hadEffectLastTick != on) {
                hadEffectLastTick = on;
                ticksActive = 0;
                factorStart = factorCurrent;
                factorTarget = on ? 1.0F : 0.0F;
            }
            float f = Math.clamp((float) ticksActive / paddingDuration, 0.0F, 1.0F);
            factorCurrent = factorStart + f * (factorTarget - factorStart);
        }

        public NbtCompound save() {
            NbtCompound t = new NbtCompound();
            t.putInt("padding_duration", paddingDuration);
            t.putFloat("factor_start", factorStart);
            t.putFloat("factor_target", factorTarget);
            t.putFloat("factor_current", factorCurrent);
            t.putInt("ticks_active", ticksActive);
            t.putFloat("factor_previous_frame", factorPreviousFrame);
            t.putBoolean("had_effect_last_tick", hadEffectLastTick);
            return t;
        }

        /** 코덱처럼 padding_duration 이 없거나 음수면 읽지 못한다(null). 나머지는 없거나 틀린 값이면 기본값. */
        static FactorData load(NbtCompound t) {
            if (!(t.tags().get("padding_duration") instanceof Number pad) || pad.intValue() < 0) return null;
            float target = t.tags().get("factor_target") instanceof Number n ? n.floatValue() : 1.0F;
            return new FactorData(pad.intValue(), t.getFloat("factor_start"), target, t.getFloat("factor_current"),
                    Math.max(t.getIntOr0("ticks_active"), 0), t.getFloat("factor_previous_frame"), t.getBoolean("had_effect_last_tick"));
        }
    }
}
