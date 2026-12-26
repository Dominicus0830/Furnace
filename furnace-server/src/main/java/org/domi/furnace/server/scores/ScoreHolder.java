// 바닐라 ScoreHolder — 점수의 주인. 플레이어는 접속 이름, 일반 엔티티는 UUID 문자열, 그 밖에는 임의 이름("#가짜" 포함).
package org.domi.furnace.server.scores;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.scores.ScoreHolder")
public interface ScoreHolder {

    String WILDCARD_NAME = "*";

    /** 바닐라 getScoreboardName. */
    String scoreboardName();

    /** 명령 피드백의 이름. 1.20.1 은 점수 주인이 글자라 점수판 이름 그대로다. */
    default Text feedbackDisplayName() { return Text.text(scoreboardName()); }

    ScoreHolder WILDCARD = () -> WILDCARD_NAME;

    /** 바닐라 forNameOnly. */
    static ScoreHolder forNameOnly(String name) {
        if (name.equals(WILDCARD_NAME)) return WILDCARD;
        return () -> name;
    }

    /** 플레이어·엔티티의 점수판 이름(바닐라 Entity.getScoreboardName). */
    static String nameOf(Rider r) {
        return r instanceof Player p ? p.name() : ((Entity) r).uuid().toString();
    }

    /** 플레이어·엔티티를 점수 주인으로. */
    static ScoreHolder of(Rider r) {
        String name = nameOf(r);
        return () -> name;
    }
}
