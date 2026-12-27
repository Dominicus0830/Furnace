// 점수판 다리(2026-12-05). 호환 계층의 NMS MinecraftServer#getScoreboard(ServerScoreboard)·Objective·PlayerTeam 이 서버 주 점수판
// (바닐라 ServerScoreboard 이식)을 그대로 읽고 쓰는 길이다. 불안정한 내부 다리다(호환 계층 전용).
package org.domi.furnace.api.internal;

import java.util.List;
import java.util.Map;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;

/**
 * 서버 주 점수판. 서버 점수판은 잠금으로 지켜져 어느 스레드에서도 부를 수 있고, 바뀌면 서버가 바닐라처럼 접속자에게 패킷을 보내고 저장 표시를 한다.
 *
 * <p>이름 값은 바닐라 직렬화 이름이다: 기준은 {@code ObjectiveCriteria#getName}(예: {@code dummy}·{@code minecraft.custom:minecraft.jump}),
 * 표시 방식은 {@code integer}·{@code hearts}, 표시 칸은 바닐라 {@code DisplaySlot} 번호(0 list, 1 sidebar, 2 below_name, 3~18 팀 색),
 * 팀 보이기·충돌은 {@code always}·{@code never}·{@code hideForOtherTeams}·{@code hideForOwnTeam}·{@code pushOtherTeams}·{@code pushOwnTeam},
 * 팀 색은 {@code ChatFormatting} 이름({@code red}·{@code reset} 등). 같은 서버 목표·팀에는 늘 같은 손잡이를 돌려준다.
 */
public interface ScoreboardInternals {

    /** 서버 주 점수판(바닐라 {@code MinecraftServer#getScoreboard}). */
    Board main();

    /** Paper {@code getNewScoreboard}: 저장하지 않는 새 점수판. 통계·기준 점수는 주 점수판처럼 오르고, 패킷은 이 점수판을 보는 플레이어에게만 간다. */
    Board newBoard();

    /** 통계·기준 점수가 오르는 점수판 전부(Paper CraftScoreboardManager 의 목록): 주 점수판과 플러그인이 만들어 아직 쓰는 점수판. */
    default java.util.List<Board> all() { return java.util.List.of(main()); }

    /** 플레이어가 보는 점수판(Paper {@code getPlayerBoard} — 따로 단 것이 없으면 주 점수판). */
    Board playerBoard(java.util.UUID player);

    /**
     * Paper {@code CraftPlayer#setScoreboard}: 예전 점수판 표시(목록·사이드바·이름 아래)와 팀을 지우고 새 점수판 전부를 보낸다. 화면 전용이다(팀 밀기·같은 팀 공격·명령은
     * 주 점수판). 접속해 있지 않으면 IllegalStateException, 끊기는 중이면 아무것도 안 한다.
     */
    void setPlayerBoard(java.util.UUID player, Board board);

    /** Paper {@code CraftScoreboardManager#removePlayer}: 플레이어별 점수판을 잊는다(주 점수판으로 돌아간다). 화면에는 보내지 않는다. */
    default void forgetPlayerBoard(java.util.UUID player) { throw new UnsupportedOperationException("forgetPlayerBoard"); }

    /** 바닐라 {@code ObjectiveCriteria#byName}: 이름 있는 기준 또는 통계 기준({@code 종류:값}, 점 구분). 모르면 null. */
    Criteria criteria(String name);

    /** 서버가 켜질 때부터 있는 기준 전부(바닐라 {@code ObjectiveCriteria.CRITERIA_CACHE} 의 처음 내용): 이름 있는 기준과 {@code minecraft.custom} 통계. */
    default java.util.List<Criteria> defaultCriteria() { return java.util.List.of(); }

    /** 기준 하나(이름은 바닐라 정규 이름). */
    record Criteria(String name, boolean readOnly, String renderType) {}

    /** 바닐라 {@code NumberFormat}: 0 blank, 1 styled(모양), 2 fixed(글). */
    record NumberFormat(int type, Style style, Text fixed) {
        public static final NumberFormat BLANK = new NumberFormat(0, null, null);

        public static NumberFormat styled(Style style) { return new NumberFormat(1, style, null); }

        public static NumberFormat fixed(Text text) { return new NumberFormat(2, null, text); }
    }

    /** 바닐라 {@code PlayerScoreEntry}. */
    record ScoreEntry(String owner, int value, Text display, NumberFormat numberFormat) {}

    /** 바닐라 {@code ReadOnlyScoreInfo}(점수 하나의 읽기 사진). */
    record ScoreInfo(int value, boolean locked, Text display, NumberFormat numberFormat) {}

    interface Board {

        /** 호환 계층이 이 점수판에 붙여 두는 손잡이(NMS·Bukkit 객체 — 점수판과 함께 사라진다). */
        java.util.concurrent.ConcurrentMap<Object, Object> attachments();

        /** 없으면 null. */
        Objective objective(String name);

        /** 바닐라 addObjective: 같은 이름이 있으면 IllegalArgumentException, 모르는 기준·표시 방식도 IllegalArgumentException. */
        Objective addObjective(String name, String criteria, Text displayName, String renderType, boolean displayAutoUpdate, NumberFormat numberFormat);

