package org.domi.furnace.api.internal;

import org.domi.furnace.api.text.Text;

/**
 * 플러그인이 NMS 마법 부여 레지스트리에 새로 넣은 마법 부여의 규칙. 서버가 마법 부여대·모루·전리품·주민 거래·/enchant 에서 바닐라 것처럼 묻는다.
 * 아무 region 스레드에서나 불린다(Paper 도 서버 스레드에서 플러그인 메서드를 부른다).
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
}
