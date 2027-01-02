// 바닐라 1.21.3 의 쓰기 컴포넌트: consumable(먹기·마시기)·consume effect 다섯·use_remainder·use_cooldown·death_protection.
// 플레이어와 몹이 같은 코드를 쓴다({@link ItemUser}). 서버 스택은 불변이라 바닐라의 제자리 변경은 새 스택을 돌려주는 것으로 옮긴다.
package org.domi.furnace.server.entity;

import java.util.List;
import java.util.Map;
import org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.world.gameevent.GameEvent;

@VanillaPort({
        "net.minecraft.world.item.component.Consumable",
        "net.minecraft.world.item.component.UseRemainder",
        "net.minecraft.world.item.component.UseCooldown",
        "net.minecraft.world.item.component.DeathProtection"})
public final class Consumables {
    private Consumables() { }

    private static final String FOOD = "minecraft:food", POTION = "minecraft:potion_contents", STEW = "minecraft:suspicious_stew_effects",
            OMINOUS = "minecraft:ominous_bottle_amplifier";
    /** ConsumableListener 를 구현하는 컴포넌트. */
    private static final List<String> LISTENERS = List.of(FOOD, POTION, STEW, OMINOUS);
    private static final int BAD_OMEN_TICKS = 120000, STEW_TICKS = 160;

    // ------------------------------------------------------------------ Consumable

    /** consumable 컴포넌트(없으면 null). */
    static Map<?, ?> of(ItemStack s) { return ItemTools.component(s, "minecraft:consumable") instanceof Map<?, ?> m ? m : null; }

    public static boolean has(ItemStack s) { return of(s) != null; }

    /** consumeTicks: consume_seconds(기본 1.6) × 20. */
    static int consumeTicks(Map<?, ?> c) { return (int) (number(c.get("consume_seconds"), 1.6F) * 20.0F); }

    /** animation(기본 eat). */
    static String animation(Map<?, ?> c) { return c.get("animation") instanceof String a ? a : "eat"; }

    private static String sound(Map<?, ?> c) { return soundName(c.get("sound"), "minecraft:entity.generic.eat"); }

    /** SoundEvent 홀더: 이름이거나 직접 정의({@code sound_id}). */
    static String soundName(Object v, String def) {
        if (v instanceof String s) return s;
        return v instanceof Map<?, ?> m && m.get("sound_id") instanceof String s ? s : def;
    }

    private static float number(Object v, float def) { return v instanceof Number n ? n.floatValue() : def; }

    /** canConsume: 음식이면서 플레이어면 배고프거나 언제나 먹을 수 있는 것, 그 밖은 언제나. */
    private static boolean canConsume(Player p, ItemStack s) {
        return !(ItemTools.component(s, FOOD) instanceof Map<?, ?> f) || p.vitals().canEat(Boolean.TRUE.equals(f.get("can_always_eat")));
    }

    /** startConsuming(플레이어)의 결과. SKIP 은 consumable 이 없다. */
    public enum Start { SKIP, FAIL, STARTED, INSTANT }

    /** startConsuming: 못 먹으면 FAIL, 시간이 걸리면 쓰기 시작, 0 틱이면 INSTANT — 부르는 쪽이 {@link #consume} 으로 끝낸다. */
    public static Start start(Player p, int hand, ItemStack s) {
        Map<?, ?> c = of(s);
        if (c == null) return Start.SKIP;
        if (!canConsume(p, s)) return Start.FAIL;
        int ticks = consumeTicks(c);
        if (ticks <= 0) return Start.INSTANT;
        p.startUsingItem(hand, ticks);
        return Start.STARTED;
    }

    /** ItemStack.finishUsingItem(플레이어). */
    public static ItemStack finishUsing(Player p, ItemStack s) { return finishUsing(ItemUser.of(p), s); }

