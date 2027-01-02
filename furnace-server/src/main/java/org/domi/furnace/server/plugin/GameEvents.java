// 서버 게임 코드가 플러그인 이벤트를 부르는 좁은 입구. 기본(NONE)은 아무것도 하지 않고 모두 허용한다.
// 엔티티·Region 코드는 플러그인 구현을 모르고 LevelServices.gameEvents() 로만 접근한다. 호출 지점은 "허가 여부" 한 줄이다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.menu.AbstractContainerMenu;
import org.domi.furnace.server.menu.ClickType;

public interface GameEvents {

    GameEvents NONE = new GameEvents() {
        @Override public boolean wantsBlockPhysics() { return false; }
    };

    /**
     * 피해 직전 — 돌려주는 값이 새 피해량, 음수면 취소. 소유 region 스레드에서.
     * causing·direct 는 책임자·직접 맞힌 것(없으면 null) — 원인 사슬은 구독자가 있을 때만 만든다.
     */
    default float entityDamage(LivingEntity e, String cause, float amount, org.domi.furnace.server.entity.Rider causing,
                               org.domi.furnace.server.entity.Rider direct) { return amount; }

    /** 플레이어판 entityDamage. */
    default float playerDamage(Player p, String cause, float amount, org.domi.furnace.server.entity.Rider causing,
                               org.domi.furnace.server.entity.Rider direct) { return amount; }

    /**
     * 생물이 아닌 엔티티 피해 이벤트(Paper CraftEventFactory.callNonLivingEntityDamageEvent — 떨어진 아이템·끝 수정·셜커 탄환·액자·갑옷 거치대·상호작용
     * 엔티티·튕겨 낸 투사체). 단계는 BASE 하나. 처리기 뒤 피해를 돌려주고 취소면 NaN. startCancelled 면 처음부터 취소된 채로 부른다.
     */
    default float nonLivingDamage(org.domi.furnace.server.entity.Entity e, String cause, float amount, org.domi.furnace.server.entity.Rider causing,
                                  org.domi.furnace.server.entity.Rider direct, boolean startCancelled) {
        return startCancelled ? Float.NaN : amount;
    }

    /** EntityCombustEvent 구독자가 있는가. */
    default boolean wantsCombust() { return false; }

    /**
     * Paper EntityCombustEvent(블록이면 ByBlock, 불붙인 엔티티가 있으면 ByEntity): 불붙일 초를 돌려주고 취소면 NaN.
     * combuster·block 은 없으면 null. byBlock 이면 칸이 없어도 블록 쪽이다.
     */
    default float entityCombust(org.domi.furnace.server.entity.Rider target, float seconds, org.domi.furnace.server.entity.Rider combuster,
                                org.domi.furnace.server.block.Pos block, boolean byBlock) {
        return seconds;
    }

    /** EntityDamageEvent 구독자가 있는가. */
    default boolean wantsEntityDamage() { return false; }

    /**
     * 생물 피해 이벤트. m 은 서버가 Paper 식으로 채운 처음 단계 값 8칸(DamagePreview 칸 순서) — 처리기가 정한 최종 값을 그 배열에 적는다.
     * 취소면 false. 기본은 단계 없는 entityDamage 를 불러 바뀐 원본 피해를 Paper setDamage(double) 처럼 단계에 옮긴다(시험용 구현이 그쪽만 덮어써도 된다).
     */
    default boolean entityDamage(LivingEntity e, String cause, org.domi.furnace.server.entity.Rider causing,
                                 org.domi.furnace.server.entity.Rider direct, org.domi.furnace.server.entity.damage.ServerDamagePreview preview, double[] m) {
        return movedBase(preview, m, entityDamage(e, cause, (float) m[org.domi.furnace.api.event.entity.DamagePreview.BASE], causing, direct));
    }

    /** 플레이어판 단계 값 entityDamage. */
    default boolean playerDamage(Player p, String cause, org.domi.furnace.server.entity.Rider causing,
                                 org.domi.furnace.server.entity.Rider direct, org.domi.furnace.server.entity.damage.ServerDamagePreview preview, double[] m) {
        return movedBase(preview, m, playerDamage(p, cause, (float) m[org.domi.furnace.api.event.entity.DamagePreview.BASE], causing, direct));
    }

    private static boolean movedBase(org.domi.furnace.server.entity.damage.ServerDamagePreview preview, double[] m, float r) {
        if (r < 0.0F) return false;
        if (r != (float) m[org.domi.furnace.api.event.entity.DamagePreview.BASE]) org.domi.furnace.api.event.entity.DamagePreview.rebase(preview, m, r);
        return true;
    }

    /**
     * 원인 사슬(B4)을 엔티티에 적어 둘까 — 원인을 담는 이벤트(폭발·피해·스폰)를 받는 처리기가 있을 때만 참.
     * 거짓이면 호출하는 쪽은 사슬을 만들지 않는다(비용 0).
     */
    default boolean tracksCause() { return false; }

    /**
     * EntityDamageCalculateEvent 구독자가 있는가 — 없으면 호출하는 쪽이 바닐라 계산을 그대로 한다(규칙 객체를 만들지 않는다).
     */
    default boolean wantsDamageCalc() { return false; }

    /** 피해 계산 단계 이벤트를 부른다(몹 등). wantsDamageCalc 가 참일 때만. 돌려준 이벤트의 단계 값이 계산 결과다. */
    default org.domi.furnace.api.event.entity.EntityDamageCalculateEvent entityDamageCalc(LivingEntity e, String cause,
            org.domi.furnace.server.entity.Rider causing, org.domi.furnace.server.entity.Rider direct, float base, float absorption,
            org.domi.furnace.api.event.entity.DamageRules rules) { return null; }

    /** 플레이어판 entityDamageCalc. */
    default org.domi.furnace.api.event.entity.EntityDamageCalculateEvent playerDamageCalc(Player p, String cause,
            org.domi.furnace.server.entity.Rider causing, org.domi.furnace.server.entity.Rider direct, float base, float absorption,
            org.domi.furnace.api.event.entity.DamageRules rules) { return null; }

    /** 몹 사망 이벤트(EntityDeathEvent) 구독자가 있는가 — 거짓이면 LivingEntity.die 는 바닐라 순서 그대로 드롭을 바로 던진다(비용 0). */
    default boolean wantsEntityDeath() { return false; }

    /** PlayerCriticalHitEvent: 치명타면 배율, 아니면 NaN. 처리기가 없으면 바닐라 그대로. */
    default float criticalHit(Player p, org.domi.furnace.server.entity.Targetable target, boolean vanilla) { return vanilla ? 1.5F : Float.NaN; }

    default boolean wantsDeathDrops() { return false; }

    /** DeathDropsSpawnedEvent: 죽으면서 월드에 나온 아이템 개체. 죽은 자리를 가진 region 스레드. */
    default void deathDrops(org.domi.furnace.server.entity.Rider victim, java.util.List<org.domi.furnace.server.entity.ItemEntity> items) {}

    /**
     * 몹 사망 이벤트 결과. drops 의 원래 항목은 넘긴 스택 객체 그대로다(부른 쪽이 신원으로 이미 만든 아이템 엔티티와 짝짓는다).
     * cancelled 면 죽지 않고 체력을 reviveHealth 로 둔다.
     */
    record EntityDeathOutcome(boolean cancelled, float reviveHealth, java.util.List<ItemStack> drops, int droppedExp,
                              org.domi.furnace.api.event.entity.DeathSound sound) {}

    /** 몹 사망 이벤트. wantsEntityDeath 가 참일 때 소유 region 스레드에서 die 가 부른다. drops 는 나올 아이템, droppedExp 는 낼 경험치, killing 은 죽인 피해, sound 는 낼 소리. */
    default EntityDeathOutcome entityDeath(LivingEntity e, java.util.List<ItemStack> drops, int droppedExp,
                                           org.domi.furnace.server.entity.damage.DeathSource killing, org.domi.furnace.api.event.entity.DeathSound sound) {
        return new EntityDeathOutcome(false, 0f, drops, droppedExp, sound);
    }

    /** false 면 넣지 않는다. */
    default boolean entitySpawn(Entity e) { return true; }

    /** false 면 from 으로 되돌린다. */
    default boolean playerMove(Player p, double fx, double fy, double fz, float fyaw, float fpitch,
                               double tx, double ty, double tz, float tyaw, float tpitch) { return true; }

    /** playerMove 의 결과: 취소했는가, 처리기가 도착 위치를 바꿨으면 그 위치(없으면 null). */
    record MoveResult(boolean cancelled, TeleportTarget to) {}

    /**
     * playerMove 와 같되 처리기가 setTo 로 바꾼 도착 위치도 돌려준다(CraftBukkit handleMovePlayer: 취소면 from 으로 되돌리고,
     * 바꿨으면 그 자리로 teleport(UNKNOWN) 한 뒤 이 패킷 처리를 끝낸다).
     */
    default MoveResult playerMoveResult(Player p, double fx, double fy, double fz, float fyaw, float fpitch,
                                        double tx, double ty, double tz, float tyaw, float tpitch) {
        return new MoveResult(!playerMove(p, fx, fy, fz, fyaw, fpitch, tx, ty, tz, tyaw, tpitch), null);
    }

    /**
     * 점프 패킷(서버가 아는 땅 + 패킷 공중 + 위로). 허용이면 null, 취소면 되돌아갈 {x, y, z, yaw, pitch}(처리기가 from 을 바꿨으면 그 값).
     * 점프 속도를 쓰지 않는다. 플레이어의 region 스레드에서.
     */
    default double[] playerJump(Player p, double fx, double fy, double fz, float fyaw, float fpitch,
                                double tx, double ty, double tz, float tyaw, float tpitch) { return null; }

    /**
     * 플레이어에게 속도 패킷을 보내기 직전(ServerEntity.sendChanges 의 hurtMarked·Player.attack 의 즉시 보내기). 서버가 아는 속도 v 를 받아
     * null 이면 취소(보내지 않고 hurtMarked 도 그대로), 아니면 처리기가 정한 속도(안 바꾸면 v 그대로)를 돌려준다. 플레이어의 region 스레드에서.
     */
    default double[] playerVelocity(Player p, double[] v) { return v; }

    /** false 면 옮기지 않는다. 호출한 스레드에서. */
    default boolean playerTeleport(Player p, double x, double y, double z) { return true; }

    /** 회전까지 정한 텔레포트(플러그인 teleport) — 이벤트의 도착 회전이 요청한 값이 되게 한다. 기본은 회전 없는 판으로 모은다. */
    default boolean playerTeleport(Player p, double x, double y, double z, float yaw, float pitch) { return playerTeleport(p, x, y, z); }

    /** 다른 월드(dimension)로 가는 플러그인 텔레포트 — 이벤트의 도착 위치가 그 월드다. 기본은 같은 월드 판으로 모은다. */
    /** 원인을 아는 같은 차원 보정 텔레포트(Bukkit TeleportCause 이름, 예: SPECTATE). */
    default boolean playerTeleport(Player p, double x, double y, double z, float yaw, float pitch, String cause) { return playerTeleport(p, x, y, z, yaw, pitch); }

    default boolean playerTeleport(Player p, String dimension, double x, double y, double z, float yaw, float pitch) {
        return playerTeleport(p, x, y, z, yaw, pitch);
    }

    /** 상대 좌표 플래그(Entity.TP_RELATIVE_* 비트)를 실은 같은 차원 텔레포트. 기본은 플래그 없는 판. */
    default boolean playerTeleport(Player p, double x, double y, double z, float yaw, float pitch, String cause, int relativeFlags) {
        return playerTeleport(p, x, y, z, yaw, pitch, cause);
    }

    /** 원인을 아는 다른 월드 텔레포트. */
    default boolean playerTeleport(Player p, String dimension, double x, double y, double z, float yaw, float pitch, String cause) {
        return playerTeleport(p, dimension, x, y, z, yaw, pitch);
    }

    /**
     * 플러그인 teleport 의 PlayerTeleportEvent 를 부르고 이벤트가 정한 도착 위치를 돌려준다(Paper CraftPlayer#teleport 는 통과 뒤 event.getTo() 로 간다).
     * 취소했거나 도착 위치를 비웠으면 null. 도착 차원이 현재와 다르면 다른 월드 텔레포트다. relativeFlags 는 Entity.TP_RELATIVE_* 비트.
     */
    default TeleportTarget playerTeleportTarget(Player p, String dimension, double x, double y, double z, float yaw, float pitch, String cause, int relativeFlags) {
        boolean ok = dimension.equals(p.dimension())
                ? playerTeleport(p, x, y, z, yaw, pitch, cause, relativeFlags)
                : playerTeleport(p, dimension, x, y, z, yaw, pitch, cause);
        return ok ? new TeleportTarget(dimension, x, y, z, yaw, pitch) : null;
    }

    /** PlayerRespawnEvent 를 듣는가. */
    default boolean listensPlayerRespawn() { return false; }

    /** PlayerRespawnEvent: 되살아날 자리(at)를 처리기가 정한 자리로 돌려준다(다른 월드일 수 있다). kind 는 {@code RespawnFinder.KIND_*}. */
    default TeleportTarget playerRespawn(Player p, TeleportTarget at, boolean worldSpawn, int kind,
                                         org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason reason, boolean missingRespawnBlock) { return at; }

    /** EntityEquipmentChangedEvent 를 듣는가 — 듣지 않으면 바뀐 칸을 모으지 않는다. */
    default boolean wantsEquipmentChanged() { return false; }

    /** EntityEquipmentChangedEvent: slots·olds·news 는 같은 순서. */
    default void equipmentChanged(org.domi.furnace.server.entity.Rider who, java.util.List<org.domi.furnace.server.entity.EquipmentSlot> slots,
                                  java.util.List<ItemStack> olds, java.util.List<ItemStack> news) {}

    /** EntityEffectTickEvent: 거짓이면 이번 적용을 건너뛴다. */
    default boolean effectTick(org.domi.furnace.server.entity.Rider who, String effect, int amplifier) { return true; }

    /** EntityAttemptSmashAttackEvent: 내려찍기를 낼지. original 은 바닐라 판정. */
    default boolean smashAttack(org.domi.furnace.server.entity.Rider attacker, org.domi.furnace.server.entity.Rider target, ItemStack weapon, boolean original) { return original; }

    /** PlayerClientTickEndEvent. */
    default void clientTickEnd(Player p) {}

    /** PlayerClientLoadedWorldEvent. */
    default void clientLoadedWorld(Player p, boolean timeout) {}

    /** PlayerTeleportEvent 를 듣는가 — 차원문 이동이 목적지를 정한 뒤 떠나온 region 에 돌아와 물을지 정한다. */
    default boolean listensPlayerTeleport() { return false; }

    /** BlockLockCheckEvent 구독자가 있는가 — 없으면 호출하는 쪽이 알림 글·이벤트를 만들지 않는다. */
    default boolean wantsBlockLockCheck() { return false; }

    /**
     * Paper BlockLockCheckEvent — 용기·신호기 잠금 검사 직전, 블록의 region 스레드에서. 구독자가 없으면 null(호출하는 쪽이 바닐라 검사).
     * 돌려준 이벤트의 결과·열쇠·알림 글·소리로 호출하는 쪽이 검사한다. heldKey 는 누를 때의 주 손, lockedMessage 는 바닐라 알림.
     */
    default org.domi.furnace.api.event.block.BlockLockCheckEvent blockLockCheck(Player p, String world, Pos pos, org.domi.furnace.server.item.LockCode lock, ItemStack heldKey,
            org.domi.furnace.api.text.Text lockedMessage, org.domi.furnace.api.audience.Sound lockedSound) { return null; }

