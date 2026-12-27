package org.domi.furnace.api.internal;

import org.domi.furnace.api.text.Text;

/**
 * 플러그인이 NMS 마법 부여 레지스트리에 새로 넣은 마법 부여(호환 계층이 구현, {@link RegistryInternals#addEnchantment} 로 넘긴다). 서버가 마법 부여대·
 * 모루·전리품·주민 거래·/enchant·전투에서 바닐라 것처럼 묻는다. 아무 region 스레드에서나 불린다(Paper 도 서버 스레드에서 플러그인 메서드를 부른다).
 */
public interface CustomEnchantment {

    /** "이름공간:이름". */
    String id();

    /** 바닐라 Rarity 순번: 0 흔함, 1 드묾, 2 희귀, 3 매우 희귀(뽑기 무게와 모루 비용이 여기서 나온다). */
    int rarity();

    int minLevel();

    int maxLevel();

    int minCost(int level);

    int maxCost(int level);

    boolean treasure();

    boolean curse();

    boolean tradeable();

    boolean discoverable();

    /** 모루·/enchant·enchant_randomly 가 보는 아이템(바닐라 canEnchant). */
    boolean canEnchant(String item);

    /** 마법 부여대·enchant_with_levels 가 보는 아이템(바닐라 category.canEnchant). */
    boolean isPrimaryItem(String item);

    /** 다른 마법 부여와 함께 붙을 수 있는가(바닐라 isCompatibleWith — 양쪽 검사). */
    boolean compatibleWith(String other);

    /** /enchant 결과 같은 채팅에 나오는 이름(바닐라 getFullname). */
    Text fullName(int level);

    // ---- 전투 효과(바닐라 {@code Enchantment} 의 같은 이름 메서드). 맞은 region 의 스레드에서, 바닐라와 같은 때·순서로 부른다.

    /** getDamageBonus. mobType: 0 없음, 1 언데드, 2 절지, 3 우민, 4 수생. */
    default float damageBonus(int level, int mobType) { return 0.0F; }

    /** getDamageProtection. */
    default int damageProtection(int level, EntityOverrides.Hurt source) { return 0; }

    /** doPostAttack(때린 쪽, 맞은 쪽, 단계). */
    default void postAttack(org.domi.furnace.api.entity.Entity user, org.domi.furnace.api.entity.Entity target, int level) {}

    /** doPostHurt(맞은 쪽, 때린 쪽, 단계). */
    default void postHurt(org.domi.furnace.api.entity.Entity user, org.domi.furnace.api.entity.Entity attacker, int level) {}
}
