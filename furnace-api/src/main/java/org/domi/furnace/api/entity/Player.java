// 접속한 플레이어. 읽기는 어느 스레드에서나 안전하며(최근 값), 상태를 바꾸는 호출도 스레드 안전하다. 서버가 소유 스레드로 넘겨 준다.
package org.domi.furnace.api.entity;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.command.CommandSender;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;

public interface Player extends CommandSender, LivingEntity, LivingValues {

    /** 대화 창을 보인다. 값은 등록된 id 또는 직접 정의(SNBT). 없는 id·틀린 정의면 IllegalArgumentException. */
    void showDialog(String dialog);

    /** 열린 대화 창을 닫는다. */
    void closeDialog();

    /** 리스폰 지점(저장된 그대로 — 침대·정박기가 아직 있는지는 보지 않는다). angle 은 리스폰 때 바라볼 방향. */
    record RespawnPoint(String dimension, int x, int y, int z, float angle, boolean forced) {}

    /** 지금 리스폰 지점. 없으면 null(월드 스폰에서 되살아난다). 아무 스레드. */
    default RespawnPoint respawnPoint() { throw new UnsupportedOperationException("respawnPoint"); }

    /**
     * 지금 죽으면 되살아날 자리(Paper getRespawnLocation): 리스폰 지점의 침대·충전된 정박기 둘레의 설 자리, 강제 지점이면 그 칸 — 정박기 충전은 쓰지 않는다.
     * 리스폰 지점이 없거나 그 블록이 없어졌으면 empty. 그 둘레 청크를 동기로 본다(없으면 불러온다). region·전역 스레드에서는 그 region 을 빌려 보고,
     * 빌릴 수 없으면 IllegalStateException.
     */
    /** 죽어 있으면(또는 크레딧 화면이면) 리스폰 단추를 누른 것처럼 되살린다. 아니면 아무것도 하지 않는다. PlayerRespawnEvent 는 그 플레이어 region 의 틱 스레드에서 불린다. */
    default void requestRespawn() { throw new UnsupportedOperationException("requestRespawn"); }

    default java.util.Optional<org.domi.furnace.api.world.Location> respawnLocationNow() { throw new UnsupportedOperationException("respawnLocationNow"); }

    /**
     * 리스폰 지점을 바꾼다(Paper setRespawnLocation — 까닭 PLUGIN 으로 PlayerSpawnChangeEvent·PlayerSetSpawnEvent, 알림 없음). at 의 칸 좌표·yaw 를 쓴다.
     * null 이면 지운다. 처리기가 취소하면 false.
     */
    default boolean setRespawnPoint(org.domi.furnace.api.world.Location at, boolean forced) { throw new UnsupportedOperationException("setRespawnPoint"); }

    /**
     * 리스폰 지점을 까닭·알림 지정으로 바꾼다(Paper {@code ServerPlayer#setRespawnPosition} 와 같은 순서: 알림 계산 → PlayerSpawnChangeEvent →
     * PlayerSetSpawnEvent → 알림 보내기 → 값 쓰기). pos 가 null 이면 지운다(오버월드·0·강제 아님). 처리기가 취소하면 false.
     * @param dimension 차원 키("minecraft:overworld" 꼴), @param pos 칸 좌표 {x, y, z} 또는 null
     */
    default boolean setRespawnPosition(String dimension, int[] pos, float angle, boolean forced, boolean sendMessage,
                                       org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause cause) {
        throw new UnsupportedOperationException("setRespawnPosition");
    }

    @Override
    UUID uniqueId();

    /** 게임 프로필 속성(세션 서버가 준 스킨 "textures" 등. 오프라인 서버면 빈 목록). 탭 목록 패킷의 ADD_PLAYER 와 같은 값이다. */
    default java.util.List<ProfileProperty> profileProperties() { return java.util.List.of(); }

    /**
     * 지금의 게임 프로필(Paper {@code getPlayerProfile}·{@code getGameProfile}).
     *
     * <p>이름과 속성은 {@link #name()}·{@link #profileProperties()} 와 같다.
     * <p>id 는 엔티티 UUID({@link #uniqueId()}, 파일·접속자 조회·탭 UUID 칸에 쓰인다)와 다를 수 있다. op·화이트리스트·밴은 이 id 로 본다.
     */
    default ProfileData profile() { return new ProfileData(uniqueId(), name(), profileProperties()); }

    /**
     * 게임 프로필(id·이름·속성)을 바꾼다(Paper {@code setPlayerProfile}).
     *
     * <p>{@link #uniqueId()}(엔티티 UUID)는 그대로다. {@link #name()}·{@link #profileProperties()}·{@link #profile()} 과 탭 목록의 이름·스킨이 새 값이 된다.
     * <p>다른 플레이어에게는 탭과 엔티티를 한 번 지웠다가 다시 올린다. 본인 화면은 같은 차원으로 리스폰해 갱신한다(Paper 와 같은 패킷).
     * id 를 엔티티 UUID 와 다르게 주면, Paper 처럼 그때 접속해 있던 사람의 화면에서 이 플레이어 엔티티가 보이지 않을 수 있다.
     * <p>접속 처리 중(PlayerJoinEvent 안)에 부르면 프로필만 바꾸고, 탭은 처음부터 새 프로필로 나간다.
     * <p>소유 스레드나 전역 동기 작업에서 부르면 바로 적용된다. 다른 스레드에서 부르면 이 플레이어의 다음 틱에 적용되므로, 그 직후 {@link #name()} 은 옛 값일 수 있다.
     * <p>접속자 이름 조회는 새 이름으로 찾는다. Paper 는 옛 이름으로 찾는데, 이것은 의도한 차이다.
     */
    default void profile(ProfileData profile) { throw new UnsupportedOperationException("profile"); }

    /** 바닐라 Player.getDisplayName. 이름에 "/tell 이름" 제안 클릭과 삽입이 붙은 값이다. */
    Text displayName();

    /**
     * 플러그인이 정한 표시 이름(없으면 null). 정해 두면 채팅의 "&lt;이름&gt;" 에 팀 서식 이름 대신 이 이름이 나간다(Paper·Spigot 의 setDisplayName).
     * 접속을 끊으면 사라진다.
     */
    default Text customDisplayName() { return null; }

    /** {@link #customDisplayName()} 을 정한다. null 이면 되돌린다. */
    default void customDisplayName(Text name) { throw new UnsupportedOperationException("customDisplayName"); }

    /**
     * 탭 목록에 보이는 이름(바닐라 ServerPlayer.listName, Paper {@code playerListName}). 정하지 않았으면 null(탭에는 프로필 이름이 나간다).
     * 채팅 표시 이름({@link #customDisplayName()})과 따로 간다.
     */
    default Text listName() { return null; }

    /**
     * {@link #listName()} 을 정한다(null 이면 기본 이름으로 되돌린다). 이 플레이어를 볼 수 있는 모든 접속자의 탭에 이름 갱신 패킷
     * (PlayerInfoUpdate UPDATE_DISPLAY_NAME)이 나간다(같은 값이어도 부를 때마다, Paper 와 같다). 접속 중이 아니어도 값은 남는다.
     * <p>아무 스레드에서 부를 수 있다. 패킷은 각 관찰자의 다음 틱에 나간다(Paper 는 부른 자리에서 바로 보낸다).
     */
    default void listName(Text name) { throw new UnsupportedOperationException("listName"); }

    boolean isOnline();

    // ---- 접속 기록(밀리초, Paper Player 와 같은 뜻 — 저장 데이터의 "bukkit"·"Paper" 묶음)

    /** 처음 들어온 때. 저장 데이터에 기록이 없으면 이번에 들어온 때. */
    default long firstPlayed() { throw new UnsupportedOperationException("firstPlayed"); }

    /** 처음 접속한 시각을 정한다(Paper CraftPlayer#setFirstPlayed). 플레이어 파일의 firstPlayed 로 저장된다. */
    default void setFirstPlayed(long firstPlayed) { throw new UnsupportedOperationException("setFirstPlayed"); }

    /** 지난번 저장 때 적힌 마지막 접속 시각(이번 접속 동안은 바뀌지 않는다). 기록이 없으면 0. */
    default long lastPlayed() { throw new UnsupportedOperationException("lastPlayed"); }

    /** 들어올 때 저장 데이터가 있었는가. */
    default boolean hasPlayedBefore() { throw new UnsupportedOperationException("hasPlayedBefore"); }

    /** 이번에 들어온 때. */
    default long lastLogin() { throw new UnsupportedOperationException("lastLogin"); }