    /** blockPos 가 null 이면 공중 클릭. false 면 취소. */
    default boolean playerInteract(Player p, int hand, int[] blockPos, int blockState, int face, ItemStack inHand) { return true; }

    /** PlayerInteractEvent 구독자가 있는가 — 발화 전에 비싼 계산(시선 추적)을 할지 정한다. */
    default boolean wantsInteract() { return false; }

    /** 왼쪽 클릭: blockPos 가 null 이면 허공(LEFT_CLICK_AIR), 아니면 부수기 시작(LEFT_CLICK_BLOCK). false 면 취소. */
    default boolean playerLeftClick(Player p, int[] blockPos, int blockState, int face, ItemStack inHand) { return true; }

    /** 엔티티 오른쪽 클릭(INTERACT). false 면 취소. target 의 region 스레드에서. */
    default boolean playerInteractEntity(Player p, Entity target, int hand, ItemStack inHand) { return true; }

    default boolean playerDrop(Player p, ItemStack stack) { return true; }

    /** 던질 아이템 엔티티를 이미 만든 뒤의 PlayerDropItemEvent(CraftBukkit 순서). false 면 취소 — 아이템은 인벤토리로 돌아간다. */
    default boolean playerDrop(Player p, ItemStack stack, org.domi.furnace.server.entity.ItemEntity entity) { return playerDrop(p, stack); }

    /** 이 플레이어 드롭 이벤트 구독자가 있는가(없으면 아이템 엔티티를 이벤트 전에 만들 필요가 없다). */
    default boolean wantsPlayerDrop() { return false; }

    /** 블록 설치 직전(플러그인 BlockPlaceEvent). 놓일 상태·놓는 손의 아이템·손을 함께 알린다. false 면 취소. */
    default boolean blockPlace(Player p, org.domi.furnace.server.block.Pos pos, int state, int replacedState, org.domi.furnace.server.block.Pos against, ItemStack inHand, boolean mainHand) { return true; }

    /** 블록 설치 이벤트 구독자가 있는가. */
    default boolean wantsBlockPlace() { return false; }

    /** 줍기 이벤트의 결론: 취소 여부와, 취소·성공 때 줍는 연출(take_item_entity)을 보낼지. */
    record PickupVerdict(boolean cancelled, boolean flyAtPlayer) {
        public static final PickupVerdict PROCEED = new PickupVerdict(false, true);
    }

    /** 걸이 엔티티(그림·액자·끈 매듭)가 부서지기 직전(Paper HangingBreakEvent). remover 는 부순 쪽(없으면 null). false 면 취소. */
    default boolean hangingBreak(org.domi.furnace.server.entity.HangingEntity hanging, org.domi.furnace.api.event.hanging.HangingBreakEvent.Cause cause,
                                 org.domi.furnace.server.entity.Targetable remover) { return true; }

    /** 보트·광산 수레가 피해를 받을 때(Paper VehicleDamageEvent). 바뀐 피해량, 취소면 NaN. */
    default float vehicleDamage(Entity vehicle, org.domi.furnace.server.entity.Targetable attacker, float amount) { return amount; }

    /** 보트·광산 수레가 부서지기 직전(Paper VehicleDestroyEvent). false 면 취소(호출한 쪽이 피해량을 40 으로 고정한다). */
    default boolean vehicleDestroy(Entity vehicle, org.domi.furnace.server.entity.Targetable attacker) { return true; }

    /** 액자 아이템 넣기·빼기·돌리기(Paper PlayerItemFrameChangeEvent). 취소면 null, 아니면 처리기가 정한(바꿨을 수 있는) 아이템. */
    /** 허기 수치가 바뀌기 직전(Paper FoodLevelChangeEvent). 새 수치를 돌려주고, 취소면 -1000 미만(CANCELLED). */
    int FOOD_CANCELLED = Integer.MIN_VALUE;
    default int foodLevelChange(Player p, int newLevel, ItemStack item) { return newLevel; }
    default ItemStack itemFrameChange(Player p, org.domi.furnace.server.entity.ItemFrame frame, ItemStack item, org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.Action action) { return item; }

    /** Paper PlayerAttemptPickupItemEvent: 줍기 지연이 끝난 바닥 아이템에 닿을 때(인벤토리가 가득 차도) 부른다. */
    default PickupVerdict playerAttemptPickup(Player p, org.domi.furnace.server.entity.ItemEntity item, int remaining) { return PickupVerdict.PROCEED; }

    /** 옛 PlayerPickupItemEvent(Paper: 줍기 가능이 꺼진 플레이어는 미리 취소된 채로 불린다). stack 은 인벤토리에 들어갈 개수만 센 사본. */
    default PickupVerdict playerPickup(Player p, org.domi.furnace.server.entity.ItemEntity item, ItemStack stack, int remaining, boolean precancelled) {
        return new PickupVerdict(precancelled, !precancelled);
    }

    /** EntityPickupItemEvent(플레이어가 줍는 경우). 줍기를 진행하면 true. */
    default boolean entityPickup(Player who, org.domi.furnace.server.entity.ItemEntity item, int remaining, boolean precancelled) { return !precancelled; }

    /**
     * EntityPickupItemEvent(몹이 줍는 경우). remaining 은 줍고 나서 바닥에 남을 개수, precancelled 는 바닐라라면 줍지 않을 상황 —
     * Paper 처럼 취소된 채로 부르고, 처리기가 취소를 풀면 줍는다. 줍기를 진행하면 true.
     */
    default boolean mobPickup(org.domi.furnace.server.entity.Mob who, org.domi.furnace.server.entity.ItemEntity item, int remaining, boolean precancelled) { return !precancelled; }

    default boolean inventoryClick(Player p, AbstractContainerMenu menu, int slot, int button, ClickType type) { return true; }

    /** 직전 {@link #inventoryClick} 에서 처리기가 정한 클릭 뒤 커서(같은 스레드에서 한 번만). 없으면 null. */
    default org.domi.furnace.server.entity.ItemStack takeCursorAfterClick() { return null; }

    default boolean inventoryOpen(Player p, AbstractContainerMenu menu) { return inventoryOpen(p, menu, org.domi.furnace.api.text.Text.empty()) != null; }

    /** 창 열기 이벤트(Paper callInventoryOpenEventWithTitle): 취소되면 null, 아니면 열기 패킷에 쓸 제목(처리기가 정한 덮개, 없으면 title). */
    default org.domi.furnace.api.text.Text inventoryOpen(Player p, AbstractContainerMenu menu, org.domi.furnace.api.text.Text title) { return title; }

    /** 거래 창에서 거래 번호 고르기(바닐라 handleSelectTrade 가 지불 칸으로 옮기기 전). 취소하면 거짓. */
    default boolean tradeSelect(Player p, org.domi.furnace.server.menu.MerchantMenu menu, int index) { return true; }

    default void inventoryClose(Player p, AbstractContainerMenu menu) { inventoryClose(p, menu, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.UNKNOWN); }

    /** 창이 닫히기 직전 — reason 은 닫힌 까닭(Paper InventoryCloseEvent.Reason). */
    default void inventoryClose(Player p, AbstractContainerMenu menu, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason) {}

    /** 닫기 이벤트만(창은 그대로 — 플러그인이 NMS 로 부른 Paper CraftEventFactory.handleInventoryCloseEvent). 메뉴 세션은 끝내지 않는다. */
    default void inventoryCloseEvent(Player p, AbstractContainerMenu menu, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason) {}

    default void chunkLoad(String dimension, int cx, int cz) {}

    /** RegionTickStartEvent·RegionTickEndEvent 를 듣는 처리기가 있는가. 거짓이면 region 틱은 아래 둘을 부르지 않는다. */
    default boolean wantsRegionTick() { return false; }

    /** region 틱 머리(그 region 스레드, 월드 진행 앞). 끝에 regionTickEnd 로 돌려줄 보기, 부를 것이 없으면 null. */
    default org.domi.furnace.api.world.RegionTick regionTickStart(org.domi.furnace.server.world.Region r, boolean worldTicking) { return null; }

    /** region 틱 끝(그 region 스레드). nanos 는 regionTickStart 부터 잰 시간. 보기를 닫는다. */
    default void regionTickEnd(org.domi.furnace.api.world.RegionTick view, long nanos) {}

    /** 월드 저장 시작(Paper ServerLevel.save 맨 앞). */
    default void worldSave(String dimension) {}

    /** 새 청크의 ChunkPopulateEvent(엔티티까지 불러온 직후). */
    default void chunkPopulate(String dimension, int cx, int cz) {}

    /**
     * 영속 데이터에 사용자 엔티티 종류 키가 있는 엔티티가 레벨에 막 들어왔다(불러오기·차원 이동, 스폰 이벤트 전, 주인 스레드): 그 종류가 등록돼 있으면
     * 동작을 단다({@code e.overrides}). 없으면 그대로 둔다(바닐라 바탕 종류로 남고 키는 보관).
     */
    default void customEntityAdded(org.domi.furnace.server.entity.Entity e) {}

    /** 플레이어가 청크를 받는 이벤트를 듣는 처리기가 있는가. */
    default boolean wantsPlayerChunkLoad() { return false; }

    /** 청크 패킷을 보낸 바로 뒤, 새로 받은 청크마다 한 번(Paper PlayerChunkLoadEvent). 청크 소유 region 스레드에서. */
    default void playerChunkLoad(Player p, String dimension, int cx, int cz) {}

    /** 플레이어가 청크를 잊는 이벤트를 듣는 처리기가 있는가. */
    default boolean wantsPlayerChunkUnload() { return false; }

    /** 받았던 청크를 더 보지 않게 된 바로 뒤(Paper PlayerChunkUnloadEvent). 플레이어 소유 region 스레드에서. */
    default void playerChunkUnload(Player p, String dimension, int cx, int cz) {}

    /** 구조물 시작점 이벤트를 듣는 처리기가 있는가. */
    default boolean wantsStructureStart() { return false; }

    /** 새 시작점을 받아들이는가(Paper AsyncStructureSpawnEvent). 청크 생성 스레드에서. */
    default boolean structureStart(String dimension, org.domi.furnace.server.world.gen.structure.StructureStart start) { return true; }

    /** 구조물 배치 이벤트를 듣는 처리기가 있는가. */
    default boolean wantsStructureGenerate() { return false; }

    /** 구조물을 청크 하나에 놓기 직전(Paper AsyncStructureGenerateEvent): 플러그인이 더한 변형기, 없으면 null. box 는 지금 쓸 수 있는 상자. */
    default org.domi.furnace.server.world.gen.structure.template.PlaceHook structureGenerate(String dimension,
            org.domi.furnace.server.world.gen.feature.FeatureWorldView view, org.domi.furnace.server.world.gen.structure.StructureStart start,
            org.domi.furnace.api.event.world.StructureGenerateEvent.Cause cause, org.domi.furnace.server.world.gen.structure.BoundingBox box, int cx, int cz) {
        return null;
    }

    /** 구조물을 찾기 직전(Paper StructuresLocateEvent): 처리기가 고친 찾기, 듣는 이가 없으면 받은 그대로. */
    default org.domi.furnace.server.world.gen.WorldLocate.StructureSearch structuresLocate(String dimension,
                                                                                          org.domi.furnace.server.world.gen.WorldLocate.StructureSearch search) {
        return search;
    }

    /** 청크 엔티티 로드 이벤트를 듣는 처리기가 있는가. */
    default boolean wantsEntitiesLoad() { return false; }

    /** 그 청크의 엔티티가 모두 불러와진 직후(Paper 는 비어 있어도 부른다). */
    default void entitiesLoad(String dimension, int cx, int cz, java.util.List<org.domi.furnace.server.entity.Entity> loaded) {}

    /** 청크가 내려가기 전, 그 청크의 엔티티(Paper 는 비어 있어도 부른다). 엔티티를 저장하고 내리기 앞이다. */
    default boolean wantsEntitiesUnload() { return false; }

    default void entitiesUnload(String dimension, int cx, int cz, java.util.List<org.domi.furnace.server.entity.Entity> unloading) {}

    /** newChunk: 저장된 청크를 읽은 것이 아니라 이번에 생성기가 만든 청크. 기본은 3인자 판을 부른다. */
    default void chunkLoad(String dimension, int cx, int cz, boolean newChunk) { chunkLoad(dimension, cx, cz); }

    /** 청크를 내린 뒤 불린다. 청크 데이터를 저장해야 하면 true(처리기가 saveChunk 를 끄면 false). */
    default boolean chunkUnload(String dimension, int cx, int cz) { return true; }

    /** 청크 내림을 듣는(그래서 저장을 막을 수도 있는) 플러그인이 있는가. */
    default boolean wantsChunkUnload() { return false; }

    // ------------------------------------------------------------------ 3단계: 플레이어

    /** 이 종류(또는 상위 타입) 플러그인 이벤트를 받는 쪽이 있는가 — 발화 전에 스레드를 옮길지 정할 때. */
    default boolean has(Class<? extends org.domi.furnace.api.event.Event> type) { return false; }

    /** 웅크림·달리기·날기 전환(kind 0·1·2). false 면 상태를 바꾸지 않는다. 플레이어 소유 스레드에서. */
    default boolean playerToggle(Player p, int kind, boolean on) { return true; }

    /** 누른 키가 바뀜(Paper PlayerInputEvent). 플레이어 소유 스레드에서. */
    default void playerInput(Player p, int keys) {}

    /** 단축 칸 변경. false 면 되돌린다. */
    default boolean playerItemHeld(Player p, int previous, int next) { return true; }

    /** F 키 손 바꾸기: 바꾼 뒤 {주 손, 보조 손}, null 이면 취소. */
    default ItemStack[] playerSwapHands(Player p, ItemStack newMain, ItemStack newOff) { return new ItemStack[] {newMain, newOff}; }

    /** 다 먹기 직전. false 면 취소. */
    default boolean playerConsume(Player p, ItemStack item, int hand) { return true; }

    /** 다른 차원 도착 뒤. */
    default void playerChangedWorld(Player p, String from) {}

    /** 내보내기 직전: 보낼 사유, null 이면 취소. 요청한 스레드에서. */
    default org.domi.furnace.api.text.Text playerKick(Player p, org.domi.furnace.api.text.Text reason, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause) { return reason; }

    /** 수선으로 고치기 직전(Paper PlayerItemMendEvent): 고칠 내구도를 돌려준다(취소면 -1). orb 는 구슬(applyMending 은 임시 구슬). */
    /** 경험치 구슬 줍기 직전(Paper PlayerPickupExperienceEvent): false 면 줍지 않는다. */
    default boolean playerPickupExperience(Player p, org.domi.furnace.server.entity.ExperienceOrb orb) { return true; }

    default int playerItemMend(Player p, org.domi.furnace.server.entity.ExperienceOrb orb, int slot, ItemStack item, int repair, int consumed) { return repair; }

    /** 구슬 경험치를 받기 직전: 받을 양. */
    default int playerExpChange(Player p, int amount) { return amount; }

    /** 관전 시점을 바꾸기 직전(Paper PlayerStart/StopSpectatingEntityEvent): old 는 지금 시점(자기 시점이면 p), target 이 p 이면 자기 시점으로 돌아오는 것. false 면 취소. */
    default boolean playerSpectate(Player p, org.domi.furnace.server.entity.Rider old, org.domi.furnace.server.entity.Rider target) { return true; }

