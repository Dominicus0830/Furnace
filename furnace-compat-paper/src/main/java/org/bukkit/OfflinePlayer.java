package org.bukkit;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.permissions.ServerOperator;

/**
 * 접속 중이 아닐 수도 있는 플레이어. ConfigurationSerializable 이라 설정에 넣을 수 있다 — 별칭 {@code Player}, 키 {@code UUID}
 * (접속 중인 {@link Player} 는 {@code name} 키로 저장되고 같은 별칭으로 되읽힌다. Paper 와 같다, A15-01).
 */
public interface OfflinePlayer extends ServerOperator, org.bukkit.entity.AnimalTamer, org.bukkit.configuration.serialization.ConfigurationSerializable, io.papermc.paper.persistence.PersistentDataViewHolder {

    boolean isOnline();

    String getName();

    UUID getUniqueId();

    /** 접속 중이면 Player, 아니면 null. */
    Player getPlayer();

    /**
     * 이 플레이어의 프로필(UUID·이름·속성). 접속 중이면 접속 때 받은 속성(스킨)이 들어 있고, 아니면 서버가 아는 이름과 UUID 만 든다.
     * 값 복사본이다.
     */
    com.destroystokyo.paper.profile.PlayerProfile getPlayerProfile();

    /**
     * 이 플레이어의 영속 데이터 읽기 전용 보기(Paper 와 같다). 접속 중이면 지금 값, 아니면 읽을 때마다 디스크의 저장 데이터(없으면 빈 데이터)를
     * 읽는다 — **읽기 호출이 블로킹 IO** 다(Paper 도 같다). 서버 스레드에서 부르면 틱이 그만큼 멈춘다.
     */
    @Override
    io.papermc.paper.persistence.PersistentDataContainerView getPersistentDataContainer();

    // ---- 접속 기록(밀리초, Paper 와 같다 — 접속 중이면 지금 값, 아니면 저장 파일의 "bukkit"·"Paper" 묶음, 없으면 파일을 고친 때, 파일이 없으면 0)

    /** 접속 중인 플레이어 객체면 지금 연결이 살아 있는가. 그 밖의 OfflinePlayer 는 늘 false(Paper 와 같다). */
    boolean isConnected();

    /** 저장 데이터가 있는가(Player 는 들어올 때 있었는가). */
    boolean hasPlayedBefore();

    long getFirstPlayed();

    @Deprecated
    long getLastPlayed();

    long getLastLogin();

    long getLastSeen();

    /** 옛 이름 — {@link #getRespawnLocation()} 와 같다. */
    @Deprecated
    Location getBedSpawnLocation();

    /** 저장 파일의 리스폰 지점(블록이 있는지는 보지 않는다). 없으면 null. 접속 중인 플레이어는 지금 되살아날 자리. */
    Location getRespawnLocation();

    // ---- 통계(Paper OfflinePlayer — 접속 중이면 지금 통계, 아니면 저장 파일을 읽고 쓴다)

    void incrementStatistic(org.bukkit.Statistic statistic);

    void decrementStatistic(org.bukkit.Statistic statistic);

    void incrementStatistic(org.bukkit.Statistic statistic, int amount);

    void decrementStatistic(org.bukkit.Statistic statistic, int amount);

    void setStatistic(org.bukkit.Statistic statistic, int newValue);

    int getStatistic(org.bukkit.Statistic statistic);

    void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material);

    void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material);

    int getStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material);

    void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int amount);

    void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int amount);

    void setStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int newValue);

    void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType);

    void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType);

    int getStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType);

    void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int amount);

    void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int amount);

    void setStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int newValue);

    // ---- 밴·화이트리스트·마지막 위치(Paper OfflinePlayer)

    /** 프로필 밴 목록에 올라 있는가. */
    boolean isBanned();

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(String reason) { return banPlayer(reason, null, null); }

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(String reason, String source) { return banPlayer(reason, null, source); }

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(String reason, java.util.Date expires) { return banPlayer(reason, expires, null); }

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(String reason, java.util.Date expires, String source) { return banPlayer(reason, expires, source, true); }

    /** 이름 밴 목록에 올리고, 접속 중이면 내보낸다. */
    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(String reason, java.util.Date expires, String source, boolean kickIfOnline) {
        BanEntry banEntry = Bukkit.getServer().getBanList(BanList.Type.NAME).addBan(getName(), reason, expires, source);
        if (kickIfOnline && isOnline()) {
            getPlayer().kickPlayer(reason);
        }
        return banEntry;
    }

    /** 프로필 밴 목록에 올린다. 접속 중인 사람은 내보내지 않는다. */
    <E extends BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.util.Date expires, String source);

    <E extends BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Instant expires, String source);

    <E extends BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Duration duration, String source);

    boolean isWhitelisted();

    void setWhitelisted(boolean value);

    /** 저장 파일에 적힌 마지막 죽은 자리. 없으면 null. */
    Location getLastDeathLocation();

    /** 저장 파일에 적힌 마지막 위치(접속 중인 플레이어 객체는 지금 위치). 알 수 없으면 null. */
    Location getLocation();
}
