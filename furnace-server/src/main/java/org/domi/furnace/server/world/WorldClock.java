// 전역 틱으로 진행하는 시간·날씨(바닐라 ServerLevel.tickTime·advanceWeatherCycle). 패킷은 sink 로 내보낸다.
// 추가 월드는 월드마다 하나(Paper: 월드마다 level.dat). 주 월드의 네더·엔드는 바닐라처럼 오버월드 것을 함께 쓰다가 플러그인이 바꾸면 갈라진다.
package org.domi.furnace.server.world;

import java.util.Random;
import java.util.function.Consumer;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.GameEvent;
import org.domi.furnace.server.net.protocol.play.SetTime;

public final class WorldClock {

    // 바닐라 ServerLevel 의 날씨 구간(UniformInt, 양 끝 포함)
    public static final int[] RAIN_DELAY = {12000, 180000};
    public static final int[] RAIN_DURATION = {12000, 24000};
    public static final int[] THUNDER_DELAY = {12000, 180000};
    public static final int[] THUNDER_DURATION = {3600, 15600};

    private final Random random = new Random();
    private volatile long gameTime;
    private volatile long dayTime;
    private int clearWeatherTime, rainTime, thunderTime;
    private boolean raining, thundering;
    private float rainLevel, oRainLevel, thunderLevel, oThunderLevel;
    private long tickCount;

    /** 날씨·시각 바뀜을 플러그인에 묻는 걸이(Paper PrimaryLevelData.setRaining/setThundering 이벤트, TimeSkipEvent). 없으면 모두 허락. */
    public interface Hooks {
        /** 비가 바뀌기 직전. false 면 취소(값을 바꾸지 않는다). */
        default boolean rain(String dimension, boolean to, int cause) { return true; }

        /** 천둥이 바뀌기 직전. false 면 취소. */
        default boolean thunder(String dimension, boolean to, int cause) { return true; }

        /** 시각이 건너뛰기 직전. 취소면 empty, 아니면 (플러그인이 바꿀 수 있는) 건너뛸 양. */
        default java.util.OptionalLong timeSkip(String dimension, int reason, long amount) { return java.util.OptionalLong.of(amount); }
    }

    /** WeatherChangeEvent·ThunderChangeEvent 원인(API 열거형과 같은 차례). */
    public static final int CAUSE_COMMAND = 0, CAUSE_NATURAL = 1, CAUSE_SLEEP = 2, CAUSE_PLUGIN = 3;

    /** TimeSkipEvent 원인(API 열거형과 같은 차례). */
    public static final int SKIP_COMMAND = 0, SKIP_CUSTOM = 1, SKIP_NIGHT_SKIP = 2;

    /** 이 시계의 주인 월드(이벤트에 적힌다). */
    private final String dimension;
    private volatile Hooks hooks = new Hooks() { };

    public WorldClock() { this("minecraft:overworld"); }

    public WorldClock(String dimension) { this.dimension = dimension; }

    /** 저장된 시간·날씨로 시작하는 그 월드의 시계. */
    public static WorldClock of(String dimension, org.domi.furnace.server.world.storage.LevelData d) {
        WorldClock c = new WorldClock(dimension);
        c.restore(d.gameTime, d.dayTime, d.clearWeatherTime, d.rainTime, d.thunderTime, d.raining, d.thundering);
        return c;
    }

    /** 지금 시간·날씨를 level.dat 칸으로 옮긴다. */
    public synchronized void saveTo(org.domi.furnace.server.world.storage.LevelData d) {
        d.gameTime = gameTime;
        d.dayTime = dayTime;
        d.clearWeatherTime = clearWeatherTime;
        d.rainTime = rainTime;
        d.thunderTime = thunderTime;
        d.raining = raining;
        d.thundering = thundering;
    }

    /** 지금 시각에서 갈라져 나온 시계(날씨는 맑음 — 하늘빛 없는 차원의 level.dat 은 Paper 에서도 날씨가 흐르지 않아 늘 맑다). */
    public synchronized WorldClock split(String dimension) {
        WorldClock c = new WorldClock(dimension);
        c.restore(gameTime, dayTime, 0, 0, 0, false, false);
        c.tickCount = tickCount;
        c.hooks = hooks;
        return c;
    }

    public void hooks(Hooks h) { hooks = h == null ? new Hooks() { } : h; }

    /** PrimaryLevelData.setRaining(value, cause): 같으면 그대로, 이벤트가 취소하면 바꾸지 않는다. */
    private void changeRaining(String dim, boolean v, int cause) {
        if (raining == v) return;
        if (!hooks.rain(dim, v, cause)) return;
        raining = v;
    }

