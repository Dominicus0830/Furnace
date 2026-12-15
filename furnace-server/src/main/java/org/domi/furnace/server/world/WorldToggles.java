// 월드마다 플러그인이 바꿀 수 있는 켬·끔 값(Paper Level.pvpMode, ServerChunkCache.spawnFriendlies·spawnEnemies).
// null 이면 서버 설정(server.properties)을 따른다. 어느 스레드에서 읽어도 된다(volatile).
package org.domi.furnace.server.world;

public final class WorldToggles {

    /** 월드 값이 없는 곳(테스트·도구)에서 쓰는 빈 값. */
    public static final WorldToggles NONE = new WorldToggles();

    private volatile Boolean pvp, spawnAnimals, spawnMonsters;

    public boolean pvp(boolean serverValue) { Boolean v = pvp; return v != null ? v : serverValue; }

    public void setPvp(boolean on) { pvp = on; }

    public boolean spawnAnimals(boolean serverValue) { Boolean v = spawnAnimals; return v != null ? v : serverValue; }

    public boolean spawnMonsters(boolean serverValue) { Boolean v = spawnMonsters; return v != null ? v : serverValue; }

    /** Paper ServerLevel.setSpawnSettings(monsters, animals). */
    public void spawnSettings(boolean monsters, boolean animals) { spawnMonsters = monsters; spawnAnimals = animals; }
}
