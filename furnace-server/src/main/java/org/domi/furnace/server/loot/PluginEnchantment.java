package org.domi.furnace.server.loot;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.entity.MobType;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.entity.Targetable;

/** 플러그인이 넣은 마법 부여 하나. 바닐라 {@code Enchantment} 의 메서드와 같은 뜻이다. */
public interface PluginEnchantment {

    /** "이름공간:이름". */
    String id();

    /** 바닐라 Rarity 순번(0..3). */
    int rarity();

    int minLevel();

    int maxLevel();

    int minCost(int level);

    int maxCost(int level);

    boolean treasure();

    boolean curse();

    boolean tradeable();

    boolean discoverable();

    boolean canEnchant(String item);

    boolean isPrimaryItem(String item);

    boolean compatibleWith(String other);

    Text fullName(int level);

    // ---- 전투 효과. 맞은 것을 처리하는 region 스레드에서 바닐라와 같은 때·순서로 부른다.

    /** getDamageBonus. */
    default float damageBonus(int level, MobType type) { return 0.0F; }

    /** getDamageProtection. */
    default int damageProtection(int level, String damageType, Rider causing, Rider direct) { return 0; }

    /** doPostAttack(때린 쪽, 맞은 쪽). */
    default void postAttack(Targetable user, Targetable target, int level) {}

    /** doPostHurt(맞은 쪽, 때린 쪽). */
    default void postHurt(Targetable user, Targetable attacker, int level) {}
}