    private void changeThundering(String dim, boolean v, int cause) {
        if (thundering == v) return;
        if (!hooks.thunder(dim, v, cause)) return;
        thundering = v;
    }

    /** 시각 건너뛰기 이벤트를 부르고 실제로 건너뛸 양을 돌려준다(취소면 empty). */
    public java.util.OptionalLong timeSkip(String dim, int reason, long amount) { return hooks.timeSkip(dim, reason, amount); }

    public static int sample(Random r, int[] range) { return range[0] + r.nextInt(range[1] - range[0] + 1); }

    public long gameTime() { return gameTime; }

    public long dayTime() { return dayTime; }

    public synchronized void setDayTime(long t) { dayTime = t; }

    /** 바닐라 forceTimeSynchronization(/time set·add): 20틱을 기다리지 않고 다음 시간 진행에서 바로 알린다. */
    public synchronized void requestSync() { syncRequested = true; }

    private boolean syncRequested;

    public synchronized void restore(long gameTime, long dayTime, int clearWeatherTime, int rainTime, int thunderTime,
                                     boolean raining, boolean thundering) {
        this.gameTime = gameTime;
        this.dayTime = dayTime;
        this.clearWeatherTime = clearWeatherTime;
        this.rainTime = rainTime;
        this.thunderTime = thunderTime;
        this.raining = raining;
        this.thundering = thundering;
        // 바닐라 ServerLevel 생성자: 저장된 상태가 비/뇌우면 레벨을 1 로 시작한다.
        this.rainLevel = this.oRainLevel = raining ? 1f : 0f;
        this.thunderLevel = this.oThunderLevel = thundering ? 1f : 0f;
    }

    public synchronized int clearWeatherTime() { return clearWeatherTime; }

    public synchronized int rainTime() { return rainTime; }

    public synchronized int thunderTime() { return thunderTime; }

    public synchronized boolean rainingFlag() { return raining; }

    public synchronized boolean thunderingFlag() { return thundering; }

    public synchronized float rainLevel() { return rainLevel; }

    public synchronized float thunderLevel() { return thunderLevel; }

    /** Level.setRainLevel·setThunderLevel: 0~1 로 자르고 지난 틱 값도 같이 바꾼다. 음수면 그대로 둔다. */
    public synchronized void setStrength(float rain, float thunder) {
        if (rain >= 0f) rainLevel = oRainLevel = Math.min(rain, 1f);
        if (thunder >= 0f) thunderLevel = oThunderLevel = Math.min(thunder, 1f);
    }

    /** 지난 틱의 비 세기(바닐라 oRainLevel). */
    public synchronized float previousRainLevel() { return oRainLevel; }

    public synchronized float previousThunderLevel() { return oThunderLevel; }

    /** Level.getRainLevel(delta) = Mth.lerp(delta, oRainLevel, rainLevel). */
    public synchronized float rainLevel(float delta) { return org.domi.furnace.server.entity.ai.control.Mth.lerp(delta, oRainLevel, rainLevel); }

    /** Level.getThunderLevel(delta) = lerp(delta, oThunderLevel, thunderLevel) × getRainLevel(delta). */
    public synchronized float thunderLevel(float delta) {
        return org.domi.furnace.server.entity.ai.control.Mth.lerp(delta, oThunderLevel, thunderLevel) * org.domi.furnace.server.entity.ai.control.Mth.lerp(delta, oRainLevel, rainLevel);
    }

    /** Level.getRainLevel(1.0F) = Mth.lerp(1, oRainLevel, rainLevel)(실수 오차까지 바닐라 식 그대로). */
    public synchronized float rainLevelLerp() { return org.domi.furnace.server.entity.ai.control.Mth.lerp(1.0F, oRainLevel, rainLevel); }

    /** Level.getThunderLevel(1.0F) = lerp(1, oThunderLevel, thunderLevel) × getRainLevel(1.0F). */
    public synchronized float thunderLevelLerp() { return org.domi.furnace.server.entity.ai.control.Mth.lerp(1.0F, oThunderLevel, thunderLevel) * rainLevelLerp(); }

    /** Level.isRaining: getRainLevel(1.0F) > 0.2(double 비교). */
    public synchronized boolean isRaining() { return (double) rainLevelLerp() > 0.2; }