    /** 접속 중이면 지금, 나갔으면 마지막으로 저장한 때. */
    default long lastSeen() { throw new UnsupportedOperationException("lastSeen"); }

    /** 마지막으로 알려진 위치. */
    @Override
    Location location();

    /** 이 플레이어가 있는 region 의 최근 5초 TPS(그 플레이어가 겪는 틱 속도). 잴 수 없으면 empty. 아무 스레드에서나 부른다. */
    default java.util.OptionalDouble regionTps() { return org.domi.furnace.api.Furnace.server().regionTps(location()); }

    GameMode gameMode();

    /** 바로 전 게임 모드(바닐라 previousPlayerGameType — 바뀐 적 없으면 빈 값). */
    default java.util.Optional<GameMode> previousGameMode() { throw new UnsupportedOperationException("previousGameMode"); }

    /** 웅크리기 키를 누르고 있는가(바닐라 isShiftKeyDown). 클라이언트 player_command 로 바뀌며 자세 CROUCHING 과는 다르다. 아무 스레드. */
    default boolean isSneaking() { return false; }

    /** 마지막으로 받은 누른 키 비트({@link org.domi.furnace.api.event.player.PlayerInputEvent#keys()}). */
    default int inputKeys() { return 0; }

    /** 달리는 중인가(바닐라 isSprinting). 클라이언트 player_command 로 바뀐다. 아무 스레드. */
    default boolean isSprinting() { return false; }

    /** 바닐라 setGameMode. 이미 같은 모드면 false 다. PlayerGameModeChangeEvent 를 거친다. */
    boolean setGameMode(GameMode mode);

    /** 비행 허가(바닐라 Abilities.mayfly). 게임 모드를 바꾸면 그 모드의 값으로 돌아간다. */
    default boolean allowFlight() { throw new UnsupportedOperationException("allowFlight"); }

    /** 비행 허가를 바꾼다. false 면 날고 있던 것도 멈춘다. */
    default void setAllowFlight(boolean allow) { throw new UnsupportedOperationException("setAllowFlight"); }

    /** 지금 날고 있나(바닐라 Abilities.flying). */
    default boolean isFlying() { throw new UnsupportedOperationException("isFlying"); }

    /** 비행을 켜거나 끈다. 허가 없이 true 면 IllegalArgumentException. */
    default void setFlying(boolean flying) { throw new UnsupportedOperationException("setFlying"); }

    @Override
    float health();

    /** 0..최대 체력으로 잘린다. 0 이면 죽는다. */
    void setHealth(float health);

    int foodLevel();

    void setFoodLevel(int food);

    int level();

    void setLevel(int level);

    /** 경험치 점수를 더한다(바닐라 giveExperiencePoints). */
    void giveExperience(int points);

    /** 다음 레벨까지 진행도(0~1, 바닐라 experienceProgress). */
    default float expProgress() { throw new UnsupportedOperationException("expProgress"); }

    /** 진행도만 바꾼다(Paper setExp — 다음 틱에 경험치 패킷). */
    default void setExpProgress(float progress) { throw new UnsupportedOperationException("setExpProgress"); }

    /** 총 경험치(바닐라 totalExperience — 점수판 xp 기준). */
    default int totalExperience() { throw new UnsupportedOperationException("totalExperience"); }

    /** 총 경험치 필드만 바꾼다(Paper setTotalExperience). */
    default void setTotalExperience(int total) { throw new UnsupportedOperationException("setTotalExperience"); }

    /** 지금 탄 탈것(바닐라 {@code getVehicle} — Paper 는 어느 스레드에서나 필드를 읽는다). 타고 있지 않으면 empty. 항목은 지금 만든 핸들이다. */
    default java.util.Optional<Entity> vehicle() { throw new UnsupportedOperationException("vehicle"); }

    /** 이 플레이어 위에 탄 승객(타는 순서, 바꿀 수 없는 목록). 어느 스레드에서나 읽는다. 항목은 지금 만든 핸들이다. */
    default java.util.List<Entity> passengers() { throw new UnsupportedOperationException("passengers"); }

    /**
     * passenger(엔티티나 다른 플레이어)를 이 플레이어 위에 태운다. 바닐라 {@code passenger.startRiding(player, true)} 와 같다 — 승객 수 제한·웅크림을 보지 않는다.
     * 승객은 플레이어를 따라다니고, 플레이어가 죽어 사라지거나·리스폰하거나·다른 차원으로 가거나·나가면 내린다. 승객이 있는 동안 {@link #teleport} 는
     * {@link #TP_RETAIN_PASSENGERS} 없이는 거짓이다(Paper).
     *
     * <p>이미 타 있거나, 자기 자신이거나, 자기 탈것 사슬에 있거나, 다른 월드에 있거나, 플러그인이 EntityMountEvent 를 취소했거나, 어느 한쪽이 사라졌으면 false.
     * <p>이 플레이어의 region 스레드에서 부른다({@link #entityScheduler}·이벤트 처리기). 아니면 ThreadOwnershipException. 승객이 다른 region 에 있으면
     * 그 region 을 잠깐 빌려 이 플레이어의 region 으로 데려온다.
     */
    default boolean addPassenger(Entity passenger) { throw new UnsupportedOperationException("addPassenger"); }

    /** passenger 가 이 플레이어 위에 타 있으면 내린다. 내렸으면 true. 스레드 규칙은 {@link #addPassenger} 와 같다. */
    default boolean removePassenger(Entity passenger) { throw new UnsupportedOperationException("removePassenger"); }

    /** 승객을 모두 내린다. 승객이 있었으면 true. 스레드 규칙은 {@link #addPassenger} 와 같다. */
    default boolean ejectPassengers() { throw new UnsupportedOperationException("ejectPassengers"); }

    /** 이 플레이어가 탈것에서 내린다. 타고 있었으면 true. 스레드 규칙은 {@link #addPassenger} 와 같다. */
    default boolean leaveVehicle() { throw new UnsupportedOperationException("leaveVehicle"); }

    /** Paper applyMending: 경험치로 손상된 수선 장비를 고치고(PlayerItemMendEvent) 남은 경험치를 돌려준다. 소유 스레드로 넘겨 기다린다. */
    default CompletableFuture<Integer> applyMending(int amount) { return CompletableFuture.failedFuture(new UnsupportedOperationException("applyMending")); }

    /** Paper saveData: 지금 상태를 플레이어 파일(world/playerdata/UUID.dat)에 쓴다(통계·발전 과제는 아니다). 파일을 다 쓰면 완료. */
    default CompletableFuture<Void> saveData() { return CompletableFuture.failedFuture(new UnsupportedOperationException("saveData")); }

    /**
     * Paper loadData: 플레이어 파일을 다시 읽어 지금 플레이어에 입힌다(위치·인벤토리·체력·경험치·효과 등, 게임 모드·월드는 그대로).
     * 파일이 없으면 아무것도 하지 않고 false. 앞서 부른 saveData 가 쓴 파일을 읽는다.
     */
    default CompletableFuture<Boolean> loadData() { return CompletableFuture.failedFuture(new UnsupportedOperationException("loadData")); }

    /** 바닐라 giveExperienceLevels(0 미만이면 0·진행도·총합 0). */
    default void giveExperienceLevels(int levels) { throw new UnsupportedOperationException("giveExperienceLevels"); }

    /** 레벨과 남은 점수(다음 레벨까지 필요한 점수로 나눠 진행도)를 함께 정한다(Paper setExperienceLevelAndProgress). */
    default void setLevelAndProgress(int level, int remainderPoints) { throw new UnsupportedOperationException("setLevelAndProgress"); }

    /** 지금 레벨에서 다음 레벨까지 필요한 점수(바닐라 getXpNeededForNextLevel). */
    default int xpNeededForNextLevel() { throw new UnsupportedOperationException("xpNeededForNextLevel"); }

    /** 질주 상태를 바꾼다(바닐라 setSprinting — 질주 속도 수정자 포함). */
    default void setSprinting(boolean sprinting) { throw new UnsupportedOperationException("setSprinting"); }

    /** 다른 엔티티에 밀리고 미는가(Paper LivingEntity#isCollidable). 기본 true 이며 저장되지 않는다. */
    default boolean isCollidable() { return true; }

    default void setCollidable(boolean collidable) { throw new UnsupportedOperationException("setCollidable"); }

    // ---- 허기 값(바닐라 FoodData 필드 + Paper 회복·굶주림 주기 — 범위 검사 없음)

