package org.domi.furnace.server.world;

import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.domi.furnace.server.entity.Player;

/**
 * 접속자 집합(서버 전체 — 모든 차원 월드가 같은 것을 쓴다)과 차원별 플레이어 목록(바닐라 {@code ServerLevel.players}).
 *
 * <p>차원별 목록은 바닐라처럼 <b>그 차원에 들어온 순서</b>다: 접속·차원 이동으로 들어오면 끝에 붙고, 떠나면(퇴장·차원 이동) 빠진다.
 * 리스폰은 바닐라 {@code PlayerList.respawn}(옛 플레이어를 빼고 새 플레이어를 끝에 붙임)처럼 같은 차원이어도 끝으로 옮긴다
 * ({@link #relist}). 목록에 드는 플레이어 <b>집합</b>은 예전 정의(접속 중이고 {@code p.dimension()} 이 이 차원)와 같다 — 차원 필드가
 * 바뀌는 즉시 {@link Player#dimension(String)} 이 {@link #dimensionChanged} 를 부른다.
 *
 * <p>차원별 목록은 플레이어 근접 색인(청크 격자, {@link Level#forEachNear})도 함께 들고 있다. 격자는 후보를 걸러 줄 뿐이고
 * 부르는 쪽이 늘 원래의 거리·상자 판정을 다시 한다. 후보는 언제나 목록 순서로 넘기므로 "같은 거리면 먼저 찾은 쪽" 같은 순서
 * 규칙이 전체 훑기와 같다. 격자 칸은 위치를 쓰는 곳({@code Player.applyMove·setRidingPos·setPosRaw})이 쓴 직후 {@link Level#moved}
 * 로 맞춘다 — 같은 스레드에서 위치를 바꾼 뒤 조회하면 늘 새 칸으로 찾는다.
 *
 * <p>쓰기(접속·퇴장·차원 이동·칸 바뀜)는 {@link #map} 모니터 아래, 읽기는 잠금 없이 불변 스냅샷 하나를 읽는다.
 */
public final class PlayerRoster {
    /** 넓은 격자 칸 한 변(블록) = 2^CELL_SHIFT. 128: 반경 128 조회가 3×3 칸 안팎, 몸 상자 조회가 1~4 칸. */
    public static final int CELL_SHIFT = 7;
    /** 촘촘한 격자 칸 한 변(블록) = 2^FINE_SHIFT. 128 블록 안에 수백 명이 몰린 곳의 좁은 조회(몸 상자·가까운 상대 찾기)용. {@code Player.gridCell} 은 이 칸이다. */
    static final int FINE_SHIFT = 4;
    /** 거리 제한 없는 "가장 가까운 플레이어" 조회의 1단계 반경(바닐라 사라짐 거리 128). 이 안에 아무도 없으면 전체를 훑는다. */
    public static final double NEAREST_FIRST_RADIUS = 128.0;
    /**
     * 이보다 적은 차원은 격자를 쓰지 않고 목록을 그대로 훑는다(PlayerScanBench: 15명은 목록이 조금 빠르고, 30명은 격자가 약 −25%).
     * -Dfurnace.playerGridMin 로 바꿔 잴 수 있다.
     */
    public static final int GRID_MIN_PLAYERS = Integer.getInteger("furnace.playerGridMin", 16);

    final ConcurrentHashMap<Integer, Player> map = new ConcurrentHashMap<>();
    /** 서버 전체 접속자, 바닐라 PlayerList.players 순서(접속 순, 리스폰 때 끝으로). 접속·퇴장·리스폰 때만 새로 만든다. */
    volatile Player[] array = new Player[0];
    private final HashMap<String, Level> levels = new HashMap<>();   // map 모니터 아래

    /** 이 차원 목록(없으면 만든다). 월드가 한 번 받아 둔다. */
    public Level level(String dimension) {
        synchronized (map) {
            return levels.computeIfAbsent(dimension, k -> new Level(this, k));
        }
    }

