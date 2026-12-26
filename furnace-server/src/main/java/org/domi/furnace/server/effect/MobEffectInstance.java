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
    /** 어둠 효과가 화면을 어둡게 하는 정도(FactorData, 저장 꼴). 그 밖의 효과는 null. 클라이언트가 계산하는 값이라 서버는 저장·전송만 한다. */
    private NbtCompound factorData;

    public MobEffectInstance(MobEffect effect) { this(effect, 0, 0); }

    public MobEffectInstance(MobEffect effect, int duration) { this(effect, duration, 0); }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier) { this(effect, duration, amplifier, false, true); }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible) { this(effect, duration, amplifier, ambient, visible, visible); }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon) {
        this(effect, duration, amplifier, ambient, visible, showIcon, null);
    }

    public MobEffectInstance(MobEffect effect, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon, MobEffectInstance hidden) {
        this.effect = effect;
        this.duration = duration;
        this.amplifier = Math.clamp(amplifier, 0, 255);
        this.ambient = ambient;
        this.visible = visible;
        this.showIcon = showIcon;
        this.hiddenEffect = hidden;
        this.factorData = initialFactorData(effect);
    }

    public MobEffectInstance(MobEffectInstance o) {
        this.effect = o.effect;
        this.factorData = initialFactorData(o.effect);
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

    /** 바닐라 getParticleOptions: 이 효과가 몸에서 내는 입자. */
    public org.domi.furnace.server.net.protocol.play.ParticleOptions particleOptions() { return effect.particle(ambient); }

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

    /** 바닐라 LivingEntity.areAllEffectsAmbient: 모든 효과가 환경 효과인가(비어 있으면 true). */
    public static boolean allAmbient(java.util.Collection<MobEffectInstance> effects) {
        for (MobEffectInstance e : effects) if (!e.ambient) return false;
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
    public boolean tick(MobEffect.Host host, int entityTickCount, Runnable onRefresh, Runnable onRemove) {
        if (isActive()) {
            int d = isInfiniteDuration() ? entityTickCount : duration;
            if (effect.shouldApplyEffectTickThisTick(d, amplifier) && !effect.applyEffectTick(host, amplifier)) {
                duration = 0;   // 흡수가 다 닳아 이 효과를 지운다
                return false;
            }
            tickDownDuration();
            if (duration == 0 && hiddenEffect != null) {
                setDetailsFrom(hiddenEffect);
                hiddenEffect = hiddenEffect.hiddenEffect;
                onRefresh.run();
            }
        }
        return isActive();
    }

    private void tickDownDuration() {
        if (hiddenEffect != null) hiddenEffect.tickDownDuration();
        if (!isInfiniteDuration() && duration != 0) duration--;
    }

    /** 표시 순서(CombatTracker/GUI): 아이콘 없는 것 뒤, 무한 뒤, 지속 짧은 순, 효과 번호 순. */
    @Override
    public int compareTo(MobEffectInstance o) {
        int c = Boolean.compare(showIcon, o.showIcon);
        if (c != 0) return c;
        c = Boolean.compare(isInfiniteDuration(), o.isInfiniteDuration());
        if (c != 0) return c;
        c = Integer.compare(duration, o.duration);
        return c != 0 ? c : Integer.compare(effect.registryId(), o.effect.registryId());
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof MobEffectInstance i && duration == i.duration && amplifier == i.amplifier && ambient == i.ambient && visible == i.visible
                && showIcon == i.showIcon && effect == i.effect;
    }

    @Override
    public int hashCode() { return java.util.Objects.hash(effect, duration, amplifier, ambient, visible, showIcon); }

    // ------------------------------------------------------------------ NBT(아이템 CustomPotionEffects·엔티티 ActiveEffects 의 한 항목)

    /** 바닐라 save: 모든 값을 늘 쓴다. 숨은 효과에도 Id 가 든다. */
    public NbtCompound save() {
        NbtCompound t = new NbtCompound();
        t.putInt("Id", effect.registryId());
        t.putByte("Amplifier", (byte) amplifier);
        t.putInt("Duration", duration);
        t.putBoolean("Ambient", ambient);
        t.putBoolean("ShowParticles", visible);
        t.putBoolean("ShowIcon", showIcon);
        if (hiddenEffect != null) t.putCompound("HiddenEffect", hiddenEffect.save());
        if (factorData != null) t.putCompound("FactorCalculationData", factorData.copy());
        return t;
    }

    /** 바닐라 load: 모르는 효과 번호면 null. */
    public static MobEffectInstance load(NbtCompound t) {
        MobEffect e = MobEffect.byId(t.getInt("Id"));
        return e == null ? null : load(e, t);
    }

    private static MobEffectInstance load(MobEffect e, NbtCompound t) {
        boolean visible = !(t.tags().get("ShowParticles") instanceof Byte b) || b != 0;
        boolean icon = t.tags().get("ShowIcon") instanceof Byte b ? b != 0 : visible;
        MobEffectInstance hidden = t.tags().get("HiddenEffect") instanceof NbtCompound h ? load(e, h) : null;
        MobEffectInstance i = new MobEffectInstance(e, t.getInt("Duration"), Math.max(t.getByte("Amplifier"), 0), t.getBoolean("Ambient"), visible, icon, hidden);
        i.factorData = t.tags().get("FactorCalculationData") instanceof NbtCompound f ? readFactorData(f) : null;
        return i;
    }

    /** MobEffectInstance.FactorData.CODEC 으로 읽어 다시 쓴 꼴(빠진 값은 기본값). padding_duration 이 없으면 null. */
    private static NbtCompound readFactorData(NbtCompound f) {
        if (!f.containsNumber("padding_duration") || f.getInt("padding_duration") < 0 || f.getInt("ticks_active") < 0) return null;
        return factorData(f.getInt("padding_duration"), f.getFloat("factor_start"), f.containsNumber("factor_target") ? f.getFloat("factor_target") : 1.0F,
                f.getFloat("factor_current"), f.getInt("ticks_active"), f.getFloat("factor_previous_frame"), f.getBoolean("had_effect_last_tick"));
    }

    /** MobEffect.createFactorData: 어둠 효과만 있다. */
    private static NbtCompound initialFactorData(MobEffect effect) {
        return effect == MobEffect.DARKNESS ? factorData(22, 0.0F, 1.0F, 0.0F, 0, 0.0F, false) : null;
    }

    private static NbtCompound factorData(int padding, float start, float target, float current, int active, float previous, boolean had) {
        NbtCompound t = new NbtCompound();
        t.putInt("padding_duration", padding);
        t.putFloat("factor_start", start);
        t.putFloat("factor_target", target);
        t.putFloat("factor_current", current);
        t.putInt("ticks_active", active);
        t.putFloat("factor_previous_frame", previous);
        t.putBoolean("had_effect_last_tick", had);
        return t;
    }

    @Override
    public String toString() { return effect.name() + (amplifier > 0 ? " x " + (amplifier + 1) : "") + ", Duration: " + (isInfiniteDuration() ? "infinite" : duration); }
}