    /** ItemStack.finishUsingItem: Item.finishUsingItem(consumable 이면 onConsume) 뒤 use_remainder·use_cooldown. 손에 들 스택을 돌려준다(같은 객체면 그대로). */
    static ItemStack finishUsing(ItemUser u, ItemStack s) {
        if (Consuming.isSpyglass(s)) {   // SpyglassItem.finishUsingItem → stopUsing
            u.playSound("minecraft:item.spyglass.stop_using", 1.0F, 1.0F);
            return afterUse(u, s, s);
        }
        ItemStack r = consume(u, s);
        if (diedDropping(u)) return ItemStack.EMPTY;
        return afterUse(u, s, r);
    }

    /** Consumable.onConsume(플레이어, 뒤처리 없이 — ItemStack.use 가 따로 한다). */
    public static ItemStack consume(Player p, ItemStack s) {
        var u = ItemUser.of(p);
        ItemStack r = consume(u, s);
        return diedDropping(u) ? ItemStack.EMPTY : r;
    }

    /**
     * 쓰다가 죽어 소지품이 떨어졌나. 바닐라는 그 뒤에 죽은 몸의 손에 유리병을 두지만 되살아날 때 사라진다 — 여기서는 되살아나도 같은 인벤토리라 두지 않는다.
     */
    private static boolean diedDropping(ItemUser u) {
        return u.player() != null && u.player().vitals().health() <= 0.0F && u.level() != null && !u.level().gameRule("keepInventory");
    }

    /**
     * onConsume: 입자·소리(16) → 사용 통계·consume_item → 듣는 컴포넌트마다 onConsume → on_consume_effects → 게임 이벤트 → 하나 소모.
     * 바닐라의 스택은 제자리에서 줄어, 마시다 죽어 떨어진 것도 하나 줄어든다 — 여기서는 듣는 컴포넌트를 부르기 전에 칸을 미리 줄여 같게 한다.
     */
    private static ItemStack consume(ItemUser u, ItemStack s) {
        Map<?, ?> c = of(s);
        if (c == null) return s;
        emitParticlesAndSounds(u, s, c, 16);
        Player p = u.player();
        if (p != null) {
            p.awardStat("minecraft:used:" + ItemTools.itemName(s), 1);
            var adv = p.advancements();
            if (adv != null) adv.trigger("minecraft:consume_item", org.domi.furnace.server.ServerCore.lootStackOf(s));
        }
        ItemStack rest = u.infinite() ? s : s.withCount(s.count() - 1);
        if (p != null && rest != s) shrinkHeld(p, s, rest);
        listeners(s, name -> onConsume(u, s, c, name));
        String item = ItemTools.itemName(s);   // Paper: 원인은 아이템으로 가른다
        Cause cause = item.equals("minecraft:milk_bucket") ? Cause.MILK : item.equals("minecraft:potion") ? Cause.POTION_DRINK : Cause.FOOD;
        applyEffects(u, c.get("on_consume_effects"), cause);
        u.gameEvent(animation(c).equals("drink") ? GameEvent.DRINK : GameEvent.EAT, u.position());
        return rest;
    }

    /** 쓰는 스택이 들린 칸(쓰는 손, 없으면 두 손 가운데 같은 객체)을 미리 줄인다. */
    private static void shrinkHeld(Player p, ItemStack s, ItemStack rest) {
        var inv = p.inventory();
        int main = inv.heldWindowSlot();
        if (inv.get(main) == s && p.usingHand != 1) inv.set(main, rest);
        else if (inv.get(45) == s) inv.set(45, rest);
    }

    /** getAllOfType(ConsumableListener): 스택이 덧댄 것 먼저, 그다음 아이템 기본값. */
    private static void listeners(ItemStack s, java.util.function.Consumer<String> run) {
        var patch = s.patch().entries();
        for (String k : patch.keySet()) if (LISTENERS.contains(k) && patch.get(k) != null) run.accept(k);
        for (String k : LISTENERS) if (!patch.containsKey(k) && ItemTools.component(s, k) != null) run.accept(k);
    }