    /** 접속 등록(멱등 — 이미 있으면 차원 목록은 건드리지 않는다). 처음이면 그 차원 목록 끝에 붙는다(onTrackingStart). */
    /** World 전용. 처음이면 서버 전체 목록 끝(PlayerList.placeNewPlayer)과 그 차원 목록 끝(onTrackingStart)에 붙는다. 이미 있으면 그대로. */
    public void put(Player p) {
        synchronized (map) {
            Player old = map.put(p.entityId(), p);
            if (old != p) {
                if (old != null) {
                    array = without(array, old);
                    detach(old);
                }
                array = append(array, p);
                attach(p);
            }
            Player.bumpRoster();
        }
    }

    /**
     * World 전용. {@link #put} 과 같되 이미 끊긴 플레이어는 넣지 않는다. 퇴장은 끊김 표시 → {@link #remove} 순서라, 이 잠금 안에서 아직 안 끊겼으면
     * 빼는 일이 반드시 뒤에 온다 — 빠진 사람이 다시 올라 남는 일이 없다.
     */
    void putConnected(Player p) {
        synchronized (map) {
            if (!p.isDisconnected()) put(p);
        }
    }

    /** World 전용. */
    public void remove(int eid) {
        synchronized (map) {
            Player old = map.remove(eid);
            if (old != null) {
                array = without(array, old);
                detach(old);
            }
            Player.bumpRoster();
        }
    }

    /** 서버 전체 접속자(바닐라 PlayerList.players 순서 — 접속 순, 리스폰 때 끝으로). 고칠 수 없는 그때의 사본. */
    public java.util.List<Player> onlineInOrder() { return java.util.Collections.unmodifiableList(Arrays.asList(array)); }

    private static Player[] append(Player[] cur, Player p) {
        Player[] next = Arrays.copyOf(cur, cur.length + 1);
        next[cur.length] = p;
        return next;
    }

    private static Player[] without(Player[] cur, Player p) {
        int i = 0;
        while (i < cur.length && cur[i] != p) i++;
        if (i == cur.length) return cur;
        Player[] next = new Player[cur.length - 1];
        System.arraycopy(cur, 0, next, 0, i);
        System.arraycopy(cur, i + 1, next, i, cur.length - i - 1);
        return next;
    }

    /** {@code p.dimension()} 가 바뀌었다: 옛 차원 목록에서 빼고 새 차원 목록 끝에 붙인다(removePlayerImmediately → addDuringTeleport). */
    public void dimensionChanged(Player p) {
        synchronized (map) {
            Level cur = p.rosterLevel();
            if (cur == null || cur.key.equals(p.dimension())) return;
            boolean wasRemoved = p.removedFromLevel(), wasUntracked = p.chunkUntracked();
            detach(p);
            if (wasRemoved) attachRemoved(p, wasUntracked);   // 제거된 엔티티는 차원을 옮겨도 레벨 목록에 다시 오르지 않는다 — 리스폰의 relist 가 올린다
            else attach(p);
        }
    }

    /**
     * 리스폰(PlayerList.respawn): 서버 전체 목록과 지금 차원 목록에서 빼고 끝에 다시 붙인다 — 같은 차원이어도 순서가 끝으로 간다
     * (바닐라 players.remove(옛) → players.add(새), removePlayerImmediately → addRespawnedPlayer).
     */
    public void relist(Player p) {
        synchronized (map) {
            if (map.get(p.entityId()) != p) return;
            array = append(without(array, p), p);
            detach(p);
            attach(p);
        }
    }

    private void attach(Player p) {
        Level l = levels.computeIfAbsent(p.dimension(), k -> new Level(this, k));
        p.rosterLevel(l);
        p.levelRemoval(false, false);   // 목록에 (다시) 든다 — 리스폰·차원 이동
        p.gridCell = Snapshot.EMPTY_KEY;   // 먼저 "모름" — 이 사이 위치를 쓴 스레드는 moved 에서 잠금 쪽으로 온다
        p.gridCell = Level.cellOf(p.x(), p.z());
        l.publish(append(l.snap.players, p));
    }