    default float saturation() { throw new UnsupportedOperationException("saturation"); }

    default void setSaturation(float value) { throw new UnsupportedOperationException("setSaturation"); }

    default float exhaustion() { throw new UnsupportedOperationException("exhaustion"); }

    default void setExhaustion(float value) { throw new UnsupportedOperationException("setExhaustion"); }

    /** 포화가 있을 때 회복 주기(틱, 기본 10). */
    default int saturatedRegenRate() { throw new UnsupportedOperationException("saturatedRegenRate"); }

    default void setSaturatedRegenRate(int ticks) { throw new UnsupportedOperationException("setSaturatedRegenRate"); }

    /** 포화 없이 허기 18 이상일 때 회복 주기(틱, 기본 80). */
    default int unsaturatedRegenRate() { throw new UnsupportedOperationException("unsaturatedRegenRate"); }

    default void setUnsaturatedRegenRate(int ticks) { throw new UnsupportedOperationException("setUnsaturatedRegenRate"); }

    /** 허기 0 일 때 굶주림 피해 주기(틱, 기본 80). */
    default int starvationRate() { throw new UnsupportedOperationException("starvationRate"); }

    default void setStarvationRate(int ticks) { throw new UnsupportedOperationException("setStarvationRate"); }

    // ---- 그 밖의 플레이어 필드

    /** 마법 부여대 씨앗(바닐라 enchantmentSeed). */
    default int enchantmentSeed() { throw new UnsupportedOperationException("enchantmentSeed"); }

    default void setEnchantmentSeed(int seed) { throw new UnsupportedOperationException("setEnchantmentSeed"); }

    /** 잠든 틱 수(바닐라 sleepCounter). */
    default int sleepTicks() { throw new UnsupportedOperationException("sleepTicks"); }

    /** 침대 칸(자고 있지 않으면 빈 값). */
    default java.util.Optional<org.domi.furnace.api.world.BlockPos> sleepingPos() { throw new UnsupportedOperationException("sleepingPos"); }

    /** 공격 충전(바닐라 getAttackStrengthScale(a) — 0~1). */
    default float attackStrengthScale(float partialTicks) { throw new UnsupportedOperationException("attackStrengthScale"); }

    /** 완전 충전까지 틱(바닐라 getCurrentItemAttackStrengthDelay). */
    default float attackStrengthDelay() { throw new UnsupportedOperationException("attackStrengthDelay"); }

    /** 공격 충전을 0 으로(바닐라 resetAttackStrengthTicker). */
    default void resetAttackStrength() { throw new UnsupportedOperationException("resetAttackStrength"); }

    /** 주 손이 왼손인가(클라이언트 설정). */
    default boolean leftHanded() { throw new UnsupportedOperationException("leftHanded"); }

    /** 그 스택이 속한 재사용 대기 묶음(use_cooldown 의 cooldown_group, 없으면 아이템 이름). */
    default String cooldownGroup(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("cooldownGroup"); }

    /** 그 묶음의 남은 재사용 대기 틱(없으면 0). */
    default int groupCooldown(String group) { throw new UnsupportedOperationException("groupCooldown"); }

    /** 그 묶음에 재사용 대기를 건다(클라이언트에 알림). */
    default void setGroupCooldown(String group, int ticks) { throw new UnsupportedOperationException("setGroupCooldown"); }

    /** 탭 목록 순서(Paper getPlayerListOrder). */
    default int playerListOrder() { throw new UnsupportedOperationException("playerListOrder"); }

    default void setPlayerListOrder(int order) { throw new UnsupportedOperationException("setPlayerListOrder"); }

    /** 이 플레이어가 던져 아직 날고 있는 엔더 진주(바닐라 ServerPlayer.getEnderPearls). */
    default java.util.List<org.domi.furnace.api.entity.Entity> enderPearls() { throw new UnsupportedOperationException("enderPearls"); }

    /** 그 아이템의 남은 재사용 대기 틱(없으면 0). itemKey 는 "minecraft:ender_pearl" 꼴. */
    default int itemCooldown(String itemKey) { throw new UnsupportedOperationException("itemCooldown"); }

    /** 재사용 대기를 건다(바닐라 ItemCooldowns.addCooldown — 클라이언트에 알림). 0 이면 지금 틱에 끝난다. */
    default void setItemCooldown(String itemKey, int ticks) { throw new UnsupportedOperationException("setItemCooldown"); }

    /** 그 플레이어만 보는 시간의 기준 어긋남(Paper getPlayerTimeOffset). 기본 0. */
    default long playerTimeOffset() { throw new UnsupportedOperationException("playerTimeOffset"); }

    /** 어긋남이 월드 하루 시간 기준(true)인가, 그날 0시 기준(false)인가(Paper isPlayerTimeRelative). 기본 true. */
    default boolean playerTimeRelative() { throw new UnsupportedOperationException("playerTimeRelative"); }

    /** 그 플레이어가 보는 하루 시간(Paper getPlayerTime). */
    default long playerTime() { throw new UnsupportedOperationException("playerTime"); }

    /** 그 플레이어만의 시간을 정한다(Paper setPlayerTime). 서버가 1초마다 보내는 시간 패킷부터 반영한다. */
    default void setPlayerTime(long offset, boolean relative) { throw new UnsupportedOperationException("setPlayerTime"); }

    /** 그 플레이어만의 날씨(없으면 null — 월드 날씨를 따른다). */
    default PlayerWeather playerWeather() { throw new UnsupportedOperationException("playerWeather"); }

    /** 그 플레이어만의 날씨가 쓰는 비 세기 {지금, 직전 틱}(Paper pluginRainPosition·Previous). */
    default float[] pluginRainPositions() { throw new UnsupportedOperationException("pluginRainPositions"); }

    /** 플러그인이 인벤토리 창의 제작 격자를 바꿨다 — 결과 칸을 다시 셈한다(Paper InventoryMenu.slotsChanged). */
    default void pluginCraftGridChanged() { throw new UnsupportedOperationException("pluginCraftGridChanged"); }

    /**
     * 그 플레이어만의 날씨를 정하고 알린다(Paper setPlayerWeather(type, plugin)).
     * plugin 이 false 이고 이미 날씨가 정해져 있으면 아무것도 하지 않는다.
     */
    default void setPlayerWeather(PlayerWeather type, boolean plugin) { throw new UnsupportedOperationException("setPlayerWeather"); }

    /** 그 플레이어만의 날씨를 없애고 월드 날씨로 돌린다(Paper resetPlayerWeather). */
    default void resetPlayerWeather() { throw new UnsupportedOperationException("resetPlayerWeather"); }

    /** 마지막으로 죽은 곳(칸 좌표, 월드는 차원 키). */
    default java.util.Optional<org.domi.furnace.api.world.Location> lastDeathLocation() { throw new UnsupportedOperationException("lastDeathLocation"); }

    /** null 이면 지운다. 좌표는 칸으로 내림. */
    default void setLastDeathLocation(org.domi.furnace.api.world.Location at) { throw new UnsupportedOperationException("setLastDeathLocation"); }

    /** 엔드 크레딧을 본 적 있는가(바닐라 seenCredits — 저장). */
    default boolean seenCredits() { throw new UnsupportedOperationException("seenCredits"); }

    /** 엔드 크레딧 화면을 보는 중인가(바닐라 {@code ServerPlayer.wonGame} — 저장하지 않는다). */
    default boolean wonGame() { return false; }

    default void setSeenCredits(boolean seen) { throw new UnsupportedOperationException("setSeenCredits"); }

    /** 워든 경고 추적(바닐라 WardenSpawnTracker): 단계 증가 대기 틱. */
    default int wardenWarningCooldown() { throw new UnsupportedOperationException("wardenWarningCooldown"); }

    default void setWardenWarningCooldown(int ticks) { throw new UnsupportedOperationException("setWardenWarningCooldown"); }

    default int wardenTicksSinceLastWarning() { throw new UnsupportedOperationException("wardenTicksSinceLastWarning"); }

    default void setWardenTicksSinceLastWarning(int ticks) { throw new UnsupportedOperationException("setWardenTicksSinceLastWarning"); }

    /** 0~4. */
    default int wardenWarningLevel() { throw new UnsupportedOperationException("wardenWarningLevel"); }

    /** 0~4 로 자른다(바닐라 setWarningLevel). */
    default void setWardenWarningLevel(int level) { throw new UnsupportedOperationException("setWardenWarningLevel"); }

