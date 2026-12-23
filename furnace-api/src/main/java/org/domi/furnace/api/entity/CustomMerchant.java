// 엔티티 없이 플러그인이 만든 상인(Bukkit Bukkit.createMerchant). 제목과 거래 목록만 있고, Furnace.createMerchant 로 만든다.
// 거래 목록 읽기·바꾸기는 어느 스레드에서든 곧바로 된다(서버가 쥔 목록을 통째로 바꿔 끼운다). 거래 창은 Player#openMerchant 로 연다.
package org.domi.furnace.api.entity;

import java.util.List;
import org.domi.furnace.api.text.Text;

public interface CustomMerchant {

    Text title();

    /** 지금 거래 목록(사본 — 사용 횟수는 읽은 순간 값). */
    List<MerchantRecipe> trades();

    /** 거래 목록을 통째로 바꾼다(열린 창은 다음에 열 때 새 목록을 본다). 알 수 없는 아이템이면 IllegalArgumentException. */
    void setTrades(List<MerchantRecipe> recipes);

    /** 지금 거래 중인 플레이어(없으면 null). */
    java.util.UUID tradingPlayer();

    /** 호환 계층이 자기 쪽 객체를 붙여 두는 자리(같은 상인에는 늘 같은 객체를 돌려주려고). */
    Object attachment();

    /** 서버가 거래 목록을 읽기 직전에 부를 일을 하나 둔다(호환 계층이 플러그인이 고친 NMS 목록을 되쓰는 자리). */
    default void furnaceOffersHook(Runnable pull) {}

    void attach(Object attachment);
}
