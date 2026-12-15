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

    // 허공 피해(Paper CraftWorld voidDamage*): 기본값은 Paper 설정 기본값(켜짐·4.0·최소 높이 -64)과 같다.
    private volatile boolean voidEnabled = true;
    private volatile float voidAmount = 4.0F;
    private volatile double voidOffset = -64.0;

    public boolean voidEnabled() { return voidEnabled; }
    public void voidEnabled(boolean on) { voidEnabled = on; }
    public float voidAmount() { return voidAmount; }
    public void voidAmount(float amount) { voidAmount = amount; }
    public double voidOffset() { return voidOffset; }
    public void voidOffset(double offset) { voidOffset = offset; }

    /** 주기를 바꾸지 않았다는 표시(Paper 는 음수도 그대로 저장하므로 -1 을 못 쓴다). */
    public static final long UNSET = Long.MIN_VALUE;

    // 종류별 자연 스폰 주기(Paper Level.ticksPerSpawnCategory). UNSET = 바꾸지 않음(바닐라·Paper 기본: 동물 400틱마다, 나머지 매 틱).
    private final java.util.concurrent.atomic.AtomicLongArray intervals = newIntervals();

    private static java.util.concurrent.atomic.AtomicLongArray newIntervals() {
        var a = new java.util.concurrent.atomic.AtomicLongArray(org.domi.furnace.server.entity.spawn.MobCategory.values().length);
        for (int i = 0; i < a.length(); i++) a.set(i, UNSET);
        return a;
    }

    /** 바꾼 주기, 없으면 UNSET. */
    public long spawnInterval(org.domi.furnace.server.entity.spawn.MobCategory c) { return intervals.get(c.ordinal()); }

    /** 0 이면 그 종류는 자연 스폰하지 않는다. 음수도 Paper 처럼 그대로 쓴다(게임 시간 % 값 == 0). */
    public void spawnInterval(org.domi.furnace.server.entity.spawn.MobCategory c, long ticks) { intervals.set(c.ordinal(), ticks); }

    /** Paper ServerLevel.setSpawnSettings(monsters, animals). */
    public void spawnSettings(boolean monsters, boolean animals) { spawnMonsters = monsters; spawnAnimals = animals; }
}
