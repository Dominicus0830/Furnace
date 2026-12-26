package org.bukkit.scoreboard;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;

/** Bukkit 점수판 목표(Paper 와 같은 공개 서명). */
public interface Objective {

    String getName();

    Component displayName();

    void displayName(Component displayName);

    @Deprecated
    String getDisplayName();

    @Deprecated
    void setDisplayName(String displayName);

    @Deprecated
    String getCriteria();

    Criteria getTrackedCriteria();

    boolean isModifiable();

    Scoreboard getScoreboard();

    void unregister();

    void setDisplaySlot(DisplaySlot slot);

    DisplaySlot getDisplaySlot();

    void setRenderType(RenderType renderType);

    RenderType getRenderType();

    @Deprecated
    Score getScore(OfflinePlayer player);

    Score getScore(String entry);

    Score getScoreFor(Entity entity);








}
