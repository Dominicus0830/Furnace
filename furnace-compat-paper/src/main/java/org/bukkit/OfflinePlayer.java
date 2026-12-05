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
     * 값 복사본이다. (Paper 구현은 {@code com.destroystokyo.paper.profile.PlayerProfile} 을 준다.)
     */
    org.bukkit.profile.PlayerProfile getPlayerProfile();

    /**
     * 이 플레이어의 영속 데이터 읽기 전용 보기(Paper 와 같다). 접속 중이면 지금 값, 아니면 읽을 때마다 디스크의 저장 데이터(없으면 빈 데이터)를
     * 읽는다 — **읽기 호출이 블로킹 IO** 다(Paper 도 같다). 서버 스레드에서 부르면 틱이 그만큼 멈춘다.
     */
    @Override
    io.papermc.paper.persistence.PersistentDataContainerView getPersistentDataContainer();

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
}