    /** 바닐라 increaseWarningLevel: 대기 0 이면 단계 +1, 경고 뒤 틱 0, 대기 200. */
    default void increaseWardenWarningLevel() { throw new UnsupportedOperationException("increaseWardenWarningLevel"); }

    /** 게임 이벤트 패킷 하나를 이 플레이어에게(event 번호·값은 바닐라 ClientboundGameEventPacket). */
    default void sendGameEvent(int event, float value) { throw new UnsupportedOperationException("sendGameEvent"); }

    /** 마지막 행동(명령·채팅·사용·클릭 등) 시각(ms, System.currentTimeMillis 기준 — 바닐라 lastActionTime). */
    default long lastActionTime() { throw new UnsupportedOperationException("lastActionTime"); }

    default void resetLastActionTime() { throw new UnsupportedOperationException("resetLastActionTime"); }

    /** 클라이언트가 서버 목록 표시를 허락했는가(client_information). */
    default boolean allowsServerListings() { throw new UnsupportedOperationException("allowsServerListings"); }

    /** 마지막으로 보낸 기본 스폰 위치(Paper compassTarget — 칸 좌표, 월드는 그때 차원). 아직 없으면 빈 값. */
    default java.util.Optional<org.domi.furnace.api.world.Location> compassTarget() { throw new UnsupportedOperationException("compassTarget"); }

    /** 기본 스폰 위치 패킷을 보낸다(나침반이 가리키는 곳 — 서버 스폰은 그대로). 좌표는 칸으로 내림, 각도는 yaw. */
    default void sendCompassTarget(int x, int y, int z, float angle) { throw new UnsupportedOperationException("sendCompassTarget"); }

    /** Paper flyingFallDamage: null(정하지 않음 — 비행 가능이면 낙하 피해 없음), true(있음), false(없음). */
    default Boolean flyingFallDamage() { throw new UnsupportedOperationException("flyingFallDamage"); }

    default void setFlyingFallDamage(Boolean value) { throw new UnsupportedOperationException("setFlyingFallDamage"); }

    /** 체력 패킷을 지금 값으로 다시 보낸다(바닐라 ClientboundSetHealthPacket). */
    default void sendHealthUpdate(float health, int food, float saturation) { throw new UnsupportedOperationException("sendHealthUpdate"); }

    /** 경험치 패킷만 보낸다(서버 값은 그대로 — 다음에 바뀌면 덮인다). */
    default void sendExperience(float progress, int total, int level) { throw new UnsupportedOperationException("sendExperience"); }

    boolean isDead();

    /** 클라이언트 언어(client_information). */
    Locale locale();

    /** 클라이언트가 보낸 언어 글자 그대로(client_information, 예: {@code en_us}). {@link #locale()} 은 대소문자를 고쳐 읽는다. */
    default String clientLanguage() { return locale().toString().toLowerCase(Locale.ROOT); }

    /** 클라이언트가 알린 렌더 거리(client_information, 2~32). 아직 모르면 32 다. */
    default int clientViewDistance() { throw new UnsupportedOperationException("clientViewDistance"); }

    /**
     * 이 플레이어의 시야 거리. Paper 1.21.1 Player#getViewDistance 와 같은 값으로, 불러오는 거리 − 2 다.
     * Paper 와 같으므로 기본은 그 월드의 시야 거리 − 1 이다.
     *
     * <p>플러그인 값이 없으면 월드 값에서 나온다. 거리 규칙은 docs/api/view-distance.md.
     */
    default int viewDistance() { throw new UnsupportedOperationException("viewDistance"); }

    /**
     * 이 플레이어만의 시야 거리(Paper setViewDistance). 불러오는 거리는 값 + 1 이다(Paper 처럼 검사 없음 — −2 이하면 월드 값으로 돌린다).
     *
     * <p>월드 값보다 크게(32까지) 정하면 이 플레이어 둘레만 더 불러와 보내고, 작게 정하면 그만큼만 붙잡는다. 시뮬레이션 거리보다 작게는 줄지 않는다.
     * 클라이언트 렌더 거리보다 멀리 보내지는 않는다.
     * <p>보내는 거리가 바뀌면 다음 틱에 청크를 더 보내거나 내린다. 아무 스레드.
     */
    default void setViewDistance(int chunks) { throw new UnsupportedOperationException("setViewDistance"); }

    /** 지금 이 플레이어에게 청크를 보내는 거리. 불러오는 거리, 클라이언트 렌더 거리, 정한 보내는 거리 중 가장 작은 값이며 2 이상이다. */
    default int sendViewDistance() { throw new UnsupportedOperationException("sendViewDistance"); }

    /** 이 플레이어만의 보내는 거리(Paper setSendViewDistance, 음수면 정하지 않음). 불러오는 거리보다 크면 거기까지만 보낸다. 아무 스레드. */
    default void setSendViewDistance(int chunks) { throw new UnsupportedOperationException("setSendViewDistance"); }

    /** {@link #setChunkSendLimit} 로 정한 값(0 = 정하지 않음). */
    default int chunkSendLimit() { throw new UnsupportedOperationException("chunkSendLimit"); }

    /**
     * 이 플레이어에게 한 틱에 보내는 청크 수의 상한(느린 회선·대기실용). 0 이면 서버 설정 그대로다. 서버·클라이언트가 정한 속도보다
     * 빠르게 만들지는 못한다. 접속을 끊으면 잊는다. 아무 스레드.
     */
    default void setChunkSendLimit(int chunksPerTick) { throw new UnsupportedOperationException("setChunkSendLimit"); }

    /** 이 플레이어 둘레에서 블록과 엔티티가 틱하는 거리. 따로 정하지 않았으면 그 월드의 시뮬레이션 거리다. */
    default int simulationDistance() { throw new UnsupportedOperationException("simulationDistance"); }

    /**
     * 이 플레이어만의 시뮬레이션 거리(Paper setSimulationDistance, 음수면 정하지 않음).
     *
     * <p>이 플레이어 둘레에서 블록·엔티티가 틱하고 몹이 나는 범위가 바뀐다. 다른 플레이어의 범위와 겹치는 곳은 넓은 쪽을 따른다.
     * <p>시야 거리보다 크게 정하면 불러오는 거리도 함께 늘어난다(Paper 공식). 아무 스레드.
     */
    default void setSimulationDistance(int chunks) { throw new UnsupportedOperationException("setSimulationDistance"); }

    /** 핑(ms, 탭 목록 값). */
    int ping();

    InetSocketAddress address();

    /**
     * 소켓 상대 주소(연결 그 자체). BungeeCord·Velocity 포워딩이나 PROXY 프로토콜을 쓰면 프록시의 주소이고,
     * {@link #address()} 는 프록시가 알려 준 플레이어 주소다. 포워딩이 없으면 둘이 같다.
     */
    default InetSocketAddress rawAddress() { return address(); }

    /** 사유를 보여 주고 연결을 끊는다. */
    void kick(Text reason);

    /**
     * 원인을 정해 내보낸다(Paper {@code PlayerKickEvent.Cause}). 내보내기 이벤트의 {@code cause()} 가 이 값이다. 기본은 {@link #kick(Text)} 와 같다.
     */
    default void kick(Text reason, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause) { kick(reason); }

    /** 잠 무시(Paper isSleepingIgnored): 켜면 밤 건너뛰기 판정에서 자는 사람으로 센다. */
    default boolean sleepingIgnored() { throw new UnsupportedOperationException("sleepingIgnored"); }

    /** 잠 무시를 켜고 끈다(Paper setSleepingIgnored). 그 차원의 자는 사람 수를 바로 다시 센다. */
    default void setSleepingIgnored(boolean ignored) { throw new UnsupportedOperationException("setSleepingIgnored"); }

    /**
     * 그 침대 칸에서 자게 한다(Paper HumanEntity.sleep). force 면 침대 판정의 문제(낮·멀리·괴물 등)를 무시한다. 이미 자거나 침대가 아니거나
     * 막히면 false. 침대 칸이 이 플레이어와 같은 차원이어야 한다. 플레이어를 가진 region 스레드에서 돈다.
     */
    default java.util.concurrent.CompletableFuture<Boolean> startSleepInBed(org.domi.furnace.api.world.BlockPos pos, boolean force) {
        throw new UnsupportedOperationException("startSleepInBed");
    }

    /** 깨운다(Paper HumanEntity.wakeup): 바로 일어난다. updateLevelList 면 그 차원의 자는 사람 수를 다시 센다. 자고 있지 않으면 아무것도 안 한다. */
    default java.util.concurrent.CompletableFuture<Void> wakeUp(boolean updateLevelList) {
        throw new UnsupportedOperationException("wakeUp");
    }