    private static void onConsume(ItemUser u, ItemStack s, Map<?, ?> consumable, String listener) {
        Object v = ItemTools.component(s, listener);
        switch (listener) {
            case FOOD -> {   // FoodProperties: 먹는 소리(모두에게) → 플레이어면 허기·트림
                var r = u.random();
                playAt(u, sound(consumable), "neutral", 1.0F, triangle(r, 1.0F, 0.4F));
                if (u.player() != null && v instanceof Map<?, ?> f) {
                    u.player().vitals().eatFood((int) number(f.get("nutrition"), 0.0F), number(f.get("saturation"), 0.0F), s);
                    playAt(u, "minecraft:entity.player.burp", "players", 0.5F, between(r, 0.9F, 1.0F));
                }
            }
            case POTION -> {   // PotionContents.applyToLivingEntity: 목록 순서대로, 즉시 효과는 그 자리에서
                float scale = ItemTools.component(s, "minecraft:potion_duration_scale") instanceof Number n ? n.floatValue() : 1.0F;
                for (MobEffectInstance e : Consuming.potionEffects(s)) {
                    MobEffectInstance i = e.withScaledDuration(scale);
                    if (!i.effect().isInstantaneous()) u.addEffect(i, Cause.POTION_DRINK);
                    else if (u.player() != null) ThrownPotion.applyInstant(u.player(), i, 1.0, null, u.player());   // 피해 물약은 indirectMagic(마신 플레이어) — pvp 가 꺼져 있으면 안 맞는다
                    else u.applyInstant(i.effect(), i.amplifier());
                }
            }
            case STEW -> {
                if (v instanceof List<?> l) for (Object o : l) if (o instanceof Map<?, ?> m) u.addEffect(stewEffect(m), Cause.UNKNOWN);
            }
            default -> u.addEffect(new MobEffectInstance(MobEffect.BAD_OMEN, BAD_OMEN_TICKS, (int) number(v, 0.0F), false, false, true), Cause.UNKNOWN);
        }
    }

    private static MobEffectInstance stewEffect(Map<?, ?> m) {
        return new MobEffectInstance(MobEffect.byName(String.valueOf(m.get("id"))), (int) number(m.get("duration"), STEW_TICKS), 0, false, true, true);
    }

    /**
     * ItemStack.onUseTick 의 앞부분: 사용 시간의 7/32 를 지났고 남은 틱이 4 의 배수면 입자·소리(5).
     */
    static void useTick(ItemUser u, ItemStack s, int remaining) {
        Map<?, ?> c = of(s);
        if (c == null) return;
        int ticks = consumeTicks(c);
        if (ticks - remaining > (int) (ticks * 0.21875F) && remaining % 4 == 0) emitParticlesAndSounds(u, s, c, 5);
    }

    /** emitParticlesAndSounds: 난수 순서(참거짓, 삼각 둘, 균등 하나, 입자마다 셋)를 지킨다. 입자는 클라이언트가 스스로 낸다. */
    private static void emitParticlesAndSounds(ItemUser u, ItemStack s, Map<?, ?> c, int count) {
        RandomSource r = u.random();
        float eatVolume = r.nextBoolean() ? 0.5F : 1.0F;
        float eatPitch = triangle(r, 1.0F, 0.2F);
        float drinkPitch = between(r, 0.9F, 1.0F);
        boolean drink = animation(c).equals("drink");
        if (!Boolean.FALSE.equals(c.get("has_consume_particles"))) for (int i = 0; i < count * 3; i++) r.nextFloat();   // spawnItemParticles
        String own = u.consumeSound(s);
        u.playSound(own != null ? own : sound(c), drink ? 0.5F : eatVolume, drink ? drinkPitch : eatPitch);
    }

    /** RandomSource.triangle(float, float) — double 판과 달리 nextFloat 둘을 쓴다. */
    private static float triangle(RandomSource r, float center, float spread) { return center + spread * (r.nextFloat() - r.nextFloat()); }

    /** Mth.randomBetween. */
    private static float between(RandomSource r, float min, float max) { return r.nextFloat() * (max - min) + min; }

    private static void playAt(ItemUser u, String sound, String source, float volume, float pitch) {
        Vec3 at = u.position();
        if (u.level() != null) u.level().playSound(null, at.x(), at.y(), at.z(), sound, source, volume, pitch);
    }