    /** 경험치 줍기 쿨다운이 바뀌기 직전: 새 쿨다운(구슬 줍기 PICKUP_ORB·플러그인 PLUGIN). */
    default int playerExpCooldownChange(Player p, int newCooldown, org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent.Reason reason) { return newCooldown; }

    /** 레벨이 바뀐 뒤(틱 끝). */
    default void playerLevelChange(Player p, int oldLevel, int newLevel) {}

    /** 발전 과제 달성: 알릴 문구(null = 알리지 않음). */
    default org.domi.furnace.api.text.Text playerAdvancementDone(Player p, String advancement, org.domi.furnace.api.text.Text message) { return message; }

    int BED_DEFAULT = 0, BED_ALLOW = 1, BED_DENY = 2;

    /** 침대 검사(Paper getBedResult)가 끝난 뒤. result 는 PlayerBedEnterEvent.Result 의 번호(0=OK). 돌려주는 값은 BED_DEFAULT(검사 결과대로)·BED_ALLOW(무조건 잠)·BED_DENY(못 잠). */
    default int playerBedEnter(Player p, String dimension, int x, int y, int z, int bedState, int result) { return BED_DEFAULT; }

    /** 침대 입장 실패 처리 결과(Paper PlayerBedFailEnterEvent): 취소, 폭발 여부, 보일 메시지(null 가능). */
    record BedFail(boolean cancelled, boolean willExplode, org.domi.furnace.api.text.Text message) {}

    /** 침대를 우클릭했는데 못 잘 때. problem 은 PlayerSleeping.Problem 순번, 구독자가 없으면 받은 값 그대로. */
    default BedFail playerBedFailEnter(Player p, String dimension, org.domi.furnace.server.block.Pos pos, int problem, boolean willExplode, org.domi.furnace.api.text.Text message) {
        return new BedFail(false, willExplode, message);
    }

    /** 구성 단계 서버 링크 전송 직전(Paper PlayerLinksSendEvent): 이 접속자에게 보낼 목록을 플러그인이 바꾼다. 구독자가 없으면 받은 목록 그대로. */
    default java.util.List<org.domi.furnace.api.net.ServerLinks.Link> playerLinksSend(Player p, java.util.List<org.domi.furnace.api.net.ServerLinks.Link> links) { return links; }

    /** 발사체 던지기·겉날개 부스트 결과(Paper PlayerLaunchProjectileEvent·PlayerElytraBoostEvent): 취소, 아이템 소모 여부. */
    record Launch(boolean cancelled, boolean consume) {}

    Launch LAUNCH_DEFAULT = new Launch(false, true);

    /** 아이템으로 발사체를 던질 때(월드에 넣기 전). stack 은 손에 든 아이템(줄이기 전). 구독자가 없으면 LAUNCH_DEFAULT. */
    default Launch playerLaunchProjectile(Player p, ItemStack stack, Entity projectile) { return LAUNCH_DEFAULT; }

    /** 플레이어가 가위로 개체를 깎기 직전(Paper PlayerShearEntityEvent). hand 0 주 손, 1 보조 손. false 면 취소(깎지 않고 가위도 안 닳는다). */
    default boolean playerShearEntity(Player p, Entity target, ItemStack tool, int hand) { return true; }

    /**
     * 치명상으로 죽기 직전 되살아남 여부(Paper EntityResurrectEvent). hand 는 토템을 든 손(0 주, 1 보조, -1 토템 없음). 토템이 없으면 이벤트가 처음부터 취소된 채 불린다.
     * true 면 되살아난다(-1 인데 true 면 토템 없이). 구독자가 없으면 토템이 있을 때만 true.
     */
    default boolean entityResurrect(Entity e, int hand) { return hand >= 0; }

    /** 플레이어 판(Paper EntityResurrectEvent). 규칙은 entityResurrect 와 같다. */
    default boolean playerResurrect(Player p, int hand) { return hand >= 0; }

    /** 그림·액자를 걸기 직전(Paper HangingPlaceEvent, 붙을 수 있는지 확인한 뒤·월드에 넣기 전). player 는 플레이어가 아니면 null, clicked 는 클릭한 블록, face 는 클릭한 면. false 면 취소. */
    default boolean hangingPlace(Entity hanging, Player player, String dimension, Pos clicked, int face, int hand, ItemStack item) { return true; }

    /** 빈 양동이로 유체를 뜨기 직전(Paper PlayerBucketFillEvent, 뜰 수 있는지 확인한 뒤·월드를 바꾸기 전). 취소하면 null, 아니면 손에 줄 채운 양동이(플러그인이 바꿀 수 있다). */
    default ItemStack bucketFill(Player p, String dimension, Pos pos, int face, int hand, ItemStack bucket, ItemStack filled) { return filled; }

    /** bucketEmpty 의 결과: 취소했는지, 손에 남길 아이템을 플러그인이 정했는지(replaced), 정했다면 그 아이템(없으면 빈 칸). */
    record BucketEmpty(boolean cancelled, boolean replaced, ItemStack left) {}

    BucketEmpty BUCKET_EMPTY_DEFAULT = new BucketEmpty(false, false, null);

    /** 찬 양동이를 붓기 직전(Paper PlayerBucketEmptyEvent, 놓을 칸을 정한 뒤·월드를 바꾸기 전). target 은 붓는 칸, clicked 는 시선이 맞은 블록. */
    default BucketEmpty bucketEmpty(Player p, String dimension, Pos target, Pos clicked, int face, int hand, ItemStack bucket) { return BUCKET_EMPTY_DEFAULT; }

    /** 보트·수레가 움직임을 끝낸 뒤(Paper VehicleUpdateEvent, 틱마다). 구독자가 없으면 아무것도 안 한다. */
    default void vehicleUpdate(Entity vehicle) {}

    /** 보트·수레의 위치·방향이 from 에서 지금 위치로 바뀌었을 때(Paper VehicleMoveEvent). 호출자가 바뀐 것만 넘긴다. */
    default void vehicleMove(Entity vehicle, double fx, double fy, double fz, float fyaw, float fpitch) {}

    /** vehicleUpdate·vehicleMove 를 부를 구독자가 있는가(없으면 호출자가 위치 비교 자체를 건너뛴다). */
    default boolean vehicleTracked() { return false; }

    /** 플레이어 방어구 칸이 바뀐 걸 알아챘을 때(Paper PlayerArmorChangeEvent). slot 은 0 머리·1 가슴·2 다리·3 발. 구독자가 없으면 아무것도 안 한다. */
    default void playerArmorChange(Player p, int slot, ItemStack oldItem, ItemStack newItem) {}

    /** 독서대 화면에서 책 꺼내기를 누른 뒤, 책을 빼기 전(Paper PlayerTakeLecternBookEvent, 건축 권한 확인 뒤). pos 는 독서대 칸. false 면 취소(책이 남는다). */
    default boolean playerTakeLecternBook(Player p, String dimension, org.domi.furnace.server.block.Pos pos) { return true; }

    /**
     * 독서대 쪽 넘기기 버튼(이전·다음)을 누른 뒤, 쪽을 바꾸기 전(Paper PlayerLecternPageChangeEvent). right 면 다음 쪽. 반환: 갈 쪽, 취소하면 {@link #PAGE_CHANGE_CANCELLED}.
     */
    /** Paper PlayerStopUsingItemEvent: 오래 쓰던 아이템을 놓을 때(놓기 처리 전, 취소 없음). */
    default void playerStopUsingItem(Player p, ItemStack item, int ticksHeldFor) {}

    /** Paper PlayerRiptideEvent: 급류 돌진 직전(밀기 전, 취소 없음). */
    default void playerRiptide(Player p, ItemStack item, float vx, float vy, float vz) {}

    /** Bukkit FireworkExplodeEvent: 불꽃 로켓이 터지기 직전. 취소(거짓)면 터지지 않는다. */
    default boolean fireworkExplode(org.domi.furnace.server.entity.Entity firework) { return true; }

    /** Paper EntityDamageItemEvent(플레이어가 아닌 살아 있는 개체): 줄인 뒤 피해량 → 실제 피해량(0 이하면 안 깎는다), 취소면 -1. */
    default void vaultStateChange(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.block.entity.VaultState oldState, org.domi.furnace.server.block.entity.VaultState newState) {}

    default void trialSpawnerStateChange(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.block.entity.TrialSpawnerState oldState,
                                         org.domi.furnace.server.block.entity.TrialSpawnerState newState, boolean ominous) {}

    default void snifferStateChange(org.domi.furnace.server.entity.Sniffer sniffer, org.domi.furnace.server.entity.Sniffer.State oldState,
                                    org.domi.furnace.server.entity.Sniffer.State newState) {}

    /** 자동 제작기가 만들기 직전. 반환: 내놓을 결과, 취소면 null. */
    default org.domi.furnace.server.entity.ItemStack crafterCraft(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.data.ResourceId recipe,
                                                                  org.domi.furnace.server.entity.ItemStack[] matrix, org.domi.furnace.server.entity.ItemStack result) { return result; }

    default void inventoryMoved(String dimension, double sx, double sy, double sz, double dx, double dy, double dz, org.domi.furnace.server.entity.ItemStack item) {}

    /** false 면 양초를 끄지 않는다. player 는 끈 쪽(없으면 null). */
    default boolean blockExtinguish(String dimension, org.domi.furnace.server.block.Pos pos, Object player) { return true; }

    /** 남은 불 시간이 바뀌기 직전. 반환: 쓸 값(취소면 old). holder 는 Entity 나 Player. */
    default int fireTicksChange(Object holder, int oldTicks, int newTicks) { return newTicks; }

    /** false 면 놓지 않는다. */
    default boolean entityPlace(Object player, org.domi.furnace.server.entity.Entity entity, org.domi.furnace.server.block.Pos block, int face, int hand) { return true; }

    /** 승객 때문에 거절될 텔레포트(EntityTeleportBlockedEvent). 처리기가 승객을 데리고 가라고 하면 참. */
    default boolean teleportBlockedByPassengers(org.domi.furnace.server.entity.Rider vehicle, org.domi.furnace.api.world.Location to) { return false; }

    /** EntityCollideEvent 를 듣는 곳이 있는가(틱마다 읽는다). */
    default boolean watchesCollide() { return false; }

    default boolean entityCollide(org.domi.furnace.server.entity.Entity pusher, Object other) { return true; }

    default boolean cauldronWash(Object player, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.entity.ItemStack item) { return true; }

    default boolean playerOpenBook(org.domi.furnace.server.entity.Player p, int hand) { return true; }

    /** true 면 화살 없이도 활을 당긴다. */
    default boolean bowWithoutArrow(org.domi.furnace.server.entity.Player p, int hand) { return false; }

    /** 음식 먹기의 허기 변화. saturation[0] 은 더해질 포만감(바꿀 수 있다). */
    default int foodLevelChange(org.domi.furnace.server.entity.Player p, int newLevel, org.domi.furnace.server.entity.ItemStack item, float[] saturation) {
        return foodLevelChange(p, newLevel, item);
    }

    default int entityDamageItem(org.domi.furnace.server.entity.Entity e, org.domi.furnace.server.entity.ItemStack item, int damage, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) { return damage; }

    /** Paper EntityToggleGlideEvent·EntityToggleSwimEvent: 상태가 바뀌기 직전. 취소(거짓)면 바꾸지 않는다. */
    default boolean playerToggleGlide(Player p, boolean gliding) { return true; }
    default boolean entityToggleGlide(Entity e, boolean gliding) { return true; }

    default boolean playerToggleSwim(Player p, boolean swimming) { return true; }

    default boolean entityToggleSwim(org.domi.furnace.server.entity.Entity e, boolean swimming) { return true; }

    int FAIL_MOVED_TOO_QUICKLY = 1, FAIL_MOVED_WRONGLY = 2, FAIL_CLIPPED_INTO_BLOCK = 3;
    int FAIL_ALLOWED = 1, FAIL_LOG = 2;

    /** Paper fireFailMove(PlayerFailMoveEvent): 이동 검사에 걸렸을 때. 반환은 FAIL_ALLOWED(검사 무시)·FAIL_LOG(경고 기록) 비트, 기본은 허용 안 함+log 인자 그대로. */
    default int playerFailMove(Player p, int reason, double fx, double fy, double fz, float fyaw, float fpitch,
                               double tx, double ty, double tz, float tyaw, float tpitch, boolean log) { return log ? FAIL_LOG : 0; }

    /** 거래 결과 가져가기 이벤트의 결과(Paper PlayerPurchaseEvent): 취소 여부와 경험치·사용 횟수 처리. */
    record TradeDecision(boolean cancelled, boolean rewardExp, boolean increaseUses,
                         org.domi.furnace.server.trade.MerchantOffer replacement, org.domi.furnace.server.trade.MerchantOffer edited) {
        public TradeDecision(boolean cancelled, boolean rewardExp, boolean increaseUses) { this(cancelled, rewardExp, increaseUses, null, null); }
    }

    /** Paper MerchantResultSlot.onTake: 거래 결과를 가져가기 직전. null 이면 이벤트 없이 기본 처리(rewardExp 는 주민이면 참, 플러그인 상인이면 거짓). */
    default TradeDecision playerTrade(Player p, org.domi.furnace.server.trade.Merchant merchant, org.domi.furnace.server.trade.MerchantOffer offer) { return null; }

    int PAGE_CHANGE_CANCELLED = Integer.MIN_VALUE;

    default int playerLecternPageChange(Player p, String dimension, org.domi.furnace.server.block.Pos pos, ItemStack book, boolean right, int oldPage, int newPage) { return newPage; }

    /** 책을 독서대에 올리기 직전(Paper PlayerInsertLecternBookEvent, 한 권 복사본). 반환: 올릴 책(플러그인이 바꿀 수 있다), 취소하면 null. */
    default ItemStack playerInsertLecternBook(Player p, String dimension, org.domi.furnace.server.block.Pos pos, ItemStack book) { return book; }

    /**
     * 플레이어 아이템이 깎이기 직전(Paper PlayerItemDamageEvent, 내구성으로 줄인 뒤·깎기 전). damage 는 줄인 뒤, original 은 줄이기 전.
     * 반환: 플러그인이 바꾼 피해량, 취소하면 -1(Paper 처럼 호출자가 인벤토리를 다시 보낸다).
     */
    default int playerItemDamage(Player p, ItemStack item, int damage, int original, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) { return damage; }

    /** 플레이어 아이템이 부서질 때, 칸의 마지막 한 개를 줄이기 직전(Paper PlayerItemBreakEvent). item 은 내구가 최대에 이른 모습. */
    default void playerItemBreak(Player p, ItemStack item) {}

    /** 압력판을 밟은 플레이어(Paper PlayerInteractEvent PHYSICAL): false 면 그 플레이어는 누르지 않은 것으로 센다. state 는 판의 블록 상태. */
    default boolean playerPhysicalInteract(Player p, Pos pos, int state) { return true; }

    /** 압력판을 밟은 플레이어 아닌 엔티티(Paper EntityInteractEvent): false 면 그 엔티티는 누르지 않은 것으로 센다. */
    default boolean entityInteract(String dimension, Entity e, Pos pos) { return true; }

    /** 겉날개 비행 중 폭죽 부스트(월드에 넣기 전). hand 0 주 손, 1 보조 손. */
    default Launch playerElytraBoost(Player p, ItemStack stack, Entity firework, int hand) { return LAUNCH_DEFAULT; }

    /** 팔 휘두르기 패킷(Paper PlayerArmSwingEvent). 취소하면 false(휘두르기를 보내지 않는다), 구독자가 없으면 true. hand 0 주 손, 1 보조 손. */
    default boolean playerArmSwing(Player p, int hand) { return true; }

