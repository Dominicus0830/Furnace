// 바닐라 CombatTracker — 최근 피해 기록으로 사망 메시지를 만든다(낙하 변형 death.fell.accident.* 포함).
// 전투 진입/종료는 Hooks 로 알린다(player_combat_enter/end). 차이: 손에 든 이름 붙은 아이템(.item 변형)은 아직 보지 않는다.
package org.domi.furnace.server.entity.damage;

import java.util.ArrayList;
import java.util.function.Supplier;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemNames;
import org.domi.furnace.server.item.ItemTools;
import java.util.List;
import org.domi.furnace.api.text.Text;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.damagesource.CombatTracker")
public final class CombatTracker {

    public static final int RESET_DAMAGE_STATUS_TIME = 100;

    /** @param fallLocation 바닐라 FallLocation 이름(generic·ladder·vines·…·water), 없으면 null */
    /** attacker: 원인 엔티티(getEntity) 이름, direct: 직접 엔티티(getDirectEntity) 이름. 없으면 null. */
    public record Entry(DamageType source, float damage, String fallLocation, float fallDistance, Text attacker, Text direct, Supplier<ItemStack> weapon) {
        public Entry(DamageType source, float damage, String fallLocation, float fallDistance, Text attacker) {
            this(source, damage, fallLocation, fallDistance, attacker, attacker, null);
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private int lastDamageTime;
    private boolean takingDamage;
    private boolean inCombat;
    private int combatStartTime, combatEndTime;

    /** 바닐라 LivingEntity.onEnterCombat / onLeaveCombat — 플레이어는 player_combat_enter / end 패킷을 보낸다. */
    public interface Hooks {
        void enterCombat();
        void leaveCombat(int duration);
    }

    private Hooks hooks;

    public void hooks(Hooks h) { this.hooks = h; }

    /** 바닐라 getCombatDuration. */
    public int combatDuration(int tickCount) { return inCombat ? tickCount - combatStartTime : combatEndTime - combatStartTime; }

    /** @param tickCount 주인의 tickCount, fallLocation 맞은 순간의 FallLocation(없으면 null) */
    public void recordDamage(DamageType source, float damage, String fallLocation, float fallDistance, int tickCount, boolean alive) {
        recordDamage(source, damage, fallLocation, fallDistance, tickCount, alive, null);
    }

    /** attacker: 원인 엔티티의 표시 이름(없으면 null). */
    public void recordDamage(DamageType source, float damage, String fallLocation, float fallDistance, int tickCount, boolean alive, Text attacker) {
        recordDamage(source, damage, fallLocation, fallDistance, tickCount, alive, attacker, attacker);
    }

    /** attacker: 원인 엔티티 이름, direct: 직접 엔티티 이름(없으면 null). */
    public void recordDamage(DamageType source, float damage, String fallLocation, float fallDistance, int tickCount, boolean alive, Text attacker, Text direct) {
        recordDamage(source, damage, fallLocation, fallDistance, tickCount, alive, attacker, direct, null);
    }

    /** livingCause: 피해의 원인 엔티티(getEntity)가 LivingEntity 인가 — 첫 피해에서 전투에 들어가는 조건. */
    public void recordDamage(DamageType source, float damage, String fallLocation, float fallDistance, int tickCount, boolean alive, Text attacker, Text direct, Supplier<ItemStack> weapon) {
        recheckStatus(tickCount, alive);
        entries.add(new Entry(source, damage, fallLocation, fallDistance, attacker, direct, weapon));
        lastDamageTime = tickCount;
        takingDamage = true;
        if (!inCombat && alive && weapon != null) {
            inCombat = true;
            lastDamageTime = combatStartTime = combatEndTime = tickCount;
            if (hooks != null) hooks.enterCombat();
        }
    }

    public Text getDeathMessage(Text victim) { return getDeathMessage(victim, null); }

    /** killCredit: 주인의 getKillCredit 이름(없으면 null) — 원인 엔티티 없는 피해의 ".player" 변형에 쓴다. */
    public Text getDeathMessage(Text victim, Text killCredit) {
        if (entries.isEmpty()) return Text.translatable("death.attack.generic", victim);
        Entry last = entries.get(entries.size() - 1);
        Entry fall = mostSignificantFall();
        if (last.source().fallVariants() && fall != null) return fallMessage(fall, last, victim);
        if (last.source().intentionalGameDesign()) {   // [의도된 게임 디자인] 링크(MCPE-28723)
            Text link = Text.translatable("chat.square_brackets", Text.translatable("death.attack.badRespawnPoint.link"))
                    .style(st -> st.clickEvent(org.domi.furnace.api.text.ClickEvent.openUrl("https://bugs.mojang.com/browse/MCPE-28723"))
                            .hoverEvent(org.domi.furnace.api.text.HoverEvent.showText(Text.text("MCPE-28723"))));
            return Text.translatable("death.attack." + last.source().msgId() + ".message", victim, link);
        }
        return localizedDeathMessage(last, victim, killCredit);
    }

    /**
     * 바닐라 DamageSource.getLocalizedDeathMessage: 원인·직접 엔티티가 모두 없으면 killCredit 이 있을 때 "death.attack.<msgId>.player",
     * 아니면 "death.attack.<msgId>". 있으면 원인(없으면 직접) 엔티티 이름을 붙이고, 원인이 이름 붙은 아이템을 들었으면 .item 변형.
     */
    public static Text localizedDeathMessage(Entry e, Text victim, Text killCredit) {
        String key = "death.attack." + e.source().msgId();
        if (e.attacker() == null && e.direct() == null) {
            return killCredit != null ? Text.translatable(key + ".player", victim, killCredit) : Text.translatable(key, victim);
        }
        return withWeapon(key, victim, e.attacker() != null ? e.attacker() : e.direct(), e.weapon());
    }

    /** 바닐라: 원인의 주 손에 이름 붙은 아이템이 있으면 key.item 에 그 아이템까지, 아니면 key. */
    private static Text withWeapon(String key, Text victim, Text killer, Supplier<ItemStack> weapon) {
        ItemStack held = weapon == null ? ItemStack.EMPTY : weapon.get();
        return !held.isEmpty() && ItemTools.component(held, "minecraft:custom_name") != null
                ? Text.translatable(key + ".item", victim, killer, ItemNames.displayName(held))
                : Text.translatable(key, victim, killer);
    }

    /** 바닐라 CombatTracker.getFallMessage: last = 마지막 피해(원인 엔티티가 killer). */
    private Text fallMessage(Entry fall, Entry last, Text victim) {
        Text killer = last.attacker();
        DamageType s = fall.source();
        if (s.isFall() || s.alwaysMostSignificantFall()) {
            String loc = fall.fallLocation() != null ? fall.fallLocation() : "generic";
            return Text.translatable("death.fell.accident." + loc, victim);
        }
        Text fallKiller = fall.attacker();
        if (fallKiller != null && !fallKiller.equals(killer)) return withWeapon("death.fell.assist", victim, fallKiller, fall.weapon());
        if (killer != null) return withWeapon("death.fell.finish", victim, killer, last.weapon());
        return Text.translatable("death.fell.killer", victim);
    }

    private Entry mostSignificantFall() {
        Entry bestFall = null, bestLocated = null;
        float bestFallDistance = 0, bestLocatedDistance = 0;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            Entry prev = i > 0 ? entries.get(i - 1) : null;
            boolean always = e.source().alwaysMostSignificantFall();
            float d = always ? Float.MAX_VALUE : e.fallDistance();
            if ((e.source().isFall() || always) && d > 0 && (bestFall == null || d > bestFallDistance)) {
                bestFall = i > 0 ? prev : e;
                bestFallDistance = d;
            }
            if (e.fallLocation() != null && (bestLocated == null || e.damage() > bestLocatedDistance)) {
                bestLocated = e;
                bestLocatedDistance = e.damage();
            }
        }
        if (bestFallDistance > 5.0f && bestFall != null) return bestFall;
        return bestLocatedDistance > 5.0f && bestLocated != null ? bestLocated : null;
    }

    /** 바닐라 recheckStatus: 마지막 피해 후 100틱(전투 중이면 300) 지났거나 죽었으면 기록을 비운다. */
    public void recheckStatus(int tickCount, boolean alive) {
        int limit = inCombat ? 300 : RESET_DAMAGE_STATUS_TIME;
        if (takingDamage && (!alive || tickCount - lastDamageTime > limit)) {
            boolean wasInCombat = inCombat;
            takingDamage = false;
            inCombat = false;
            combatEndTime = tickCount;
            if (wasInCombat && hooks != null) hooks.leaveCombat(combatDuration(tickCount));
            entries.clear();
        }
    }
}
