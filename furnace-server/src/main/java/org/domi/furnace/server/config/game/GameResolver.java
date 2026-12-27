// 여러 출처에 적힌 값에서 월드 하나의 값을 고른다.
//   1. 좁게 정한 쪽이 이긴다: 종류별 > 월드별 > 전체. 종류별끼리는 월드 안에 적은 것이 먼저, 이름을 정확히 쓴 쪽 > 별표 > "#묶음".
//   2. 같은 자리면 플러그인 > furnace.yml > furnace.properties.
//   3. 묶음 스위치가 꺼져 있으면 두 파일에 적은 값을 보지 않는다(플러그인이 코드로 정한 값은 남는다). 월드별 스위치가 전체 스위치를 이긴다.
package org.domi.furnace.server.config.game;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class GameResolver {

    /** 이기는 순서대로: 플러그인, 파일, 옛 파일. */
    final GameLayer plugin, file, properties;

    GameResolver(GameLayer plugin, GameLayer file, GameLayer properties) {
        this.plugin = plugin;
        this.file = file;
        this.properties = properties;
    }

    private record Ranked(GameLayer.Entry entry, int source) {
        long worldRank() { return entry.world() == null ? -1 : entry.world().specificity(); }

        long typeRank() { return entry.type() == null ? Long.MIN_VALUE : entry.type().specificity(); }
    }

    private static final Comparator<Ranked> WINS_FIRST = Comparator.comparing((Ranked r) -> r.entry.type() != null)
            .thenComparingLong(Ranked::worldRank).thenComparingLong(Ranked::typeRank).thenComparingInt(r -> -r.source).reversed();

    /** 그 월드에서 묶음에 적은 값을 쓰는가. */
    boolean on(GameGroup g, String world) {
        GameLayer.Entry e = switchEntry(g, world);
        return e == null || (Boolean) e.value();
    }

    /** 이긴 스위치 줄, 적지 않았으면 null. */
    GameLayer.Entry switchEntry(GameGroup g, String world) {
        GameLayer.Entry best = null;
        for (GameLayer l : new GameLayer[] {file, plugin}) {   // 뒤의 것이 같은 자리를 이긴다
            for (GameLayer.Entry e : l.entries.values()) {
                if (e.slot().key() != null || e.slot().group() != g || !inWorld(e, world)) continue;
                if (best == null || rank(e) >= rank(best)) best = e;
            }
        }
        return best;
    }

    private static long rank(GameLayer.Entry e) { return e.world() == null ? -1 : e.world().specificity(); }

    private static boolean inWorld(GameLayer.Entry e, String world) { return e.world() == null || world != null && e.world().matches(world); }

    /** 이 월드에서 이 키에 닿는 줄들(종류별 포함), 이기는 순서대로. */
    List<GameLayer.Entry> matching(GameKey k, String world) {
        boolean on = on(k.group, world);
        List<Ranked> out = new ArrayList<>();
        collect(out, plugin, k, world, 0);
        if (on) {
            collect(out, file, k, world, 1);
            collect(out, properties, k, world, 2);
        }
        out.sort(WINS_FIRST);
        return out.stream().map(Ranked::entry).toList();
    }

    private static void collect(List<Ranked> out, GameLayer l, GameKey k, String world, int source) {
        for (GameLayer.Entry e : l.entries.values()) if (e.slot().key() == k && inWorld(e, world)) out.add(new Ranked(e, source));
    }

    /** 바탕값(종류를 묻지 않는 값)을 정한 줄, 기본값이면 null. */
    GameLayer.Entry base(GameKey k, String world) {
        for (GameLayer.Entry e : matching(k, world)) if (e.type() == null) return e;
        return null;
    }

    /** 그 종류의 값을 정한 줄, 기본값이면 null. */
    GameLayer.Entry typed(GameKey k, String world, int id, String name) {
        for (GameLayer.Entry e : matching(k, world)) if (e.type() == null || e.type().matchesType(k.scope, id, name)) return e;
        return null;
    }

    /** 이 월드에 닿는 줄이 furnace.properties 말고도 있는가. */
    private boolean set(java.util.Set<GameGroup> groups, String world) {
        for (GameLayer l : new GameLayer[] {file, plugin}) {
            for (GameLayer.Entry e : l.entries.values()) if (groups.contains(e.slot().group()) && inWorld(e, world)) return true;
        }
        return false;
    }

    GameValues resolve(String world) {
        Object[] base = new Object[GameKeys.count()];
        Object[][] typed = new Object[base.length][];
        for (GameKey k : GameKeys.all()) {
            List<GameLayer.Entry> all = matching(k, world);
            Object b = null;
            boolean any = false;
            for (GameLayer.Entry e : all) {
                if (e.type() != null) any = true;
                else if (b == null) b = e.value();
            }
            base[k.index] = b == null ? k.def : b;
            if (!any) {
                typed[k.index] = b == null ? GameValues.typeDefaults(k) : null;
                continue;
            }
            Object[] t = b == null ? GameValues.typeDefaults(k) : null;
            if (t == null) {
                t = new Object[k.scope.names().size()];
                java.util.Arrays.fill(t, base[k.index]);
            }
            for (int i = all.size() - 1; i >= 0; i--) {   // 지는 쪽부터 덮어 이긴 값이 남게
                GameLayer.Entry e = all.get(i);
                if (e.type() == null) continue;
                for (int id : e.type().ids(k.scope)) t[id] = e.value();
            }
            typed[k.index] = t;
        }
        return GameValues.of(base, typed).withEntitySettings(set(GameKeys.ACTIVATION_GROUPS, world), set(GameKeys.HANDLE_GROUPS, world));
    }
}
