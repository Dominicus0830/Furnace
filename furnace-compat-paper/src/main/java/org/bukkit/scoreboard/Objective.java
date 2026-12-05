package org.bukkit.scoreboard;

import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;

/**
 * Bukkit 점수판 목표(Paper 와 같은 공개 서명). Paper 의 {@code numberFormat()}·{@code numberFormat(NumberFormat)} 은 Paper 숫자 형식 API
 * ({@code io.papermc.paper.scoreboard.numbers}) 가 아직 손 클래스가 아니라 두지 않았다.
 */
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
}