    /** 플레이어 통계가 늘어날 때(Bukkit PlayerStatisticIncrementEvent). 취소하면 false, 구독자가 없으면 true. */
    default boolean playerStatisticIncrement(Player p, String stat, int initialValue, int newValue) { return true; }

    /** 신호기 효과 변경 결과(Paper PlayerChangeBeaconEffectEvent): 취소, 효과 둘, 지불 소모 여부. */
    record BeaconChange(boolean cancelled, String primary, String secondary, boolean consumeItem) {}

    /** 신호기 창에서 효과를 정할 때(지불 아이템이 있을 때만). 구독자가 없으면 받은 값 그대로. */
    default BeaconChange playerChangeBeaconEffect(Player p, String dimension, org.domi.furnace.server.block.Pos pos, String primary, String secondary) {
        return new BeaconChange(false, primary, secondary, true);
    }

    /** 일어날 때(pos 는 모르면 null). */
    default void playerBedLeave(Player p, String dimension, org.domi.furnace.server.block.Pos pos) {}

    // ------------------------------------------------------------------ 3단계: 엔티티·블록·서버

    /** 이름표를 받을 생물과 이름(null 이면 지운다). persistent 면 몹이 저절로 사라지지 않게 한다. */
    record NamedEntity(org.domi.furnace.server.entity.LivingEntity entity, org.domi.furnace.api.text.Text name, boolean persistent) {}

    /** 자연 스폰 반경 이벤트를 듣는 곳이 있는가. */
    default boolean listensNaturalSpawn() { return false; }

    /** 마녀가 던질 물약(Paper WitchThrowPotionEvent). null 이면 취소. */
    default ItemStack witchThrowPotion(org.domi.furnace.server.entity.Witch witch, org.domi.furnace.server.entity.Rider target, ItemStack potion) { return potion; }

    /** 늑대·고양이 목줄 염색(Paper EntityDyeEvent). 쓸 색 번호, 취소면 -1. */
    default int entityDye(org.domi.furnace.server.entity.Entity animal, Player player, int color) { return color; }

    /** 워든의 화남(Paper WardenAngerChangeEvent). 새 값, 취소면 null. */
    default Integer wardenAngerChange(org.domi.furnace.server.entity.Warden warden, org.domi.furnace.server.entity.Rider target, int oldAnger, int newAnger) { return newAnger; }

    /** 복어가 부풀거나 가라앉음(Paper PufferFishStateChangeEvent). */
    default boolean pufferFishStateChange(org.domi.furnace.server.entity.Pufferfish fish, int state) { return true; }

    /** 셜커가 둘로 늘기(Paper ShulkerDuplicateEvent). */
    default boolean shulkerDuplicate(org.domi.furnace.server.entity.Shulker child, org.domi.furnace.server.entity.Shulker parent) { return true; }

    /** 길들인 동물의 사망 메시지(Paper TameableDeathMessageEvent). null 이면 보내지 않는다. */
    default org.domi.furnace.api.text.Text tameableDeathMessage(org.domi.furnace.server.entity.TamableAnimal animal, org.domi.furnace.api.text.Text message) { return message; }

    /** 엘더 가디언이 화면에 나타남(Paper ElderGuardianAppearanceEvent). */
    default boolean elderGuardianAppearance(org.domi.furnace.server.entity.ElderGuardian guardian, Player player) { return true; }

    /** 쇠뇌 장전(Paper EntityLoadCrossbowEvent). 1 = 그대로, 0 = 화살을 쓰지 않고 장전, -1 = 취소. */
    default int loadCrossbow(org.domi.furnace.server.entity.Rider shooter, ItemStack crossbow, int hand) { return 1; }

    /** 벌이 벌집에 들어감(Bukkit EntityEnterBlockEvent). */
    default boolean entityEnterBlock(org.domi.furnace.server.entity.Entity entity, org.domi.furnace.server.block.Pos pos) { return true; }

    /** 거북이 태어난 곳으로 돌아감(Paper TurtleGoHomeEvent). */
    default boolean turtleGoHome(org.domi.furnace.server.entity.Turtle turtle) { return true; }

    /** 드래곤 화염구가 부딪힘(Paper EnderDragonFireballHitEvent). */
    default boolean dragonFireballHit(org.domi.furnace.server.entity.Entity fireball, java.util.List<org.domi.furnace.server.entity.Rider> targets, org.domi.furnace.server.entity.Entity cloud) { return true; }

    /** 앉은 드래곤의 숨결 구름(Paper EnderDragonFlameEvent). */
    default boolean dragonFlame(org.domi.furnace.server.entity.Entity dragon, org.domi.furnace.server.entity.Entity cloud) { return true; }

    /** 드래곤이 화염구를 쏨(Paper EnderDragonShootFireballEvent). */
    default boolean dragonShootFireball(org.domi.furnace.server.entity.Entity dragon, org.domi.furnace.server.entity.Entity fireball) { return true; }

    /** 이름표로 짓기(Paper PlayerNameEntityEvent). null 이면 취소. */
    default NamedEntity playerNameEntity(Player player, org.domi.furnace.server.entity.LivingEntity target, org.domi.furnace.api.text.Text name) { return new NamedEntity(target, name, true); }

    /** 방패를 못 쓰게 됨(Paper PlayerShieldDisableEvent). 못 쓰는 틱, 취소면 -1. */
    default int shieldDisable(Player player, org.domi.furnace.server.entity.Rider damager, int cooldown) { return cooldown; }

    /** 자연 스폰 앞에서 플레이어마다(Paper PlayerNaturallySpawnCreaturesEvent). 스폰 반경(청크), 취소면 -1. */
    default int naturalSpawnRadius(Player player, int radius) { return radius; }

    /** 밀림 이벤트를 듣는 곳이 있는가. */
    default boolean listensKnockback() { return false; }

    /**
     * LivingEntity.knockback 이 속도를 바꾸기 직전(cause 는 EntityKnockbackEvent.Cause 이름). 돌려준 벡터를 지금 속도에 더한다. null 이면 취소.
     */
    default double[] entityKnockedBack(org.domi.furnace.server.entity.Rider target, org.domi.furnace.server.entity.Rider attacker, String cause,
                                       double force, double[] velocity, double[] knockback) { return knockback; }

    /** Entity.push(dx, dy, dz, 때린 쪽) 직전. 돌려준 벡터를 지금 속도에 더한다. null 이면 취소. */
    default double[] entityPushedByAttack(org.domi.furnace.server.entity.Rider target, org.domi.furnace.server.entity.Rider pusher,
                                          double[] knockback) { return knockback; }

    /**
     * 생물(플레이어 포함)이 밀리기 직전(Paper callEntityKnockbackEvent). cause 는 Paper EntityKnockbackEvent.Cause 이름, velocity 는 지금 속도, knockback 은 더할 벡터.
     * 실제로 더할 벡터를 돌려준다(취소면 0 벡터, 구독자가 없으면 knockback 그대로).
     */
    default double[] entityKnockback(org.domi.furnace.server.entity.Rider target, org.domi.furnace.server.entity.Rider attacker,
                                     org.domi.furnace.server.entity.Rider damager, String cause, double force, double[] velocity, double[] knockback) {
        return knockback;
    }

    /**
     * 폭발이 블록을 부수기 직전. 원인(source 또는 sourcePlayer)이 없으면 BlockExplodeEvent(중심 칸·blockState). blocks 를 그 자리에서 고친다. false 면 취소.
     */
    default boolean explode(String dimension, Entity source, Player sourcePlayer, double x, double y, double z, int blockState,
                            java.util.List<org.domi.furnace.server.block.Pos> blocks, org.domi.furnace.server.block.Explosion explosion) { return true; }

    /** 투사체 적중 직전(hitEntity 나 hitPlayer, 또는 hitBlock). false 면 무시하고 계속 난다. */
    default boolean projectileHit(Entity projectile, Entity hitEntity, Player hitPlayer, org.domi.furnace.server.block.Pos hitBlock, int blockState, int face) { return true; }

    /**
     * EntityChangeBlockEvent 를 물어볼 필요가 있는가(구독자가 있을 때만 참) — 거짓이면 {@link org.domi.furnace.server.block.B#entityChange} 가
     * 지금 블록을 읽지도 않고 바로 답한다(필드 읽기 하나).
     */
    default boolean wantsEntityChangeBlock() { return false; }

    /**
     * 엔티티·플레이어 who 가 pos 의 oldState 를 newState 로 바꾸기 직전(Paper CraftEventFactory.callEntityChangeBlockEvent). cancelled 면 미리 취소한 채로
     * 묻는다(게임 규칙이 막는 자리). true 면 바꾼다. 블록의 region 스레드에서. 부르는 쪽은 B.entityChange 를 쓴다.
     */
    default boolean entityChangeBlock(String dimension, org.domi.furnace.server.entity.Rider who, Pos pos, int oldState, int newState, boolean cancelled) {
        return !cancelled;
    }

    /**
     * BlockDestroyEvent 구독자가 있는가(T-224). 참이면 {@link org.domi.furnace.server.block.ChunkLevel#destroyBlock} 이 Paper 순서
     * (경험치를 먼저 뽑고 이벤트 → 효과 → 떨굼(경험치 없이) → 뽑아 둔 경험치)를 쓴다. 거짓이면 바닐라 순서.
     */
    default boolean wantsBlockDestroy() { return false; }

    /** BlockDestroyEvent 뒤 destroyBlock 이 쓸 값(Paper 가 이벤트에서 다시 읽는 넷). */
    record DestroyOutcome(int effectState, boolean playEffect, boolean willDrop, int expToDrop) {}

    /**
     * Level#destroyBlock 이 블록을 부수기 직전(Paper BlockDestroyEvent). 취소면 null. 블록의 region 스레드에서. wantsBlockDestroy 가 참일 때만 부른다.
     * newState 는 부서진 뒤 칸(유체의 레거시 블록), oldState 는 부서지는 블록(효과 블록의 처음 값).
     */
    default DestroyOutcome blockDestroy(String dimension, Pos pos, int oldState, int newState, int expToDrop, boolean willDrop) {
        return new DestroyOutcome(oldState, true, willDrop, expToDrop);
    }

    /**
     * 플레이어가 블록을 부수고 모아 둔 드롭에 대한 BlockDropItemEvent(Paper handleBlockDropItemEvent): 월드에 넣을 아이템만 돌려준다
     * (취소면 빈 목록, 처리기가 목록에서 뺀 것은 빠진다). 구독자가 없으면 그대로 돌려준다. 블록의 region 스레드에서.
     */
    default java.util.List<org.domi.furnace.server.entity.ItemEntity> blockDropItem(org.domi.furnace.server.entity.Player p, String dimension, Pos pos,
            int oldState, java.util.List<org.domi.furnace.server.entity.ItemEntity> items) {
        return items;
    }

    /** 좀비류가 문을 부수기 직전(Paper callEntityBreakDoorEvent — EntityChangeBlockEvent 의 하위). false 면 취소. */
    default boolean entityBreakDoor(String dimension, LivingEntity who, Pos pos, int oldState, int newState) { return true; }

    /** 플레이어가 활·쇠뇌로 쏜 발사체를 월드에 넣기 직전(Paper EntityShootBowEvent). force 는 발사 속도. false 면 취소(발사체는 버려진다). */
    default boolean entityShootBow(Player p, ItemStack bow, ItemStack ammo, Entity projectile, int hand, float force) { return true; }

    /** 몹이 활·쇠뇌로 쏜 발사체를 월드에 넣기 직전(Paper EntityShootBowEvent). false 면 취소(발사체는 버려지고 거기서 끝난다). */
    default boolean mobShootBow(LivingEntity shooter, ItemStack bow, ItemStack ammo, Entity projectile, int hand, float force) { return true; }

    /** 몹이 다른 몹으로 바뀌기 직전(Paper EntityTransformEvent, reason 은 CraftBukkit SpawnReason 이름과 같은 이름). false 면 취소. */
    default boolean entityTransform(Entity from, Entity to, String reason) { return true; }

    /** 바닥 아이템이 나이가 차 사라지기 직전(Paper ItemDespawnEvent). false 면 취소(나이를 0 으로 되돌린다). */
    default boolean itemDespawn(Entity item) { return true; }

    /** 바닥 아이템 둘이 합쳐지기 직전(Paper ItemMergeEvent, src 는 없어질 쪽). false 면 취소. */
    default boolean itemMerge(Entity src, Entity dest) { return true; }

    /** 길들이기 직전. false 면 실패. */
    default boolean entityTame(Entity e, Player owner) { return true; }

    /** 엔티티가 원인을 가지고 월드에서 빠지기 직전(Paper CraftEventFactory.callEntityRemoveEvent). 취소할 수 없다. */
    default void entityRemove(Entity e, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause cause) {}

    /** EntityPotionEffectEvent 구독이 있는가(없으면 효과 변경 경로가 API 값을 만들지 않는다). */
    default boolean wantsPotionEffect() { return false; }

    /**
     * 살아 있는 엔티티·플레이어의 효과가 바뀌기 직전(Paper CraftEventFactory.callEntityPotionEffectChangeEvent). who 는 LivingEntity 또는 Player.
     * 돌려줌: {@link #POTION_CANCEL} 취소, 아니면 덮을지(override) 0/1.
     */
    default int potionEffect(org.domi.furnace.server.entity.Rider who, org.domi.furnace.server.effect.MobEffectInstance oldEffect,
                             org.domi.furnace.server.effect.MobEffectInstance newEffect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause,
                             org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action action, boolean override) {
        return override ? 1 : 0;
    }

    int POTION_CANCEL = -1;

    /**
     * 리스폰 지점이 바뀌기 직전(Paper ServerPlayer.setRespawnPosition): PlayerSpawnChangeEvent 를 다 돈 뒤 그 결과로 PlayerSetSpawnEvent.
     * 취소면 null, 아니면 적용할 최종 값(dimension·pos 가 null 이면 지운다).
     */
    default SpawnChange playerSetSpawn(Player p, org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause cause, SpawnChange change) { return change; }

    /** 리스폰 지점 변경 값. pos 가 null 이면 지운다. notification 이 null 이면 알리지 않는다. */
    record SpawnChange(String dimension, int[] pos, float angle, boolean forced, boolean notifyPlayer, org.domi.furnace.api.text.Text notification) {}

    /** 엔더 드래곤이 단계를 바꾸기 직전(Paper EnderDragonChangePhaseEvent). 돌려주는 값은 플러그인이 정한 새 단계 번호, 취소면 -1. */
    default int dragonChangePhase(Entity dragon, int current, int newPhase) { return newPhase; }

    /** 엔티티 자세가 바뀌기 직전(Paper Entity#setPose 의 EntityPoseChangeEvent, 취소 없음). pose 는 바닐라 Pose 번호. */
    default void entityPoseChange(Entity e, int pose) {}

    /**
     * 생물·플레이어가 체력을 되찾기 직전(Paper LivingEntity.heal 의 EntityRegainHealthEvent). 돌려주는 값은 플러그인이 정한 양,
     * 취소면 NaN. who 는 서버 LivingEntity 나 Player.
     */
    default double regainHealth(org.domi.furnace.server.entity.Rider who, double amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason, boolean fastRegen) { return amount; }

    /** 터지기 직전 세기·불(Paper ExplosionPrimeEvent). */
    record Prime(float radius, boolean fire) {}

    /** 엔티티가 터지기 직전(Paper ExplosionPrimeEvent). 처리기가 정한 세기·불, 취소면 null. */
    default Prime explosionPrime(Entity source, float radius, boolean fire) { return new Prime(radius, fire); }