    /** 든 칸에서 하나(all 이면 전부) 던진다(Paper HumanEntity.dropItem). 던졌으면 true(칸이 비었거나 PlayerDropItemEvent 가 취소하면 false). */
    default java.util.concurrent.CompletableFuture<Boolean> dropSelected(boolean all) {
        throw new UnsupportedOperationException("dropSelected");
    }

    /**
     * stack 을 이 플레이어 자리에서 던진다(인벤토리에서 빼는 일은 부르는 쪽, Paper HumanEntity.dropItem). dropAround 면 사방 아무 쪽,
     * includeThrower 면 던진 사람·통계를 남기고, callEvent 면 PlayerDropItemEvent 를 부른다(취소하면 인벤토리로 돌아가고 null).
     * beforeSpawn 은 월드에 넣기 전, 이벤트 전에 그 아이템 엔티티를 손본다. 던진 것이 없으면 null.
     */
    default java.util.concurrent.CompletableFuture<Entity> dropItem(org.domi.furnace.api.item.ItemStack stack, boolean dropAround, boolean includeThrower,
                                                                    boolean callEvent, java.util.function.Consumer<Entity> beforeSpawn) {
        throw new UnsupportedOperationException("dropItem");
    }

    /** 사망 화면 점수(Paper Player.getDeathScreenScore). */
    default int deathScreenScore() { throw new UnsupportedOperationException("deathScreenScore"); }

    default void setDeathScreenScore(int score) { throw new UnsupportedOperationException("setDeathScreenScore"); }

    /** 어깨에 앉은 몹의 저장 NBT 사본(왼쪽이면 left). 비었으면 빈 묶음(Paper getShoulderEntityLeft/Right 의 원본). */
    default org.domi.furnace.api.nbt.NbtCompound shoulderEntity(boolean left) { throw new UnsupportedOperationException("shoulderEntity"); }

    /** 어깨의 몹 NBT 를 그대로 바꾼다(빈 묶음이면 비움). 들고 온 엔티티를 지우는 일은 호출한 쪽이 한다(Paper setShoulderEntityLeft/Right). */
    default void setShoulderEntity(boolean left, org.domi.furnace.api.nbt.NbtCompound tag) { throw new UnsupportedOperationException("setShoulderEntity"); }

    /** 어깨 몹을 플레이어 자리에 세우고 그 엔티티를 돌려준다(Paper releaseLeft/RightShoulderEntity). 비었거나 못 세우면 null. */
    default CompletableFuture<Entity> releaseShoulderEntity(boolean left) { throw new UnsupportedOperationException("releaseShoulderEntity"); }

    /** 스폰·사라짐·스포너·좀비 지원군·해골 함정 판정에 이 플레이어를 셀지(Paper getAffectsSpawning, 기본 true). */
    default boolean affectsSpawning() { throw new UnsupportedOperationException("affectsSpawning"); }

    default void setAffectsSpawning(boolean affects) { throw new UnsupportedOperationException("setAffectsSpawning"); }

    /** 관전 시점인 엔티티(Paper getSpectatorTarget). 자기 시점이면 null. */
    default Entity spectatorTarget() { throw new UnsupportedOperationException("spectatorTarget"); }

    /**
     * Paper setSpectatorTarget: 관전 시점을 그 엔티티로 옮긴다(null 이면 자기 시점). 바닐라 setCamera 와 같다 — 대상 자리로 보정 텔레포트한 뒤 set_camera,
     * Start/StopSpectatingEntityEvent 가 불리고 취소되면 그대로다. 관전 모드가 아니어도 막지 않는다(Paper 는 호출쪽 CraftPlayer 가 검사한다).
     * 플레이어의 region 스레드에서 처리돼 끝나면 완료된다.
     */
    default CompletableFuture<Void> setSpectatorTarget(Entity target) { throw new UnsupportedOperationException("setSpectatorTarget"); }

    /** 경험치 구슬 줍기 쿨다운 틱(Paper getExpCooldown — 바닐라 takeXpDelay, 구슬을 주우면 2). */
    default int expCooldown() { throw new UnsupportedOperationException("expCooldown"); }

    /** Paper setExpCooldown: 쿨다운을 바꾼다. {@link org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent}(PLUGIN)가 불려 값을 바꿀 수 있다. */
    default void setExpCooldown(int ticks) { throw new UnsupportedOperationException("setExpCooldown"); }

    /**
     * 바라보게 하기(Paper lookAt, 바닐라 ServerPlayer.lookAt): 서버 회전을 (x,y,z) 쪽으로 돌리고 클라이언트에 player_look_at 을 보낸다.
     * eyes 는 바라보는 쪽 기준이 눈인지(아니면 발). entityId 가 0 이상이면 클라이언트가 그 엔티티(entityEyes 면 눈)를 따라 바라본다.
     */
    default void lookAt(double x, double y, double z, boolean eyes, int entityId, boolean entityEyes) {
        throw new UnsupportedOperationException("lookAt");
    }

    /** 체력 비율: 하트 표시를 이 값(최대 체력 대신)으로 비례해 보낸다(Paper getHealthScale, 기본 20). 서버 체력은 그대로다. */
    default double healthScale() { throw new UnsupportedOperationException("healthScale"); }

    /** 체력 비율을 쓰는가(Paper isHealthScaled). */
    default boolean isHealthScaled() { throw new UnsupportedOperationException("isHealthScaled"); }

    /** 체력 비율 값을 정하고 켠다(Paper setHealthScale). 속성·체력 패킷을 바로 다시 보낸다. 0 이하면 IllegalArgumentException. */
    default void setHealthScale(double scale) { throw new UnsupportedOperationException("setHealthScale"); }

    /** 체력 비율 표시를 지금 상태로 다시 보낸다(Paper updateScaledHealth): 최대 체력 속성(비율이면 비율 값)을 포함한 속성 묶음과 체력 패킷. */
    default void updateScaledHealth() { throw new UnsupportedOperationException("updateScaledHealth"); }

    /** 체력 비율을 켜고 끈다(Paper setHealthScaled). 바뀌면 속성·체력 패킷을 바로 다시 보낸다. */
    default void setHealthScaled(boolean scaled) { throw new UnsupportedOperationException("setHealthScaled"); }

    /** 클라이언트가 보낸 보이는 스킨 부위 비트(client_information 의 displayed skin parts, 모르면 0). */
    default int skinParts() { throw new UnsupportedOperationException("skinParts"); }

    /** 클라이언트 채팅 색 사용(client_information chat colors). */
    default boolean chatColorsEnabled() { throw new UnsupportedOperationException("chatColorsEnabled"); }

    /** 클라이언트 채팅 표시 설정 이름: "FULL" | "SYSTEM" | "HIDDEN"(바닐라 ChatVisiblity). */
    default String chatVisibility() { throw new UnsupportedOperationException("chatVisibility"); }

    /**
     * 클라이언트 설정(ClientInformation)을 서버 상태에 적용한다 — 접속·설정 패킷이 하는 것과 같다(바닐라 ServerPlayer#updateOptions 의 상태 부분).
     * chatVisibility 0 전부·1 시스템만·2 숨김, mainHand 0 왼손·1 오른손, particleStatus 0 전부·1 줄임·2 최소. 주인 스레드로 넘겨 처리하고 기다린다.
     */
    default void applyClientInformation(String locale, int viewDistance, int chatVisibility, boolean chatColors, int skinParts, int mainHand,
                                        boolean textFiltering, boolean allowsListing, int particleStatus) {
        throw new UnsupportedOperationException("applyClientInformation");
    }

    /** 클라이언트 텍스트 필터링 사용(client_information). */
    default boolean textFilteringEnabled() { throw new UnsupportedOperationException("textFilteringEnabled"); }

    /** 클라이언트 입자 설정: 0 전부, 1 줄임, 2 최소(client_information). */
    default int particleStatus() { throw new UnsupportedOperationException("particleStatus"); }

    /** PROXY 프로토콜(HAProxy) 머리를 받았을 때 그 프록시 쪽(소켓 상대) 주소, 아니면 null(Paper getHAProxyAddress). */
    default java.net.InetSocketAddress haProxyAddress() { throw new UnsupportedOperationException("haProxyAddress"); }