    /** Level.isThundering 의 날씨 부분: getThunderLevel(1.0F) > 0.9(double 비교). 하늘빛·천장 조건은 부르는 쪽이 건다. */
    public synchronized boolean isThundering() { return (double) thunderLevelLerp() > 0.9; }

    /** /weather (바닐라 setWeatherParameters). */
    public synchronized void setWeatherParameters(int clearTime, int weatherTime, boolean raining, boolean thundering) {
        setWeatherParameters(dimension, clearTime, weatherTime, raining, thundering);
    }

    /** Paper ServerLevel.setWeatherParameters: 시간 셋을 먼저 정하고 비·천둥은 COMMAND 이벤트를 거친다. */
    public synchronized void setWeatherParameters(String dim, int clearTime, int weatherTime, boolean raining, boolean thundering) {
        this.clearWeatherTime = clearTime;
        this.rainTime = weatherTime;
        this.thunderTime = weatherTime;
        changeRaining(dim, raining, CAUSE_COMMAND);
        changeThundering(dim, thundering, CAUSE_COMMAND);
    }

    /** 칸 하나씩 바꾸기(플러그인 API — Paper CraftWorld 의 setStorm·setWeatherDuration 등). null 인 칸은 그대로. */
    public synchronized void setWeather(Boolean raining, Boolean thundering, Integer rainTime, Integer thunderTime, Integer clearWeatherTime) {
        setWeather(dimension, raining, thundering, rainTime, thunderTime, clearWeatherTime);
    }

    /** 비·천둥은 PLUGIN 이벤트를 거친다(CraftWorld#setStorm·setThundering). 시간 칸은 이벤트 없이 바로. */
    public synchronized void setWeather(String dim, Boolean raining, Boolean thundering, Integer rainTime, Integer thunderTime, Integer clearWeatherTime) {
        if (raining != null) changeRaining(dim, raining, CAUSE_PLUGIN);
        if (thundering != null) changeThundering(dim, thundering, CAUSE_PLUGIN);
        if (rainTime != null) this.rainTime = rainTime;
        if (thunderTime != null) this.thunderTime = thunderTime;
        if (clearWeatherTime != null) this.clearWeatherTime = clearWeatherTime;
    }

    /** 비·천둥만 바꾼다(null 이면 그대로). cause 는 날씨 이벤트에 실을 까닭(Paper PrimaryLevelData.setRaining(값, 까닭)). */
    public synchronized void changeWeather(String dim, Boolean raining, Boolean thundering, int cause) {
        if (raining != null) changeRaining(dim, raining, cause);
        if (thundering != null) changeThundering(dim, thundering, cause);
    }

    public Random random() { return random; }

    /** 한 틱. broadcast 는 모든 플레이어에게 보낼 패킷 수신자. */
    public synchronized void tick(GameRules rules, Consumer<Packet> broadcast) { tick(rules, broadcast, broadcast); }

    /**
     * 차원별: 비·천둥 세기 변화는 하늘빛 있는 차원(오버월드)의 플레이어에게만(바닐라 broadcastAll(packet, dimension)),
     * 비 시작/끝과 그 뒤 세기 두 개는 모든 플레이어에게(바닐라 broadcastAll).
     */
    public synchronized void tick(GameRules rules, Consumer<Packet> broadcast, Consumer<Packet> skyBroadcast) {
        tickWeather(rules, broadcast, skyBroadcast);
        tickTime(rules, broadcast);
    }

    /** ServerLevel.tick 의 날씨 단계(advanceWeatherCycle). 밤 건너뛰기 판정은 이 뒤, 시간 진행 전에 온다. */
    public synchronized void tickWeather(GameRules rules, Consumer<Packet> broadcast, Consumer<Packet> skyBroadcast) {
        advanceWeatherCycle(rules, broadcast, skyBroadcast);
    }

    /** ServerLevel.tickTime + MinecraftServer 의 20틱마다 시간 동기화. */
    public synchronized void tickTime(GameRules rules, Consumer<Packet> broadcast) {
        advanceGameTime();
        advanceDayTime(rules, broadcast);
    }

    /**
     * tickTime 의 앞 절반: gameTime+1 만. 사이에 예약 함수(바닐라 timerQueue.tick)를 끼우려고 나눴다 — 그 함수는 clock 락 밖에서
     * 돌아야 다른 스레드의 getter 를 막지 않는다. 부르는 쪽이 곧바로 advanceDayTime 을 이어 불러야 한다.
     */
    public synchronized long advanceGameTime() { return ++gameTime; }