    /** 크리퍼 충전·풀림 직전(Paper CreeperPowerEvent, lightning 은 LIGHTNING 일 때만). false 면 취소. */
    default boolean creeperPower(Entity creeper, Entity lightning, org.domi.furnace.api.event.entity.CreeperPowerEvent.PowerCause cause) { return true; }

    /** 크리퍼 점화 상태가 바뀌기 직전(Paper CreeperIgniteEvent). 처리기가 정한 값, 취소면 null. */
    default Boolean creeperIgnite(Entity creeper, boolean ignited) { return ignited; }

    /** 좀비 피글린이 화낼 시간을 정한 직후(Paper PigZombieAngerEvent, target 은 화난 대상·없으면 null). 처리기가 정한 시간, 취소면 null. */
    default Integer pigZombieAnger(Entity pigZombie, org.domi.furnace.server.entity.Targetable target, int newAnger) { return newAnger; }

    /** 길들인 동물·여우가 앉거나 일어서기 직전(Paper EntityToggleSitEvent). false 면 취소(자세 그대로). */
    default boolean entityToggleSit(Entity e, boolean sitting) { return true; }

    /** 번식 직전(child 는 아직 월드 밖). false 면 취소. */
    default boolean entityBreed(Entity child, LivingEntity mother, LivingEntity father, Player breeder) { return true; }

    /** 번식 직전 Paper 형: 경험치 xp 를 미리 뽑아 넘기고 bredWith(먹이, null 가능)를 싣는다. 취소면 -1, 아니면 처리기가 정한 경험치. */
    default int entityBreed(Entity child, LivingEntity mother, LivingEntity father, Player breeder, ItemStack bredWith, int xp) {
        return entityBreed(child, mother, father, breeder) ? xp : -1;
    }

    /** 공격 대상 변경 결과: 취소가 아니면 정할 대상(처리기가 바꿨을 수 있다, null = 대상 없음). */
    record TargetOutcome(boolean cancelled, org.domi.furnace.server.entity.Targetable target) {}

    /** 공격 대상 변경 직전(target null 이면 대상 잃음, Paper EntityTargetLivingEntityEvent). 처리기가 없으면 그대로. */
    default TargetOutcome entityTarget(Entity e, org.domi.furnace.server.entity.Targetable target,
                                       org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason reason) {
        return new TargetOutcome(false, target);
    }

    /** 서버 목록 응답: 바꿀 값, null 이면 그대로. 네트워크 스레드에서. */
    default StatusOverride serverListPing(StatusRequest req, String motd, int online, int max, boolean hidePlayers,
                                          java.util.List<org.domi.furnace.server.players.GameProfile> sample) { return null; }

    /** 명령 문법 오류 문구를 보내기 직전(Paper UnknownCommandEvent): 보낼 문구를 돌려준다, null 이면 보내지 않는다. 구독자가 없으면 message 그대로. */
    default org.domi.furnace.api.text.Text unknownCommand(org.domi.furnace.server.command.CommandSource source, String commandLine, org.domi.furnace.api.text.Text message) { return message; }

    /** 데이터 팩 함수 실행 직전(구독자가 없으면 호출되지 않는 것과 같다): false 면 함수 본문을 건너뛴다. */
    default boolean functionExecute(org.domi.furnace.server.command.CommandSource source, String function,
                                    org.domi.furnace.api.event.server.FunctionExecuteEvent.Trigger trigger, int depth) { return true; }

    /** 함수 실행 구독자가 있는가 — 함수 호출마다 부르는 길목의 빠른 검사. */
    default boolean wantsFunctionExecute() { return false; }

    /** 함수 줄 하나 실행 직전: false 면 그 줄만 건너뛴다. */
    default boolean functionCommand(org.domi.furnace.server.command.CommandSource source, String command, int depth) { return true; }

    /** 구독자가 있는가 — 함수 줄마다 부르는 길목의 빠른 검사. */
    default boolean wantsFunctionCommands() { return false; }

    /** /gamerule 로 값을 바꾸기 직전(value 는 문자열): 쓸 값을 돌려준다, null 이면 취소(값은 그대로). 명령 스레드에서. */
    default String gameRuleChange(org.domi.furnace.server.command.CommandSource source, String rule, String value) { return value; }

    /** 서버 목록 응답 덮어쓰기(motdJson 이 null 이면 MOTD 는 그대로). */
    record StatusOverride(String motdJson, int online, int max, boolean hidePlayers, boolean cancelled, String versionName, int protocol,
                          java.util.List<org.domi.furnace.server.players.GameProfile> sample) {}

    /** 상태 요청을 보낸 연결: 주소와 핸드셰이크 값(모르면 null·-1). */
    record StatusRequest(java.net.InetAddress address, String hostname, int hostPort, int clientProtocol) {}

    // ------------------------------------------------------------------ 3단계 둘째 묶음: 블록(모두 그 블록의 region 스레드)

    /**
     * BlockPhysicsEvent 를 물어볼 필요가 있는가 — 거짓이면 이웃 갱신 호출 지점이 blockPhysics 와 그 인자(블록 번호 변환)를 건너뛴다(필드 읽기).
     * 기본은 참(blockPhysics 를 직접 구현한 쪽이 항상 불리게). 서버 구현은 구독자가 있을 때만 참.
     */
    default boolean wantsBlockPhysics() { return true; }

    /** 이웃·모양 갱신 직전(sourceBlock 은 블록 id, 상태 아님). false 면 이 갱신을 무시한다. 아주 자주 불리므로 구독자가 없으면 곧바로 true. */
    default boolean blockPhysics(String dimension, Pos pos, int state, Pos sourcePos, int sourceBlock) { return true; }

    /** 레드스톤 세기 변화 직전: 적용할 새 세기. */
    default int blockRedstone(String dimension, Pos pos, int state, int oldCurrent, int newCurrent) { return newCurrent; }

    /** 피스톤 움직임 직전(extending 이 아니면 줄어듦, blocks 는 밀·부술 칸). false 면 취소. */
    default boolean piston(String dimension, Pos pos, int dir, boolean sticky, boolean extending, java.util.List<Pos> blocks) { return true; }

    /** 유체가 pos 에서 to 로 흐르기 직전(dir 은 Dir 번호). false 면 취소. */
    default boolean blockFromTo(String dimension, Pos pos, int state, Pos to, int dir) { return true; }

    /** 자라기 직전(pos 의 oldState 가 newState 로). false 면 취소. */
    default boolean blockGrow(String dimension, Pos pos, int oldState, int newState) { return true; }

    /** 불이 pos 를 태우기 직전. false 면 취소. */
    default boolean blockBurn(String dimension, Pos pos, int state, Pos fire) { return true; }

    /** 불이 붙기 직전(cause: IGNITE_*). false 면 취소. */
    default boolean blockIgnite(String dimension, Pos pos, int cause, Pos ignitingPos, Player player) { return true; }

    /**
     * CraftEventFactory.callBlockIgniteEvent(level, pos, igniter): 엔티티가 불을 붙이기 직전. 원인은 엔티티 종류로 정하고(엔드 수정·번개·화염구·화살, 나머지는
     * FLINT_AND_STEEL), 투사체면 쏜 쪽이 불을 붙인 엔티티다. false 면 취소.
     */
    default boolean blockIgnite(String dimension, Pos pos, Entity igniter) { return true; }

    /** 폭발이 불을 놓기 직전. source 는 터진 엔티티, sourcePlayer 는 플레이어가 폭발 엔티티일 때(둘 다 없을 수 있다). false 면 취소. */
    default boolean blockIgniteByExplosion(String dimension, Pos pos, Entity source, Player sourcePlayer) { return true; }

    int IGNITE_SPREAD = 0, IGNITE_LAVA = 1, IGNITE_FLINT_AND_STEEL = 2, IGNITE_FIREBALL = 3;

    /** 잎이 사라지기 직전. false 면 취소. */
    default boolean leavesDecay(String dimension, Pos pos, int state) { return true; }

    // ------------------------------------------------------------------ 3단계 둘째 묶음: 인벤토리

    /** 제작 결과를 정하기 직전(recipe 는 없으면 null): 결과 칸에 둘 스택. 메뉴 스레드에서. */
    default ItemStack prepareCraft(Player p, AbstractContainerMenu menu, String recipe, ItemStack result) { return result; }

    /** 크리에이티브 칸 놓기·버리기 직전(slot 1..45, 버리기는 -1): null 이면 취소. */
    default CreativeSet creativeSlot(Player p, int slot, ItemStack stack) { return new CreativeSet(stack, false); }

    /** 크리에이티브 이벤트 결과: 놓을 아이템과, 검사를 건너뛸지. */
    record CreativeSet(ItemStack item, boolean allow) {}

    /** 화로 결과를 꺼내며 경험치를 내기 직전: 낼 경험치. blockPos 는 화로 위치(x, y, z). */
    default int furnaceExtract(Player p, ItemStack stack, int count, int experience, int[] blockPos) { return experience; }

    /** 화로가 연료를 태우기 직전: null 이면 취소. 화로 region 스레드에서. */
    default FurnaceBurn furnaceBurn(String dimension, Pos pos, int state, ItemStack fuel, int burnTime) { return new FurnaceBurn(burnTime, true); }

    /** 화로 연료 이벤트 결과(consumeFuel 이 false 면 연료를 줄이지 않는다). */
    record FurnaceBurn(int burnTime, boolean consumeFuel) {}

    /** 화로가 굽기 직전: 나올 스택, null 이면 취소. */
    default ItemStack furnaceSmelt(String dimension, Pos pos, int state, ItemStack source, ItemStack result) { return result; }

    /** 깔때기가 옮기기 직전: 옮길 스택, null 이면 취소. 좌표는 각 용기를 찾은 자리. */
    default ItemStack inventoryMove(String dimension, org.domi.furnace.server.block.entity.HopperBlockEntity.Inv source, double sx, double sy, double sz,
                                    org.domi.furnace.server.block.entity.HopperBlockEntity.Inv destination, double dx, double dy, double dz,
                                    ItemStack item, boolean initiatorIsSource) { return item; }

    /** 깔때기가 땅의 아이템 엔티티를 빨아들이기 직전(Paper InventoryPickupItemEvent). 좌표는 깔때기를 찾은 자리. false 면 취소. */
    default boolean inventoryPickupItem(String dimension, org.domi.furnace.server.block.entity.HopperBlockEntity.Inv inventory, double x, double y, double z,
                                        org.domi.furnace.server.entity.ItemEntity item) { return true; }

    // ------------------------------------------------------------------ 3단계 셋째 묶음: 블록 번짐·형성·소멸(그 블록의 region 스레드)

    /** 눈·얼음·흑요석·콘크리트처럼 블록이 만들어지기 직전(pos 의 oldState 가 newState 로). false 면 취소. */
    default boolean blockForm(String dimension, Pos pos, int oldState, int newState) { return true; }

    /** 엔티티가 만든 블록(눈 골렘의 눈·차가운 걸음의 얼음·위더 장미 — Bukkit EntityBlockFormEvent). false 면 취소. */
    default boolean blockFormBy(String dimension, Pos pos, int oldState, int newState, org.domi.furnace.server.entity.Rider by) { return true; }

    /** 풀·균사체·버섯·덩굴·불이 source 에서 pos 로 번지기 직전. false 면 취소. */
    default boolean blockSpread(String dimension, Pos pos, Pos source, int oldState, int newState) { return true; }

    /** 얼음·눈 녹음, 불 꺼짐, 산호 죽음, 풀→흙 같은 소멸 직전(newState 는 공기일 수 있음). false 면 취소. */
    /** Paper LayeredCauldronBlock.changeLevel(CauldronLevelChangeEvent): 가마솥 내용물이 바뀌기 직전. 반환은 실제로 놓을 새 상태(처리기가 바꿀 수 있다), 취소면 -1. who 는 바꾼 엔티티(없으면 null). */
    default int cauldronLevelChange(String dimension, Pos pos, int oldState, int newState, Object who, String reason) { return newState; }

    /** CraftEventFactory.handleMoistureChangeEvent: 경작지 습도가 바뀌기 직전. 취소(거짓)면 그대로. */
    default boolean blockMoistureChange(String dimension, Pos pos, int oldState, int newState) { return true; }

    default boolean blockFade(String dimension, Pos pos, int oldState, int newState) { return true; }

    // ------------------------------------------------------------------ 3단계 셋째 묶음: 마법 부여·모루·양조

    /** 마법 부여대의 제안 한 칸(단서 마법 부여 id·레벨·비용). */
    record EnchantOffer(String enchantment, int level, int cost) {}

    /** 제안 세 칸(해당 없으면 null 칸)을 정한 뒤: 최종 제안, null 이면 취소. 메뉴 스레드에서. */
    default EnchantOffer[] prepareEnchant(Player p, AbstractContainerMenu menu, int[] table, ItemStack item, int bookshelves, EnchantOffer[] offers,
                                          boolean cancelled) { return offers; }

    /** 마법 부여 결과(비용·부여할 마법). */
    record EnchantApply(int expLevelCost, java.util.Map<String, Integer> enchants) {}

    /** 제안을 눌러 부여하기 직전: 최종 값, null 이면 취소. */
    default EnchantApply enchantItem(Player p, AbstractContainerMenu menu, int[] table, ItemStack item, int button, int cost, java.util.Map<String, Integer> enchants) {
        return new EnchantApply(cost, enchants);
    }

    /** 모루 결과 값. */
    record AnvilPrepared(ItemStack result, int repairCost, int maximumRepairCost) {}

    /** 모루 결과를 정한 직후: 바꾼 값, null 이면 그대로(구독자 없음 포함). */
    /** 작업대 결과가 정해진 직후(PrepareResultEvent): 바뀐 결과, 그대로면 null. */
    default ItemStack prepareResult(Player p, AbstractContainerMenu menu, ItemStack result) { return null; }

    default AnvilPrepared prepareAnvil(Player p, AbstractContainerMenu menu, ItemStack result, int repairCost, int maximumRepairCost, String renameText) { return null; }

    /** 모루 손상 결과: 취소거나, 손상된 뒤 모양(anvil·chipped_anvil·damaged_anvil, 없애면 null). */
    record AnvilDamage(boolean cancelled, String block) {}

    /** 모루가 손상되기 직전: block 은 서버가 정한 손상 뒤 모양(없애면 null). 바꾼 값, null 이면 그대로(구독자 없음 포함). */
    default AnvilDamage anvilDamaged(Player p, AbstractContainerMenu menu, String block) { return null; }

    /** 양조가 끝나 병을 바꾸기 직전(items 는 양조대 다섯 칸, results 는 병 세 칸에 들어갈 결과 — 처리기가 바꾸면 그 자리에서 고친다). false 면 취소. */
    default boolean brew(String dimension, Pos pos, ItemStack[] items, ItemStack[] results, int fuelLevel) { return true; }

    /** 양조대 연료 결과(consuming 이 false 면 블레이즈 가루를 줄이지 않는다). */
    record BrewFuel(int fuelPower, boolean consuming) {}

    /** 블레이즈 가루를 연료로 쓰기 직전: null 이면 취소(그 틱 전체를 멈춘다). */
    default BrewFuel brewingFuel(String dimension, Pos pos, ItemStack fuel, int fuelPower) { return new BrewFuel(fuelPower, true); }

    /** 화로 계열이 굽기를 시작할 때(진행 0): 처리기가 정한 총 굽는 시간. 구독자가 없으면 그대로. */
    default int furnaceStartSmelt(String dimension, Pos pos, ItemStack source, String recipeId, int totalCookTime) { return totalCookTime; }

