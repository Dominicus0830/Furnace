// 점수판 목표(바닐라 Objective)와 그 점수. 항목은 플레이어 이름 또는 엔티티 UUID 문자열.
package org.domi.furnace.api.scoreboard;

import java.util.Map;
import java.util.OptionalInt;
import org.domi.furnace.api.text.Text;

/** 아무 스레드. 바꾸면 그 점수판을 보는 접속자에게 바로 알린다(어느 칸에 걸린 목표만 점수를 보낸다 — 바닐라와 같다). */
public interface Objective {

    String name();

    /** 기준 이름(dummy·health·deathCount …). */
    String criteria();

    Text displayName();

    void displayName(Text name);

    /** 그 항목의 점수. 없으면 비어 있다. */
    OptionalInt score(String entry);

    /** 점수를 쓴다(없으면 만든다). 읽기 전용 기준(health 등)이면 IllegalStateException. */
    void setScore(String entry, int value);

    /** 더하고 새 값을 돌려준다(없으면 0 에서). */
    int addScore(String entry, int amount);

    /** 그 항목의 이 목표 점수를 지운다. */
    void resetScore(String entry);

    /** 항목 → 점수(바닐라 listPlayerScores 순서). */
    Map<String, Integer> scores();
}