        List<Objective> objectives();

        void removeObjective(Objective objective);

        /** 표시 칸 번호의 목표, 없으면 null. */
        Objective displayObjective(int slot);

        /** null 이면 비운다. */
        void setDisplayObjective(int slot, Objective objective);

        /** 서버 점수판이 이 목표를 걸어 둔 표시 칸 수(바닐라 {@code getObjectiveDisplaySlotCount}). */
        int objectiveDisplaySlotCount(Objective objective);

        /**
         * 바닐라 getOrCreatePlayerScore. {@code displayName} 은 주인의 표시 이름(엔티티면 그 이름, 이름만 있으면 null) — 목표가 표시 자동 갱신이면 쓴다.
         */
        ScoreAccess score(String holder, Text displayName, Objective objective, boolean forceWritable);

        /** 없으면 null. */
        ScoreInfo scoreInfo(String holder, Objective objective);

        List<ScoreEntry> listScores(Objective objective);

        Map<Objective, Integer> listScores(String holder);

        /** 점수가 있는 주인 이름들. */
        List<String> trackedPlayers();

        void resetAllScores(String holder);

        void resetScore(String holder, Objective objective);

        /** 이 기준의 모든 목표에서 주인 점수(쓰기 강제) — 바닐라 forAllObjectives. */
        List<ScoreAccess> forAllObjectives(String criteria, String holder, Text displayName);

        /** 바닐라 entityRemoved(점수와 팀에서 뺀다). */
        void entityRemoved(String holder);

        /** 없으면 null. */
        Team team(String name);

        /** 바닐라 addPlayerTeam: 이미 있으면 그 팀. */
        Team addTeam(String name);

        void removeTeam(Team team);

        /** 다른 팀에 있으면 먼저 뺀다. 새로 들어갔으면 참. */
        boolean addPlayerToTeam(String player, Team team);

        /** 팀에 있었으면 참. */
        boolean removePlayerFromTeam(String player);

        /** 그 팀에 없으면 IllegalStateException(바닐라와 같은 글). */
        void removePlayerFromTeam(String player, Team team);

        /** Paper {@code ServerScoreboard#addPlayersToTeam}: 하나라도 새로 들어갔으면 넘긴 이름 전부를 한 패킷으로 보내고 참. */
        boolean addPlayersToTeam(java.util.Collection<String> players, Team team);

        /** Paper {@code ServerScoreboard#removePlayersFromTeam}: 하나라도 그 팀에 없으면 IllegalStateException. */
        void removePlayersFromTeam(java.util.Collection<String> players, Team team);

        List<Team> teams();

        /** 없으면 null. */
        Team playersTeam(String player);
    }

    /** 서버 목표 손잡이. 지워진 목표의 쓰기도 서버 객체에 간다(바닐라처럼 점수판에는 안 보인다). */
    interface Objective {
        /** 이 객체에 딸린 호환 계층 보기 하나(처음이면 make 로 만든다). 보기는 이 객체를 붙들어도 된다 — 함께 버려진다. */
        <T> T view(Class<T> type, java.util.function.Supplier<T> make);

        String name();

        String criteria();

        boolean criteriaReadOnly();

        Text displayName();

        void displayName(Text text);

        /** 바닐라 getFormattedDisplayName(대괄호·호버). */
        Text formattedDisplayName();

        String renderType();

        void renderType(String type);

        boolean displayAutoUpdate();

        void displayAutoUpdate(boolean value);

        /** null 이면 기본. */
        NumberFormat numberFormat();

        void numberFormat(NumberFormat format);
    }

    /** 서버 팀 손잡이. */
    interface Team {
        /** 이 객체에 딸린 호환 계층 보기 하나(처음이면 make 로 만든다). 보기는 이 객체를 붙들어도 된다 — 함께 버려진다. */
        <T> T view(Class<T> type, java.util.function.Supplier<T> make);

        String name();

        Text displayName();

        void displayName(Text text);

        Text formattedDisplayName();

        /** 바닐라 getFormattedName(이름): 접두·접미·색을 입힌 이름. */
        Text formatName(Text name);

        Text prefix();

        void prefix(Text text);

        Text suffix();

        void suffix(Text text);

        String color();

        void color(String formatting);

        boolean allowFriendlyFire();

        void allowFriendlyFire(boolean value);

        boolean seeFriendlyInvisibles();

        void seeFriendlyInvisibles(boolean value);

        String nameTagVisibility();

        void nameTagVisibility(String value);

        String deathMessageVisibility();

        void deathMessageVisibility(String value);

        String collisionRule();

        void collisionRule(String value);

        /** 지금 들어 있는 이름들(사진). */
        List<String> players();
    }

    /** 바닐라 ScoreAccess(값을 바꾸면 서버가 갱신 패킷을 보낸다). */
    interface ScoreAccess {
        int get();

        /** 읽기 전용 기준인데 강제가 아니면 IllegalStateException. */
        void set(int value);

        boolean locked();

        void lock();

        void unlock();

        Text display();

        void display(Text text);

        void numberFormatOverride(NumberFormat format);
    }
}
