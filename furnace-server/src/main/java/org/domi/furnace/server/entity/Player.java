// 플레이어 엔티티 상태(region 스레드 소유). 채널로 패킷 전송(eventLoop 마샬).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.i18n.Lang;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.server.config.Config;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.world.ChunkPos;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.player.Player")
public sealed class Player implements Targetable, Rider, org.domi.furnace.server.map.MapData.Viewer, org.domi.furnace.server.world.waypoint.WaypointBearer permits DrivenPlayer {
    /** Paper Entity.lastLavaContact: 마지막 용암 훑기에서 닿은 칸(용암 피해의 블록), 용암 밖이면 null. 소유 region 스레드만. */
    org.domi.furnace.server.block.Pos lastLavaContact;

    public org.domi.furnace.server.block.Pos lastLavaContactPos() { return lastLavaContact; }

    public void setLastLavaContactPos(org.domi.furnace.server.block.Pos p) { lastLavaContact = p; }

    /** {@link Entity#lastDamageCancelled} 의 플레이어판. */
    public boolean lastDamageCancelled;

    private Targetable lastHurtByMob, lastHurtMob;
    private int combatTicks, lastHurtByMobTimestamp, lastHurtMobTimestamp;

    /** 바닐라 lastHurtByPlayer·lastHurtByPlayerTime(플레이어가 때리면 100틱 동안 남는다). */
    private Player lastHurtByPlayer;
    private int lastHurtByPlayerTime;

    /** 틱마다 1 올라가는 전투 시계(LivingEntity.tickCount 에 해당). LivingEntity.baseTick 처럼 오래된 피격 기록을 지운다. */
    /** 전투 시계 값(바닐라 LivingEntity.tickCount 자리). */
    public int combatTicks() { return combatTicks; }

    void combatTick() {
        combatTicks++;
        if (lastHurtByPlayerTime > 0) lastHurtByPlayerTime--;
        else lastHurtByPlayer = null;
        if (lastHurtByMob != null) {
            if (!lastHurtByMob.isAlive()) setLastHurtByMob(null);
            else if (combatTicks - lastHurtByMobTimestamp > 100) setLastHurtByMob(null);
        }
    }

    /** LivingEntity.hurt: 원인 엔티티가 플레이어면 lastHurtByPlayerTime = 100. */
    void markHurtByPlayer(Player p) {
        lastHurtByPlayer = p;
        lastHurtByPlayerTime = 100;
    }

    /** 바닐라 setLastHurtByPlayer: 플레이어 기록만 바꾸고 100 틱(몹 기록은 그대로). */
    public void setLastHurtByPlayerOnly(Player p) {
        lastHurtByPlayer = p;
        lastHurtByPlayerTime = 100;
    }

    /** 바닐라 discardFriction. 플레이어의 이동은 클라이언트가 정해 서버 물리에는 쓰이지 않고, 플러그인이 쓴 값을 든다. */
    public volatile boolean discardFriction;

    /** 마지막으로 때린 플레이어(없으면 null). */
    public Player lastHurtByPlayer() { return lastHurtByPlayer; }

    /** Paper setKiller: 그 플레이어(null 이면 지운다), 몹 기록도 같게, 100 틱. */
    public void setKillerPlayer(Player p) {
        lastHurtByPlayer = p;
        setLastHurtByMob(p);
        lastHurtByPlayerTime = p == null ? 0 : 100;
    }

    /** 바닐라 getKillCredit: lastHurtByPlayer, 없으면 lastHurtByMob. */
    public Targetable getKillCredit() { return lastHurtByPlayer != null ? lastHurtByPlayer : lastHurtByMob; }

    /** 리스폰: 바닐라는 새 엔티티라 피격 기록이 없다. */
    void clearHurtRecords() {
        lastHurtByMob = null;
        lastHurtByPlayer = null;
        lastHurtByPlayerTime = 0;
    }

    @Override public Targetable getLastHurtByMob() { return lastHurtByMob; }

    @Override public int getLastHurtByMobTimestamp() { return lastHurtByMobTimestamp; }

    public void setLastHurtByMob(Targetable t) {
        lastHurtByMob = t;
        lastHurtByMobTimestamp = combatTicks;
    }

    @Override public Targetable getLastHurtMob() { return lastHurtMob; }

    @Override public int getLastHurtMobTimestamp() { return lastHurtMobTimestamp; }

    public void setLastHurtMob(Targetable t) {
        lastHurtMob = t instanceof EnderDragonPart ? null : t;   // 바닐라: LivingEntity 가 아니면 null
        lastHurtMobTimestamp = combatTicks;
    }


    private final int entityId;
    private final UUID uuid;
    /** 접속 때의 이름(바뀌지 않는다) — Paper adventure$displayName 의 처음 값. 채팅 기본 표시 이름에 쓴다(설계 §3 R4). */
    private final String joinName;
    /** 접속 통로. 플러그인이 만든 플레이어만 뒤에 생긴다({@link DrivenPlayer#attach}). */
    private Channel channel;

    private volatile double x, y, z; // volatile — region 외 스레드(청크 전송 완료 콜백)서 chunkPos 읽음
    private float yaw, pitch;
    private boolean onGround;

    private ChunkPos lastCenter;                 // 마지막으로 SetCenterChunk 보낸 청크(null=미전송)
    /** 시야에 든 청크(보낸 것과 대기 중인 것). region 스레드가 쓰고, 보낸 청크를 묻는 쪽은 아무 스레드에서나 훑는다. */
    private final Set<ChunkPos> loadedChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Entity.random — 엔티티 자신의 난수(RandomSource.create()). 주인 열쇠 = 엔티티 id. */
    private final org.domi.furnace.server.block.LegacyRandomSource random;
    private final Set<ChunkPos> pendingChunks = new LinkedHashSet<>(); // 시야 진입했으나 아직 전송 안 한 청크(순서 보존). region 스레드 전용.
    private final Map<Integer, PlayerTrack> tracked = new HashMap<>(); // 관찰 중인 플레이어 → 마지막 전송 값
    private final Map<Integer, Integer> missingTicks = new HashMap<>(); // 추적중인데 후보서 사라진 틱 수(grace despawn)
    // 이 플레이어의 탭 목록에 올려둔 엔티티 → (엔티티 uuid, 올릴 때의 프로필 세대). 시야 밖으로 나가 엔티티가 디스폰돼도 접속 중이면 탭엔 남기고,
    // 후보에서 완전히 사라졌을 때(퇴장 등)만 PlayerInfoRemove로 뺀다. 세대가 대상의 지금 세대와 다르면 프로필이 바뀐 것(다시 올린다). region 스레드 전용.
    private final Map<Integer, Listed> listed = new HashMap<>();

    /** 탭 목록 기록 한 칸: 그 항목을 뺄 때 쓰는 엔티티 UUID 와 올릴 때의 프로필 세대(T-141 E11c-2 설계 §3). */
    public record Listed(UUID uuid, int generation, int nameGeneration) {}

    private volatile double[] pending;            // {x,y,z,yaw,pitch,onGround} IO→region 발행
    private volatile boolean disconnected;
    // 유효 view distance = min(서버 view-distance, 클라 요청). ClientInformation(config 0x00/play 0x0A)서 갱신.
    // 게임중 클라가 렌더거리 바꾸면 0x0A로 다시 옴 → 갱신. onEnterPlay서 초기 설정.
    // 열어둔 체스트 세션(M4c-3 슬라이스 B) — netty 스레드가 쓰고 region 스레드(breakBlock 강제닫기)가 읽음.
    // 메뉴: 인벤토리 창(containerId 0)은 항상 있고, 열린 창(상자 등)이 있으면 containerMenu 가 그것이다(바닐라 containerMenu/inventoryMenu).
    private volatile org.domi.furnace.server.menu.InventoryMenu inventoryMenu;
    private volatile org.domi.furnace.server.menu.AbstractContainerMenu containerMenu;
    private int containerCounter;

    /** 블록 부수기 상태(ServerPlayerGameMode) — 플레이어가 속한 region 스레드에서만. */
    private final org.domi.furnace.server.block.BlockBreaking breaking = new org.domi.furnace.server.block.BlockBreaking();

    /** 인벤토리를 가진 쪽(연결)이 내주는 통로. 인벤토리는 연결 스레드 것이라 region 은 사본을 읽고, 바꿀 때는 이 통로로 맡긴다. */
    public interface InventoryHost {
        /** 플러그인의 설정 단계 되돌리기(Paper switchToConfig). 할 수 없으면 거짓. */
        default boolean switchToConfig(Runnable held) { return false; }

        /** 창 칸(0 결과, 5..8 머리·가슴·다리·발, 9..35 주, 36..44 핫바, 45 왼손)의 지금 스택. */
        ItemStack slot(int windowSlot);

        /** 메뉴가 이 플레이어에게 바라는 것(연결의 MenuPlayer — 이식 다리 창 줄의 플레이어 인자). 연결이 없으면 null. 메뉴 잠금 안에서 쓴다. */
        default org.domi.furnace.server.menu.MenuPlayer menuPlayer() { return null; }

        /**
         * 서버가 연 블록 창과 같은 블록 접근(모루 깎기·블록 확인 …) — 플러그인이 NMS 로 만든 창을 그 칸에 매거나 그 칸에서 모루 깎기를 할 때. 이 연결의 월드
         * 기준이다. 연결이 없으면 null.
         */
        default org.domi.furnace.server.menu.BlockAccess blockMenuAccess(int x, int y, int z, java.util.Set<String> blocks, boolean force) { return null; }

        /** Paper ServerPlayer#initMenu: 이 연결의 창 알림(슬롯 리스너·동기화기 — 첫 container_set_content)을 그 창에 붙인다. 메뉴 잠금 안에서. */
        default void initMenu(org.domi.furnace.server.menu.AbstractContainerMenu menu) {}

        /** 손에 든 핫바 칸(0..8). */
        int selected();

        /** 그 칸이 아직 expect 이면 now 로 바꾼다(연결 스레드에서). */
        void replace(int windowSlot, ItemStack expect, ItemStack now);

        /** 권한 단계(관리자 블록 판정). */
        int permissionLevel();

        /** 파괴 직전 허가(플러그인 BlockBreakEvent). */
        default boolean allowBreak(int x, int y, int z, int state) { return true; }

        /** BlockBreakEvent·BlockDropItemEvent 구독자가 있는가(BlockBreaking.Host#controlsBreak). */
        default boolean controlsBreak() { return false; }

        /** BlockBreakEvent 를 불러 허가·드롭·경험치를 받는다(exp 는 이벤트에 미리 담을 경험치). */
        default org.domi.furnace.server.block.BlockBreaking.BreakDecision breakDecision(int x, int y, int z, int state, int exp) {
            return new org.domi.furnace.server.block.BlockBreaking.BreakDecision(allowBreak(x, y, z, state), true, exp);
        }

        /** Level.mayInteract 의 스폰 보호 부분(블록 x, z). */
        default boolean mayInteract(int x, int z) { return true; }

        /** 상인 거래 창을 연다(ServerPlayer 쪽 Merchant.openTradingScreen — 어느 스레드에서든, 열기는 연결 스레드에서). 연결이 없으면 아무 일도 없다. */
        default void openMerchant(org.domi.furnace.server.trade.Merchant merchant, org.domi.furnace.api.text.Text title, int villagerLevel) {}

        /** 그 창 칸이 바뀌었다(inventory_changed 발전 과제 — broadcastChanges 가 부른다). */
        default void inventoryChanged(int windowSlot) {}

        /** 열린 창이 expect 이면 서버가 닫는다(ServerPlayer.closeContainer — 상자가 사라졌을 때 등). 어느 스레드에서든. */
        default void closeContainer(org.domi.furnace.server.menu.AbstractContainerMenu expect) {}

        /** closeContainer 에 닫는 까닭(플러그인 InventoryCloseEvent#reason)을 함께 넘긴다. 기본은 까닭 없이 closeContainer. */
        default void closeContainer(org.domi.furnace.server.menu.AbstractContainerMenu expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason) { closeContainer(expect); }

        /** 임의 스레드(플러그인 텔레포트)에서 부르는 창 닫기 — 블록에 매인 창은 그 블록의 region 스레드로 넘겨 닫는다. 기본은 closeContainer. */
        default void closeContainerFromAnyThread(org.domi.furnace.server.menu.AbstractContainerMenu expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason) { closeContainer(expect, reason); }

        /**
         * 플러그인이 NMS 로 부른 닫기 조각 — 메뉴 잠금 안(블록 매인 창은 그 칸 region 문맥)에서. 열린 창이 expect 일 때만: reason 이 있으면 닫기 이벤트,
         * close 면 (packet 이면 클라이언트에 알리고) 창을 닫는다(removed 면 커서·격자 돌려주기). skipIfImmobile 이면 죽었거나 자는 동안 아무것도 안 한다.
         */
        default void nmsCloseContainer(org.domi.furnace.server.menu.AbstractContainerMenu expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason,
                                       boolean close, boolean packet, boolean removed, boolean skipIfImmobile) {}

        /** {@link #nmsCloseContainer} 를 블록 매인 창(expect)의 칸 region 에 넘기고 기다리지 않는다 — 다른 region 의 틱 스레드가 부를 때(교착 방지). */
        default void nmsCloseContainerLater(org.domi.furnace.server.menu.AbstractContainerMenu expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason,
                                            boolean close, boolean packet, boolean removed, boolean skipIfImmobile) {}

        /** 블록에 매이지 않은 열린 창이 아직 유효한가(AbstractContainerMenu.stillValid). */
        default boolean menuStillValid(org.domi.furnace.server.menu.AbstractContainerMenu menu) { return true; }

        /**
         * 블록에 매인 열린 창(상자·제작대)의 유효성 검사 — 그 블록을 가진 region 스레드에서 불린다. 유효하지 않으면(블록이 사라졌거나 멀어졌거나
         * 청크가 내려갔으면) 서버가 닫는다.
         */
        default void validateBlockMenu(org.domi.furnace.server.world.Region region, org.domi.furnace.server.menu.AbstractContainerMenu menu) {}

        /** ServerPlayer.openHorseInventory(horse, container): 말이 있는 region 스레드에서 부른다. */
        default void openHorseInventory(AbstractHorse horse, org.domi.furnace.server.menu.Container container) {}

        /** 플러그인 Menu 를 연다(연결 스레드에서 이뤄진다). 어느 스레드에서든. */
        default void openPluginMenu(org.domi.furnace.server.plugin.MenuSession session) {}
        /** 플러그인이 부른 리스폰(client_command 0 과 같은 길). 어느 스레드에서든. */
        default void requestRespawn() {}

        /** Paper PlayerList.respawn(플러그인): 전역 스레드에서 부르면 보통 돌아오기 전에 끝난다(참). at 이 있으면 그 월드의 spot 으로. 어느 스레드에서든. */
        default boolean respawn(boolean keepAll, Entity.RemovalReason removal, org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason reason,
                                org.domi.furnace.server.world.World at, org.domi.furnace.api.world.Location spot) { return false; }

        /** Paper PlayerList.remove(broadcast 거짓)·onDisconnect(참): 퇴장 처리를 부른 자리에서 하고 퇴장 문구를 돌려준다(없거나 이미 나갔으면 null). */
        default org.domi.furnace.api.text.Text leave(org.domi.furnace.api.text.Text message, org.domi.furnace.api.text.Text why, boolean broadcast) { return null; }

        /** 블록 없이 owner 의 엔더 인벤토리 창을 연다(연결 스레드에서 이뤄진다). 어느 스레드에서든. */
        default void openEnderChest(Player owner) {}

        /** 그 칸 용기의 창을 연다(블록을 오른쪽 클릭한 것과 같은 길 — 잠금·이벤트·거리 검사 포함). 어느 스레드에서든. */
        default void openContainerAt(int x, int y, int z) {}

        /** 플러그인이 여는 용기 창: 잠금·막힘·거리를 보지 않는다. 어느 스레드에서든. */
        default void openStorageAt(int x, int y, int z) {}

        /** 다른(또는 자기) 플레이어의 주 인벤토리 36칸 창. 어느 스레드에서든. */
        default void openPlayerView(Player target) {}

        /** 지금 열린 서버 창(플러그인 메뉴가 아닌 것)의 제목만 다시 보낸다. 어느 스레드에서든. */
        default void retitleOpenContainer(org.domi.furnace.api.text.Text title) {}

        /**
         * 블록에 매인 바닐라 창(제작대·모루 등)을 (x,y,z) 칸 것으로 연다 — 연결 스레드에서 이뤄지고, 열렸으면(InventoryOpenEvent 가 안 막았으면) done 이 true.
         * force 면 열린 창은 거리·블록 검사를 하지 않는다(CraftBukkit checkReachable=false). 어느 스레드에서든.
         */
        default void openBlockMenu(org.domi.furnace.api.menu.BlockMenu kind, int x, int y, int z, boolean force, org.domi.furnace.api.text.Text title,
                java.util.concurrent.CompletableFuture<Boolean> done) { done.complete(false); }

        /** 열린 플러그인 Menu 의 제목을 바꾼다(같은 창 번호로 화면을 다시 열고 내용을 다시 보낸다). 연결 스레드에서 불러야 한다. */
        default void retitlePluginMenu(org.domi.furnace.server.plugin.MenuSession session, org.domi.furnace.api.text.Text title) {}

        /** 창을 여닫는 일을 부른 순서대로 실행한다(플러그인이 창 이벤트를 들으면 플레이어 region 의 틱 스레드에서). 어느 스레드에서든. */
        default void menuTask(Runnable task) { task.run(); }

        /** Paper saveData: 지금 상태를 플레이어 파일(&lt;uuid&gt;.dat)에 쓴다(통계·발전 과제는 아니다). 다 쓰면 written 완료. 어느 스레드에서든. */
        default void saveData(java.util.concurrent.CompletableFuture<Void> written) {
            written.completeExceptionally(new IllegalStateException("not connected"));
        }

        /** Paper loadData 의 읽기: 플레이어 파일을 저장과 같은 순서로 읽는다(없으면 null). 어느 스레드에서든. */
        default void readData(java.util.concurrent.CompletableFuture<PlayerData.Snapshot> read) {
            read.completeExceptionally(new IllegalStateException("not connected"));
        }

        /** ServerPlayer.openMenu(엔티티 용기 — 상자 배·상자/깔때기 수레): 그 엔티티가 있는 region 스레드에서 부른다. */
        default void openEntityContainer(ContainerEntity entity) {}
    }

    private volatile InventoryHost inventoryHost;

    public org.domi.furnace.server.block.BlockBreaking breaking() { return breaking; }

    public org.domi.furnace.server.block.LegacyRandomSource random() { return random; }

    /** 플레이어 인벤토리(연결이 만든 것을 넘겨받는다 — 테스트용 기본값도 있다). */
    private volatile PlayerInventory inventory = new PlayerInventory();
    {
        inventory.owner(this);
    }

    public PlayerInventory inventory() { return inventory; }

    private org.domi.furnace.server.attribute.AttributeMap attributes;

    /**
     * 바닐라 Player.createAttributes 의 속성 목록. 장비·효과·달리기 수정자는 syncAttributes 가 매 틱 맞추고, 바뀐 속성만
     * update_attributes 로 본인과 보는 사람에게 간다. 최대 체력·산소 보너스는 PlayerVitals 로 넘겨 쓴다(syncAttributes).
     * 공격력·채굴 속도 같은 계산은 PlayerAttributes.value 가 같은 수정자 함수(modifiers)로 직접 합성한다.
     */
    public synchronized org.domi.furnace.server.attribute.AttributeMap attributes() {
        if (attributes == null) {
            var m = new org.domi.furnace.server.attribute.AttributeMap();
            m.add(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH, 20.0).add(org.domi.furnace.server.attribute.Attribute.KNOCKBACK_RESISTANCE, 0.0)
                    .add(org.domi.furnace.server.attribute.Attribute.ATTACK_KNOCKBACK, 0.0).add(org.domi.furnace.server.attribute.Attribute.ARMOR, 0.0)
                    .add(org.domi.furnace.server.attribute.Attribute.ARMOR_TOUGHNESS, 0.0).add(org.domi.furnace.server.attribute.Attribute.MAX_ABSORPTION, 0.0)
                    .add(org.domi.furnace.server.attribute.Attribute.STEP_HEIGHT, 0.6).add(org.domi.furnace.server.attribute.Attribute.SCALE, 1.0)
                    .add(org.domi.furnace.server.attribute.Attribute.GRAVITY, 0.08).add(org.domi.furnace.server.attribute.Attribute.SAFE_FALL_DISTANCE, 3.0)
                    .add(org.domi.furnace.server.attribute.Attribute.FALL_DAMAGE_MULTIPLIER, 1.0).add(org.domi.furnace.server.attribute.Attribute.JUMP_STRENGTH, 0.42F)
                    .add(org.domi.furnace.server.attribute.Attribute.OXYGEN_BONUS, 0.0).add(org.domi.furnace.server.attribute.Attribute.BURNING_TIME, 1.0)
                    .add(org.domi.furnace.server.attribute.Attribute.EXPLOSION_KNOCKBACK_RESISTANCE, 0.0)
                    .add(org.domi.furnace.server.attribute.Attribute.WATER_MOVEMENT_EFFICIENCY, 0.0).add(org.domi.furnace.server.attribute.Attribute.MOVEMENT_EFFICIENCY, 0.0)
                    .add(org.domi.furnace.server.attribute.Attribute.ATTACK_DAMAGE, 1.0).add(org.domi.furnace.server.attribute.Attribute.MOVEMENT_SPEED, PlayerAttributes.base(org.domi.furnace.server.attribute.Attribute.MOVEMENT_SPEED))
                    .add(org.domi.furnace.server.attribute.Attribute.ATTACK_SPEED, 4.0).add(org.domi.furnace.server.attribute.Attribute.LUCK, 0.0)
                    .add(org.domi.furnace.server.attribute.Attribute.BLOCK_INTERACTION_RANGE, 4.5).add(org.domi.furnace.server.attribute.Attribute.ENTITY_INTERACTION_RANGE, 3.0)
                    .add(org.domi.furnace.server.attribute.Attribute.BLOCK_BREAK_SPEED, 1.0).add(org.domi.furnace.server.attribute.Attribute.SUBMERGED_MINING_SPEED, 0.2)
                    .add(org.domi.furnace.server.attribute.Attribute.SNEAKING_SPEED, 0.3).add(org.domi.furnace.server.attribute.Attribute.MINING_EFFICIENCY, 0.0)
                    .add(org.domi.furnace.server.attribute.Attribute.SWEEPING_DAMAGE_RATIO, 0.0)
                    .add(org.domi.furnace.server.attribute.Attribute.CAMERA_DISTANCE, 4.0)
                    .add(org.domi.furnace.server.attribute.Attribute.WAYPOINT_TRANSMIT_RANGE, 6.0E7).add(org.domi.furnace.server.attribute.Attribute.WAYPOINT_RECEIVE_RANGE, 6.0E7);
            attributes = m.supplierDone();
        }
        return attributes;
    }

    /**
     * 인벤토리 갈아 끼우기 — 접속 준비(저장된 인벤토리 읽기, 플레이어가 아직 region·연결 처리에 붙기 전)와 시험에서만 부른다. 메뉴 잠금은 인벤토리의 것이라
     * 함께 바뀐다(예전 모니터가 인벤토리 객체였던 것과 같다). 다른 스레드가 옛 잠금을 쥔 채라면 그 묶음은 옛 인벤토리를 본다.
     */
    public void inventory(PlayerInventory inv) {
        inv.owner(this);
        this.inventory = inv;
    }

    public InventoryHost inventoryHost() { return inventoryHost; }

    public void inventoryHost(InventoryHost h) { this.inventoryHost = h; }

    public Player(int entityId, UUID uuid, String name, Channel channel) {
        this.entityId = entityId;
        this.random = new org.domi.furnace.server.block.LegacyRandomSource(
                org.domi.furnace.server.block.RandomSeeds.seed(entityId, org.domi.furnace.server.block.RandomSeeds.Purpose.PLAYER));
        this.uuid = uuid;
        this.joinName = name;
        this.profileState = new ProfileState(new org.domi.furnace.server.players.GameProfile(uuid, name), 0);
        this.channel = channel;
    }

    /**
     * 월드·접속자 목록에 들지 않는 플레이어(T-212 다 묶음: 플러그인이 NMS 로 만든 {@code ServerPlayer} — FAWE 가짜 플레이어). 연결이 없어 보내는
     * 패킷은 버리고, 처음부터 접속 끊김이라 API {@code isOnline()} 은 거짓이다(Paper 의 가짜 플레이어와 같다). 파일을 읽지도 쓰지도 않는다.
     * 어느 region 에도 없어 자리·방향은 만든 쪽이 쓴다({@link #moveDetached}).
     */
    public static Player detached(int entityId, UUID uuid, String name, java.util.List<org.domi.furnace.server.players.GameProfile.Property> properties,
                                  String dimension) {
        Player p = new DrivenPlayer(entityId, uuid, name);
        if (!properties.isEmpty()) p.profileProperties(properties);
        p.dimension = dimension;
        p.detached = true;
        p.disconnected = true;
        return p;
    }

    private volatile boolean detached;

    /** {@link #detached} 로 만든, 월드에 없는 플레이어인가. */
    public boolean isDetached() { return detached; }

    /** 월드 밖 플레이어를 접속자로 만든다 — 접속자 목록에 올리기 전에 한 번(올림이 이 쓰기를 다른 스레드에 보이게 한다). */
    final void bindChannel(Channel ch) {
        if (!detached) throw new IllegalStateException("only a detached player can be placed: " + name());
        channel = ch;
        detached = false;
        disconnected = false;
    }

    /** 월드에 없는 플레이어가 아이템을 쓰는 중(쓰는 동안 그 레벨을 잠깐 가진다 — 두 region 이 겹쳐 쓰지 않게). */
    private final java.util.concurrent.atomic.AtomicBoolean detachedUse = new java.util.concurrent.atomic.AtomicBoolean();

    /** 월드에 없는 플레이어의 아이템 쓰기를 시작한다. 이미 다른 스레드가 쓰는 중이면 false. 끝나면 {@link #endDetachedUse}. */
    public boolean beginDetachedUse() { return detached && detachedUse.compareAndSet(false, true); }

    public void endDetachedUse() { detachedUse.set(false); }

    /** 월드에 없는 플레이어에게 플러그인이 새로 준 번호(바닐라 {@code Entity#setId}, 없으면 null). */
    private volatile Integer detachedNumber;

    /** 바닐라 {@code Entity#setId}: 월드에 없는 플레이어만(접속한 플레이어는 추적 표가 번호로 찾는다). */
    public void renumberDetached(int id) {
        if (!detached) throw new IllegalStateException("only a detached player can get another network id: " + name());
        detachedNumber = id;
    }

    /** 월드에 없는 플레이어의 자리·방향(바닐라 Entity#absMoveTo 가 이미 고른 값). 다른 플레이어에게는 쓰지 않는다. */
    public void moveDetached(double x, double y, double z, float yaw, float pitch) {
        if (!detached) throw new IllegalStateException("only a detached player is moved this way: " + name());
        setPosRaw(x, y, z);
        setRotRaw(yaw, pitch);
    }

    /**
     * 게임 프로필과 그 세대를 한 번에 바꾸는 불변 묶음(T-141 E11c-2 설계 §3). 엔티티 UUID({@link #uuid()})와 따로 간다 —
     * 파일·접속자 맵·숨김 규칙·탭의 UUID 칸·채팅 서명은 엔티티 UUID, 이름·스킨 속성·op·화이트리스트·밴·스코어보드는 프로필이다.
     * 세대는 같은지만 비교한다(관찰자 탭이 바뀐 프로필을 알아채는 데 쓴다).
     */
    public record ProfileState(org.domi.furnace.server.players.GameProfile profile, int generation) {}

    private volatile ProfileState profileState;

    /** 탭 목록 표시 이름(바닐라 ServerPlayer.listName; null = 기본 이름)과 그 세대. 한 묶음으로 읽어야 이름·세대가 어긋나지 않는다. */
    public record ListName(org.domi.furnace.api.text.Text text, int generation) {}

    private volatile ListName listName = new ListName(null, 0);

    /** 탭 목록 순서(Paper ServerPlayer.listOrder). 바꿔도 따로 보내지 않고, 다음에 새로 보내는 탭 항목에 실린다. */
    private volatile int listOrder;

    public int listOrder() { return listOrder; }

    public void setListOrder(int order) { listOrder = order; }

    /** 지금의 탭 표시 이름 묶음(아무 스레드). */
    public ListName listName() { return listName; }

    /**
     * 탭 표시 이름을 바꾼다(Paper CraftPlayer.setPlayerListName: null 이면 기본 이름). 세대를 올리고 접속자 번호를 올려, 이 플레이어를 보는
     * 모든 관찰자 region 이 다음 틱에 PlayerInfoUpdate(update_display_name)를 보낸다. 같은 값이어도 세대를 올린다(Paper 는 부를 때마다 보낸다).
     */
    public synchronized void setListName(org.domi.furnace.api.text.Text text) {
        ListName cur = listName;
        listName = new ListName(text, cur.generation() + 1);
        bumpRoster();
    }

    /** 지금의 프로필 묶음(한 번 읽어 프로필·세대를 함께 쓴다). 아무 스레드. */
    public ProfileState profileState() { return profileState; }

    /** 지금의 게임 프로필(Paper getGameProfile). 처음에는 접속 때의 UUID·이름. 아무 스레드. */
    public org.domi.furnace.server.players.GameProfile profile() { return profileState.profile(); }

    /** 접속 때의 이름(프로필을 바꿔도 그대로). */
    public String joinName() { return joinName; }

    /**
     * 시험 전용: 프로필을 바꿔 둔다(엔티티 UUID 와 다른 프로필로 호출처 분류를 검사). 패킷·이벤트·관찰자 갱신은 없다(세대도 그대로라
     * 관찰자 탭이 다시 올리지 않는다) — 실제 바꾸기는 {@link #changeProfile}.
     */
    public void profileForTest(org.domi.furnace.server.players.GameProfile profile) {
        ProfileState cur = profileState;
        profileState = new ProfileState(java.util.Objects.requireNonNull(profile, "profile"), cur.generation());
    }

    /**
     * 프로필 묶음을 새 세대로 바꾸고 접속자 번호를 올린다(다른 region 관찰자가 다음 틱에 세대가 어긋난 탭 항목을 다시 올린다).
     * 묶음 한 번 쓰기 → 번호 올리기 순서라 관찰자가 "옛 프로필 + 새 세대"를 읽는 일이 없다(설계 §3 권장 2). 소유 스레드 또는 접속 처리.
     */
    public ProfileState swapProfile(org.domi.furnace.server.players.GameProfile profile) {
        ProfileState cur = profileState;
        ProfileState next = new ProfileState(java.util.Objects.requireNonNull(profile, "profile"), cur.generation() + 1);
        profileState = next;
        bumpRoster();
        return next;
    }

    /**
     * Paper CraftPlayer.setPlayerProfile. 접속 탭을 보내기 전(조인 이벤트 안, Paper {@code !sentListPacket})이면 프로필만 바꾼다 —
     * 탭이 처음부터 새 프로필로 나간다. 아니면 소유 region 스레드에서(빌릴 수 있는 전역 동기 문맥이면 그 자리에서, 아니면 이 플레이어를 따라가는
     * 작업 대기열로) {@link org.domi.furnace.server.world.Region#applyProfileChange} 가 관찰자 탭·엔티티를 다시 올리고 본인 화면을 갱신한다.
     * 비동기 스레드에서 부르면 바로 뒤의 {@link #name()} 은 옛 값일 수 있다. 접속이 끊겼으면 버린다.
     */
    public void changeProfile(org.domi.furnace.server.players.GameProfile profile) {
        java.util.Objects.requireNonNull(profile, "profile");
        if (isDisconnected()) return;
        if (tabListingHeld) {
            swapProfile(profile);
            return;
        }
        org.domi.furnace.server.world.RegionBorrow.claim(() -> ownerRegion);   // 전역 빌림 구간이면 이 플레이어의 region 을 빌려 그 자리에서
        runOnOwner(() -> applyProfileOnOwner(profile));
    }

    private void applyProfileOnOwner(org.domi.furnace.server.players.GameProfile profile) {
        if (isDisconnected()) return;
        var r = ownerRegion;
        if (r != null && r.ownsPlayer(this)) r.applyProfileChange(this, profile);
        // 같은 드레인 안에서 앞선 작업이 옮겼다(차원 이동 등): 엔티티 작업 대기열로 넘겨 소유 region 에서 다시 본다 — 이 드레인 끝의 apiTasks.tick 에서
        // 한 번, 그때도 아니면 다음 틱 새 region 에서(ownerTasks 에 다시 넣으면 같은 드레인이 곧바로 또 꺼내 끝없이 돈다)
        else if (r != null) apiTasks.schedule(() -> applyProfileOnOwner(profile), null, 1, 0);
        else swapProfile(profile);   // region 에 붙지 않은 플레이어(시험·단독 레벨) — 보는 사람이 없다
    }

    /**
     * 본인 화면 갱신(Paper refreshPlayer)에 쓸, 소유 스레드에서 뜬 값: 관문 대기, 엔티티 데이터 전부(refreshEntityData),
     * 속성(updateScaledHealth: syncable 속성에서 최대 체력을 빼고 수정자 없는 최대 체력 값을 끝에 붙인 것), 위치·회전(검증을 거친 region 위치 —
     * Paper internalTeleport 의 getLocation). 연결 쪽은 서버 텔레포트가 확인을 기다리는 중이면 그 목적지를 대신 쓴다.
     */
    public record ProfileRefresh(double x, double y, double z, float yaw, float pitch, int portalCooldown,
                                 org.domi.furnace.server.net.protocol.play.UpdateAttributes attributes,
                                 org.domi.furnace.server.net.protocol.play.SetEntityData entityData, MoveSample teleport) {}

    /** 연결 처리기가 걸어 둔다: 연결 스레드 작업으로 올려 앞서 이 플레이어에게 보낸 탭 패킷 뒤에 나간다. */
    private volatile java.util.function.Consumer<ProfileRefresh> profileRefresher;

    public void profileRefresher(java.util.function.Consumer<ProfileRefresh> r) { this.profileRefresher = r; }

    /** region 이 프로필 교체·관찰자 재등록을 끝낸 뒤 부른다(소유 스레드). */
    public void refreshAfterProfileChange() {
        var r = profileRefresher;
        if (r == null) return;
        var attrs = new java.util.ArrayList<org.domi.furnace.server.attribute.AttributeInstance>(
                org.domi.furnace.server.net.protocol.play.UpdateAttributes.snapshot(entityId, attributes().syncable()).attributes());
        attrs.removeIf(i -> i.attribute() == org.domi.furnace.server.attribute.Attribute.MAX_HEALTH);
        var maxHealth = new org.domi.furnace.server.attribute.AttributeInstance(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH, () -> {});
        maxHealth.setBaseValue(vitals.maxHealth());   // CraftPlayer.injectScaledMaxHealth(체력 비율 끔): getMaxHealth, 수정자 없음
        attrs.add(maxHealth);
        r.accept(new ProfileRefresh(x, y, z, yaw, pitch, portalCooldown,
                new org.domi.furnace.server.net.protocol.play.UpdateAttributes(entityId, java.util.List.copyOf(attrs)), allEntityData(),
                pendingTeleport()));   // 위치와 같은 순간에 잡는다 — 연결이 나중에 볼 때는 region 이 그 텔레포트를 이미 꺼냈을 수 있다
    }

    /** ServerPlayer.wardenSpawnTracker(저장 키 warden_spawn_tracker — PlayerVitals 가 읽고 쓴다). */
    public WardenSpawnTracker wardenSpawnTracker() { return vitals.wardenSpawnTracker(); }

    /** 이동 방출(걸음·헤엄 게임 이벤트) 상태 — 소유 region 전용. */
    public final PlayerMovementEmission movementEmission = new PlayerMovementEmission();

    private final PlayerMotion motion = new PlayerMotion(this);

    /** 이번 틱에 이동 패킷이 옮긴 길(바닐라 movementThisTick). 주인 region 이 틱마다 비운다. */
    public final PassedBlocks passedBlocks = new PassedBlocks();

    /** 서버가 아는 속도(바닐라 deltaMovement 의 물리 그림자) — 설계 player-server-velocity-2026-12-04. */
    public PlayerMotion motion() { return motion; }

    public void applyMove(double x, double y, double z, float yaw, float pitch, boolean onGround) {
        this.moveDx = x - this.x; this.moveDy = y - this.y; this.moveDz = z - this.z;
        this.x = x; this.y = y; this.z = z;
        this.yaw = yaw; this.pitch = pitch; this.onGround = onGround;
        positionWritten(x, z);
    }

    public void applyRotation(float yaw, float pitch, boolean onGround) {
        this.yaw = yaw; this.pitch = pitch; this.onGround = onGround;
    }

    public ChunkPos chunkPos() {
        return ChunkPos.ofBlock(x, z);
    }

    /** IO 스레드: 들어온 위치를 발행(단일 writer). */
    public void publishPosition(double x, double y, double z, float yaw, float pitch, boolean onGround) {
        this.pending = new double[]{x, y, z, yaw, pitch, onGround ? 1 : 0};
    }

    /** region 스레드: 발행된 위치를 권위 필드에 적용(단일 reader). 변경 있으면 true. 탄 동안은 회전만(위치는 탈것이 정한다 — 바닐라 handleMovePlayer). */
    public boolean drainPending() {
        double[] p = this.pending;
        if (p == null) return false;
        this.pending = null;
        if (sleepingPos != null) return false;   // 자는 동안은 클라이언트 위치·회전을 받지 않는다(handleMovePlayer 의 isSleeping 가지)
        if (vehicle != null) applyRotation((float) p[3], (float) p[4], p[5] != 0);
        else {
            applyMove(p[0], p[1], p[2], (float) p[3], (float) p[4], p[5] != 0);
            handlePlayerKnownMovement(moveDx, moveDy, moveDz);
            motion.packetOnGround(p[5] != 0);
        }
        return true;
    }

