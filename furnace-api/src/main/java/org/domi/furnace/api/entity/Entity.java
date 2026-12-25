// 월드의 엔티티 핸들. 이벤트가 만든 핸들의 location()/customName()/isValid() 는 "만든 시점" 값이라 낡을 수 있다.
// 최신 값이 필요하면 refresh() 를 쓴다. 상태를 바꾸는 호출은 모두 소유 region 스레드에서 실행되고, 끝나면 Future 로 알린다.
package org.domi.furnace.api.entity;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.persistence.PersistentDataView;
import org.domi.furnace.api.sched.TaskScheduler;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.api.world.World;

public interface Entity {

    UUID uniqueId();

    /**
     * 호환 계층 전용: 서버 엔티티가 살아 있는 동안 {@code view} 를 함께 붙잡는다(Paper 의 NMS 엔티티가 Bukkit 감싸개를 쥐는 것과 같다). 아무 스레드.
     */
    default void retainPluginView(Object view) {}

    /**
     * 네트워크 엔티티 id. 패킷이 엔티티를 가리키는 번호이며 Bukkit/Paper 의 getEntityId 와 같다.
     * 핸들을 만든 뒤에도 바뀌지 않고, 서버가 살아 있는 동안 서버 전체(모든 차원)에서 다른 엔티티와 겹치지 않는다. 플레이어도 마찬가지다.
     */
    int entityId();

    /** 종류 키(minecraft:zombie, minecraft:player). 불변. */
    String type();

    /** 핸들을 만든 시점의 위치. yaw 는 몸 방향이다. 살아 있는 몹은 머리 방향이 다를 수 있다({@link #headYaw()}). */
    Location location();

    /**
     * 핸들을 만든 시점의 머리 방향(yaw, 도). 살아 있는 몹은 시선을 따로 돌려 몸 방향({@code location().yaw()})과 다를 수 있다.
     * 그 밖의 엔티티와 플레이어는 몸 방향과 같다.
     *
     * <p>Bukkit/Paper 의 {@code getLocation().getYaw()} 는 살아 있는 엔티티에서 이 값이다.
     */
    default float headYaw() { return location().yaw(); }

    /** 핸들을 만든 시점의 사용자 지정 이름(없으면 null). */
    Text customName();

    /** 핸들을 만든 시점에 살아 있었는가. */
    boolean isValid();

    /** 이 종류의 자연 스폰 분류(바닐라 EntityType.getCategory). 모르는 종류는 MISC. */
    default org.domi.furnace.api.worldgen.SpawnCategory spawnCategory() { return org.domi.furnace.api.worldgen.SpawnCategory.MISC; }

    default World world() { return Furnace.server().world(location().world()); }

    /** 핸들 시점 위치를 가진 region 의 스케줄러. 엔티티가 그 region 을 벗어나도 작업은 그 자리의 region 에서 돈다. 엔티티를 따라가려면 entityScheduler() 를 쓴다. */
    TaskScheduler scheduler();

    /** 엔티티를 따라가는 스케줄러. 작업은 늘 그 엔티티를 가진 region 스레드에서 돌고, 엔티티가 사라지면 retired 가 불린다. */
    EntityScheduler entityScheduler();

    /** 영속 데이터(엔티티 NBT 의 BukkitValues)의 핸들 시점 사본. 플레이어는 최근 값. */
    PersistentDataView persistentData();

    /**
     * 소유 스레드에서 영속 데이터를 고친다. 바뀐 값은 엔티티와 함께 저장된다. 엔티티가 사라졌거나 다른 region 으로 넘어갔으면 false.
     * 콜백이 받은 컨테이너를 밖으로 들고 나가 나중에 쓰지 않는다.
     */
    CompletableFuture<Boolean> editPersistentData(Consumer<PersistentDataContainer> edit);

    /**
     * editPersistentData 의 동기판. 그 엔티티를 가진 region 스레드에서만 콜백을 곧바로 돌린다(아니면 ThreadOwnershipException).
     * 엔티티가 사라졌으면 콜백 없이 false 를 돌려준다.
     *
     * <p>플레이어는 어느 스레드에서나 쓸 수 있다(서버가 영속 데이터를 잠가 둔다).
     * <p>읽을 때도 이 메서드의 콜백 안에서 읽으면 핸들 시점 사본이 아니라 지금 값이다.
     */
    default boolean editPersistentDataNow(Consumer<PersistentDataContainer> edit) { throw new UnsupportedOperationException("editPersistentDataNow"); }

