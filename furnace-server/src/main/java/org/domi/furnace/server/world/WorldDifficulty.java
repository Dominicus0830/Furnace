// 월드 하나의 난이도(Paper: ServerLevel.serverLevelData 마다 따로 — 월드마다 level.dat 의 Difficulty·DifficultyLocked·hardcore).
//  주 오버월드·추가 월드는 자기 level.dat, 주 월드의 네더·엔드는 주 level.dat 의 차원 표(LevelData.dimensionDifficulty)에 둔다.
package org.domi.furnace.server.world;

import org.domi.furnace.server.world.storage.LevelData;

public final class WorldDifficulty {

    private final LevelData own;       // null = 주 월드의 다른 차원
    private final LevelData main;
    private final String dimension;

    private WorldDifficulty(LevelData own, LevelData main, String dimension) {
        this.own = own;
        this.main = main;
        this.dimension = dimension;
    }

    /** 자기 level.dat 을 가진 월드(주 오버월드·추가 월드). */
    public static WorldDifficulty own(LevelData ld) { return new WorldDifficulty(ld, ld, null); }

    /**
     * 주 월드의 다른 차원. 처음이면 주 월드 지금 난이도로 시작한다(Paper 가 world_nether level.dat 을 처음 만들 때 server.properties 값 —
     * 주 월드와 같은 값)·그 뒤로는 따로 바뀐다.
     */
    public static WorldDifficulty derived(LevelData main, String dimension) {
        main.dimensionDifficulty.putIfAbsent(dimension, main.difficulty);
        return new WorldDifficulty(null, main, dimension);
    }

    public Difficulty get() {
        if (own != null) return own.difficulty;
        Difficulty d = main.dimensionDifficulty.get(dimension);
        return d != null ? d : main.difficulty;
    }

    /** 값만 쓴다(하드코어·잠금 검사는 부르는 쪽 — ServerCore.setDifficulty). */
    public void set(Difficulty d) {
        if (own != null) own.difficulty = d;
        else main.dimensionDifficulty.put(dimension, d);
    }

    /** 이 월드 level.dat 의 DifficultyLocked. 다른 차원은 늘 거짓(Paper: world_nether level.dat 의 잠금은 아무도 바꾸지 않는다). */
    public boolean locked() { return own != null && own.difficultyLocked; }

    /** 잠금을 바꾼다. 다른 차원은 저장할 곳이 없어 거짓. */
    public boolean setLocked(boolean locked) {
        if (own == null) return false;
        own.difficultyLocked = locked;
        return true;
    }

    public boolean hardcore() {
        if (own != null) return own.hardcore;
        Boolean h = main.dimensionHardcore.get(dimension);
        return h != null ? h : main.hardcore;
    }

    /** Paper CraftWorld#setHardcore: 이 월드의 level.dat 설정만 바꾼다(난이도는 그대로). */
    public void setHardcore(boolean on) {
        if (own != null) own.hardcore = on;
        else main.dimensionHardcore.put(dimension, on);
    }
}
