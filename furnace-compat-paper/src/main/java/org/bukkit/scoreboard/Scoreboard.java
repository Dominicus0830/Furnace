package org.bukkit.scoreboard;

import java.util.Set;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;

/** Bukkit 점수판(Paper 와 같은 공개 서명). */
public interface Scoreboard {

    /** @deprecated Paper 와 같이 표시 이름을 받는 판을 쓴다. */
    @Deprecated
    Objective registerNewObjective(String name, String criteria);

    @Deprecated
    Objective registerNewObjective(String name, String criteria, String displayName);

    @Deprecated
    Objective registerNewObjective(String name, String criteria, String displayName, RenderType renderType);

    @Deprecated
    Objective registerNewObjective(String name, String criteria, Component displayName);

    @Deprecated
    Objective registerNewObjective(String name, String criteria, Component displayName, RenderType renderType);

    @Deprecated
    Objective registerNewObjective(String name, Criteria criteria, String displayName);

    @Deprecated
    Objective registerNewObjective(String name, Criteria criteria, String displayName, RenderType renderType);

    Objective registerNewObjective(String name, Criteria criteria, Component displayName);

    Objective registerNewObjective(String name, Criteria criteria, Component displayName, RenderType renderType);

    Objective getObjective(String name);

    @Deprecated
    Set<Objective> getObjectivesByCriteria(String criteria);

    Set<Objective> getObjectivesByCriteria(Criteria criteria);

    Set<Objective> getObjectives();

    Objective getObjective(DisplaySlot slot);

    @Deprecated
    Set<Score> getScores(OfflinePlayer player);

    Set<Score> getScores(String entry);

    @Deprecated
    void resetScores(OfflinePlayer player);

    void resetScores(String entry);

    @Deprecated
    Team getPlayerTeam(OfflinePlayer player);

    Team getEntryTeam(String entry);

    Team getTeam(String teamName);

    Set<Team> getTeams();

    Team registerNewTeam(String name);

    @Deprecated
    Set<OfflinePlayer> getPlayers();

    Set<String> getEntries();

    void clearSlot(DisplaySlot slot);

    Set<Score> getScoresFor(Entity entity);

    void resetScoresFor(Entity entity);

    Team getEntityTeam(Entity entity);
}