    /**
     * 엔티티가 가진 칸(상자 배, 상자/깔때기 수레, 주민·알레이·피글린의 소지품, 플레이어 인벤토리). 칸이 없는 엔티티는 empty.
     * 돌려준 Inventory 의 읽기와 쓰기는 그 엔티티를 가진 region 스레드에서 실행된다. 엔티티가 사라졌으면 IllegalStateException 으로 완료한다.
     */
    CompletableFuture<Optional<Inventory>> container();

    /**
     * {@link #container} 의 동기판. 그 엔티티를 가진 region 스레드(빌림 구간 포함)에서 부르면 돌려준 Inventory 의 읽기·쓰기가 곧바로 끝난 Future 를 준다
     * (Bukkit AbstractVillager#getInventory 처럼 동기로 쓸 수 있다). 다른 스레드에서 부른 Inventory 는 그 엔티티의 대기열로 들어간다. 칸이 없는 엔티티면 empty.
     */
    default Optional<Inventory> containerNow() { throw new UnsupportedOperationException("containerNow"); }

    /** 소유 region 에서 최신 상태를 읽은 새 핸들. 엔티티가 그 region 을 떠났거나 사라졌으면 null 로 완료된다. */
    CompletableFuture<? extends Entity> refresh();

    /**
     * 옮긴다(소유 region 에서 실행). 옮겼으면 true.
     *
     * <p>다음 경우에는 false 다. 엔티티가 사라졌거나, 승객이 타고 있거나, 플레이어의 PlayerTeleportEvent 나 (플레이어가 아닌 엔티티의)
     * EntityTeleportEvent 가 취소됐을 때다.
     * <p>Paper teleportAsync 처럼 목적지 둘레 청크를 먼저 올린 뒤 옮긴다. 같은 월드 안 다른 region 으로 가면 그 region 이 같은 엔티티를 이어 받는다
     * (엔티티 번호·추적 그대로, 원래 region 의 그 틱 끝에 넘어간다).
     * <p>플레이어가 아닌 엔티티도 Paper 처럼 다른 월드로 보낸다: 탈것에서 내린 뒤 목적 월드에 같은 종류를 새로 만들어(UUID·저장 데이터 유지, 속도 0)
     * 넣는다. 그때 true 는 목적 월드에 들어간(목적지가 없어 되돌렸어도) 뒤에 완료된다. 이 핸들의 값(위치 등)은 만든 시점 그대로지만 Paper 의
     * CraftEntity 처럼 새 엔티티를 따라간다 — {@link #entityScheduler} 작업·{@link #editState}·{@link #refresh}·다시 teleport 가 새 엔티티에서 돈다.
     * 건너는 짧은 동안은 어느 스레드도 엔티티를 갖지 않아 {@code stateNow}·{@code teleportNow} 는 ThreadOwnershipException 이다.
     * <p>플레이어는 Paper 처럼 다른 월드로도 보낸다. 그때는 목적 월드에 들어간 뒤 true 로, 목적 월드를 쓸 수 없어 되돌리면 false 로 끝난다.
     * <p>탈것을 타고 있으면 먼저 내린다(Paper 의 Entity#teleport 와 같다).
     */
    CompletableFuture<Boolean> teleport(Location to);

    /**
     * {@link #teleport} 의 동기판. 엔티티를 가진 region 스레드에서 곧바로 옮기고 실제 결과를 돌려준다.
     * Bukkit/Paper 의 Entity#teleport 가 주 스레드에서 즉시 결과를 주는 것과 같다.
     *
     * <p>소유 스레드가 아니면 ThreadOwnershipException 을 던진다.
     * <p>플레이어는 연결이 보정 텔레포트를 보내는 스레드 안전 경로라 어느 스레드에서나 부를 수 있다. 탈것에서 내리는 일만 소유 스레드로 넘어간다.
     * 다른 월드로 가는 텔레포트도 받는다 — PlayerJoinEvent 안에서는 Paper 처럼 그 자리에서 옮기고, 그 밖에는 소유 region 이 다음 틱에 보낸다.
     */
    default boolean teleportNow(Location to) { throw new UnsupportedOperationException("teleportNow"); }

    /**
     * 원인(Bukkit TeleportCause 이름)을 실어 옮긴다. 플레이어의 PlayerTeleportEvent 가 이 원인을 담는다.
     * 원인이 없는 {@link #teleport(Location)} 는 Paper 처럼 "PLUGIN" 이다. 플레이어가 아닌 엔티티는 원인을 쓰지 않는다.
     */
    default CompletableFuture<Boolean> teleport(Location to, String cause) { return teleport(to); }

    /** {@link #teleportNow(Location)} 에 원인을 실은 판. */
    default boolean teleportNow(Location to, String cause) { return teleportNow(to); }

