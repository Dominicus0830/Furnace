package org.bukkit.block;

import java.util.Collection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.spawner.TrialSpawnerConfiguration;

/** Paper 1.21.1 TrialSpawner: 시련 생성기 블록 상태. */
public interface TrialSpawner extends TileState {

    int getCooldownLength();

    void setCooldownLength(int ticks);

    int getRequiredPlayerRange();

    void setRequiredPlayerRange(int range);

    Collection<Player> getTrackedPlayers();

    boolean isTrackingPlayer(Player player);

    void startTrackingPlayer(Player player);

    void stopTrackingPlayer(Player player);

    Collection<Entity> getTrackedEntities();

    boolean isTrackingEntity(Entity entity);

    void startTrackingEntity(Entity entity);

    void stopTrackingEntity(Entity entity);

    boolean isOminous();

    void setOminous(boolean ominous);

    TrialSpawnerConfiguration getNormalConfiguration();

    TrialSpawnerConfiguration getOminousConfiguration();

    long getCooldownEnd();

    void setCooldownEnd(long ticks);

    long getNextSpawnAttempt();

    void setNextSpawnAttempt(long ticks);
}