    // ------------------------------------------------------------------ 탑승(승객으로서의 플레이어)
    // 탈것은 region 스레드가 바꾸고 IO 스레드가 읽는다(위치 패킷을 회전만으로 다룰지). 입력(PlayerInput)은 IO 가 쓰고 region 이 읽는다.

    private volatile Rider vehicle;
    /** 바닐라 Entity.passengers — 이 플레이어 위에 탄 것(소유 region 스레드가 쓰고 아무나 읽는다, 바꿀 수 없는 목록). */
    private volatile java.util.List<Rider> passengers = java.util.List.of();
    /** 마지막으로 set_passengers 로 알린 목록(소유 region 스레드, Region.syncPlayerPassengers). */
    public java.util.List<Rider> sentPassengers = java.util.List.of();
    private int boardingCooldown;
    /** Paper Cap Entity Collisions(T-122) — Entity.numCollisions 와 같다(PushScratch 만 쓴다). */
    int numCollisions;
    /** 누른 키로 정하는 옆·앞·점프(setClientInput). */
    private volatile float inputXxa, inputZza;
    private volatile boolean inputJumping;
    private volatile int clientInput;

    @Override public Rider vehicle() { return vehicle; }

    @Override public java.util.List<Rider> passengers() { return passengers; }

    @Override public void setPassengersField(java.util.List<Rider> list) { passengers = list; }

    @Override public org.domi.furnace.server.block.ChunkLevel levelNow() { return currentLevel; }

    /** 지금 레벨에서 빠지는 중(차원 이동·리스폰): 이 동안 승객은 "탈것이 지워졌다" 규칙으로 내린다. */
    private boolean leavingLevel;

    /** Entity.isRemoved: 죽고 20틱 뒤·엔드 크레딧 중·퇴장 처리 뒤, 또는 레벨을 떠나는 중. */
    @Override public boolean isRemoved() { return leavingLevel || removedFromLevel || quitMountHandled; }

    /** 들어 있다고 알린 월드(없으면 null). */
    private volatile String knownWorld;

    /**
     * 플레이어가 월드에 들어왔거나(world) 빠졌다(null) — Paper EntityAddToWorldEvent·EntityRemoveFromWorldEvent 를 짝 맞춰 부른다. 이미 그 상태면
     * 아무것도 안 하고, 빠지지 않은 채 다시 들어오면(20틱 안에 리스폰) 빠짐을 먼저 알린다.
     */
    public void worldKnown(String world, org.domi.furnace.server.plugin.GameEvents events) {
        String was = knownWorld;
        if (java.util.Objects.equals(was, world)) return;
        knownWorld = world;
        if (was != null) events.entityInWorld(this, was, false);
        if (world != null) events.entityInWorld(this, world, true);
    }

    /**
     * 바닐라 setRemoved(UNLOADED_TO_CHUNK 이 아닌 이유)의 승객 부분: 레벨을 떠나는 플레이어 위의 것은 모두 제자리(둘 중 높은 y)에 내린다.
     * 다른 차원 이동·리스폰·죽고 20틱 뒤에 소유 region 스레드가 부른다.
     */
    public void dropPassengersOnRemoval() {
        if (passengers.isEmpty()) return;
        boolean was = leavingLevel;
        leavingLevel = true;
        try {
            Entity.ejectPassengers(this, org.domi.furnace.api.event.entity.DismountReason.VEHICLE_REMOVED);
        } finally {
            leavingLevel = was;
        }
    }

    /** 플레이어가 region 사이를 넘어가는 동안 함께 데려가는 승객 묶음(없으면 null) — 떠나는 region 이 넣고 편입하는 region 이 한 번 꺼낸다. */
    private volatile org.domi.furnace.server.world.RiderGroup stowedRiders;

    public org.domi.furnace.server.world.RiderGroup stowedRiders() { return stowedRiders; }

    public void stowedRiders(org.domi.furnace.server.world.RiderGroup g) { stowedRiders = g; }

    /** Entity.positionRider(passenger): 승객 위치 = 내 승객 부착점 − 승객의 탈것 부착점. */
    @Override
    public void positionRider(Rider r) {
        if (!hasPassenger(r)) return;
        // LivingEntity.getPassengerRidingPosition: 지금 자세의 몸 크기 × 크기 배율. 플레이어 자세에는 승객 부착점이 따로 없어 (0, 높이, 0)
        double top = bbHeight();
        Vec3 off = r.vehicleAttachmentPoint(this);
        r.setRidingPos(x - off.x(), y + top - off.y(), z - off.z());
    }

    /** Entity.getDismountLocationForPassenger 기본: 내 몸통 꼭대기 가운데. */
    @Override public Vec3 getDismountLocationForPassenger(Rider r) { return new Vec3(x, boundingBox().maxY(), z); }

    @Override public Rider getControllingPassenger() { return null; }

    @Override
    public void setVehicleField(Rider v) {
        vehicle = v;
        if (v != null) ridingGeneration = spawnGeneration;
    }

    private int ridingGeneration;

    /** 플레이어 데이터 파일에 RootVehicle 이 남아 있다고 아는가(주인 region 스레드 전용, PlayerVehicleSave). */
    public boolean rootVehicleOnDisk;

    /** 연결이 단 저장 요청 입구(save-all·백업): 이벤트 루프에서 스냅샷을 떠 플레이어 데이터 실행기에 넣은 뒤 완료. 연결 전·시험은 null. */
    private volatile java.util.function.Supplier<java.util.concurrent.CompletableFuture<Void>> saveRequest;

    public void saveRequest(java.util.function.Supplier<java.util.concurrent.CompletableFuture<Void>> r) { this.saveRequest = r; }

    /**
     * 지금 상태를 저장하라고 요청한다(바닐라 PlayerList.saveAll 의 한 사람 몫). 반환 future 는 저장이 플레이어 데이터 실행기(world.playerIo)에
     * 들어간 뒤 완료 — 실제 기록은 그 실행기 순서대로 뒤따른다. 끊겼거나 입구가 없으면 바로 완료.
     */
    public java.util.concurrent.CompletableFuture<Void> requestSave() {
        var r = saveRequest;
        if (r == null || isDisconnected()) return java.util.concurrent.CompletableFuture.completedFuture(null);
        try {
            return r.get();
        } catch (RuntimeException e) {
            return java.util.concurrent.CompletableFuture.failedFuture(e);
        }
    }
    /** 퇴장 때 탈것 처리를 마쳤다(두 번 하지 않는다). */
    volatile boolean quitMountHandled;

    /** 나가거나 다시 태어나 옛 플레이어가 사라진 경우(바닐라는 옛 ServerPlayer 를 지운다): 내릴 자리 없이 연결만 끊는다. */
    public void detachFromVehicle() { Entity.unlinkVehicle(this); }

    public int boardingCooldown() { return boardingCooldown; }

    @Override public void setBoardingCooldown(int ticks) { boardingCooldown = ticks; }

    @Override public boolean isShiftKeyDown() { return sneaking; }

    @Override public float riderYRot() { return yaw; }

    @Override public float riderXRot() { return pitch; }

    @Override public String dimensionKey() { return dimension; }

    @Override public String typeName() { return "minecraft:player"; }

    @Override public String selectorName() { return name(); }

    /** 바닐라 Entity.tags — 명령 스레드가 바꾸고 IO 스레드가 저장하므로 동기화한다. */
    private final java.util.Set<String> commandTags = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    @Override public java.util.Set<String> getTags() { synchronized (commandTags) { return java.util.Collections.unmodifiableSet(new java.util.HashSet<>(commandTags)); } }

    @Override public boolean addTag(String tag) { synchronized (commandTags) { return commandTags.size() < 1024 && commandTags.add(tag); } }

    @Override public boolean removeTag(String tag) { return commandTags.remove(tag); }