    /** 레벨 목록이 아니라 새 차원의 "제거된 접속자"({@link Level#removed})로 붙인다(제거 상태 그대로). */
    private void attachRemoved(Player p, boolean untracked) {
        Level l = levels.computeIfAbsent(p.dimension(), k -> new Level(this, k));
        p.rosterLevel(l);
        p.levelRemoval(true, untracked);
        p.gridCell = Snapshot.EMPTY_KEY;
        l.removed = append(l.removed, p);
    }

    private void detach(Player p) {
        Level l = p.rosterLevel();
        if (l == null) return;
        p.rosterLevel(null);
        Player[] cur = l.snap.players, next = without(cur, p);
        if (next != cur) l.publish(next);
        Player[] rem = l.removed, remNext = without(rem, p);
        if (remNext != rem) l.removed = remNext;
    }

    /**
     * 엔티티 제거로 차원 목록에서 뺀다(바닐라 {@code Entity.remove(KILLED)} → {@code onTrackingEnd}: 죽고 20틱 뒤·엔드 크레딧을 띄울 때).
     * 서버 전체 접속자 목록({@code PlayerList.players})과 접속은 그대로고, 이 차원의 "레벨 목록"(잠 비율·사라짐·스폰 판정·근접 조회·
     * {@code getPlayers})에서만 빠진다. 소리·이벤트 방송({@code PlayerList.broadcast})은 여전히 받는다 — {@link Level#forEachConnected}.
     * 리스폰·차원 이동·퇴장이 다시 올리거나 치운다. 이 차원 목록에 있었으면 참(처음 뺄 때만), 이미 뺐거나 목록에 없으면 거짓.
     *
     * @param destroyed 제거 사유가 파괴(KILLED, 죽고 20틱)면 참 — 바닐라 {@code onDestroyed} 가 ChunkMap 추적에서도 뺀다({@link Player#chunkUntracked}).
     *                  엔드 크레딧의 {@code removePlayerImmediately(CHANGED_DIMENSION)} 은 거짓(레벨 목록에서만 빠진다).
     *                  참이면 잠금 안에서 아직 죽어 있는지 다시 확인한다(리스폰이 끼어든 경우 살아난 플레이어를 빼지 않는다).
     */
    public boolean removeFromLevel(Player p, boolean destroyed) {
        synchronized (map) {
            if (map.get(p.entityId()) != p) return false;
            Level l = p.rosterLevel();
            if (l == null) return false;
            // 죽음 경로: 잠금 안에서 다시 확인 — region 이 removedAfterDeath 를 읽은 뒤 IO 스레드의 리스폰(respawn → relist)이 끼었다면 이미 살아 있다
            if (destroyed && !p.vitals().isDeadOrDying()) return false;
            Player[] cur = l.snap.players, next = without(cur, p);
            if (next == cur) return false;
            // 읽는 쪽(forEachConnected)이 snap → removed 순으로 읽으므로 쓰기는 removed 추가 → snap 발행 순서: 한 번의 방송을 못 받는 일은 없다(많아야 두 번)
            l.removed = append(l.removed, p);
            p.levelRemoval(true, destroyed);
            l.publish(next);
            return true;
        }
    }

    /** 한 차원의 플레이어 목록(도착 순) + 청크 격자 색인. */
    public static final class Level {
        final PlayerRoster roster;
        final String key;
        volatile Snapshot snap = Snapshot.EMPTY;
        /** 이 차원에 접속해 있지만 엔티티가 제거된 플레이어(죽고 20틱 뒤·엔드 크레딧 중). 레벨 목록({@link #snap})에는 없고 방송에만 든다. */
        volatile Player[] removed = new Player[0];

        Level(PlayerRoster roster, String key) {
            this.roster = roster;
            this.key = key;
        }

        public String dimension() { return key; }

        public PlayerRoster roster() { return roster; }

