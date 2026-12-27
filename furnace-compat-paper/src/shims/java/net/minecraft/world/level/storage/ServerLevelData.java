package net.minecraft.world.level.storage;

import java.util.UUID;
import net.minecraft.world.level.GameType;

/**
 * 바닐라 서버 레벨 데이터(Mojang 이름 shim, {@link PrimaryLevelData} 가 구현). 충돌 보고서 칸은 shim 이
 * 그 형식을 갖지 않아 두지 않았다.
 */
interface ServerLevelData {

    String getLevelName();

    void setThundering(boolean thundering);

    int getRainTime();

    void setRainTime(int time);

    void setThunderTime(int time);

    int getThunderTime();

    int getClearWeatherTime();

    void setClearWeatherTime(int time);

    int getWanderingTraderSpawnDelay();

    void setWanderingTraderSpawnDelay(int delay);

    int getWanderingTraderSpawnChance();

    void setWanderingTraderSpawnChance(int chance);

    UUID getWanderingTraderId();

    void setWanderingTraderId(UUID id);

    GameType getGameType();

    void setGameType(GameType type);

    boolean isInitialized();

    void setInitialized(boolean initialized);

    boolean getAllowCommands();

    void setGameTime(long time);

    void setDayTime(long time);

    net.minecraft.world.level.border.WorldBorder.Settings getWorldBorder();

    void setWorldBorder(net.minecraft.world.level.border.WorldBorder.Settings settings);

    net.minecraft.world.level.timers.TimerQueue<net.minecraft.server.MinecraftServer> getScheduledEvents();
}