    /** 플레이어 NBT 의 "Tags"(문자열 목록)를 쓴다. 비었으면 쓰지 않는다. */
    public void saveTags(org.domi.furnace.server.net.io.nbt.NbtCompound out) {
        synchronized (commandTags) {
            if (commandTags.isEmpty()) return;
            var list = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_STRING);
            for (String t : commandTags) list.add(t);
            out.put("Tags", list);
        }
    }

    /** 플레이어 NBT 의 "Tags" 를 읽는다(최대 1024). */
    public void loadTags(org.domi.furnace.server.net.io.nbt.NbtCompound in) {
        synchronized (commandTags) {
            commandTags.clear();
            if (in.tags().get("Tags") instanceof org.domi.furnace.server.net.io.nbt.NbtList list) {
                int n = Math.min(list.size(), 1024);
                for (int i = 0; i < n; i++) commandTags.add(list.get(i) instanceof String t ? t : "");
            }
        }
    }

    /** canRide: 웅크리지 않았고 다시 타기 기다림이 끝났다(Entity.canRide). */
    @Override public boolean canRide(Rider v) { return !sneaking && boardingCooldown <= 0; }

    /** Player 의 탈것 부착점(0, 0.6, 0). */
    @Override public Vec3 vehicleAttachmentPoint(Rider v) { return EntityAttachments.rotate(EntityAttachments.PLAYER_VEHICLE, yaw).scale(scale); }

    /** positionRider 가 플레이어를 옮긴다(region 스레드). 클라이언트는 탈것에 맞춰 스스로 그리므로 보내지 않는다. */
    @Override
    public void setRidingPos(double nx, double ny, double nz) {
        this.moveDx = nx - this.x; this.moveDy = ny - this.y; this.moveDz = nz - this.z;
        this.x = nx; this.y = ny; this.z = nz;
        positionWritten(nx, nz);
    }

    /**
     * ServerPlayer.startRiding. 바닐라처럼 그 자리에서 탈것 위로 옮기고 보정 텔레포트를 보낸다. 플레이어 위에 타면 탈것의 상태 효과도 알린다
     * (엔티티 탈것의 효과는 추적기가 보는 사람 모두에게 이미 보낸다).
     */
    @Override
    public boolean startRiding(Rider v, boolean force) {
        if (!Entity.mount(this, v, force)) return false;
        v.positionRider(this);
        sendTeleport(new TeleportTransition(null, x, y, z, 0.0F, 0.0F, Relative.ROTATION));   // 시선은 상대값 0 — 돌리던 고개가 되돌아가지 않는다
        if (v instanceof Player vp) for (var pkt : vp.vitals().effectPackets()) send(pkt);
        send(org.domi.furnace.server.net.protocol.play.SetPassengers.of(v));   // ServerPlayer.startRiding: 본인에게는 바로(추적기는 건너뛴다)
        return true;
    }

    private boolean dismountForced;

    @Override public boolean dismountForced() { return dismountForced; }

    @Override public void setDismountForced(boolean forced) { dismountForced = forced; }

    private org.domi.furnace.api.event.entity.DismountReason dismountReason;

    @Override public org.domi.furnace.api.event.entity.DismountReason dismountReason() { return dismountReason; }

    @Override public void setDismountReason(org.domi.furnace.api.event.entity.DismountReason reason) { dismountReason = reason; }

    private static final double[] DISMOUNTING = new double[0];
    /** 내림 이벤트 동안만 non-null: 그사이 요청된 보정 텔레포트 목적지(없으면 {@link #DISMOUNTING}). region 스레드 전용. */
    private double[] dismountCorrection;

    /**
     * ServerPlayer.stopRiding → removeVehicle(본인에게 효과 지우기·승객 목록) → LivingEntity.dismountVehicle → ServerPlayer.dismountTo(내릴 자리로
     * 옮기고 {@link #resyncPosition} 으로 알린다).
     */
    @Override
    public void stopRiding() {
        Rider v = vehicle;
        double[] before = dismountCorrection;
        dismountCorrection = DISMOUNTING;
        double[] moved;
        try {
            Entity.unlinkVehicle(this);
        } finally {
            moved = dismountCorrection;
            dismountCorrection = before;
        }
        if (v == null || v == vehicle) return;
        if (v instanceof Player vp) {
            for (var e : vp.vitals().activeEffects()) send(new org.domi.furnace.server.net.protocol.play.RemoveMobEffect(vp.entityId(), e.effect().registryId()));
        }
        Vec3 p = Entity.dismountSpot(this, v);
        // 내림 이벤트에서 플러그인이 플레이어를 옮기고 탈것을 지웠으면(GSit) 바닐라처럼 옮긴 자리에서 내린다 — 보정 텔레포트는 연결 스레드가 나중에 반영한다
        if (moved != DISMOUNTING && v.isRemoved()) p = new Vec3(moved[0], Math.max(moved[1], v.y()), moved[2]);
        pending = null;
        setRidingPos(p.x(), p.y(), p.z());
        send(org.domi.furnace.server.net.protocol.play.SetPassengers.of(v));   // ServerPlayer.removeVehicle: 본인에게는 바로
        resyncPosition();
        // 내림 이벤트에서 옮긴 것보다 내릴 자리가 나중이다 — 아직 반영되지 않은 그 텔레포트를 내릴 자리로 덮는다
        if (moved != DISMOUNTING && !isDisconnected()) teleportTo(p.x(), p.y(), p.z());
    }

    /**
     * 내린 뒤 클라이언트를 서버의 지금 자리로 맞춘다. 연결 스레드가 앞서 맡은 텔레포트를 끝낸 뒤에 자리를 정한다 — 내리면서 명령으로 옮긴 플레이어를
     * 내린 자리로 되돌리지 않는다.
     */
    public void resyncPosition() {
        var t = teleporter;
        if (t != null && !isDisconnected()) t.accept(new double[0]);
    }

    /**
     * 탄 탈것이 내려앉아 승객에게 넘어온 낙하(Entity.causeFallDamage → Player.causeFallDamage).
     * 피해가 나면 작은/큰 낙하 소리(피해 4 초과면 큰 소리)를 본인 말고 주변에 낸다.
     */
    public void causeFallDamageAsPassenger(double distance, float multiplier, Entity.Damage source) {
        runOnOwner(() -> {
            float dmg = vitals.causePassengerFallDamage(distance, multiplier, source.type());
            var lvl = currentLevel;
            if ((int) dmg > 0 && lvl != null) Shields.playSoundExceptSelf(this, lvl, (int) dmg > 4 ? "minecraft:entity.player.big_fall" : "minecraft:entity.player.small_fall", 1.0F, 1.0F);
        });
    }

    // ------------------------------------------------------------------ 불(Entity.remainingFireTicks) — 쓰기는 소유 region 스레드

    /** Player.getFireImmuneTicks: 불에서 나온 뒤 20틱 안에 다시 들어서면 바로 붙지 않고, 불 속에 20틱 서 있으면 붙는다. */
    public static final int FIRE_IMMUNE_TICKS = 20;

    private volatile int remainingFireTicks = -FIRE_IMMUNE_TICKS;

    /**
     * 바닐라 isInPowderSnow: 이번 틱의 칸 순회에서 가루눈에 들었다(냉각과 불 끄기가 본다). region 스레드 전용 —
     * 칸 순회 앞에서 {@link #resetInPowderSnowTick} 로 지우므로, 다음 틱의 냉각까지 남는다.
     */
    private boolean inPowderSnowThisTick;

    public void markInPowderSnow() { inPowderSnowThisTick = true; }

    public boolean inPowderSnowThisTick() { return inPowderSnowThisTick; }

    public void resetInPowderSnowTick() { inPowderSnowThisTick = false; }

    /** isOnFire: 플레이어는 불에 면역인 종류가 아니다. */
    public boolean isOnFire() { return remainingFireTicks > 0; }

    public int remainingFireTicks() { return remainingFireTicks; }

    /** Player.setRemainingFireTicks: 피해를 받지 않는 능력(크리에이티브·관전)이면 길어야 1틱 — 용암에 들어가도 불붙은 모습이 남지 않는다. */
    public void setRemainingFireTicks(int ticks) {
        if (ticks > 1 && vitals.abilityInvulnerable()) ticks = 1;
        remainingFireTicks = Entity.fireTicksChange(this, vitals.env().gameEvents(), remainingFireTicks, ticks, false);
    }

    /** Entity.clearFire: 0 으로(면역 틱으로 되돌리지 않는다). */
    public void clearFire() { setRemainingFireTicks(0); }

    /** LivingEntity.igniteForTicks: 태우는 시간 속성(불 보호 인챈트가 줄인다)을 곱해 올림하고, 지금보다 길 때만 늘린다. */
    public void igniteForTicks(int ticks) {
        int t = (int) Math.ceil(ticks * PlayerAttributes.value(this, org.domi.furnace.server.attribute.Attribute.BURNING_TIME));
        if (remainingFireTicks < t) setRemainingFireTicks(t);
        vitals().thawByFire();   // clearFreeze
    }

    /** Paper igniteForSeconds(초): EntityCombustEvent 를 부르고, 취소가 아니면 붙인다. */
    public void igniteForSeconds(float seconds) { igniteForSeconds(seconds, true); }

    /** Paper igniteForSeconds(초, callEvent): callEvent 가 거짓이면 이미 이벤트를 부른 자리다. */
    public void igniteForSeconds(float seconds, boolean callEvent) {
        if (callEvent) {
            seconds = Combust.event(gameEvents(), this, seconds, null, null, false);
            if (Float.isNaN(seconds)) return;
        }
        igniteForTicks(Entity.floor(seconds * 20.0F));
    }

    /** 저장 꼴의 Motion·PortalCooldown·SleepTimer(바닐라 Entity·Player 의 저장, 아무 스레드). OnGround 는 {@link PlayerData} 의 fill 이 쓴다. */
    public void saveMotion(org.domi.furnace.server.net.io.nbt.NbtCompound out) {
        double[] v = motion.velocity();
        var list = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_DOUBLE);
        list.add(v[0]);
        list.add(v[1]);
        list.add(v[2]);
        out.putList("Motion", list);
        out.putInt("PortalCooldown", portalCooldown);
        out.putShort("SleepTimer", (short) sleepCounter);
    }

    /** 바닐라 Entity.load 의 Motion(칸마다 10 을 넘으면 0)·OnGround·PortalCooldown. region 에 넣기 전이나 주인 스레드에서만. */
    public void loadMotion(org.domi.furnace.server.net.io.nbt.NbtCompound in) {
        double[] v = new double[3];
        if (in.tags().get("Motion") instanceof org.domi.furnace.server.net.io.nbt.NbtList l && l.size() == 3) {
            for (int i = 0; i < 3; i++) if (l.get(i) instanceof Number n && Math.abs(n.doubleValue()) <= 10.0) v[i] = n.doubleValue();
        }
        motion.restore(v[0], v[1], v[2], in.getBoolean("OnGround"));
        portalCooldown = in.getIntOr0("PortalCooldown");
    }

    /** 바닐라 Player.readAdditionalSaveData 의 SleepTimer. */
    public void loadSleepTimer(org.domi.furnace.server.net.io.nbt.NbtCompound in) {
        sleepCounter = in.tags().get("SleepTimer") instanceof Number n ? n.shortValue() : 0;
    }

    /** 저장 꼴의 Fire(short). */
    public void saveFire(org.domi.furnace.server.net.io.nbt.NbtCompound out) { out.putShort("Fire", (short) remainingFireTicks); }

    /** 접속 때 Fire 를 읽는다(없으면 면역 틱 그대로). */
    public void loadFire(org.domi.furnace.server.net.io.nbt.NbtCompound in) {
        if (in.tags().get("Fire") instanceof Short f) remainingFireTicks = f;
    }

    /** 바닐라 연결의 lastVehicle·vehicleFirstGood·vehicleLastGood(region 스레드 전용, VehicleMoves 가 쓴다). */
    Entity lastVehicle;
    final double[] vehicleFirstGood = new double[3], vehicleLastGood = new double[3];
    boolean clientVehicleIsFloating;
    /** aboveGroundVehicleTickCount: 조종하는 탈것이 계속 떠 있는 틱 수(너무 길면 "multiplayer.disconnect.flying" 킥). */
    int aboveGroundVehicleTickCount;

    /**
     * region 틱마다: 바닐라 baseTick 의 탑승 부분(탈것이 지워졌으면 내림·다시 타기 기다림) 뒤
     * 연결 틱의 탈것 기준점(조종 중인 뿌리 탈것의 지금 위치를 첫·마지막 정상 위치로).
     */
    public void tickRiding() {
        if (vehicle != null && ridingGeneration != spawnGeneration) detachFromVehicle();
        if (vehicle != null && vehicle.isRemoved()) Entity.stopRidingForced(this);
        if (boardingCooldown > 0) boardingCooldown--;
        Entity root = rootVehicle() instanceof Entity e ? e : null;   // 플레이어 탈것은 조종할 수 없다
        if (root != null && root.getControllingPassenger() == this) {
            lastVehicle = root;
            vehicleFirstGood[0] = vehicleLastGood[0] = root.x();
            vehicleFirstGood[1] = vehicleLastGood[1] = root.y();
            vehicleFirstGood[2] = vehicleLastGood[2] = root.z();
            if (clientVehicleIsFloating) {
                if (++aboveGroundVehicleTickCount > PlayerMoveValidator.maximumFlyingTicks(VehicleMoves.gravityOf(root))) {
                    org.slf4j.LoggerFactory.getLogger(Player.class).warn("{} was kicked for floating a vehicle too long!", name());
                    kick(new org.domi.furnace.server.net.protocol.play.Disconnect(org.domi.furnace.server.config.PaperSettings.message(org.domi.furnace.server.config.PaperSettings.current().flyingVehicleMessage(), org.domi.furnace.api.text.Text.translatable("multiplayer.disconnect.flying"))), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.FLYING_VEHICLE);
                }
            } else {
                clientVehicleIsFloating = false;
                aboveGroundVehicleTickCount = 0;
            }
        } else {
            lastVehicle = null;
            clientVehicleIsFloating = false;
            aboveGroundVehicleTickCount = 0;
        }
    }

    /** Player.rideTick(탈것 틱 뒤): 웅크리면(wantsToStopRiding) 내리고 웅크림을 푼다. 아니면 낙하 거리를 지우고 탈것이 자리를 잡아 준다. */
    public void rideTick() {
        double ox = x, oy = y, oz = z;   // ServerPlayer.rideTick: 전후 위치 차로 탑승 거리 통계
        if (sneaking && vehicle != null) {
            Entity.dismount(this, org.domi.furnace.api.event.entity.DismountReason.SNEAK);
            sneaking = false;
            return;
        }
        vitals.resetFallDistance();
        if (vehicle != null) vehicle.positionRider(this);
        vitals.checkRidingStatistics(x - ox, y - oy, z - oz);
    }

    /**
     * ServerPlayer.setLastClientInput: 누른 키 비트(1 앞, 2 뒤, 4 왼, 8 오른, 16 점프, 32 웅크림, 64 달리기). 웅크림은 player_command 가 정한다(IO 스레드).
     * 옆·앞 값은 getLastClientMoveIntent 처럼 마주 보는 두 키가 같으면 0, 왼쪽·앞이 +1.
     */
    public void setClientInput(int keys) {
        clientInput = keys;
        inputXxa = axis(keys, 4, 8);
        inputZza = axis(keys, 1, 2);
        inputJumping = (keys & 16) != 0;
    }

    /** ServerPlayer.getLastClientInput 의 비트. */
    public int clientInput() { return clientInput; }

    /** ServerPlayer.getLastClientMoveIntent: 누른 이동 키가 가리키는 월드 방향(길이 1 이하). */
    public Vec3 getLastClientMoveIntent() { return Entity.getInputVector(new Vec3(inputXxa, 0.0, inputZza), 1.0F, yaw()); }

    private static float axis(int keys, int plus, int minus) {
        boolean p = (keys & plus) != 0, m = (keys & minus) != 0;
        return p == m ? 0.0F : p ? 1.0F : -1.0F;
    }

    public float inputXxa() { return inputXxa; }

    public float inputZza() { return inputZza; }

    public boolean inputJumping() { return inputJumping; }

    public void markDisconnected() {
        this.disconnected = true;
        chat().chain().close();
        bumpRoster();
        org.domi.furnace.server.entity.view.EntityViewRules.playerGone(this);   // 이 접속으로 건 보이기·변장 규칙
        apiTasks.retire();   // 플러그인 EntityScheduler: 접속 종료 = 엔티티가 사라짐
        for (var m : heldMaps) release(m);
    }

    // ------------------------------------------------------------------ 플러그인(EntityScheduler·영속 데이터)

    private final EntityTasks apiTasks = new EntityTasks(this);
    /** 플러그인 영속 데이터(BukkitValues). 저장 스냅샷은 연결 스레드가 뜨므로 이 객체의 모니터로 보호한다. */
    private final org.domi.furnace.server.net.io.nbt.NbtCompound persistentData = new org.domi.furnace.server.net.io.nbt.NbtCompound();

    public EntityTasks apiTasks() { return apiTasks; }

    /** 영속 데이터를 잠근 채 다룬다(f 안에서만 그 compound 를 쓴다). */
    public <T> T withPersistentData(java.util.function.Function<org.domi.furnace.server.net.io.nbt.NbtCompound, T> f) {
        synchronized (persistentData) { return f.apply(persistentData); }
    }

    /** 플레이어 파일의 BukkitValues 를 읽는다(접속 때). */
    public void loadPersistentData(org.domi.furnace.server.net.io.nbt.NbtCompound root) {
        synchronized (persistentData) {
            persistentData.tags().clear();
            mergePersistentData(root);
        }
    }

    /** CraftEntity.readBukkitValues 그대로 — 파일의 키를 덧쓰고 없는 키는 남긴다(Paper loadData 로 살아 있는 플레이어에 다시 읽을 때). */
    public void mergePersistentData(org.domi.furnace.server.net.io.nbt.NbtCompound root) {
        synchronized (persistentData) {
            if (root.tags().get("BukkitValues") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound c) persistentData.tags().putAll(c.copy().tags());
        }
    }

    /** 저장 꼴에 BukkitValues 를 쓴다(비었으면 쓰지 않는다 — 저장 쪽이 옛 값을 지운다). */
    public void savePersistentData(org.domi.furnace.server.net.io.nbt.NbtCompound out) {
        synchronized (persistentData) {
            if (!persistentData.tags().isEmpty()) out.putCompound("BukkitValues", persistentData.copy());
        }
    }

    // 접속자 집합(입장·퇴장·퇴장 표시)이 바뀔 때마다 오르는 전역 번호. 탭 목록 동기화가 바뀐 틱에만 전원을 훑게 한다(E-11).
    private static final java.util.concurrent.atomic.AtomicLong ROSTER_EPOCH = new java.util.concurrent.atomic.AtomicLong();

    /** 상태를 바꾼 뒤에 부른다(읽는 쪽은 번호를 먼저 읽고 훑으므로 그 사이 변경은 다음 틱에 다시 훑는다). */
    public static void bumpRoster() { ROSTER_EPOCH.incrementAndGet(); }

    public static long rosterEpoch() { return ROSTER_EPOCH.get(); }

    /** 이 플레이어의 탭 목록을 마지막으로 맞춘 번호(-1 = 다시 훑어야 함). 소유 region 스레드 전용. */
    public long tabEpoch = -1;

    /**
     * 접속 중 탭 보류(CraftBukkit {@code sentListPacket} 의 반대): 접속자 목록에는 들어갔지만 PlayerJoinEvent 가 끝나 접속 탭을 보내기 전이다.
     * 이 동안 다른 플레이어의 탭·엔티티에 올리지 않는다 — 조인 이벤트에서 숨긴 플레이어가 잠깐이라도 새지 않고, 이벤트에서 바꾼 상태로 처음 올라간다.
     * 연결 처리기가 접속자 목록에 넣기 전에 걸고({@link #holdTabListing}), 접속 탭을 보낸 뒤 푼다({@link #releaseTabListing}). 아무 스레드.
     */
    private volatile boolean tabListingHeld;

    public void holdTabListing() { tabListingHeld = true; }

    /** 보류를 풀고 접속자 번호를 올린다 — 그 사이 이 플레이어를 건너뛴 관찰자 region 이 다음 틱에 다시 훑는다. */
    public void releaseTabListing() {
        tabListingHeld = false;
        bumpRoster();
    }

    /** 접속 탭을 아직 보내지 않았나(Paper {@code !sentListPacket}). */
    public boolean tabListingHeld() { return tabListingHeld; }
    public boolean isDisconnected() { return disconnected; }

    /** 퇴장 저장이 인벤토리를 떴는가. */
    private volatile boolean itemsSealed;

    /** 퇴장 저장이 인벤토리를 뜨기 직전에 부른다 — 그 뒤의 플러그인 쓰기는 어디에도 남지 않으므로 거절한다. */
    public void sealItems() { itemsSealed = true; }

    /**
     * 플러그인의 인벤토리 쓰기를 거절할 때인가: 월드에 없는 플레이어이거나, 끊겨서 퇴장 저장까지 떴다. 끊겼어도 저장 전이면 받는다(Paper 는
     * 이벤트 처리기가 도는 동안 끊김 처리가 끼지 않는다).
     */
    public boolean refusesItemWrites() { return detached || itemsSealed; }
    /** 실제 보내는 거리 = max(2, min(바탕 거리, 플러그인 상한)) — 읽을 때 계산해 두 값을 따로 쓰는 스레드끼리 갱신이 사라지지 않는다. */
    public int viewDistance() { return Math.max(Config.MIN_VIEW_DISTANCE, Math.min(baseViewDistance, sendCap)); }

    /** 클라이언트 렌더 거리에서 온 바탕 거리. 실제 거리는 서버 쪽 상한({@link #sendCap})과의 최솟값. */
    public void viewDistance(int vd) {
        this.baseViewDistance = Math.max(Config.MIN_VIEW_DISTANCE, vd);
    }

    // Paper Moonrise ViewDistanceHolder: 플러그인이 정한 이 플레이어의 거리(-1 = 월드 값). 월드 값과 합쳐 푸는 식은 World.ticketView·tickDistance·
    // sendLimit 이고, 보내는 거리의 상한(sendCap)은 값이 바뀔 때 ServerCore.applyPlayerDistances 가 다시 쓴다.
    private volatile int baseViewDistance = 10;

    /** 플러그인 거리 값(apiDistances·sendCap)을 함께 고칠 때 쥐는 잠금(ServerCore.applyPlayerDistances·PlayerHandle) — 이 객체 모니터와 나누지 않게 따로. */
    public final Object distanceLock = new Object();
    private volatile int sendCap = Integer.MAX_VALUE;

    /** 플러그인이 이 플레이어에게 정한 거리 셋(음수 = 정하지 않음). load 는 시야 거리 + 1. */
    public record OwnDistances(int tick, int load, int send) {}

    private volatile OwnDistances ownDistances;
    private static volatile boolean anyOwnDistances;

    /** 이 서버에서 누구든 자기 거리를 정한 적이 있는가 — 없으면 플레이어마다 {@link #ownDistances} 를 보지 않는다. */
    public static boolean anyOwnDistances() { return anyOwnDistances; }

    /** 이 플레이어만의 거리. 하나도 정하지 않았으면 null. */
    public OwnDistances ownDistances() { return ownDistances; }

    public int apiTickDistance() { var o = ownDistances; return o == null ? -1 : o.tick(); }
    public int apiLoadDistance() { var o = ownDistances; return o == null ? -1 : o.load(); }
    public int apiSendDistance() { var o = ownDistances; return o == null ? -1 : o.send(); }

    /** 세 값을 함께 바꾼다({@link #distanceLock} 을 쥐고). */
    public void apiDistances(int tick, int load, int send) {
        if (tick >= 0 || load >= 0 || send >= 0) anyOwnDistances = true;   // 값보다 먼저 — 값을 본 region 은 이것도 본다
        this.ownDistances = tick < 0 && load < 0 && send < 0 ? null : new OwnDistances(tick, load, send);
    }

    private volatile int sentTickDistance = -1;

    /** 클라이언트에 마지막으로 알린 시뮬레이션 거리(login·set_simulation_distance). */
    public int sentTickDistance() { return sentTickDistance; }
    public void sentTickDistance(int chunks) { this.sentTickDistance = chunks; }

    /** 서버 쪽 보내는 거리 상한(World.sendLimit — 월드 시야와 플러그인 값). 아직 정하지 않았으면 Integer.MAX_VALUE. */
    public int sendCap() { return sendCap; }

    public void sendCap(int cap) {
        this.sendCap = cap;
    }

    private volatile int clientViewDistance = Config.MAX_VIEW_DISTANCE;

    /** 클라이언트가 client_information 으로 알린 렌더 거리(서버 시야 거리가 바뀔 때 다시 min 을 잡는 데 쓴다). */
    public int clientViewDistance() { return clientViewDistance; }

    public void clientViewDistance(int vd) {
        this.clientViewDistance = vd;
        viewDistance(vd);
    }

    /** 이 플레이어의 네트워크 채널. */
    public Channel channel() { return channel; }

    /** 패킷을 이 플레이어 채널로 전송(IO eventLoop 마샬). region 스레드서 호출 안전. */
    public void send(Packet packet) { send(packet, ALWAYS); }

    private static final java.util.function.BooleanSupplier ALWAYS = () -> true;

    // 묶어 보내기: 주인 region 스레드가 켜 둔 동안 그 스레드의 send(packet) 는 모았다가 이벤트 루프 작업 하나로 나간다.
    // gatherThread 는 켠 스레드만 자기 자신으로 바꾸므로 다른 스레드가 읽어도 "내 것이 아님"이다. gathered 는 켠 스레드만 만진다.
    private Thread gatherThread;
    private java.util.ArrayList<Packet> gathered;

    /** 이 스레드의 {@link #send(Packet)} 를 모으기 시작한다(주인 region 스레드에서). 꼭 {@link #endGather} 로 닫는다. */
    public void beginGather() {
        if (gathered == null) gathered = new java.util.ArrayList<>();
        gatherThread = Thread.currentThread();
    }

    /** 모은 것을 보내고 그만 모은다. */
    public void endGather() {
        flushGathered();
        gatherThread = null;
    }

    /** 모은 것을 지금 내보낸다 — 다른 길(묶음·플러그인)로 보낼 것이 그 뒤에 오게. 모으는 중이 아니거나 다른 스레드면 아무것도 안 한다. */
    public void flushGathered() {
        if (gatherThread != Thread.currentThread() || gathered.isEmpty()) return;
        java.util.ArrayList<Packet> list = gathered;
        gathered = new java.util.ArrayList<>(list.size());   // 보낸 목록은 이벤트 루프가 읽는다
        runOnLoop(() -> writeAll(list));
    }

    /** 이벤트 루프에서 쓰는 순간 current 가 거짓이면 버린다(리스폰 전에 모은 낡은 상태 패킷이 Respawn 뒤에 가지 않게). */
    public void send(Packet packet, java.util.function.BooleanSupplier current) {
        observeOutgoing(packet);   // Paper 처럼 부른 스레드에서 곧바로 — 이벤트 루프가 밀려도 보낸 직후 읽으면 새 값이다
        if (current == ALWAYS && gatherThread == Thread.currentThread()) {
            gathered.add(packet);
            return;
        }
        runOnLoop(() -> {
            if (!current.getAsBoolean()) return;
            if (writeViewed(packet) > 0) scheduleFlush();
        });
    }

    /**
     * 여러 패킷을 차례대로 보낸다. 하나씩 {@link #send} 한 것과 같되 이벤트 루프 작업은 하나다(플레이어가 많을 때 한 틱에 수백 개를 보내는 길).
     * 하나가 예외를 내도 나머지는 보낸다. 부른 뒤에는 목록을 고치면 안 된다.
     */
    public void sendAll(java.util.List<? extends Packet> packets) {
        if (packets.isEmpty()) return;
        for (int i = 0; i < packets.size(); i++) observeOutgoing(packets.get(i));
        runOnLoop(() -> writeAll(packets));
    }

    /** 이벤트 루프에서: 차례대로 쓰고 flush 를 건다. */
    private void writeAll(java.util.List<? extends Packet> packets) {
        int written = 0;
        RuntimeException failed = null;
        try (org.domi.furnace.server.net.io.PacketRun run = org.domi.furnace.server.net.io.PacketRun.open(channel)) {
            for (int i = 0; i < packets.size(); i++) {
                try {
                    written += run == null ? writeViewed(packets.get(i)) : runViewed(run, packets.get(i));
                } catch (RuntimeException e) {
                    if (failed == null) failed = e;
                    else failed.addSuppressed(e);
                }
            }
        }
        if (written > 0) scheduleFlush();
        if (failed != null) throw failed;
    }

    /** {@link #writeViewed} 의 이어 쓰기판. */
    private int runViewed(org.domi.furnace.server.net.io.PacketRun run, Packet packet) {
        Object view = viewRewriter.rewrite(this, packet);
        if (view instanceof Packet[] many) {
            int n = 0;
            for (Packet one : many) if (run.add(one)) n++;
            return n;
        }
        return view instanceof Packet one && run.add(one) ? 1 : 0;
    }

    /** 바닐라 번들 안 패킷 상한(BundlerInfo: 클라이언트가 4096 개를 넘으면 연결을 끊는다). */
    public static final int BUNDLE_MAX = org.domi.furnace.api.packet.PacketService.BUNDLE_MAX;

    /**
     * 바닐라 ClientboundBundlePacket: 구분자(bundle_delimiter) 사이에 넣어 클라이언트가 한 프레임에 함께 처리한다(엔티티 생성 묶음 — 맨몸·기본 모습 깜박임 없음).
     * 이벤트 루프 작업 하나로 써서 다른 스레드가 보낸 패킷이 묶음 사이에 끼지 않는다. 변장으로 늘어난 패킷도 묶음 안에 들어가고, 상한을 넘을 때만 나눈다.
     * 프레임을 모두 만든 뒤 한꺼번에 쓴다 — 도중에 예외가 나면 아무것도 쓰지 않는다(구분자가 열린 채 남지 않게). 구분자는 패킷 리스너를 거치지 않는다
     * (취소되면 짝이 어긋나 클라이언트가 멈춘다). 안의 패킷이 모두 취소되면 아무것도 보내지 않는다.
     */
    public void sendBundle(java.util.List<? extends Packet> packets) {
        if (!packets.isEmpty()) sendBundle(new org.domi.furnace.server.net.io.PacketBundle(packets));
    }

    /** {@link #sendBundle(java.util.List)} 와 같다. 같은 묶음을 여러 사람에게 보내면 프레임 바이트를 나눠 쓴다. */
    public void sendBundle(org.domi.furnace.server.net.io.PacketBundle bundle) {
        java.util.List<Packet> copy = bundle.packets();
        if (copy.isEmpty()) return;
        runOnLoop(() -> {
            if (copy.size() <= BUNDLE_MAX && writeWhole(bundle)) {
                scheduleFlush();
                return;
            }
            // 플러그인의 netty 처리기가 달린 접속은 Paper 처럼 번들을 통째로 본다 — 변장까지 끝낸 목록을 한 번에 넘긴다
            boolean whole = org.domi.furnace.server.net.PacketTaps.tapsBundles(channel);
            java.util.List<Packet> list = whole ? org.domi.furnace.server.net.PacketTaps.outboundBundle(channel, viewed(copy)) : copy;
            java.util.List<Object> frames = new java.util.ArrayList<>(copy.size() + 4);
            int total = 0;
            try {
                frames.add(delimiterFrame());
                int n = 0;
                for (Packet p : list) {
                    Object view = whole ? p : viewRewriter.rewrite(this, p);   // 플레이어별 변장(규칙이 없으면 그대로)
                    Packet[] many = view == p ? new Packet[] {p} : view instanceof Packet[] arr ? arr : view instanceof Packet one ? new Packet[] {one} : new Packet[0];
                    if (n > 0 && n + many.length > BUNDLE_MAX) {   // 변장으로 늘어난 수까지 세어 넘을 때만 나눈다
                        frames.add(delimiterFrame());
                        frames.add(delimiterFrame());
                        n = 0;
                    }
                    for (Packet one : many) {
                        Object msg = whole ? org.domi.furnace.server.net.io.SharedChunkFrames.encodeTapped(channel, one)
                                : org.domi.furnace.server.net.io.SharedChunkFrames.encode(channel, one);
                        if (msg == null) continue;   // 플러그인 리스너가 취소
                        frames.add(msg);
                        n++;
                        total++;
                    }
                }
                frames.add(delimiterFrame());
            } catch (RuntimeException | Error e) {
                for (Object f : frames) io.netty.util.ReferenceCountUtil.release(f);
                throw e;
            }
            if (total == 0) {   // 모두 취소 — 빈 번들은 보내지 않는다
                for (Object f : frames) io.netty.util.ReferenceCountUtil.release(f);
                return;
            }
            for (Object f : frames) channel.write(f);
            scheduleFlush();
        });
    }

    /** 이벤트 루프에서: 이 사람에게만 다르게 보일 것도, 볼 리스너도 없으면 번들을 통째로 잇는다. 거짓이면 아무것도 쓰지 않았다. */
    private boolean writeWhole(org.domi.furnace.server.net.io.PacketBundle bundle) {
        if (!viewRewriter.passesEntities(this)) return false;
        for (Packet p : bundle.packets()) {   // 버퍼를 쥔 청크 패킷·차원을 알리는 패킷은 하나씩 지나야 한다
            if (p instanceof org.domi.furnace.server.net.protocol.play.LevelChunkWithLight || p instanceof org.domi.furnace.server.net.protocol.play.Respawn
                    || p instanceof org.domi.furnace.server.net.protocol.play.LoginPlay) return false;
        }
        try (org.domi.furnace.server.net.io.PacketRun run = org.domi.furnace.server.net.io.PacketRun.open(channel)) {
            return run != null && run.addBundle(bundle);
        }
    }

    /** 다른 사람에게 이 플레이어를 보일 때의 번들. 모습이 그대로면 같은 것을 나눠 쓴다(Region.pairingBundle). */
    public volatile org.domi.furnace.server.net.io.PacketBundle pairingBundle;

    /** 변장을 거친 목록(늘거나 줄 수 있다). */
    private java.util.List<Packet> viewed(java.util.List<Packet> packets) {
        java.util.List<Packet> out = new java.util.ArrayList<>(packets.size());
        for (Packet p : packets) {
            Object view = viewRewriter.rewrite(this, p);
            if (view instanceof Packet[] many) java.util.Collections.addAll(out, many);
            else if (view instanceof Packet one) out.add(one);
        }
        return out;
    }

    /** 구분자 프레임 — 플러그인 패킷 리스너를 거치지 않는다(취소·묵음 번들에서도 짝이 맞아야 한다). */
    private io.netty.buffer.ByteBuf delimiterFrame() {
        io.netty.buffer.ByteBuf buf = channel.alloc().buffer(1);
        Types.writeVarInt(buf, org.domi.furnace.server.net.protocol.play.BundleDelimiter.ID);
        return buf;
    }

    /** 이벤트 루프에서: 변장을 거쳐 쓴다. 쓴 패킷 수(취소·변장으로 안 보내면 0). */
    /** Paper ServerPlayer.compassTarget: 마지막으로 보낸 기본 스폰 위치 패킷의 칸(그때 플레이어 차원). 아직 없으면 null. */
    public record CompassTarget(String dimension, int x, int y, int z) {}

    private volatile CompassTarget compassTarget;

    public CompassTarget compassTarget() { return compassTarget; }

    /** 나가는 패킷을 본다(Paper ServerCommonPacketListenerImpl.send 의 기본 스폰 위치 → compassTarget). 연결 처리기의 직접 쓰기도 부른다. */
    public void observeOutgoing(Packet packet) {
        if (packet instanceof org.domi.furnace.server.net.protocol.play.SetDefaultSpawnPosition s) compassTarget = new CompassTarget(dimension(), s.x(), s.y(), s.z());
    }

    private int writeViewed(Packet packet) {
        Object view = viewRewriter.rewrite(this, packet);   // 플레이어별 변장(규칙이 없으면 그대로)
        if (view == packet) return writeOne(packet) ? 1 : 0;
        if (view instanceof Packet[] many) {
            int n = 0;
            for (Packet one : many) if (writeOne(one)) n++;
            return n;
        }
        if (view instanceof Packet one) return writeOne(one) ? 1 : 0;
        return 0;   // 변장 때문에 보내지 않는다(살아 있지 않은 모습에 보내는 속성 등)
    }

    /** 보낼 때마다 flush(시스템 호출) 하지 않고, 같은 순간에 쌓인 패킷은 한 번에 내보낸다(플래그는 이벤트 루프 스레드에서만 만진다). */
    private void scheduleFlush() {
        if (!flushPending) {
            flushPending = true;
            runOnLoop(() -> {
                flushPending = false;
                channel.flush();
            });
        }
    }

    private boolean flushPending;

    /**
     * 연결 이벤트 루프에서 돌린다. 루프가 이미 끝났으면(서버 종료 — 네트워크 정지가 루프 종료까지 기다린 뒤) 버린다: 끊긴 연결이라 보낼 곳이
     * 없고, 던지면 종료 직전 틱(끊긴 플레이어 정리 → 다른 플레이어에게 보내기)이 중간에 끊긴다.
     */
    private void runOnLoop(Runnable task) {
        if (channel == null) return;   // 연결 없는 플레이어(월드에 없는 플레이어·시험용) — 보낼 곳이 없다
        flushGathered();   // 먼저 모은 것이 앞에 나간다
        if (!entering && org.domi.furnace.server.net.PacketTaps.deferInsideListener(channel, task)) return;   // 리스너 안에서 보냄 — 지금 패킷 앞에
        try {
            org.domi.furnace.server.net.LoopWakes.execute(channel.eventLoop(), holdSends ? () -> holdOrRun(task) : task);
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // 닫힌 루프 — 패킷을 버린다
        }
    }

    /** 접속 이벤트를 전역 스레드에서 부르는 동안 LoginPlay 등 첫 패킷 앞으로 새치기하지 않게 보내기를 모은다(보통은 거짓). */
    private volatile boolean holdSends;
    /** 모은 보내기 — 이벤트 루프에서만. null 이면 이미 풀렸다. */
    private java.util.ArrayDeque<Runnable> heldSends;

    private void holdOrRun(Runnable task) {
        if (heldSends != null) heldSends.add(task);
        else task.run();
    }

    /** 아직 아무 데도 공개하지 않은 플레이어의 보내기를 모으기 시작한다. */
    public void holdSends() {
        if (holdSends) return;   // 로그인 단계부터 모으고 있었다
        heldSends = new java.util.ArrayDeque<>();
        holdSends = true;
    }

    /**
     * 로그인·구성 단계: 플레이어 객체는 있지만 클라이언트가 아직 플레이 패킷을 읽지 못한다. 이때 플러그인이 보낸 것은 월드에 들어갈 때까지 모은다.
     */
    private volatile boolean entering;

    public boolean entering() { return entering; }

    /** 아직 아무 데도 공개하지 않은 플레이어를 로그인 단계의 플레이어로 삼는다. */
    public void beginEntering() {
        holdSends();
        entering = true;
    }

    /** 플레이 단계로 넘어왔다 — 모은 보내기는 {@link #releaseSends} 때 나간다. */
    public void endEntering() { entering = false; }

    /** 모은 보내기를 이 시점의 차례에 내보낸다(부르기 전에 낸 것 다음, 뒤에 낼 것 앞). 모으지 않았으면 아무것도 하지 않는다. */
    public void releaseSends() {
        if (!holdSends) return;
        try {
            channel.eventLoop().execute(() -> {
                java.util.ArrayDeque<Runnable> q = heldSends;
                heldSends = null;
                for (Runnable r; q != null && (r = q.poll()) != null;) r.run();
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // 닫힌 루프 — 패킷을 버린다
        }
        holdSends = false;
    }

    /** 이 연결의 엔티티 모습 바꾸기(변장) 상태 — 이벤트 루프에서만. */
    private final org.domi.furnace.server.entity.view.ViewRewriter viewRewriter = new org.domi.furnace.server.entity.view.ViewRewriter();

    /** 시험용. */
    public org.domi.furnace.server.entity.view.ViewRewriter viewRewriter() { return viewRewriter; }

    /** 이 접속의 화면 덮어쓰기(가상 블록·바이옴 층, 장비 덮어쓰기, 개인 월드 보더) — 아무 스레드. */
    private final org.domi.furnace.server.entity.view.ViewLayers viewLayers = new org.domi.furnace.server.entity.view.ViewLayers();

    public org.domi.furnace.server.entity.view.ViewLayers viewLayers() { return viewLayers; }

    /** 이벤트 루프에서: 인코딩해 쓴다. 플러그인 패킷 리스너가 취소했으면 false. */
    private boolean writeOne(Packet packet) {
        Object msg = org.domi.furnace.server.net.io.SharedChunkFrames.encode(channel, packet);
        if (msg == null) return false;
        channel.write(msg);
        return true;
    }

    private volatile org.domi.furnace.api.text.Text kickReason;

    /** 서버가 끊은 사유(퇴장 로그용), 없으면 null. */
    public org.domi.furnace.api.text.Text kickReason() { return kickReason; }

    /** 플러그인이 가로챈 채팅 입력 처리기(API Player.chatInputHandler). 채팅 사슬(채팅 실행기 스레드)이 읽는다. 퇴장한 객체는 다시 쓰이지 않으니 따로 지우지 않는다. */
    private volatile java.util.function.Consumer<String> chatInputHandler;

    public void chatInputHandler(java.util.function.Consumer<String> handler) { this.chatInputHandler = handler; }

    public java.util.function.Consumer<String> chatInputHandler() { return chatInputHandler; }

    /**
     * 사유 패킷을 보낸 뒤 연결을 닫는다(중복 로그인 킥 등). 어느 스레드에서든 안전 — 다만 PlayerKickEvent 는 부른 스레드에서 나니
     * 채팅 스레드 같은 비동기 문맥에서는 {@code ServerCore.kickOnGlobal} 을 쓴다. 플러그인이 취소했으면 false.
     */
    public boolean kick(Packet packet, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause) {
        if (packet instanceof org.domi.furnace.server.net.protocol.play.Disconnect d && !isDisconnected()) {   // 플러그인 PlayerKickEvent: 사유 바꾸기·취소
            org.domi.furnace.api.text.Text reason = vitals().env().gameEvents().playerKick(this, d.reason(), cause);
            if (reason == null) return false;
            if (reason != d.reason()) packet = new org.domi.furnace.server.net.protocol.play.Disconnect(reason);
        }
        kickForced(packet);
        return true;
    }

    /** 원인을 모르는 내보내기(UNKNOWN) — 가능하면 원인을 싣는 {@link #kick(Packet, org.domi.furnace.api.event.player.PlayerKickEvent.Cause)} 를 쓴다. */
    public boolean kick(Packet packet) { return kick(packet, org.domi.furnace.api.event.player.PlayerKickEvent.Cause.UNKNOWN); }

    /** 취소할 수 없는 내보내기(서버 종료 등) — 플러그인 이벤트 없이. */
    public void kickForced(Packet packet) {
        if (packet instanceof org.domi.furnace.server.net.protocol.play.Disconnect d) {
            kickReason = d.reason();
            chat().chain().close();   // Paper onDisconnect: 내보내기로 정해지면 줄에 남은 채팅·명령은 버린다
            org.domi.furnace.api.text.Text r = localize(d.reason());
            if (r != d.reason()) packet = new org.domi.furnace.server.net.protocol.play.Disconnect(r);
        }
        final Packet out = packet;
        runOnLoop(() -> {
            // 다른 패킷처럼 플러그인 패킷 리스너·처리기를 거친다. 버려도 내보내기는 그대로다(사유 없이 닫힌다)
            Object msg = org.domi.furnace.server.net.io.SharedChunkFrames.encode(channel, out);
            if (msg != null) {
                channel.writeAndFlush(msg).addListener(io.netty.channel.ChannelFutureListener.CLOSE);
                return;
            }
            channel.flush();
            channel.close();
        });
    }

    public int entityId() { return detached && detachedNumber != null ? detachedNumber : entityId; }
    /** ServerPlayer.raidOmenPosition: 습격 징조를 받은 자리(끝날 때 습격을 연다). 저장은 PlayerVitals(raid_omen_position). */
    public org.domi.furnace.server.block.Pos raidOmenPosition() { return vitals().raidOmenPosition(); }

    public void setRaidOmenPosition(org.domi.furnace.server.block.Pos p) { vitals().raidOmenPosition(p); }
    /** ServerPlayer.clearRaidOmenPosition: raidOmenPosition = null. */
    public void clearRaidOmenPosition() { vitals().raidOmenPosition(null); }

    /** ServerPlayer.getRespawnPosition: 리스폰 자리(없으면 null). 저장은 PlayerVitals 정수 세 칸. */
    public org.domi.furnace.server.block.Pos getRespawnPosition() {
        int[] p = vitals().respawnPos();
        return p == null ? null : new org.domi.furnace.server.block.Pos(p[0], p[1], p[2]);
    }
    /** ServerPlayer.giveExperiencePoints / giveExperienceLevels / setExperienceLevels / setExperiencePoints(거부 없는 바닐라 몸통). */
    public void giveExperiencePoints(int amount) { vitals().giveExperiencePoints(amount); }
    public void giveExperienceLevels(int levels) { vitals().giveExperienceLevels(levels); }
    public void setExperienceLevels(int level) { vitals().setExperienceLevels(level); }
    public void setExperiencePointsVanilla(int points) { vitals().setExperiencePointsClamped(points); }
    /** ServerPlayer.resetSentInfo / setSpawnExtraParticlesOnFall. */
    public void resetSentInfoVanilla() { vitals().resetSentInfoVanilla(); }
    public void setSpawnExtraParticlesOnFall(boolean v) { vitals().setSpawnExtraParticlesOnFall(v); }
    /** ServerPlayer.getRespawnAngle. */
    public float getRespawnAngle() { return vitals().respawnAngle(); }
    /** ServerPlayer.isRespawnForced. */
    public boolean isRespawnForced() { return vitals().respawnForced(); }

    public boolean isSpectator() { return gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR; }

    public UUID uuid() { return uuid; }
    /** 프로필 이름(Paper getName·getScoreboardName = gameProfile 이름). */
    public String name() { return profileState.profile().name(); }

    /** 프로필 속성(세션 서버가 준 textures 등) — 탭 목록 add_player 로 다른 클라에 전달돼 스킨이 보인다. */
    public java.util.List<org.domi.furnace.server.players.GameProfile.Property> profileProperties() { return profileState.profile().properties(); }

    // 생존 상태(게임 모드·체력·허기·경험치·사망). 스레드 안전.
    private final PlayerVitals vitals = newVitals();

    /** 생존 상태를 만든다({@link DrivenPlayer} 만 다른 것을 준다). 생성 중에 불리므로 하위 클래스는 제 필드를 읽지 않는다. */
    PlayerVitals newVitals() { return new PlayerVitals(this); }

    public PlayerVitals vitals() { return vitals; }

    private final org.domi.furnace.server.recipe.RecipeBook recipeBook = new org.domi.furnace.server.recipe.RecipeBook();

    private volatile org.domi.furnace.server.advancement.PlayerAdvancements advancements;

    /** 바닐라 enteredNetherPosition: 오버월드에서 네더로 들어갈 때의 오버월드 위치(nether_travel 거리 기준). 아니면 null. */
    public volatile double[] enteredNetherPosition;

    /** ServerPlayer.addAdditionalSaveData 의 enteredNetherPosition(있을 때만). */
    public void saveEnteredNether(org.domi.furnace.server.net.io.nbt.NbtCompound out) {
        double[] at = enteredNetherPosition;
        if (at == null) return;
        var t = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        t.putDouble("x", at[0]);
        t.putDouble("y", at[1]);
        t.putDouble("z", at[2]);
        out.putCompound("enteredNetherPosition", t);
    }

    /** readAdditionalSaveData: 칸이 없으면 지금 값을 그대로 둔다. */
    public void loadEnteredNether(org.domi.furnace.server.net.io.nbt.NbtCompound in) {
        if (in.tags().get("enteredNetherPosition") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound t) {
            enteredNetherPosition = new double[] {t.getDouble("x"), t.getDouble("y"), t.getDouble("z")};
        }
    }
    /** PlayerDeathEvent 처리기가 도는 중(사망 처리의 뒷부분이 아직 남았다) — 그 안의 되살리기는 사망 처리 뒤로 미룬다. */
    public volatile boolean inDeathEvent;

    /** 발전 과제 진행(바닐라 ServerPlayer.getAdvancements). 데이터 팩 없이 뜬 서버면 null. */
    public org.domi.furnace.server.advancement.PlayerAdvancements advancements() { return advancements; }

    public void advancements(org.domi.furnace.server.advancement.PlayerAdvancements a) { this.advancements = a; }

    private final java.util.concurrent.atomic.AtomicInteger commandTreesAsked = new java.util.concurrent.atomic.AtomicInteger();
    private int commandTreeSent;   // 이벤트 루프에서만

    /** 명령 트리를 새로 만들기 시작한다. 돌려준 차례를 {@link #sendCommandTree} 에 넘긴다. 아무 스레드. */
    public int askCommandTree() { return commandTreesAsked.incrementAndGet(); }

    /** 만든 명령 트리를 보낸다. 트리는 여러 스레드에서 만들어지므로 나중에 시작한 것이 이미 나갔으면 버린다(낡은 권한의 트리가 마지막에 남지 않게). */
    public void sendCommandTree(int ticket, Packet tree) {
        send(tree, () -> {
            if (ticket - commandTreeSent <= 0) return false;
            commandTreeSent = ticket;
            return true;
        });
    }

    /** 레시피 북(바닐라 ServerRecipeBook). */
    public org.domi.furnace.server.recipe.RecipeBook recipeBook() { return recipeBook; }

    /** 바닐라 ServerPlayer.awardRecipes — 새로 배운 것만 ADD 로 알린다. @return 새로 배운 수 */
    public int awardRecipes(java.util.Collection<org.domi.furnace.server.data.ResourceId> ids,
                            org.domi.furnace.server.recipe.RecipeManager recipes) {
        var added = recipeBook.addRecipes(ids, recipes, id -> gameEvents().recipeDiscover(this, id.toString()));
        // 바닐라 ServerRecipeBook.addRecipes: 레시피마다 recipe_unlocked 를 ADD 패킷보다 먼저
        var adv = advancements;
        if (adv != null) for (var id : added) adv.trigger("minecraft:recipe_unlocked", id);
        var packet = recipeBook.addPacket(added, recipes);
        if (packet != null) send(packet);
        return added.size();
    }

    /** 바닐라 ServerPlayer.resetRecipes — 잊은 것의 표시를 REMOVE 로 알린다. @return 잊은 수 */
    public int resetRecipes(java.util.Collection<org.domi.furnace.server.data.ResourceId> ids,
                            org.domi.furnace.server.recipe.RecipeManager recipes) {
        var removed = recipeBook.removeRecipes(ids);
        var packet = recipes == null ? null : org.domi.furnace.server.recipe.RecipeBook.removePacket(removed, recipes);
        if (packet != null) send(packet);
        return removed.size();
    }

    /** 바닐라 ServerRecipeBook.sendInitialRecipeBook: 설정을 보내고 아는 레시피로 책을 새로 채운다. */
    public void sendRecipeBook(org.domi.furnace.server.recipe.RecipeManager recipes) {
        send(recipeBook.settingsPacket());
        if (recipes != null) send(recipeBook.initialPacket(recipes));
    }

    public org.domi.furnace.server.world.GameMode gameMode() { return vitals.gameMode(); }

    /** ServerGamePacketListenerImpl.dropSpamTickCount: 크리에이티브 버리기 한도(버릴 때 +20, 매 틱 -1, 1480 이상이면 막음). */
    private final java.util.concurrent.atomic.AtomicInteger dropSpam = new java.util.concurrent.atomic.AtomicInteger();

    /** 크리에이티브 버리기를 허용하면 +20 하고 참. */
    public boolean tryCreativeDrop() {
        while (true) {
            int v = dropSpam.get();
            if (v >= 1480) return false;
            if (dropSpam.compareAndSet(v, v + 20)) return true;
        }
    }

    public void tickDropSpam() { dropSpam.updateAndGet(v -> v > 0 ? v - 1 : 0); }

    /** hasInfiniteMaterials: abilities.instabuild(게임 모드가 아니라 능력 값 — 플러그인이 능력만 바꿀 수 있다). */
    public boolean hasInfiniteMaterials() { return vitals().instabuild(); }

    /** LivingEntity.take(entity, count): 그 엔티티를 보는 플레이어들에게 줍는 동작(take_item_entity). 제거되기 전에 부른다. */
    public void take(Entity e, int count) {
        if (!e.isRemoved() && e.tracker != null) {
            e.tracker.broadcast(new org.domi.furnace.server.net.protocol.play.TakeItemEntity(e.id(), entityId, count));
        }
    }

    /** 경험치 구슬 줍기 쿨다운(바닐라 takeXpDelay — 줍으면 2, 틱마다 감소). */
    public int takeXpDelay;

    /** 마지막으로 받아들인 이동 패킷의 변위(서버가 아는 deltaMovement 의 근사 — 밀려나기 계산에 쓴다). */
    private volatile double moveDx, moveDy, moveDz;

    // ------------------------------------------------------------------ Targetable(몹이 겨냥하는 대상으로서의 플레이어)

    @Override public int id() { return entityId(); }

    /** Entity.getEyeY: 발 + 자세의 눈높이(float). */
    @Override public double eyeY() { return y + eyeHeight(); }

    /**
     * 서버가 계산하는 자세(Player.updatePlayerPose) — 소유 region 이 매 틱 정한다.
     * swimming: Entity 수영 플래그(질주 중 물속), crawling: 서 있을 틈이 없어 수영 자세로 눌린 경우, forcedCrouch: 서 있을 틈은 없고 웅크릴 틈은 있는 경우.
     */
    public volatile boolean swimming, crawling, forcedCrouch;

    /** 수영·기어가기 자세(키 0.6, 눈 0.4). */
    public boolean isSwimPose() { return swimming || crawling; }

    private boolean isCrouchPose() { return sneaking || forcedCrouch; }

    /** 바닐라 getEyeHeight(Player.POSES 의 눈높이, float): 겉날개·수영·회전 공격 0.4, 잠 0.2, 웅크림 1.27, 서기 1.62. */
    public float eyeHeight() { return sleepingPos != null && !fallFlying ? 0.2F : (isLowPose() ? 0.4F : isCrouchPose() ? 1.27F : 1.62F) * scale; }

    /** 키 0.6·눈 0.4 인 자세(겉날개·수영·기어가기·회전 공격). */
    private boolean isLowPose() { return fallFlying || isSwimPose() || autoSpinAttackTicks > 0; }

    /** LivingEntity.appliedScale: 크기(SCALE) 속성을 몸에 반영한 값 — 틱 끝의 {@link #syncAttributes} 가 갱신한다. */
    private volatile float scale = 1.0F;

    public float scale() { return scale; }

    @Override public float bbWidth() { return sleepingPos != null && !fallFlying ? 0.2F : 0.6F * scale; }

    /** 자세 크기(Player.POSES): 잠은 0.2×0.2 고정(ServerPlayer.die 는 super.die 를 부르지 않아 서버에서는 죽어도 DYING 이 되지 않는다), 겉날개·수영 0.6×0.6, 웅크림 1.5, 서기 1.8 은 크기 속성을 곱한다. */
    @Override public float bbHeight() { return sleepingPos != null && !fallFlying ? 0.2F : (isLowPose() ? 0.6F : isCrouchPose() ? 1.5F : 1.8F) * scale; }

    @Override
    public AABB boundingBox() { return boundingBoxAt(x, y, z); }

    /** 바닐라 makeBoundingBox(position): 지금 자세 크기의 몸통을 그 발 자리에. */
    public AABB boundingBoxAt(double px, double py, double pz) {
        double hw = bbWidth() / 2.0;
        return new AABB(px - hw, py, pz - hw, px + hw, py + bbHeight(), pz + hw);
    }

    // ------------------------------------------------------------------ 잠(바닐라 Player.sleepCounter·LivingEntity.DATA_SLEEPING_POS)
    // 소유 region 스레드가 쓰고, 전역 스레드(밤 건너뛰기)와 연결 스레드(이동 패킷 무시)가 읽는다.

    private volatile org.domi.furnace.server.block.Pos sleepingPos;
    private volatile int sleepCounter;
    /** 이 플레이어를 가진 region 의 블록 레벨(소유 region 이 매 틱 넣는다 — 피해로 깰 때 침대를 고친다). */
    public volatile org.domi.furnace.server.block.ChunkLevel currentLevel;

    public java.util.Optional<org.domi.furnace.server.block.Pos> getSleepingPos() { return java.util.Optional.ofNullable(sleepingPos); }

    public org.domi.furnace.server.block.Pos sleepingPos() { return sleepingPos; }

    public void setSleepingPos(org.domi.furnace.server.block.Pos p) { sleepingPos = p; }

    public boolean isSleeping() { return sleepingPos != null; }

    public int sleepCounter() { return sleepCounter; }

    public void sleepCounter(int v) { sleepCounter = v; }

    /** 자는 동안 소유 region 이 떠 둔 일어설 자리 {x, y, z, yaw}(자지 않으면 null) — 자는 중 접속 종료의 저장 위치. */
    private volatile double[] sleepStandUp;

    public double[] sleepStandUp() { return sleepStandUp; }

    public void sleepStandUp(double[] v) { sleepStandUp = v; }

    /** Player.isSleepingLongEnough: 자는 중이고 100틱 이상. */
    public boolean isSleepingLongEnough() { return sleepingPos != null && sleepCounter >= 100; }

    /** 서버 쪽 위치만 바꾼다(패킷 없음 — 바닐라 setPos). 소유 region 스레드. */
    public void setPosRaw(double x, double y, double z) {
        this.x = x; this.y = y; this.z = z;
        positionWritten(x, z);
    }

    /** 서버 쪽 회전만 바꾼다(setYRot·setXRot). */
    public void setRotRaw(float yaw, float pitch) {
        this.yaw = yaw; this.pitch = pitch;
    }

    @Override
    public org.domi.furnace.server.block.Pos blockPosition() { return new org.domi.furnace.server.block.Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)); }

    /** LivingEntity.isAlive: 제거되지 않았고(퇴장 처리 뒤·엔드 크레딧 중이면 거짓) 체력이 있다 — 나간 플레이어를 몹이 계속 노리지 않는다. */
    @Override public boolean isAlive() { return !removedFromLevel && !quitMountHandled && !vitals.isDeadOrDying(); }

    /** Player.canBeSeenAsEnemy: 무적 능력(크리에이티브·관전자)이 없고 살아 있다. */
    @Override
    public boolean canBeSeenAsEnemy() {
        var gm = gameMode();
        return isAlive() && gm != org.domi.furnace.server.world.GameMode.CREATIVE && gm != org.domi.furnace.server.world.GameMode.SPECTATOR;
    }

    /** getVisibilityPercent: 웅크리면 ×0.8, 투명이면 ×0.7×방어구 가림, 몹과 같은 종류 머리 아이템이면 ×0.5. */
    @Override
    public double visibilityPercent(Entity looker) {
        ItemStack head = equipment(EquipmentSlot.HEAD);
        return Visibility.percent(sneaking, isInvisible(), Visibility.armorCoverPercentage(head, equipment(EquipmentSlot.CHEST), equipment(EquipmentSlot.LEGS), equipment(EquipmentSlot.FEET)), head, looker);
    }

    /** 투명 효과가 있는가(LivingEntity.updateInvisibilityStatus: 공유 플래그 5). */
    public boolean isInvisible() { return vitals.persistentInvisibility() || vitals.hasEffect(org.domi.furnace.server.effect.MobEffect.INVISIBILITY); }

    /** 이번 틱 눈이 물속인가(바닐라 wasEyeInWater && isInWater — 자세 계산이 매 틱 넣는다). */
    public volatile boolean underWaterTick;

    /** 엔티티 NBT "Glowing"(바닐라 Entity.hasGlowingTag). 어느 스레드에서나 쓰고 다음 틱 공유 플래그로 나간다. */
    private volatile boolean glowingTag;

    public boolean hasGlowingTag() { return glowingTag; }

    public void setGlowingTag(boolean v) { glowingTag = v; }

    /** Entity.isCurrentlyGlowing + LivingEntity: 발광 태그나 발광 효과(공유 플래그 6). */
    public boolean isCurrentlyGlowing() { return glowingTag || vitals.hasEffect(org.domi.furnace.server.effect.MobEffect.GLOWING); }

    @Override public boolean isPlayer() { return true; }

    @Override
    public boolean hurtByMob(Entity.Damage source, float amount, Mob attacker) {
        return vitals.hurtWithBaseKnockback(org.domi.furnace.server.entity.damage.DamageType.byKey(source.type()), amount, attacker, shieldSource(source.type(), attacker, null), null);
    }

    /** 직접 엔티티(투사체가 아닌 것도 — 소환사 송곳니)가 따로 있는 몹 피해: 방패·넉백 방향은 그 직접 엔티티 위치(바닐라 getSourcePosition). */
    public boolean hurtByMobVia(Entity.Damage source, float amount, Mob attacker, Entity direct) {
        return vitals.hurtWithBaseKnockback(org.domi.furnace.server.entity.damage.DamageType.byKey(source.type()), amount, attacker, shieldSource(source.type(), attacker, direct), direct);
    }

    /**
     * Entity.push: 서버 속도에 더하고 hasImpulse 만 세운다 — 바닐라는 여기서 패킷을 보내지 않는다(hurtMarked 가 선 경우만 틱 머리에서 보냄).
     * 다른 region 스레드에서 와도 주인 스레드 작업으로 넘겨 순서를 지킨다(최대 한 틱 지연).
     */
    @Override
    public void addDeltaMovement(double dx, double dy, double dz) {
        runOnOwnerOrNow(() -> motion.push(dx, dy, dz));
    }

    @Override
    public void pushBy(double dx, double dy, double dz, Rider pusher) {
        runOnOwnerOrNow(() -> {
            double[] k = gameEvents().entityPushedByAttack(this, pusher, new double[] {dx, dy, dz});
            if (k != null) motion.push(k[0], k[1], k[2]);
        });
    }

    /** setDeltaMovement(현재 + 벡터) — hasImpulse 는 세우지 않는다(바닐라 Entity.addDeltaMovement). */
    public void addVelocityNoImpulse(double dx, double dy, double dz) {
        runOnOwnerOrNow(() -> {
            double[] v = motion.velocity();
            motion.setVelocity(v[0] + dx, v[1] + dy, v[2] + dz);
        });
    }

    /** Player.attack 끝: 때린 쪽 속도 × (0.6, 1, 0.6). */
    public void scaleVelocityAfterAttack() {
        runOnOwnerOrNow(() -> {
            double[] v = motion.velocity();
            motion.setVelocity(v[0] * 0.6, v[1], v[2] * 0.6);
        });
    }

    /** push 뒤 ServerPlayer 속도 패킷을 바로 보낸다(MaceItem.knockback). 더하기·보내기가 주인 스레드에서 쪼개지지 않는다. */
    public void pushAndSendNow(double dx, double dy, double dz) {
        runOnOwnerOrNow(() -> {
            motion.push(dx, dy, dz);
            sendCurrentVelocity();
        });
    }

    /** 속도 Y 만 바꾸고(setDeltaMovement(with Y)) 현재 속도를 바로 보낸다(MaceItem.hurtEnemy). */
    public void setVelocityYAndSendNow(double vy) {
        runOnOwnerOrNow(() -> {
            double[] v = motion.velocity();
            motion.setVelocity(v[0], vy, v[2]);
            sendCurrentVelocity();
        });
    }

    private void sendCurrentVelocity() {
        double[] v = motion.velocity();
        send(new org.domi.furnace.server.net.protocol.play.SetEntityMotion(entityId, v[0], v[1], v[2]));
    }

    // 바닐라 구조: knockback 은 deltaMovement 만 바꾸고, 속도 패킷은 hurtMarked(markHurt)가 선 틱의 sendChanges(몹 틱 앞)에 현재 속도로 한 번만 나간다.
    // 방패로 완전히 막으면 markHurt 가 서지 않아 패킷이 0건이다. 속도는 서버 물리 그림자(PlayerMotion)가 가지며 주인 스레드만 쓴다 —
    // 다른 region 스레드가 맞추면 주인 스레드 작업으로 넘긴다(순서 보존).
    private final Object knockbackLock = new Object();
    private boolean hurtMarked;

    /** LivingEntity.markHurt: 다음 속도 보내기 때 현재 속도를 보낸다. */
    public void markHurt() {
        // 다른 region 스레드에서 오면 같은 주인 큐에 넣어 표시→넉백→보내기·되돌림 순서를 지킨다(표시만 먼저 서면 틱 머리가 넉백 전 속도를 보낸다)
        runOnOwnerOrNow(() -> { synchronized (knockbackLock) { hurtMarked = true; } });
    }

    /** hurtMarked 필드(바닐라 뜻) 읽기 — 어느 스레드에서든. */
    public boolean isHurtMarked() { return peekHurtMarked(); }

    /** hurtMarked 필드 쓰기(플러그인 필드 쓰기·Bukkit setVelocity) — 주인 스레드 작업 순서로. */
    public void setHurtMarked(boolean marked) {
        if (marked) markHurt();
        else runOnOwnerOrNow(this::clearHurtMarked);
    }

    /** setDeltaMovement(플러그인·필드 쓰기): 서버 속도를 통째로 바꾼다(주인 스레드 작업 순서로, hurtMarked 는 건드리지 않는다). */
    public void setDeltaMovement(double x, double y, double z) {
        runOnOwnerOrNow(() -> motion.setVelocity(x, y, z));
    }

    private boolean peekHurtMarked() {
        synchronized (knockbackLock) { return hurtMarked; }
    }

    private void clearHurtMarked() {
        synchronized (knockbackLock) { hurtMarked = false; }
    }

    public org.domi.furnace.server.plugin.GameEvents gameEvents() {
        var env = vitals.env();
        return env == null ? org.domi.furnace.server.plugin.GameEvents.NONE : env.gameEvents();
    }

    /**
     * PlayerVelocityEvent(Paper ServerEntity.sendChanges·Player.attack 같은 자리): 지금 속도를 처리기에 보여 주고, 취소(null)면 false,
     * 아니면 처리기가 바꾼 속도를 서버 속도로 넣고 true. 이벤트는 잠금 밖에서(주인 스레드 작업 안).
     */
    private boolean velocityEventAllows() {
        return velocityEventAllows(motion.velocity());
    }

    /** shown: 처리기에 보여 줄 속도(틱 보내기는 지금 속도, 근접은 맞기 전 속도 — Paper Player.attack 의 vec3d). */
    private boolean velocityEventAllows(double[] shown) {
        double[] ev;
        inVelocityEvent = true;
        try {
            ev = gameEvents().playerVelocity(this, shown.clone());
        } finally {
            inVelocityEvent = false;
        }
        if (ev == null) return false;
        if (ev[0] != shown[0] || ev[1] != shown[1] || ev[2] != shown[2]) motion.setVelocity(ev[0], ev[1], ev[2]);   // player.setVelocity(event.getVelocity())
        return true;
    }

    /** 속도 이벤트를 부르는 중(주인 스레드만 만진다). */
    private boolean inVelocityEvent;

    /**
     * ServerEntity.sendChanges 의 `if (hurtMarked)`: 표시가 섰으면 PlayerVelocityEvent → 취소면 표시를 그대로 두고(다음 틱 다시) 안 보낸다,
     * 아니면 표시를 내리고 지금 속도로 set_entity_motion 한 번(주인 스레드, 몹 틱 앞).
     */
    public void sendPendingKnockback() {
        if (!peekHurtMarked()) return;
        if (!velocityEventAllows()) return;
        clearHurtMarked();
        sendCurrentVelocity();   // broadcastAndSend: 본인과 보는 사람 모두
        double[] v = motion.velocity();
        vitals.broadcastToTrackers(new org.domi.furnace.server.net.protocol.play.SetEntityMotion(entityId, v[0], v[1], v[2]));
    }

    /** ServerEntity.sendChanges 가운데 플레이어의 속도: 보는 사람에게만(주인 스레드, 몹 틱 앞). */
    public void sendTrackedVelocity() {
        var pkt = motion.takeTrackedVelocity();
        if (pkt != null) vitals.broadcastToTrackers(pkt);
    }

    /** 주인 region 이 아직 없으면(접속 중·시험) 바로, 있으면 {@link #runOnOwner}. */
    public void runOnOwnerOrNow(Runnable task) {
        if (ownerRegion == null || inVelocityEvent && isOnOwnerThread()) task.run();   // 이벤트 처리기 안의 쓰기는 큐 뒤로 밀리지 않고 바로(바뀐 속도가 먼저 나가야 한다)
        else runOnOwner(task);
    }

    /** 근접 공격 앞에서 맞는 쪽 속도를 저장한다(주인 스레드 순서로). 돌려주는 배열은 작업이 돌고 난 뒤에 채워진다. */
    public double[] saveVelocityForMelee() {
        double[] saved = new double[3];
        runOnOwnerOrNow(() -> System.arraycopy(motion.velocity(), 0, saved, 0, 3));
        return saved;
    }

    /**
     * Player.attack 끝: 맞은 쪽이 ServerPlayer 이고 hurtMarked 면 틱을 기다리지 않고 속도를 바로 보내고, 표시를 내리고,
     * 속도를 맞기 전 값으로 되돌린다(주인 스레드 순서로 — 저장·넉백·보내기·되돌리기가 쪼개지지 않게).
     */
    public void sendNowAndRevert(double[] saved) {
        runOnOwnerOrNow(() -> {
            if (!peekHurtMarked()) return;
            if (!velocityEventAllows(saved)) return;   // 취소: 보내지도 되돌리지도 않고 표시도 그대로(다음 틱 보내기가 다시 낸다)
            clearHurtMarked();
            sendCurrentVelocity();
            motion.setVelocity(saved[0], saved[1], saved[2]);
        });
    }

    /**
     * LivingEntity.knockback: 막힘 저항을 곱하고, 방향이 거의 0 이면 무작위로 다시 뽑고, 서버 속도를 바꾼다(보내기는 sendPendingKnockback).
     * 기준은 서버 물리 그림자 속도(바닐라 deltaMovement).
     */
    @Override
    public void knockback(double strength, double dx, double dz) { knockback(strength, dx, dz, null, "UNKNOWN"); }

    /** Paper 처럼 저항이 1 이라 세기가 0 이어도 속도는 절반이 된다. */
    @Override
    public void knockback(double strength, double dx, double dz, Rider attacker, String cause) {
        strength *= 1.0 - attributes().value(org.domi.furnace.server.attribute.Attribute.KNOCKBACK_RESISTANCE);
        var rnd = java.util.concurrent.ThreadLocalRandom.current();
        while (dx * dx + dz * dz < 1.0E-5F) {
            dx = (rnd.nextDouble() - rnd.nextDouble()) * 0.01;
            dz = (rnd.nextDouble() - rnd.nextDouble()) * 0.01;
        }
        double len = Math.sqrt(dx * dx + dz * dz);
        double nx = dx / len * strength, nz = dz / len * strength;
        final double str = strength;
        runOnOwnerOrNow(() -> {
            double[] v = motion.velocity();
            double[] n = LivingEntity.knockedBack(gameEvents(), this, attacker, cause, str, v, motion.knockedBack(str, nx, nz));
            if (n == null) return;
            motion.setVelocity(n[0], n[1], n[2]);
            motion.setHasImpulse(true);
        });
    }

    /** Player.hurtArmor: 발부터 머리까지 닳는다. */
    public void hurtArmor(String damageType, float amount, Object attacker) {
        EnchantEffects.doHurtEquipment(currentLevel, this, damageType, attacker, amount, EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD);
    }

    /** Player.hurtHelmet: 투구만 닳는다(떨어지는 모루·블록·종유석 — #damages_helmet). */
    public void hurtHelmet(String damageType, float amount, Object attacker) {
        EnchantEffects.doHurtEquipment(currentLevel, this, damageType, attacker, amount, EquipmentSlot.HEAD);
    }

    /** 방어구 칸(머리 5·가슴 6·다리 7·발 8)의 armor 속성 합 — 플레이어 기본 방어 0. */
    public float armorValue() {
        float sum = 0;
        String[] slots = {"head", "chest", "legs", "feet"};
        for (int i = 0; i < 4; i++) sum += org.domi.furnace.server.item.ItemTools.attributeBonus(inventory.get(5 + i), "minecraft:armor", slots[i]);
        return Math.clamp(sum, 0.0F, 30.0F);
    }

    public float armorToughness() {
        float sum = 0;
        String[] slots = {"head", "chest", "legs", "feet"};
        for (int i = 0; i < 4; i++) sum += org.domi.furnace.server.item.ItemTools.attributeBonus(inventory.get(5 + i), "minecraft:armor_toughness", slots[i]);
        return Math.clamp(sum, 0.0F, 20.0F);
    }

    /** 먹기·마시기 중인 손(없으면 -1)과 남은 틱 — region 스레드 전용. */
    public int usingHand = -1, usingTicks;
    /** 쓰기 시작한 아이템(LivingEntity.useItem 의 종류) — 손이 다른 아이템으로 바뀌면 사용이 끝난다. */
    public int usingItemId = -1;
    /** Paper LivingEntity.eatStartTime·totalEatTimeTicks(몹 {@link LivingEntity} 와 같은 뜻, 기록만). */
    public long eatStartTime = -1L;
    public int totalEatTimeTicks;
    /** 플러그인 아이템 동작이 시작한 오래 쓰기(없으면 null — 바닐라 아이템). 끝낸 쪽이 먼저 null 로 두지 않으면 stopUsingItem 이 끊긴 것으로 알린다. */
    public org.domi.furnace.server.block.ItemBehaviorHooks.Hold itemHold;

    /** 플러그인 아이템 동작이 마지막으로 받아들인 오른쪽 클릭의 차례(손 × 2 + 허공이면 1)와 그 틱. */
    private int behaviorUseStep, behaviorUseTick = Integer.MIN_VALUE / 2;

    /** 플러그인 아이템 동작이 이 오른쪽 클릭(entity·block = air 거짓, 허공 = 참)을 받아들였다. */
    public void behaviorUsed(int hand, boolean air) {
        behaviorUseStep = hand * 2 + (air ? 1 : 0);
        behaviorUseTick = combatTicks;
    }

    /**
     * 방금 플러그인 아이템 동작이 받아들인 클릭에 딸려 온 패킷인가. 클라이언트는 서버 쪽 동작을 몰라 못 쓴 것으로 보고 한 번의 클릭에 엔티티·블록 → 허공 → 왼손
     * 순서로 이어 보낸다 — 바닐라라면 첫 결과에서 멈췄을 것이라 버린다. 받아들인 동작이 없으면 늘 거짓.
     */
    public boolean followsBehaviorUse(int hand, boolean air) {
        return combatTicks - behaviorUseTick <= 1 && hand * 2 + (air ? 1 : 0) > behaviorUseStep;
    }

    /**
     * LivingEntity.startUsingItem 의 서버 쪽: 쓰는 손·남은 틱을 두고, 쓰던 중이 아니었으면 item_interact_start 게임 이벤트.
     * 손·틱을 바꾸는 곳은 모두 이것과 stopUsingItem 을 거친다(region 스레드).
     */
    public void startUsingItem(int hand, int ticks) {
        if (itemHold != null) stopUsingItem();   // 플러그인 동작의 오래 쓰기를 다른 쓰기가 밀어냈다
        boolean was = usingHand >= 0;
        usingHand = hand;
        usingTicks = totalEatTimeTicks = ticks;
        usingItemId = inventory().get(hand == 0 ? inventory().heldWindowSlot() : 45).itemId();
        eatStartTime = System.nanoTime();
        if (!was) itemInteractEvent(org.domi.furnace.server.world.gameevent.GameEvent.ITEM_INTERACT_START);
    }

    /** LivingEntity.stopUsingItem: 쓰던 중이었으면 멈추고 item_interact_finish(다 먹음·놓음·취소 모두). */
    public void stopUsingItem() {
        if (usingHand < 0) return;
        var hold = itemHold;
        int hand = usingHand;
        itemHold = null;
        usingHand = -1;
        totalEatTimeTicks = 0;
        eatStartTime = -1L;
        itemInteractEvent(org.domi.furnace.server.world.gameevent.GameEvent.ITEM_INTERACT_FINISH);
        if (hold != null) hold.cancelled(this, hand, usingTicks);
    }

    private void itemInteractEvent(org.domi.furnace.server.world.gameevent.GameEvent event) {
        var level = currentLevel;
        if (level != null) level.gameEvent(event, new Vec3(x(), y(), z()), org.domi.furnace.server.world.gameevent.GameEventContext.of(this));
    }

    private byte sentLivingFlags;
    private boolean usedOffhand;

    /** 사용 중 비트(1)·손 비트(2)·회전 공격 비트(4) — LivingEntity.DATA_LIVING_ENTITY_FLAGS(8). 손 비트는 바닐라처럼 사용이 끝나도 남는다. */
    public byte livingFlags() {
        if (usingHand >= 0) usedOffhand = usingHand == 1;
        if (nmsLivingFlags >= 0) return (byte) nmsLivingFlags;
        return (byte) ((usingHand >= 0 ? 1 : 0) | (usedOffhand ? 2 : 0) | (autoSpinAttackTicks > 0 ? 4 : 0));
    }

    /** {@link #livingFlags} 와 같은 값이되 손 비트를 기억하지 않는다 — 다른 스레드의 경쟁 읽기용(엔티티 모습). */
    public byte livingFlagsNow() {
        int using = usingHand;
        boolean off = using >= 0 ? using == 1 : usedOffhand;
        return (byte) ((using >= 0 ? 1 : 0) | (off ? 2 : 0) | (autoSpinAttackTicks > 0 ? 4 : 0));
    }

    // ------------------------------------------------------------------ 근접 공격 상태(Player.attackStrengthTicker·autoSpinAttack*) — region 스레드 전용

    /** Player.attackStrengthTicker: 틱마다 1, 휘두르기·주 손 아이템이 바뀌거나 이 플레이어가 원인인 피해가 들어가면 0(Paper). */
    public int attackStrengthTicker;

    /**
     * Paper LivingEntity.actuallyHurt: 이 플레이어가 원인인 피해가 victim 에 들어갈 때 PlayerAttackEntityCooldownResetEvent, 취소가 아니면 공격 쿨다운 초기화.
     * 쏜 화살처럼 맞은 쪽이 다른 region 이면 초기화는 이 플레이어의 주인 스레드에서.
     */
    public void resetAttackCooldownByDamage(org.domi.furnace.server.plugin.GameEvents events, Rider victim) {
        if (events.attackCooldownReset(this, victim, attackStrengthScale(0.0F))) runOnOwnerOrNow(() -> attackStrengthTicker = 0);
    }
    /** Player.lastItemInMainHand(주 손이 다른 아이템으로 바뀌었는지 보는 데). */
    ItemStack lastItemInMainHand = ItemStack.EMPTY;
    /** 급류 회전 공격: 남은 틱·피해·쓴 삼지창. */
    public int autoSpinAttackTicks;
    public float autoSpinAttackDmg;
    public ItemStack autoSpinAttackItem;
    /** 지난 틱 기준 물에 닿았는가(Entity.wasTouchingWater) — region 이 생존 틱에서 갱신. */
    public boolean wasTouchingWater;
    /** wasTouchingWater 를 실제로 잰 적이 있는가(첨벙 판정의 firstTick 대용). */
    public boolean waterStateKnown;
    /** 지난 생존 틱 기준 사다리·덩굴 위인가(onClimbable). */
    public boolean onClimbable;

    /** LivingEntity.isPushable(플레이어는 덮어쓰지 않는다): 살아 있고 관전자가 아니고 사다리 위가 아니다. 밀기·배·수레 충돌 후보. */
    public boolean isPushableByEntities() { return isAlive() && !isSpectator() && !onClimbable && collides; }

    /** 플러그인이 끈 밀림(CraftBukkit LivingEntity.collides — Bukkit setCollidable). 저장되지 않는다. */
    public volatile boolean collides = true;

    /** 밀림 예외 목록(CraftBukkit LivingEntity.collidableExemptions). 비어 있으면 null. 바꿀 때 새 목록으로 갈아 끼운다. 저장되지 않는다. */
    private volatile java.util.Set<java.util.UUID> collisionExemptions;

    public java.util.Set<java.util.UUID> collisionExemptions() {
        var s = collisionExemptions;
        return s == null ? java.util.Set.of() : s;
    }

    /** 목록에 넣거나 뺀다. 바뀌었으면 true. */
    public synchronized boolean setCollisionExempt(java.util.UUID other, boolean exempt) {
        var now = new java.util.HashSet<>(collisionExemptions());
        if (!(exempt ? now.add(other) : now.remove(other))) return false;
        collisionExemptions = now.isEmpty() ? null : java.util.Set.copyOf(now);
        return true;
    }

    /** 이 플레이어의 밀림 예외 목록에 other 가 있는가. */
    public boolean collisionExempt(Rider other) {
        var s = collisionExemptions;
        return s != null && s.contains(other.uuid());
    }

    /** getCurrentItemAttackStrengthDelay: 1 / 공격 속도 × 20. 공격 속도 = attack_speed 속성(기본 4 + 주 손 아이템, 성급함 +10%·피로 −10% × (증폭+1)). */
    public float attackStrengthDelay() {
        double speed = PlayerAttributes.value(this, org.domi.furnace.server.attribute.Attribute.ATTACK_SPEED);
        return (float) (1.0 / speed * 20.0);
    }

    /** getAttackStrengthScale(a): clamp((ticker + a) / delay, 0, 1). */
    public float attackStrengthScale(float a) { return Math.clamp(((float) attackStrengthTicker + a) / attackStrengthDelay(), 0.0F, 1.0F); }

    // ------------------------------------------------------------------ 팔 휘두르기(LivingEntity.swing / updateSwingTime)

    private boolean swinging;
    private int swingTime;
    private volatile int swingingArm;

    /** 바닐라 swingingArm(0 주 손, 1 보조 손) — 마지막으로 휘두른 손. */
    public int swingingArmIndex() { return swingingArm; }

    public boolean isSwinging() { return swinging; }

    /** 바닐라 swingTime. */
    public int swingTime() { return swingTime; }

    /** 바닐라 swinging·swingTime 필드 대입(값만). */
    public void swingState(boolean swinging, int swingTime) {
        this.swinging = swinging;
        this.swingTime = swingTime;
    }

    /** LivingEntity.getCurrentSwingDuration: 성급함·전달체 힘이면 6−(1+증폭), 채굴 피로면 6+(1+증폭)×2, 아니면 6. */
    public int currentSwingDuration() {
        var haste = vitals.getEffect(org.domi.furnace.server.effect.MobEffect.HASTE);
        var conduit = vitals.getEffect(org.domi.furnace.server.effect.MobEffect.CONDUIT_POWER);
        if (haste != null || conduit != null) {
            int amp = Math.max(haste == null ? 0 : haste.amplifier(), conduit == null ? 0 : conduit.amplifier());
            return 6 - (1 + amp);
        }
        var fatigue = vitals.getEffect(org.domi.furnace.server.effect.MobEffect.MINING_FATIGUE);
        return fatigue != null ? 6 + (1 + fatigue.amplifier()) * 2 : 6;
    }

    // ------------------------------------------------------------------ 몸통 각도·팔 휘두름 비율(LivingEntity.tick) — 플러그인이 읽는다

    private volatile float yBodyRot, yBodyRotO, attackAnim, oAttackAnim;

    public float yBodyRot() { return yBodyRot; }

    public float yBodyRotO() { return yBodyRotO; }

    public float attackAnim() { return attackAnim; }

    public float oAttackAnim() { return oAttackAnim; }

    public void setYBodyRot(float v) { yBodyRot = v; }

    public void setYBodyRotO(float v) { yBodyRotO = v; }

    public void setAttackAnim(float v) { attackAnim = v; }

    public void setOAttackAnim(float v) { oAttackAnim = v; }

    /**
     * 월드에 없는 가짜 플레이어의 틱 메서드 한 번. Paper 의 그 메서드가 하는 일 가운데 플레이어 자신의 카운터만 진행한다: tick = 스폰 무적·워든 추적,
     * doTick = 공격 쿨다운·아이템 재사용 대기·피격 틱·팔 휘두름·몸통 각도, baseTick = 피격 틱, aiStep = 팔 휘두름. 물리 이동·효과·피해는 월드가 있어야
     * 해서 하지 않는다.
     */
    public synchronized void startExtraBaseTick() {
        oAttackAnim = attackAnim;
    }

    public synchronized void tickDetached(String method) {
        switch (method) {
            case "tick" -> {
                if (vitals.tickClientLoadTimeout()) gameEvents().clientLoadedWorld(this, true);
                wardenSpawnTracker().tick();
            }
            case "doTick" -> {
                tickAttackStrength();
                tickCooldowns();
                tickDetachedHurt();
                tickSwing();
                tickBodyRotation(0.0, 0.0);
            }
            case "baseTick" -> {
                oAttackAnim = attackAnim;
                tickDetachedHurt();
            }
            case "aiStep" -> tickSwing();
            default -> throw new IllegalArgumentException("tickDetached: " + method);
        }
    }

    private void tickDetachedHurt() {
        int hurt = vitals.hurtTime();
        if (hurt > 0) vitals.hurtTime(hurt - 1);
    }

    /**
     * LivingEntity.tick 의 몸통 각도: 서버 travel 이 옮긴 방향(dx·dz)으로, 휘두르는 중이면 보는 방향으로 0.3 씩 돌고 머리와 50도 넘게 벌어지지 않는다
     * (tickHeadTurn). 서버 플레이어는 연결 틱 머리에 xo = x 라 dx·dz 는 그 틱의 서버 travel 몫이다. 매 틱, 몇 번의 실수 셈.
     */
    public void tickBodyRotation(double dx, double dz) {
        float yaw = yaw(), body = yBodyRot, target = body;
        yBodyRotO = body;
        if (dx * dx + dz * dz > 0.0025000002F) {
            float dir = (float) (Mth.atan2(dz, dx) * (double) (180.0F / (float) Math.PI)) - 90.0F;
            float diff = Math.abs(Mth.wrapDegrees(yaw) - dir);
            target = 95.0F < diff && diff < 265.0F ? dir - 180.0F : dir;
        }
        if (attackAnim > 0.0F) target = yaw;
        body += Mth.wrapDegrees(target - body) * 0.3F;
        float head = Mth.wrapDegrees(yaw - body);
        if (Math.abs(head) > 50.0F) body += head - Math.signum(head) * 50.0F;
        yBodyRot = body;
        while (body - yBodyRotO < -180.0F) yBodyRotO -= 360.0F;
        while (body - yBodyRotO >= 180.0F) yBodyRotO += 360.0F;
    }

    /**
     * LivingEntity.swing(hand, updateSelf): 휘두르는 중 절반을 넘겼거나 아니면 새로 휘두르고, 보는 플레이어에게 animate(주 손 0, 보조 손 3).
     * updateSelf 면 본인에게도(broadcastAndSend), 아니면 본인 제외(broadcast). 소유 region 스레드에서 부른다.
     */
    public void swing(int hand, boolean updateSelf) {
        if (!swinging || swingTime >= currentSwingDuration() / 2 || swingTime < 0) {
            swingTime = -1;
            swinging = true;
            swingingArm = hand;
            var pkt = new org.domi.furnace.server.net.protocol.play.Animate(entityId,
                    hand == 0 ? org.domi.furnace.server.net.protocol.play.Animate.SWING_MAIN_HAND : org.domi.furnace.server.net.protocol.play.Animate.SWING_OFF_HAND);
            if (updateSelf) send(pkt);
            vitals.broadcastToTrackers(pkt);
        }
    }

    /** LivingEntity.updateSwingTime(Player.aiStep): 휘두르는 중이면 한 틱 진행, 길이를 채우면 끝. */
    public void tickSwing() {
        oAttackAnim = attackAnim;
        if (swinging) {
            int duration = currentSwingDuration();
            swingTime++;
            if (swingTime >= duration) {
                swingTime = 0;
                swinging = false;
            }
            attackAnim = (float) swingTime / duration;
        } else {
            swingTime = 0;
            attackAnim = 0.0F;
        }
    }

    /** Player.tick 의 공격 쿨다운 부분: ticker++ 하고, 주 손이 다른 아이템이 되면 0 으로. */
    public void tickAttackStrength() {
        attackStrengthTicker++;
        ItemStack cur = inventory.get(inventory.heldWindowSlot());
        if (!lastItemInMainHand.equals(cur)) {   // ItemStack.matches(불변 레코드라 equals)
            if (!sameItem(lastItemInMainHand, cur)) attackStrengthTicker = 0;
            lastItemInMainHand = cur;
        }
    }

    private static boolean sameItem(ItemStack a, ItemStack b) { return a.isEmpty() ? b.isEmpty() : !b.isEmpty() && a.itemId() == b.itemId(); }

    /** startAutoSpinAttack(ticks, dmg, item): 회전 공격 비트를 켠다. */
    public void startAutoSpinAttack(int ticks, float dmg, ItemStack item) {
        autoSpinAttackTicks = ticks;
        removeEntitiesOnShoulder();   // startAutoSpinAttack: 어깨의 몹을 내려놓는다
        autoSpinAttackDmg = dmg;
        autoSpinAttackItem = item;
    }

    private byte sentSharedFlags;
    private int sentPose;
    private boolean sentSilent, sentNoGravity, sentCustomNameVisible;
    private int sentScore;

    // 플러그인 NMS 대입 가운데 바닐라가 다음 틱에 다시 계산해 덮는 칸: 다음 동기(syncEntityData)까지만 남는다.
    private volatile float nmsHeadYaw = Float.NaN, nmsHeadYawO = Float.NaN, nmsSpeed = Float.NaN;
    private volatile Boolean nmsFireFlag;
    private volatile int nmsPose = -1, nmsLivingFlags = -1;

    /** yHeadRot: 따로 넣은 값이 없으면 보는 각도. */
    public float headYaw() { float v = nmsHeadYaw; return Float.isNaN(v) ? yaw() : v; }

    public void setHeadYaw(float v) { nmsHeadYaw = v; }

    public float headYawO() { float v = nmsHeadYawO; return Float.isNaN(v) ? motion.oldYaw() : v; }

    public void setHeadYawO(float v) { nmsHeadYawO = v; }

    /** 플러그인이 넣은 speed(없으면 NaN). */
    public float nmsSpeed() { return nmsSpeed; }

    public void nmsSpeed(float v) { nmsSpeed = v; }

    public void nmsFireFlag(boolean v) { nmsFireFlag = v; }

    public void nmsPose(int v) { nmsPose = v; }

    public void nmsLivingFlags(int v) { nmsLivingFlags = v & 0xFF; }

    /** Entity.DATA_SHARED_FLAGS(0): 불(1)·웅크림(2)·질주(8)·수영(0x10)·투명(0x20)·발광(0x40)·겉날개 비행(0x80). */
    public byte sharedFlags() {
        Boolean fire = nmsFireFlag;
        return (byte) (((fire != null ? fire : isOnFire() || vitals.visualFire()) ? 1 : 0) | (sneaking ? 2 : 0) | (sprinting ? 8 : 0) | (swimming ? 0x10 : 0)
                | (isInvisible() ? 0x20 : 0) | (isCurrentlyGlowing() ? 0x40 : 0) | (fallFlying ? 0x80 : 0));
    }

    /** Player.updatePlayerPose: 겉날개 비행 FALL_FLYING(1), 잠 2, 수영 3, 회전 공격 SPIN_ATTACK(4), 웅크림 CROUCHING(5), 아니면 STANDING(0). 수영·기어가기·끼임 검사는 {@link PlayerPose}. */
    public int pose() {
        int n = nmsPose;
        if (n >= 0) return n;
        int o = poseOverride;
        return o >= 0 ? o : computedPose();
    }

    /** 서버가 계산한 자세(플러그인 고정과 무관). */
    public int computedPose() { return fallFlying ? 1 : sleepingPos != null ? 2 : isSwimPose() ? 3 : autoSpinAttackTicks > 0 ? 4 : isCrouchPose() ? 5 : 0; }

    /** 플러그인이 고정한 자세(Entity.setPose) — -1 이면 서버 계산값. 다른 플레이어가 보는 자세 데이터만 바뀌고 판정 상자는 그대로다. */
    private volatile int poseOverride = -1;

    public void poseOverride(int pose) { poseOverride = pose; }

    public int poseOverride() { return poseOverride; }

    // ------------------------------------------------------------------ 겉날개 비행(LivingEntity 공유 플래그 7·fallFlyTicks) — 쓰기는 region 스레드
    private volatile boolean fallFlying;
    /** LivingEntity.fallFlyTicks. */
    public int fallFlyTicks;
    /** LivingEntity.swimAmount(O): 헤엄 자세로 기우는 정도(서버 계산에는 안 쓰인다 — 플러그인이 읽는다). */
    public float swimAmount, swimAmountO;
    private boolean sharedFlagsForce;

    public void setJumping(boolean v) { inputJumping = v; }

    public boolean isFallFlying() { return fallFlying; }

    public void setFallFlying(boolean v) { fallFlying = v; }

    /** 값이 같아도 다음 동기에서 공유 플래그를 다시 보낸다(SynchedEntityData dirty). */
    public void forceSharedFlagsResend() { sharedFlagsForce = true; }

    /** 서버가 아는 deltaMovement: 비행 중이면 굴리는 값, 아니면 마지막 이동 패킷 변위. */
    public double[] serverMovement() { return fallFlying ? motion.velocity() : knownMovement(); }

    private org.domi.furnace.server.block.Pos sentSleepingPos;

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item sleepingPosItem(org.domi.furnace.server.block.Pos p) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(14, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_OPTIONAL_BLOCK_POS,
                p == null ? null : new int[] {p.x(), p.y(), p.z()});
    }

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item flagItem(int index, byte v) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(index, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_BYTE, v);
    }

    /** 몸에 박힌 화살 수(LivingEntity.DATA_ARROW_COUNT 12). 20 × (30 − 수) 틱마다 하나씩 빠진다. */
    private volatile int arrowCount, removeArrowTime;
    private int sentArrowCount;
    /** 몸에 박힌 벌침 수(LivingEntity.DATA_STINGER_COUNT 13). 화살과 같은 식으로 빠진다. */
    private volatile int stingerCount, removeStingerTime;
    private int sentStingerCount;
    /** 클라이언트가 아는 DATA_TICKS_FROZEN(얼음 화면·하트, 다른 사람에게는 떨림) — region 스레드 전용. */
    private int sentTicksFrozen;

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item ticksFrozenItem(int v) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(Entity.DATA_TICKS_FROZEN, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, v);
    }

    public int arrowCount() { return arrowCount; }

    public void setArrowCount(int n) { arrowCount = n; }

    /** Paper ServerPlayer.reset(죽은 뒤 리스폰만): 박힌 화살 수를 이벤트(reset)를 거쳐 0 으로. 벌침과 엔드에서 돌아올 때의 화살은 Paper 처럼 남는다. */
    public void resetArrowsOnRespawn() { runOnOwner(() -> changeArrowCount(0, true)); }

    /** Paper ServerPlayer.reset: 되살아날 때처럼 체력·허기·효과·불·전투 기록·경험치를 처음으로(소유 스레드). 자리·능력·속성 수정자는 그대로다. */
    public void resetForPlugin() {
        stopUsingItem();
        setRemainingFireTicks(0);
        vitals.resetState();
        changeArrowCount(0, true);
        vitals.removeAllEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.DEATH);
        clearHurtRecords();
        setDeltaMovement(0, 0, 0);
    }

    /** CraftBukkit setArrowCount(int, boolean): ArrowBodyCountChangeEvent 뒤에 바꾼다(소유 스레드). */
    public void changeArrowCount(int n, boolean reset) {
        Integer now = gameEvents().arrowCountChange(this, arrowCount, n, reset);
        if (now != null) arrowCount = now;
    }

    /** 아무 행동 없이 지난 틱 값(플러그인이 읽고 쓴다 — 서버 플레이어는 이 값을 따로 세지 않는다). */
    private volatile int noActionTime;

    public int noActionTime() { return noActionTime; }

    public void setNoActionTime(int ticks) { noActionTime = ticks; }

    public int removeArrowTime() { return removeArrowTime; }

    public void setRemoveArrowTime(int ticks) { removeArrowTime = ticks; }

    public int stingerCount() { return stingerCount; }

    public void setStingerCount(int n) { stingerCount = n; }

    public int removeStingerTime() { return removeStingerTime; }

    public void setRemoveStingerTime(int ticks) { removeStingerTime = ticks; }

    /** LivingEntity.tick 의 화살 제거(region 이 syncLivingFlags 앞에서 매 틱). */
    public void tickArrowCount() {
        if (arrowCount > 0) {
            if (removeArrowTime <= 0) removeArrowTime = 20 * (30 - arrowCount);
            if (--removeArrowTime <= 0) changeArrowCount(arrowCount - 1, false);
        }
        if (stingerCount > 0) {   // 바닐라 LivingEntity.tick: 벌침도 20 × (30 − 수) 틱마다 하나씩
            if (removeStingerTime <= 0) removeStingerTime = 20 * (30 - stingerCount);
            if (--removeStingerTime <= 0) stingerCount--;
        }
    }

    /** LivingEntity.DATA_EFFECT_PARTICLES(10)·DATA_EFFECT_AMBIENCE_ID(11) — 마지막으로 보낸 값. */
    private java.util.List<org.domi.furnace.server.net.protocol.play.ParticleOptions> sentEffectParticles = java.util.List.of();
    private boolean sentEffectAmbient;

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item effectParticlesItem(java.util.List<org.domi.furnace.server.net.protocol.play.ParticleOptions> l) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_EFFECT_PARTICLES, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_PARTICLES, l);
    }

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item effectAmbientItem(boolean v) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_EFFECT_AMBIENT, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_BOOLEAN, v);
    }

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item poseItem(int pose) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(6, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_POSE, pose);
    }

    /** Avatar.DATA_PLAYER_MODE_CUSTOMISATION(byte, 기본 0)·DATA_PLAYER_MAIN_HAND(byte, 기본 1=오른손). */
    public static final int DATA_PLAYER_MODE_CUSTOMISATION = EntityDataIds.Avatar_DATA_PLAYER_MODE_CUSTOMISATION, DATA_PLAYER_MAIN_HAND = EntityDataIds.Avatar_DATA_PLAYER_MAIN_HAND;

    /** Player.DATA_SHOULDER_PARROT_LEFT·RIGHT(있으면 앵무새 변종 번호, 기본 없음). */
    public static final int DATA_SHOULDER_LEFT = EntityDataIds.Player_DATA_SHOULDER_PARROT_LEFT, DATA_SHOULDER_RIGHT = EntityDataIds.Player_DATA_SHOULDER_PARROT_RIGHT;

    /** 어깨에 앉은 몹의 NBT(비면 빈 compound). 다른 region 의 앵무새도 앉히므로 shoulderLock 으로 지킨다. */
    private final Object shoulderLock = new Object();
    private org.domi.furnace.server.net.io.nbt.NbtCompound shoulderLeft = new org.domi.furnace.server.net.io.nbt.NbtCompound(),
            shoulderRight = new org.domi.furnace.server.net.io.nbt.NbtCompound();
    /** timeEntitySatOnShoulder: 어깨에 앉힌 게임 시각. */
    private long timeEntitySatOnShoulder;
    /** 클라이언트에 보이는 어깨 앵무새의 변종(없으면 null). 어깨 NBT 를 바꿀 때마다 다시 정해진다. */
    private volatile Integer shoulderParrotLeft, shoulderParrotRight;
    private Integer sentShoulderLeft, sentShoulderRight;

    Object shoulderLock() { return shoulderLock; }

    public org.domi.furnace.server.net.io.nbt.NbtCompound shoulderLeft() { synchronized (shoulderLock) { return shoulderLeft; } }

    public org.domi.furnace.server.net.io.nbt.NbtCompound shoulderRight() { synchronized (shoulderLock) { return shoulderRight; } }

    void setShoulderLeft(org.domi.furnace.server.net.io.nbt.NbtCompound t) { synchronized (shoulderLock) { shoulderLeft = t; shoulderParrotLeft = PlayerShoulders.parrotVariant(t); } }

    void setShoulderRight(org.domi.furnace.server.net.io.nbt.NbtCompound t) { synchronized (shoulderLock) { shoulderRight = t; shoulderParrotRight = PlayerShoulders.parrotVariant(t); } }

    public long timeEntitySatOnShoulder() { synchronized (shoulderLock) { return timeEntitySatOnShoulder; } }

    public void timeEntitySatOnShoulder(long t) { synchronized (shoulderLock) { timeEntitySatOnShoulder = t; } }

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item shoulderItem(int index, Integer variant) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(index, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_OPTIONAL_INT, variant);
    }

    /** ShoulderEntityLeft/Right 저장(비어 있지 않을 때만). */
    public void saveShoulders(org.domi.furnace.server.net.io.nbt.NbtCompound out) { PlayerShoulders.save(this, out); }

    public void loadShoulders(org.domi.furnace.server.net.io.nbt.NbtCompound in) { PlayerShoulders.load(this, in); }

    /** 앵무새를 어깨에 앉힌다(Player.setEntityOnShoulder). 앉혔으면 true. */
    public boolean setEntityOnShoulder(org.domi.furnace.server.net.io.nbt.NbtCompound tag) { return PlayerShoulders.setEntityOnShoulder(this, tag); }

    /** 어깨의 몹을 내려놓는다(Player.removeEntitiesOnShoulder). */
    public void removeEntitiesOnShoulder() { PlayerShoulders.removeEntitiesOnShoulder(this); }

    /** 클라 설정(ClientInformation)의 보이는 스킨 부위·주 손 — 연결 스레드가 쓰고 region 스레드가 syncLivingFlags 에서 보낸다. */
    private volatile byte skinParts, mainArm = 1;
    private byte sentSkinParts, sentMainArm = 1;

    /** 주 손: 0 왼손, 1 오른손. */
    public int mainArm() { return mainArm; }

    /** ServerPlayer.updateOptions: 스킨 부위 비트와 주 손(0 왼손, 1 오른손). */
    public void setMainArm(int arm) { mainArm = (byte) (arm == 0 ? 0 : 1); }
    public byte skinParts() { return skinParts; }
    /** 바닐라 isModelPartShown(PlayerModelPart.HAT). */
    public boolean showsHat() { return (skinParts & 0x40) != 0; }
    public void setSkinParts(int parts) { skinParts = (byte) parts; }
    /** 플러그인의 entityData 어깨 칸 쓰기(Paper 처럼 값만 바꾼다 — 비우면 어깨의 앵무새는 되돌아오지 않는다). */
    public Integer shoulderParrot(boolean left) { return left ? shoulderParrotLeft : shoulderParrotRight; }

    /** 보이는 변종만 바꾼다(어깨 NBT 는 그대로 — 바닐라도 데이터 칸과 NBT 가 따로다). */
    public void nmsShoulderParrot(boolean left, Integer variant) { synchronized (shoulderLock) { if (left) shoulderParrotLeft = variant; else shoulderParrotRight = variant; } }

    public void clientOptions(int skinParts, int mainArm) {
        this.skinParts = (byte) skinParts;
        this.mainArm = (byte) (mainArm == 0 ? 0 : 1);
    }

    /** 바뀐 엔티티 데이터(공유 플래그 0·자세 6·사용 중 플래그 8·효과 입자 10·11 등)를 본인과 보는 사람에게(ServerEntity.sendDirtyEntityData). */
    public void syncLivingFlags() {
        if (entityDataWatched) entityDataSnap = allEntityData();   // 호환 칸 보기가 있으면 틱마다 최근 사본(아래 watchedEntityData)
        boolean reset = resendEntityData;
        if (reset) {   // 리스폰: 클라가 기본값 엔티티를 새로 만들었다 — 기본값과 다른 것을 다시 보낸다
            resendEntityData = false;
            sentSharedFlags = 0; sentPose = 0; sentLivingFlags = 0; sentSleepingPos = null; sentSkinParts = 0; sentMainArm = 1; sentShoulderLeft = null; sentShoulderRight = null;
            sentEffectParticles = java.util.List.of(); sentEffectAmbient = false;
            sentArrowCount = 0; sentStingerCount = 0;
            sentTicksFrozen = 0;
            sentSilent = sentNoGravity = sentCustomNameVisible = false; sentScore = 0;
        }
        byte shared = sharedFlags(), f = livingFlags();
        int pose = pose();
        // 다음 틱 값은 다시 계산한 것
        nmsHeadYaw = nmsHeadYawO = nmsSpeed = Float.NaN;
        nmsFireFlag = null;
        nmsPose = nmsLivingFlags = -1;
        boolean silent = vitals.silent(), noGravity = vitals.noGravity(), nameVisible = vitals.customNameVisible();
        int score = vitals.score();
        var items = new java.util.ArrayList<org.domi.furnace.server.net.protocol.play.SetEntityData.Item>(3);
        if (shared != sentSharedFlags || sharedFlagsForce) items.add(flagItem(0, shared));
        sharedFlagsForce = false;
        if (nameVisible != sentCustomNameVisible) items.add(booleanItem(3, nameVisible));
        if (silent != sentSilent) items.add(booleanItem(4, silent));
        if (noGravity != sentNoGravity) items.add(booleanItem(5, noGravity));
        if (score != sentScore) items.add(scoreItem(score));
        if (pose != sentPose) items.add(poseItem(pose));
        int frozen = vitals.ticksFrozen();
        if (frozen != sentTicksFrozen) items.add(ticksFrozenItem(frozen));
        if (f != sentLivingFlags) items.add(flagItem(8, f));
        var ep = vitals.effectParticles();   // 효과 입자: 클라이언트가 이 목록을 보고 몸 주위에 뿌린다
        Boolean ambNow = vitals.effectsAmbient();
        boolean amb = ambNow == null ? sentEffectAmbient : ambNow;
        if (!ep.equals(sentEffectParticles)) items.add(effectParticlesItem(ep));
        if (amb != sentEffectAmbient) items.add(effectAmbientItem(amb));
        int arrows = arrowCount;
        if (arrows != sentArrowCount) items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_ARROW_COUNT, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, arrows));
        int stingers = stingerCount;
        if (stingers != sentStingerCount) items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_STINGER_COUNT, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, stingers));
        var sp = sleepingPos;
        if (!java.util.Objects.equals(sp, sentSleepingPos)) items.add(sleepingPosItem(sp));
        byte skin = skinParts, arm = mainArm;
        if (arm != sentMainArm) items.add(flagItem(DATA_PLAYER_MAIN_HAND, arm));
        if (skin != sentSkinParts) items.add(flagItem(DATA_PLAYER_MODE_CUSTOMISATION, skin));
        Integer sl = shoulderParrotLeft, sr = shoulderParrotRight;
        if (!java.util.Objects.equals(sl, sentShoulderLeft)) items.add(shoulderItem(DATA_SHOULDER_LEFT, sl));
        if (!java.util.Objects.equals(sr, sentShoulderRight)) items.add(shoulderItem(DATA_SHOULDER_RIGHT, sr));
        if (items.isEmpty()) {
            if (reset) pairingDataSnap = null;   // 전부 기본값
            return;
        }
        sentSharedFlags = shared;
        sentCustomNameVisible = nameVisible;
        sentSilent = silent;
        sentNoGravity = noGravity;
        sentScore = score;
        sentPose = pose;
        sentLivingFlags = f;
        sentEffectParticles = ep;
        sentEffectAmbient = amb;
        sentArrowCount = arrows;
        sentStingerCount = stingers;
        sentTicksFrozen = frozen;
        sentSleepingPos = sp;
        sentSkinParts = skin;
        sentMainArm = arm;
        sentShoulderLeft = sl;
        sentShoulderRight = sr;
        pairingDataSnap = buildPairingData();
        var pkt = new org.domi.furnace.server.net.protocol.play.SetEntityData(entityId, items);
        send(pkt);
        vitals.broadcastToTrackers(pkt);
    }

    // ------------------------------------------------------------------ 장비 동기(LivingEntity.detectEquipmentUpdates) — region 스레드 전용

    private final ItemStack[] lastEquipment = new ItemStack[EquipmentSlot.values().length];
    { java.util.Arrays.fill(lastEquipment, ItemStack.EMPTY); }

    /** 그 장비 칸의 아이템: 주 손 = 든 핫바 칸, 보조 손 = 45, 방어구 = 5(머리)..8(발). 몸·안장 칸은 늘 비어 있다. */
    public ItemStack equipment(EquipmentSlot slot) {
        PlayerInventory inv = inventory;
        return switch (slot) {
            case MAINHAND -> inv.get(inv.heldWindowSlot());
            case OFFHAND -> inv.get(45);
            case HEAD -> inv.get(5);
            case CHEST -> inv.get(6);
            case LEGS -> inv.get(7);
            case FEET -> inv.get(8);
            case BODY, SADDLE -> ItemStack.EMPTY;
        };
    }

    /** collectEquipmentChanges: 지난번과 다른(ItemStack.matches 아님) 칸들. 없으면 null. lasts 에는 같은 순서로 옛 아이템을 담는다. */
    java.util.List<org.domi.furnace.server.net.protocol.play.SetEquipment.Entry> equipmentChanges(java.util.List<ItemStack> lasts) {
        java.util.List<org.domi.furnace.server.net.protocol.play.SetEquipment.Entry> out = null;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack cur = equipment(slot), last = lastEquipment[slot.ordinal()];
            if (cur.equals(last) || cur.isEmpty() && last.isEmpty()) continue;
            if (out == null) out = new java.util.ArrayList<>();
            out.add(new org.domi.furnace.server.net.protocol.play.SetEquipment.Entry(slot, cur));
            lasts.add(last);
            lastEquipment[slot.ordinal()] = cur;
            int armor = slot == EquipmentSlot.HEAD ? 0 : slot == EquipmentSlot.CHEST ? 1 : slot == EquipmentSlot.LEGS ? 2 : slot == EquipmentSlot.FEET ? 3 : -1;
            if (armor >= 0) gameEvents().playerArmorChange(this, armor, last, cur);   // Paper PlayerArmorChangeEvent(collectEquipmentChanges 안, 방어구 칸만)
        }
        if (out != null && gameEvents().wantsEquipmentChanged()) {
            var slots = new java.util.ArrayList<EquipmentSlot>(out.size());
            var news = new java.util.ArrayList<ItemStack>(out.size());
            for (var e : out) {
                slots.add(e.slot());
                news.add(e.stack());
            }
            gameEvents().equipmentChanged(this, slots, java.util.List.copyOf(lasts.subList(lasts.size() - out.size(), lasts.size())), news);
        }
        return out;
    }

    /** 바뀐 장비를 보는 사람에게(본인 제외 — 바닐라 ChunkMap.broadcast). */
    public void syncEquipment() {
        var lasts = new java.util.ArrayList<ItemStack>(2);
        var changes = equipmentChanges(lasts);
        if (changes != null) {
            pairingEquipmentSnap = buildPairingEquipment();
            if (LivingEntity.takeHandSwap(changes, lasts)) vitals.broadcastToTrackers(new org.domi.furnace.server.net.protocol.play.EntityEvent(entityId, LivingEntity.HAND_SWAP_EVENT));
            if (!changes.isEmpty()) vitals.broadcastToTrackers(new org.domi.furnace.server.net.protocol.play.SetEquipment(entityId, changes));
        }
        syncAttributes();
    }

    // 바닐라 detectEquipmentUpdates 의 속성 수정자 갈아 끼우기(+ 효과 추가/제거·달리기 설정) + ServerEntity.sendChanges 의 update_attributes(본인 포함).
    // 입장(리스폰) 첫 동기엔 syncable 전부, 이후엔 바뀐 속성만 보낸다. 수정자 목록은 PlayerAttributes.modifiers 한 곳에서 나온다.
    private final ItemStack[] attributeEquipment = new ItemStack[EquipmentSlot.values().length];
    { java.util.Arrays.fill(attributeEquipment, ItemStack.EMPTY); }
    private volatile boolean armorAttributesSent;
    private boolean attributeInputsKnown;
    private java.util.List<Object> lastEffectSignature = java.util.List.of();
    private boolean lastSprintForAttributes;
    /** 이 동기가 단 수정자 id(속성별) — /attribute 로 사람이 단 수정자는 건드리지 않으려고 따로 기억한다. */
    private final java.util.Map<org.domi.furnace.server.attribute.Attribute, java.util.Set<String>> managedModifiers = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile org.domi.furnace.server.net.protocol.play.UpdateAttributes pairingAttributesSnap;
    private int lastLocationVersion = -1;
    private org.domi.furnace.server.attribute.AttributeModifier lastFrostModifier;

    private volatile java.util.Map<org.domi.furnace.server.attribute.Attribute, org.domi.furnace.server.attribute.AttributeMap.View> attributeView;

    /**
     * 플러그인 API 가 아무 스레드에서 읽는 속성 스냅샷(최근 값 — region 이 매 틱 동기 끝에 다시 떠 둔다, 불변). 아직 한 번도 동기 전이면
     * 캐시를 건드리지 않는 사본을 한 번 뜬다(첫 동기가 곧 덮는다).
     */
    public java.util.Map<org.domi.furnace.server.attribute.Attribute, org.domi.furnace.server.attribute.AttributeMap.View> attributeView() {
        var v = attributeView;
        if (v == null) {
            synchronized (this) {
                v = attributeView;
                if (v == null) attributeView = v = attributes().snapshotDetached();   // 소유 스레드 밖 — 캐시를 건드리지 않는 사본
            }
        }
        return v;
    }

    /**
     * 리스폰(바닐라 ServerPlayer.restoreFrom 이 assignBaseValues 만 한다): 기본값은 두고 /attribute·플러그인이 단 수정자를 뗀다.
     * 장비·효과·달리기·위치 효과 수정자(managedModifiers)는 동기가 맞춘다. 소유 스레드 전용.
     */
    public void clearUserModifiersForRespawn() {
        var map = attributes();
        for (var inst : map.all()) {
            var managed = managedModifiers.get(inst.attribute());
            for (String id : java.util.List.copyOf(inst.modifiers().keySet())) {
                if (managed == null || !managed.contains(id)) inst.removeModifier(id);
            }
        }
    }

    /**
     * 엔드를 깨고 돌아올 때(바닐라 restoreFrom 의 keepAll): 기본값과 저장하는 수정자만 옮긴다 — 밖에서 단 임시 수정자는 사라진다. 체력은 장비를 옮기기
     * 전의 최대 체력으로 자르고, 새로 만들어진 몸이라 흡수 체력·언 정도·불은 처음 값에서 시작한다. 소유 스레드 전용.
     */
    public void restoreAfterWinning() {
        var map = attributes();
        var effects = vitals.activeEffects();
        for (var inst : map.all()) {
            var managed = managedModifiers.get(inst.attribute());
            for (String id : java.util.List.copyOf(inst.modifiers().keySet())) {
                if (inst.isTransient(id) && (managed == null || !managed.contains(id))) inst.removeModifier(id);
            }
        }
        var attr = org.domi.furnace.server.attribute.Attribute.MAX_HEALTH;
        var hp = map.get(attr);
        var bare = new org.domi.furnace.server.attribute.AttributeInstance(attr, () -> {});
        bare.setBaseValue(hp.baseValue());
        for (var m : userModifiers(attr)) bare.addOrReplaceModifier(m);
        for (var m : PlayerAttributes.effectModifiers(attr, effects).values()) bare.addOrReplaceModifier(m);
        float max = (float) bare.value();
        if (vitals.health() > max) vitals.setHealthValue(max);
        var absorption = vitals.getEffect(org.domi.furnace.server.effect.MobEffect.ABSORPTION);
        vitals.setAbsorption(absorption == null ? 0.0F : 4.0F * (1 + absorption.amplifier()));
        vitals.setTicksFrozen(0);
        setRemainingFireTicks(-FIRE_IMMUNE_TICKS);
    }

    /** 위치에 따라 붙는 수정자: 영혼 가속·서리 걸음(locationEffects) + 가루눈 얼음(이동 속도, PlayerVitals 의 tryAddFrost). */
    public java.util.Collection<org.domi.furnace.server.attribute.AttributeModifier> locatedModifiers(org.domi.furnace.server.attribute.Attribute attr) {
        var loc = locationEffects.modifiers(attr);
        var frost = attr == org.domi.furnace.server.attribute.Attribute.MOVEMENT_SPEED ? vitals.frostModifier() : null;
        if (frost == null) return loc;
        var out = new java.util.ArrayList<>(loc);
        out.add(frost);
        return out;
    }
    /** 위치 변화 인챈트(영혼 가속·서리 걸음)의 상태 — region 스레드 전용. */
    public final PlayerLocationEffects.State locationEffects = new PlayerLocationEffects.State();

    /** 리스폰·차원 이동으로 클라이언트가 새 플레이어를 만들었다 — 다음 동기에 속성을 전부 다시 보낸다. */
    public void markArmorAttributesResend() { armorAttributesSent = false; }

    /** 다른 region 스레드가 페어링 때 읽는 syncable 속성 스냅샷(불변 사본). 아직 동기 전이면 null. */
    public org.domi.furnace.server.net.protocol.play.UpdateAttributes pairingAttributes() { return pairingAttributesSnap; }

    /**
     * region 스레드 전용. 장비·효과·달리기가 바뀌었으면 맵의 수정자를 맞추고, 최대 체력·산소 보너스를 PlayerVitals 로 넘기고,
     * 바뀐 속성(처음이면 syncable 전부)을 본인과 보는 사람에게 보낸다.
     */
    public void syncAttributes() {
        var map = attributes();
        // 바닐라가 매 틱 getAttribute 로 만드는 것: removeFrost(이동 속도), ServerPlayer.updatePlayerAttributes(상호작용 거리 둘)
        map.get(org.domi.furnace.server.attribute.Attribute.MOVEMENT_SPEED).materialize();
        map.get(org.domi.furnace.server.attribute.Attribute.BLOCK_INTERACTION_RANGE).materialize();
        map.get(org.domi.furnace.server.attribute.Attribute.ENTITY_INTERACTION_RANGE).materialize();
        // 바닐라·Paper ServerPlayer.updatePlayerAttributes: 크리에이티브면 손이 닿는 거리가 늘어난다(저장하지 않는 수정자)
        boolean creative = gameMode() == org.domi.furnace.server.world.GameMode.CREATIVE;
        creativeModifier(map.get(org.domi.furnace.server.attribute.Attribute.BLOCK_INTERACTION_RANGE), CREATIVE_BLOCK_REACH, creative);
        creativeModifier(map.get(org.domi.furnace.server.attribute.Attribute.ENTITY_INTERACTION_RANGE), CREATIVE_ENTITY_REACH, creative);
        // 1.21.8: 웅크린 플레이어는 위치 표시 막대에 보내지 않는다(전송 거리 ×0)
        creativeModifier(map.get(org.domi.furnace.server.attribute.Attribute.WAYPOINT_TRANSMIT_RANGE), CROUCH_HIDES_WAYPOINT, computedPose() == 5);
        boolean changed = !attributeInputsKnown;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack cur = equipment(slot), last = attributeEquipment[slot.ordinal()];
            if (cur.equals(last) || cur.isEmpty() && last.isEmpty()) continue;
            attributeEquipment[slot.ordinal()] = cur;
            changed = true;
        }
        java.util.List<org.domi.furnace.server.effect.MobEffectInstance> effects = vitals.activeEffects();
        java.util.List<Object> sig = new java.util.ArrayList<>(effects.size() * 2);
        for (var e : effects) { sig.add(e.effect()); sig.add(e.amplifier()); }
        boolean sprint = sprinting;
        var frost = vitals.frostModifier();
        if (!sig.equals(lastEffectSignature) || sprint != lastSprintForAttributes || locationEffects.version() != lastLocationVersion
                || !java.util.Objects.equals(frost, lastFrostModifier)) changed = true;
        if (changed) {
            lastEffectSignature = sig;
            lastSprintForAttributes = sprint;
            lastLocationVersion = locationEffects.version();
            lastFrostModifier = frost;
            attributeInputsKnown = true;
            reconcileModifiers(map, effects, sprint);
        }
        scale = (float) map.get(org.domi.furnace.server.attribute.Attribute.SCALE).value();
        pushVitalsInputs(map, effects);
        refreshAttributesSave(map, effects);
        attributeView = map.snapshot();   // 버전이 같으면 이전 것 그대로
        boolean first = !armorAttributesSent;
        java.util.List<org.domi.furnace.server.attribute.AttributeInstance> out = first ? map.syncable() : map.takeDirty();
        if (first) map.takeDirty();
        map.takeToUpdate();   // 최대 체력·흡수 상한은 vitals 가 스스로 자른다 — 바닐라처럼 목록만 비운다
        if (out.isEmpty()) return;
        armorAttributesSent = true;
        var pkt = org.domi.furnace.server.net.protocol.play.UpdateAttributes.snapshot(entityId, out);
        pairingAttributesSnap = first ? pkt : org.domi.furnace.server.net.protocol.play.UpdateAttributes.snapshot(entityId, map.syncable());
        send(pkt);
        vitals.broadcastToTrackers(pkt);
        if (clientBreakSpeed != 1.0) {   // 진짜 값이 방금 나갔다 — 캐는 중인 사용자 블록 배율을 다시 씌운다
            for (var i : out) if (i.attribute() == org.domi.furnace.server.attribute.Attribute.BLOCK_BREAK_SPEED) { sendClientBreakSpeed(); break; }
        }
    }

    private static final org.domi.furnace.server.attribute.AttributeModifier CREATIVE_BLOCK_REACH = new org.domi.furnace.server.attribute.AttributeModifier(
            "minecraft:creative_mode_block_range", 0.5, org.domi.furnace.server.attribute.AttributeModifier.ADD_VALUE);
    private static final org.domi.furnace.server.attribute.AttributeModifier CREATIVE_ENTITY_REACH = new org.domi.furnace.server.attribute.AttributeModifier(
            "minecraft:creative_mode_entity_range", 2.0, org.domi.furnace.server.attribute.AttributeModifier.ADD_VALUE);

    private static final org.domi.furnace.server.attribute.AttributeModifier CROUCH_HIDES_WAYPOINT = new org.domi.furnace.server.attribute.AttributeModifier(
            "minecraft:waypoint_transmit_range_crouch", -1.0, org.domi.furnace.server.attribute.AttributeModifier.ADD_MULTIPLIED_TOTAL);

    /** 마지막으로 상태를 알린 위치 표시 관리자(월드마다). null 이면 아직(접속·리스폰·차원 이동). */
    public org.domi.furnace.server.world.waypoint.Waypoints waypoints;
    /** 위치 표시 막대가 이 플레이어에게 보내는 통로(같은 객체여야 새 접속으로 보지 않는다). */
    public final org.domi.furnace.server.world.waypoint.Waypoints.Sender waypointSender = this::send;
    private volatile org.domi.furnace.server.world.waypoint.WaypointIcon waypointIcon = org.domi.furnace.server.world.waypoint.WaypointIcon.DEFAULT;

    public org.domi.furnace.server.world.waypoint.WaypointIcon waypointIcon() { return waypointIcon; }

    @Override
    public void waypointIcon(org.domi.furnace.server.world.waypoint.WaypointIcon icon) { this.waypointIcon = icon; }

    private static void creativeModifier(org.domi.furnace.server.attribute.AttributeInstance inst,
            org.domi.furnace.server.attribute.AttributeModifier modifier, boolean creative) {
        if (creative) inst.addOrReplaceTransientModifier(modifier);
        else inst.removeModifier(modifier.id());
    }

    /** 바닐라 Player.blockInteractionRange. */
    public double blockInteractionRange() { return attributes().value(org.domi.furnace.server.attribute.Attribute.BLOCK_INTERACTION_RANGE); }

    /** 바닐라 Player.entityInteractionRange. */
    public double entityInteractionRange() { return attributes().value(org.domi.furnace.server.attribute.Attribute.ENTITY_INTERACTION_RANGE); }

    /** 바닐라 Player.canInteractWithEntity(box, buffer): 눈에서 상자까지 거리² < (엔티티 상호작용 거리 + buffer)². */
    public boolean canInteractWithEntity(AABB box, double buffer) {
        double ex = x(), ey = eyeY(), ez = z();
        double dx = Math.max(Math.max(box.minX() - ex, ex - box.maxX()), 0.0);
        double dy = Math.max(Math.max(box.minY() - ey, ey - box.maxY()), 0.0);
        double dz = Math.max(Math.max(box.minZ() - ez, ez - box.maxZ()), 0.0);
        double r = entityInteractionRange() + buffer;
        return dx * dx + dy * dy + dz * dz < r * r;
    }

    /** 바닐라 Player.canInteractWithBlock(pos, buffer): 눈에서 블록 칸까지 거리² < (블록 상호작용 거리 + buffer)². */
    public boolean canInteractWithBlock(int x, int y, int z, double buffer) {
        double ex = x(), ey = eyeY(), ez = z();
        double dx = Math.max(Math.max(x - ex, ex - (x + 1)), 0.0);
        double dy = Math.max(Math.max(y - ey, ey - (y + 1)), 0.0);
        double dz = Math.max(Math.max(z - ez, ez - (z + 1)), 0.0);
        double r = blockInteractionRange() + buffer;
        return dx * dx + dy * dy + dz * dz < r * r;
    }

    /** 본인 클라이언트에만 보인 block_break_speed 배율(1 = 진짜 값). 서버 속성은 바꾸지 않는다. region 스레드 전용. */
    private double clientBreakSpeed = 1.0;
    /** 클라이언트에만 붙이는 수정자 id(서버 속성 맵에는 없다). */
    static final String CLIENT_BREAK_SPEED_MODIFIER = "furnace:custom_block_break_speed";

    /**
     * 캐는 칸이 다른 모양으로 보이는 사용자 블록일 때: 클라이언트가 그 모양으로 예측하는 캐기 진행이 서버 진행과 같도록 block_break_speed 를
     * 그 플레이어에게만 factor 배로 보인다(진짜 기본값·수정자 + 곱하기 수정자 하나). 1 이면 진짜 값으로 되돌린다. region 스레드 전용.
     */
    public void clientBreakSpeed(double factor) {
        if (!(factor >= 0.0) || Double.isInfinite(factor)) factor = 1.0;
        if (factor == clientBreakSpeed) return;
        clientBreakSpeed = factor;
        sendClientBreakSpeed();
    }

    private void sendClientBreakSpeed() {
        var real = attributes().get(org.domi.furnace.server.attribute.Attribute.BLOCK_BREAK_SPEED);
        if (real == null) return;
        var shown = new org.domi.furnace.server.attribute.AttributeInstance(real.attribute(), () -> {});
        shown.setBaseValue(real.baseValue());
        for (var m : real.modifiers().values()) shown.addOrReplaceModifier(m);
        if (clientBreakSpeed != 1.0) {
            shown.addOrReplaceModifier(new org.domi.furnace.server.attribute.AttributeModifier(CLIENT_BREAK_SPEED_MODIFIER, clientBreakSpeed - 1.0,
                    org.domi.furnace.server.attribute.AttributeModifier.ADD_MULTIPLIED_TOTAL));
        }
        send(new org.domi.furnace.server.net.protocol.play.UpdateAttributes(entityId, java.util.List.of(shown)));
    }

    /** 시험용: 지금 클라이언트에 보인 캐기 배율. */
    public double clientBreakSpeed() { return clientBreakSpeed; }

    /**
     * /attribute 가 맵에 직접 단 기본값과 수정자(장비·효과·달리기·위치 효과 수정자는 제외). PlayerAttributes.value 가 이것을 합쳐 쓴다.
     * 소유 region 스레드 전용(managedModifiers 가 그 스레드 것이다).
     */
    public double attributeBase(org.domi.furnace.server.attribute.Attribute attr) {
        var inst = attributes().get(attr);
        return inst == null ? PlayerAttributes.base(attr) : inst.baseValue();
    }

    public java.util.List<org.domi.furnace.server.attribute.AttributeModifier> userModifiers(org.domi.furnace.server.attribute.Attribute attr) {
        var inst = attributes().get(attr);
        if (inst == null) return java.util.List.of();
        var managed = managedModifiers.get(attr);
        java.util.List<org.domi.furnace.server.attribute.AttributeModifier> out = new java.util.ArrayList<>();
        for (var m : inst.modifiers().values()) if (managed == null || !managed.contains(m.id())) out.add(m);
        return out;
    }

    /** 속성마다 원하는 수정자(PlayerAttributes.modifiers)와 맵을 맞춘다. 같은 수정자는 그대로 둬 바뀜 표시가 서지 않는다. */
    private void reconcileModifiers(org.domi.furnace.server.attribute.AttributeMap map, java.util.List<org.domi.furnace.server.effect.MobEffectInstance> effects, boolean sprint) {
        for (var inst : map.all()) {
            var attr = inst.attribute();
            var want = PlayerAttributes.modifiers(attr, attributeEquipment, effects, sprint, locatedModifiers(attr));
            var had = managedModifiers.get(attr);
            if (had != null) for (String id : had) if (!want.containsKey(id)) inst.removeModifier(id);
            for (var m : want.values()) if (!m.equals(inst.getModifier(m.id()))) inst.addOrReplaceModifier(m);
            if (want.isEmpty()) managedModifiers.remove(attr);
            else managedModifiers.put(attr, java.util.Set.copyOf(want.keySet()));
        }
    }

    // 속성 저장(바닐라 LivingEntity "attributes"): 만들어진 속성의 기본값 + permanent 수정자(/attribute·상태 효과). 장비·달리기·위치 효과 수정자
    // (managedModifiers 중 효과 밖)는 바닐라 transient 라 빼고 저장한다. 저장은 연결 스레드에서 하므로 소유 스레드가 바뀔 때마다 불변 스냅샷을 떠 둔다.
    private int attributesSaveVersion = -1;
    private volatile org.domi.furnace.server.net.io.nbt.NbtList attributesSave;

    private void refreshAttributesSave(org.domi.furnace.server.attribute.AttributeMap map,
            java.util.List<org.domi.furnace.server.effect.MobEffectInstance> effects) {
        if (map.version() == attributesSaveVersion && attributesSave != null) return;
        attributesSaveVersion = map.version();
        attributesSave = map.save((a, id) -> {
            var managed = managedModifiers.get(a);
            return managed != null && managed.contains(id) && !PlayerAttributes.effectModifiers(a, effects).containsKey(id);
        });
    }

    /** 저장용 "attributes" 를 붙인다(아무 스레드). 아직 한 번도 동기 전이면 붙이지 않아 파일의 기존 값이 남는다. */
    public void saveAttributes(org.domi.furnace.server.net.io.nbt.NbtCompound out) {
        var l = attributesSave;
        if (l != null) out.putList("attributes", l);
    }

    /**
     * 접속 때(region 에 넣기 전) 저장된 속성을 읽는다. 바닐라 readAdditionalSaveData 처럼 체력보다 먼저 — 최대 체력을 PlayerVitals 에
     * 넘겨 두어야 늘린 최대 체력 위의 체력이 20 으로 잘리지 않는다.
     */
    public void loadAttributes(org.domi.furnace.server.net.io.nbt.NbtCompound in) {
        if (!(in.tags().get("attributes") instanceof org.domi.furnace.server.net.io.nbt.NbtList l)) return;
        var map = attributes();
        map.load(l);
        attributesSave = l;
        attributesSaveVersion = map.version();
        var hp = map.get(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH);
        vitals.attributeInputs(hp.baseValue(), java.util.List.copyOf(hp.modifiers().values()),
                map.value(org.domi.furnace.server.attribute.Attribute.OXYGEN_BONUS));
        var ab = map.get(org.domi.furnace.server.attribute.Attribute.MAX_ABSORPTION);
        if (ab != null) vitals.absorptionInputs(ab.baseValue(), nonEffectModifiers(ab, org.domi.furnace.server.attribute.Attribute.MAX_ABSORPTION, java.util.List.of()));
    }

    /** 최대 체력(기본값 + 효과 밖 수정자)과 산소 보너스를 PlayerVitals 가 쓰도록 넘기고, 최대 체력이 줄었으면 체력을 자른다. */
    private void pushVitalsInputs(org.domi.furnace.server.attribute.AttributeMap map, java.util.List<org.domi.furnace.server.effect.MobEffectInstance> effects) {
        var hp = map.get(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH);
        var fromEffects = PlayerAttributes.effectModifiers(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH, effects).keySet();
        java.util.List<org.domi.furnace.server.attribute.AttributeModifier> extra = new java.util.ArrayList<>();
        for (var m : hp.modifiers().values()) if (!fromEffects.contains(m.id())) extra.add(m);
        vitals.attributeInputs(hp.baseValue(), extra, map.value(org.domi.furnace.server.attribute.Attribute.OXYGEN_BONUS));
        var ab = map.get(org.domi.furnace.server.attribute.Attribute.MAX_ABSORPTION);
        if (ab != null) vitals.absorptionInputs(ab.baseValue(), nonEffectModifiers(ab, org.domi.furnace.server.attribute.Attribute.MAX_ABSORPTION, effects));
        pushFallInputs(map, effects);
    }

    /** 낙하 피해 입력: generic.safe_fall_distance·generic.fall_damage_multiplier 의 기본값과 효과 밖 수정자(효과 몫은 PlayerVitals 가 지금 효과로 더한다). */
    private void pushFallInputs(org.domi.furnace.server.attribute.AttributeMap map, java.util.List<org.domi.furnace.server.effect.MobEffectInstance> effects) {
        var safe = org.domi.furnace.server.attribute.Attribute.SAFE_FALL_DISTANCE;
        var mult = org.domi.furnace.server.attribute.Attribute.FALL_DAMAGE_MULTIPLIER;
        var si = map.get(safe);
        var mi = map.get(mult);
        if (si == null || mi == null) return;
        vitals.fallInputs(si.baseValue(), nonEffectModifiers(si, safe, effects), mi.baseValue(), nonEffectModifiers(mi, mult, effects));
    }

    private static java.util.List<org.domi.furnace.server.attribute.AttributeModifier> nonEffectModifiers(org.domi.furnace.server.attribute.AttributeInstance inst,
            org.domi.furnace.server.attribute.Attribute attr, java.util.List<org.domi.furnace.server.effect.MobEffectInstance> effects) {
        var fromEffects = PlayerAttributes.effectModifiers(attr, effects).keySet();
        java.util.List<org.domi.furnace.server.attribute.AttributeModifier> extra = new java.util.ArrayList<>();
        for (var m : inst.modifiers().values()) if (!fromEffects.contains(m.id())) extra.add(m);
        return extra;
    }

    /** 다른 region 스레드가 페어링 때 읽는 불변 스냅샷(소유 스레드가 동기 직후 공개). */
    private volatile org.domi.furnace.server.net.protocol.play.SetEquipment pairingEquipmentSnap;
    private volatile org.domi.furnace.server.net.protocol.play.SetEntityData pairingDataSnap;
    /** 리스폰(새 ServerPlayer 대응) 뒤 엔티티 데이터를 다시 보내라는 표시 — 연결 스레드가 켜고 소유 스레드가 처리. */
    private volatile boolean resendEntityData;

    /** 죽은 뒤·엔드 뒤 리스폰: 다음 syncLivingFlags 가 본인과 보는 사람에게 기본값이 아닌 데이터를 다시 보낸다. */
    public void markEntityDataResend() {
        resendEntityData = true;
        armorAttributesSent = false;
        runOnOwner(this::dropPassengersOnRemoval);   // PlayerList.respawn: 옛 엔티티가 지워지며 승객이 내린다
        runOnOwner(() -> PlayerLocationEffects.reset(this));   // 새 엔티티: 위치 효과 상태도 처음부터
        runOnOwner(() -> ElytraFlight.resetForRespawn(this));   // 새 엔티티: 겉날개 상태는 소유 스레드에서 지운다
        runOnOwner(() -> remainingFireTicks = -FIRE_IMMUNE_TICKS);   // 새 엔티티: 불도 처음 상태로
    }

    /** sendPairingData 의 장비(아무 스레드에서나 — 불변 스냅샷). 없으면 null. */
    public org.domi.furnace.server.net.protocol.play.SetEquipment pairingEquipment() { return pairingEquipmentSnap; }

    /** 비어 있지 않은 칸 전부(마지막으로 동기한 값) — 소유 스레드 전용. */
    private org.domi.furnace.server.net.protocol.play.SetEquipment buildPairingEquipment() {
        java.util.List<org.domi.furnace.server.net.protocol.play.SetEquipment.Entry> eq = new java.util.ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack st = lastEquipment[slot.ordinal()];
            if (!st.isEmpty()) eq.add(new org.domi.furnace.server.net.protocol.play.SetEquipment.Entry(slot, st));
        }
        return eq.isEmpty() ? null : new org.domi.furnace.server.net.protocol.play.SetEquipment(entityId, java.util.List.copyOf(eq));
    }

    /** ServerEntity.sendPairingData 의 기본값이 아닌 엔티티 데이터(새로 보게 된 사람에게, 불변 스냅샷). 없으면 null. */
    public org.domi.furnace.server.net.protocol.play.SetEntityData pairingData() { return pairingDataSnap; }

    private org.domi.furnace.server.net.protocol.play.SetEntityData buildPairingData() {
        var items = new java.util.ArrayList<org.domi.furnace.server.net.protocol.play.SetEntityData.Item>(3);
        if (sentSharedFlags != 0) items.add(flagItem(0, sentSharedFlags));
        if (sentPose != 0) items.add(poseItem(sentPose));
        if (sentTicksFrozen != 0) items.add(ticksFrozenItem(sentTicksFrozen));
        if (sentLivingFlags != 0) items.add(flagItem(8, sentLivingFlags));
        if (!sentEffectParticles.isEmpty()) items.add(effectParticlesItem(sentEffectParticles));
        if (sentEffectAmbient) items.add(effectAmbientItem(true));
        if (sentArrowCount != 0) items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_ARROW_COUNT, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, sentArrowCount));
        if (sentStingerCount != 0) items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_STINGER_COUNT, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, sentStingerCount));
        if (sentSleepingPos != null) items.add(sleepingPosItem(sentSleepingPos));
        if (sentMainArm != 1) items.add(flagItem(DATA_PLAYER_MAIN_HAND, sentMainArm));   // 번호 순(바닐라는 칸 배열을 앞에서부터 쓴다)
        if (sentSkinParts != 0) items.add(flagItem(DATA_PLAYER_MODE_CUSTOMISATION, sentSkinParts));
        if (sentShoulderLeft != null) items.add(shoulderItem(DATA_SHOULDER_LEFT, sentShoulderLeft));
        if (sentShoulderRight != null) items.add(shoulderItem(DATA_SHOULDER_RIGHT, sentShoulderRight));
        return items.isEmpty() ? null : new org.domi.furnace.server.net.protocol.play.SetEntityData(entityId, java.util.List.copyOf(items));
    }

    /** 호환 칸 보기(NMS getEntityData)가 이 플레이어를 보는가 — 켜지면 소유 스레드가 틱마다 {@link #entityDataSnap} 을 갈아 끼운다. */
    private volatile boolean entityDataWatched;
    private volatile org.domi.furnace.server.net.protocol.play.SetEntityData entityDataSnap;

    /**
     * 이 플레이어 엔티티 데이터 전부(0..20)의 최근 사본 — 아무 스레드. 처음 부르면 그 자리에서 한 번 읽고(플레이어의 다른 읽기처럼 경쟁 읽기 —
     * 효과·어깨는 잠금으로 읽는다), 그 뒤로는 소유 스레드가 틱마다(syncLivingFlags) 갈아 끼운 값.
     */
    public org.domi.furnace.server.net.protocol.play.SetEntityData watchedEntityData() {
        entityDataWatched = true;
        var s = entityDataSnap;
        if (s == null) entityDataSnap = s = allEntityData();
        return s;
    }

    /** 바닐라 플레이어 칸 정의 값(SynchedEntityData.Builder 의 define 값, 0..20 번호 순). */
    public static java.util.List<org.domi.furnace.server.net.protocol.play.SetEntityData.Item> defaultEntityData() {
        var items = new java.util.ArrayList<org.domi.furnace.server.net.protocol.play.SetEntityData.Item>(21);
        items.add(flagItem(0, (byte) 0));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(org.domi.furnace.server.net.protocol.play.SetEntityData.AIR_SUPPLY,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, 300));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(2, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_OPTIONAL_COMPONENT, null));
        items.add(booleanItem(3, false));
        items.add(booleanItem(4, false));
        items.add(booleanItem(5, false));
        items.add(poseItem(0));
        items.add(ticksFrozenItem(0));
        items.add(flagItem(LivingEntity.DATA_LIVING_FLAGS, (byte) 0));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_HEALTH,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_FLOAT, 1.0f));
        items.add(effectParticlesItem(java.util.List.of()));
        items.add(effectAmbientItem(false));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_ARROW_COUNT,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, 0));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_STINGER_COUNT,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, 0));
        items.add(sleepingPosItem(null));
        items.add(flagItem(DATA_PLAYER_MAIN_HAND, (byte) 1));
        items.add(flagItem(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(org.domi.furnace.server.net.protocol.play.SetEntityData.PLAYER_ABSORPTION,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_FLOAT, 0.0f));
        items.add(scoreItem(0));
        items.add(shoulderItem(DATA_SHOULDER_LEFT, null));
        items.add(shoulderItem(DATA_SHOULDER_RIGHT, null));
        return items;
    }

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item booleanItem(int index, boolean v) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(index, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_BOOLEAN, v);
    }

    private static org.domi.furnace.server.net.protocol.play.SetEntityData.Item scoreItem(int v) {
        return new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(org.domi.furnace.server.net.protocol.play.SetEntityData.SCORE,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, v);
    }

    /** 장비 동기의 마지막 값(LivingEntity.lastEquipmentItems) — 플러그인 NMS 읽기·쓰기. */
    public ItemStack lastEquipment(EquipmentSlot slot) { return lastEquipment[slot.ordinal()]; }

    public void lastEquipment(EquipmentSlot slot, ItemStack s) { lastEquipment[slot.ordinal()] = s; }

    /** ServerPlayer.animateHurt: 흔들림 패킷을 자기에게 보낸다. */
    public void animateHurtSelf() {
        vitals.hurtTime(10);
        vitals.hurtDuration(10);
        send(new org.domi.furnace.server.net.protocol.play.HurtAnimation(entityId, vitals.hurtDir()));
    }

    /**
     * CraftBukkit refreshEntityData(SPIGOT-7218, Paper "Update EVERYTHING"): 이 플레이어 엔티티 데이터 전부(0..20, 번호 순, 지금 값) — 프로필을 바꾼 뒤
     * 본인 화면 갱신용. Furnace 가 플레이어에게 쓰지 않는 칸(이름표 2·3, 조용함 4, 중력 없음 5, 벌침 13, 점수 16)은 바닐라 기본값. 소유 스레드 전용.
     */
    public org.domi.furnace.server.net.protocol.play.SetEntityData allEntityData() {
        var items = new java.util.ArrayList<org.domi.furnace.server.net.protocol.play.SetEntityData.Item>(21);
        Boolean amb = vitals.effectsAmbient();
        items.add(flagItem(0, sharedFlags()));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(org.domi.furnace.server.net.protocol.play.SetEntityData.AIR_SUPPLY,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, vitals.air()));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(2, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_OPTIONAL_COMPONENT, null));
        items.add(booleanItem(3, vitals.customNameVisible()));
        items.add(booleanItem(4, vitals.silent()));
        items.add(booleanItem(5, vitals.noGravity()));
        items.add(poseItem(pose()));
        items.add(ticksFrozenItem(vitals.ticksFrozen()));
        items.add(flagItem(LivingEntity.DATA_LIVING_FLAGS, livingFlags()));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_HEALTH,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_FLOAT, vitals.health()));
        items.add(effectParticlesItem(vitals.effectParticles()));
        items.add(effectAmbientItem(amb == null ? sentEffectAmbient : amb));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_ARROW_COUNT,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, arrowCount));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(LivingEntity.DATA_STINGER_COUNT,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, stingerCount));
        items.add(sleepingPosItem(sleepingPos));
        items.add(flagItem(DATA_PLAYER_MAIN_HAND, mainArm));
        items.add(flagItem(DATA_PLAYER_MODE_CUSTOMISATION, skinParts));
        items.add(new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(org.domi.furnace.server.net.protocol.play.SetEntityData.PLAYER_ABSORPTION,
                org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_FLOAT, vitals.absorption()));
        items.add(scoreItem(vitals.score()));
        items.add(shoulderItem(DATA_SHOULDER_LEFT, shoulderParrotLeft));
        items.add(shoulderItem(DATA_SHOULDER_RIGHT, shoulderParrotRight));
        return new org.domi.furnace.server.net.protocol.play.SetEntityData(entityId, java.util.List.copyOf(items));
    }

    /** 플레이어끼리 때릴 때 방패 내구 난수를 꺼낼 레벨(region 이 공격 직전에 넣는다). */
    org.domi.furnace.server.block.BlockLevel shieldLevel;

    /** 방패를 들고 막는 중인가(LivingEntity.isBlocking). */
    public boolean isBlocking() { return Shields.isBlocking(this); }

    /** 직접 원인 엔티티(투사체)가 따로 있는 피해: 막기 방향·관통은 그 엔티티로 본다. */
    public boolean hurtByVia(Entity.Damage source, float amount, Targetable attacker, Entity direct) {
        return vitals.hurtWithBaseKnockback(org.domi.furnace.server.entity.damage.DamageType.byKey(source.type()), amount, attacker, shieldSource(source.type(), attacker, direct), direct);
    }

    /** 피해 원인 위치: 직접 원인 엔티티(없으면 때린 몹) 위치. */
    public Shields.Source shieldSource(String type, Targetable attacker, Entity direct) {
        if (direct == null && attacker instanceof Player ap)   // 플레이어가 직접 때림: 위치는 그 플레이어, 막으면 밀리고 도끼면 방패가 풀린다
            return new Shields.Source(type, true, ap.x(), ap.z(), ap, true, false, shieldLevel);
        Entity d = direct != null ? direct : attacker instanceof Entity e ? e : null;
        if (d == null) return Shields.Source.none(type);
        boolean piercing = d instanceof AbstractArrow a && a.getPierceLevel() > 0;
        boolean living = d instanceof LivingEntity && !org.domi.furnace.server.entity.damage.DamageType.keyHasTag(type, "is_projectile");
        return new Shields.Source(type, true, d.x(), d.z(), d instanceof LivingEntity le ? le : null, living, piercing, d.level());
    }

    /** 쇠뇌 장전 소리(시작·중간)를 이미 냈는가 — 바닐라는 CrossbowItem 객체 필드라 전역이지만 여기선 플레이어별. */
    public boolean crossbowStartSound, crossbowMidSound;

    /** 던져 둔 낚시찌(Player.fishing). */
    public FishingHook fishing;

    private volatile org.domi.furnace.server.stats.PlayerStats stats;

    public org.domi.furnace.server.stats.PlayerStats stats() { return stats; }
    /** furnace.yml pillager-patrols.spawn-delay-per-player: 이 플레이어의 남은 순찰대 타이머(순찰대 스포너가 도는 스레드만, 저장 안 함). */
    public int patrolSpawnDelay;

    public void stats(org.domi.furnace.server.stats.PlayerStats s) { this.stats = s; }

    /** Player.awardStat(통계, n): 이름은 "minecraft:커스텀" 또는 "minecraft:종류:값". 통계가 아직 붙지 않은 플레이어(시험)는 무시. */
    public void awardStat(String stat, int amount) {
        var s = stats;
        // Paper StatsCounter.increment: 값을 올리기 전에 PlayerStatisticIncrementEvent, 취소하면 올리지 않는다(점수판 목표는 별개로 올라간다)
        if (s != null) {
            int before = s.get(stat);
            if (gameEvents().playerStatisticIncrement(this, stat, before, (int) Math.min((long) before + amount, Integer.MAX_VALUE))) s.increment(stat, amount);
        }
        var b = scoreboard;
        if (b != null) b.onStat(this, stat, amount);   // 바닐라 ServerPlayer.awardStat: 통계 기준 목표에 더한다
    }

    /**
     * 플러그인 removePlayer(Paper TrackedEntity) 로 이 플레이어의 추적에서 뺀 엔티티 번호 → 그때의 주변 표지({@link EntityTracker#nearbyKey}).
     * Paper(모스라이즈) 추적기는 엔티티 청크의 주변 플레이어가 바뀔 때만 다시 보므로, 표지가 같은 동안은 다시 스폰하지 않는다. 주인 스레드만.
     */
    private java.util.HashMap<Integer, Long> trackHolds, playerTrackHolds;

    private java.util.HashMap<Integer, Long> holds(boolean playerTarget, boolean create) {
        if (playerTarget) {
            if (playerTrackHolds == null && create) playerTrackHolds = new java.util.HashMap<>();
            return playerTrackHolds;
        }
        if (trackHolds == null && create) trackHolds = new java.util.HashMap<>();
        return trackHolds;
    }

    /** playerTarget: 대상이 플레이어(관찰자 region 이 추적)인가, 몹·물건(레벨 추적기)인가 — 번호 공간이 같아도 표를 나눈다. */
    public void holdTrack(int eid, boolean playerTarget, long key) { holds(playerTarget, true).put(eid, key); }

    public void releaseTrack(int eid, boolean playerTarget) {
        var m = holds(playerTarget, false);
        if (m != null) m.remove(eid);
    }

    public void releaseAllTracks() { trackHolds = playerTrackHolds = null; }

    /** 붙잡힌 몹·물건 번호들의 사본(없으면 빈). */
    public java.util.Set<Integer> heldEntityTracks() { return trackHolds == null || trackHolds.isEmpty() ? java.util.Set.of() : java.util.Set.copyOf(trackHolds.keySet()); }

    /** 아직 붙잡혀 있는가: 붙잡힌 표지와 지금 표지가 같으면 참, 다르면 풀고 거짓. */
    public boolean trackHeld(int eid, boolean playerTarget, java.util.function.LongSupplier keyNow) {
        var m = holds(playerTarget, false);
        if (m == null) return false;
        Long k = m.get(eid);
        if (k == null) return false;
        if (k == keyNow.getAsLong()) return true;
        m.remove(eid);
        return false;
    }

    /** 마지막으로 이 플레이어를 틱한 region(주인 판별용, 낡을 수 있다 — ownsPlayer 로 확인). */
    public volatile org.domi.furnace.server.world.Region ownerRegion;
    /** region 에 한 번이라도 들어갔는가(접속해서 편입되기 전이면 거짓). */
    private volatile boolean entered;

    public void entered() { entered = true; }

    public boolean hasEntered() { return entered; }

    /**
     * 접속해서 첫 region 에 들어가기 전이거나 region 사이를 옮겨지는 중이라 here(지금 스레드의 region)가 주인이 아닌가. 이때 칸을 바꾸는 일을 하면
     * 플러그인 쓰기만 편입 뒤로 미뤄져 순서가 뒤집힌다. 끊긴 뒤·엔딩 화면은 기다려도 들어올 region 이 없어 거짓.
     */
    public boolean inTransitFrom(org.domi.furnace.server.world.Region here) {
        return !disconnected && !wonGame && !here.ownsPlayer(this);
    }

    private final java.util.concurrent.ConcurrentLinkedQueue<Runnable> ownerTasks = new java.util.concurrent.ConcurrentLinkedQueue<>();

    /** 접속해서 스폰 청크를 기다리는 동안만 있는, 그만 기다리고 region 에 넣어 달라는 부탁(연결이 건다). 편입하면 null. */
    private volatile Runnable joinHurry;

    public void joinHurry(Runnable r) { this.joinHurry = r; }

    /**
     * 접속했지만 아직 어느 region 에도 들어가지 않았으면 스폰 청크를 더 기다리지 말고 넣어 달라고 부탁하고 참(아무 스레드나, 여러 번 불러도 된다).
     * 바닐라는 접속하자마자 플레이어가 레벨에 있고 청크는 그 뒤에 온다 — 청크가 아직이어도 명령·플러그인이 플레이어를 바로 다룰 수 있어야 한다.
     */
    public boolean hurryJoin() {
        Runnable r = joinHurry;
        if (r == null) return false;
        r.run();
        return true;
    }

    /** 지금 이 스레드가 이 플레이어를 가진 region 스레드인가(플러그인 API 손잡이의 소유 스레드 확인). */
    public boolean isOnOwnerThread() {
        var r = ownerRegion;
        return r != null && r.ownsPlayer(this);
    }

    /**
     * 바닐라 LivingEntity.onEquipItem(slot, old, new) 의 플레이어 갈래 — 장비 칸 값이 바뀐 뒤(또는 바꾸기 직전)에 부른다.
     * 둘 다 비었거나 같은 아이템·컴포넌트, 접속 후 첫 틱 전, 관전자면 아무것도 없다. 새 것이 이 칸에 입는 아이템이면 모두에게(본인 포함) 장착 소리,
     * 방어구 칸(Player.doesEmitEquipEvent)은 equip/unequip 게임 이벤트. 플러그인의 인벤토리 쓰기는 Paper 처럼 이 길을 타지 않는다.
     */
    public void onEquipItem(EquipmentSlot slot, ItemStack oldItem, ItemStack newItem) {
        if (org.domi.furnace.server.menu.Stacks.isSameItemSameComponents(oldItem, newItem) || oldItem.isEmpty() && newItem.isEmpty()) return;
        if (vitals().tickCount() == 0 || gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return;
        var equip = org.domi.furnace.server.item.Equippable.of(newItem);
        boolean sound = equip != null && equip.slot() == slot;
        boolean event = slot.type() == EquipmentSlot.Type.HUMANOID_ARMOR;
        if (!sound && !event) return;
        if (sound) random().nextLong();   // playSeededSound 의 씨앗(엔티티 난수)
        double x = x(), y = y(), z = z();
        Runnable effect = () -> {
            var level = currentLevel;
            if (level == null) return;
            if (sound) level.playSound(null, x, y, z, equip.equipSound(), "players", 1.0F, 1.0F);
            if (event) DispenserEquip.equipEvent(level, x, y, z, this, newItem);
        };
        if (ownerRegion == null) effect.run();
        else runOnOwner(effect);
    }

    /** 플레이어 소유 스레드에서 실행한다: 지금 주인 region 스레드면 바로, 아니면 다음 플레이어 틱에(순서 보존). */
    public void runOnOwner(Runnable task) {
        var r = ownerRegion;
        if (r != null && ownerTasks.isEmpty() && r.ownsPlayer(this)) task.run();
        else ownerTasks.add(task);
    }

    /**
     * 서명된 책 쪽 풀기가 바로 끝나지 않았을 때의 뒷부분(주인 스레드): 그 손에 아직 같은 책이 있으면 풀린 책으로 바꿔 알리고 open_book 을 보낸다.
     */
    public void finishBookOpen(int hand, ItemStack original, ItemStack resolved) {
        var inv = inventory();
        int ws = hand == 0 ? inv.heldWindowSlot() : 45;
        if (inv.get(ws) != original) return;   // replace 와 같은 기준(같은 객체)
        var host = inventoryHost();
        if (host != null) host.replace(ws, original, resolved);
        try (var menuHeld = menuLock().hold()) { var m = containerMenu(); if (m != null) m.broadcastChanges(); }   // 칸 갱신 → open_book
        send(new org.domi.furnace.server.net.protocol.play.OpenBook(hand));
    }

    /**
     * 발전 과제 트리거를 플레이어 주인 스레드에서 부른다(발전 과제가 없는 서버면 아무것도 안 한다).
     * 호출 쪽 스레드에서만 볼 수 있는 값(상대 엔티티 등)은 람다 밖에서 {@code KillCredit.lootOf} 로 떠서 넘긴다.
     */
    public void triggerAdvancement(java.util.function.Consumer<org.domi.furnace.server.advancement.PlayerAdvancements> f) {
        if (advancements == null) return;
        runOnOwner(() -> {
            var a = advancements;
            if (a != null) f.accept(a);
        });
    }

    /** 지금 스레드가 이 플레이어를 가진 region 스레드인가. region 에 붙은 적 없는 플레이어(시험·단독 레벨)는 참으로 본다. */
    public boolean onOwnerThread() {
        var r = ownerRegion;
        return r == null || r.ownsPlayer(this);
    }

    /** 미뤄 둔 작업을 넣은 순서대로 지금 돌린다(주인 스레드 — 또는 그 region 을 빌린 스레드). */
    public void runOwnerTasks() {
        boolean outer = !drainingTasks;
        drainingTasks = true;
        try {
            Runnable t;
            while ((t = ownerTasks.poll()) != null) t.run();
        } finally {
            if (outer) drainingTasks = false;
        }
    }

    /** {@link #runOwnerTasks} 안인가(주인 스레드만 읽고 쓴다). */
    private boolean drainingTasks;

    /** 주인 스레드면 미뤄 둔 작업을 지금 끝낸다 — 앞서 부른 쓰기보다 나중 일(죽음·새 쓰기)이 먼저 되지 않게. 그 작업들을 도는 중이면 그대로 둔다. */
    public void settleOwnerTasks() {
        if (!drainingTasks && !ownerTasks.isEmpty() && isOnOwnerThread()) runOwnerTasks();
    }

    /**
     * {@link #runOnOwner} 와 같되 부른 자리에서 적용하려고 애쓴다: 명령·동기 작업(전역 스레드)과 다른 region 의 처리기는 이 플레이어의 region 을 빌린다.
     * Paper 처럼 명령이 바꾼 칸이 돌아오기 전에 적용되어, 뒤이은 일이 바뀐 칸을 본다.
     * 메뉴 잠금을 쥔 채로는 빌리지 않는다(그 region 이 그 잠금을 기다릴 수 있다).
     */
    public void runOnOwnerNow(Runnable task) {
        claimOwner();
        settleOwnerTasks();
        runOnOwner(task);
    }

    /**
     * 플러그인이 이 플레이어의 아이템을 읽기 직전에 부른다: 명령·동기 작업(전역 스레드)이나 다른 region 의 처리기면 읽는 순간부터 그 일이 끝날
     * 때까지 이 플레이어의 region 을 잡아 둔다. 쓸 때 비로소 잡으면 잡으려고 기다리는 동안 창 클릭이 돌아, 읽어 둔 옛 값이 그 결과를 덮는다
     * (Paper 는 한 스레드라 사이에 아무것도 없다). 주인 region 과 비동기 스레드에서는 아무것도 안 한다.
     */
    public void claimForItemRead() {
        if (isOnOwnerThread() || !onServerThread()) return;
        claimOwner();
        settleOwnerTasks();
    }

    /** 전역 스레드의 빌림 구간 안이거나 틱 중인 region 스레드인가 — 다른 region 을 빌릴 수 있는 곳. */
    private static boolean onServerThread() {
        return org.domi.furnace.server.sched.GlobalThread.isGlobalThread() ? org.domi.furnace.server.world.RegionBorrow.active()
                : org.domi.furnace.server.world.Regionizer.ownsRunningRegion();
    }

    /** 이 플레이어의 region 을 빌린다. region 을 옮겨지는 중이면 도착하기를 잠깐 기다린다(못 기다리면 전처럼 미뤄진다). */
    private void claimOwner() {
        if (isOnOwnerThread() || org.domi.furnace.server.menu.MenuLock.anyHeldByCurrentThread()) return;
        org.domi.furnace.server.world.RegionBorrow.claim(() -> ownerRegion);
        if (isOnOwnerThread() || !entered || !onServerThread()) return;
        long start = System.nanoTime();
        if (start - claimGaveUp < CLAIM_RETRY_NANOS) return;
        while (!disconnected && !wonGame && System.nanoTime() - start < CLAIM_TRANSIT_NANOS) {
            java.util.concurrent.locks.LockSupport.parkNanos(200_000L);
            org.domi.furnace.server.world.RegionBorrow.claim(() -> ownerRegion);
            if (isOnOwnerThread()) return;
        }
        claimGaveUp = System.nanoTime();
    }

    /** 옮겨지는 플레이어를 기다리는 한도 — 받을 region 을 이 스레드가 쥐고 있으면 놓을 때까지 오지 않는다. */
    private static final long CLAIM_TRANSIT_NANOS = 20_000_000L;
    /** 한도까지 기다렸으면 이만큼은 다시 기다리지 않는다(칸마다 읽는 플러그인이 한도를 여러 번 물지 않게). */
    private static final long CLAIM_RETRY_NANOS = 1_000_000_000L;
    private volatile long claimGaveUp = System.nanoTime() - CLAIM_RETRY_NANOS;

    /** 주인 region 이 플레이어 틱마다 부른다. */
    public void drainOwnerTasks() {
        runOwnerTasks();
        apiTasks.tick();   // 플러그인 EntityScheduler 작업
    }

    /** Paper CraftStatistic.setStatistic: 통계 값을 정하고(사건 없음) 그 통계 기준 점수를 모든 점수판에서 같은 값으로. */
    public void setStatFromApi(String stat, int value) {
        var s = stats;
        if (s != null) s.set(stat, value);
        var b = scoreboard;
        if (b != null) b.onStatSet(this, stat, value);
    }

    /** 바닐라 ServerPlayer.resetStat: 통계를 0 으로, 그 통계 기준 점수도 0. */
    public void resetStat(String stat) {
        var s = stats;
        if (s != null) s.set(stat, 0);
        var b = scoreboard;
        if (b != null) b.onStatReset(this, stat);
    }

    private volatile org.domi.furnace.server.scores.ServerScoreboard scoreboard;

    public org.domi.furnace.server.scores.ServerScoreboard scoreboard() { return scoreboard; }

    public void scoreboard(org.domi.furnace.server.scores.ServerScoreboard b) { this.scoreboard = b; }

    /** 바닐라 getTeam: 점수판 이름(접속 이름)이 든 팀(없으면 null). */
    public org.domi.furnace.server.scores.PlayerTeam team() {
        var b = scoreboard;
        return b == null || !b.hasTeams() ? null : b.getPlayersTeam(name());
    }

    /**
     * 바닐라 ServerPlayer.canHarmPlayer(other)/Player.canHarmPlayer: this 쪽 서버 설정 pvp 가 꺼져 있으면 거짓, 팀이 없으면 참,
     * 서로 다른 팀이면 참, 같은 팀이면 이 팀의 friendlyFire(아군 피해) 설정. 맞는 쪽·화살 주인·늑대 주인이 this 다.
     */
    public boolean canHarmPlayer(Player other, boolean pvp) {
        if (!pvp) return false;
        var mine = team();
        if (mine == null) return true;
        return !mine.isAlliedTo(other.team()) || mine.isAllowFriendlyFire();
    }

    /**
     * 바닐라 Player.getDisplayName(decorateDisplayNameComponent): 팀 서식(접두사·이름·접미사·색) + "/tell 이름 " 제안 클릭 + 엔티티 호버(show_entity:
     * minecraft:player, UUID, 이름) + 삽입 텍스트(이름).
     */
    public org.domi.furnace.api.text.Text displayName() { return decoratedName(name()); }

    private org.domi.furnace.api.text.Text decoratedName(String name) {
        org.domi.furnace.api.text.Text n = org.domi.furnace.api.text.Text.text(name);
        return org.domi.furnace.server.scores.PlayerTeam.formatNameForTeam(team(), n)
                .clickEvent(new org.domi.furnace.api.text.ClickEvent(org.domi.furnace.api.text.ClickEvent.Action.SUGGEST_COMMAND, "/tell " + name + " "))
                .hoverEvent(org.domi.furnace.api.text.HoverEvent.showEntity("minecraft:player", uuid(), n))
                .insertion(name);
    }

    // 플러그인이 정한 표시 이름(Paper·Spigot setDisplayName) — 채팅 "<이름>" 에 쓴다. 접속을 끊으면 이 객체와 함께 사라진다.
    private volatile org.domi.furnace.api.text.Text customDisplayName;

    public org.domi.furnace.api.text.Text customDisplayName() { return customDisplayName; }

    public void customDisplayName(org.domi.furnace.api.text.Text name) { customDisplayName = name; }

    /** 채팅·말하기에 쓰는 이름: 플러그인이 정했으면 그것, 아니면 바닐라 getDisplayName. */
    public org.domi.furnace.api.text.Text chatDisplayName() {
        org.domi.furnace.api.text.Text c = customDisplayName;
        return c != null ? c : decoratedName(joinName);   // Paper adventure$displayName: 접속 때 이름 그대로(프로필을 바꿔도 — 설계 R4)
    }

    // 플러그인 PlayerKickEvent 가 정한 퇴장 알림(없으면 평소대로). 끊긴 뒤 퇴장 처리에서 한 번 쓴다.
    private volatile boolean kickLeaveSet;
    private volatile org.domi.furnace.api.text.Text kickLeaveMessage;

    public void kickLeaveMessage(org.domi.furnace.api.text.Text message) {
        kickLeaveMessage = message;
        kickLeaveSet = true;
    }

    public boolean hasKickLeaveMessage() { return kickLeaveSet; }

    /** 정한 퇴장 알림, null 이면 알림 없음(hasKickLeaveMessage 가 참일 때만 뜻이 있다). */
    public org.domi.furnace.api.text.Text kickLeaveMessage() { return kickLeaveMessage; }

    // 리스폰할 때마다 증가 — 관찰자가 값이 바뀐 것을 보고 엔티티를 지웠다 다시 스폰한다(바닐라: 리스폰 = 새 ServerPlayer).
    private volatile int spawnGeneration;

    public int spawnGeneration() { return spawnGeneration; }

    public void bumpSpawnGeneration() { spawnGeneration++; }

    // 달리기·웅크리기(serverbound player_command). netty 가 쓰고 region 이 읽는다.
    private volatile boolean sprinting, sneaking;

    public boolean sprinting() { return sprinting; }
    public void sprinting(boolean v) { sprinting = v; }
    public boolean sneaking() { return sneaking; }
    public void sneaking(boolean v) { sneaking = v; }

    /**
     * 수락된 위치 패킷 하나(낙하·허기 소모 판정용). netty 가 넣고 소유 region 이 순서대로 꺼낸다.
     * teleport=true 는 서버가 위치를 정한 것(스폰·리스폰·텔레포트) — 이동량 없이 기준점만 옮긴다.
     */
    public record MoveSample(double x, double y, double z, boolean onGround, boolean teleport, PlayerMoveValidator.Check check) {
        /** 이동이 아니라 client_tick_end 자리(대기열 안에서 이동 패킷과의 순서를 지킨다). 같은 객체인지로만 가린다. */
        public static final MoveSample TICK_END = new MoveSample(0, 0, 0, false, false);
        public MoveSample(double x, double y, double z, boolean onGround, boolean teleport) { this(x, y, z, onGround, teleport, null); }
    }

    /**
     * 이동 패킷 검증 상태(ServerGamePacketListenerImpl 의 firstGood/lastGood·패킷 수·떠 있는 틱) — 소유 region 스레드 전용.
     */
    public final PlayerMoveValidator.State moveState = new PlayerMoveValidator.State();

    /** region 이 이동 패킷을 검증하는 중인가(소유 region 이 매 틱 켠다). 켜져 있으면 연결은 위치를 발행하지 않고 검증 대기열에만 넣는다. */
    public volatile boolean validatesMoves;

    /** 검증이 되돌림을 정한 뒤 연결이 텔레포트를 보내기 전까지의 사이 — 이 동안 들어온 검증 대기 패킷은 버린다. */
    public volatile boolean moveRejectHold;

    private final java.util.concurrent.ConcurrentLinkedQueue<MoveSample> moves = new java.util.concurrent.ConcurrentLinkedQueue<>();

    public void pushMove(double x, double y, double z, boolean onGround) {
        if (moves.size() < 256) moves.add(new MoveSample(x, y, z, onGround, false));
    }

    /** 검증 대기 이동 패킷(연결이 넣고 소유 region 이 순서대로 검증한다). */
    public void pushCheckedMove(PlayerMoveValidator.Check c, boolean onGround) {
        if (moves.size() < 256) moves.add(new MoveSample(c.x(), c.y(), c.z(), onGround, false, c));
    }

    public void pushTickEnd() {
        if (moves.size() < 256) moves.add(MoveSample.TICK_END);
    }

    /** 이번 클라이언트 틱에 이동 패킷의 움직임을 받았는가(receivedMovementThisTick) — 소유 region. */
    private boolean receivedMovementThisTick;

    /** handlePlayerKnownMovement: 이동 패킷이 옮긴 만큼. 움직였으면 쉬는 시간(idle)도 다시 센다. 소유 region. */
    public void handlePlayerKnownMovement(double dx, double dy, double dz) {
        if (dx * dx + dy * dy + dz * dz > 1.0E-5F) resetLastActionTime();
        moveDx = dx; moveDy = dy; moveDz = dz;
        receivedMovementThisTick = true;
    }

    /** handleClientTickEnd: 이 틱에 이동이 없었으면 knownMovement 를 0 으로. */
    public void handleClientTickEnd() {
        gameEvents().clientTickEnd(this);
        if (!receivedMovementThisTick) moveDx = moveDy = moveDz = 0.0;
        receivedMovementThisTick = false;
    }

    public void pushTeleport(double x, double y, double z) {
        var m = new MoveSample(x, y, z, false, true);
        unappliedTeleport.set(m);
        moves.add(m);
    }

    /** 연결이 넣었지만 region 이 아직 서버 위치에 쓰지 않은 마지막 텔레포트(꺼내서 쓰는 중인 것도 남는다). */
    private final java.util.concurrent.atomic.AtomicReference<MoveSample> unappliedTeleport = new java.util.concurrent.atomic.AtomicReference<>();

    public MoveSample unappliedTeleport() { return unappliedTeleport.get(); }

    /** region: 이 텔레포트를 서버 위치에 썼다. */
    public void teleportApplied(MoveSample m) { unappliedTeleport.compareAndSet(m, null); }

    // region 전용: 마지막으로 처리한 이동 샘플(낙하·소모 계산의 기준점). null = 아직 없음.
    private MoveSample moveAnchor;

    public MoveSample moveAnchor() { return moveAnchor; }

    public void moveAnchor(MoveSample m) { moveAnchor = m; }

    public MoveSample pollMove() { return moves.poll(); }

    /**
     * 연결이 넣었지만 region 이 아직 처리하지 않은 서버 텔레포트 가운데 마지막 것(없으면 null). 어느 스레드에서나 — 클라이언트가 이미
     * 확인했어도 region 이 그 자리를 아직 반영하지 않은 동안 연결 쪽이 서버가 정한 위치를 알 수 있게.
     */
    public MoveSample pendingTeleport() {
        MoveSample last = null;
        for (MoveSample m : moves) if (m.teleport()) last = m;
        return last;
    }

    /** 연결이 넣었지만 region 이 아직 처리하지 않은 이동 샘플이 있는가(어느 스레드에서나, 시험·진단용). */
    public boolean movesPending() { return !moves.isEmpty(); }

    /** 이동 대기열을 비운다. 서버가 위치를 정하는 텔레포트의 첫 단계라, 검증이 정한 되돌림 대기(moveRejectHold)도 여기서 푼다. */
    public void clearMoves() {
        moves.clear();
        unappliedTeleport.set(null);
        moveRejectHold = false;
    }

    /** 이 플레이어에게 서버 텔레포트를 시킬 연결이 있는가. */
    public boolean hasTeleporter() { return teleporter != null; }

    // 클라이언트 언어(client_information, 소문자 en_us 형식).
    private volatile String locale = "en_us";

    public String locale() { return locale; }

    public void locale(String l) {
        String v = l == null || l.isEmpty() ? "en_us" : l;
        this.javaLocale = java.util.Locale.forLanguageTag(v.replace('_', '-'));
        this.locale = v;
    }

    private volatile java.util.Locale javaLocale = java.util.Locale.US;

    /** 클라이언트 언어(Java Locale). */
    public java.util.Locale javaLocale() { return javaLocale; }

    /**
     * 플러그인 번역 저장소(GlobalRenderer)가 아는 키를 이 플레이어 언어로 펼친다(Paper 의 GlobalTranslator 렌더링).
     * 저장소가 없거나 바뀐 곳이 없으면 같은 인스턴스 — 인코딩 캐시가 그대로 쓰인다.
     */
    public org.domi.furnace.api.text.Text localize(org.domi.furnace.api.text.Text t) {
        return org.domi.furnace.api.text.translation.GlobalRenderer.render(t, javaLocale);
    }

    // 플러그인 API 손잡이(처음 요청할 때 만든다).
    private volatile Object apiHandle;

    public Object apiHandle() { return apiHandle; }

    public void apiHandle(Object h) { this.apiHandle = h; }

    // 플러그인이 보는 연결(접속 단계 이벤트와 같은 객체). 연결 없이 만든 시험용 Player 는 null.
    private volatile org.domi.furnace.api.net.PlayerConnection connection;

    public org.domi.furnace.api.net.PlayerConnection connection() { return connection; }

    public void connection(org.domi.furnace.api.net.PlayerConnection c) { this.connection = c; }

    // 실제 접속 주소(Velocity 포워딩이면 프록시가 알려 준 주소).
    private volatile java.net.SocketAddress remoteAddress;

    public void remoteAddress(java.net.SocketAddress a) { this.remoteAddress = a; }

    public java.net.SocketAddress remoteAddress() {
        java.net.SocketAddress a = remoteAddress;
        return a != null ? a : channel != null ? channel.remoteAddress() : null;
    }

    /** 소켓 상대 주소(포워딩·PROXY 프로토콜이어도 프록시 쪽, Paper Connection.getRawAddress). 연결 없는 시험용 Player 면 null. */
    public java.net.SocketAddress rawAddress() { return channel != null ? channel.remoteAddress() : null; }

    /** 바닐라 ServerPlayer.getIpAddress — 포트 없는 IP 문자열. */
    public String ipAddress() {
        java.net.SocketAddress a = remoteAddress();
        if (a instanceof java.net.InetSocketAddress isa && isa.getAddress() != null) return org.domi.furnace.server.net.InetText.toAddrString(isa.getAddress());
        return "<unknown>";
    }

    // 채팅 상태(서명 세션·last seen·시그니처 캐시·채팅 표시 설정). 연결이 만들 때 정한다.
    private volatile org.domi.furnace.server.chat.PlayerChatState chat;

    public org.domi.furnace.server.chat.PlayerChatState chat() {
        org.domi.furnace.server.chat.PlayerChatState c = chat;
        if (c == null) {
            synchronized (this) {
                if (chat == null) chat = new org.domi.furnace.server.chat.PlayerChatState(uuid, () -> false);
                c = chat;
            }
        }
        return c;
    }

    public void chat(org.domi.furnace.server.chat.PlayerChatState c) { this.chat = c; }

    /** 바닐라 ServerPlayer.sendSystemMessage — 채팅 숨김이면 액션바(overlay)만 받는다. */
    public void sendSystemMessage(org.domi.furnace.api.text.Text message, boolean overlay) {
        if (chat().acceptsSystemMessages(overlay)) send(new org.domi.furnace.server.net.protocol.play.SystemChat(localize(message), overlay));
    }

    // 클라이언트 설정 allowServerListings — 거부하면 상태 응답 sample 에 익명으로 나온다.
    private volatile boolean allowsListing = true;

    public boolean allowsListing() { return allowsListing; }

    // ClientInformation 원값(바닐라 ServerPlayer.requestedViewDistance·canChatColor·textFilteringEnabled·particleStatus): 시야는 클램프 전 값 그대로
    private volatile int requestedViewDistance = 2;
    private volatile boolean canChatColor = true;
    private volatile boolean textFilteringEnabled = false;
    private volatile int particleStatus = 0;

    public int requestedViewDistance() { return requestedViewDistance; }
    public boolean canChatInColor() { return canChatColor; }
    public boolean isTextFilteringEnabled() { return textFilteringEnabled; }
    /** 0 전부, 1 줄임, 2 최소. */
    public int particleStatus() { return particleStatus; }

    /** 접속·client_information 처리가 받은 원값을 넣는다. */
    public void clientInfoRaw(int viewDistance, boolean chatColors, boolean textFiltering, int particleStatus) {
        this.requestedViewDistance = viewDistance;
        this.canChatColor = chatColors;
        this.textFilteringEnabled = textFiltering;
        this.particleStatus = particleStatus;
    }

    public void allowsListing(boolean v) { this.allowsListing = v; }

    /** 잠 무시(Paper fauxSleeping): 밤 건너뛰기 판정에서 자는 사람으로 센다. */
    private volatile boolean sleepingIgnored;
    public boolean sleepingIgnored() { return sleepingIgnored; }
    public void sleepingIgnored(boolean v) { this.sleepingIgnored = v; }

    /** Paper Player.affectsSpawning(기본 true): 거짓이면 이 플레이어는 스폰·사라짐·스포너 켜짐·좀비 지원군·해골 함정 판정에서 없는 사람이다. */
    private volatile boolean affectsSpawning = true;
    public boolean affectsSpawning() { return affectsSpawning; }
    public void affectsSpawning(boolean v) { this.affectsSpawning = v; }

    /** Paper CraftPlayer.clientWorldBorder: 이 플레이어 화면에만 보이는 가상 보더(서버 판정은 월드 보더 그대로). 없으면 null. Paper 와 같게 월드 보더 방송·차원 이동 때의 보더 전송은 이 값을 보지 않는다(월드 보더가 그 순간 화면을 덮는다). */
    private volatile org.domi.furnace.server.world.WorldBorder clientBorder;
    private volatile org.domi.furnace.server.world.WorldBorder.Listener clientBorderListener;

    /**
     * Paper CraftPlayer#setWorldBorder: 이전 가상 보더의 듣는 이를 떼고, border(없으면 현재 월드 보더 [world])의 값 5개
     * (크기·보간 크기·중심·경고 시간·경고 거리)를 보낸다. border 가 가상이면 그 변경을 이 플레이어에게만 이어 보낸다.
     */
    public synchronized void setClientBorder(org.domi.furnace.server.world.WorldBorder border, org.domi.furnace.server.world.WorldBorder world) {
        var old = clientBorder;
        if (old != null) old.removeListener(clientBorderListener);
        clientBorder = border;
        clientBorderListener = null;
        var shown = border != null ? border : world;
        if (border != null) {
            clientBorderListener = new org.domi.furnace.server.world.WorldBorder.Listener() {
                @Override public void onSizeSet(org.domi.furnace.server.world.WorldBorder b, double size) { send(org.domi.furnace.server.net.protocol.play.SetBorderSize.of(b)); }
                @Override public void onSizeLerping(org.domi.furnace.server.world.WorldBorder b, double f, double t, long ms) { send(org.domi.furnace.server.net.protocol.play.SetBorderLerpSize.of(b)); }
                @Override public void onCenterSet(org.domi.furnace.server.world.WorldBorder b, double x, double z) { send(org.domi.furnace.server.net.protocol.play.SetBorderCenter.of(b)); }
                @Override public void onWarningTimeSet(org.domi.furnace.server.world.WorldBorder b, int s) { send(org.domi.furnace.server.net.protocol.play.SetBorderWarningDelay.of(b)); }
                @Override public void onWarningBlocksSet(org.domi.furnace.server.world.WorldBorder b, int n) { send(org.domi.furnace.server.net.protocol.play.SetBorderWarningDistance.of(b)); }
            };
            border.addListener(clientBorderListener);
        }
        send(org.domi.furnace.server.net.protocol.play.SetBorderSize.of(shown));
        send(org.domi.furnace.server.net.protocol.play.SetBorderLerpSize.of(shown));
        send(org.domi.furnace.server.net.protocol.play.SetBorderCenter.of(shown));
        send(org.domi.furnace.server.net.protocol.play.SetBorderWarningDelay.of(shown));
        send(org.domi.furnace.server.net.protocol.play.SetBorderWarningDistance.of(shown));
    }

    // 체력 비율(Paper CraftPlayer healthScale·scaledHealth): 클라이언트로 나가는 체력·최대 체력 속성만 바꾼다(ViewRewriter 가 자기 패킷에 적용).
    private volatile boolean healthScaled;
    private volatile double healthScale = 20;

    public boolean healthScaled() { return healthScaled; }
    public double healthScale() { return healthScale; }
    public void healthScale(double scale, boolean scaled) { this.healthScale = scale; this.healthScaled = scaled; }

    /** PROXY 프로토콜 머리로 접속했을 때 프록시 쪽(소켓 상대) 주소(Paper Connection.haProxyAddress), 아니면 null. */
    private volatile java.net.SocketAddress haProxyAddress;
    public java.net.SocketAddress haProxyAddress() { return haProxyAddress; }
    public void haProxyAddress(java.net.SocketAddress a) { this.haProxyAddress = a; }

    /** client_information 의 보이는 스킨 부위 비트. */
    public int skinPartsBits() { return skinParts & 0xFF; }

    /** 접속 처리 전용: 로그인 때 받은 속성을 프로필에 넣는다(접속자 목록에 오르기 전, 세대는 그대로). */
    public void profileProperties(java.util.List<org.domi.furnace.server.players.GameProfile.Property> props) {
        ProfileState cur = profileState;
        var g = cur.profile();
        profileState = new ProfileState(new org.domi.furnace.server.players.GameProfile(g.id(), g.name(), java.util.List.copyOf(props)), cur.generation());
    }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
    public boolean onGround() { return onGround; }

    /** Player.tick 머리: 관전자와 탈것에 탄 동안은 땅에 있지 않다. 주인 region 스레드만. */
    public void clearOnGround() { onGround = false; }

    // ---- 지도(MapData.Viewer)
    @Override public boolean removed() { return disconnected; }

    @Override
    public boolean hidesMapMarker() {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND
                    && org.domi.furnace.server.item.ItemTags.is(equipment(slot), "minecraft:map_invisibility_equipment")) return true;
        }
        return false;
    }

    /** 나를 든 사람으로 적어 둔 지도들 — 나갈 때 지도 쪽에서 나를 놓게 한다. */
    private final java.util.Set<org.domi.furnace.server.map.MapData> heldMaps = java.util.concurrent.ConcurrentHashMap.newKeySet(1);

    @Override
    public void mapHeld(org.domi.furnace.server.map.MapData map) {
        heldMaps.add(map);
        if (disconnected) release(map);   // 나가는 중에 region 이 한 번 더 갱신했다(다른 지도의 잠금은 잡지 않는다)
    }

    @Override
    public void mapDropped(org.domi.furnace.server.map.MapData map) { heldMaps.remove(map); }

    private void release(org.domi.furnace.server.map.MapData map) {
        heldMaps.remove(map);
        map.playerGone(this);
    }

    // 지금 있는 차원(레벨 키). 차원 이동 때 연결 스레드가 바꾸고 어디서나 읽는다.
    private volatile String dimension = "minecraft:overworld";

    @Override public String dimension() { return dimension; }

    /** 차원을 바꾼다. 접속자 목록에 올라 있으면 차원별 목록도 바로 옮긴다(옛 차원에서 빼고 새 차원 끝에 — 바닐라 changeDimension). */
    public void dimension(String d) {
        this.dimension = d;
        var l = rosterLevel;
        if (l != null) l.roster().dimensionChanged(this);
    }

    /** 이 플레이어가 든 차원별 목록(접속자 집합 PlayerRoster 가 잠금 안에서 바꾼다, 없으면 null). */
    private volatile org.domi.furnace.server.world.PlayerRoster.Level rosterLevel;
    /** 차원별 목록의 격자 칸(PlayerRoster 전용 — 잠금 안에서 쓴다). */
    public volatile long gridCell;

    public org.domi.furnace.server.world.PlayerRoster.Level rosterLevel() { return rosterLevel; }

    /** PlayerRoster 전용. */
    public void rosterLevel(org.domi.furnace.server.world.PlayerRoster.Level l) { this.rosterLevel = l; }

    /**
     * 엔티티가 제거돼 차원 레벨 목록에서 빠졌다(죽고 20틱 뒤·엔드 크레딧 중 — 바닐라 {@code level.players()} 에 없다). PlayerRoster 가 잠금 안에서 쓴다.
     * 리스폰·차원 이동(다시 목록에 들 때)에 거짓이 된다. 판정이 몰린 곳(잠 비율·활성 범위 등)이 잠금 없이 읽는다.
     */
    private volatile boolean removedFromLevel;
    /**
     * 제거가 파괴(KILLED)여서 ChunkMap 의 플레이어 추적에서도 빠졌다(죽고 20틱 뒤만 — 엔드 크레딧의 CHANGED_DIMENSION 은 아니다). 바닐라
     * {@code ChunkMap.removeEntity}: 청크 추적·플레이어 티켓·엔티티 추적을 잃는다(그 청크의 블록 변경·엔티티를 더 받지 않고, 청크 불러오기·틱·
     * 자연 스폰 범위에서 빠진다). PlayerRoster 가 쓴다.
     */
    private volatile boolean chunkUntracked;

    public boolean removedFromLevel() { return removedFromLevel; }

    public boolean chunkUntracked() { return chunkUntracked; }

    /** 되살아남: 바닐라는 옛 플레이어를 청크 추적에서 빼고 새 플레이어를 넣어 시야 전체를 다시 보낸다. 죽고 20틱 전에 되살아나도 같다. */
    private volatile boolean chunkResend;

    public void resendAllChunks() { chunkResend = true; }

    /** region 틱: 다시 보내라는 표시가 있었으면 지우고 참. */
    public boolean takeChunkResend() {
        if (!chunkResend) return false;
        chunkResend = false;
        return true;
    }

    /** PlayerRoster 전용. */
    public void levelRemoval(boolean removed, boolean untracked) {
        this.removedFromLevel = removed;
        this.chunkUntracked = untracked;
    }

    /** 위치를 쓴 직후: 격자 칸이 바뀌었으면 색인을 맞춘다(같은 스레드의 다음 조회가 새 칸으로 찾게). */
    private void positionWritten(double nx, double nz) {
        var l = rosterLevel;
        if (l != null) l.moved(this, nx, nz);
    }

    /** Inventory.contains(predicate): 칸 전체(주·핫바·갑옷·왼손 — 제작 칸 제외). */
    @Override public boolean holdsMap(java.util.function.Predicate<ItemStack> predicate) { return findMap(predicate, -1) >= 0; }

    @Override public int findMap(java.util.function.Predicate<ItemStack> predicate, int hint) {
        if (hint >= 5) {
            ItemStack s = inventory.get(hint);
            if (!s.isEmpty() && predicate.test(s)) return hint;
        }
        for (int slot = 5; slot < PlayerInventory.SIZE; slot++) {
            ItemStack s = inventory.get(slot);
            if (!s.isEmpty() && predicate.test(s)) return slot;
        }
        return -1;
    }

    // ------------------------------------------------------------------ 관전 시점(/spectate, 관전자의 왼쪽 클릭) — 바닐라 ServerPlayer.camera

    /** 카메라 대상. null 이면 자기 자신. 바꾸는 쪽은 이 플레이어의 소유 region 스레드뿐이고, 다른 스레드는 읽기만 한다. */
    private volatile Rider camera;

    /** 바닐라 getCamera: 카메라 대상(자기 자신이면 this). */
    public Rider cameraOrSelf() { Rider c = camera; return c == null ? this : c; }

    /** 자기 자신 외의 카메라 대상(없으면 null). */
    public Rider cameraTarget() { return camera; }

    /** 카메라 대상의 한 시점 표본(대상의 주인 스레드가 한 번에 뜬다). */
    public record CameraView(Rider target, double x, double y, double z, float yaw, float pitch, boolean alive) { }

    private volatile CameraView cameraView;
    /** 비소유 대상 표본을 갱신하는 요청이 진행 중인가 / 연속으로 대상을 못 찾은 횟수(소유 region 틱이 쓴다). */
    public final java.util.concurrent.atomic.AtomicBoolean cameraRefreshing = new java.util.concurrent.atomic.AtomicBoolean();
    public final java.util.concurrent.atomic.AtomicInteger cameraMisses = new java.util.concurrent.atomic.AtomicInteger();

    public CameraView cameraView() { return cameraView; }

    public void cameraView(CameraView v) { this.cameraView = v; }

    /** Region.setCamera 만 부른다. null 이면 자기 자신으로 되돌린다. */
    public void cameraField(Rider target) { this.camera = target; }

    private volatile java.util.function.Consumer<double[]> teleporter;

    public void teleporter(java.util.function.Consumer<double[]> t) { this.teleporter = t; }

    /** 서버가 플레이어를 (x,y,z)로 옮긴다 — 연결의 IO 스레드가 보정 텔레포트를 보내고 이동 대기열을 비운다. */
    public void teleportTo(double x, double y, double z) {
        if (x != x() || y != y() || z != z()) {   // Paper: 제자리 보정(SPIGOT-5171)은 이벤트가 없다
            var t = vitals().env().gameEvents().playerTeleportTarget(this, dimension(), x, y, z, yaw(), pitch(), "UNKNOWN", 0);
            if (t == null || t.x() != x || t.y() != y || t.z() != z || t.yaw() != yaw() || t.pitch() != pitch()) {
                arriveAfterEvent(t);
                return;
            }
        }
        if (wakeThen(() -> teleportTo0(x, y, z))) return;
        teleportTo0(x, y, z);
    }

    /**
     * 엔더 진주 순간이동(Paper ServerPlayer.changeDimension, TeleportCause ENDER_PEARL): PlayerTeleportEvent 가 정한 도착 위치, 취소하거나 도착을 비우면 null.
     * 진주가 있는 차원(dimension)이 다르거나 처리기가 다른 월드로 바꾸면 그 월드로 보낸다(그 월드가 없으면 null). 시선과 움직임은 이어진다.
     * 옮긴 뒤(다른 월드면 도착해 그 region 에 들어간 뒤) arrived 를 주인 스레드에서 부른다. 주인 스레드에서만 부른다.
     */
    public org.domi.furnace.server.plugin.GameEvents.TeleportTarget pearlTeleport(String dimension, double x, double y, double z, Runnable arrived) {
        float yaw = yaw(), pitch = pitch();
        var t = vitals().env().gameEvents().playerTeleportTarget(this, dimension, x, y, z, yaw, pitch, "ENDER_PEARL", 0);
        if (t == null) return null;
        if (!t.dimension().equals(dimension())) {
            var target = currentLevel instanceof org.domi.furnace.server.world.RegionLevel rl ? rl.world().otherWorld(t.dimension()) : null;
            var wt = worldTeleporter;
            if (wt == null || target == null || target.isUnloaded()) return null;
            wt.accept(new WorldTeleport(target, t.x(), t.y(), t.z(), t.yaw(), t.pitch(), true, ok -> { if (ok) runOnOwner(arrived); }));
            return t;
        }
        if (t.x() == x && t.y() == y && t.z() == z && t.yaw() == yaw && t.pitch() == pitch) teleportTo0(x, y, z);
        else correctTo(t.x(), t.y(), t.z(), t.yaw(), t.pitch());
        arrived.run();
        return t;
    }

    /** 이 플레이어가 던져 아직 날고 있는 엔더 진주(어느 차원이든). 진주가 제 스레드에서 넣고 뺀다. */
    private final java.util.Set<ThrownEnderpearl> enderPearls = java.util.concurrent.ConcurrentHashMap.newKeySet();

    void registerEnderPearl(ThrownEnderpearl pearl) { enderPearls.add(pearl); }

    void deregisterEnderPearl(ThrownEnderpearl pearl) { enderPearls.remove(pearl); }

    /** 플러그인이 진주 묶음을 이 UUID 들로 바꾼다. 새로 넣는 진주는 이 플레이어의 레벨에서 찾는다(없으면 IllegalStateException). */
    public void setEnderPearls(java.util.List<java.util.UUID> ids) {
        var add = new java.util.ArrayList<ThrownEnderpearl>();
        for (java.util.UUID id : ids) {
            if (enderPearls.stream().anyMatch(p -> p.uuid().equals(id))) continue;
            if (!(currentLevel.entities().get(id) instanceof ThrownEnderpearl p)) throw new IllegalStateException("no ender pearl " + id + " near this player");
            add.add(p);
        }
        enderPearls.removeIf(p -> !ids.contains(p.uuid()));
        enderPearls.addAll(add);
    }

    /** 지금 날고 있는 진주들의 보기(약한 일관성). 늘 같은 객체다 — PlayerPearlSave 가 잠금으로도 쓴다. */
    public java.util.Set<ThrownEnderpearl> enderPearls() { return enderPearlsView; }

    private final java.util.Set<ThrownEnderpearl> enderPearlsView = java.util.Collections.unmodifiableSet(enderPearls);

    /** 플레이어 데이터 파일에 ender_pearls 가 남아 있다고 아는가(주인 region 스레드 전용, PlayerPearlSave). */
    boolean pearlsOnDisk;
    /** 접속할 때 읽었지만 청크를 기다리느라 아직 월드에 넣지 못한 진주(PlayerPearlSave). */
    final java.util.concurrent.ConcurrentHashMap<Integer, org.domi.furnace.server.net.io.nbt.NbtCompound> loadingPearls = new java.util.concurrent.ConcurrentHashMap<>();
    /** 나가면서 저장한 진주들(PlayerPearlSave). 나가기 전에는 null. */
    volatile java.util.Queue<org.domi.furnace.server.net.io.nbt.NbtCompound> quitPearls;

    /** ServerPlayer.teleportTo(x, y, z): 자리만 절대값이고 회전·속도는 클라이언트 것에 0 을 더한다(시선과 움직임이 끊기지 않는다). */
    private void teleportTo0(double x, double y, double z) {
        sendTeleport(new TeleportTransition(null, x, y, z, 0.0F, 0.0F, Relative.DELTA | Relative.ROTATION));
    }

    /** PositionMoveRotation.of(this): 속도는 getKnownMovement(클라이언트가 알려 준 움직임). */
    public PositionMoveRotation positionMoveRotation() {
        double[] m = knownMovement();
        return new PositionMoveRotation(x(), y(), z(), m[0], m[1], m[2], yaw(), pitch());
    }

    /** ServerGamePacketListenerImpl.teleport(값, 상대 축): 상대 축이 섞인 보정 텔레포트 — 수락 위치는 지금 값에 더해 정하고 패킷에는 값 그대로 보낸다. */
    public void sendTeleport(TeleportTransition c) {
        var t = teleporter;
        if (t == null) return;
        PositionMoveRotation to = c.absoluteFrom(positionMoveRotation());
        if (dismountCorrection != null) dismountCorrection = new double[] {to.x(), to.y(), to.z()};
        setDeltaMovement(to.vx(), to.vy(), to.vz());   // teleportSetPosition: 서버 쪽 속도도 도착 속도로
        t.accept(new double[] {to.x(), to.y(), to.z(), to.yRot(), to.xRot(), c.x(), c.y(), c.z(), c.yRot(), c.xRot(), c.relatives(), c.vx(), c.vy(), c.vz()});
    }

    /**
     * 탄 채로 탈것과 함께 같은 레벨 안을 순간이동한다(바닐라 ServerPlayer.teleport(전이) 의 asPassenger). 탈것이 곧 새 자리로 가므로 서버 자리도 바로 맞춘다.
     * 소유 region 스레드에서 부른다.
     */
    void teleportAsPassenger(TeleportTransition c) {
        PositionMoveRotation to = c.absoluteFrom(positionMoveRotation());
        sendTeleport(c);
        applyMove(to.x(), to.y(), to.z(), to.yRot(), to.xRot(), onGround());
    }

    /**
     * ServerPlayer.teleportTo(level, …) 의 첫머리(isSleeping → stopSleepInBed(true, true)): 자고 있으면 깨운 뒤에 then 을 한다. 깨우기는
     * 침대 칸·일어설 자리를 읽고 차원 잠 목록을 바꾸므로 소유 region 스레드에서 해야 한다 — 다른 스레드(플러그인·연결)가 불렀으면 소유
     * 스레드 큐에 깨우기와 then 을 차례로 넣는다(깨우기가 일어설 자리로 옮기는 보정이 목적지를 덮어쓰지 않게). 자고 있지 않으면 거짓
     * (호출한 쪽이 then 을 직접 한다).
     */
    private boolean wakeThen(Runnable then) {
        if (sleepingPos == null) return false;
        runOnOwner(() -> {
            if (sleepingPos != null) PlayerSleeping.stopSleepInBed(this, currentLevel, true, true);
            then.run();
        });
        return true;
    }

    /**
     * ServerPlayer.teleportRelative(dx, dy, dz): connection.teleport(x + dx, …, RelativeMovement.ALL) — 다섯 축 모두 상대값으로 보내
     * 클라이언트가 자기 위치에 dx·dy·dz 를 더한다(회전은 0 을 더한다). Paper 처럼 PlayerTeleportEvent 를 거친다: 이벤트의 to 는 더한 뒤의 자리이고,
     * 처리기가 자리를 바꾸면 지금 자리와의 차이를 보내고, 취소하면 0 을 더하는 보정만 보낸다. 시선을 바꾸면 절대 보정으로 간다(닿는 자리는 같다).
     */
    public void teleportRelative(double dx, double dy, double dz) {
        double x = x(), y = y(), z = z(), nx = x + dx, ny = y + dy, nz = z + dz;
        double mx = dx, my = dy, mz = dz;
        if (nx != x || ny != y || nz != z) {
            var t = vitals().env().gameEvents().playerTeleportTarget(this, dimension(), nx, ny, nz, yaw(), pitch(), "UNKNOWN", TP_RELATIVE_ALL);
            if (t == null) {
                teleportRelative0(0.0, 0.0, 0.0);
                return;
            }
            if (t.yaw() != yaw() || t.pitch() != pitch()) {
                arriveAfterEvent(t);
                return;
            }
            if (t.x() != nx) mx = t.x() - x;
            if (t.y() != ny) my = t.y() - y;
            if (t.z() != nz) mz = t.z() - z;
        }
        double fx = mx, fy = my, fz = mz;
        if (wakeThen(() -> teleportRelative0(fx, fy, fz))) return;
        teleportRelative0(fx, fy, fz);
    }

    private static final int TP_RELATIVE_ALL = org.domi.furnace.api.entity.Entity.TP_RELATIVE_X | org.domi.furnace.api.entity.Entity.TP_RELATIVE_Y
            | org.domi.furnace.api.entity.Entity.TP_RELATIVE_Z | org.domi.furnace.api.entity.Entity.TP_RELATIVE_YAW | org.domi.furnace.api.entity.Entity.TP_RELATIVE_PITCH;

    /** 깬 뒤의 위치(일어설 자리)에서 상대 이동을 더한다 — 자고 있던 중이면 침대 위가 아니라 일어선 자리 기준. */
    private void teleportRelative0(double dx, double dy, double dz) {
        var t = teleporter;
        if (t != null) t.accept(new double[] {x() + dx, y() + dy, z() + dz, Double.NaN, Double.NaN, dx, dy, dz});
    }

    /** connection.teleport(x, y, z, yRot, xRot): 회전까지 정해 보정 텔레포트. */
    public void teleportTo(double x, double y, double z, float yaw, float pitch) { teleportTo(x, y, z, yaw, pitch, "UNKNOWN"); }

    /**
     * 같은 보정 텔레포트에 원인(Bukkit TeleportCause 이름)을 붙여 PlayerTeleportEvent 를 거친다(Paper ServerGamePacketListenerImpl.teleport). 처리기가 바꾼 자리로
     * 가고(월드는 바꿀 수 없다), 취소하면 지금 자리로 보정만 보내고 null. 자리와 시선이 지금과 똑같으면 이벤트 없이 보정한다.
     */
    public org.domi.furnace.server.plugin.GameEvents.TeleportTarget teleportTo(double x, double y, double z, float yaw, float pitch, String cause) {
        var t = new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(dimension(), x, y, z, yaw, pitch);
        if (x != x() || y != y() || z != z() || yaw != yaw() || pitch != pitch()) {
            t = vitals().env().gameEvents().playerTeleportTarget(this, dimension(), x, y, z, yaw, pitch, cause, 0);
        }
        arriveAfterEvent(t);
        return t;
    }

    /**
     * /tp 의 상대 순간이동(바닐라 ServerPlayer.teleportTo(level, …, relatives, …)): x·y·z·yaw·pitch 는 목적지 값이고 relatives({@link Relative} 비트)의
     * 축은 지금 값과의 차이를 상대 깃발과 함께 보낸다. PlayerTeleportEvent(COMMAND)를 거치고, 처리기가 목적지를 바꾸면 절대 보정으로 간다. 소유 스레드 전용.
     */
    public void commandTeleport(double x, double y, double z, float yaw, float pitch, int relatives) {
        boolean rx = (relatives & Relative.X) != 0, ry = (relatives & Relative.Y) != 0, rz = (relatives & Relative.Z) != 0,
                ryaw = (relatives & Relative.Y_ROT) != 0, rpitch = (relatives & Relative.X_ROT) != 0;
        int flags = (rx ? org.domi.furnace.api.entity.Entity.TP_RELATIVE_X : 0) | (ry ? org.domi.furnace.api.entity.Entity.TP_RELATIVE_Y : 0)
                | (rz ? org.domi.furnace.api.entity.Entity.TP_RELATIVE_Z : 0) | (ryaw ? org.domi.furnace.api.entity.Entity.TP_RELATIVE_YAW : 0)
                | (rpitch ? org.domi.furnace.api.entity.Entity.TP_RELATIVE_PITCH : 0);
        float yr = ryaw ? yaw() + Mth.wrapDegrees(yaw - yaw()) : yaw, xr = rpitch ? pitch() + Mth.wrapDegrees(pitch - pitch()) : pitch;
        var requested = new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(dimension(), x, y, z, yr, xr);
        var t = vitals().env().gameEvents().playerTeleportTarget(this, dimension(), x, y, z, yr, xr, "COMMAND", flags);
        if (!requested.equals(t)) {
            arriveAfterEvent(t);
            return;
        }
        sendTeleport(new TeleportTransition(null, rx ? x - x() : x, ry ? y - y() : y, rz ? z - z() : z,
                ryaw ? Mth.wrapDegrees(yaw - yaw()) : yaw, rpitch ? Mth.wrapDegrees(pitch - pitch()) : pitch, relatives));
    }

    /** 이벤트가 정한 자리로 보정. null(취소)이면 Paper 처럼 지금 자리로 되돌리는 보정만 보낸다. */
    private void arriveAfterEvent(org.domi.furnace.server.plugin.GameEvents.TeleportTarget t) {
        if (t == null) {
            correctTo(x(), y(), z(), yaw(), pitch());
            return;
        }
        Runnable go = () -> correctTo(t.x(), t.y(), t.z(), t.yaw(), t.pitch());
        if (!wakeThen(go)) go.run();
    }

    /**
     * 플러그인 teleport 의 결과 규칙(Paper CraftPlayer#teleport): 연결이 없거나 끊겼거나 죽었으면, PlayerTeleportEvent 가 취소됐으면 false —
     * 아무것도 바뀌지 않는다. 그 밖에는 탈것을 타고 있으면 먼저 내리고(깨어 있어야 하니 자던 중이면 깨운 뒤) 보정 텔레포트를 보내
     * true. 결과는 이벤트가 정하므로 어느 스레드에서나 부를 수 있고, 내리기·깨우기는 소유 region 스레드로 넘어간다.
     */
    public boolean pluginTeleport(double x, double y, double z, float yaw, float pitch) { return pluginTeleport(x, y, z, yaw, pitch, "PLUGIN"); }

    /** 원인(Bukkit TeleportCause 이름)을 PlayerTeleportEvent 에 싣는 판. */
    public boolean pluginTeleport(double x, double y, double z, float yaw, float pitch, String cause) { return pluginTeleport(x, y, z, yaw, pitch, cause, 0); }

    /**
     * Paper CraftPlayer#teleport(loc, cause, TeleportFlag...) 의 같은 월드 가지. flags 는 Entity.TP_* 비트:
     * RETAIN_VEHICLE 이면 탈것에서 내리지 않고, RETAIN_PASSENGERS 가 아니면 승객이 있을 때 옮기지 않으며, RETAIN_OPEN_INVENTORY 면 열린 창을 닫지 않는다.
     * RELATIVE_* 축은 목적지 값이 지금 값에 더하는 변위다(이벤트의 to 는 요청한 값 그대로 — Paper 도 그렇다).
     */
    public boolean pluginTeleport(double x, double y, double z, float yaw, float pitch, String cause, int flags) {
        return pluginTeleport(x, y, z, yaw, pitch, cause, flags, null);
    }

    /**
     * 위와 같고, 이벤트가 도착 위치를 다른 월드로 바꾸면(Paper: event.getTo() 의 월드가 다르면 respawn 가지) worlds 로 월드를 찾아 다른 월드 가지로 간다.
     * worlds 가 null 이거나 월드를 못 찾으면 false.
     */
    public boolean pluginTeleport(double x, double y, double z, float yaw, float pitch, String cause, int flags,
                                  java.util.function.Function<String, org.domi.furnace.server.world.World> worlds) {
        return pluginTeleport(x, y, z, yaw, pitch, cause, flags, worlds, null);
    }

    /**
     * Paper ServerPlayer#teleport(전이) 의 같은 레벨 가지. 이벤트의 to 는 상대 축을 셈한 자리이고, 처리기가 그대로 두면 전이를 그대로(속도·상대 축까지)
     * 보내고, 바꿨으면 그 자리로 멈춘 채 간다. flags 는 {@link #pluginTeleport} 와 같다.
     */
    public boolean pluginTransition(TeleportTransition t, String cause, int flags, java.util.function.Function<String, org.domi.furnace.server.world.World> worlds) {
        PositionMoveRotation to = t.absoluteFrom(positionMoveRotation());
        return pluginTeleport(to.x(), to.y(), to.z(), to.yRot(), to.xRot(), cause, flags, worlds, t);
    }

    private boolean pluginTeleport(double x, double y, double z, float yaw, float pitch, String cause, int flags,
                                   java.util.function.Function<String, org.domi.furnace.server.world.World> worlds, TeleportTransition exact) {
        if (isDisconnected() || !hasTeleporter() || vitals().health() <= 0.0F) return false;   // 죽은 플레이어는 이벤트 없이 false(CraftPlayer#teleport)
        if ((flags & org.domi.furnace.api.entity.Entity.TP_RETAIN_PASSENGERS) == 0 && passengersBlockTeleport(dimension(), x, y, z, yaw, pitch)) return false;
        int rel = flags & (TP_RELATIVE_ALL | org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY);
        // CraftPlayer#teleport: PlayerTeleportEvent 를 부르고 통과하면 event.getTo() 로 간다(처리기가 setTo 로 바꾼 자리). 상대 축 집합은 요청한 그대로.
        var t = vitals().env().gameEvents().playerTeleportTarget(this, dimension(), x, y, z, yaw, pitch, cause, rel);
        if (t == null) return false;
        if (!t.dimension().equals(dimension())) {
            var target = worlds == null ? null : worlds.apply(t.dimension());
            if (target == null || target.isUnloaded()) return false;
            return worldTeleportAfterEvent(target, t.x(), t.y(), t.z(), t.yaw(), t.pitch(), flags, ok -> { }, -1);
        }
        boolean kept = t.x() == x && t.y() == y && t.z() == z && t.yaw() == yaw && t.pitch() == pitch;
        return sameWorldAfterEvent(exact != null && kept ? exact : new TeleportTransition(null, t.x(), t.y(), t.z(), t.yaw(), t.pitch(), rel >> 3), flags);
    }

    /**
     * 같은 월드 가지의 이벤트 통과 뒤(CraftPlayer#teleport): 열린 창을 TELEPORT 사유로 닫고(RETAIN_OPEN_INVENTORY 면 닫지 않는다 — 바닐라 이동 경로는
     * 닫지 않는다), 탈것에서 내리고 깨운 뒤 internalTeleport 로 보정 텔레포트를 보낸다. 상대 축은 값이 지금 값에 더하는 변위이고 클라이언트에는 그 축의
     * 상대 깃발과 변위 그대로 간다(수락 위치는 서버가 깬·내린 뒤의 지금 위치에 더해 정한다).
     */
    private boolean sameWorldAfterEvent(TeleportTransition to, int flags) {
        boolean retainVehicle = (flags & org.domi.furnace.api.entity.Entity.TP_RETAIN_VEHICLE) != 0;
        var ih = inventoryHost();
        var open = containerMenu;
        if ((flags & org.domi.furnace.api.entity.Entity.TP_RETAIN_OPEN_INVENTORY) == 0 && ih != null && hasOpenContainer()) {
            ih.closeContainerFromAnyThread(open, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.TELEPORT);
        }
        Runnable go = () -> {
            if (!retainVehicle && vehicle != null) Entity.dismount(this, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            if (to.relatives() == 0 && to.vx() == 0.0 && to.vy() == 0.0 && to.vz() == 0.0) correctTo(to.x(), to.y(), to.z(), to.yRot(), to.xRot());
            else sendTeleport(to);
        };
        if (vehicle != null && !retainVehicle) runOnOwner(go);
        else if (!wakeThen(go)) go.run();
        return true;
    }

    /**
     * ServerGamePacketListenerImpl.internalTeleport(PositionMoveRotation(자리, 속도 0, 시선), 상대 축): rel(Entity.TP_RELATIVE_* 비트)의 축은 지금 값에
     * 더해 수락 위치를 정하고, 클라이언트에는 원래 값과 그 축의 상대 깃발을 보낸다. 소유 스레드 규칙은 {@link #correctTo} 와 같다.
     */
    public void relativeCorrectTo(double x, double y, double z, float yaw, float pitch, int rel) {
        if (rel == 0) { correctTo(x, y, z, yaw, pitch); return; }
        sendTeleport(new TeleportTransition(null, x, y, z, yaw, pitch, rel >> 3));   // Entity.TP_RELATIVE_* 는 Relative 비트를 세 칸 올린 것
    }

    // ------------------------------------------------------------------ 플러그인 다른 월드 텔레포트(Paper CraftPlayer#teleport 의 다른 월드 가지)

    /**
     * 플러그인이 다른 월드로 보내는 요청. done 은 도착(참)·되돌림(거짓) 때 한 번 불린다. keepMovement 면 포털처럼 움직임을 이어 간다(엔더 진주) —
     * 아니면 Paper CraftPlayer#teleport 처럼 멈춘 채 다시 나타난다.
     */
    public record WorldTeleport(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch, boolean keepMovement,
                                java.util.function.Consumer<Boolean> done, int relatives) {
        /** relatives 는 도착 때 넘기는 {@link Relative} 비트 — 따로 정하지 않으면 keepMovement 는 속도·회전 차이 전부. */
        public WorldTeleport(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch, boolean keepMovement,
                             java.util.function.Consumer<Boolean> done) {
            this(target, x, y, z, yaw, pitch, keepMovement, done, keepMovement ? Relative.DELTA : 0);
        }
    }

    private volatile java.util.function.Consumer<WorldTeleport> worldTeleporter;

    /** 연결이 다른 월드 텔레포트를 받는 곳(조인 이벤트 안이면 그 자리에서, 아니면 {@link #requestWorldTeleport}). */
    public void worldTeleporter(java.util.function.Consumer<WorldTeleport> t) { this.worldTeleporter = t; }

    /**
     * 플러그인 teleport 의 다른 월드 가지(Paper CraftPlayer#teleport → PlayerList.respawn(플레이어, true, CHANGED_DIMENSION, null, 목적지)).
     * 결과 규칙은 {@link #pluginTeleport} 와 같다 — 연결이 없거나 끊겼거나 죽었으면, PlayerTeleportEvent(도착이 다른 월드)가 취소됐으면 false.
     * 그 밖에는 열린 창을 TELEPORT 사유로 닫고 옮기기를 맡겨 true. 옮기기는 조인 이벤트 안이면 연결이 그 자리에서, 아니면 소유 region 이
     * 다음 틱에 떼어 보낸다(탈것 내리기·깨우기 뒤). done 은 도착하면 참.
     */
    public boolean pluginTeleportToWorld(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch,
                                         java.util.function.Consumer<Boolean> done) {
        return pluginTeleportToWorld(target, x, y, z, yaw, pitch, "PLUGIN", done);
    }

    public boolean pluginTeleportToWorld(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch, String cause,
                                         java.util.function.Consumer<Boolean> done) {
        return pluginTeleportToWorld(target, x, y, z, yaw, pitch, cause, 0, done);
    }

    /** flags(Entity.TP_*): 다른 월드로는 탈것·승객을 데리고 못 간다(Paper), RETAIN_OPEN_INVENTORY 면 열린 창을 닫지 않는다. 상대 좌표는 다른 월드에 쓰지 않는다. */
    public boolean pluginTeleportToWorld(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch, String cause,
                                         int flags, java.util.function.Consumer<Boolean> done) {
        return pluginTeleportToWorld(target, x, y, z, yaw, pitch, cause, flags, done, null);
    }

    /**
     * 승객 때문에 플러그인 텔레포트를 거절하는가. Paper 는 조용히 거절한다 — Furnace 는 EntityTeleportBlockedEvent 로 알리고, 처리기가 승객을 내렸거나
     * 데려가라고 하면(같은 월드만) 이어 간다.
     */
    private boolean passengersBlockTeleport(String world, double x, double y, double z, float yaw, float pitch) {
        if (!isVehicle()) return false;
        boolean keep = vitals().env().gameEvents().teleportBlockedByPassengers(this, new org.domi.furnace.api.world.Location(world, x, y, z, yaw, pitch));
        return isDisconnected() || isVehicle() && (!keep || !world.equals(dimension()));
    }

    /** worlds: 처리기가 도착 월드를 바꿨을 때 찾는 곳(null 이면 바꾼 월드로는 못 가 false). */
    public boolean pluginTeleportToWorld(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch, String cause,
                                         int flags, java.util.function.Consumer<Boolean> done,
                                         java.util.function.Function<String, org.domi.furnace.server.world.World> worlds) {
        return toWorld(target, x, y, z, yaw, pitch, cause, flags, done, worlds, -1);
    }

    /**
     * /tp 가 다른 차원으로 보낼 때(바닐라 ServerPlayer.teleport(전이) 의 차원 가지): PlayerTeleportEvent(COMMAND)를 거친 뒤 차원 이동 경로로 옮긴다 —
     * relatives({@link Relative} 비트)의 DELTA_X·Y·Z 축은 속도를 잇는다(x·y·z·yaw·pitch 는 절대값).
     */
    public boolean commandTeleportToWorld(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch,
                                          int relatives, java.util.function.Consumer<Boolean> done,
                                          java.util.function.Function<String, org.domi.furnace.server.world.World> worlds) {
        return toWorld(target, x, y, z, yaw, pitch, "COMMAND", 0, done, worlds,
                relatives & (Relative.DELTA_X | Relative.DELTA_Y | Relative.DELTA_Z));
    }

    /** keep 이 0 이상이면 차원 이동 경로(그 Relative 비트를 넘긴다), 음수면 플러그인 경로. */
    private boolean toWorld(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch, String cause, int flags,
                            java.util.function.Consumer<Boolean> done, java.util.function.Function<String, org.domi.furnace.server.world.World> worlds,
                            int keep) {
        var wt = worldTeleporter;
        if ((flags & org.domi.furnace.api.entity.Entity.TP_RETAIN_VEHICLE) != 0 && vehicle != null) return false;
        if (isDisconnected() || wt == null || vitals().health() <= 0.0F) return false;
        if (passengersBlockTeleport(target.dimension(), x, y, z, yaw, pitch)) return false;   // RETAIN_PASSENGERS 여도 다른 월드로는 못 데려간다
        var t = vitals().env().gameEvents().playerTeleportTarget(this, target.dimension(), x, y, z, yaw, pitch, cause, 0);
        if (t == null) return false;
        if (t.dimension().equals(target.dimension())) return worldTeleportAfterEvent(target, t.x(), t.y(), t.z(), t.yaw(), t.pitch(), flags, done, keep);
        // 처리기가 도착 월드를 다른 곳으로 바꿨다 — 그 월드로(현재 월드면 같은 월드 가지로)
        if (t.dimension().equals(dimension())) {
            boolean ok = sameWorldAfterEvent(new TeleportTransition(null, t.x(), t.y(), t.z(), t.yaw(), t.pitch(), 0), flags);
            done.accept(ok);
            return ok;
        }
        var redirected = worlds == null ? null : worlds.apply(t.dimension());
        if (redirected == null || redirected.isUnloaded()) return false;
        return worldTeleportAfterEvent(redirected, t.x(), t.y(), t.z(), t.yaw(), t.pitch(), flags, done, keep);
    }

    /** 다른 월드 가지의 이벤트 통과 뒤: 열린 창을 닫고 연결에 옮기기를 맡긴다. */
    private boolean worldTeleportAfterEvent(org.domi.furnace.server.world.World target, double x, double y, double z, float yaw, float pitch, int flags,
                                            java.util.function.Consumer<Boolean> done, int keep) {
        var wt = worldTeleporter;
        if (wt == null) return false;
        var ih = inventoryHost();
        var open = containerMenu;
        if ((flags & org.domi.furnace.api.entity.Entity.TP_RETAIN_OPEN_INVENTORY) == 0 && ih != null && hasOpenContainer()) ih.closeContainerFromAnyThread(open, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.TELEPORT);
        wt.accept(new WorldTeleport(target, x, y, z, yaw, pitch, keep >= 0, done, Math.max(keep, 0)));
        return true;
    }

    /** 소유 region 이 다음 틱에 꺼내 보낼 텔레포트(아무 스레드나 건다, 소유 region 이 꺼낸다). */
    private final java.util.concurrent.atomic.AtomicReference<WorldTeleport> pendingWorldTeleport = new java.util.concurrent.atomic.AtomicReference<>();
    /** 꺼낸 다른 월드 텔레포트가 아직 도착·되돌림으로 끝나지 않았다(떼어 보내는 중). */
    private volatile boolean worldTeleportInFlight;

    /**
     * 다른 월드 텔레포트가 걸려 있거나 가는 중이다. 이때 오는 같은 월드 텔레포트도 같은 자리에 걸어 차례를 지킨다 — Paper 는 둘 다 그
     * 자리에서 해 마지막 호출의 자리가 남는다({@link org.domi.furnace.server.plugin.PlayerHandle#teleportNow}).
     */
    public boolean worldTeleportBusy() { return worldTeleportInFlight || pendingWorldTeleport.get() != null; }

    /**
     * 텔레포트를 소유 region 에 맡긴다. region 은 틱의 플레이어 작업 뒤에 꺼내 탈것에서 내리고 깨운 뒤(CraftPlayer#teleport 의
     * stopRiding·wakeup) 다른 월드면 이 region 에서 떼어 목적 월드로, 같은 월드면 그 자리에서 옮긴다. 앞선 요청이 아직 남았으면 새 것이
     * 이긴다(Paper 는 둘을 차례로 해 마지막 자리가 남는다 — 앞선 것은 참으로 끝낸다). 그새 접속이 끊겼으면 거짓으로 끝낸다.
     */
    public void requestWorldTeleport(WorldTeleport req) {
        WorldTeleport old = pendingWorldTeleport.getAndSet(req);
        if (old != null) old.done().accept(true);
        if (isDisconnected()) cancelWorldTeleport();   // 퇴장 정리가 먼저 지나갔다 — 꺼낼 region 이 없다
    }

    /**
     * 걸어 둔 텔레포트를 꺼내고 지운다(소유 region 스레드, 없으면 null). 꺼냈으면 끝날 때까지 가는 중으로 친다 —
     * 끝내는 쪽이 {@link #finishWorldTeleport} 를 부른다.
     */
    public WorldTeleport takeWorldTeleport() {
        if (pendingWorldTeleport.get() == null) return null;
        worldTeleportInFlight = true;   // 꺼내는 사이에 오는 같은 월드 텔레포트가 앞지르지 않게 먼저 켠다
        WorldTeleport r = pendingWorldTeleport.getAndSet(null);
        if (r == null) worldTeleportInFlight = false;
        return r;
    }

    /** 꺼낸 텔레포트를 끝낸다(도착 참·되돌림 거짓). */
    public void finishWorldTeleport(WorldTeleport wt, boolean ok) {
        worldTeleportInFlight = false;
        wt.done().accept(ok);
    }

    /** 퇴장: 걸어 둔 텔레포트를 거짓으로 끝낸다(Paper 는 연결이 없으면 teleport 가 거짓이다). */
    public void cancelWorldTeleport() {
        WorldTeleport r = pendingWorldTeleport.getAndSet(null);
        if (r != null) r.done().accept(false);
    }

    /** CraftPlayer#teleport 의 탈것 내리기·깨우기(소유 region 스레드). */
    public void leaveSeatsForTeleport() {
        if (vehicle != null) Entity.dismount(this, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
        if (sleepingPos != null) PlayerSleeping.stopSleepInBed(this, currentLevel, true, true);
    }

    /**
     * 목적 region 스레드에서: 플러그인 다른 월드 텔레포트의 도착을 연결에 넘긴다(연결이 없으면 거짓). {@link #changeDimension} 과 같은 넘기기판을
     * 쓰되 연결은 바닐라 changeDimension 이 아니라 Paper PlayerList.respawn(위치) 순서로 보낸다. done 은 편입한 뒤 참.
     */
    public boolean changeWorldForPlugin(org.domi.furnace.server.world.World target, TeleportTransition t, java.util.function.Consumer<Boolean> done) {
        var c = dimensionChanger;
        if (c == null) return false;
        ArrivalHandoff h = new ArrivalHandoff();
        c.changeForPlugin(target, t, h, done);
        h.awaitInline(ARRIVAL_WAIT_NANOS);
        return true;
    }

    /** CraftPlayer#refreshEntityData(본인): 다음 동기화에서 기본값과 다른 엔티티 데이터를 본인에게 모두 다시 보낸다(같은 엔티티 그대로). */
    public void resendOwnEntityData() { resendEntityData = true; }

    // PlayerMoveEvent 용 "마지막으로 알린 자리"(CraftBukkit lastPosX·lastYaw 등) — 소유 region 스레드 전용(Region.processMoves).
    private boolean moveEventBaseSet;
    private double moveEventX, moveEventY, moveEventZ;
    private float moveEventYaw, moveEventPitch;

    /** 이동 이벤트의 기준이 있는가(텔레포트·접속 직후에는 없다 — 다음 이동 패킷이 그 자리를 기준으로 잡는다). */
    public boolean moveEventBaseSet() { return moveEventBaseSet; }

    public double moveEventX() { return moveEventX; }
    public double moveEventY() { return moveEventY; }
    public double moveEventZ() { return moveEventZ; }
    public float moveEventYaw() { return moveEventYaw; }
    public float moveEventPitch() { return moveEventPitch; }

    public void moveEventBase(double x, double y, double z, float yaw, float pitch) {
        moveEventBaseSet = true;
        moveEventX = x;
        moveEventY = y;
        moveEventZ = z;
        moveEventYaw = yaw;
        moveEventPitch = pitch;
    }

    public void clearMoveEventBase() { moveEventBaseSet = false; }

    /** 서버 보정 텔레포트(이동 검증 되돌림 등) — 플러그인 이벤트를 거치지 않는다(취소되면 클라이언트와 위치가 영구히 어긋난다). */
    public void correctTo(double x, double y, double z, float yaw, float pitch) {
        if (dismountCorrection != null) dismountCorrection = new double[] {x, y, z};
        var t = teleporter;
        if (t == null) return;
        setDeltaMovement(0.0, 0.0, 0.0);   // teleportSetPosition: 상대 축이 없으면 속도도 0
        t.accept(new double[] {x, y, z, yaw, pitch});
    }

    // ------------------------------------------------------------------ 포털·차원 이동(region 스레드 전용 — 옮기는 동안은 어느 region 에도 없다)

    /** Player.getDimensionChangingDelay: 넘어간 뒤 포털을 다시 못 쓰는 틱. */
    public static final int DIMENSION_CHANGING_DELAY = 10;
    public int portalCooldown;
    /**
     * ServerPlayer.isChangingDimension: 포털로 다른 차원에 옮긴 때부터 클라이언트가 그 위치를 확인(accept_teleportation)할 때까지 참. 그동안
     * 피해를 받지 않고 포털 대기 시간이 줄지 않는다. 연결 스레드가 쓰고 region 이 읽는다.
     */
    public volatile boolean changingDimension;
    private PortalProcessor portalProcess;
    /** ServerPlayer.seenCredits(저장)·wonGame(크레딧 화면 중). */
    public boolean seenCredits;
    public volatile boolean wonGame;

    // ------------------------------------------------------------------ 접속 기록(Paper CraftPlayer firstPlayed·lastPlayed·hasPlayedBefore·lastSaveTime,
    // ServerPlayer.loginTime — 저장 NBT 의 "bukkit"·"Paper" 묶음. 어느 스레드에서나 읽는다)

    /** 처음 들어온 때(밀리초). 저장 데이터가 없으면 이 객체를 만든 때(Paper CraftPlayer 생성자와 같다). */
    public volatile long firstPlayed = System.currentTimeMillis();
    /** 지난번 저장 때 적힌 마지막 접속 시각(이번 접속 동안은 그대로). 기록이 없으면 0. */
    public volatile long lastPlayed;
    /** 들어올 때 저장 데이터가 있었는가. */
    public volatile boolean hasPlayedBefore;
    /** 이번에 들어온 때(Paper placeNewPlayer 첫 줄). */
    public volatile long loginTime;
    /** 마지막으로 저장한 때(나간 뒤 Paper getLastSeen). */
    public volatile long lastSaveTime;

    /** Paper CraftPlayer.readExtraData: 저장 데이터가 있으면 불린다. firstPlayed 가 있을 때만 두 시각을, newExp 가 있으면 죽은 뒤 경험치를 읽는다. */
    public void loadPlayHistory(org.domi.furnace.server.net.io.nbt.NbtCompound root) {
        hasPlayedBefore = true;
        if (root.tags().get("bukkit") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound b) {
            if (b.contains("firstPlayed")) {
                firstPlayed = b.getLong("firstPlayed");
                lastPlayed = b.getLong("lastPlayed");
            }
            vitals().loadDeathExperience(b);
        }
    }

    /**
     * Paper CraftPlayer.setExtraData: bukkit{죽은 뒤 경험치 다섯 값, firstPlayed, lastPlayed=지금, lastKnownName}, Paper{LastLogin, LastSeen=지금}.
     * 파일의 같은 묶음에 덧쓴다({@link PlayerData} 가 다른 키는 남긴다).
     */
    public void savePlayHistory(org.domi.furnace.server.net.io.nbt.NbtCompound extra) {
        long now = System.currentTimeMillis();
        lastSaveTime = now;
        var bukkit = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        vitals().saveDeathExperience(bukkit);
        bukkit.putLong("firstPlayed", firstPlayed);
        bukkit.putLong("lastPlayed", now);
        bukkit.putString("lastKnownName", name());
        extra.putCompound("bukkit", bukkit);
        var paper = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        paper.putLong("LastLogin", loginTime);
        paper.putLong("LastSeen", now);
        extra.putCompound("Paper", paper);
    }

    public PortalProcessor portalProcess() { return portalProcess; }

    public void portalProcess(PortalProcessor p) { this.portalProcess = p; }

    public boolean isOnPortalCooldown() { return portalCooldown > 0; }

    public void setPortalCooldown() { portalCooldown = DIMENSION_CHANGING_DELAY; }

    /** Entity.setAsInsidePortal: 대기 중이면 대기만 다시 채우고, 다른 포털이면 새로 시작, 같은 포털이면 이번 틱에 처음 닿은 자리만 적는다. */
    public void setAsInsidePortal(Portal portal, org.domi.furnace.server.block.Pos pos) {
        if (isOnPortalCooldown()) {
            portalCooldown = DIMENSION_CHANGING_DELAY;
        } else if (portalProcess == null || !portalProcess.isSamePortal(portal)) {
            portalProcess = new PortalProcessor(portal, pos);
        } else if (!portalProcess.isInsidePortalThisTick()) {
            portalProcess.updateEntryPosition(pos);
            portalProcess.setAsInsidePortalThisTick(true);
        }
    }

    /**
     * 탈것과 함께 포털을 건넌 승객이 목적 region 에 편입되면 다시 탈 탈것(바닐라 changeDimension 끝의 startRiding(새 탈것, true)).
     * 떠난 쪽 region 이 쓰고 편입하는 region 이 한 번 꺼낸다(그동안 플레이어는 어느 region 에도 없다).
     */
    private volatile Entity carriedVehicle;

    public void carriedVehicle(Entity v) { this.carriedVehicle = v; }

    /** 다시 탈 탈것을 꺼내고 지운다(없으면 null). */
    public Entity takeCarriedVehicle() {
        Entity v = carriedVehicle;
        carriedVehicle = null;
        return v;
    }

    /** 연결 스레드 실행기(텔레포트와 같은 순서로 일을 넣는다). 연결이 없으면(시험) null. */
    private volatile java.util.function.Consumer<Runnable> connectionTasks;

    public void connectionTasks(java.util.function.Consumer<Runnable> c) { this.connectionTasks = c; }

    /**
     * 보정 텔레포트(correctTo — 이동 대기열을 비우고 위치를 보낸다)를 보내고, 연결 스레드가 그것을 처리한 뒤에 then 을 연결 스레드에서 한다
     * (같은 실행기라 앞서 넣은 텔레포트가 먼저 끝난다). 연결이 없으면 아무것도 하지 않고 거짓.
     */
    public boolean teleportThen(TeleportTransition t, Runnable then) {
        var c = connectionTasks;
        if (teleporter == null || c == null) return false;
        sendTeleport(t);
        c.accept(then);
        return true;
    }

    /** 차원 이동 도착(목적 월드, 목적지, 그때의 포털 대기) — 연결이 패킷을 보내고 목적 region 에 넣는다. */
    public interface DimensionChanger {
        void change(org.domi.furnace.server.world.World target, TeleportTransition t, int portalCooldown);

        /** 편입 넘기기판: 연결은 패킷을 다 보낸 뒤 handoff.sent 로 편입을 맡긴다. 기본은 넘기기 없이(시험용 기록기). */
        default void change(org.domi.furnace.server.world.World target, TeleportTransition t, int portalCooldown, ArrivalHandoff handoff) {
            handoff.detach();
            change(target, t, portalCooldown);
        }

        /** 플러그인 다른 월드 텔레포트 도착(Paper PlayerList.respawn(위치) 순서). 기본은 차원 이동과 같게(시험용 기록기). */
        default void changeForPlugin(org.domi.furnace.server.world.World target, TeleportTransition t, ArrivalHandoff handoff,
                                     java.util.function.Consumer<Boolean> done) {
            change(target, t, 0, handoff);
            done.accept(true);
        }
    }

    private volatile DimensionChanger dimensionChanger;

    public void dimensionChanger(DimensionChanger c) { this.dimensionChanger = c; }

    /** 목적 region 이 연결의 패킷 보내기를 기다리는 최대 시간(ns). 넘으면 예전처럼 연결이 편입 작업을 보낸다(한 틱 늦게 들어간다). */
    static final long ARRIVAL_WAIT_NANOS = Long.getLong("furnace.dimensionArrivalWaitMicros", 2_000L) * 1_000L;

    /**
     * 목적 region 스레드에서: 연결 스레드로 넘긴다(연결이 없으면 거짓). 연결이 리스폰 패킷들을 보내는 동안 잠깐(ARRIVAL_WAIT_NANOS) 기다렸다가
     * 이 스레드가 그 칸 주인 region 이고 틱 사이면 그 자리에서 편입한다 — 바닐라처럼 넘어간 그 틱에 새 차원에 있다(M10). 아니면 연결이 편입 작업을 보낸다.
     */
    public boolean changeDimension(org.domi.furnace.server.world.World target, TeleportTransition t, int portalCooldown) {
        var c = dimensionChanger;
        if (c == null) return false;
        ArrivalHandoff h = new ArrivalHandoff();
        c.change(target, t, portalCooldown, h);
        h.awaitInline(ARRIVAL_WAIT_NANOS);
        return true;
    }

    /**
     * 차원 이동 도착 편입 넘기기(목적 region 스레드 ↔ 연결 스레드). 상태 0 기다림, 1 연결이 보냄(기다리던 쪽이 편입), 2 기다리지 않음(연결이 편입 작업을 보낸다).
     * 둘 중 정확히 하나만 편입한다.
     */
    public static final class ArrivalHandoff {
        private final java.util.concurrent.atomic.AtomicInteger state = new java.util.concurrent.atomic.AtomicInteger();
        private volatile Thread waiter;
        private volatile org.domi.furnace.server.world.World world;
        private volatile double x, z;
        private volatile java.util.function.Consumer<org.domi.furnace.server.world.Region> adopt;

        /** 기다리는 쪽이 없다(연결 스레드가 편입 작업을 보낸다). */
        public void detach() {
            if (state.compareAndSet(0, 2)) {
                Thread t = waiter;
                if (t != null) java.util.concurrent.locks.LockSupport.unpark(t);   // 기다리던 쪽을 바로 놓아준다
            }
        }

        /** 연결 스레드: 패킷을 다 보냈다 — 기다리는 쪽이 있으면 넘기고, 없으면 그 칸 주인 region 에 편입 작업을 보낸다. */
        public void sent(org.domi.furnace.server.world.World w, double x, double z, java.util.function.Consumer<org.domi.furnace.server.world.Region> adopt) {
            this.world = w;
            this.x = x;
            this.z = z;
            this.adopt = adopt;
            if (state.compareAndSet(0, 1)) {
                Thread t = waiter;
                if (t != null) java.util.concurrent.locks.LockSupport.unpark(t);
            } else {
                w.runAt(x, z, adopt);
            }
        }

        /** 목적 region 스레드: nanos 까지 기다린다. 연결이 보냈으면 지금 스레드가 그 칸 주인 region(틱 사이)일 때 그 자리에서, 아니면 그 region 에 넘긴다. */
        void awaitInline(long nanos) {
            if (state.get() == 0 && nanos > 0) {
                waiter = Thread.currentThread();
                long deadline = System.nanoTime() + nanos;
                while (state.get() == 0) {   // 1(보냄) 또는 2(detach — 편입 없음)가 되면 끝
                    long left = deadline - System.nanoTime();
                    if (left <= 0) break;
                    java.util.concurrent.locks.LockSupport.parkNanos(this, left);
                }
                waiter = null;
            }
            if (state.compareAndSet(0, 2)) return;   // 기다림을 넘겼다 — 연결이 보낼 때 편입 작업을 보낸다
            if (state.get() != 1) return;   // detach — 편입하지 않는다
            var w = world;
            ChunkPos cp = ChunkPos.ofBlock(x, z);
            var r = w.regionizer().ownerOf(cp.x(), cp.z());
            if (r != null && r.isOwnerThread() && r.betweenTicks()) {
                try {
                    adopt.accept(r);
                } catch (RuntimeException e) {   // 편입 실패가 차원 이동 콜백(되돌리기 판단) 위로 올라가지 않게
                    org.slf4j.LoggerFactory.getLogger(Player.class).error(Lang.t("portal.arrival-failed"), e);
                }
            } else {
                w.runAt(x, z, adopt);
            }
        }
    }

    /** 마지막으로 받은 이동 패킷의 이동량(블록/틱) — 던지기 속도에 더해진다(바닐라 getKnownMovement). */
    public double[] knownMovement() { return new double[] {moveDx, moveDy, moveDz}; }

    /** ServerPlayer.getKnownMovement: 남이 조종하는 탈것에 탔으면 그 탈것의 것, 아니면 클라이언트가 마지막으로 알린 움직임. */
    public Vec3 getKnownMovement() {
        if (vehicle instanceof Entity v && v.getControllingPassenger() != this) return v.getKnownMovement();
        return new Vec3(moveDx, moveDy, moveDz);
    }

    /** 바닐라 setKnownMovement: 다음 이동 패킷이 덮어쓴다. */
    public void setKnownMovement(double[] v) { moveDx = v[0]; moveDy = v[1]; moveDz = v[2]; }

    /** 바닐라 setCamera(this): 관전 시점을 자기 자신으로. 소유 region 스레드. */
    public void resetCamera() { ownerRegion.setCamera(this, null); }

    // ------------------------------------------------------------------ 아이템 재사용 대기(ItemCooldowns)

    private final java.util.concurrent.ConcurrentHashMap<String, int[]> cooldowns = new java.util.concurrent.ConcurrentHashMap<>();   // 대기 묶음 → {시작, 끝} 틱
    private volatile int cooldownTick;

    /** ItemCooldowns.getCooldownGroup: use_cooldown 의 cooldown_group, 없으면 아이템 이름. */
    public static String cooldownGroup(ItemStack stack) {
        return org.domi.furnace.server.item.ItemTools.component(stack, "minecraft:use_cooldown") instanceof java.util.Map<?, ?> m
                && m.get("cooldown_group") instanceof String g ? g : org.domi.furnace.server.item.ItemTools.itemName(stack);
    }

    /** 스택 없이 아이템 종류로 묻는 자리(플러그인)의 대기 묶음. */
    private static String cooldownGroup(int itemId) { return cooldownGroup(new ItemStack(itemId, 1)); }

    public boolean isOnCooldown(int itemId) { return isOnCooldown(cooldownGroup(itemId)); }

    public boolean isOnCooldown(ItemStack stack) { return !cooldowns.isEmpty() && isOnCooldown(cooldownGroup(stack)); }

    public boolean isOnCooldown(String group) {
        int[] c = cooldowns.get(group);
        return c != null && c[1] > cooldownTick;
    }

    public void addCooldown(int itemId, int ticks) { addCooldown(cooldownGroup(itemId), ticks); }

    public void addCooldown(ItemStack stack, int ticks) { addCooldown(cooldownGroup(stack), ticks); }

    /** ItemCooldowns.addCooldown: 그 묶음을 ticks 동안 못 쓰게 하고 클라이언트에 알린다. */
    public void addCooldown(String group, int ticks) {
        cooldowns.put(group, new int[] {cooldownTick, cooldownTick + ticks});
        send(new org.domi.furnace.server.net.protocol.play.Cooldown(group, ticks));
    }

    /** Paper getCooldown(Material): 남은 틱(끝 − 지금, 0 미만이면 0). 없으면 0. */
    public int cooldownRemaining(int itemId) {
        int[] c = cooldowns.get(cooldownGroup(itemId));
        return c == null ? 0 : Math.max(0, c[1] - cooldownTick);
    }

    /** 그 묶음의 대기 {시작, 끝} 틱 사본(없으면 null). */
    public int[] cooldownSpan(String group) {
        int[] c = cooldowns.get(group);
        return c == null ? null : c.clone();
    }

    /** 대기 표의 지금 틱(바닐라 ItemCooldowns.tickCount). */
    public int cooldownTick() { return cooldownTick; }

    /** 바닐라 tickCount 필드 쓰기(값만 바꾼다). */
    public void cooldownTick(int tick) { cooldownTick = tick; }

    /** 묶음 이름 → {시작, 끝} 사본(만나는 순서). */
    public java.util.Map<String, int[]> cooldownsSnapshot() {
        var m = new java.util.LinkedHashMap<String, int[]>();
        cooldowns.forEach((k, v) -> m.put(k, v.clone()));
        return m;
    }

    /** ItemCooldowns.removeCooldown: 지우고(있었든 없었든) 끝났다고 알린다(바닐라 onCooldownEnded 는 늘 불린다). */
    public void removeCooldown(String group) {
        cooldowns.remove(group);
        send(new org.domi.furnace.server.net.protocol.play.Cooldown(group, 0));
    }

    /** ItemCooldowns.tick: 틱마다 한 칸 가고, 끝난 것은 지우며 끝났다고 알린다. */
    public void tickCooldowns() {
        int now = ++cooldownTick;
        if (cooldowns.isEmpty()) return;
        for (var it = cooldowns.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (e.getValue()[1] <= now) {
                it.remove();
                send(new org.domi.furnace.server.net.protocol.play.Cooldown(e.getKey(), 0));
            }
        }
    }
    private ChunkPos queuedCenter;               // 시야 청크를 대기열에 올린 마지막 중심(null=아직 안 함)
    public ChunkPos lastCenter() { return lastCenter; }
    public ChunkPos queuedCenter() { return queuedCenter; }
    public void queuedCenter(ChunkPos c) { this.queuedCenter = c; }
    public void lastCenter(ChunkPos c) { this.lastCenter = c; }
    private int trackedViewDistance = -1;        // 시야 청크를 마지막으로 잡을 때 쓴 거리(-1=아직 안 함). region 스레드 전용
    /** 바닐라 ChunkTrackingView.Positioned.viewDistance — 지금 추적 범위가 쓰는 거리. */
    public int trackedViewDistance() { return trackedViewDistance; }
    public void trackedViewDistance(int vd) { this.trackedViewDistance = vd; }

    private int trackedTicketView = -1;          // 모서리 목록을 마지막으로 모을 때 쓴 불러오는 시야(World.ticketView). region 스레드 전용
    public int trackedTicketView() { return trackedTicketView; }
    public void trackedTicketView(int view) { this.trackedTicketView = view; }
    public Set<ChunkPos> loadedChunks() { return loadedChunks; }
    public Set<ChunkPos> pendingChunks() { return pendingChunks; }

    /**
     * 바닐라 플레이어 티켓은 시야 정사각 전부를 올려 두지만(보내는 것만 둥근 모양) 구독은 둥근 모양만 한다 — 정사각에만 있는 모서리 청크 중
     * 아직 안 올라온 것(region 스레드 전용, 가까운 것부터). 보낼 것이 다 나간 뒤 조금씩 올린다({@code Region.loadCornerChunks}).
     */
    private final java.util.LinkedHashSet<ChunkPos> cornerLoads = new java.util.LinkedHashSet<>();
    public java.util.LinkedHashSet<ChunkPos> cornerLoads() { return cornerLoads; }

    /** cornerLoads 에서 꺼내 올리는 중인(아직 안 끝난) 모서리 청크(아무 스레드). */
    private final java.util.Set<ChunkPos> cornerInFlight = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public java.util.Set<ChunkPos> cornerInFlight() { return cornerInFlight; }

    /** 모서리 목록을 다시 모으기까지 쉰 틱(region 스레드만). */
    private int cornerIdleTicks;
    public int cornerIdleTicks() { return cornerIdleTicks; }
    public void cornerIdleTicks(int v) { this.cornerIdleTicks = v; }

    /** 요청했지만 아직 끝나지 않은(생성·직렬화 중인) 청크 전송 수 — 완료 콜백은 다른 스레드서 줄인다. */
    private final java.util.concurrent.atomic.AtomicInteger chunkSendsInFlight = new java.util.concurrent.atomic.AtomicInteger();

    public java.util.concurrent.atomic.AtomicInteger chunkSendsInFlight() { return chunkSendsInFlight; }

    /** chunks-per-tick=auto: 이 플레이어 때문에 생성·디스크 로드를 걸어 둔(아직 안 끝난) 청크(아무 스레드). */
    private final java.util.Set<org.domi.furnace.server.world.ChunkPos> chunkPrefetches = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public java.util.Set<org.domi.furnace.server.world.ChunkPos> chunkPrefetches() { return chunkPrefetches; }

    /** chunkPrefetches 중 디스크에 없다고 본(생성 칸을 쓰는) 것(T-170, 아무 스레드). 크기가 GenQueue.playerCap 을 넘지 않게 건다. */
    private final java.util.Set<org.domi.furnace.server.world.ChunkPos> genPrefetches = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public java.util.Set<org.domi.furnace.server.world.ChunkPos> genPrefetches() { return genPrefetches; }

    /** 마지막으로 디스크에 없는 청크를 미리 불러오려 한 때(nanoTime, 칸이 차서 못 건 경우 포함). 생성 칸을 나눌 인원 수에 쓴다(T-170). */
    private volatile long genWantNanos;   // 0 = 아직 없음

    public long genWantNanos() { return genWantNanos; }

    public void genWantNanos(long t) { this.genWantNanos = t; }

    /** 보낸 청크 배치의 Finished 가 아직 안 나갔다(auto·숫자 chunks-per-tick 모두, 아무 스레드). 열려 있으면 새 배치를 열지 않는다. */
    private volatile boolean chunkBatchOpen;

    public boolean chunkBatchOpen() { return chunkBatchOpen; }

    public void chunkBatchOpen(boolean open) { this.chunkBatchOpen = open; }

    private final org.domi.furnace.server.world.ChunkSendRate chunkSendRate = new org.domi.furnace.server.world.ChunkSendRate();

    /** 클라이언트가 알려 주는 틱당 청크 수에 맞춘 전송 속도(바닐라 PlayerChunkSender). */
    public org.domi.furnace.server.world.ChunkSendRate chunkSendRate() { return chunkSendRate; }

    /** 플러그인이 정한 틱당 청크 전송 상한(0 = 없음). */
    private volatile int chunkSendLimit;

    public int chunkSendLimit() { return chunkSendLimit; }

    public void chunkSendLimit(int perTick) { this.chunkSendLimit = perTick; }

    /** 그 예산을 플레이어 상한으로 자른다. */
    public int capChunkBudget(int budget) {
        int limit = chunkSendLimit;
        return limit > 0 ? Math.min(budget, limit) : budget;
    }

    private volatile String clientBrand;

    /** 클라이언트가 minecraft:brand 로 알린 이름(없으면 null). */
    public String clientBrand() { return clientBrand; }

    public void clientBrand(String brand) { this.clientBrand = brand; }

    private volatile org.domi.furnace.server.net.PluginChannels pluginChannels = new org.domi.furnace.server.net.PluginChannels();

    /** 클라이언트가 minecraft:register 로 알린 채널(연결과 같은 객체 — 접속 뒤 등록·해제도 반영된다). */
    public org.domi.furnace.server.net.PluginChannels pluginChannels() { return pluginChannels; }

    public void pluginChannels(org.domi.furnace.server.net.PluginChannels channels) { this.pluginChannels = channels; }

    // ---- 플레이어별 시간·날씨(Paper ServerPlayer.timeOffset·relativeTime·weather·pluginRainPosition)
    private volatile long timeOffset;
    private volatile boolean relativeTime = true;
    private volatile org.domi.furnace.api.entity.PlayerWeather weather;
    /** 플레이어 날씨를 쓸 때 비 세기(전역 틱에서만 만진다). */
    private float pluginRainPosition, pluginRainPositionPrevious;

    public long timeOffset() { return timeOffset; }

    public boolean relativeTime() { return relativeTime; }

    public void setPlayerTime(long offset, boolean relative) { this.timeOffset = offset; this.relativeTime = relative; }

    /** Paper ServerPlayer.getPlayerTime: 상대면 월드 하루 시간 + 어긋남, 아니면 그날 0시 + 어긋남. */
    public long playerTime(long dayTime) {
        return relativeTime ? dayTime + timeOffset : dayTime - dayTime % 24000L + timeOffset;
    }

    public org.domi.furnace.api.entity.PlayerWeather playerWeather() { return weather; }

    /** 플러그인 날씨의 비 세기 {지금, 직전}(Paper pluginRainPosition·Previous). */
    public float[] pluginRainPositions() { return new float[] {pluginRainPosition, pluginRainPositionPrevious}; }

    /** Paper ServerPlayer.setPlayerWeather — 주의: DOWNFALL 이 STOP_RAINING 을 보내는 것도 Paper(CraftBukkit) 그대로다. */
    public void setPlayerWeather(org.domi.furnace.api.entity.PlayerWeather type, boolean plugin) {
        if (!plugin && weather != null) return;
        if (plugin) weather = type;
        send(new org.domi.furnace.server.net.protocol.play.GameEvent(
                type == org.domi.furnace.api.entity.PlayerWeather.DOWNFALL ? org.domi.furnace.server.net.protocol.play.GameEvent.STOP_RAINING
                        : org.domi.furnace.server.net.protocol.play.GameEvent.START_RAINING, 0f));
    }

    /** Paper resetPlayerWeather: 정한 날씨를 지우고 월드가 비 오는지로 다시 알린다. */
    public void resetPlayerWeather(boolean worldRaining) {
        weather = null;
        setPlayerWeather(worldRaining ? org.domi.furnace.api.entity.PlayerWeather.DOWNFALL : org.domi.furnace.api.entity.PlayerWeather.CLEAR, false);
    }

    /** Paper tickWeather: 플레이어 날씨가 있으면 비 세기를 0.01 씩 목표로 옮긴다. */
    public void tickPluginWeather() {
        if (weather == null) return;
        pluginRainPositionPrevious = pluginRainPosition;
        pluginRainPosition = weather == org.domi.furnace.api.entity.PlayerWeather.DOWNFALL
                ? (float) (pluginRainPosition + 0.01d) : (float) (pluginRainPosition - 0.01d);
        pluginRainPosition = Math.clamp(pluginRainPosition, 0f, 1f);
    }

    /** Paper updateWeather(oRain, rain, oThunder, thunder): 월드 날씨 대신 플레이어 날씨가 있으면 그 쪽 비 세기를 보낸다. */
    public void updatePluginWeather(float oRain, float rain, float oThunder, float thunder) {
        var w = weather;
        if (w == null) {
            if (oRain != rain) send(new org.domi.furnace.server.net.protocol.play.GameEvent(org.domi.furnace.server.net.protocol.play.GameEvent.RAIN_LEVEL_CHANGE, rain));
        } else if (pluginRainPositionPrevious != pluginRainPosition) {
            send(new org.domi.furnace.server.net.protocol.play.GameEvent(org.domi.furnace.server.net.protocol.play.GameEvent.RAIN_LEVEL_CHANGE, pluginRainPosition));
        }
        if (oThunder != thunder) {
            send(new org.domi.furnace.server.net.protocol.play.GameEvent(org.domi.furnace.server.net.protocol.play.GameEvent.THUNDER_LEVEL_CHANGE,
                    w == org.domi.furnace.api.entity.PlayerWeather.DOWNFALL || w == null ? thunder : 0f));
        }
    }

    /** 바닐라 ServerPlayer.lastActionTime(ms) — 이동 말고 행동(명령·채팅·사용·클릭 등)이 있을 때 갱신한다. player-idle-timeout 기준. */
    private volatile long lastActionTime = System.currentTimeMillis();

    public long lastActionTime() { return lastActionTime; }

    public void resetLastActionTime() { this.lastActionTime = System.currentTimeMillis(); }
    /** 관찰 중인 플레이어. 고치는 것은 {@link #track}·{@link #untrack}·{@link #untrackAll} 로만. */
    /** 디버그 구독으로 받은 범위(구독 중이 아니면 null). region 스레드만. */
    public org.domi.furnace.server.debug.DebugView debugView;

    public Map<Integer, PlayerTrack> tracked() { return java.util.Collections.unmodifiableMap(tracked); }

    public void track(Integer eid, PlayerTrack t) {
        tracked.put(eid, t);
        trackedVersion++;
    }

    /** 보고 있었으면 참. */
    public boolean untrack(Integer eid) {
        if (tracked.remove(eid) == null) return false;
        trackedVersion++;
        return true;
    }

    public void untrackAll() {
        tracked.clear();
        trackedVersion++;
    }

    /** {@link #tracked} 를 고칠 때마다 오른다. */
    private int trackedVersion;
    private PlayerTrack[] trackRow;
    private Integer[] trackRowIds;
    private int trackRowVersion;

    public int trackedVersion() { return trackedVersion; }

    /**
     * ids 차례로 늘어놓은 {@link #tracked}(안 보면 null) — 틱마다 관찰자 × 대상으로 해시를 뒤지지 않게 다음에도 쓴다. ids 는 내용이 같은 동안 같은 배열이어야 한다.
     * 쓰는 동안 track·untrack 을 하면 {@link #trackRowChanged} 를 부른다.
     */
    public PlayerTrack[] trackRow(Integer[] ids) {
        if (trackRowIds != ids || trackRowVersion != trackedVersion) {
            PlayerTrack[] row = trackRow != null && trackRow.length == ids.length ? trackRow : new PlayerTrack[ids.length];
            for (int i = 0; i < ids.length; i++) row[i] = tracked.get(ids[i]);
            trackRow = row;
            trackRowIds = ids;
            trackRowVersion = trackedVersion;
        }
        return trackRow;
    }

    /**
     * version 때의 {@link #trackRow} 에서 ids[i] 하나를 보거나 그만 보게 한 뒤: 그 자리만 고친다. 그 사이 처리기가 다른 것도 바꿨으면 통째로 다시 읽는다(같은 배열).
     * 지금 {@link #trackedVersion} 을 돌려준다.
     */
    public int trackRowChanged(Integer[] ids, int i, int version) {
        if (trackedVersion == version + 1) {
            trackRow[i] = tracked.get(ids[i]);
            trackRowVersion = trackedVersion;
        } else {
            trackRow(ids);
        }
        return trackedVersion;
    }

    /** 지난번 관찰자들에게 알린 모습(이 플레이어를 가진 region 이 틱마다 고친다). */
    public PlayerTrack.Pose shownPose;

    /** 레벨에서 뗄 때 보이던 엔티티 — 클라이언트에는 아직 있다. 넘겨받은 스레드(연결·도착 region)가 바닐라 자리에서 지우라고 보낸다. */
    private volatile int[] leftBehind;

    /** 레벨에서 떼며 지우라고 보낼 엔티티를 더한다(떼는 region 의 스레드, {@link #takeLeftBehind}). */
    public void leaveBehind(java.util.Collection<Integer> ids) {
        if (ids.isEmpty()) return;
        int[] before = leftBehind;
        var now = ids.stream().mapToInt(Integer::intValue);
        leftBehind = (before == null ? now : java.util.stream.IntStream.concat(java.util.Arrays.stream(before), now)).toArray();
    }

    /** 지우라고 보낼 패킷들(엔티티마다 하나 — ServerEntity.removePairing). 한 번 꺼내면 빈다. */
    public java.util.List<org.domi.furnace.server.net.protocol.play.RemoveEntities> takeLeftBehind() {
        int[] ids = leftBehind;
        if (ids == null) return java.util.List.of();
        leftBehind = null;
        return java.util.Arrays.stream(ids).mapToObj(id -> new org.domi.furnace.server.net.protocol.play.RemoveEntities(java.util.List.of(id))).toList();
    }
    public Map<Integer, Integer> missingTicks() { return missingTicks; }
    public Map<Integer, Listed> listed() { return listed; }

    private volatile int latencyMs;
    /** 탭 목록에 표시되는 핑(ms). KeepAlive 왕복으로 갱신. */
    public int latencyMs() { return latencyMs; }
    /** 바닐라와 같은 평활화: (이전*3 + 새값)/4 — 초기값 0 에서 시작하므로 첫 표본도 1/4 만 들어간다. */
    public void recordLatency(int sampleMs) {
        latencyMs = (latencyMs * 3 + sampleMs) / 4;
    }

    /** 지연 값을 바로 정한다(Paper 접속 처리기 latency 칸에 플러그인이 쓴 값 — 탭 목록 지연 갱신이 이 값을 보낸다). */
    public void setLatencyMs(int ms) { latencyMs = ms; }

    private final EnderChestInventory enderChest = new EnderChestInventory(this::menuLock);

    /** 플레이어의 엔더 상자 27칸(어느 엔더 상자를 열든 같다). */
    public EnderChestInventory enderChest() { return enderChest; }

    private volatile Player enderChestViewOwner;

    /** 마지막으로 연(여는 중인) 엔더 상자 창의 인벤토리 주인 — 연 적이 없으면 null. */
    public Player enderChestViewOwner() { return enderChestViewOwner; }

    public void setEnderChestViewOwner(Player owner) { enderChestViewOwner = owner; }

    public org.domi.furnace.server.menu.InventoryMenu inventoryMenu() { return inventoryMenu; }

    /** 지금 열린 창(없으면 인벤토리 창). 메뉴가 만들어지기 전(시험용 Player)에는 null. */
    public org.domi.furnace.server.menu.AbstractContainerMenu containerMenu() { return containerMenu; }

    /** 접속 때 인벤토리 창을 만들어 건다. */
    public void initMenus(org.domi.furnace.server.menu.InventoryMenu menu) {
        this.inventoryMenu = menu;
        this.containerMenu = menu;
    }

    public void setContainerMenu(org.domi.furnace.server.menu.AbstractContainerMenu menu) { this.containerMenu = menu; }

    /** 열린 창이 있는가(인벤토리 창이 아닌). */
    public boolean hasOpenContainer() { return containerMenu != null && containerMenu != inventoryMenu; }

    /** ServerPlayer.nextContainerCounter: 1..100 순환(0 은 인벤토리 창). */
    public int nextContainerCounter() {
        containerCounter = containerCounter % 100 + 1;
        return containerCounter;
    }

    /** 메뉴 상태(remote·stateId·커서)를 지키는 잠금 — 연결 스레드(클릭)와 region 스레드(틱 동기·줍기)가 함께 쓴다. {@code try (var held = p.menuLock().hold())} 로만 잡는다. */
    public org.domi.furnace.server.menu.MenuLock menuLock() { return inventory.menuLock(); }

    /** ItemStack.hurtAndBreak(amount, player, hand): 손에 든 held 를 닳게 하고 바뀐 것을 그 칸에 넣는다. */
    public void damageHeld(org.domi.furnace.server.block.ChunkLevel level, int hand, ItemStack held, int amount) {
        var inv = inventory();
        var actor = new org.domi.furnace.server.block.PlayerActor(this, hand == 0 ? held : ItemStack.EMPTY, hand == 1 ? held : ItemStack.EMPTY, 0);
        org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(level, actor, hand, held, amount);
        if (actor.handChanged(hand)) inv.update(hand == 0 ? inv.heldWindowSlot() : 45, held, actor.itemInHand(hand));
    }
}