        /** 목록 순서대로 모두. */
        public void forEach(Consumer<Player> c) {
            for (Player p : snap.players) c.accept(p);
        }

        /**
         * 이 차원에 접속한 플레이어 모두 — 엔티티가 제거된 플레이어(죽음 화면·엔드 크레딧)도 포함(바닐라 {@code PlayerList.broadcast} 가 보는 서버 전체
         * 목록에서 차원이 같은 것). 소리·레벨 이벤트·블록 이벤트 방송용. 순서는 레벨 목록 다음에 제거된 순.
         */
        public void forEachConnected(Consumer<Player> c) {
            for (Player p : snap.players) c.accept(p);
            for (Player p : removed) c.accept(p);
        }

        public boolean isEmpty() { return snap.players.length == 0; }

        public int size() { return snap.players.length; }

        /** 지금 격자로 후보를 거르는가(인원이 GRID_MIN_PLAYERS 이상). 아니면 forEachNear 는 전체를 넘긴다. */
        public boolean gridActive() { return snap.players.length >= GRID_MIN_PLAYERS; }

        /** 지금 목록 복사본(목록 순서). */
        public Player[] toArray() { return snap.players.clone(); }

        /**
         * 격자 칸이 [x0,x1]×[z0,z1] 와 겹치는 플레이어를 <b>목록 순서대로</b>. 상자 안에 있는 플레이어는 모두 들어 있고(위치를 쓴
         * 스레드가 바로 칸을 맞추므로), 상자 밖 플레이어가 섞일 수 있다 — 부르는 쪽이 원래 판정을 다시 한다. 칸이 플레이어 수보다
         * 많으면 그냥 전체를 넘긴다(같은 규칙: 상위 집합 + 목록 순서).
         */
        public void forEachNear(double x0, double z0, double x1, double z1, Consumer<Player> c) {
            Snapshot s = snap;
            Player[] ps = s.players;
            if (ps.length < GRID_MIN_PLAYERS || !(x0 <= x1) || !(z0 <= z1)) {   // 적은 인원·NaN 등 — 걸러 내지 않는다
                for (Player p : ps) c.accept(p);
                return;
            }
            Grid far = s.far;
            int cx0 = cellCoord(x0, CELL_SHIFT), cx1 = cellCoord(x1, CELL_SHIFT), cz0 = cellCoord(z0, CELL_SHIFT), cz1 = cellCoord(z1, CELL_SHIFT);
            long cells = ((long) cx1 - cx0 + 1) * ((long) cz1 - cz0 + 1);
            long[] acc = null;   // null 이면 모두가 후보
            int found = ps.length;
            if (cells <= far.cellCount && cells <= 64) {   // 볼 칸이 플레이어 있는 칸보다 많으면(몰린 서버의 넓은 조회) 그냥 전부가 싸다
                acc = far.gather(cx0, cx1, cz0, cz1);
                if (acc == null) return;
                found = 0;
                for (long bits : acc) found += Long.bitCount(bits);
            }
            // 넓은 칸으로 덜 걸러졌으면(한곳에 몰림) 촘촘한 칸으로 — 칸을 찾는 값이 플레이어를 하나씩 보는 값보다 쌀 때만
            int fx0 = cellCoord(x0, FINE_SHIFT), fx1 = cellCoord(x1, FINE_SHIFT), fz0 = cellCoord(z0, FINE_SHIFT), fz1 = cellCoord(z1, FINE_SHIFT);
            if (((long) fx1 - fx0 + 1) * ((long) fz1 - fz0 + 1) < found) {
                acc = s.near.gather(fx0, fx1, fz0, fz1);
                if (acc == null) return;
            }
            if (acc == null) {
                for (Player p : ps) c.accept(p);
                return;
            }
            for (int k = 0; k < acc.length; k++) {   // 낮은 번호부터 = 목록 순서
                long bits = acc[k];
                while (bits != 0) {
                    c.accept(ps[(k << 6) + Long.numberOfTrailingZeros(bits)]);
                    bits &= bits - 1;
                }
            }
        }