    /**
     * 이 플레이어가 그 글을 친 것처럼 처리한다(Paper Player.chat): '/' 로 시작하면 명령, 아니면 서명 없는 채팅으로 방송한다(채팅 이벤트 포함).
     * 빈 글이거나 이 플레이어의 채팅 설정이 숨김이면 아무것도 안 한다. 채팅은 채팅 순서에 줄을 서고 이 호출은 기다리지 않는다.
     */
    default void chat(String message) { throw new UnsupportedOperationException("chat"); }

    /**
     * 이 플레이어의 채팅 입력을 가로챈다(Bukkit Conversation 처럼 플러그인이 다음 채팅 줄을 대답으로 받을 때).
     *
     * <p>handler 가 있으면 그 채팅 줄은 채팅으로 처리되지 않는다. {@code AsyncChatEvent}, 방송, 콘솔 로그 없이 handler 가 원문을 받는다.
     * <p>handler 는 전역 스레드에서 그 플레이어의 채팅 순서대로 불린다. 무거운 일은 스케줄러로 넘긴다. 빈 줄은 오지 않는다.
     * <p>명령({@code /...})은 가로채지 않는다. null 이면 푼다. 퇴장하면 저절로 풀린다. 마지막에 정한 handler 하나만 쓴다.
     */
    default void chatInputHandler(java.util.function.Consumer<String> handler) { throw new UnsupportedOperationException("chatInputHandler"); }

    /** 이 플레이어의 연결(접속 단계 이벤트와 같은 객체·같은 id). */
    org.domi.furnace.api.net.PlayerConnection connection();

    /** 클라이언트가 minecraft:brand 로 알린 이름(예: "vanilla"). 아직 모르면 null. */
    String clientBrand();

    /**
     * 플러그인 채널로 바이트를 보낸다(play 단계 custom_payload). 채널은 "네임스페이스:이름" 소문자 형식이고, 본문은 최대 1048576바이트다.
     * 어느 스레드에서 불러도 된다. 접속이 끊겼으면 아무 일도 없다.
     */
    void sendPluginMessage(String channel, byte[] data);

    /**
     * 이 플레이어의 채팅 창에서 그 서명의 메시지를 지운다(delete_chat, Paper Player.deleteMessage).
     * 서명은 AsyncChatEvent.signature() 의 256바이트다.
     *
     * <p>바닐라 서버는 이 패킷을 쓰지 않는다. 클라이언트가 그 메시지를 받지 않았으면 아무 일도 없다.
     */
    void deleteChatMessage(byte[] signature);

    /**
     * 패킷을 보낸다(Furnace.server().packets().send 와 같다). 어느 스레드에서 불러도 된다. 접속이 끊겼으면 아무 일도 없다.
     * 서버 상태는 바뀌지 않고, 이 플레이어 화면에만 보인다.
     */
    default void sendPacket(org.domi.furnace.api.packet.ClientboundPacket packet) {
        org.domi.furnace.api.Furnace.server().packets().send(this, packet);
    }

    /**
     * 여러 패킷을 번들 하나로 보낸다(Furnace.server().packets().sendBundle 과 같다).
     * 클라이언트가 한 프레임에 함께 처리하므로 깜박임이 없다.
     *
     * <p>예) player.sendPacketBundle(addEntity, entityData, equipment);
     */
    default void sendPacketBundle(org.domi.furnace.api.packet.ClientboundPacket... packets) {
        org.domi.furnace.api.Furnace.server().packets().sendBundle(this, java.util.List.of(packets));
    }

    /** 클라이언트가 minecraft:register 로 듣겠다고 알린 채널(사본). 바닐라 클라이언트는 비어 있다. */
    java.util.Set<String> listeningPluginChannels();

    /**
     * 클라이언트가 직접 알리지 않아도 듣는 채널로 넣는다(Bukkit CraftPlayer.addChannel). 새로 들어갔으면 PlayerChannelEvent 를 부르고 true.
     * 채널이 이미 128개거나 이름이 잘못됐으면(':' 없음·대문자) IllegalArgumentException.
     *
     * <p>예) player.addListeningPluginChannel("mymod:hello");
     */
    boolean addListeningPluginChannel(String channel);

    /** 듣는 채널에서 뺀다. 있던 것이면 PlayerChannelEvent 를 부르고 true. */
    boolean removeListeningPluginChannel(String channel);

    /** 이 플레이어로서 명령을 실행 큐에 넣는다(앞의 '/' 는 없어도 된다). 접수 여부를 돌려주며, 실행 결과는 나중에 정해진다. */
    boolean performCommand(String command);

    /**
     * 메뉴 화면을 연다. 열려 있던 다른 화면은 닫힌다. 어느 스레드에서 불러도 되며, 실제 동작은 듣는 플러그인이 있으면 그 플레이어 region 의 틱 스레드, 없으면 연결 스레드에서 이뤄진다.
     * InventoryOpenEvent 가 취소되면 열리지 않는다.
     */
    default void openMenu(org.domi.furnace.api.menu.Menu menu) { throw new UnsupportedOperationException("this player cannot open menus"); }

    /**
     * 주민·떠돌이 상인과 거래하는 창을 연다(Bukkit HumanEntity#openMerchant). 다른 사람이 거래 중이면 force 가 아닐 때 false(열지 않음),
     * force 면 그 사람의 창을 닫고 연다. 어느 스레드에서 불러도 되며 실제 열기는 openMenu 와 같은 스레드에서 이뤄진다(InventoryOpenEvent 가 취소되면 열리지 않는다).
     */
    default boolean openMerchant(Merchant merchant, boolean force) { throw new UnsupportedOperationException("this player cannot open merchant windows"); }

    /** 플러그인 상인의 거래 창을 연다. 규칙은 {@link #openMerchant(Merchant, boolean)} 와 같다. */
    default boolean openMerchant(CustomMerchant merchant, boolean force) { throw new UnsupportedOperationException("this player cannot open merchant windows"); }

    /** 지금 열린 거래 창의 상대 상인(거래 창이 아니면 null). */
    default org.domi.furnace.api.inventory.MerchantLink openMerchantLink() { return null; }

    /**
     * 블록에 매인 바닐라 작업 창(제작대·모루·베틀·숫돌·석재 절단기·지도 제작대·대장장이 작업대·마법 부여대)을 (x,y,z) 칸 것으로 연다
     * (Paper HumanEntity#openWorkbench 등). 열려 있던 화면은 닫힌다. 실제 동작은 openMenu 와 같은 스레드에서 이뤄지며, 결과는 열렸는지(false 면
     * InventoryOpenEvent 가 취소했다)다. {@code force} 면 그 칸에 그 블록이 없어도, 멀어도 창이 유지된다. 어느 스레드에서든 부를 수 있다.
     */
    default java.util.concurrent.CompletableFuture<Boolean> openBlockMenu(org.domi.furnace.api.menu.BlockMenu kind, int x, int y, int z, boolean force) {
        return openBlockMenu(kind, x, y, z, force, null);
    }

    /** 위와 같고 {@code title} 이 null 이 아니면 그 제목으로 연다(Paper MenuType#create 의 제목). null 이면 그 창의 기본 제목. */
    default java.util.concurrent.CompletableFuture<Boolean> openBlockMenu(org.domi.furnace.api.menu.BlockMenu kind, int x, int y, int z, boolean force,
            org.domi.furnace.api.text.Text title) {
        throw new UnsupportedOperationException("openBlockMenu");
    }

    /** 커서에 든 아이템(창에서 집은 것). 열린 창이 없으면 인벤토리 창의 커서. 없으면 {@link org.domi.furnace.api.item.ItemStack#EMPTY}. 어느 스레드에서든. */
    default org.domi.furnace.api.item.ItemStack cursorItem() { throw new UnsupportedOperationException("cursorItem"); }

    /** 커서에 든 아이템을 바꾸고 클라이언트에 바로 알린다(Paper setItemOnCursor). null 이나 빈 스택이면 비운다. 어느 스레드에서든. */
    default void setCursorItem(org.domi.furnace.api.item.ItemStack item) { throw new UnsupportedOperationException("setCursorItem"); }

    /** 열린 메뉴 화면이 이 플레이어의 것이면 닫는다. 다른 화면이면 건드리지 않는다. */
    default void closeMenu() {}

    /** 지금 보고 있는 메뉴, 없으면 null. */
    default org.domi.furnace.api.menu.Menu currentMenu() { return null; }

