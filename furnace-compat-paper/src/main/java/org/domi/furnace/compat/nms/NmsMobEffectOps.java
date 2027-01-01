package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.domi.furnace.api.entity.LivingEntity;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * 엔티티의 상태 효과 NMS 보기({@code LivingEntity#getEffect·addEffect·removeEffect·getActiveEffects}). Bukkit 쪽({@code CraftLivingEntity})과 같은 서버 길을 쓴다.
 * <ul>
 *   <li>몹: 소유 스레드면 곧바로 읽고 쓴다(결과도 바닐라 값). 읽기는 소유 스레드가 아니면 ThreadOwnershipException, 쓰기는 소유 스레드로 예약하고
 *       바닐라가 알려 주는 "바뀌었는가" 대신 true 를 돌려준다(Bukkit {@code addPotionEffect} 와 같다).</li>
 *   <li>플레이어: 읽기는 어느 스레드나(잠금 안의 사본), 쓰기는 소유 스레드에서 — 지금 그 스레드면 바닐라 값, 아니면 예약하고 true/false 추정
 *       (지운 것은 지금 걸려 있는가, 비운 것은 하나라도 있는가).</li>
 * </ul>
 * 읽은 {@link MobEffectInstance} 는 사본이다.
 */
public final class NmsMobEffectOps {

    private NmsMobEffectOps() {}

    static org.domi.furnace.api.entity.MobEffect furnace(MobEffectInstance i) {
        return new org.domi.furnace.api.entity.MobEffect(key(i.getEffect()), i.getDuration(), i.getAmplifier(), i.isAmbient(), i.isVisible(), i.showIcon());
    }

    static MobEffectInstance nms(org.domi.furnace.api.entity.MobEffect m) {
        Holder<MobEffect> h = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(m.type()))
                .orElseThrow(() -> new IllegalArgumentException("unknown effect: " + m.type()));
        return new MobEffectInstance(h, m.duration(), m.amplifier(), m.ambient(), m.particles(), m.icon());
    }

    private static String key(Holder<MobEffect> h) {
        var k = h.unwrapKey();
        if (k.isEmpty()) throw new IllegalArgumentException("effect is not registered: " + h);
        return k.get().location().toString();
    }

    public static List<MobEffectInstance> list(LivingEntity e) {
        List<org.domi.furnace.api.entity.MobEffect> src = e instanceof Player p ? p.effects()
                : EntityStates.read(e, LivingEntityState.class, LivingEntityState::effects, List.of(), "LivingEntity#getActiveEffects");
        List<MobEffectInstance> out = new ArrayList<>(src.size());
        for (var m : src) out.add(nms(m));
        return out;
    }

    public static Map<Holder<MobEffect>, MobEffectInstance> map(LivingEntity e) {
        Map<Holder<MobEffect>, MobEffectInstance> out = new LinkedHashMap<>();
        for (var i : list(e)) out.put(i.getEffect(), i);
        return java.util.Collections.unmodifiableMap(out);   // 사본이라 여기에 넣은 것은 서버에 닿지 않는다 — 조용히 버리지 않고 던진다
    }

    /**
     * Paper 공개 필드 {@code LivingEntity.activeEffects} 자리(명세 {@code activeEffects =>} 줄): 지금 걸린 효과를 비추는 읽기 전용 맵. 읽는 값은
     * {@code getEffect} 처럼 사본이다. 맵에 직접 쓰기는 속성·패킷을 건너뛰는 길이라 UnsupportedOperationException. 월드에 없는 생물은 빈 맵.
     */
    public static Map<Holder<MobEffect>, MobEffectInstance> activeEffects(net.minecraft.world.entity.LivingEntity self) {
        return new java.util.AbstractMap<>() {
            @Override
            public java.util.Set<Map.Entry<Holder<MobEffect>, MobEffectInstance>> entrySet() {
                return self.furnaceHandleOrNull() == null ? java.util.Set.of() : self.getActiveEffectsMap().entrySet();
            }

            @Override
            public boolean containsKey(Object key) { return get(key) != null; }

            @Override
            @SuppressWarnings("unchecked")
            public MobEffectInstance get(Object key) {
                if (!(key instanceof Holder<?> h) || self.furnaceHandleOrNull() == null) return null;
                return self.getEffect((Holder<MobEffect>) h);
            }
        };
    }

    public static MobEffectInstance get(LivingEntity e, Holder<MobEffect> effect) {
        String k = key(effect);
        java.util.Optional<org.domi.furnace.api.entity.MobEffect> m = e instanceof Player p
                ? p.effects().stream().filter(x -> x.type().equals(k)).findFirst()
                : EntityStates.read(e, LivingEntityState.class, s -> s.effect(k), java.util.Optional.empty(), "LivingEntity#getEffect");
        return m.map(NmsMobEffectOps::nms).orElse(null);
    }

    /** Bukkit 원인을 서버 원인으로(같은 이름). null 이면 UNKNOWN. */
    public static org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause(org.bukkit.event.entity.EntityPotionEffectEvent.Cause c) {
        return c == null ? org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN : org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.valueOf(c.name());
    }

    /** Paper addEffect(효과): 원인 UNKNOWN. */
    public static boolean add(LivingEntity e, MobEffectInstance effect) { return add(e, effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN); }

    public static boolean add(LivingEntity e, MobEffectInstance effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
        var m = furnace(effect);
        if (e instanceof Player p) return await(p.addEffect(m, cause), true);
        if (EntityStates.live(e)) return EntityStates.change(e, LivingEntityState.class, s -> s.addEffect(m, cause), false, "LivingEntity#addEffect");
        EntityStates.write(e, LivingEntityState.class, s -> s.addEffect(m, cause), "LivingEntity#addEffect");
        return true;
    }

    /** Paper addEffect(…, fireEvent=false). */
    public static boolean addSilently(net.minecraft.world.entity.LivingEntity e, MobEffectInstance effect, org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
        NmsEntityOwner.write(e, "LivingEntity#addEffect");
        return (Boolean) e.furnaceEffectEdit("LivingEntity#addEffect", new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.AddEffect(furnace(effect), cause(cause), false));
    }

    /** 바닐라 forceAddEffect: 지금 효과와 견주지 않고 갈아 끼운다(이벤트 없음). */
    public static void force(net.minecraft.world.entity.LivingEntity e, MobEffectInstance effect) {
        if (e.furnaceIsConnectedPlayer()) throw new UnsupportedNmsCall("LivingEntity#forceAddEffect", "not supported for connected players");
        NmsEntityFields.setNamed(e, "LivingEntity#forcedEffect",
                List.of(key(effect.getEffect()), effect.getDuration(), effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon()));
    }

    /** Paper removeEffectNoUpdate(종류, 원인). */
    public static MobEffectInstance removeNoUpdate(net.minecraft.world.entity.LivingEntity e, Holder<MobEffect> effect, org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
        NmsEntityOwner.write(e, "LivingEntity#removeEffectNoUpdate");
        var gone = (org.domi.furnace.api.entity.MobEffect) e.furnaceEffectEdit("LivingEntity#removeEffectNoUpdate",
                new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.RemoveEffectNoUpdate(key(effect), cause(cause)));
        return gone == null ? null : nms(gone);
    }

    /** Paper removeEffect(종류): 원인 UNKNOWN. */
    public static boolean remove(LivingEntity e, Holder<MobEffect> effect) { return remove(e, effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN); }

    public static boolean remove(LivingEntity e, Holder<MobEffect> effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
        String k = key(effect);
        if (e instanceof Player p) {
            boolean had = p.effects().stream().anyMatch(x -> x.type().equals(k));
            return await(p.removeEffect(k, cause), had);
        }
        if (EntityStates.live(e)) return EntityStates.change(e, LivingEntityState.class, s -> s.removeEffect(k, cause), false, "LivingEntity#removeEffect");
        EntityStates.write(e, LivingEntityState.class, s -> s.removeEffect(k, cause), "LivingEntity#removeEffect");
        return true;
    }

    /** Paper removeAllEffects(): 원인 UNKNOWN. */
    public static boolean removeAll(LivingEntity e) { return removeAll(e, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN); }

    /** Paper removeAllEffects(원인): 하나라도 있었으면 true(취소된 것 포함). */
    public static boolean removeAll(LivingEntity e, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
        if (e instanceof Player p) {
            boolean had = !p.effects().isEmpty();
            var f = p.clearEffects(cause);
            return f.isDone() ? await(f, 0) > 0 : had;
        }
        if (EntityStates.live(e)) return EntityStates.change(e, LivingEntityState.class, s -> s.clearEffects(cause) > 0, false, "LivingEntity#removeAllEffects");
        EntityStates.write(e, LivingEntityState.class, s -> s.clearEffects(cause), "LivingEntity#removeAllEffects");
        return true;
    }

    /** 끝난 미래면 그 값(실패는 그대로 던짐), 넘겨진 것이면 추정값. */
    private static <T> T await(java.util.concurrent.CompletableFuture<T> f, T guess) {
        if (!f.isDone()) return guess;
        try {
            return f.join();
        } catch (java.util.concurrent.CompletionException ce) {
            if (ce.getCause() instanceof RuntimeException re) throw re;
            throw ce;
        }
    }
}
