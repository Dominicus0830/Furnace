// 관찰자의 "차례대로 늘어놓은 추적 표"가 어떤 순서로 보고 그만 봐도 추적 맵과 같은지.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.SplittableRandom;
import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.junit.jupiter.api.Test;

class PlayerTrackRowTest {

    @Test
    void rowFollowsTheMap() {
        var a = new Player(1, new UUID(5, 1), "A", new ConcurrentEmbeddedChannel());
        var pose = new PlayerTrack.Pose(EntityView.of(a));
        var r = new SplittableRandom(4);
        Integer[] ids = ids(20, 100);
        for (int round = 0; round < 3000; round++) {
            if (r.nextInt(20) == 0) ids = ids(r.nextInt(1, 40), 100 + r.nextInt(3));   // 사람이 드나듦
            if (r.nextInt(10) == 0) change(a, r.nextInt(100, 145), pose);              // 틱 사이의 바뀜(플러그인·차원 이동)
            if (r.nextInt(200) == 0) a.untrackAll();
            PlayerTrack[] row = a.trackRow(ids);
            int version = a.trackedVersion();
            for (int i = 0; i < ids.length; i++) {
                assertSame(a.tracked().get(ids[i]), row[i]);
                if (r.nextInt(4) != 0) continue;
                if (r.nextInt(5) == 0) change(a, ids[r.nextInt(ids.length)], pose);     // 처리기가 다른 것도 바꾼다
                change(a, ids[i], pose);
                version = a.trackRowChanged(ids, i, version);
            }
            for (int i = 0; i < ids.length; i++) assertSame(a.tracked().get(ids[i]), row[i]);
        }
    }

    private static void change(Player a, Integer id, PlayerTrack.Pose pose) {
        if (!a.untrack(id)) a.track(id, new PlayerTrack(pose, 0, 0));
    }

    private static Integer[] ids(int n, int from) {
        Integer[] out = new Integer[n];
        for (int i = 0; i < n; i++) out[i] = from + i;
        return out;
    }
}