    /**
     * 이 사람에게 열린(또는 openMenu 로 여는 중인) 메뉴 창의 제목만 바꾼다. Paper InventoryView#setTitle 과 같다.
     *
     * <p>Menu 의 제목은 바뀌지 않으므로 같은 메뉴를 보는 다른 사람은 그대로다.
     * <p>창을 닫으면 이 제목은 사라지고, 다시 열면 Menu 제목이 나온다. 바꾼 동안에는 Menu#setTitle 보다 이 값이 우선한다.
     * <p>열린 메뉴가 없으면 아무것도 하지 않는다. 어느 스레드에서든 부를 수 있다.
     */
    default void retitleMenu(org.domi.furnace.api.text.Text title) {}

    /** 이 사람이 menu 를 열고 있으면(여는 중 포함) 그 사람 화면의 제목을 돌려준다(retitleMenu 값, 없으면 Menu 제목). 아니면 null. */
    default org.domi.furnace.api.text.Text menuTitle(org.domi.furnace.api.menu.Menu menu) {
        return menu != null && menu == currentMenu() ? menu.title() : null;
    }

    /** 열려 있는 화면(상자·제작대·메뉴 등 어떤 창이든)을 닫아 플레이어 인벤토리만 보이는 상태로 만든다. 연결 스레드에서 이뤄진다. */
    default void closeContainer() {}

    /**
     * 지금 열린 화면의 종류 키(InventorySnapshot#type 과 같은 이름. minecraft:chest, minecraft:crafting 등).
     * 열린 화면이 없으면(플레이어 인벤토리만 보이면) null. 읽는 순간의 값이다.
     */
    default String openContainerType() { return null; }

    /** 지금 열린 블록 창(제작대·모루 등)이 매인 블록 자리. 블록에 매이지 않은 창이거나 열린 창이 없으면 null. */
    default org.domi.furnace.api.world.BlockPos openContainerPos() { return null; }

    /** 열린 블록 창(제작대·모루 등)의 제목 번역 키(container.crafting 등). 모르거나 열린 창이 없으면 null. */
    default String openContainerTitleKey() { return null; }

    /** 열린 블록 창이 플러그인이 정한 제목으로 열렸으면 그 제목(아니면 null — 기본 제목은 {@link #openContainerTitleKey}). */
    default org.domi.furnace.api.text.Text openContainerTitle() { return null; }

    /** 이 플레이어에게서 그 엔티티(플레이어 포함)를 숨긴다. {@link EntityViews#hide} 를 본다. */
    default void hideEntity(org.domi.furnace.api.plugin.FurnacePlugin plugin, Entity target) {
        org.domi.furnace.api.Furnace.server().entityViews().hide(plugin, this, target);
    }

    /** 숨겼던 엔티티를 다시 보이게 한다. {@link EntityViews#show} 를 본다. */
    default void showEntity(org.domi.furnace.api.plugin.FurnacePlugin plugin, Entity target) {
        org.domi.furnace.api.Furnace.server().entityViews().show(plugin, this, target);
    }

    /** 규칙상 그 엔티티를 볼 수 있는가. {@link EntityViews#canSee} 를 본다. */
    default boolean canSee(Entity target) { return org.domi.furnace.api.Furnace.server().entityViews().canSee(this, target); }

    /** 플레이어 인벤토리 핸들(비동기 접근). */
    Inventory inventory();

    /** 엔더 상자 인벤토리 핸들(27칸, 어느 엔더 상자를 열든 같은 칸). 지원하지 않는 구현은 UnsupportedOperationException. */
    default Inventory enderChest() { throw new UnsupportedOperationException("enderChest"); }

    /**
     * owner 의 엔더 인벤토리를 상자 창("Ender Chest")으로 이 사람에게 연다(Bukkit openInventory(owner.getEnderChest())). 블록이 없으므로
     * 뚜껑·소리·거리 검사는 없다. 어느 스레드에서든.
     */
    default void openEnderChest(Player owner) { throw new UnsupportedOperationException("openEnderChest"); }

    /**
     * 이 월드 (x,y,z) 칸 용기의 창을 플러그인이 연다(Bukkit openInventory(상자 인벤토리)). 잠금·막힘·거리를 보지 않고, 용기가 사라지거나
     * 청크가 내려가면 닫힌다. 큰 상자는 두 칸을 합쳐 연다. 어느 스레드에서든.
     */
    default void openStorage(int x, int y, int z) { throw new UnsupportedOperationException("openStorage"); }

    /**
     * target 의 주 인벤토리 36칸(첫 줄 핫바)을 상자 창으로 연다(Bukkit openInventory(target.getInventory())). 두 사람이 같은 칸을 만지며, target 이
     * 나가면 더 만질 수 없다. 어느 스레드에서든.
     */
    default void openInventoryOf(Player target) { throw new UnsupportedOperationException("openInventoryOf"); }

    /**
     * 칸을 가진 엔티티(상자·깔때기 수레, 상자 배, 말·라마)의 창을 연다. 칸이 없는 엔티티면 false. 그 엔티티를 가진 스레드에서 부른다.
     * 멀어지면 닫힌다.
     */
    default boolean openStorage(Entity container) { return false; }

    /** 마지막으로 연(여는 중인) 엔더 상자 창의 인벤토리 주인. 엔더 상자 창을 연 적이 없으면 null. */
    default Player enderChestViewOwner() { return null; }

    /** 지금 고른 단축 칸(0..8). 어느 스레드에서든 읽을 수 있다. 구현이 없으면 UnsupportedOperationException 을 던진다. */
    default int heldSlot() { throw new UnsupportedOperationException("heldSlot"); }

    /**
     * 단축 칸 선택을 바꾸고 클라이언트에도 알린다. 소유 스레드에서 실행되며, 이미 그 스레드면 곧바로 끝난다.
     * 0..8 밖이면 IllegalArgumentException 으로 완료한다.
     */
    default CompletableFuture<Void> setHeldSlot(int slot) { return CompletableFuture.failedFuture(new UnsupportedOperationException("setHeldSlot")); }

    /**
     * 이 서명된 책의 화면을 연다. 주 손 칸을 잠깐 이 책으로 보이고 열기 패킷을 보낸 뒤 원래 칸으로 되돌린다 — 인벤토리는 바뀌지 않는다
     * (Paper Player.openBook(ItemStack) 과 같은 결과). 소유 스레드에서 보내며, 접속이 없으면 아무 일도 없다.
     */
    default void openBook(org.domi.furnace.api.item.ItemStack book) { throw new UnsupportedOperationException("openBook"); }

    @Override
    default String type() { return "minecraft:player"; }

    @Override
    default Text customName() { return null; }

    @Override
    default boolean isValid() { return isOnline(); }

    /** 플레이어 핸들은 항상 최신 값을 읽으므로 자기 자신을 돌려준다. */
    @Override
    default CompletableFuture<Player> refresh() { return CompletableFuture.completedFuture(this); }

    @Override
    default CompletableFuture<Void> updateHealth(float health) {
        setHealth(health);
        return CompletableFuture.completedFuture(null);
    }

    // ------------------------------------------------------------------ 상태 효과 (플레이어는 상태 손잡이가 없어 핸들이 직접 준다)

    /** 지금 걸린 상태 효과(잠금 안에서 뜬 사본). 어느 스레드에서나 읽는다. */
    default List<MobEffect> effects() { throw new UnsupportedOperationException("effects"); }

    /**
     * 바닐라 addEffect 를 소유 스레드에서 한다. 새로 걸렸거나 더 센 쪽으로 바뀌었으면 true 로 완료(이미 같거나 약하면 false, 죽은 플레이어도 false).
     * 지금 이 스레드가 소유 스레드면 부르는 자리에서 끝난 채로 돌아온다.
     */
    default CompletableFuture<Boolean> addEffect(MobEffect effect) { return CompletableFuture.failedFuture(new UnsupportedOperationException("addEffect")); }

    /** 그 종류를 걷는다(소유 스레드). 있었으면 true. 종류 키는 {@code minecraft:speed} 꼴(네임스페이스를 빼도 된다). */
    default CompletableFuture<Boolean> removeEffect(String type) { return CompletableFuture.failedFuture(new UnsupportedOperationException("removeEffect")); }

    /** 모든 효과를 걷는다(소유 스레드). 지운 개수(EntityPotionEffectEvent 로 취소된 효과는 남고 세지 않는다). */
    default CompletableFuture<Integer> clearEffects() { return CompletableFuture.failedFuture(new UnsupportedOperationException("clearEffects")); }

    /** {@link #addEffect(MobEffect)} 를 그 원인으로 한다(이 세 메서드의 원인 없는 꼴은 PLUGIN). 호환 계층이 NMS 호출의 원인을 넘길 때 쓴다. */
    default CompletableFuture<Boolean> addEffect(MobEffect effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) { return addEffect(effect); }