    /** 모닥불에 음식을 올릴 때: 처리기가 정한 총 굽는 시간. 구독자가 없으면 그대로. */
    default int campfireStart(String dimension, Pos pos, ItemStack source, String recipeId, int totalCookTime) { return totalCookTime; }

    /** 퇴비통 퇴비 이벤트를 듣는 처리기가 있는가(Paper 는 늘 난수를 먼저 뽑고 불러서, 있을 때만 그 순서를 따른다). */
    default boolean wantsCompostEvent() { return false; }

    /** 퇴비통에 퇴비 아이템을 넣기 직전: who 가 있으면 EntityCompostItemEvent, 없으면 CompostItemEvent. 돌려줌: -1 취소, 0 단계 안 오름, 1 단계 오름. */
    default int compostItem(org.domi.furnace.server.entity.Rider who, String dimension, Pos pos, ItemStack stack, boolean willRaise) { return willRaise ? 1 : 0; }

    /** 블록 부수기 시작(BlockDamageEvent)을 듣는 처리기가 있는가. */
    default boolean wantsBlockDamage() { return false; }

    /** 부수기 시작: 돌려줌 null=취소, 아니면 처리기가 정한 instaBreak. */
    default Boolean blockDamage(Player p, String dimension, Pos pos, int face, ItemStack inHand, boolean instaBreak) { return instaBreak; }

    /** 부수기 도중 그만둠(BlockDamageAbortEvent). */
    default void blockDamageAbort(Player p, String dimension, Pos pos, ItemStack inHand) {}

    /** 발사기 던지기 이벤트를 듣는 처리기가 있는가. */
    default boolean wantsBlockDispense() { return false; }

    /** 던져질 아이템과 처음 속도 */
    record Dispensed(ItemStack item, double vx, double vy, double vz) {}

    /** 발사기가 아이템 개체를 던지기 직전: 처리기가 고친 값을 돌려준다. null 이면 취소. */
    default Dispensed blockDispense(String dimension, Pos pos, Dispensed what) { return what; }

    /** 종 울리기 직전(BellRingEvent): false 면 취소. ringer 는 울린 엔티티(없으면 null), dir 은 울리는 방향. */
    default boolean bellRing(String dimension, Pos pos, int dir, Object ringer) { return true; }

    /** 종이 습격자를 빛나게 하기 직전(BellResonateEvent): 처리기가 거른 목록을 돌려준다. */
    default java.util.List<org.domi.furnace.server.entity.LivingEntity> bellResonate(String dimension, Pos pos, java.util.List<org.domi.furnace.server.entity.LivingEntity> raiders) { return raiders; }

    /** 습격자 하나를 빛나게 하기 직전(BellRevealRaiderEvent): false 면 그 습격자는 건너뛴다. */
    default boolean bellRevealRaider(String dimension, Pos pos, org.domi.furnace.server.entity.LivingEntity raider) { return true; }

    /** 과녁 블록 맞음 이벤트(TargetHitEvent)를 듣는 처리기가 있는가. */
    default boolean wantsTargetHit() { return false; }

    /** 신호를 정한 뒤 켜기 앞: 처리기가 바꾼 신호 세기, 취소면 -1. */
    default int targetHit(org.domi.furnace.server.entity.Projectile projectile, String dimension, Pos pos, int face, int power) { return power; }

    /** 끝 드래곤 알 생성 이벤트(DragonEggFormEvent)를 듣는 처리기가 있는가. */
    default boolean wantsDragonEggForm() { return false; }

    /** 알을 놓기 직전: preCancelled(이미 드래곤을 잡은 적 있음)면 취소된 채 부른다. 놓아도 되면 true. 처리기가 없으면 preCancelled 의 반대. */
    default boolean dragonEggForm(String dimension, Pos pos, int oldState, int newState, boolean preCancelled) { return !preCancelled; }

    /** 블록이 다른 블록(물·피스톤)에게 부서질 때 이벤트(BlockBreakBlockEvent)를 듣는 처리기가 있는가. */
    default boolean wantsBlockBreakBlock() { return false; }

    /** 드롭(처리기가 목록을 바꿀 수 있다)과 경험치를 정한 뒤 놓기 전: 처리기가 바꾼 경험치를 돌려준다. 없으면 그대로. */
    default int blockBreakBlock(String dimension, Pos pos, Pos source, java.util.List<ItemStack> drops, int exp) { return exp; }

    /** 발사기 칸 내보내기 직전 이벤트(BlockPreDispenseEvent)를 듣는 처리기가 있는가. */
    default boolean wantsBlockPreDispense() { return false; }

    /** 내보내기 직전: false 면 취소(아무것도 안 한다). */
    default boolean blockPreDispense(String dimension, Pos pos, ItemStack stack, int slot) { return true; }

    /** 빈 발사기 실패 이벤트(BlockFailedDispenseEvent)를 듣는 처리기가 있는가. */
    default boolean wantsBlockFailedDispense() { return false; }

    /** 실패 소리를 내기 직전: 돌려준 값이 false 면 소리·게임 이벤트를 건너뛴다. */
    default boolean blockFailedDispense(String dimension, Pos pos) { return true; }

    /** 발사기 갑옷 입히기 이벤트를 듣는 처리기가 있는가. */
    default boolean wantsBlockDispenseArmor() { return false; }

    /** 입히기 직전: wearer 는 Player 또는 LivingEntity. 처리기가 고친 한 개 아이템을 돌려준다. null 이면 취소. */
    default ItemStack blockDispenseArmor(String dimension, Pos pos, Object wearer, ItemStack one) { return one; }

    /** 구조물(나무) 자람 이벤트를 듣는 처리기가 있는가. */
    default boolean wantsStructureGrow() { return false; }

    /** 나무가 놓이기 직전: blocks 는 {x,y,z,상태}. 처리기가 고친 목록을 돌려준다. null 이면 취소(아무것도 안 놓임). */
    default java.util.List<long[]> structureGrow(String dimension, Pos origin, String treeType, boolean bonemeal, Player who, java.util.List<long[]> blocks) { return blocks; }

    /** 뼛가루로 자란 블록 목록을 듣는 처리기(StructureGrowEvent·BlockFertilizeEvent)가 있는가. */
    default boolean wantsBonemealGrow() { return false; }

    /** 블록을 놓을 수 있는지 판정한 뒤(BlockCanBuildEvent): 처리기가 정한 값. who 는 플레이어가 아니면 null. */
    default boolean blockCanBuild(String dimension, org.domi.furnace.server.block.Pos pos, Object who, int state, boolean canBuild, int hand) { return canBuild; }

    /** 가위로 블록을 깎기 직전(PlayerShearBlockEvent): 떨어질 아이템, 취소면 null. */
    default java.util.List<ItemStack> shearBlock(String dimension, org.domi.furnace.server.block.Pos pos, Player who, ItemStack shears, int hand,
                                                 java.util.List<ItemStack> drops) {
        return drops;
    }

    /** 진동을 받기 직전(BlockReceiveGameEvent): 받을지. at 은 듣는 곳의 칸, source 는 일으킨 엔티티. */
    default boolean blockReceiveGameEvent(String dimension, org.domi.furnace.server.block.Pos at, String event, Object source, boolean canReceive) {
        return canReceive;
    }

    /** 스컬크 덩어리가 생기기 직전(SculkBloomEvent): 처리기가 정한 전하, 취소면 -1. */
    default int sculkBloom(String dimension, org.domi.furnace.server.block.Pos at, int charge) { return charge; }

    /** TNT 점화 직전(TNTPrimeEvent): 거짓이면 점화하지 않는다. cause 는 TntPrimeEvent.Cause 이름, who 는 일으킨 쪽. */
    default boolean tntPrime(String dimension, org.domi.furnace.server.block.Pos pos, String cause, Object who, org.domi.furnace.server.block.Pos source) { return true; }

    /** 부수는 금이 바뀔 때(BlockBreakProgressUpdateEvent). progress 는 0~1. */
    default void blockBreakProgress(String dimension, org.domi.furnace.server.block.Pos pos, float progress, Object breaker) {}

    default boolean wantsBlockBreakProgress() { return false; }

    /** 금고·시련 생성기가 보상을 내기 직전(BlockDispenseLootEvent): 낼 아이템, 취소면 null. who 는 없으면 null. */
    default java.util.List<ItemStack> blockDispenseLoot(String dimension, org.domi.furnace.server.block.Pos pos, Object who, java.util.List<ItemStack> loot, String lootTable) { return loot; }

    /** 금고의 전시 아이템을 바꾸기 직전(VaultDisplayItemEvent): 보일 아이템, 취소면 null. */
    default ItemStack vaultDisplayItem(String dimension, org.domi.furnace.server.block.Pos pos, ItemStack item) { return item; }

    /** 발사기 가위를 듣는 처리기가 있는가. */
    default boolean wantsBlockShear() { return false; }

    /** 발사기의 가위가 동물을 깎기 직전(BlockShearEntityEvent): 떨어질 아이템, 취소면 null. */
    default java.util.List<ItemStack> blockShearEntity(String dimension, org.domi.furnace.server.block.Pos dispenser, org.domi.furnace.server.entity.Entity target,
                                                       ItemStack tool, java.util.List<ItemStack> drops) { return drops; }

    /** 흐르는 액체의 양이 바뀌기 직전(FluidLevelChangeEvent): 놓을 블록 상태, 취소면 -1. */
    default int fluidLevelChange(String dimension, org.domi.furnace.server.block.Pos pos, int newState) { return newState; }

    /** 깔때기가 상대 용기를 찾은 뒤(HopperInventorySearchEvent): 쓸 용기, 없으면 null. source 는 꺼내는 쪽. */
    default org.domi.furnace.server.block.entity.HopperBlockEntity.Inv hopperSearch(String dimension, org.domi.furnace.server.block.Pos hopper,
            org.domi.furnace.server.block.Pos search, boolean source, org.domi.furnace.server.block.entity.HopperBlockEntity.Inv found) { return found; }

    /** 스펀지 흡수를 듣는 처리기가 있는가. */
    default boolean wantsSpongeAbsorb() { return false; }

    /** 스펀지가 바꿀 칸 {x,y,z,상태}: 처리기가 고친 목록, 취소면 null. */
    default java.util.List<long[]> spongeAbsorb(String dimension, org.domi.furnace.server.block.Pos sponge, java.util.List<long[]> blocks) { return blocks; }

    /**
     * 뼛가루(플레이어·발사기)가 자라게 한 블록 목록 {x,y,z,상태}: 나무면(treeType) StructureGrowEvent, 이어서 같은 목록으로 BlockFertilizeEvent.
     * 적용할 목록을 돌려준다. null 이면 취소(아무것도 안 바뀐다).
     */
    default java.util.List<long[]> bonemealGrow(String dimension, Pos clicked, String treeType, boolean byPlayer, Player who, java.util.List<long[]> blocks) { return blocks; }

    /** 표지판 글을 바꾼 직후(적용 전): 처리기가 줄을 바꾼 목록을 돌려준다. null 이면 취소(글 그대로). 구독자가 없으면 lines 그대로. */
    default java.util.List<org.domi.furnace.api.text.Text> signChange(Player who, String dimension, Pos pos, boolean front, java.util.List<org.domi.furnace.api.text.Text> lines) { return lines; }

    /** 잠 카운터가 100 에 닿는 틱(깊이 잠듦): false 면 취소(카운터를 Integer.MIN_VALUE 로 보낸다). */
    default boolean playerDeepSleep(Player p) { return true; }

    /** 플레이어가 원인인 피해가 들어가기 직전(Paper LivingEntity.actuallyHurt): false 면 그 플레이어의 공격 쿨다운을 초기화하지 않는다. */
    default boolean attackCooldownReset(Player attacker, org.domi.furnace.server.entity.Rider victim, float strength) { return true; }

    /** 구독자가 있는가(게임 이벤트는 매우 잦아 없으면 객체를 만들지 않는다). */
    default boolean listensGenericGameEvent() { return false; }

    /**
     * 게임 이벤트가 퍼지기 직전(Paper GenericGameEvent): 처리기가 정한 알림 반경, 취소면 -1. source 는 일으킨 엔티티(엔티티가 아니면 null 로 본다).
     */
    default int genericGameEvent(String dimension, String event, Pos pos, Object source, int radius) { return radius; }

    /** 리스폰을 마친 뒤(Paper PlayerPostRespawnEvent) 알림 — 플레이어 소유 스레드에서. */
    default void playerPostRespawn(Player p, String dimension, double x, double y, double z, float yaw, float pitch) {}

    /** 플레이어가 엔드 관문으로 건널 때(Paper PlayerTeleportEndGatewayEvent): 처리기가 정한 도착 위치(월드는 지금 월드), 취소면 null. 구독자가 없으면 그대로. */
    default TeleportTarget playerTeleportEndGateway(Player p, TeleportTarget to, Pos gateway) { return to; }

    /** 마녀가 물약을 다 마신 때(Paper WitchConsumePotionEvent): 처리기가 정한 물약, 취소면 null. 구독자가 없으면 그대로. */
    default ItemStack witchConsumePotion(org.domi.furnace.server.entity.Witch witch, ItemStack potion) { return potion; }

    /** 거북이 알 낳으려 파기 시작할 때(Paper TurtleStartDiggingEvent): false 면 취소. */
    default boolean turtleStartDigging(org.domi.furnace.server.entity.Turtle turtle, Pos pos) { return true; }

    /** 거북이 알을 낳기 직전(Paper TurtleLayEggEvent): 처리기가 정한 알 개수, 0 이면 취소. 구독자가 없으면 그대로. */
    default int turtleLayEgg(org.domi.furnace.server.entity.Turtle turtle, Pos pos, int eggs) { return eggs; }

    /** 염료로 양털을 물들이기 직전: 처리기가 정한 색 번호, 취소면 -1. 구독자가 없으면 color 그대로. */
    default int sheepDyeWool(org.domi.furnace.server.entity.Player player, org.domi.furnace.server.entity.Sheep sheep, int color) { return color; }

    /** 비콘이 켜졌다(80틱 점검에서 단 수 0 → 1 이상). */
    default void beaconActivated(String dimension, Pos pos) {}

    /** 비콘이 꺼졌다(80틱 점검에서 단 수 1 이상 → 0). */
    default void beaconDeactivated(String dimension, Pos pos) {}

    /** 비콘이 플레이어 하나에게 효과를 주기 직전: 줄 효과(처리기가 바꿀 수 있다), 취소면 null. 구독자가 없으면 effect 그대로. */
    default org.domi.furnace.server.effect.MobEffectInstance beaconEffect(String dimension, Pos pos, org.domi.furnace.server.entity.Player player,
                                                                          org.domi.furnace.server.effect.MobEffectInstance effect, boolean primary) { return effect; }

    /** 양조 시작 결과(Paper 처럼 남은 시간과 레시피 시간을 처리기가 바꿀 수 있다). */
    record BrewStart(int brewingTime, int recipeBrewTime) {}

    /** 끌던 몹을 묶을 매듭을 울타리에 놓은 직후(Paper 는 HangingPlaceEvent 를 면 SELF, 아이템 없음으로 부른다). false 면 취소 — 매듭을 없앤다. */
    default boolean leashKnotPlace(Entity knot, Player player, String dimension, Pos fence, int hand) { return true; }

    /** 끈 풀기 이벤트의 결과: 취소했는가, 끈 아이템을 떨구는가. */
    record Unleash(boolean cancelled, boolean dropLead) {}

