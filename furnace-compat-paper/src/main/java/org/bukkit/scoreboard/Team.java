package org.bukkit.scoreboard;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;

/**
 * Bukkit 팀(Paper 와 같은 공개 서명). Paper 처럼 Adventure {@code ForwardingAudience} 다 — 팀에 보내면 지금 접속한 팀원에게 간다.
 */
public interface Team extends net.kyori.adventure.audience.ForwardingAudience {

    String getName();

    Component displayName();

    void displayName(Component displayName);

    Component prefix();

    void prefix(Component prefix);

    Component suffix();

    void suffix(Component suffix);

    boolean hasColor();

    net.kyori.adventure.text.format.TextColor color();

    void color(net.kyori.adventure.text.format.NamedTextColor color);

    @Deprecated
    String getDisplayName();

    @Deprecated
    void setDisplayName(String displayName);

    @Deprecated
    String getPrefix();

    @Deprecated
    void setPrefix(String prefix);

    @Deprecated
    String getSuffix();

    @Deprecated
    void setSuffix(String suffix);

    @Deprecated
    ChatColor getColor();

    @Deprecated
    void setColor(ChatColor color);

    boolean allowFriendlyFire();

    void setAllowFriendlyFire(boolean enabled);

    boolean canSeeFriendlyInvisibles();

    void setCanSeeFriendlyInvisibles(boolean enabled);

    @Deprecated
    NameTagVisibility getNameTagVisibility();

    @Deprecated
    void setNameTagVisibility(NameTagVisibility visibility);

    @Deprecated
    Set<OfflinePlayer> getPlayers();

    Set<String> getEntries();

    int getSize();

    Scoreboard getScoreboard();

    @Deprecated
    void addPlayer(OfflinePlayer player);

    void addEntry(String entry);

    default void addEntities(Entity... entities) { addEntities(List.of(entities)); }

    void addEntities(Collection<Entity> entities);

    default void addEntries(String... entries) { addEntries(List.of(entries)); }

    void addEntries(Collection<String> entries);

    @Deprecated
    boolean removePlayer(OfflinePlayer player);

    boolean removeEntry(String entry);

    default boolean removeEntities(Entity... entities) { return removeEntities(List.of(entities)); }

    boolean removeEntities(Collection<Entity> entities);

    default boolean removeEntries(String... entries) { return removeEntries(List.of(entries)); }

    boolean removeEntries(Collection<String> entries);

    void unregister();

    @Deprecated
    boolean hasPlayer(OfflinePlayer player);

    boolean hasEntry(String entry);

    OptionStatus getOption(Option option);

    void setOption(Option option, OptionStatus status);

    void addEntity(Entity entity);

    boolean removeEntity(Entity entity);

    boolean hasEntity(Entity entity);

    enum Option {
        NAME_TAG_VISIBILITY,
        DEATH_MESSAGE_VISIBILITY,
        COLLISION_RULE
    }

    enum OptionStatus {
        ALWAYS,
        NEVER,
        FOR_OTHER_TEAMS,
        FOR_OWN_TEAM
    }
}