    /** tickTime 의 뒤 절반: dayTime 증가(doDaylightCycle)와 20틱마다 시간 동기화. */
    public synchronized void advanceDayTime(GameRules rules, Consumer<Packet> broadcast) {
        if (rules.getBoolean("doDaylightCycle")) dayTime++;
        if (++tickCount % 20 == 0 || syncRequested) {
            syncRequested = false;
            broadcast.accept(timePacket(rules));
        }
    }

    /** 밤을 건너뛴 시각: (dayTime + 24000) 에서 24000 의 나머지를 뺀다(다음 날 0). */
    public static long nextMorning(long dayTime) {
        long t = dayTime + 24000L;
        return t - t % 24000L;
    }

    /**
     * ServerLevel.tick 의 밤 건너뛰기(충분히 잤을 때): doDaylightCycle 이면 TimeSkipEvent(NIGHT_SKIP)를 거쳐 다음 날 아침으로,
     * 취소되지 않았으면 깨우기(wakeUpAllPlayers는 부르는 쪽이 한다), doWeatherCycle 이고 비가 오면 resetWeatherCycle.
     */
    public synchronized void skipNight(GameRules rules, Runnable wakeUpAllPlayers) {
        boolean cancelled = false;
        if (rules.getBoolean("doDaylightCycle")) {
            var amount = hooks.timeSkip(dimension, SKIP_NIGHT_SKIP, nextMorning(dayTime) - dayTime);
            if (amount.isPresent()) dayTime += amount.getAsLong();
            else cancelled = true;
        }
        if (!cancelled) wakeUpAllPlayers.run();
        if (rules.getBoolean("doWeatherCycle") && isRaining()) resetWeatherCycle();
    }

    /** ServerLevel.resetWeatherCycle: SLEEP 이벤트를 거치고, 값이 꺼진 쪽만 시간을 0 으로. */
    public synchronized void resetWeatherCycle() {
        changeRaining(dimension, false, CAUSE_SLEEP);
        if (!raining) rainTime = 0;
        changeThundering(dimension, false, CAUSE_SLEEP);
        if (!thundering) thunderTime = 0;
    }

    public synchronized SetTime timePacket(GameRules rules) {
        return new SetTime(gameTime, dayTime, rules.getBoolean("doDaylightCycle"));
    }

    private void advanceWeatherCycle(GameRules rules, Consumer<Packet> broadcast, Consumer<Packet> skyBroadcast) {
        boolean wasRaining = isRaining();
        if (rules.getBoolean("doWeatherCycle")) {
            int i = clearWeatherTime, j = thunderTime, k = rainTime;
            boolean th = thundering, ra = raining;
            if (i > 0) {
                --i;
                j = th ? 0 : 1;
                k = ra ? 0 : 1;
                th = false;
                ra = false;
            } else {
                if (j > 0) {
                    --j;
                    if (j == 0) th = !th;
                } else if (th) {
                    j = sample(random, THUNDER_DURATION);
                } else {
                    j = sample(random, THUNDER_DELAY);
                }
                if (k > 0) {
                    --k;
                    if (k == 0) ra = !ra;
                } else if (ra) {
                    k = sample(random, RAIN_DURATION);
                } else {
                    k = sample(random, RAIN_DELAY);
                }
            }
            thunderTime = j;
            rainTime = k;
            clearWeatherTime = i;
            changeThundering(dimension, th, CAUSE_NATURAL);
            changeRaining(dimension, ra, CAUSE_NATURAL);
        }
        oThunderLevel = thunderLevel;
        thunderLevel = Math.clamp(thunderLevel + (thundering ? 0.01f : -0.01f), 0f, 1f);
        oRainLevel = rainLevel;
        rainLevel = Math.clamp(rainLevel + (raining ? 0.01f : -0.01f), 0f, 1f);
        if (oRainLevel != rainLevel) skyBroadcast.accept(new GameEvent(GameEvent.RAIN_LEVEL_CHANGE, rainLevel));
        if (oThunderLevel != thunderLevel) skyBroadcast.accept(new GameEvent(GameEvent.THUNDER_LEVEL_CHANGE, thunderLevel));
        if (wasRaining != isRaining()) {
            broadcast.accept(new GameEvent(wasRaining ? GameEvent.STOP_RAINING : GameEvent.START_RAINING, 0f));
            broadcast.accept(new GameEvent(GameEvent.RAIN_LEVEL_CHANGE, rainLevel));
            broadcast.accept(new GameEvent(GameEvent.THUNDER_LEVEL_CHANGE, thunderLevel));
        }
    }
}