    /** 끈이 풀리기 직전(Paper EntityUnleashEvent, player 가 있으면 PlayerUnleashEntityEvent). hand 는 player 가 있을 때만 뜻이 있다. */
    default Unleash entityUnleash(Entity e, org.domi.furnace.api.event.entity.UnleashReason reason, boolean dropLead, Player player, int hand) {
        return new Unleash(false, dropLead);
    }

    /** 플레이어가 e 를 holder(자기 자신이나 매듭)에 매기 직전(Paper PlayerLeashEntityEvent). false 면 취소. */
    default boolean playerLeashEntity(Entity e, org.domi.furnace.server.entity.Rider holder, Player player, int hand) { return true; }

    /** 양조를 시작할 때(연료 1 소모 직후): 구독자가 없으면 기본값. */
    default BrewStart brewingStart(String dimension, Pos pos, ItemStack source, int brewingTime) { return new BrewStart(brewingTime, 400); }

    // ------------------------------------------------------------------ 3단계 셋째 묶음: 탈것

    /** 탈것에 타기 직전(탈것의 region 스레드). false 면 취소. */
    default boolean entityMount(org.domi.furnace.server.entity.Rider rider, org.domi.furnace.server.entity.Rider vehicle) { return true; }

    /** 엔더맨이 쳐다본 플레이어를 공격할지(Paper EndermanAttackPlayerEvent). vanilla = 바닐라 판정, 돌려주는 값이 판정이다. */
    default boolean endermanAttackPlayer(Entity enderman, Player p, boolean vanilla) { return vanilla; }

    /** 엔더맨이 달아나는 순간 이동 직전(Paper EndermanEscapeEvent). false 면 이동하지 않는다. */
    default boolean endermanEscape(Entity enderman, org.domi.furnace.api.event.entity.EndermanEscapeEvent.Reason reason) { return true; }

    /** 플레이어 아닌 생물이 뛰기 직전(Paper EntityJumpEvent). false 면 뛰지 않는다. */
    default boolean entityJump(Entity e) { return true; }

    /** 몹이 target 칸으로 길을 찾기 직전(Paper EntityPathfindEvent). follow = 따라가는 대상, 없으면 null. false 면 그 칸을 뺀다. */
    default boolean entityPathfind(Entity mob, Pos target, org.domi.furnace.server.entity.Rider follow) { return true; }

    /** entityPathfind 를 듣는 플러그인이 있는가(없으면 길찾기 사이에 월드가 바뀌지 않는다). */
    default boolean listensToPathfind() { return false; }

    /** 엔티티가 월드에 들어왔다·빠졌다(Paper EntityAddToWorldEvent·EntityRemoveFromWorldEvent). region 사이를 넘을 때는 부르지 않는다. */
    default void entityInWorld(org.domi.furnace.server.entity.Rider e, String dimension, boolean added) {}

    /** 경험치 구슬 source 가 target 에 합쳐지기 직전(Paper ExperienceOrbMergeEvent). */
    default boolean experienceOrbMerge(Entity target, Entity source) { return true; }

    /** 해골 말 함정이 발동하기 직전(Paper SkeletonHorseTrapEvent). */
    default boolean skeletonHorseTrap(Entity horse, java.util.List<Player> eligible) { return true; }

    /** 슬라임이 뛰며 떠돌려 한다(Paper SlimeWanderEvent) · 헤엄치려 한다(SlimeSwimEvent). */
    default boolean slimeWander(Entity slime, boolean swim) { return true; }

    /** 슬라임이 표적을 쫓으려 한다(Paper SlimeTargetLivingEntityEvent). */
    default boolean slimeTarget(Entity slime, org.domi.furnace.server.entity.Rider target) { return true; }

    /** 슬라임이 새 방향을 골랐다(Paper SlimeChangeDirectionEvent). 쓸 방향, 취소면 NaN. */
    default float slimeChangeDirection(Entity slime, float yaw) { return yaw; }

    /** 슬라임이 갈라지기 직전(Paper SlimeSplitEvent). 나올 수, 취소면 0. */
    default int slimeSplit(Entity slime, int count) { return count; }

    /** {@link #entityTransform} 의 여러 마리 판(슬라임 갈라짐). */
    default boolean entityTransform(Entity from, java.util.List<? extends Entity> to, String reason) { return true; }

    /** 엔티티·플레이어의 몸이 닿은 블록이 일을 하기 직전(Paper EntityInsideBlockEvent). false 면 그 블록은 이번에 아무것도 하지 않는다. */
    default boolean entityInsideBlock(org.domi.furnace.server.entity.Rider e, Pos pos) { return true; }

    /** {@link #entityInsideBlock} 을 듣는가. */
    default boolean listensInsideBlock() { return false; }

    /** 엔티티가 아이템을 떨어뜨리기 직전(Paper EntityDropItemEvent). false 면 넣지 않는다. */
    default boolean entityDropItem(org.domi.furnace.server.entity.Rider e, Entity item) { return true; }

    /** 양의 털이 다시 자라기 직전(Paper SheepRegrowWoolEvent). */
    default boolean sheepRegrowWool(Entity sheep) { return true; }

    /** 발전 과제 조건을 채운 순간(Paper PlayerAdvancementCriterionGrantEvent). false 면 되돌린다. */
    default boolean playerCriterionGrant(Player p, String advancement, String criterion) { return true; }

    /** 활·쇠뇌에 쓸 화살 후보(Paper PlayerReadyArrowEvent). false 면 건너뛴다. */
    default boolean playerReadyArrow(Player p, ItemStack bow, ItemStack arrow) { return true; }

    /** 화분에 심기·꺼내기 직전(Paper PlayerFlowerPotManipulateEvent). */
    default boolean playerFlowerPot(Player p, Pos pot, ItemStack item, boolean placing) { return true; }

    /** 표지판 편집 화면을 열기 직전(Paper PlayerOpenSignEvent). */
    default boolean playerOpenSign(Player p, Pos sign, boolean front, org.domi.furnace.api.event.player.PlayerOpenSignEvent.Cause cause) { return true; }

    /** 가운데 버튼으로 아이템 고르기(Paper PlayerPickItemEvent). {올 단축 칸, 있는 칸}, 취소면 null. */
    default int[] playerPickItem(Player p, int target, int source, org.domi.furnace.server.block.Pos block,
            org.domi.furnace.server.entity.Entity entity, boolean includeData) { return new int[] {target, source}; }

    /** 때리기 처리를 시작하기 직전(Paper PrePlayerAttackEntityEvent). */
    default boolean prePlayerAttack(Player p, org.domi.furnace.server.entity.Rider target, boolean willAttack) { return true; }

    /** 탈것이 옆으로 블록에 부딪혔다(Paper VehicleBlockCollisionEvent). */
    default void vehicleBlockCollision(Entity vehicle, Pos block, double dx, double dy, double dz) {}

    /** {@link #vehicleBlockCollision} 을 듣는가. */
    default boolean listensVehicleBlockCollision() { return false; }

    /** 보트·수레가 other 와 부딪혔다(Paper VehicleEntityCollisionEvent). false 면 밀지도 태우지도 않는다. */
    default boolean vehicleEntityCollision(Entity vehicle, org.domi.furnace.server.entity.Rider other) { return true; }

    /** 달걀이 깨질 때 부화할 수와 종류. */
    record EggHatch(boolean hatching, int count, String type) {}

    /** 달걀이 깨진다(Paper PlayerEggThrowEvent — 던진 이가 플레이어일 때 → ThrownEggHatchEvent). */
    default EggHatch eggHatch(Entity egg, Player thrower, EggHatch vanilla) { return vanilla; }

    /** 박힌 화살을 줍기 직전(Paper PlayerPickupArrowEvent). item 은 월드 밖 아이템 엔티티 — 처리기가 바꾼 아이템을 부른 쪽이 읽는다. false 면 줍지 않는다. */
    default boolean playerPickupArrow(Player p, org.domi.furnace.server.entity.ItemEntity item, Entity arrow) { return true; }

    /** {@link #playerPickupArrow} 를 듣는가. */
    default boolean listensPickupArrow() { return false; }

    /** 플레이어 인벤토리 칸이 바뀌었다(Paper PlayerInventorySlotChangeEvent). 발전 과제 판정을 이어도 되면 참. */
    default boolean playerInventorySlotChange(Player p, int rawSlot, int slot, ItemStack before, ItemStack after) { return true; }

    /** 상인에게 거래가 생기기 직전(Paper VillagerAcquireTradeEvent). 쓸 거래, 취소면 null. */
    default org.domi.furnace.server.trade.MerchantOffer villagerAcquireTrade(Entity merchant, org.domi.furnace.server.trade.MerchantOffer offer) { return offer; }

    /** 거래를 다시 채우기 직전(Paper VillagerReplenishTradeEvent). false 면 사용 횟수를 그대로 둔다. */
    default boolean villagerReplenishTrade(Entity merchant, org.domi.furnace.server.trade.MerchantOffer offer) { return true; }

    /** 스폰 직전 이벤트의 결과: 이어 간다 · 이 한 마리만 건너뛴다 · 이번 시도 전체를 그만둔다. */
    enum PreSpawn { GO, SKIP, ABORT }

    /** 몹을 만들기 전, 자리만 고른 순간(Paper PreCreatureSpawnEvent). reason 은 CreatureSpawnEvent 이유 이름. */
    default PreSpawn preCreatureSpawn(String dimension, double x, double y, double z, String type, String reason) { return PreSpawn.GO; }

    /** 스포너(Paper PreSpawnerSpawnEvent). */
    default PreSpawn preSpawnerSpawn(String dimension, double x, double y, double z, String type, Pos spawner) { return PreSpawn.GO; }

    /** 팬텀(Paper PhantomPreSpawnEvent). */
    default PreSpawn phantomPreSpawn(String dimension, Pos at, Player target) { return PreSpawn.GO; }

    /** 플레이어가 아닌 살아 있는 엔티티가 이 틱에 움직였다(Paper EntityMoveEvent). null 이면 그대로, 아니면 거기로 옮긴다. */
    default TeleportTarget entityMove(Entity e, double fx, double fy, double fz, float fyaw, float fpitch) { return null; }

    /** {@link #entityMove} 를 듣는가. */
    default boolean listensEntityMove() { return false; }

    /** 엔티티의 한 지점을 오른쪽 클릭(INTERACT_AT, Paper PlayerInteractAtEntityEvent). x·y·z 는 엔티티 위치에서 잰 값. false 면 취소. */
    default boolean playerInteractAtEntity(Player p, org.domi.furnace.server.entity.Rider target, int hand, ItemStack inHand, float x, float y, float z) { return true; }

    /** 다른 플레이어를 오른쪽 클릭(INTERACT). false 면 취소. */
    default boolean playerInteractPlayer(Player p, Player target, int hand, ItemStack inHand) { return true; }

    /** 갑옷 거치대 장비를 바꾸기 직전(Paper PlayerArmorStandManipulateEvent). false 면 그대로 둔다. */
    default boolean armorStandManipulate(Player p, Entity stand, ItemStack inHand, ItemStack onStand, org.domi.furnace.server.entity.EquipmentSlot slot, int hand) { return true; }

    /** {@link #entityAirChange} 의 취소. */
    int AIR_CANCELLED = Integer.MIN_VALUE;

    /** 공기를 바꾸기 직전(Paper EntityAirChangeEvent). 이벤트가 정한 값 또는 {@link #AIR_CANCELLED}. */
    default int entityAirChange(org.domi.furnace.server.entity.Rider who, int amount) { return amount; }

    /** 공기 이벤트를 듣는가 — 플레이어는 값 잠금 밖에서 불러야 해서 따로 묻는다. */
    default boolean listensAirChange() { return false; }

    /** 플레이어가 엔티티나 다른 플레이어를 그만 본다(Paper PlayerUntrackEntityEvent). */
    default void playerUntrackEntity(Player viewer, org.domi.furnace.server.entity.Rider e) {}

    /** {@link #playerUntrackEntity} 를 듣는가. */
    default boolean listensUntrack() { return false; }

    /** 플레이어가 엔티티를 보기 시작한다(스폰 묶음을 보내기 바로 전, Paper PlayerTrackEntityEvent 자리). 엔티티 소유 region 스레드에서. */
    default boolean playerTrackEntity(Player viewer, org.domi.furnace.server.entity.Rider e) { return true; }

    /** 관찰자에게 플레이어가 다시 보이게 됐다(Paper trackAndShowEntity 의 PlayerShowEntityEvent — 지금은 프로필 교체의 재등록). 관찰자 region 스레드에서. */
    default void playerShowPlayer(Player viewer, Player shown) {}

    /** 탈것에서 내리기 직전(cancellable 이 false 면 취소해도 소용없다 — 호출한 쪽이 반환값을 무시한다). false 면 취소. */
    default boolean entityDismount(org.domi.furnace.server.entity.Rider rider, org.domi.furnace.server.entity.Rider vehicle, boolean cancellable, org.domi.furnace.api.event.entity.DismountReason reason) { return true; }

    // ------------------------------------------------------------------ 3단계 셋째 묶음: 낚시·차원문·책

    /** playerFish 의 hand: 낚싯대를 든 손(0=주 손, 1=보조 손, -1=없음 — FAILED_ATTEMPT·BITE·LURED). */
    int FISH_FISHING = 0, FISH_CAUGHT_FISH = 1, FISH_CAUGHT_ENTITY = 2, FISH_IN_GROUND = 3, FISH_FAILED_ATTEMPT = 4, FISH_REEL_IN = 5, FISH_BITE = 6, FISH_LURED = 7;

    /** 낚시 상태 변화(hook 의 region 스레드). 취소면 -1, 아니면 떨어뜨릴 경험치. caughtEntity·caughtPlayer 는 얻은 아이템·걸린 것(없으면 둘 다 null). */
    default int playerFish(Player p, Entity hook, Entity caughtEntity, Player caughtPlayer, int state, int exp, int hand) { return exp; }

    int PORTAL_NETHER = 0, PORTAL_END = 1, PORTAL_GATEWAY = 2;

    /** 플레이어가 차원문으로 넘어가기 직전(목적 차원만 안다). false 면 취소. */
    default boolean playerPortal(Player p, String toDimension, int cause) { return true; }

    /** 플레이어가 아닌 엔티티가 차원문으로 넘어가기 직전. false 면 취소. */
    default boolean entityPortal(Entity e, String toDimension, int cause) { return true; }

    /**
     * 플레이어가 지옥문·엔드 포털로 넘어가기 직전, 도착 자리를 아는 판(Paper ServerPlayer.callPortalEvent). 이벤트가 정한 값을 돌려주고 취소면 null.
     * 기본은 목적 차원만 묻는 판.
     */
    default org.domi.furnace.server.entity.PortalTravel.Exit playerPortal(Player p, org.domi.furnace.server.entity.PortalTravel.Exit exit, int cause) {
        return playerPortal(p, exit.dimension(), cause) ? exit : null;
    }

    /** 플레이어가 아닌 엔티티의 같은 판(Paper Entity.callPortalEvent). */
    default org.domi.furnace.server.entity.PortalTravel.Exit entityPortal(Entity e, org.domi.furnace.server.entity.PortalTravel.Exit exit, int cause) {
        return entityPortal(e, exit.dimension(), cause) ? exit : null;
    }

    /** EntityPortalEvent 를 듣는가 — 도착 높이를 목적 차원에서 먼저 알아와야 하는 포털(엔드에서 나가기)이 본다. */
    default boolean listensEntityPortal() { return false; }

