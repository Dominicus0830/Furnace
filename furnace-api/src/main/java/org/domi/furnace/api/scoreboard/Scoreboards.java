// 점수판들(Furnace.server().scoreboards()): 주 점수판, 새 점수판, 플레이어마다 보여 줄 점수판(플레이어별 팀 색·접두어 같은 것).
package org.domi.furnace.api.scoreboard;

import org.domi.furnace.api.entity.Player;

public interface Scoreboards {

    /** 서버 주 점수판(/team·/scoreboard 와 같은 것, 월드와 함께 저장된다). */
    Scoreboard main();

    /** 저장되지 않는 새 점수판. {@link #show} 로 보여 준 사람에게만 보인다. */
    Scoreboard create();

    /** 그 플레이어가 지금 보는 점수판(따로 건 것이 없으면 주 점수판). */
    Scoreboard viewedBy(Player player);

    /** 그 플레이어에게 이 점수판을 보여 준다(주 점수판을 주면 되돌린다). 접속이 끊기면 저절로 풀린다. */
    void show(Player player, Scoreboard board);
}