    /** Paper TeleportFlag.EntityState.RETAIN_VEHICLE: 탈것에서 내리지 않는다(탈것 채로 옮긴 곳이 다른 월드면 옮기지 않는다). */
    int TP_RETAIN_VEHICLE = 1;
    /** Paper TeleportFlag.EntityState.RETAIN_PASSENGERS: 승객이 타고 있어도 옮긴다(같은 월드만, 승객이 따라온다). */
    int TP_RETAIN_PASSENGERS = 2;
    /** Paper TeleportFlag.EntityState.RETAIN_OPEN_INVENTORY: 플레이어의 열린 창을 닫지 않는다. */
    int TP_RETAIN_OPEN_INVENTORY = 4;
    /** 그 축은 목적지 값을 지금 값에 더한다(플레이어만). */
    int TP_RELATIVE_X = 8, TP_RELATIVE_Y = 16, TP_RELATIVE_Z = 32, TP_RELATIVE_YAW = 64, TP_RELATIVE_PITCH = 128;
    /** Paper TeleportFlag.Relative VELOCITY_X·Y·Z: 그 축의 움직이던 속도를 잇는다(플레이어만. 없으면 멈춘 채 도착한다). */
    int TP_RELATIVE_VELOCITY_X = 256, TP_RELATIVE_VELOCITY_Y = 512, TP_RELATIVE_VELOCITY_Z = 1024;
    /** Paper TeleportFlag.Relative VELOCITY_ROTATION: 잇는 속도를 시선이 돌아간 만큼 돌린다. */
    int TP_RELATIVE_VELOCITY_ROTATION = 2048;
    /** 위 속도 비트 넷. */
    int TP_RELATIVE_VELOCITY = TP_RELATIVE_VELOCITY_X | TP_RELATIVE_VELOCITY_Y | TP_RELATIVE_VELOCITY_Z | TP_RELATIVE_VELOCITY_ROTATION;

    /** Paper teleport(loc, cause, TeleportFlag...) — flags 는 위 TP_* 비트. 0 이면 {@link #teleport(Location, String)} 과 같다. 모르는 구현은 플래그를 무시한다. */
    default CompletableFuture<Boolean> teleport(Location to, String cause, int flags) { return teleport(to, cause); }

    /** {@link #teleportNow(Location, String)} 에 플래그를 실은 판. */
    default boolean teleportNow(Location to, String cause, int flags) { return teleportNow(to, cause); }

    /** 엔티티를 지운다. 플레이어는 UnsupportedOperationException 으로 완료한다. 이미 없으면 false. */
    CompletableFuture<Boolean> remove();

    // ------------------------------------------------------------------ NBT (/data entity 와 같은 의미. 내부 객체 없이 대부분의 상태에 닿는다)

    /**
     * 엔티티의 저장 NBT 사본(/data get entity 와 같은 내용이며 플레이어도 읽힌다). 엔티티를 가진 region 스레드에서 읽는다.
     * 엔티티가 사라졌으면 IllegalStateException 으로 완료한다. 키 이름과 구조는 마인크래프트 데이터 버전을 따른다.
     */
    CompletableFuture<NbtCompound> readNbt();

    /**
     * 엔티티를 가진 region 스레드에서 NBT 를 읽어 edit 로 고치고, 바뀌었으면 엔티티에 다시 싣는다.
     * /data modify·merge entity 와 같은 경로(바닐라 Entity.load)이며 UUID 는 바뀌지 않는다.
     * 바뀌었으면 true, 그대로면 false 이고 이때는 싣지 않는다.
     *
     * <p>플레이어는 바닐라처럼 쓸 수 없다(UnsupportedOperationException 으로 완료). 엔티티가 사라졌으면 IllegalStateException.
     * <p>edit 는 그 region 스레드에서 돈다. 받은 묶음을 밖으로 들고 나가지 않는다.
     */
    CompletableFuture<Boolean> editNbt(Consumer<NbtCompound> edit);

    /** patch 를 합친다(/data merge entity). 묶음은 안쪽까지 합치고 리스트는 통째로 바뀐다. 바뀌었으면 true. */
    default CompletableFuture<Boolean> mergeNbt(NbtCompound patch) {
        NbtCompound p = patch.copy();
        return editNbt(n -> n.merge(p));
    }

    // ------------------------------------------------------------------ 자세·물리

    /**
     * 핸들을 만든 시점의 자세. 플레이어는 최근 값이다. 자세를 스스로 바꾸는 엔티티(워든·개구리·브리즈·플레이어)는 곧 다른 값이 될 수 있다.
     */
    default Pose pose() { return Pose.STANDING; }

