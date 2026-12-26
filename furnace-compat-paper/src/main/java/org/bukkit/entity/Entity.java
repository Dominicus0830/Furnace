package org.bukkit.entity;

import java.util.Set; // api-copy:import
import io.papermc.paper.entity.LookAnchor; // api-copy:import
import org.bukkit.Chunk; // api-copy:import
import org.bukkit.EntityEffect; // api-copy:import
import org.bukkit.Nameable; // api-copy:import
import org.bukkit.Server; // api-copy:import
import org.bukkit.Sound; // api-copy:import
import org.bukkit.block.BlockFace; // api-copy:import
import org.bukkit.block.PistonMoveReaction; // api-copy:import
import org.bukkit.event.entity.CreatureSpawnEvent; // api-copy:import
import org.bukkit.event.entity.EntityDamageEvent; // api-copy:import
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause; // api-copy:import
import org.bukkit.material.Directional; // api-copy:import
import org.bukkit.util.BoundingBox; // api-copy:import
import org.bukkit.util.Vector; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.Contract; // api-copy:import
import org.jetbrains.annotations.NotNull; // api-copy:import
import org.jetbrains.annotations.Nullable; // api-copy:import
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Location;
import org.bukkit.World;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.metadata.Metadatable;
import org.bukkit.persistence.PersistentDataHolder;

/**
 * 엔티티. 위치는 이벤트가 만든 시점의 값일 수 있다(Furnace 엔티티 핸들 규칙). 이름·플래그·탑승은 엔티티를 가진 region 스레드에서
 * 지금 값을 읽고 쓴다 — 다른 스레드에서는 읽기가 ThreadOwnershipException, 쓰기는 소유 스레드로 예약된다.
 */