    /** Paper Consumable.cancelUsingItem(PlayerItemConsumeEvent 취소): 클라이언트가 먼저 건 효과를 지우고 지금 효과를 다시 보낸다. */
    static void cancelUsing(Player p, ItemStack s) {
        if (of(s) == null) return;
        listeners(s, k -> {
            if (k.equals(OMINOUS)) sendRemoved(p, MobEffect.BAD_OMEN);
            else if (k.equals(STEW) && ItemTools.component(s, k) instanceof List<?> l) {
                for (Object o : l) if (o instanceof Map<?, ?> m) sendRemoved(p, MobEffect.byName(String.valueOf(m.get("id"))));
            }
        });
        for (MobEffectInstance e : p.vitals().activeEffects()) p.send(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(p.entityId(), e, false));
    }

    private static void sendRemoved(Player p, MobEffect effect) {
        p.send(new org.domi.furnace.server.net.protocol.play.RemoveMobEffect(p.entityId(), effect.registryId()));
    }

    // ------------------------------------------------------------------ ConsumeEffect

    /** 효과 목록(on_consume_effects·death_effects)을 차례로 적용한다. */
    static void applyEffects(ItemUser u, Object effects, Cause cause) {
        if (!(effects instanceof List<?> list)) return;
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> e)) continue;
            switch (String.valueOf(e.get("type"))) {
                case "minecraft:apply_effects" -> applyStatusEffects(u, e, cause);
                case "minecraft:remove_effects" -> removeStatusEffects(u, e.get("effects"), cause);
                case "minecraft:clear_all_effects" -> u.removeAllEffects(cause);
                case "minecraft:teleport_randomly" -> teleportRandomly(u, number(e.get("diameter"), 16.0F));
                case "minecraft:play_sound" -> {   // level.playSound(null, blockPosition(), …): 칸 가운데
                    Vec3 at = u.position();
                    if (u.level() != null) {
                        u.level().playSound(null, new Pos((int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z())),
                                soundName(e.get("sound"), "minecraft:intentionally_empty"), u.soundSource(), 1.0F, 1.0F);
                    }
                }
                default -> { }
            }
        }
    }

    /** ApplyStatusEffectsConsumeEffect: 난수 하나로 전부 걸지 정한다. */
    private static void applyStatusEffects(ItemUser u, Map<?, ?> e, Cause cause) {
        if (u.random().nextFloat() >= number(e.get("probability"), 1.0F)) return;
        if (e.get("effects") instanceof List<?> l) for (Object o : l) if (o instanceof Map<?, ?> m) u.addEffect(Consuming.fromMap(m), cause);
    }

    /** RemoveStatusEffectsConsumeEffect: 이름 하나·이름 목록·#태그. */
    private static void removeStatusEffects(ItemUser u, Object effects, Cause cause) {
        if (effects instanceof List<?> l) {
            for (Object o : l) u.removeEffect(MobEffect.byName(String.valueOf(o)), cause);
        } else if (effects instanceof String s && s.startsWith("#")) {
            int[] ids = ItemContext.gameplayTags().ids("minecraft:mob_effect", s.substring(1));
            if (ids != null) for (int id : ids) u.removeEffect(MobEffect.byName(ItemContext.name("minecraft:mob_effect", id)), cause);
        } else if (effects instanceof String s) {
            u.removeEffect(MobEffect.byName(s), cause);
        }
    }

    /** TeleportRandomlyConsumeEffect: 최대 16번, 지름 안 아무 곳(난수 x·y·z)으로. 성공하면 옛 자리에 teleport 게임 이벤트, 새 자리에서 소리. */
    private static void teleportRandomly(ItemUser u, float diameter) {
        var level = u.level();
        if (level == null) return;
        var r = u.random();
        int min = level.minBuildHeight(), max = min + level.dimensionType().logicalHeight() - 1;
        for (int i = 0; i < 16; i++) {
            Vec3 at = u.position();
            double x = at.x() + (r.nextDouble() - 0.5) * diameter;
            double y = Math.clamp(at.y() + (r.nextDouble() - 0.5) * diameter, (double) min, (double) max);
            double z = at.z() + (r.nextDouble() - 0.5) * diameter;
            u.stopRiding();
            Vec3 old = u.position();
            Vec3 to = u.randomTeleport(x, y, z);
            if (to == ItemUser.TELEPORT_CANCELLED) return;
            if (to == null) continue;
            u.gameEvent(GameEvent.TELEPORT, old);
            boolean fox = u.isFox();
            level.playSound(null, to.x(), to.y(), to.z(), fox ? "minecraft:entity.fox.teleport" : "minecraft:item.chorus_fruit.teleport",
                    fox ? "neutral" : "players", 1.0F, 1.0F);
            u.resetFallDistance();
            if (u.player() != null) u.player().vitals().resetCurrentImpulseContext();
            return;
        }
    }

    // ------------------------------------------------------------------ 쓴 뒤(use_remainder·use_cooldown)

    /** ItemStack.applyAfterUseComponentSideEffects(플레이어). */
    public static ItemStack afterUse(Player p, ItemStack before, ItemStack after) { return afterUse(ItemUser.of(p), before, after); }

    /** ItemStack.applyAfterUseComponentSideEffects: before 는 쓰기 전 사본, after 는 쓰고 난 스택. */
    static ItemStack afterUse(ItemUser u, ItemStack before, ItemStack after) {
        ItemStack out = withRemainder(u, before, after);
        if (u.player() != null && ItemTools.component(before, "minecraft:use_cooldown") instanceof Map<?, ?> m) {
            u.player().addCooldown(before, (int) (number(m.get("seconds"), 0.0F) * 20.0F));
        }
        return out;
    }

    /** Animal.usePlayerItem: 하나를 쓰고(무한 재료면 그대로) use_remainder 만 적용한다(재사용 대기 없음). 돌려준 것이 손에 들 스택이다. */
    public static ItemStack useOne(Player p, ItemStack s) {
        return withRemainder(ItemUser.of(p), s, p.hasInfiniteMaterials() ? s : s.withCount(s.count() - 1));
    }

    /** UseRemainder.convertIntoRemainder. */
    private static ItemStack withRemainder(ItemUser u, ItemStack before, ItemStack after) {
        if (!(ItemTools.component(before, "minecraft:use_remainder") instanceof Map<?, ?> m) || u.infinite() || after.count() >= before.count()) return after;
        ItemStack rest = remainder(m);
        if (after.isEmpty()) return rest;
        u.giveExtra(rest);
        return after;
    }

    @SuppressWarnings("unchecked")
    private static ItemStack remainder(Map<?, ?> m) { return ItemStackCodecs.fromCanonical((Map<String, Object>) m); }

    // ------------------------------------------------------------------ death_protection

    /** 죽음을 막는 아이템인가(checkTotemDeathProtection 이 손에서 찾는 것). */
    static boolean protectsFromDeath(ItemStack s) { return ItemTools.component(s, "minecraft:death_protection") instanceof Map; }

    /** DeathProtection.TOTEM_OF_UNDYING. */
    private static final List<Object> TOTEM_EFFECTS = List.of(
            Map.of("type", "minecraft:clear_all_effects"),
            Map.of("type", "minecraft:apply_effects", "effects", List.of(
                    Map.of("id", "minecraft:regeneration", "duration", 900, "amplifier", 1),
                    Map.of("id", "minecraft:absorption", "duration", 100, "amplifier", 1),
                    Map.of("id", "minecraft:fire_resistance", "duration", 800))));

    /** DeathProtection.applyEffects. 아이템 없이 되살아났으면(Paper: 이벤트가 취소를 풀었다) 불사의 토템의 것. */
    static void applyDeathEffects(ItemUser u, ItemStack used) {
        Object effects = used == null ? TOTEM_EFFECTS : ItemTools.component(used, "minecraft:death_protection") instanceof Map<?, ?> m ? m.get("death_effects") : null;
        applyEffects(u, effects, Cause.TOTEM);
    }
}