    /** {@link #removeEffect(String)} 를 그 원인으로 한다. */
    default CompletableFuture<Boolean> removeEffect(String type, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) { return removeEffect(type); }

    /** {@link #clearEffects()} 를 그 원인으로 한다. */
    default CompletableFuture<Integer> clearEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) { return clearEffects(); }

    /** 플레이어 인벤토리. */
    @Override
    default CompletableFuture<Optional<Inventory>> container() { return CompletableFuture.completedFuture(Optional.of(inventory())); }

    @Override
    default CompletableFuture<Boolean> remove() {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("a player cannot be removed - use kick"));
    }

    // ------------------------------------------------------------------ 레시피 북

    /**
     * 레시피 키(minecraft:oak_planks 처럼 레지스트리에 있는 것)를 레시피 북에 배우게 한다(/recipe give 와 같다).
     * 모르는 키와 특수 레시피는 건너뛴다. 새로 배운 수로 완료하며, 플레이어를 가진 region 스레드에서 실행된다.
     */
    default CompletableFuture<Integer> discoverRecipes(java.util.Collection<String> keys) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("discoverRecipes"));
    }

    /**
     * 클라이언트에 이미 보낸 청크 키 전부(Paper getSentChunkKeys). 키는 {@code (x & 0xFFFFFFFFL) | (z & 0xFFFFFFFFL) << 32}.
     * 보내려고 대기열에 올렸지만 아직 안 보낸 청크는 뺀다. 아무 스레드에서나 부를 수 있고 기다리지 않는다.
     */
    default java.util.Set<Long> sentChunkKeys() { throw new UnsupportedOperationException("sentChunkKeys"); }

    /** 그 청크를 클라이언트에 이미 보냈는가(Paper isChunkSent). 아무 스레드에서나 부를 수 있고 기다리지 않는다. */
    default boolean hasSentChunk(int chunkX, int chunkZ) { return sentChunkKeys().contains((chunkX & 0xFFFFFFFFL) | ((chunkZ & 0xFFFFFFFFL) << 32)); }

    /** 이 플레이어가 던져 둔 낚시찌의 UUID, 없으면 null(Paper getFishHook). */
    default java.util.UUID fishHook() { return null; }

    /** 레시피 북에 있는 레시피 키 전부(Paper getDiscoveredRecipes). */
    default java.util.Set<String> discoveredRecipes() { throw new UnsupportedOperationException("discoveredRecipes"); }

    /** 레시피 북에서 잊게 한다(/recipe take 와 같다). 잊은 수로 완료한다. */
    default CompletableFuture<Integer> undiscoverRecipes(java.util.Collection<String> keys) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("undiscoverRecipes"));
    }

    /** 지금 레시피 북에 있는가(최근 값). */
    default boolean hasDiscoveredRecipe(String key) { return false; }

    /** 레시피 책 설정: type 은 0 제작·1 화로·2 용광로·3 훈연기(바닐라 RecipeBookType 순서). */
    default boolean recipeBookOpen(int type) { throw new UnsupportedOperationException("recipeBookOpen"); }
    default boolean recipeBookFiltering(int type) { throw new UnsupportedOperationException("recipeBookFiltering"); }
    default void setRecipeBookSetting(int type, boolean open, boolean filtering) { throw new UnsupportedOperationException("setRecipeBookSetting"); }

    /** 레시피 책 강조(새 레시피 표시) 목록. */
    default boolean recipeWillHighlight(String key) { return false; }
    default java.util.Set<String> recipeHighlights() { throw new UnsupportedOperationException("recipeHighlights"); }
    default void addRecipeHighlight(String key) { throw new UnsupportedOperationException("addRecipeHighlight"); }
    default void removeRecipeHighlight(String key) { throw new UnsupportedOperationException("removeRecipeHighlight"); }

    /** 바닐라 ServerRecipeBook.toNbt / fromNbt(아는 레시피를 지우지 않고 더한다, 모르는 레시피는 오류를 남기고 버린다). */
    default org.domi.furnace.api.nbt.NbtCompound recipeBookNbt() { throw new UnsupportedOperationException("recipeBookNbt"); }
    default void loadRecipeBookNbt(org.domi.furnace.api.nbt.NbtCompound tag) { throw new UnsupportedOperationException("loadRecipeBookNbt"); }

    /** 피해를 받지 않는가(NBT Invulnerable). 창조 모드 플레이어의 공격과 /kill 은 여전히 닿는다. 어느 스레드에서나 부른다. */
    default boolean isInvulnerable() { throw new UnsupportedOperationException("isInvulnerable"); }

    default void setInvulnerable(boolean invulnerable) { throw new UnsupportedOperationException("setInvulnerable"); }

    /** 발광 표시(NBT Glowing). 발광 효과와는 별개다. */
    default boolean hasGlowingTag() { throw new UnsupportedOperationException("hasGlowingTag"); }

    /** 지금 발광하는가(표시나 발광 효과). */
    default boolean isGlowing() { throw new UnsupportedOperationException("isGlowing"); }

    default void setGlowingTag(boolean glowing) { throw new UnsupportedOperationException("setGlowingTag"); }

    /** 소리를 내지 않는가(NBT Silent). 어느 스레드에서나 읽고 쓴다. 아래 두 표시도 같다. */
    default boolean isSilent() { throw new UnsupportedOperationException("isSilent"); }

    default void setSilent(boolean silent) { throw new UnsupportedOperationException("setSilent"); }

    /** 중력을 받지 않는가(NBT NoGravity). 플레이어의 움직임은 클라이언트가 이 값을 보고 계산한다. */
    default boolean isNoGravity() { throw new UnsupportedOperationException("isNoGravity"); }

    default void setNoGravity(boolean noGravity) { throw new UnsupportedOperationException("setNoGravity"); }

    /** 이름이 늘 보이는 표시(NBT CustomNameVisible). 플레이어 이름은 이 값과 관계없이 보인다. */
    default boolean isCustomNameVisible() { throw new UnsupportedOperationException("isCustomNameVisible"); }

    default void setCustomNameVisible(boolean visible) { throw new UnsupportedOperationException("setCustomNameVisible"); }

    /** 남은 불 틱(바닐라 Entity.getRemainingFireTicks). */
    default int fireTicks() { throw new UnsupportedOperationException("fireTicks"); }

    /** 남은 불 틱을 그대로 넣는다(바닐라 setRemainingFireTicks). */
    default void setFireTicks(int ticks) { throw new UnsupportedOperationException("setFireTicks"); }

    /** 명령 태그(/tag, NBT Tags)의 지금 사본. */
    default java.util.Set<String> tags() { throw new UnsupportedOperationException("tags"); }

    /** 태그를 붙인다(이미 있거나 1024 개면 false). */
    default boolean addTag(String tag) { throw new UnsupportedOperationException("addTag"); }

    /** 태그를 뗀다. 있었으면 true. */
    default boolean removeTag(String tag) { throw new UnsupportedOperationException("removeTag"); }

    // ---- 겉날개 가속·회전 공격

    /** 마지막으로 맞은 방향(도)을 넣는다(바닐라 Player.hurtDir). 클라이언트로는 보내지 않는다. */
    default void setHurtDirection(float direction) { throw new UnsupportedOperationException("setHurtDirection"); }

    /**
     * 폭죽 로켓을 몸에 붙여 쏜다(Paper fireworkBoost). 겉날개로 날고 있으면 가속한다. 아이템은 줄지 않고 PlayerElytraBoostEvent 는 나지 않는다.
     * 플레이어를 가진 region 스레드에서만 부른다.
     *
     * @return 쏜 폭죽, 스폰 이벤트가 취소됐으면 빈 값
     * @throws IllegalArgumentException firework_rocket 이 아닐 때
     */
    default java.util.Optional<Entity> fireworkBoost(org.domi.furnace.api.item.ItemStack firework) { throw new UnsupportedOperationException("fireworkBoost"); }

    /**
     * 급류 회전 공격을 시작한다(바닐라 startAutoSpinAttack): ticks 틱 동안 돌며 처음 닿은 생물을 damage 로 때린다. 앞으로 나아가게 하지는 않는다.
     *
     * @param weapon 때릴 때 쓰는 무기(마법 부여가 피해에 더해진다). 없으면 빈 아이템
     */
    default void startSpinAttack(int ticks, float damage, org.domi.furnace.api.item.ItemStack weapon) { throw new UnsupportedOperationException("startSpinAttack"); }
}