        /**
         * 플레이어 위치를 쓴 직후(쓴 스레드에서): 격자 칸이 바뀌었으면 스냅샷을 고친다.
         *
         * <p>잠금 없는 빠른 길(칸이 같으면 돌아감)의 정확성은 {@code Player.x/z} 와 {@code gridCell} 이 <b>volatile</b> 인 데 기댄다(Dekker 꼴):
         * 쓴 쪽은 x/z 쓰기 → gridCell 읽기, 잠금 쪽은 gridCell 을 "모름"으로 쓰기 → x/z 읽기라 둘 중 하나는 반드시 상대를 본다.
         * 그 volatile 을 떼면 칸이 낡은 채 남을 수 있다(PlayerRosterRaceTest).
         *
         * <p>비용: 칸을 넘는 쓰기 한 번 = 바뀐 두 칸만 고친 새 스냅샷({@link Grid#moved}, 해시 배열 얕은 복사). 같은 칸 쓰기는 수십 ns.
         * 잠금은 모든 차원이 같이 쓰는 {@code roster.map} 이다.
         */
        public void moved(Player p, double x, double z) {
            if (cellOf(x, z) == p.gridCell) return;
            synchronized (roster.map) {
                if (p.rosterLevel() != this) return;   // 그 사이 떠났다
                long before = p.gridCell;
                p.gridCell = Snapshot.EMPTY_KEY;        // attach 와 같은 이유(다른 스레드가 동시에 위치를 쓰면 그쪽도 잠금으로 온다)
                long c = cellOf(p.x(), p.z());          // 잠금 안에서 최신 위치로
                p.gridCell = c;
                if (c != before) snap = snap.moved(p, before, c);
            }
        }

        /** 잠금 안에서: 목록(과 각자의 gridCell)으로 스냅샷을 새로 만든다. */
        void publish(Player[] players) {
            snap = Snapshot.build(players);
        }

        static int cellCoord(double v, int shift) {
            return (int) Math.max(Math.min(Math.floor(v), 1.0E9), -1.0E9) >> shift;
        }

        static long cellOf(double x, double z) { return key(cellCoord(x, FINE_SHIFT), cellCoord(z, FINE_SHIFT)); }

        /** 촘촘한 칸이 든 넓은 칸. */
        static long farCell(long fine) {
            int d = CELL_SHIFT - FINE_SHIFT;
            return key((int) (fine >> 32) >> d, (int) fine >> d);
        }

        static long key(int cx, int cz) { return ((long) cx << 32) | (cz & 0xffffffffL); }
    }

    /** 불변: 목록 + 넓은 격자와 촘촘한 격자. */
    static final class Snapshot {
        static final long EMPTY_KEY = Long.MIN_VALUE;   // cellCoord 범위(±1e9/16)에서 나올 수 없는 값
        static final Snapshot EMPTY = new Snapshot(new Player[0], Grid.EMPTY, Grid.EMPTY);

        final Player[] players;
        final Grid far, near;

        private Snapshot(Player[] players, Grid far, Grid near) {
            this.players = players;
            this.far = far;
            this.near = near;
        }

        static Snapshot build(Player[] players) {
            int n = players.length;
            if (n == 0) return EMPTY;
            long[] fine = new long[n], wide = new long[n];
            for (int i = 0; i < n; i++) {
                fine[i] = players[i].gridCell;
                wide[i] = Level.farCell(fine[i]);
            }
            return new Snapshot(players, Grid.build(wide), Grid.build(fine));
        }

        /** p 의 칸만 from → to 로 바뀐 스냅샷({@link #build} 를 다시 한 것과 같은 내용). */
        Snapshot moved(Player p, long from, long to) {
            int i = 0;
            while (i < players.length && players[i] != p) i++;
            if (i == players.length || from == EMPTY_KEY) return build(players);
            long wideFrom = Level.farCell(from), wideTo = Level.farCell(to);
            Grid f = wideFrom == wideTo ? far : far.moved(i, wideFrom, wideTo), g = near.moved(i, from, to);
            return f == null || g == null ? build(players) : new Snapshot(players, f, g);
        }
    }