public interface Entity extends Metadatable, CommandSender, PersistentDataHolder, org.bukkit.Nameable,
        net.kyori.adventure.text.event.HoverEventSource<net.kyori.adventure.text.event.HoverEvent.ShowEntity>, net.kyori.adventure.sound.Sound.Emitter {

    /** Paper: 이 엔티티를 가리키는 마우스 올림 글(종류 키·UUID·붙인 이름). */
    @Override
    default net.kyori.adventure.text.event.HoverEvent<net.kyori.adventure.text.event.HoverEvent.ShowEntity> asHoverEvent(
            java.util.function.UnaryOperator<net.kyori.adventure.text.event.HoverEvent.ShowEntity> op) {
        return net.kyori.adventure.text.event.HoverEvent.showEntity(op.apply(net.kyori.adventure.text.event.HoverEvent.ShowEntity.showEntity(
                net.kyori.adventure.key.Key.key(getType().getKey().toString()), getUniqueId(), customName())));
    }

    UUID getUniqueId();

    /** Paper: 이 종류의 자연 스폰 분류. */
    @org.jetbrains.annotations.NotNull
    SpawnCategory getSpawnCategory();

    /**
     * Paper: 이 엔티티를 지금 클라이언트에 보내고 있는(추적하는) 플레이어들. 비어 있을 수 있다.
     */
    @org.jetbrains.annotations.NotNull
    java.util.Set<Player> getTrackedBy();

    /** Paper: 추적 범위 안의 플레이어들. */
    @Deprecated
    @org.jetbrains.annotations.NotNull
    java.util.Set<Player> getTrackedPlayers();

    /** Paper: 점수판에서 이 엔티티를 가리키는 이름(플레이어는 이름, 나머지는 UUID 글). */
    @org.jetbrains.annotations.NotNull
    String getScoreboardEntryName();

    /** 네트워크 엔티티 id(Paper 와 같다 — 패킷이 이 엔티티를 가리키는 번호). */
    int getEntityId();

    /** Paper(Folia) 엔티티 스케줄러: 엔티티를 따라다니는 region 스레드에서 돈다. */
    io.papermc.paper.threadedregions.scheduler.EntityScheduler getScheduler();

    Location getLocation();

    /** 엔티티의 속도(서버가 아는 deltaMovement, 사본). 플레이어는 서버 물리 그림자의 속도다(Paper 와 같다). */
    org.bukkit.util.Vector getVelocity();

    /** 속도를 정하고 다음 추적 때 클라이언트에 알린다(Paper CraftEntity#setVelocity: deltaMovement + hurtMarked). 플레이어는 PlayerVelocityEvent 를 거친다. */
    void setVelocity(org.bukkit.util.Vector velocity);

    /** 위치를 loc 에 채워 돌려준다(Paper 와 같다 — loc 이 null 이면 null). 월드·x·y·z·yaw·pitch 를 덮어쓴다. */
    default Location getLocation(Location loc) {
        if (loc == null) return null;
        Location l = getLocation();
        loc.setWorld(l.getWorld());
        loc.setX(l.getX());
        loc.setY(l.getY());
        loc.setZ(l.getZ());
        loc.setYaw(l.getYaw());
        loc.setPitch(l.getPitch());
        return loc;
    }

    World getWorld();

    boolean isValid();

    /** Paper: 월드에 붙어 있는지(죽는 중이어도 지워지기 전까지 true). */
    default boolean isInWorld() { return isValid(); }

    boolean isDead();

    /** 웅크리기 키를 누르고 있는가(Paper Entity#isSneaking = 바닐라 isShiftKeyDown). 몹은 setSneaking 으로만 켜진다. */
    boolean isSneaking();

    /** 자세(Paper Entity#getPose). 핸들을 만든 시점 값(플레이어는 최근 값). */
    default Pose getPose() { return Pose.STANDING; }

    /** Paper Entity#setPose(pose): {@code setPose(pose, false)}. */
    default void setPose(Pose pose) { setPose(pose, false); }

    /** Paper Entity#setPose(pose, fixed): 고정을 풀고 바꾼 뒤 fixed 면 다시 고정(고정된 동안 AI·서버도 못 바꾼다). */
    default void setPose(Pose pose, boolean fixed) { throw new UnsupportedOperationException("setPose"); }

    /** Paper Entity#hasFixedPose. 핸들을 만든 시점 값. */
    default boolean hasFixedPose() { return false; }

    String getCustomName();

    /** 마인크래프트 종류 키(예: "minecraft:zombie"). */
    String getTypeKey();

    /** 종류. 서버가 아는 종류가 EntityType 에 없으면(플러그인이 더한 종류) UnsupportedFeature. */
    EntityType getType();

    /**
     * 충돌 상자(Paper 와 같다 — 월드 좌표, 사본). 이 엔티티를 가진 region 스레드에서는 지금 값, 아니면 핸들을 만든 시점 값(플레이어는 최근 값).
     */
    org.bukkit.util.BoundingBox getBoundingBox();

    /**
     * 이 엔티티의 충돌 상자를 x·y·z 만큼 늘린 상자와 충돌 상자가 겹치는 다른 엔티티(Paper 와 같다 — 경계만 닿으면 제외). 소유 region 스레드에서만 된다
     * (아니면 ThreadOwnershipException). 상자 가운데 칸을 가진 region 의 엔티티만 보인다.
     */
    List<Entity> getNearbyEntities(double x, double y, double z);

    /**
     * 비동기로 옮긴다(Folia·Paper 의 teleportAsync). 대상 월드·region 이 다르면 소유 스레드로 넘어가 실행된다.
     */
    CompletableFuture<Boolean> teleportAsync(Location location);

    /**
     * Bukkit 의 teleport(Paper 와 같은 결과 규칙). 엔티티를 가진 region 스레드(플레이어는 어느 스레드나)에서는 곧바로 옮기고 진짜 결과를
     * 돌려준다 — 사라졌거나 승객이 타고 있거나 PlayerTeleportEvent·EntityTeleportEvent 가 취소됐으면 false, 탈것은 먼저 내린다. 같은 월드 안 다른
     * region 으로 가면 그 region 이 같은 엔티티를 이어 받는다(그 틱 끝). 플레이어가 아닌 엔티티도 다른 월드로 보낸다(목적 월드에 새로 만들고 이 객체가
     * Paper 처럼 새 엔티티를 따라간다 — 건너는 짧은 동안의 읽기는 떠나기 전 값). 플레이어도 다른 월드로 보낸다(조인 이벤트 안 포함). 조인 이벤트 밖의 다른 월드 이동은
     * 비동기라 돌아온 직후 getLocation()·getWorld() 는 아직 떠나온 월드다(Paper 는 곧바로 목적지) — 도착을 기다리려면 teleportAsync.
     * 소유 스레드가 아니면 옮기기를 맡기고 핸들이 살아 있으면 true(결과는 알 수 없다). 결과가 필요하면 teleportAsync.
     */
    boolean teleport(Location location);

    /** Paper 의 원인 인자 텔레포트. 플레이어의 PlayerTeleportEvent#getCause 가 이 원인이다(원인 없는 teleport 는 PLUGIN). */
    default CompletableFuture<Boolean> teleportAsync(Location location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        if (this instanceof org.bukkit.craftbukkit.entity.CraftEntity c) return c.teleportAsyncWithCause(location, cause);
        return teleportAsync(location);
    }

    /** Paper: 플래그를 준 텔레포트(원인 PLUGIN). */
    default boolean teleport(Location location, io.papermc.paper.entity.TeleportFlag... teleportFlags) {
        return teleport(location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN, teleportFlags);
    }

    boolean teleport(Location location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause, io.papermc.paper.entity.TeleportFlag... teleportFlags);

    CompletableFuture<Boolean> teleportAsync(Location loc, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause, io.papermc.paper.entity.TeleportFlag... teleportFlags);

    /** {@link #teleport(Location)} 에 원인을 실은 판. */
    default boolean teleport(Location location, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        return teleport(location);
    }

    void remove();

    /** 이름을 바꾼다(§ 서식, null 이면 지운다, 256자에서 자른다 — Paper 와 같다). */
    void setCustomName(String name);

    boolean isCustomNameVisible();

    void setCustomNameVisible(boolean flag);

    boolean hasGravity();

    void setGravity(boolean gravity);

    boolean isInvulnerable();

    void setInvulnerable(boolean flag);

    boolean isSilent();

    /** 남은 불 틱(Paper: 바닐라 Entity.getRemainingFireTicks). */
    int getFireTicks();

    /** 남은 불 틱을 그대로 넣는다(Paper: setRemainingFireTicks — 불 면역·이벤트를 보지 않는다). */
    void setFireTicks(int ticks);

    /** 명령 태그(/tag). Paper 처럼 이 집합에 더하고 빼면 엔티티 태그가 바뀐다. */
    java.util.Set<String> getScoreboardTags();

    /** 태그를 붙인다(이미 있거나 1024 개면 false). */
    boolean addScoreboardTag(String tag);

    /** 태그를 뗀다. 있었으면 true. */
    boolean removeScoreboardTag(String tag);

    void setSilent(boolean flag);

    /** 발광(NBT Glowing 태그 또는 발광 효과). */
    boolean isGlowing();

    /** 발광 태그를 바꾼다(발광 효과는 그대로). */
    void setGlowing(boolean flag);

    /** Paper: 기본으로 보이는지(false 면 showEntity 받은 플레이어에게만 보인다). */
    boolean isVisibleByDefault();

    void playEffect(@org.jetbrains.annotations.NotNull org.bukkit.EntityEffect type);

    void setVisibleByDefault(boolean visible);

    // ---- 탑승

    /** 승객(타는 순서). 소유 스레드에서만. */
    List<Entity> getPassengers();

    /**
     * passenger 를 태운다(Paper: startRiding(force=true) — 승객 수 제한을 보지 않는다). 탔으면 true. 승객은 같은 region 에 있어야 한다.
     * 소유 스레드에서만(결과가 필요하다).
     */
    boolean addPassenger(Entity passenger);

    /** passenger 를 내린다. Paper 처럼 늘 true. */
    boolean removePassenger(Entity passenger);

    /** 승객이 없는가. */
    boolean isEmpty();

    /** 승객을 모두 내린다. 승객이 있었으면 true. */
    boolean eject();

    /** 탄 탈것(없으면 null). */
    Entity getVehicle();

    boolean isInsideVehicle();

    /** 탈것에서 내린다. 타고 있었으면 true. */
    boolean leaveVehicle();

    // ---- 위치·크기(Paper)

    double getX();

    double getY();

    double getZ();

    /** 몸(생물은 머리) 방향(Paper getBukkitYaw). */
    float getYaw();

    float getPitch();

    /** 방향만 바꾼다(정규화, 생물은 머리도 — Paper). 플레이어는 보는 곳을 돌린다. */
    void setRotation(float yaw, float pitch);

    /** 충돌 상자 높이·너비. */
    double getHeight();

    double getWidth();

    /** 움직이는 수평 방향(바닐라 getMotionDirection). */
    org.bukkit.block.BlockFace getFacing();

    /** 이 엔티티가 서 있는 청크(Paper: getLocation().getChunk()). */
    default org.bukkit.Chunk getChunk() { return getLocation().getChunk(); }

    org.bukkit.Server getServer();

    /** 피스톤에 밀릴 때의 반응. */
    org.bukkit.block.PistonMoveReaction getPistonMoveReaction();

    // ---- 바닥·물·눈(바닐라 값)

    boolean isOnGround();

    boolean isInWater();

    boolean isInRain();

    boolean isInBubbleColumn();

    boolean isInWaterOrRain();

    boolean isInWaterOrBubbleColumn();

    boolean isInWaterOrRainOrBubbleColumn();

    boolean isInLava();

    boolean isUnderWater();

    boolean isInPowderedSnow();

    // ---- 틱·낙하·차원문·얼음·불

    int getTicksLived();

    void setTicksLived(int value);

    float getFallDistance();

    void setFallDistance(float distance);

    int getPortalCooldown();

    void setPortalCooldown(int cooldown);

    int getFreezeTicks();

    void setFreezeTicks(int ticks);

    int getMaxFreezeTicks();

    boolean isFrozen();

    void lockFreezeTicks(boolean locked);

    boolean isFreezeTickingLocked();

    int getMaxFireTicks();

    boolean isVisualFire();

    void setVisualFire(boolean fire);

    // ---- 모습·저장·물리

    boolean isInvisible();

    void setInvisible(boolean invisible);

    boolean isPersistent();

    void setPersistent(boolean persistent);

    boolean hasNoPhysics();

    void setNoPhysics(boolean noPhysics);

    void setSneaking(boolean sneak);

    // ---- 옛 탑승·이동

    /** @deprecated 승객이 여럿일 수 있다 — {@link #getPassengers()}. */
    @Deprecated
    Entity getPassenger();

    /** @deprecated {@link #addPassenger(Entity)}. 있던 승객을 내리고 태운다. */
    @Deprecated
    boolean setPassenger(Entity passenger);

    boolean teleport(Entity destination);

    boolean teleport(Entity destination, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause);

    /** Paper 1.21.1 Entity.Spigot(더한 것 없음). */
    class Spigot extends CommandSender.Spigot {
    }

    @Override
    Spigot spigot();

    /** 이 엔티티가 마지막으로 입은(취소되지 않은) 피해 이벤트. 없으면 null. */
    @org.jetbrains.annotations.Nullable
    org.bukkit.event.entity.EntityDamageEvent getLastDamageCause();

    /** 이 엔티티가 생긴 까닭. 아직 월드에 안 들어갔으면 null 일 수 있다. */
    org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason getEntitySpawnReason();

    /** 스포너에서 생겼는가. */
    default boolean fromMobSpawner() { return getEntitySpawnReason() == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.SPAWNER; }

    /** 지금 틱을 받는 청크에 있는가. */
    boolean isTicking();

    /** 이 엔티티가 처음 월드에 들어간 자리. 아직 안 들어갔으면 null. */
    @org.jetbrains.annotations.Nullable
    Location getOrigin();

    /** 마지막 피해 이벤트를 바꾼다(null 이면 지운다). */
    void setLastDamageCause(@org.jetbrains.annotations.Nullable org.bukkit.event.entity.EntityDamageEvent event);

    /** Paper: 이 엔티티의 지금 상태 스냅샷(저장할 수 없는 엔티티는 null). */
    @org.jetbrains.annotations.Nullable
    @org.jetbrains.annotations.ApiStatus.Experimental
    EntitySnapshot createSnapshot();

    /** 같은 상태의 새 엔티티를 만든다(새 UUID, 월드에는 아직 없다 — {@link #spawnAt} 으로 넣는다). */
    @org.jetbrains.annotations.ApiStatus.Experimental
    @org.jetbrains.annotations.NotNull
    Entity copy();

    /** 같은 상태의 새 엔티티를 그 자리에 넣는다(스폰 이유 CUSTOM). */
    @org.jetbrains.annotations.ApiStatus.Experimental
    @org.jetbrains.annotations.NotNull
    Entity copy(@org.jetbrains.annotations.NotNull Location to);

    /** 이 엔티티의 NBT 글(위치·UUID 는 뺀다). 저장할 수 없는 엔티티는 null. */
    @org.jetbrains.annotations.ApiStatus.Experimental
    @org.jetbrains.annotations.Nullable
    String getAsString();

    // ---- Paper: 스폰·겹침·소리·이름

    /** {@link #spawnAt(Location, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason)} 의 DEFAULT 이유. */
    default boolean spawnAt(@org.jetbrains.annotations.NotNull Location location) {
        return spawnAt(location, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT);
    }

    /** {@code World#createEntity}·{@link #copy()} 로 만든 엔티티를 그 자리에 넣는다. 이미 월드에 있거나 스폰이 취소되면 false. */
    boolean spawnAt(@org.jetbrains.annotations.NotNull Location location, @org.jetbrains.annotations.NotNull org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason);

    /** 발을 그 자리에 두면 블록·단단한 엔티티에 걸리는가(이 엔티티의 월드에서 본다). */
    boolean collidesAt(@org.jetbrains.annotations.NotNull Location location);

    /** 이 엔티티가 그 상자를 차지한다면 걸리는가. */
    boolean wouldCollideUsing(@org.jetbrains.annotations.NotNull org.bukkit.util.BoundingBox boundingBox);

    /** 이 엔티티가 맞는 흔들림을 그 플레이어들에게만 보낸다. 자기 자신은 넣을 수 없다. */
    void broadcastHurtAnimation(@org.jetbrains.annotations.NotNull java.util.Collection<Player> players);

    /** 헤엄칠 때 나는 소리. */
    @org.jetbrains.annotations.NotNull
    org.bukkit.Sound getSwimSound();

    /** 물에 천천히 들어갈 때 나는 소리. */
    @org.jetbrains.annotations.NotNull
    org.bukkit.Sound getSwimSplashSound();

    /** 물에 빠르게 들어갈 때 나는 소리. */
    @org.jetbrains.annotations.NotNull
    org.bukkit.Sound getSwimHighSpeedSplashSound();

    /** 메인 점수판 팀의 접두사·접미사·색을 입힌 이름. */
    @org.jetbrains.annotations.NotNull
    net.kyori.adventure.text.Component teamDisplayName();

    /**
     * Causes the entity to look towards the given position.
     *
     * @param position Position to look at in the player's current world
     * @param entityAnchor What part of the entity should face the given position
     */
    default void lookAt(@NotNull io.papermc.paper.math.Position position, @NotNull LookAnchor entityAnchor) {
        this.lookAt(position.x(), position.y(), position.z(), entityAnchor);
    }

    void lookAt(double x, double y, double z, io.papermc.paper.entity.LookAnchor entityAnchor);
}