    /** 차원문 칸에 닿은 틱마다(Paper EntityPortalEnterEvent). cause 는 PORTAL_*. false 면 닿지 않은 것으로 친다. */
    default boolean entityPortalEnter(org.domi.furnace.server.entity.Rider who, Pos pos, int cause) { return true; }

    /** 지옥문 대기가 찬 순간(Paper EntityPortalReadyEvent). 갈 차원 이름("" 은 없음)을 받아 이벤트가 정한 것을 돌려준다. null 이면 취소(대기를 처음부터). */
    default String entityPortalReady(org.domi.furnace.server.entity.Rider who, String toDimension) { return toDimension; }

    /** 플러그인 teleport 의 도착 위치(차원 키·좌표·회전). */
    record TeleportTarget(String dimension, double x, double y, double z, float yaw, float pitch) {}

    /**
     * 플레이어가 아닌 엔티티의 플러그인 teleport 직전(Paper EntityTeleportEvent, 소유 region 스레드에서). 취소했거나 도착 위치를 비웠으면 null,
     * 아니면 이벤트가 정한 도착 위치(구독자가 없으면 to 그대로). 다른 차원으로 가면 차원을 건너기 직전에 {@link #entityChangeDimension} 으로 한 번 더 부른다.
     */
    default TeleportTarget entityTeleport(Entity e, TeleportTarget to) { return to; }

    /** 차원 이동(Entity#changeDimension)의 도착 위치(차원 키·좌표·회전)와 도착 속도. */
    record Arrival(String dimension, double x, double y, double z, float yaw, float pitch, double vx, double vy, double vz) {}

    /**
     * 플레이어가 아닌 엔티티의 차원 이동 이벤트({@link #entityChangeDimension})를 듣는 구독자가 있는가. 없으면 차원문 경로는 목적지를 먼저 정해
     * 돌아오지 않고 곧바로 건넌다(이벤트가 없으면 결과가 같다).
     */
    default boolean listensEntityChangeDimension() { return false; }

    /**
     * Paper Entity#changeDimension 의 플러그인 이벤트(플레이어가 아닌 엔티티, 소유 region 스레드에서, 도착 위치가 정해진 뒤 떠나기 전):
     * EntityTeleportEvent(엔드 관문 칸 gateway 가 있으면 Paper EntityTeleportEndGatewayEvent) — 취소했거나 도착 위치를 비웠으면 null.
     * 그다음 inPortal(포털 처리 중)이면 EntityPortalExitEvent — 취소하지 않았고 도착 위치가 있으면 그 위치·도착 속도를 쓴다. 결과 도착.
     */
    default Arrival entityChangeDimension(Entity e, Arrival to, Pos gateway, boolean inPortal) { return to; }

    /** 비가 바뀌기 직전(WeatherChangeEvent). cause: WorldClock.CAUSE_*. false 면 취소. */
    default boolean weatherChange(String dimension, boolean to, int cause) { return true; }

    /** 천둥이 바뀌기 직전(ThunderChangeEvent). cause: WorldClock.CAUSE_*. false 면 취소. */
    default boolean thunderChange(String dimension, boolean to, int cause) { return true; }

    /** 하루 시각이 건너뛰기 직전(TimeSkipEvent). reason: WorldClock.SKIP_*. 취소면 empty, 아니면 플러그인이 고쳤을 수 있는 건너뛸 양. */
    default java.util.OptionalLong timeSkip(String dimension, int reason, long amount) { return java.util.OptionalLong.of(amount); }

    /** 번개가 월드에 들어가기 직전(LightningStrikeEvent). cause: LIGHTNING_* . false 면 취소. */
    default boolean lightningStrike(Entity bolt, int cause) { return true; }

    int LIGHTNING_COMMAND = 0, LIGHTNING_CUSTOM = 1, LIGHTNING_SPAWNER = 2, LIGHTNING_TRIDENT = 3, LIGHTNING_TRAP = 4, LIGHTNING_WEATHER = 5,
            LIGHTNING_ENCHANTMENT = 6, LIGHTNING_UNKNOWN = 7;

    /** 불로 지옥문을 만들기 직전(blocks 는 채울 칸). false 면 취소. */
    default boolean portalCreate(String dimension, java.util.List<PortalBlock> blocks, int reason, Object entity) { return true; }

    /** PortalCreateEvent 에 실리는 바뀔 블록(칸과 새 상태). reason: PORTAL_FIRE·PORTAL_NETHER_PAIR·PORTAL_END_PLATFORM, entity: 서버 Entity·Player 또는 null. */
    record PortalBlock(Pos pos, int state) {}

    int PORTAL_FIRE = 0, PORTAL_NETHER_PAIR = 1, PORTAL_END_PLATFORM = 2;

    /**
     * 전리품 표가 컨테이너를 채우기 직전(Paper LootGenerateEvent): 표를 굴린 {@code loot}(빈 스택 포함)를 플러그인이 보고 고친다. 컨테이너를 가진 스레드에서.
     * 돌려주는 목록이 칸에 나뉘고, 취소했으면 null. 처리기가 없으면 받은 그대로.
     */
    default java.util.List<org.domi.furnace.server.loot.LootStack> lootGenerate(String dimension, String lootTable,
            org.domi.furnace.api.entity.Entity thisEntity, org.domi.furnace.api.entity.Entity killer, Pos containerBlock,
            org.domi.furnace.api.entity.Entity containerEntity, Object holderToken, double[] origin, float luck,
            java.util.List<org.domi.furnace.server.loot.LootStack> loot, boolean plugin) { return loot; }

    /**
     * 전리품 용기를 다시 채우기 직전(Paper LootableInventoryReplenishEvent, lootables.auto-replenish 일 때만): 연 플레이어와
     * 용기(블록이면 {@code containerBlock}, 엔티티면 {@code containerEntity}). 이벤트는 "털 수 없음"이면 취소된 채로 시작한다.
     * 채우면 참. 처리기가 없으면 {@code canPlayerLoot} 그대로.
     */
    default boolean lootableReplenish(String dimension, org.domi.furnace.api.entity.Player player, Pos containerBlock,
            org.domi.furnace.api.entity.Entity containerEntity, boolean canPlayerLoot) { return canPlayerLoot; }

    /** 월드 경계 중심을 바꾸기 직전(Paper WorldBorderCenterChangeEvent): 쓸 새 중심 {x, z}, 취소면 null. */
    default double[] borderCenterChange(String dimension, double oldX, double oldZ, double newX, double newZ) { return new double[] {newX, newZ}; }

    /** 월드 경계 크기를 바꾸기 직전(Paper WorldBorderBoundsChangeEvent): 쓸 크기·시간, 취소면 null. */
    default org.domi.furnace.server.world.WorldBorder.Bounds borderBoundsChange(String dimension, boolean started, double oldSize, double newSize, long duration) {
        return new org.domi.furnace.server.world.WorldBorder.Bounds(newSize, duration);
    }

    /** 월드 경계 보간이 끝나 정적 크기로 바뀌기 직전(Paper WorldBorderBoundsChangeFinishEvent). */
    default void borderBoundsFinish(String dimension, double from, double to, double durationMs) {}

    /** 책 편집 결과(제목이 null 이 아니면 서명). */
    record BookEdit(java.util.List<String> pages, String title, String author, java.util.List<org.domi.furnace.api.text.Text> pageTexts) {
        public BookEdit(java.util.List<String> pages, String title) { this(pages, title, null, null); }
    }

    /** 깃펜 책 저장·서명 직전(연결 스레드): 최종 값, null 이면 취소. */
    /** custom_click_action(플레이 단계). payload 는 NBT 값이고 없으면 null. */
    default void customClick(Player p, String id, Object payload) {}

    default BookEdit editBook(Player p, int slot, java.util.List<String> previousPages, java.util.List<String> pages, String title) { return new BookEdit(pages, title); }

    /** 투척 물약이 걸 대상과 세기(Paper PotionSplashEvent). 쓸 표, 취소면 null. */
    default java.util.Map<org.domi.furnace.server.entity.Rider, Double> potionSplash(Entity potion, org.domi.furnace.server.entity.Projectile.Hit hit, java.util.Map<org.domi.furnace.server.entity.Rider, Double> affected) { return affected; }

    /** 물병이 적실 대상: 다칠 것, 물기를 채울 것, 불이 꺼질 것. */
    record WaterSplash(java.util.List<org.domi.furnace.server.entity.Rider> damage, java.util.List<org.domi.furnace.server.entity.Rider> rehydrate, java.util.List<org.domi.furnace.server.entity.Rider> extinguish) {}

    /** 물이 든 투척 물약(Paper WaterBottleSplashEvent). 쓸 대상, 취소면 null. */
    default WaterSplash waterSplash(Entity potion, org.domi.furnace.server.entity.Projectile.Hit hit, WaterSplash given) { return given; }

    /** 지속 물약의 구름을 넣기 직전(LingeringPotionSplashEvent): 빈 구름을 넣어도 되는지, 취소면 null. */
    default Boolean lingeringSplash(Entity potion, org.domi.furnace.server.entity.Projectile.Hit hit, Entity cloud) { return false; }

    /** 경험치 병의 경험치와 깨지는 효과(ExpBottleEvent). */
    record ExpBottle(int experience, boolean showEffect) {}

    default ExpBottle expBottle(Entity bottle, org.domi.furnace.server.entity.Projectile.Hit hit, int experience) { return new ExpBottle(experience, true); }

    /** 효과 구름이 걸 대상(AreaEffectCloudApplyEvent). 쓸 목록, 취소면 빈 목록. */
    default java.util.List<org.domi.furnace.server.entity.Rider> cloudApply(Entity cloud, java.util.List<org.domi.furnace.server.entity.Rider> targets) { return targets; }

    /** 스포너가 만든 엔티티를 넣기 직전(SpawnerSpawnEvent). 스포너 수레면 spawner 가 null. 취소면 false. */
    default boolean spawnerSpawn(Entity e, String dimension, Pos spawner) { return true; }

    /** 시련 스포너가 만든 엔티티를 넣기 직전(TrialSpawnerSpawnEvent). 취소면 false. */
    default boolean trialSpawnerSpawn(Entity e, String dimension, Pos spawner) { return true; }

    /** 번개를 맞은 돼지·주민이 바뀌기 직전(Paper PigZapEvent·EntityZapEvent). 취소면 false. */
    default boolean entityZap(Entity e, Entity bolt, Entity replacement) { return true; }

    /** 주민 직업이 바뀌기 직전(VillagerCareerChangeEvent). 쓸 직업(짧은 이름), 취소면 null. */
    default String villagerCareer(org.domi.furnace.server.entity.Villager v, String profession, boolean employed) { return profession; }

    /** 동물이 사랑 모드에 들기 직전(EntityEnterLoveModeEvent). 이어질 틱 수, 취소면 null. */
    default Integer enterLoveMode(Entity animal, Player player, int ticks) { return ticks; }

    /** 우민이 주문을 쓰기 직전(EntitySpellCastEvent). 취소면 false. */
    default boolean spellCast(Entity caster, String spell) { return true; }

    /** 박쥐가 깨거나 매달리기 직전(BatToggleSleepEvent). 취소면 false. */
    default boolean batToggleSleep(Entity bat, boolean awake) { return true; }

    /** 피글린의 물물교환 답례(PiglinBarterEvent). 던질 목록, 취소면 null. */
    default java.util.List<ItemStack> piglinBarter(Entity piglin, ItemStack input, java.util.List<ItemStack> outcome) { return outcome; }

    /** 탄 말이 뛰려 할 때(HorseJumpEvent). 취소면 false. */
    default boolean horseJump(Entity horse, float power) { return true; }

    /** 스트라이더가 떨기 시작하거나 멈추기 직전(StriderTemperatureChangeEvent). 취소면 false. */
    default boolean striderTemperature(Entity strider, boolean shivering) { return true; }

    /** 마녀가 물약을 마시려 손에 쥐기 직전(Paper WitchReadyPotionEvent). 쥘 물약, 취소면 빈 아이템. */
    default ItemStack witchReadyPotion(Entity witch, ItemStack potion) { return potion; }

    /** 거북·개구리·스니퍼가 알을 갖기 직전(Paper EntityFertilizeEggEvent). 쓸 경험치, 취소면 null. */
    default Integer fertilizeEgg(Entity mother, Entity father, Player breeder, ItemStack bredWith, int experience) { return experience; }

    /** 몸에 박힌 화살 수가 바뀌기 직전(ArrowBodyCountChangeEvent). 쓸 수, 취소면 null. */
    default Integer arrowCountChange(org.domi.furnace.server.entity.Rider e, int oldAmount, int newAmount, boolean reset) { return newAmount; }

    /** 허기 소모가 쌓이기 직전(EntityExhaustionEvent). 쌓을 양, 취소면 NaN. */
    default float exhaustion(Player p, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason reason, float amount) { return amount; }

    /** 모르던 조합법을 배우기 직전(PlayerRecipeDiscoverEvent). 취소면 false. */
    default boolean recipeDiscover(Player p, String recipe) { return true; }

    /** 조합법 책에서 누른 조합법과 모두 채우기. */
    record RecipeClick(String recipe, boolean makeAll) {}

    /** 조합법 책 누르기(Paper PlayerRecipeBookClickEvent). 쓸 값, 취소면 null. */
    default RecipeClick recipeBookClick(Player p, String recipe, boolean makeAll) { return new RecipeClick(recipe, makeAll); }

    default boolean wantsRecipeBookSettings() { return false; }

    /** 조합법 책 설정이 바뀌기 직전(PlayerRecipeBookSettingsChangeEvent). type 은 바닐라 순서(제작대·화로·용광로·훈연기). */
    default void recipeBookSettings(Player p, int type, boolean open, boolean filtering) {}

    /** 열매를 손으로 따기 직전(PlayerHarvestBlockEvent). 떨어뜨릴 것들, 취소면 null. */
    default java.util.List<ItemStack> harvestBlock(Player p, String dimension, Pos pos, int state, java.util.List<ItemStack> drops) { return drops; }

    /** 물 양동이로 몹을 담기 직전(PlayerBucketEntityEvent·PlayerBucketFishEvent). 받을 양동이, 취소면 null. */
    default ItemStack bucketEntity(Player p, Entity mob, ItemStack held, ItemStack filled, int hand) { return filled; }

    default boolean wantsUseUnknownEntity() { return false; }

    /** 서버에 없는 엔티티 번호를 누르거나 때림(Paper PlayerUseUnknownEntityEvent). at 은 누른 자리 {x, y, z} 또는 null. */
    default void useUnknownEntity(Player p, int entityId, boolean attack, int hand, double[] at) {}

    /** 습격을 일으키거나 키우기 직전(RaidTriggerEvent). 취소면 false. */
    default boolean raidTrigger(org.domi.furnace.server.world.raid.Raid raid, Player player) { return true; }

    /** 파도 하나가 다 나온 직후(RaidSpawnWaveEvent). */
    default void raidSpawnWave(org.domi.furnace.server.world.raid.Raid raid, Entity leader, java.util.List<? extends Entity> raiders) {}

    /** 습격이 이기거나 진 직후(RaidFinishEvent). */
    default void raidFinish(org.domi.furnace.server.world.raid.Raid raid, java.util.List<Player> winners) {}

    /** 습격이 멈추기 직전(RaidStopEvent). */
    default void raidStop(org.domi.furnace.server.world.raid.Raid raid, org.domi.furnace.api.event.world.RaidStopEvent.Reason reason) {}

    /** 서버가 넘기고 계속 도는 안쪽 오류(ServerInternalErrorEvent). async 는 틱 스레드 밖(파일 스레드)인가. */
    default void internalError(String message, Throwable error, boolean async) {}
}