    /**
     * 자세를 바꾼다. 소유 region 스레드에서 실행되고, 데이터 동기화 값이 바뀌어 보는 플레이어 화면에 반영된다.
     *
     * <p>몹은 AI 가 자기 자세를 다시 정하면 덮인다(바닐라와 같다). 고정된 자세({@link #setPose(Pose, boolean)})는 풀고 바꾼다(Paper setPose(pose)).
     * <p>플레이어는 pose 로 자세를 고정하며, 다른 플레이어가 보는 모습만 바뀐다(판정 상자와 자기 화면은 그대로). null 이면 고정을 푼다.
     * <p>몹에 null 을 주면 서 있는 자세로 돌린다. 엔티티가 사라졌으면 false.
     */
    default CompletableFuture<Boolean> setPose(Pose pose) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("setPose"));
    }

    /**
     * Paper setPose(pose, fixed): 고정을 풀고 자세를 바꾼 뒤(자세가 바뀌면 {@link org.domi.furnace.api.event.entity.EntityPoseChangeEvent}),
     * fixed 면 다시 고정한다 — 고정된 동안은 AI·서버도 자세를 못 바꾼다. 고정은 저장하지 않는다.
     * <p>플레이어는 fixed 면 {@link #setPose(Pose)} 처럼 보이는 자세를 고정하고, 아니면 고정을 푼다(플레이어 자세는 서버가 매 틱 다시 계산한다).
     * 엔티티가 사라졌으면 false.
     */
    default CompletableFuture<Boolean> setPose(Pose pose, boolean fixed) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("setPose"));
    }

    /** 핸들을 만든 시점에 자세가 고정돼 있었는지(Paper hasFixedPose). */
    default boolean fixedPose() { return false; }

    /**
     * 핸들을 만든 시점의 충돌 상자(바닐라 Entity.getBoundingBox, 월드 좌표). 플레이어는 지금 값이며 위치와 자세로 계산한다.
     * 지금 값을 소유 스레드에서 읽으려면 {@link EntityState#boundingBox()} 를 쓴다.
     */
    default org.domi.furnace.api.world.Aabb boundingBox() { throw new UnsupportedOperationException("boundingBox"); }

    /** 핸들을 만든 시점의 noPhysics. 충돌이나 블록에 막히지 않고 움직이는가. */
    default boolean noPhysics() { return false; }

    /**
     * noPhysics 를 바꾼다(바닐라 Entity.noPhysics). 블록·엔티티와 부딪히지 않고 속도대로 움직인다. 중력은 그대로라 바닥을 뚫고 떨어진다.
     *
     * <p>저장되지 않는다. 아이템처럼 틱마다 스스로 정하는 엔티티는 다음 틱에 덮인다.
     * <p>플레이어는 UnsupportedOperationException 으로 완료한다. 엔티티가 사라졌으면 false.
     */
    default CompletableFuture<Boolean> setNoPhysics(boolean noPhysics) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("setNoPhysics"));
    }

    /**
     * 엔티티 활성 범위(Spigot·Paper entity-activation-range)를 이 엔티티에는 걸지 않는가 — 참이면 플레이어에게서 멀어도 늘 제 틱을 돈다.
     * 핸들을 만든 시점 값. 활성 범위 설정이 꺼져 있으면 아무 뜻이 없다(모든 엔티티가 늘 제 틱을 돈다).
     */
    default boolean alwaysTickActive() { return false; }

    /**
     * {@link #alwaysTickActive()} 를 바꾼다(Furnace 전용). 플러그인 NPC·보스처럼 멀리서도 움직여야 하는 몹에 쓴다. 엔티티 틱 범위(시뮬레이션 거리)
     * 밖의 엔티티를 돌게 하지는 않는다. 저장되지 않는다. 플레이어는 UnsupportedOperationException 으로 완료한다. 엔티티가 사라졌으면 false.
     */
    default CompletableFuture<Boolean> setAlwaysTickActive(boolean alwaysActive) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("setAlwaysTickActive"));
    }

    /**
     * 이 엔티티만의 추적 거리(블록) — 플레이어가 이 거리 안에 있을 때 클라이언트에 보인다. -1 은 서버 기본값(종류·설정). 핸들을 만든 시점 값.
     */
    default int trackingRange() { return -1; }

    /**
     * {@link #trackingRange()} 를 바꾼다(Furnace 전용): 멀리서도 보여야 하는 표지·보스는 크게, 가까이서만 보이면 되는 장식은 작게. 0 이면 아무에게도
     * 보내지 않고, -1 이면 기본값으로 돌린다. 서버의 방송 거리 비율({@code entity-broadcast-range-percentage})은 그대로 곱해지고, 플레이어의 시야 거리를
     * 넘어 보이지는 않는다. 저장되지 않는다. 플레이어는 UnsupportedOperationException 으로 완료한다. 엔티티가 사라졌으면 false.
     */
    default CompletableFuture<Boolean> setTrackingRange(int blocks) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("setTrackingRange"));
    }

    /** 이 엔티티만의 위치·속도 갱신 간격(틱). 0 은 종류 기본값. 핸들을 만든 시점 값. */
    default int trackingInterval() { return 0; }

    /**
     * {@link #trackingInterval()} 을 바꾼다(Furnace 전용): 1 이면 매 틱 보내고, 크게 하면 덜 보낸다(값 갱신·충격은 간격과 상관없이 곧바로 간다).
     * 0 이면 종류 기본값. 저장되지 않는다. 플레이어는 UnsupportedOperationException 으로 완료한다. 엔티티가 사라졌으면 false.
     */
    default CompletableFuture<Boolean> setTrackingInterval(int ticks) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("setTrackingInterval"));
    }

    // ------------------------------------------------------------------ 지금 상태(이름·플래그·탑승·효과)

    /**
     * 지금 이 스레드가 그 엔티티를 가진 region 스레드면 곧바로 상태 손잡이를 돌려준다.
     * 그 엔티티의 이벤트 처리기 안, entityScheduler 작업 안, 옛 동기 작업의 빌림 구간이 여기에 든다.
     *
     * <p>아니면 ThreadOwnershipException 을 던진다. 엔티티가 사라졌으면 빈 값이다.
     * <p>살아 있는 엔티티는 {@link LivingEntityState}, 갑옷 거치대는 {@link ArmorStandState} 다. 플레이어는 아직 없다(UnsupportedOperationException).
     */
    default Optional<EntityState> stateNow() { throw new UnsupportedOperationException("stateNow"); }

    /**
     * 지금 이 스레드가 그 엔티티를 가진 region 스레드(빌림 구간 포함)면 true. 곧 {@link #stateNow()} 가 예외 없이 돌려줄 수 있는가를 뜻한다.
     *
     * <p>사라진 엔티티는 어느 스레드에서나 true 다(stateNow 가 빈 값을 준다). 상태 손잡이가 없는 엔티티(플레이어)는 false.
     * <p>예외를 만들지 않아 자주 불러도 싸다.
     */
    default boolean isOwnedByCurrentThread() { return false; }

    /**
     * 그 엔티티를 가진 region 스레드에서 다음 틱에 action 을 돌린다. 엔티티가 region 을 옮겨 가도 따라간다.
     * action 의 결과로 완료하고, 엔티티가 이미 사라졌거나 실행 전에 사라지면 IllegalStateException 으로 완료한다.
     * 손잡이를 밖으로 들고 나가 다른 스레드에서 쓰지 않는다.
     */
    default <T> CompletableFuture<T> editState(java.util.function.Function<? super EntityState, ? extends T> action) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("editState"));
    }

    // ------------------------------------------------------------------ 원인 사슬

    /**
     * 이 엔티티를 만들었거나 켠 원인(핸들을 만든 순간 값). 점화된 TNT 면 켠 플레이어, 레드스톤 칸, 앞선 폭발이고, 투사체면 쏜 쪽이다.
     * 엔티티 자신은 들어 있지 않다. 모르면 {@link org.domi.furnace.api.event.cause.CauseChain#NONE}.
     * 저장되지 않으므로 다시 읽은 엔티티는 바닐라 주인만 안다.
     */
    default org.domi.furnace.api.event.cause.CauseChain origin() { return org.domi.furnace.api.event.cause.CauseChain.NONE; }

    /** 떨어진 아이템 엔티티(minecraft:item)가 든 아이템(만든 순간 값). 아이템 엔티티가 아니면 null. */
    default org.domi.furnace.api.item.ItemStack droppedItem() { return null; }

    /** 떨어진 아이템 엔티티의 줍기 지연(틱, 만든 순간 값). 아이템 엔티티가 아니면 0. */
    default int pickupDelay() { return 0; }

    /**
     * 핸들(스냅샷)을 만든 순번. 같은 엔티티의 두 핸들 중 값이 큰 쪽이 나중에 만든 것이다. 서버 전체에서 늘어나기만 한다.
     *
     * <p>0 이면 모른다(살아 있는 핸들이거나 서버가 순번을 매기지 않는 구현).
     * <p>호환 계층이 늦게 온 옛 스냅샷으로 새 값을 덮지 않게 하려고 쓴다.
     */
    default long snapshotStamp() { return 0L; }
}
