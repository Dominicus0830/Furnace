package net.minecraft.world.effect;

import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;

/**
 * 상태 효과 한 건(Mojang 이름 shim, 효과·프로필·속성 묶음). 바닐라처럼 <b>값 객체</b>다 — 엔티티에 붙은 살아 있는 객체가 아니라 종류·지속·증폭·표시와
 * 숨은 효과를 든다. 엔티티에서 읽은 것({@code LivingEntity#getEffect})은 읽은 순간의 사본이라 고쳐도 엔티티는 안 바뀐다(다시 걸려면 {@code addEffect}).
 * 서버가 효과를 틱하므로 틱·시작·제거 알림({@code tick}·{@code onEffectStarted}·{@code onMobRemoved}·{@code onMobHurt}·{@code onEffectAdded})·두지 않았다(부르면 없는 멤버).
 * <p>알려진 차이: 숨은 효과({@code hiddenEffect})는 엔티티 API 가 주지 않아 엔티티에서 읽은 사본에는 없다(직접 만든 것·{@code update} 가 만든 것은 있다).
 */
public class MobEffectInstance implements Comparable<MobEffectInstance> {

    public static final int INFINITE_DURATION = -1;

    private static final System.Logger LOGGER = System.getLogger("MobEffectInstance");

    private final MobEffect effect;
    private int duration;
    private int amplifier;
    private boolean ambient;
    private boolean visible;
    private boolean showIcon;
    private MobEffectInstance hiddenEffect;
    /** 화면 섞기(어둠 효과) 진행. 그런 효과가 아니면 빈 값이다. */
    private final Optional<FactorData> factorData;

    public MobEffectInstance(MobEffect effect) { this(effect, 0, 0); }

