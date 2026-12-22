// 플레이어가 조합법 책을 여닫거나 만들 수 있는 것만 보기를 바꿀 때, 값이 바뀌기 직전에 플레이어를 가진 region 스레드에서 불린다. 취소할 수 없다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerRecipeBookSettingsChangeEvent extends PlayerEvent {

    private final Book book;
    private final boolean open;
    private final boolean filtering;

    public PlayerRecipeBookSettingsChangeEvent(Player player, Book book, boolean open, boolean filtering) {
        super(player);
        this.book = book;
        this.open = open;
        this.filtering = filtering;
    }

    /** 어느 책인가. */
    public Book book() { return book; }

    /** 열려 있는가. */
    public boolean open() { return open; }

    /** 만들 수 있는 것만 보는가. */
    public boolean filtering() { return filtering; }

    /** 책 종류: 제작대, 화로, 용광로, 훈연기. */
    public enum Book { CRAFTING, FURNACE, BLAST_FURNACE, SMOKER }
}