    /** 불변: 칸 → 그 칸 플레이어의 목록 번호 비트 집합. 열린 주소 해시. */
    static final class Grid {
        static final Grid EMPTY = new Grid(new long[] {Snapshot.EMPTY_KEY}, new long[1][], 0, 0);

        private final long[] keys;
        /** 다 떠난 칸은 열쇠만 남고 null 이다. */
        private final long[][] vals;
        /** 쓴 열쇠 자리 수(다 떠난 칸 포함). */
        private final int used;
        /** 플레이어가 있는 칸 수. */
        final int cellCount;

        private Grid(long[] keys, long[][] vals, int used, int cellCount) {
            this.keys = keys;
            this.vals = vals;
            this.used = used;
            this.cellCount = cellCount;
        }

        static Grid build(long[] cells) {
            int n = cells.length, words = (n + 63) >>> 6;
            int cap = Integer.highestOneBit(Math.max(4, n * 4 - 1)) << 1;
            long[] keys = new long[cap];
            Arrays.fill(keys, Snapshot.EMPTY_KEY);
            long[][] vals = new long[cap][];
            int count = 0;
            for (int i = 0; i < n; i++) {
                int s = find(keys, cells[i]);
                if (vals[s] == null) {
                    keys[s] = cells[i];
                    vals[s] = new long[words];
                    count++;
                }
                vals[s][i >>> 6] |= 1L << i;
            }
            return new Grid(keys, vals, count, count);
        }

        /** i 번 플레이어를 from 칸에서 to 칸으로 옮긴 격자. 빈 자리가 모자라면 null(처음부터 다시 만들어야 한다). */
        Grid moved(int i, long from, long to) {
            int a = find(keys, from), b = find(keys, to);
            boolean fresh = keys[b] == Snapshot.EMPTY_KEY;
            if (vals[a] == null || fresh && used * 2 >= keys.length) return null;
            long[][] v = vals.clone();
            long[] k = keys;
            if (fresh) {
                k = keys.clone();
                k[b] = to;
            }
            long[] left = v[a].clone(), joined = v[b] == null ? new long[left.length] : v[b].clone();
            left[i >>> 6] &= ~(1L << i);
            joined[i >>> 6] |= 1L << i;
            long any = 0;
            for (long bits : left) any |= bits;
            int count = cellCount + (v[b] == null ? 1 : 0) - (any == 0 ? 1 : 0);
            v[a] = any == 0 ? null : left;
            v[b] = joined;
            return new Grid(k, v, fresh ? used + 1 : used, count);
        }

        /** 칸 [cx0,cx1]×[cz0,cz1] 에 있는 플레이어 번호 비트(고치지 말 것), 아무도 없으면 null. */
        long[] gather(int cx0, int cx1, int cz0, int cz1) {
            long[] acc = null;
            boolean own = false;
            for (int cx = cx0; cx <= cx1; cx++) {
                for (int cz = cz0; cz <= cz1; cz++) {
                    long[] v = get(Level.key(cx, cz));
                    if (v == null) continue;
                    if (acc == null) {
                        acc = v;
                        continue;
                    }
                    if (!own) {
                        acc = acc.clone();
                        own = true;
                    }
                    for (int k = 0; k < acc.length; k++) acc[k] |= v[k];
                }
            }
            return acc;
        }

        long[] get(long k) { return vals[find(keys, k)]; }

        /** k 가 있는 자리, 없으면 들어갈 빈 자리. */
        private static int find(long[] keys, long k) {
            int mask = keys.length - 1;
            long h = k * 0x9E3779B97F4A7C15L;
            int s = (int) (h ^ (h >>> 32)) & mask;
            while (keys[s] != k && keys[s] != Snapshot.EMPTY_KEY) s = (s + 1) & mask;
            return s;
        }
    }
}
