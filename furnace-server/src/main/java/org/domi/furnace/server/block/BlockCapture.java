// 뼛가루를 쓰는 동안의 블록 쓰기 기록 상자(Paper Level.captureTreeGeneration + capturedBlockStates).
// 기록 중인 레벨의 setBlock 은 월드에 쓰지 않고 칸마다 마지막 (상태, 플래그)만 남기며, 읽기는 계속 옛 월드를 본다.
// region 스레드 하나에서만 쓴다.
package org.domi.furnace.server.block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.world.LiveFeatures;

public final class BlockCapture {

    /** gate 가 돌려주면 "놓은 것으로 치되 월드에는 안 쓴다"(이미 상자가 가져갔다). */
    public static final List<long[]> TAKEN = new ArrayList<>();

    private final Map<Long, long[]> writes = new LinkedHashMap<>();
    /** 나무가 자랐으면 Bukkit TreeType 이름, 아니면 null(SaplingBlock.treeType). */
    public String treeType;

    /** Level.setBlock 의 captureTreeGeneration 분기: 못 부수는 칸이면 false. */
    public boolean record(BlockLevel level, Pos pos, int state, int flags) {
        if (!LiveFeatures.isDestroyable(level.getBlockState(pos))) return false;
        writes.put(pos.asLong(), new long[] {pos.x(), pos.y(), pos.z(), state, flags});
        return true;
    }

    /** 나무 feature 가 쓴 칸 목록({x,y,z,상태}): 나무는 플래그 19 로 놓인다. */
    public void recordTree(BlockLevel level, List<long[]> blocks) {
        for (long[] w : blocks) record(level, new Pos((int) w[0], (int) w[1], (int) w[2]), (int) w[3], 19);
    }

    public boolean isEmpty() { return writes.isEmpty(); }

    /** 이벤트에 보일 {x,y,z,상태} 목록(쓴 차례). */
    public List<long[]> snapshot() {
        var out = new ArrayList<long[]>(writes.size());
        for (long[] w : writes.values()) out.add(new long[] {w[0], w[1], w[2], w[3]});
        return out;
    }

    /** 칸 순서대로 월드에 쓴다(기록한 플래그, 처리기가 새로 넣은 칸은 3). */
    public void apply(BlockLevel level, List<long[]> chosen) {
        for (long[] w : chosen) {
            Pos p = new Pos((int) w[0], (int) w[1], (int) w[2]);
            long[] rec = writes.get(p.asLong());
            level.setBlock(p, (int) w[3], rec == null ? 3 : (int) rec[4]);
        }
    }
}
