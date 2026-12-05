package org.bukkit.scoreboard;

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

    boolean willAutoUpdateDisplay();

    void setAutoUpdateDisplay(boolean autoUpdateDisplay);

    /** 이 목표 점수의 숫자 모양(없으면 null — 기본 숫자). */
    io.papermc.paper.scoreboard.numbers.NumberFormat numberFormat();

    /** null 이면 기본 숫자. */
    void numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat format);
}
