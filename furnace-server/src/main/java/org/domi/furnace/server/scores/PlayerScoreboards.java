// 플러그인 점수판·플레이어별 점수판(Paper CraftScoreboardManager 와 같은 동작). 주 점수판 말고도 플러그인이 만든 점수판이 있고, 플레이어마다 보는 점수판이
// 하나다(화면 전용 — 팀 밀기·같은 팀 공격·명령은 늘 주 점수판). 점수판 변경 패킷은 그 점수판을 보는 플레이어에게만 간다(Paper PlayerList.broadcastAll(packet, board)).
// 통계·기준 점수(체력·죽음 수 등)는 주 점수판과 플러그인 점수판 전부에 오른다(Paper forAllObjectives).
package org.domi.furnace.server.scores;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.SetObjective;
import org.domi.furnace.server.net.protocol.play.SetPlayerTeam;

public final class PlayerScoreboards {

    private final Supplier<Collection<Player>> players;
    private volatile ServerScoreboard main;
    private final Map<UUID, ServerScoreboard> playerBoards = new ConcurrentHashMap<>();
    /** 플러그인이 만든 점수판(약한 참조 — Paper WeakCollection). */
    private final Set<ServerScoreboard> boards = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    public PlayerScoreboards(Supplier<Collection<Player>> players) { this.players = players; }

    /** 주 점수판을 단다(주 점수판은 이 묶음의 viewers 로 만들어진다). */
    public void main(ServerScoreboard main) {
        this.main = main;
        main.boards(this::all);
    }

    public ServerScoreboard main() { return main; }

    /** 주 점수판을 보는 플레이어(다른 점수판을 단 플레이어는 빠진다). */
    public List<Player> mainViewers() { return viewers(null); }

    private List<Player> viewers(ServerScoreboard board) {
        List<Player> out = new ArrayList<>();
        for (Player p : players.get()) if (playerBoards.get(p.uuid()) == board) out.add(p);
        return out;
    }

    /** Paper getNewScoreboard: 저장하지 않는 새 점수판. */
    public ServerScoreboard newBoard() {
        ServerScoreboard[] self = new ServerScoreboard[1];
        ServerScoreboard b = new ServerScoreboard(() -> viewers(self[0]), null);
        self[0] = b;
        b.boards(this::all);
        boards.add(b);
        return b;
    }

    /** 플레이어가 보는 점수판(Paper getPlayerBoard — 없으면 주 점수판). */
    public ServerScoreboard boardOf(UUID player) {
        ServerScoreboard b = playerBoards.get(player);
        return b != null ? b : main;
    }

    /**
     * Paper setPlayerBoard: 예전 점수판의 목록·사이드바·이름 아래 칸(번호 0~2만 — Paper 와 같다) 목표를 지우고 팀을 전부 지운 뒤, 새 점수판 전부를 보낸다.
     */
    public void setBoard(Player p, ServerScoreboard board) {
        ServerScoreboard old = boardOf(p.uuid());
        if (old == board) return;
        if (board == main) playerBoards.remove(p.uuid());
        else playerBoards.put(p.uuid(), board);
        Set<Objective> removed = new HashSet<>();
        synchronized (old) {
            for (int i = 0; i < 3; i++) {
                Objective o = old.getDisplayObjective(DisplaySlot.values()[i]);
                if (o != null && removed.add(o)) p.send(SetObjective.of(o, SetObjective.METHOD_REMOVE));
            }
            for (PlayerTeam t : old.getPlayerTeams()) p.send(SetPlayerTeam.remove(t));
        }
        board.sendTo(p);
    }

    /** Paper removePlayer(퇴장). */
    public void playerLeft(UUID player) { playerBoards.remove(player); }

    /** 주 점수판 + 플러그인 점수판(사진). */
    public List<ServerScoreboard> all() {
        List<ServerScoreboard> out = new ArrayList<>();
        if (main != null) out.add(main);
        synchronized (boards) {
            out.addAll(boards);
        }
        return out;
    }
}
