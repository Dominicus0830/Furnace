// PlayerClientOptionsChangeEvent — 접속한 플레이어의 클라이언트가 설정(언어·시야 거리·채팅·스킨·주로 쓰는 손)을 보내 와 적용하기 직전.
// 값이 그대로여도 올 때마다 불린다. 지금 값은 player() 에서 읽는다. 플레이어의 region 스레드에서 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerClientOptionsChangeEvent extends PlayerEvent {

    private final String locale;
    private final int viewDistance;
    private final int chatVisibility;
    private final boolean chatColors;
    private final int skinParts;
    private final boolean rightHanded;
    private final boolean textFiltering;
    private final boolean allowsListing;
    private final int particleStatus;

    public PlayerClientOptionsChangeEvent(Player player, String locale, int viewDistance, int chatVisibility, boolean chatColors, int skinParts, boolean rightHanded, boolean textFiltering, boolean allowsListing, int particleStatus) {
        super(player);
        this.locale = locale;
        this.viewDistance = viewDistance;
        this.chatVisibility = chatVisibility;
        this.chatColors = chatColors;
        this.skinParts = skinParts;
        this.rightHanded = rightHanded;
        this.textFiltering = textFiltering;
        this.allowsListing = allowsListing;
        this.particleStatus = particleStatus;
    }

    /** 언어(예: ko_kr). */
    public String locale() { return locale; }

    /** 시야 거리. */
    public int viewDistance() { return viewDistance; }

    /** 채팅: 0 모두, 1 시스템만, 2 숨김. */
    public int chatVisibility() { return chatVisibility; }

    /** 채팅 색을 보는가. */
    public boolean chatColors() { return chatColors; }

    /** 보이는 스킨 부분 비트. */
    public int skinParts() { return skinParts; }

    /** 오른손잡이인가. */
    public boolean rightHanded() { return rightHanded; }

    /** 채팅 거르기를 켰는가. */
    public boolean textFiltering() { return textFiltering; }

    /** 서버 목록에 이름이 보여도 되는가. */
    public boolean allowsListing() { return allowsListing; }

    /** 입자: 0 전부, 1 줄임, 2 최소. */
    public int particleStatus() { return particleStatus; }
}