    public MobEffectInstance(MobEffect effect, int duration) { this(effect, duration, 0); }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier) { this(effect, duration, amplifier, false, true); }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible) {
        this(effect, duration, amplifier, ambient, visible, visible);
    }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon) {
        this(effect, duration, amplifier, ambient, visible, showIcon, null, effect.createFactorData());
    }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon,
            MobEffectInstance hiddenEffect, Optional<FactorData> factorData) {
        this.effect = effect;
        this.duration = duration;
        this.amplifier = amplifier;
        this.ambient = ambient;
        this.visible = visible;
        this.showIcon = showIcon;
        this.hiddenEffect = hiddenEffect;
        this.factorData = factorData;
    }

    /** 바닐라 복사 생성자: 지속·세기·표시만 옮긴다(숨은 효과와 섞기 상태는 새 것으로 시작한다). */
    public MobEffectInstance(MobEffectInstance other) {
        this.effect = other.effect;
        this.factorData = effect.createFactorData();
        setDetailsFrom(other);
    }

    public Optional<FactorData> getFactorData() { return factorData; }

    void setDetailsFrom(MobEffectInstance other) {
        this.duration = other.duration;
        this.amplifier = other.amplifier;
        this.ambient = other.ambient;
        this.visible = other.visible;
        this.showIcon = other.showIcon;
    }

    /**
     * 같은 종류의 새 효과를 합친다(바닐라 규칙): 더 센 것이 이기고 약해진 쪽은 숨은 효과로 남으며, 같은 세기면 더 긴 지속이 이긴다.
     * 바뀐 것이 있으면 true. 종류가 다르면 경고만 남기고 그대로 합친다(바닐라 같음).
     */
    public boolean update(MobEffectInstance other) {
        if (!effect.equals(other.effect)) LOGGER.log(System.Logger.Level.WARNING, "This method should only be called for matching effects!");
        boolean changed = false;
        if (other.amplifier > amplifier) {
            if (other.isShorterDurationThan(this)) {
                MobEffectInstance older = hiddenEffect;
                hiddenEffect = new MobEffectInstance(this);
                hiddenEffect.hiddenEffect = older;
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
        if ((!other.ambient && ambient) || changed) {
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

    private boolean isShorterDurationThan(MobEffectInstance other) {
        return !isInfiniteDuration() && (duration < other.duration || other.isInfiniteDuration());
    }

    public boolean isInfiniteDuration() { return duration == INFINITE_DURATION; }

    /** 끝나기까지 이 틱 수 안인가(끝나지 않는 효과는 항상 false). */
    public boolean endsWithin(int ticks) { return !isInfiniteDuration() && duration <= ticks; }

    /** 끝나지 않는 효과·지속 0 은 그대로, 아니면 함수를 거친 지속. */
    public int mapDuration(Int2IntFunction mapper) { return !isInfiniteDuration() && duration != 0 ? mapper.applyAsInt(duration) : duration; }

    public MobEffect getEffect() { return effect; }

    public int getDuration() { return duration; }

    public int getAmplifier() { return amplifier; }

    public boolean isAmbient() { return ambient; }

    public boolean isVisible() { return visible; }

    public boolean showIcon() { return showIcon; }

    public String getDescriptionId() { return effect.getDescriptionId(); }

    @Override
    public String toString() {
        String out = amplifier > 0
                ? getDescriptionId() + " x " + (amplifier + 1) + ", Duration: " + describeDuration()
                : getDescriptionId() + ", Duration: " + describeDuration();
        if (!visible) out += ", Particles: false";
        if (!showIcon) out += ", Show Icon: false";
        return out;
    }

    private String describeDuration() { return isInfiniteDuration() ? "infinite" : Integer.toString(duration); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof MobEffectInstance m && duration == m.duration && amplifier == m.amplifier && ambient == m.ambient && effect.equals(m.effect);
    }

    @Override
    public int hashCode() {
        int h = effect.hashCode();
        h = 31 * h + duration;
        h = 31 * h + amplifier;
        h = 31 * h + (ambient ? 1 : 0);
        return h;
    }

    /** 이 효과를 그 엔티티에게 한 번 적용한다(남은 지속이 있을 때만). */
    public void applyEffect(net.minecraft.world.entity.LivingEntity entity) {
        if (isInfiniteDuration() || duration > 0) effect.applyEffectTick(entity, amplifier);
    }

    /** 바닐라 저장 꼴: 번호 {@code Id} 와 {@code Amplifier}·{@code Duration}·{@code Ambient}·{@code ShowParticles}·{@code ShowIcon}, 있으면 {@code HiddenEffect}. */
    public CompoundTag save(CompoundTag t) {
        t.putInt("Id", MobEffect.getId(effect));
        t.putByte("Amplifier", (byte) amplifier);
        t.putInt("Duration", duration);
        t.putBoolean("Ambient", ambient);
        t.putBoolean("ShowParticles", visible);
        t.putBoolean("ShowIcon", showIcon);
        if (hiddenEffect != null) t.put("HiddenEffect", hiddenEffect.save(new CompoundTag()));
        factorData.ifPresent(f -> t.put("FactorCalculationData", f.furnaceSave()));
        return t;
    }

    /** 저장 꼴에서 읽는다. 모르는 번호면 null. */
    public static MobEffectInstance load(CompoundTag tag) {
        MobEffect effect = MobEffect.byId(tag.getInt("Id"));
        return effect == null ? null : loadSpecifiedEffect(effect, tag);
    }

    private static MobEffectInstance loadSpecifiedEffect(MobEffect effect, CompoundTag t) {
        boolean visible = !t.contains("ShowParticles", Tag.TAG_BYTE) || t.getBoolean("ShowParticles");
        boolean icon = t.contains("ShowIcon", Tag.TAG_BYTE) ? t.getBoolean("ShowIcon") : visible;
        MobEffectInstance hidden = t.contains("HiddenEffect", Tag.TAG_COMPOUND) ? loadSpecifiedEffect(effect, t.getCompound("HiddenEffect")) : null;
        Optional<FactorData> factor = t.contains("FactorCalculationData", Tag.TAG_COMPOUND)
                ? FactorData.furnaceLoad(t.getCompound("FactorCalculationData")) : Optional.empty();
        return new MobEffectInstance(effect, t.getInt("Duration"), Math.max(t.getByte("Amplifier") & 0xFF, 0), t.getBoolean("Ambient"), visible, icon, hidden, factor);
    }

    /**
     * 바닐라 정렬: 지속이 아주 길거나(32147 틱 초과) 둘 다 환경이면 환경 아닌 쪽이 앞·색 순, 아니면 환경 아닌 것 → 끝나는 것 → 짧은 것 → 색 순.
     */
    @Override
    public int compareTo(MobEffectInstance other) {
        final int veryLong = 32147;
        if (getDuration() > veryLong && other.getDuration() > veryLong || isAmbient() && other.isAmbient()) {
            int c = Boolean.compare(isAmbient(), other.isAmbient());
            return c != 0 ? c : Integer.compare(getEffect().getColor(), other.getEffect().getColor());
        }
        int c = Boolean.compare(isAmbient(), other.isAmbient());
        if (c == 0) c = Boolean.compare(isInfiniteDuration(), other.isInfiniteDuration());
        if (c == 0) c = Integer.compare(getDuration(), other.getDuration());
        if (c == 0) c = Integer.compare(getEffect().getColor(), other.getEffect().getColor());
        return c;
    }

    /** 바닐라 MobEffectInstance.FactorData: 어둠 효과가 짙어지고 옅어지는 정도(0~1). 저장 꼴은 소문자 이름의 일곱 칸이다. */
    public static class FactorData {

        private final int paddingDuration;
        private float factorStart;
        private float factorTarget;
        private float factorCurrent;
        private int ticksActive;
        private float factorPreviousFrame;
        private boolean hadEffectLastTick;

        public FactorData(int paddingDuration, float factorStart, float factorTarget, float factorCurrent, int ticksActive, float factorPreviousFrame,
                boolean hadEffectLastTick) {
            this.paddingDuration = paddingDuration;
            this.factorStart = factorStart;
            this.factorTarget = factorTarget;
            this.factorCurrent = factorCurrent;
            this.ticksActive = ticksActive;
            this.factorPreviousFrame = factorPreviousFrame;
            this.hadEffectLastTick = hadEffectLastTick;
        }

        public FactorData(int paddingDuration) { this(paddingDuration, 0.0F, 1.0F, 0.0F, 0, 0.0F, false); }

        public void tick(MobEffectInstance effect) {
            factorPreviousFrame = factorCurrent;
            boolean active = !effect.endsWithin(paddingDuration);
            ticksActive++;
            if (hadEffectLastTick != active) {
                hadEffectLastTick = active;
                ticksActive = 0;
                factorStart = factorCurrent;
                factorTarget = active ? 1.0F : 0.0F;
            }
            float done = Mth.clamp((float) ticksActive / (float) paddingDuration, 0.0F, 1.0F);
            factorCurrent = Mth.lerp(done, factorStart, factorTarget);
        }

        public float getFactor(net.minecraft.world.entity.LivingEntity entity, float tickDelta) {
            if (entity.isRemoved()) factorPreviousFrame = factorCurrent;
            return Mth.lerp(tickDelta, factorPreviousFrame, factorCurrent);
        }

        /** 저장 파일과 효과 패킷에 실리는 모양(바닐라 CODEC 과 같은 칸). */
        public CompoundTag furnaceSave() {
            CompoundTag t = new CompoundTag();
            t.putInt("padding_duration", paddingDuration);
            t.putFloat("factor_start", factorStart);
            t.putFloat("factor_target", factorTarget);
            t.putFloat("factor_current", factorCurrent);
            t.putInt("ticks_active", ticksActive);
            t.putFloat("factor_previous_frame", factorPreviousFrame);
            t.putBoolean("had_effect_last_tick", hadEffectLastTick);
            return t;
        }

        /** padding_duration 이 없거나 음수면 못 읽은 것(빈 값), 나머지 칸은 없으면 기본값. */
        public static Optional<FactorData> furnaceLoad(CompoundTag t) {
            if (!t.contains("padding_duration", Tag.TAG_ANY_NUMERIC) || t.getInt("padding_duration") < 0) return Optional.empty();
            return Optional.of(new FactorData(t.getInt("padding_duration"), t.getFloat("factor_start"),
                    t.contains("factor_target", Tag.TAG_ANY_NUMERIC) ? t.getFloat("factor_target") : 1.0F, t.getFloat("factor_current"),
                    Math.max(0, t.getInt("ticks_active")), t.getFloat("factor_previous_frame"), t.getBoolean("had_effect_last_tick")));
        }
    }
}
