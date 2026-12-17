package org.bukkit.boss;

/** Paper 1.21.1 DragonBattle: 엔드 드래곤 전투. */
public interface DragonBattle {

    org.bukkit.entity.EnderDragon getEnderDragon();

    BossBar getBossBar();

    org.bukkit.Location getEndPortalLocation();

    boolean generateEndPortal(boolean withPortals);

    boolean hasBeenPreviouslyKilled();

    void setPreviouslyKilled(boolean previouslyKilled);

    void initiateRespawn();

    boolean initiateRespawn(java.util.Collection<org.bukkit.entity.EnderCrystal> enderCrystals);

    RespawnPhase getRespawnPhase();

    boolean setRespawnPhase(RespawnPhase phase);

    void resetCrystals();

    int getGatewayCount();

    boolean spawnNewGateway();

    void spawnNewGateway(io.papermc.paper.math.Position position);

    java.util.List<org.bukkit.entity.EnderCrystal> getRespawnCrystals();

    java.util.List<org.bukkit.entity.EnderCrystal> getHealingCrystals();

    enum RespawnPhase { START, PREPARING_TO_SUMMON_PILLARS, SUMMONING_PILLARS, SUMMONING_DRAGON, END, NONE }
}
