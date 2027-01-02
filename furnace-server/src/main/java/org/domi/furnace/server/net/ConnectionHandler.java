// 한 커넥션의 프로토콜 상태머신. 프레임을 받아 단계별로 해석하고 응답 패킷을 보낸다.
package org.domi.furnace.server.net;

import org.domi.furnace.api.GameVersion;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import java.util.Arrays;
import java.util.UUID;
import org.domi.furnace.api.sched.FurnaceScheduler;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.CompressionDecoder;
import org.domi.furnace.server.net.io.CompressionEncoder;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.ConnectionState;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.net.protocol.configuration.BrandPayload;
import org.domi.furnace.server.net.protocol.configuration.ConfigDisconnect;
import org.domi.furnace.server.net.protocol.configuration.ConfigTransfer;
import org.domi.furnace.server.net.protocol.configuration.CookieRequest;
import org.domi.furnace.server.net.protocol.configuration.ResourcePackPop;
import org.domi.furnace.server.net.protocol.configuration.StoreCookie;
import org.domi.furnace.server.net.protocol.configuration.FeatureFlags;
import org.domi.furnace.server.net.protocol.configuration.UpdateTags;
import org.domi.furnace.server.net.protocol.configuration.FinishConfiguration;
import org.domi.furnace.server.net.protocol.configuration.KnownPacksClientbound;
import org.domi.furnace.server.net.protocol.configuration.RegistryData;
import org.domi.furnace.server.net.protocol.handshake.Handshake;
import org.domi.furnace.server.net.protocol.play.BlockChangedAck;
import org.domi.furnace.server.net.protocol.play.ContainerClose;
import org.domi.furnace.server.net.protocol.play.ContainerSetContent;
import org.domi.furnace.server.net.protocol.play.ContainerSetData;
import org.domi.furnace.server.net.protocol.play.ContainerSetSlot;
import org.domi.furnace.server.net.protocol.play.Disconnect;
import org.domi.furnace.server.net.protocol.play.OpenScreen;
import org.domi.furnace.server.world.ChestBlockEntity;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.server.net.protocol.login.LoginDisconnect;
import org.domi.furnace.server.net.protocol.login.EncryptionRequest;
import org.domi.furnace.server.net.protocol.login.EncryptionResponse;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.net.protocol.login.LoginStart;
import org.domi.furnace.server.net.protocol.login.LoginSuccess;
import org.domi.furnace.server.net.protocol.login.SetCompression;
import org.domi.furnace.server.net.protocol.play.ChunkBatchFinished;
import org.domi.furnace.server.net.protocol.play.ChunkBatchStart;
import org.domi.furnace.server.net.protocol.play.GameEvent;
import org.domi.furnace.server.net.protocol.play.KeepAliveClientbound;
import org.domi.furnace.server.net.protocol.play.LevelChunkWithLight;
import org.domi.furnace.server.net.protocol.play.SetCenterChunk;
import org.domi.furnace.server.net.protocol.play.ChangeDifficulty;
import org.domi.furnace.server.net.protocol.play.InitializeBorder;
import org.domi.furnace.server.net.protocol.play.PlayerAbilities;
import org.domi.furnace.server.net.protocol.play.SetExperience;
import org.domi.furnace.server.net.protocol.play.SetHealth;
import org.domi.furnace.server.net.protocol.play.SetHeldSlot;
import org.domi.furnace.server.net.protocol.play.SetTime;
import org.domi.furnace.server.net.protocol.play.LoginPlay;
import org.domi.furnace.server.net.protocol.play.SetDefaultSpawnPosition;
import org.domi.furnace.server.net.protocol.play.SyncPlayerPosition;
import org.domi.furnace.server.net.protocol.status.PongResponse;
import org.domi.furnace.server.net.protocol.status.StatusResponse;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.config.Config;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason;
import org.domi.furnace.server.entity.TeleportTransition;
import org.domi.furnace.server.entity.Entity.RemovalReason;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.ChunkTrackingView;
import org.domi.furnace.server.world.SpawnPoint;
import org.domi.furnace.server.world.World;
import java.util.concurrent.atomic.AtomicBoolean;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ConnectionHandler extends SimpleChannelInboundHandler<ByteBuf> {

    private static final Logger log = LoggerFactory.getLogger(ConnectionHandler.class);
    /**
     * 클라이언트에 보내는 동기 레지스트리 — 서버가 시작 때 만든 세트(플러그인 바이옴·차원 타입, 데이터 팩·플러그인 변종·마법부여 포함).
     * 서버 없이 돌면 지금 걸린 세트(없으면 내장 1.21.1 목록).
     */
    private RegistrySet registries() {
        var core = login != null ? login.core : null;
        RegistrySet r = core != null ? core.registries() : null;
        return r != null ? r : RegistrySet.current();
    }
    private static final org.domi.furnace.server.net.registry.TagSet TAGS =
            org.domi.furnace.server.net.registry.TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt");

    private final ServerLoginContext login;
    /** 이 접속에 보낸 열쇠 — 로그인하는 사이에 서버 열쇠가 바뀌어도 보낸 것으로 푼다. */
    private java.security.KeyPair loginKeys;
    private final String serverName;
    private final int compressionThreshold;
    private final FurnaceScheduler scheduler;
    // 플레이어가 지금 있는 차원의 월드(차원 이동 때 연결 스레드가 바꾼다). 처음은 서버가 넘긴 오버월드.
    private volatile World world;
    private final EntityIdAllocator idAllocator;

    private volatile ChannelHandlerContext ctx;
    /** keep-alive 시각·기다림·도전값(Paper 접속 처리기와 같은 값 — 플러그인이 바꾸면 판정에 든다). */
    final KeepAliveState keepAlive = new KeepAliveState();
    /** 잡아 둔 판정 차례(값이 바뀌어 다시 잡으면 옛 것은 건너뛴다). 0 이면 아직 시작 전. */
    private final java.util.concurrent.atomic.AtomicInteger keepAliveGen = new java.util.concurrent.atomic.AtomicInteger();
    private volatile boolean keepAliveStarted, keepAliveKicking;

    private volatile ConnectionState state = ConnectionState.HANDSHAKE;   // volatile: 플러그인 PlayerConnection.phase() 가 다른 스레드에서 읽는다
    /** 플러그인이 보는 이 연결(접속 단계 이벤트·Player.connection() 이 같은 객체). */
    private ConnectionInfo info = new ConnectionInfo(this);   // 설정 단계로 되돌리면 새 처리기가 같은 객체를 넘겨받는다
    private boolean configureEventFired;    // AsyncPlayerConfigureEvent 는 처음 구성 때 한 번
    private volatile boolean awaitingConfigure;   // 플러그인 구성 이벤트가 끝나기를 기다리는 중(구성 keep-alive 를 보낸다)
    private static final int PROTOCOL_VERSION = GameVersion.PROTOCOL;
    private static final String VERSION_NAME = GameVersion.MINECRAFT;
    // 패킷 속도 제한(Paper packet-limiter 대응): 단계마다 토큰 버킷(기본 버스트 400개, 초당 200개 회복, ConnectionLimits). 초과 시 킥.
    // 단계가 바뀔 때 그 단계의 버킷으로 바꾼다. null 이면 이 단계는 제한 없음.
    private TokenBucket packetBucket;
    private final UseLimiter useLimiter = new UseLimiter();
    // server.properties rate-limit(바닐라 RateKickingConnection): 초당 평균 수신 패킷 수. 0 이면 없음.
    private ReceiveRateWatch rateWatch;
    private io.netty.util.concurrent.ScheduledFuture<?> rateTick;
    // 지금 단계에 허용된 시간(connection.<단계>.timeout-seconds). 단계가 바뀌면 다시 건다.
    private io.netty.util.concurrent.ScheduledFuture<?> stateDeadline;
    /** 다음 자동 저장. 끊기면 취소한다 — 이벤트 루프의 예약 줄에 남으면 나간 플레이어 전체를 저장 주기(기본 5분)만큼 붙든다. */
    private volatile io.netty.util.concurrent.ScheduledFuture<?> autosaveTimer;

    private void cancelAutosave() {
        var t = autosaveTimer;
        if (t != null) { t.cancel(false); autosaveTimer = null; }
    }
    // 이동 예산: 버스트 400블록, 초당 400블록 회복(합법적 최고 속도 약 100~200블록/초의 2배 이상). 초과 이동은 보정 텔레포트.
    private final TokenBucket moveBucket = new TokenBucket(400, 400);
    private boolean loginSuccessSent;       // Login Start 처리 후에만 Login Acknowledged 수락
    // 바닐라 ServerLoginPacketListenerImpl.State: HELLO → KEY → AUTHENTICATING → (검사) → PROTOCOL_SWITCHING
    private enum LoginPhase { HELLO, KEY, AUTHENTICATING, VERIFYING, WAITING_FOR_COOKIES, PROTOCOL_SWITCHING, ACCEPTED }
    private LoginPhase loginPhase = LoginPhase.HELLO;
    private final byte[] verifyToken = java.nio.ByteBuffer.allocate(4).putInt(new java.security.SecureRandom().nextInt()).array();
    private boolean statusHandled;
    private boolean clientAllowsListing = true;
    // 바닐라 ClientInformation 기본값(createDefault): 요청 시야 2·채팅 색 켬·텍스트 필터 끔 — 클라 정보를 받기 전에도 같은 값
    private int clientRawViewDistance = 2;
    private boolean clientChatColors = true;
    private boolean clientTextFiltering = false;
    private int clientParticleStatus = 0;
    private volatile String clientLocale = "en_us";
    private volatile int clientSkinParts, clientMainArm = 1;   // ClientInformation 의 스킨 부위·주 손(플레이어 생성 전에도 받는다)
    private int chatVisibility = org.domi.furnace.server.chat.PlayerChatState.VISIBILITY_FULL;
    private int velocityMessageId;
    /** 플러그인 로그인 질의(PlayerConnection#loginQuery)의 번호 → 기다리는 응답. */
    private final java.util.Map<Integer, java.util.concurrent.CompletableFuture<java.util.Optional<byte[]>>> loginQueries = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile java.net.InetSocketAddress forwardedAddress;   // Velocity·BungeeCord 포워딩으로 받은 실제 주소
    private org.domi.furnace.server.net.auth.BungeeForwarding.Forwarded bungeeForwarded;   // BungeeCord 핸드셰이크에서 꺼낸 UUID·속성          // 상태 요청은 연결당 1회(바닐라 ServerStatusPacketListenerImpl)
    private boolean transferred;            // 전송(intent 3)으로 들어온 연결
    private java.util.List<org.domi.furnace.server.players.GameProfile.Property> profileProperties = java.util.List.of();
    private boolean knownPacksHandled;      // Known Packs 응답은 연결당 1회(레지스트리 재전송 증폭 방지)
    private boolean finishConfigSent;       // FinishConfiguration을 보낸 뒤에만 PLAY 진입 수락
    // D-14: ack 뒤 PlayerData.load 를 플레이어 데이터 실행기(world.playerIo)에서 읽는 동안 도착한 play 패킷(id, 남은 본문). 이벤트루프 전용.
    // 읽기가 끝나면 onEnterPlay 직후 도착 순서대로 처리한다 — 동기 읽기 때와 같은 처리 순서.
    private java.util.ArrayDeque<Object[]> pendingPlayFrames;
    private String playerName;
    private UUID playerUuid;
    private Player player; // play 진입 후 생성
    // 스폰 텔레포트 게이트 ID(-1=해제). 설정 중엔 클라 이동 무시(vanilla awaitingPositionFromClient식) — 청크 로드 갭 중 떨어진 위치 수용 방지.
    // confirm이 아니라 스폰 청크 도착 후(타이머)에 해제 + 위치 재확정.
    private volatile int pendingTeleportId = -1;
    // 스폰 게이트 해제 조건: confirm 왕복과 스폰 청크 배치 전송 완료 둘 다 필요(둘 다 채널 이벤트루프에서만 갱신 — 레이스 없음).
    private boolean spawnConfirmReceived = false;
    private boolean spawnChunksDelivered = false;
    // 스폰 청크 묶음을 마무리하는 일(보내고 region 에 넣기) — 묶음을 부탁한 뒤부터 마무리할 때까지만 있다. spawnWaitCut: 기다리지 말고 바로 마무리하라는
    // 부탁을 받았다(묶음을 부탁하기 전일 수도 있다). 둘 다 연결 스레드 전용.
    private Runnable finishSpawnChunks;
    private boolean spawnWaitCut;
    /** 플레이어 인벤토리(창 칸 0..45·든 칸·커서) — play 진입 때 Player 에 넘겨 region 스레드와 함께 쓴다. */
    private final org.domi.furnace.server.entity.PlayerInventory inv = new org.domi.furnace.server.entity.PlayerInventory();
    private int nextContainerId = 1;         // 체스트 세션 id(1..100 순환, 0은 플레이어 자기 인벤 예약)
    private double spawnX, spawnY, spawnZ;
    private float spawnYaw, spawnPitch;
    // 이동 검증용(채널 이벤트루프 전용): 마지막으로 수락한 클라 위치. 스폰 좌표로 시작한다(월드 기본 스폰/저장 위치는 임의 좌표).
    // 회전·onGround도 같이 들고 있다 — 부분 패킷(회전만/위치만)이 region이 drain하기 전의 대기 값을 덮어쓰지 않도록
    // 항상 "마지막 수락 값들의 합"을 발행한다(Player.x() 등은 region이 아직 drain 안 한 옛 값일 수 있다).
    private double ix, iy, iz;
    private float iyaw, ipitch;
    private boolean ig = true;
    // 서버가 보낸 보정 텔레포트의 id(-1=없음). 보정 중엔 클라가 confirm할 때까지 위치 패킷을 무시한다(옛 위치 패킷이 연쇄 보정을 부르지 않게).
    private volatile int correctionTpId = -1;
    // 마지막으로 보낸 텔레포트 id. 스폰이 1(SPAWN_TELEPORT_ID)을 쓰고, 그 뒤 서버가 보내는 텔레포트(게이트 재고정 포함)는 모두 ++teleportId —
    // 보낸 순서대로 커진다. 게이트 해제 때 아직 1 이면 그 사이 서버 텔레포트가 없었다.
    private int teleportId = SPAWN_TELEPORT_ID;
    private static final int SPAWN_TELEPORT_ID = 1;
    // 조인·퇴장 이벤트를 부르는 중(연결 스레드 전용) — 이 동안 이 연결 스레드에서 한 텔레포트는 대기열에 넣지 않고 그 자리에서 한다.
    private boolean joinEventRunning, quitEventRunning;
    private static final double MAX_COORD = 3.0e7;   // 월드 경계 수준
    private static final double MAX_STEP = 100;       // 패킷당 허용 이동(블록) — 넘으면 되돌림
    private static final double REACH_SQ = 8 * 8;     // 블록 요청 도달 거리²(크리에이티브 5 + 여유), 눈 높이 기준
    private volatile int clientViewDistance = Config.MAX_VIEW_DISTANCE; // 클라가 ClientInformation서 요청한 view distance. 기본 최대.

    public ConnectionHandler(String serverName, int compressionThreshold, FurnaceScheduler scheduler,
                             World world, EntityIdAllocator idAllocator) {
        this(ServerLoginContext.offline(serverName), compressionThreshold, scheduler, world, idAllocator);
    }

    public ConnectionHandler(ServerLoginContext login, int compressionThreshold, FurnaceScheduler scheduler,
                             World world, EntityIdAllocator idAllocator) {
        this.login = login;
        this.serverName = login.motd;
        this.compressionThreshold = compressionThreshold;
        this.scheduler = scheduler;
        this.world = world;
        this.homeWorld = world;
        this.idAllocator = idAllocator;
    }

    // ------------------------------------------------------------------ 설정 단계로 되돌리기(Paper switchToConfig)
    // 옛 처리기는 퇴장까지 하고 StartConfiguration 을 보낸다. 확인이 오면 같은 통로에 새 처리기를 달고 물러난다(접속 한 번을 가정한 값이 많아
    // 되감지 않는다). 새 처리기는 {@link #returnToWorld} 까지 설정 단계에 머문다.

    /** 새 접속이 처음 서는 월드({@link #world} 는 차원을 옮기면 바뀐다). */
    private final World homeWorld;
    /** 설정 단계로 되돌리는 중(옛 처리기) — 받은 play 패킷은 확인 말고 버리고 타이머는 멈춘다. */
    private volatile boolean switching;
    /** StartConfiguration 을 보냈다(이벤트 루프) — 확인을 받고, play 패킷은 더 쓰지 않는다. */
    private boolean awaitingConfigAck;
    /** 확인을 받아 설정 단계에 붙들려 있다(새 처리기). */
    private volatile boolean heldInConfiguration;
    /** 설정 단계를 거쳐 다시 들어오는 처리기. */
    private boolean reconfigured;
    /** 설정 단계에 붙들린 때 알릴 곳(옛 처리기). */
    private Runnable onHeld;

    // ------------------------------------------------------------------ 접속·퇴장을 전역("주") 스레드에 맡기기
    // Paper 는 접속(placeNewPlayer)과 퇴장(removePlayerFromWorld)을 주 스레드에서 하고, 플러그인 처리기는 거기서 블록·엔티티를 동기로 만진다.
    // 이벤트 루프에서 부르면 그럴 수 없고(ThreadOwnershipException) 느린 처리기가 같은 루프의 다른 접속자까지 멈춘다. 그래서 들을 플러그인이 있으면
    // 그 일을 통째로 전역 스레드에 맡긴다. 이벤트 루프는 기다리지 않는다 — 맡긴 동안 이 연결의 "연결 스레드"는 전역 스레드이고, 그 사이 이벤트 루프에
    // 온 이 연결의 일(받은 패킷·onLoop 작업·끊김)은 모아 두었다가 돌려받은 뒤 온 순서대로 한다(전에 이벤트 루프가 처리기에 막혀 있던 때와 같은 순서).

    /** 전역 스레드에 맡겨 둔 상태인가. 이벤트 루프가 켜고 끈다. */
    private volatile boolean handedOver;
    /** 맡은 일을 지금 돌리고 있는 스레드(없으면 null). */
    private volatile Thread mainRunner;
    /** 맡긴 동안 이벤트 루프에 온 이 연결의 일. */
    private final java.util.Queue<Runnable> held = new java.util.concurrent.ConcurrentLinkedQueue<>();
    /** 맡긴 동안 속도 제한을 넘겨 끊기로 했다 — 돌려받아 끊을 때까지 받은 패킷을 버린다(이벤트 루프 전용). */
    private boolean dropInput;

    /** 지금 스레드가 이 연결의 상태(ix·player·world …)를 만져도 되는 스레드인가: 이벤트 루프, 맡긴 동안에는 맡은 전역 스레드. */
    private boolean onConnectionThread() {
        Thread r = mainRunner;
        if (r != null) return r == Thread.currentThread();
        return (!handedOver || Thread.holdsLock(handLock)) && ctx.executor().inEventLoop();
    }

    /** 맡긴 일이 아직 시작하지 않았는가. handLock 아래에서 읽고 쓴다. */
    private boolean handQueued;
    private final Object handLock = new Object();

    /**
     * {@link #onLoop} 와 같되, 부른 쪽이 결과를 막고 기다릴 수 있는 일(saveData·블록 창 열기). 맡긴 일이 아직 시작하지 않았으면 그 앞에 이벤트 루프에서 한다 —
     * 기다리는 쪽이 바로 그 일을 돌릴 전역 스레드면, 모아 두었다가는 둘이 서로를 기다린다.
     */
    private void onLoopAwaited(ChannelHandlerContext c, Runnable task) {
        c.executor().execute(() -> {
            if (!handedOver) {
                task.run();
                return;
            }
            synchronized (handLock) {
                if (handQueued) {
                    task.run();
                    return;
                }
            }
            held.add(task);
        });
    }

    /** 이 연결의 일을 연결 스레드에서 하도록 이벤트 루프 대기열에 넣는다. 차례가 왔을 때 전역 스레드에 맡겨 둔 상태면 돌려받은 뒤에 한다. */
    private void onLoop(ChannelHandlerContext c, Runnable task) {
        c.executor().execute(() -> {
            if (handedOver) held.add(task);
            else task.run();
        });
    }

    /** 이 이벤트들 가운데 듣는 플러그인이 있는가(없으면 다른 스레드로 넘길 까닭이 없다). */
    @SafeVarargs
    private final boolean anySubscriber(Class<? extends org.domi.furnace.api.event.Event>... types) {
        org.domi.furnace.server.ServerCore core = login.core;
        if (core == null) return false;
        for (var t : types) if (core.events().hasSubscribers(t)) return true;
        return false;
    }

    /**
     * 이벤트 루프에서: work 를 전역 스레드에 맡기고 곧바로 돌아온다. 끝나면 이벤트 루프에서 after(실패면 그 예외, 아니면 null)를 부르고 모아 둔 일을
     * 차례로 한다. work 가 false 면 아직 할 수 없다는 뜻 — 전역 스레드를 놓았다가 잠시 뒤 다시 부른다(그동안도 맡긴 상태).
     * 전역 스레드가 닫혔으면(종료 중) 아무것도 하지 않고 false — 부른 쪽이 그 자리에서 한다.
     */
    private boolean handToMain(ChannelHandlerContext c, java.util.function.BooleanSupplier work, java.util.function.Consumer<Throwable> after) {
        return handTo(login.core.scheduler().global()::execute, c, work, after);
    }

    /** handToMain 과 같되 (x, z) 를 가진 region 의 틱 스레드에 — 게임 중 이벤트(리스폰). 그 월드가 닫히면 이 연결의 이벤트 루프에서 한다. */
    private boolean handToRegion(ChannelHandlerContext c, World w, double x, double z, java.util.function.BooleanSupplier work,
                                 java.util.function.Consumer<Throwable> after) {
        return handTo(t -> w.runAt(x, z, new OnRegion(t, () -> c.executor().execute(t))), c, work, after);
    }

    /** region 작업. 월드가 닫혀 돌 region 이 없으면 rejected 를 대신 한다. */
    private record OnRegion(Runnable task, Runnable rejected)
            implements java.util.function.Consumer<org.domi.furnace.server.world.Region>, org.domi.furnace.server.world.Regionizer.Rejectable {
        @Override public void accept(org.domi.furnace.server.world.Region region) { task.run(); }

        @Override public void reject(Throwable why) { rejected.run(); }
    }

    /**
     * 이벤트 루프에서: 플레이어를 만지는 일을 — 그 일이 내는 이벤트를 듣는 플러그인이 있으면 플레이어가 선 region 의 틱 스레드에서(블록 용기를 여는 길과 같은
     * 스레드 — Paper 의 주 스레드 자리), 없으면 이 자리에서. 연결의 상태(ix·world …)를 만지는 일은 안 된다 — 그런 일은 {@link #handToRegion}.
     */
    @SafeVarargs
    private final void onPlayerRegion(ChannelHandlerContext c, Player p, Runnable task, Class<? extends org.domi.furnace.api.event.Event>... events) {
        if (anySubscriber(events)) world.runAt(p.x(), p.z(), new OnRegion(task, () -> onLoop(c, task)));
        else task.run();
    }

    /**
     * 이벤트 루프에서: 플러그인 채널·메시지 이벤트를 전역 스레드에서(Paper 의 주 스레드). 틱 스레드가 아닌 까닭은 순서다 — 플레이어가 메시지 사이에
     * 다른 region 으로 옮겨 가면 두 틱 스레드 사이에서 앞뒤가 바뀔 수 있지만, 전역 스레드는 하나라 온 순서대로 부른다.
     */
    @SafeVarargs
    private final void onMain(ChannelHandlerContext c, Player p, Runnable task, Class<? extends org.domi.furnace.api.event.Event>... events) {
        if (!anySubscriber(events)) return;
        try {
            login.core.scheduler().global().execute(() -> {
                if (!p.isDisconnected()) task.run();   // Paper: 끊긴 연결의 패킷은 버린다
            });
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            // 종료 중 — 부를 플러그인이 없다
        }
    }

    /** 창을 여닫는 일(InventoryOpenEvent·InventoryCloseEvent): 이 연결의 앞선 일 뒤에, {@link #onPlayerRegion} 에서. 아무 스레드에서나 부른다. */
    private void queueMenuTask(ChannelHandlerContext c, Player p, Runnable task) {
        menuTasks.add(task);
        onLoop(c, () -> onPlayerRegion(c, p, this::runMenuTasks, org.domi.furnace.api.event.inventory.InventoryOpenEvent.class,
                org.domi.furnace.api.event.inventory.InventoryCloseEvent.class));
    }

    /** 아직 돌지 않은 창 일(부른 순서). */
    private final java.util.Queue<Runnable> menuTasks = new java.util.concurrent.ConcurrentLinkedQueue<>();

    private void runMenuTasks() {
        Runnable t;
        while ((t = menuTasks.poll()) != null) {
            try {
                t.run();
            } catch (RuntimeException | Error e) {   // 하나가 던져도 나머지는 계속
                log.warn(Lang.t("net.connection-error", e.toString()), e);
            }
        }
    }

    private boolean handTo(java.util.concurrent.Executor where, ChannelHandlerContext c, java.util.function.BooleanSupplier work,
                           java.util.function.Consumer<Throwable> after) {
        synchronized (handLock) { handQueued = true; }
        handedOver = true;
        try {
            where.execute(() -> runForMain(c, work, after));
            return true;
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            synchronized (handLock) { handQueued = false; }
            handedOver = false;
            return false;
        }
    }

    /** 맡은 일을 한 번 돌리고 돌려준다(보통 전역 스레드). */
    private void runForMain(ChannelHandlerContext c, java.util.function.BooleanSupplier work, java.util.function.Consumer<Throwable> after) {
        Throwable failed = null;
        boolean done = true;
        synchronized (handLock) {
            handQueued = false;
            mainRunner = Thread.currentThread();
        }
        try {
            done = work.getAsBoolean();
        } catch (Throwable t) {
            failed = t;
        } finally {
            mainRunner = null;
        }
        if (!done) {
            synchronized (handLock) { handQueued = true; }
            java.util.concurrent.CompletableFuture.delayedExecutor(50, java.util.concurrent.TimeUnit.MILLISECONDS).execute(() -> {
                if (!handToMain(c, work, after)) runForMain(c, work, after);   // 그 사이 전역 스레드가 닫혔다(종료) — 여기서 한다
            });
            return;
        }
        final Throwable f = failed;
        Runnable back = () -> takeBack(f, after);
        try {
            c.executor().execute(back);
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            back.run();   // 이벤트 루프가 끝났다(서버 종료) — 남은 일(퇴장 처리)을 여기서 마저 한다
        }
    }

    /** 부른 자리에서 하려는 스레드가 이 연결의 상태를 넘겨받으려고 기다리는 한도. 이벤트 루프가 바쁘거나 서로 기다리면 넘는다 — 그때는 예전처럼 넘겨 두고 돌아간다. */
    private static final long BORROW_WAIT_MS = 1_000L;

    /**
     * 부른 스레드(전역 스레드)에서 이 연결의 상태를 잠깐 넘겨받아 work 를 하고 돌려준다 — Paper 처럼 부른 자리에서 끝나야 하는 일(되살리기·내보내기).
     * {@link #handToMain} 과 방향만 반대다: 이벤트 루프가 맡겨 주고(그동안 온 일은 모아 둔다) 이 스레드가 하고 돌려준다. 이미 다른 스레드가 맡고 있거나
     * 한도 안에 못 받으면 아무것도 하지 않고 거짓. work 의 예외는 부른 쪽으로 나간다.
     */
    private boolean runHere(ChannelHandlerContext c, Runnable work) {
        Thread me = Thread.currentThread();
        if (mainRunner == me) {   // 맡은 일 안에서 다시 불렀다(이벤트 처리기 안)
            work.run();
            return true;
        }
        if (c.executor().inEventLoop()) {
            if (handedOver) return false;
            work.run();
            return true;
        }
        final int waiting = 0, granted = 1, refused = 2;
        var state = new java.util.concurrent.atomic.AtomicInteger(waiting);
        var answered = new java.util.concurrent.CountDownLatch(1);
        try {
            c.executor().execute(() -> {
                if (!handedOver && state.compareAndSet(waiting, granted)) {
                    mainRunner = me;
                    handedOver = true;
                } else {
                    state.compareAndSet(waiting, refused);
                }
                answered.countDown();
            });
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            return false;   // 이벤트 루프가 끝났다(서버 종료)
        }
        try {
            if (!answered.await(BORROW_WAIT_MS, java.util.concurrent.TimeUnit.MILLISECONDS) && state.compareAndSet(waiting, refused)) return false;
            if (state.get() == granted) answered.await();   // 막 받았다 — 표시가 다 바뀔 때까지
        } catch (InterruptedException e) {
            me.interrupt();
            if (state.compareAndSet(waiting, refused)) return false;
        }
        if (state.get() != granted) return false;
        try {
            work.run();
        } finally {
            mainRunner = null;
            Runnable back = () -> takeBack(null, none -> { });
            try {
                c.executor().execute(back);
            } catch (java.util.concurrent.RejectedExecutionException closed) {
                back.run();
            }
        }
        return true;
    }

    private void takeBack(Throwable failed, java.util.function.Consumer<Throwable> after) {
        handedOver = false;
        try {
            after.accept(failed);
        } finally {
            Runnable r;
            while (!handedOver && (r = held.poll()) != null) {   // 모아 둔 일이 다시 맡기면(접속 중 끊김 → 퇴장) 나머지는 그 뒤에
                try {
                    r.run();
                } catch (Throwable t) {   // 이벤트 루프 작업 하나가 던진 것처럼 — 나머지는 계속
                    log.warn(Lang.t("net.connection-error", t.toString()), t);
                }
            }
        }
    }

    /** 받은 패킷 하나를 속도 제한에 센다. 넘었으면 끊고 거짓. 모든 단계에 건다 — 로그인 전 단계에서 무제한으로 패킷을 처리하지 않게(바닐라 클라는 이 단계에 몇 개만 보낸다). */
    private boolean countReceived(ChannelHandlerContext ctx) {
        if (rateWatch != null) rateWatch.onPacket();
        if (packetBucket == null || packetBucket.tryAcquire(1)) return true;
        log.warn(Lang.t("net.rate-exceeded", loggableAddress(ctx), state));
        dropInput = handedOver;
        kick(ctx, org.domi.furnace.server.config.PaperSettings.message(
                org.domi.furnace.server.config.PaperSettings.current().tooManyPacketsMessage(), Text.text("Too many packets")), org.domi.furnace.api.net.QuitReason.ERRONEOUS_STATE);
        return false;
    }

    private java.util.Map<Integer, TokenBucket> ruleBuckets;

    /** limits.packet-overrides 의 그 패킷 제한. 넘었으면 거짓(kick 규칙이면 끊기까지 한다). */
    private boolean allowedByRule(ChannelHandlerContext ctx, int packetId, ConnectionLimits.PacketRule rule) {
        if (rule == null) return true;
        if (ruleBuckets == null) ruleBuckets = new java.util.HashMap<>();
        var bucket = ruleBuckets.computeIfAbsent(packetId, id -> new TokenBucket(Math.max(1, rule.rate() * rule.interval()), rule.rate()));
        if (bucket.tryAcquire(1)) return true;
        if (rule.kick()) {
            log.warn(Lang.t("net.rate-exceeded", loggableAddress(ctx), state));
            dropInput = handedOver;
            kick(ctx, org.domi.furnace.server.config.PaperSettings.message(
                org.domi.furnace.server.config.PaperSettings.current().tooManyPacketsMessage(), Text.text("Too many packets")), org.domi.furnace.api.net.QuitReason.ERRONEOUS_STATE);
        }
        return false;
    }

    // 이벤트 루프 전용. 한도는 접속 설정에서 온다(0 = 끔)
    private TokenBucket byteBucket, tabBucket, recipeBucket;
    private boolean bookEdited;
    private long lastBookEdit;

    /** 압축을 푼 패킷의 바이트를 센다. 패킷 수만 세면 작게 압축한 큰 패킷이 이벤트 루프와 보관 줄을 채운다. 넘었으면 끊고 거짓. */
    private boolean countBytes(ChannelHandlerContext ctx, int bytes) {
        int rate = limits().bytesPerSecond();
        if (rate <= 0) return true;
        if (byteBucket == null) byteBucket = new TokenBucket(limits().bytesBurst(), rate);
        if (byteBucket.tryAcquire(bytes)) return true;
        log.warn(Lang.t("net.bytes-exceeded", loggableAddress(ctx), state));
        dropInput = handedOver;
        kick(ctx, org.domi.furnace.server.config.PaperSettings.message(
                org.domi.furnace.server.config.PaperSettings.current().tooManyPacketsMessage(), Text.text("Too many packets")), org.domi.furnace.api.net.QuitReason.ERRONEOUS_STATE);
        return false;
    }

    /** Paper 의 요청 도배 제한: {@code limit} 개까지 모아 받고 틱마다 하나씩 준다. 넘었으면 disconnect.spam 으로 끊는다. */
    private void kickSpam(ChannelHandlerContext ctx) {
        kickWithCause(ctx, Text.translatable("disconnect.spam"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.SPAM);
    }

    /** Paper handleCustomCommandSuggestions 의 앞 검사: 관리자가 아닌데 요청이 너무 잦거나, 첫 낱말이 64자를 넘으면 끊는다. */
    private boolean allowSuggestion(ChannelHandlerContext ctx, String text) {
        int limit = limits().tabSpam();
        if (limit <= 0) return true;
        if (tabBucket == null) tabBucket = new TokenBucket(limit, 20);
        if (!tabBucket.tryAcquire(1) && (player == null || !hasPermission(player, 1)) || firstWordTooLong(text)) {
            kickSpam(ctx);
            return false;
        }
        return true;
    }

    static boolean firstWordTooLong(String text) {
        if (text.length() <= 64) return false;
        int space = text.indexOf(' ');
        return space < 0 || space >= 64;
    }

    /** 플러그인이 통로에 끼어든 접속 — 받은 패킷은 플러그인에 보이기 전에 {@link #admit} 이 센다(이벤트 루프 전용). */
    private boolean countedBefore;

    /** 서버가 쓴 마지막 패킷을 플러그인이 버렸다(이벤트 루프 전용). */
    private boolean lastDropped;

    // 아래 넷은 WireAccess 가 부른다

    ConnectionState stage() { return state; }

    boolean admit() {
        countedBefore = true;
        return !closing && !dropInput && countReceived(ctx);
    }

    boolean defer(Runnable task) {
        if (!handedOver) return false;
        held.add(task);
        return true;
    }

    void dropped() { lastDropped = true; }

    /** 플러그인이 로그인 인사를 가로채 이 프로필로 잇는다({@code WireInternals.verify}). 연결 스레드. */
    void verifyAs(org.domi.furnace.server.players.GameProfile profile, java.net.SocketAddress from) {
        if (closing || dropInput || ctx == null || state != ConnectionState.LOGIN || loginPhase != LoginPhase.HELLO) return;
        if (from instanceof java.net.InetSocketAddress isa && !isa.equals(ctx.channel().remoteAddress())) forwardedAddress = isa;
        startVerifying(ctx, profile);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, ByteBuf frame) {
        this.ctx = ctx;
        if (closing || dropInput) return;   // 바닐라 setReadOnly: 끊기로 한 뒤 들어온 패킷은 처리하지 않는다
        int packetId = Types.readVarInt(frame);
        if (!countedBefore && !countReceived(ctx) || !countBytes(ctx, frame.readableBytes())) return;
        if (state == ConnectionState.PLAY && player == null && pendingPlayFrames == null && kickReason != null) return;   // 생성 거부로 닫는 중 — 플레이어 없는 플레이 패킷은 버린다
        if (pendingPlayFrames != null) {   // 플레이어 데이터 읽는 중 — 들어온 순서대로 보관
            pendingPlayFrames.add(new Object[]{packetId, frame.retain()});
            return;
        }
        if (handedOver) {   // 다른 스레드가 이 연결의 일을 하는 중(리스폰 …) — 돌려받은 뒤 온 순서대로
            frame.retain();
            held.add(() -> {
                try {
                    if (!closing && !dropInput) dispatch(ctx, packetId, frame);
                } catch (Throwable t) {
                    exceptionCaught(ctx, t);
                } finally {
                    frame.release();
                }
            });
            return;
        }
        dispatch(ctx, packetId, frame);
    }

    private void dispatch(ChannelHandlerContext ctx, int packetId, ByteBuf frame) {
        if (switching) {   // Paper shouldHandleMessage: 설정 확인만 받는다
            if (awaitingConfigAck && packetId == PacketIds.PLAY_SERVERBOUND_CONFIGURATION_ACKNOWLEDGED) holdInConfiguration(ctx);
            return;
        }
        switch (state) {
            case HANDSHAKE -> handleHandshake(ctx, packetId, frame);
            case STATUS -> handleStatus(ctx, packetId, frame);
            case LOGIN -> handleLogin(ctx, packetId, frame);
            case CONFIGURATION -> handleConfiguration(ctx, packetId, frame);
            case PLAY -> dispatchPlay(ctx, packetId, frame, false);
            default -> log.debug("미처리 패킷: state={}, id=0x{}", state, Integer.toHexString(packetId));
        }
        if (state != frameLimitState) applyStateLimits(ctx);
    }

    /** play 패킷: 플러그인 패킷 리스너(붙어 있으면)를 거친 뒤 처리한다 — 취소면 버리고, 바뀌었으면 바뀐 프레임을 처리한다. */
    private void dispatchPlay(ChannelHandlerContext ctx, int packetId, ByteBuf frame, boolean fromPlugin) {
        var rules = limits().packetRules();
        if (!fromPlugin && !rules.isEmpty() && !allowedByRule(ctx, packetId, rules.get(packetId))) return;
        PacketTap tap = ctx.channel().attr(PacketTap.KEY).get();
        if (tap == null) {
            handlePlay(ctx, packetId, frame);
            return;
        }
        ByteBuf r;
        inboundListeners++;
        try {
            r = tap.inbound(packetId, frame, fromPlugin);
        } finally {
            inboundListeners--;
        }
        if (r == null) return;
        if (r == frame) {
            handlePlay(ctx, packetId, frame);
            return;
        }
        try {
            handlePlay(ctx, Types.readVarInt(r), r);
        } finally {
            r.release();
        }
    }

    /**
     * 플러그인이 넣은 클라이언트→서버 패킷(PacketService.receive). 이벤트 루프에서 진짜 패킷과 똑같이 처리한다(검사 포함).
     * frame 은 [VarInt id][본문]이고 이 메서드가 release 한다. play 단계가 아니면 버린다. 처리 중 예외는 연결을 끊지 않고 기록만 한다.
     */
    public void injectPlay(ByteBuf frame, boolean silent) {
        ChannelHandlerContext c = this.ctx;
        if (c == null) {
            frame.release();
            return;
        }
        Runnable task = () -> {
            try {
                if (state != ConnectionState.PLAY || player == null || pendingPlayFrames != null || !c.channel().isActive()) return;
                int id = Types.readVarInt(frame);
                if (silent) handlePlay(c, id, frame);
                else dispatchPlay(c, id, frame, true);
            } catch (RuntimeException e) {
                log.warn(Lang.t("net.plugin-packet-failed", e.toString()));
            } finally {
                frame.release();
            }
        };
        // 이 연결의 받는 패킷 리스너 안(이벤트 루프)에서 넣은 것은 그 자리에서 — 지금 패킷과 같은 읽기의 뒤 패킷보다 먼저 처리된다
        // (Paper 에서 ProtocolLib receiveClientPacket·바꾼 패킷이 그 자리에서 읽히는 것과 같다, PR #389 검토 R2). 깊이는 끝없는 되넣기를 막는다.
        if (inboundListeners > 0 && inboundListeners < MAX_INLINE_INJECT_DEPTH && c.executor().inEventLoop()) {
            task.run();
            return;
        }
        try {
            onLoop(c, task);
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            frame.release();
        }
    }

    /** 받는 패킷 리스너가 도는 중인 깊이(이벤트 루프에서만 바뀐다). */
    private int inboundListeners;

    /** 리스너 안에서 넣은 패킷을 그 자리에서 처리하는 깊이 상한(넘으면 예전처럼 줄 끝에). */
    static final int MAX_INLINE_INJECT_DEPTH = 8;

    // 단계별 프레임 상한(1.21.1 기준). 핸드셰이크: id(1) + 프로토콜 VarInt(5) + 주소 문자열(255자 → 최대 765B + 길이 3)
    // + 포트(2) + 다음 단계 VarInt(5) = 781B. 상태: 요청(id 만)·핑(id + long) = 9B. 로그인·구성은 바닐라가 받는 가장 큰 패킷,
    // 플레이는 바닐라 21비트 프레임(2 MiB). 값은 ConnectionLimits(connection.<단계>.max-frame-bytes)에서 바꿀 수 있다.
    static final int HANDSHAKE_FRAME_MAX = 1024;
    // BungeeCord 레거시 포워딩을 켜면 주소 칸이 Short.MAX_VALUE 자(최대 3B/자 + 길이 3)까지 늘어난다: 1 + 5 + 98304 + 2 + 5.
    static final int FORWARDED_HANDSHAKE_FRAME_MAX = 1 + 5 + (3 + Short.MAX_VALUE * 3) + 2 + 5;
    static final int STATUS_FRAME_MAX = 64;
    private ConnectionState frameLimitState;

    /** 기본 설정에서 이 단계가 받는 프레임 최대 길이. */
    static int frameLimit(ConnectionState s) {
        return ConnectionLimits.DEFAULT.of(s).maxFrameBytes();
    }

    private ConnectionLimits limits() { return login.limits; }

    /** 단계가 바뀔 때마다 부른다: 프레임 상한·패킷 속도 버킷·단계 시간 제한을 새 단계 것으로 바꾼다. */
    private void applyStateLimits(ChannelHandlerContext ctx) {
        frameLimitState = state;
        ConnectionLimits.StateLimits sl = limits().of(state);
        org.domi.furnace.server.net.io.FrameDecoder fd = ctx.pipeline().get(org.domi.furnace.server.net.io.FrameDecoder.class);
        if (fd != null) {
            int max = sl.maxFrameBytes();
            if (state == ConnectionState.HANDSHAKE && login.bungeecord) max = Math.max(max, FORWARDED_HANDSHAKE_FRAME_MAX);
            fd.maxLength(max);
        }
        packetBucket = sl.packetsPerSecond() > 0 ? new TokenBucket(sl.packetsBurst(), sl.packetsPerSecond()) : null;
        if (stateDeadline != null) { stateDeadline.cancel(false); stateDeadline = null; }
        if (sl.timeoutSeconds() > 0 && ctx.channel().isActive() && !heldInConfiguration) {   // 붙들어 둔 연결은 keep-alive 응답(읽기 시간 초과)만 본다
            ConnectionState armed = state;
            stateDeadline = ctx.executor().schedule(() -> {
                // 이미 끊긴 연결(밴·포워딩 거절 등)에 사유를 한 번 더 찍지 않는다
                if (!ctx.channel().isActive() || state != armed) return;
                if (armed == ConnectionState.LOGIN) {
                    // 바닐라: 로그인 단계 600틱(30초) 안에 끝나지 않으면 끊는다.
                    markQuit(org.domi.furnace.api.net.QuitReason.TIMED_OUT);
                    disconnect(ctx, Text.translatable("multiplayer.disconnect.slow_login"));
                } else {
                    log.debug("{} 단계 시간 초과({}초), 연결 종료: {}", armed, sl.timeoutSeconds(), loggableAddress(ctx));
                    kick(ctx, Text.translatable("disconnect.timeout"), org.domi.furnace.api.net.QuitReason.TIMED_OUT);   // 구성·로그인 단계 시한 — Paper 도 이벤트 없이
                }
            }, sl.timeoutSeconds(), java.util.concurrent.TimeUnit.SECONDS);
        }
    }

    private void startRateWatch(ChannelHandlerContext ctx) {
        int limit = limits().vanillaRateLimit();
        if (limit <= 0 || rateWatch != null || driven) return;
        ReceiveRateWatch watch = new ReceiveRateWatch(limit);
        rateWatch = watch;
        rateTick = ctx.executor().scheduleAtFixedRate(() -> {
            if (watch.tickSecond()) {
                log.warn("Player exceeded rate-limit (sent {} packets per second)", watch.average());
                rateTick.cancel(false);
                kick(ctx, Text.translatable("disconnect.exceeded_packet_rate"));
            }
        }, 1, 1, java.util.concurrent.TimeUnit.SECONDS);
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) {
        this.ctx = ctx;
        ctx.channel().attr(WireAccess.HANDLER).set(this);
        applyStateLimits(ctx);
        startRateWatch(ctx);
    }

    private void handleHandshake(ChannelHandlerContext ctx, int packetId, ByteBuf frame) {
        if (packetId != Handshake.ID) {
            closeFlushed(ctx);
            return;
        }
        Handshake hs = Handshake.read(frame, login.bungeecord ? Handshake.MAX_FORWARDED_ADDRESS : Handshake.MAX_ADDRESS);
        info.hostname = ConnectionInfo.hostnameOf(hs.serverAddress());
        info.hostPort = hs.serverPort();
        info.protocolVersion = hs.protocolVersion();
        // 바닐라 ServerHandshakePacketListenerImpl
        switch (hs.nextState()) {
            case 1 -> {
                state = ConnectionState.STATUS;
                // enable-status=false 면 응답하지 않고 끊는다(Ignoring status request). 상태 조회는 버전과 무관하게 허용.
                if (!login.enableStatus) closeFlushed(ctx);
            }
            case 2 -> beginLogin(ctx, hs, false);
            case 3 -> {
                state = ConnectionState.LOGIN;
                if (!login.acceptsTransfers) {
                    disconnect(ctx, Text.translatable("multiplayer.disconnect.transfers_disabled"));
                } else {
                    beginLogin(ctx, hs, true);
                }
            }
            default -> closeFlushed(ctx);
        }
    }

    private void beginLogin(ChannelHandlerContext ctx, Handshake hs, boolean transfer) {
        state = ConnectionState.LOGIN;
        // Paper: 버전·포워딩 검사보다 먼저. 프록시(Velocity·BungeeCord) 뒤에서는 모두 같은 주소라 제한하지 않는다(CraftServer#getConnectionThrottle = -1)
        if (!login.bungeecord && login.velocity == null && clientAddress(ctx) instanceof java.net.InetSocketAddress isa
                && login.throttle.tooSoon(isa.getAddress(), System.currentTimeMillis(), login.limits().reconnectThrottle())) {
            disconnect(ctx, org.domi.furnace.server.config.PaperSettings.message(org.domi.furnace.server.config.PaperSettings.current().throttleMessage(), Text.text(ReconnectThrottle.KICK)));
            return;
        }
        transferred = transfer;
        info.transferred = transfer;
        int protocolVersion = hs.protocolVersion();
        if (protocolVersion != PROTOCOL_VERSION) {
            disconnect(ctx, org.domi.furnace.server.config.PaperSettings.current().outdatedText(protocolVersion, PROTOCOL_VERSION, VERSION_NAME));
            return;
        }
        // Spigot ServerHandshakePacketListenerImpl.beginLogin: 버전 검사 뒤 주소 칸의 레거시 포워딩을 읽는다.
        if (login.bungeecord) {
            var fwd = org.domi.furnace.server.net.auth.BungeeForwarding.parse(hs.serverAddress());
            if (fwd == null) {
                disconnect(ctx, Text.text(login.proxyRequiredMessageOr(org.domi.furnace.server.net.auth.BungeeForwarding.NOT_FORWARDED)));
                return;
            }
            int port = ctx.channel().remoteAddress() instanceof java.net.InetSocketAddress isa ? isa.getPort() : 0;
            forwardedAddress = new java.net.InetSocketAddress(fwd.address(), port);
            bungeeForwarded = fwd;
        } else if (org.domi.furnace.server.net.auth.BungeeForwarding.looksForwarded(hs.serverAddress())) {
            disconnect(ctx, Text.text(org.domi.furnace.server.net.auth.BungeeForwarding.UNEXPECTED_FORWARD));
            return;
        }
        // 플러그인 PlayerHandshakeEvent: 버전·포워딩 검사를 통과한 로그인 연결만(상태 조회는 ServerListPingEvent). 구독자 없으면 객체도 안 만든다.
        org.domi.furnace.server.ServerCore core = login.core;
        if (core != null && core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerHandshakeEvent.class)) {
            var ev = core.events().call(new org.domi.furnace.api.event.player.PlayerHandshakeEvent(info, hs.serverAddress(),
                    ctx.channel().remoteAddress() instanceof java.net.InetSocketAddress ra && ra.getAddress() != null ? ra.getAddress().getHostAddress() : null));
            if (ev.isCancelled()) {
                disconnect(ctx, ev.kickMessage());
                return;
            }
        }
    }

    private void handleStatus(ChannelHandlerContext ctx, int packetId, ByteBuf frame) {
        switch (packetId) {
            case PacketIds.STATUS_SERVERBOUND_STATUS_REQUEST -> { // Status Request — 연결당 한 번(두 번째는 "Status request has been handled" 로 종료)
                if (statusHandled) { closeFlushed(ctx); return; }
                statusHandled = true;
                java.util.List<org.domi.furnace.server.players.GameProfile> online = new java.util.ArrayList<>();
                java.util.List<Boolean> listing = new java.util.ArrayList<>();
                for (Player p : world.onlinePlayers()) {
                    if (p.isDisconnected()) continue;
                    online.add(new org.domi.furnace.server.players.GameProfile(p.profile().id(), p.name()));   // 바닐라 상태 sample: getGameProfile
                    listing.add(p.allowsListing());
                }
                java.net.InetAddress addr = clientAddress(ctx) instanceof java.net.InetSocketAddress isa ? isa.getAddress() : null;
                var json = login.statusJson(online, listing, pluginEvents(),
                        new org.domi.furnace.server.plugin.GameEvents.StatusRequest(addr, info.hostname, info.hostPort, info.protocolVersion));   // 플러그인 ServerListPingEvent
                if (json == null) { closeFlushed(ctx); return; }   // 처리기가 취소: 응답 없이 닫는다(Paper)
                send(ctx, new StatusResponse(json));
            }
            case PacketIds.STATUS_SERVERBOUND_PING_REQUEST -> { // Ping Request → Pong 후 종료(바닐라)
                ByteBuf buf = ctx.alloc().buffer();
                Types.writeVarInt(buf, PongResponse.ID);
                new PongResponse(frame.readLong()).write(buf);
                ctx.writeAndFlush(buf).addListener(io.netty.channel.ChannelFutureListener.CLOSE);
            }
            default -> closeFlushed(ctx);
        }
    }

    private void handleLogin(ChannelHandlerContext ctx, int packetId, ByteBuf frame) {
        switch (packetId) {
            case PacketIds.LOGIN_SERVERBOUND_HELLO -> { // Login Start(Hello)
                if (loginPhase != LoginPhase.HELLO) { protocolError(ctx, "Unexpected hello packet"); return; }
                LoginStart start = LoginStart.read(frame);
                if (org.domi.furnace.server.config.PaperSettings.current().usernameValidation() && !isValidPlayerName(start.name())) { protocolError(ctx, "Invalid characters in username"); return; }
                this.playerName = start.name();
                info.name = start.name();
                if (login.velocity != null) {
                    // Paper: 프록시에게 실제 주소·프로필을 묻는다(암호화·세션 인증 생략).
                    loginPhase = LoginPhase.KEY;
                    velocityMessageId = java.util.concurrent.ThreadLocalRandom.current().nextInt();
                    send(ctx, new org.domi.furnace.server.net.protocol.login.LoginPluginRequest(velocityMessageId,
                            org.domi.furnace.server.net.auth.VelocityForwarding.PLAYER_INFO_CHANNEL,
                            new byte[]{org.domi.furnace.server.net.auth.VelocityForwarding.MAX_SUPPORTED_FORWARDING_VERSION}));
                } else if (login.onlineMode) {
                    loginPhase = LoginPhase.KEY;
                    loginKeys = login.keyPair;
                    send(ctx, new EncryptionRequest("", loginKeys.getPublic().getEncoded(), verifyToken, true));
                } else if (bungeeForwarded != null) {
                    // Spigot initUUID: 이름은 클라이언트가 보낸 것, UUID·속성은 프록시가 알려 준 것.
                    startVerifying(ctx, new org.domi.furnace.server.players.GameProfile(bungeeForwarded.uuid(), playerName,
                            bungeeForwarded.properties()));
                } else {
                    startVerifying(ctx, org.domi.furnace.server.players.GameProfile.offline(playerName));
                }
            }
            case PacketIds.LOGIN_SERVERBOUND_KEY -> handleEncryptionResponse(ctx, frame);
            case PacketIds.LOGIN_SERVERBOUND_CUSTOM_QUERY_ANSWER -> handleCustomQueryAnswer(ctx, frame);
            case PacketIds.LOGIN_SERVERBOUND_COOKIE_RESPONSE -> { // Cookie Response: PlayerAdmitEvent 처리기가 요청한 것만 받는다
                if (loginPhase != LoginPhase.WAITING_FOR_COOKIES || !handleCookieResponse(ctx, frame)) {
                    disconnect(ctx, Text.translatable("multiplayer.disconnect.unexpected_query_response"));
                } else if (pendingCookies.isEmpty() && !closing) {
                    loginPhase = LoginPhase.VERIFYING;
                    acceptLogin(ctx, loginProfile);
                }
            }
            case PacketIds.LOGIN_SERVERBOUND_LOGIN_ACKNOWLEDGED -> { // Login Acknowledged
                if (loginPhase != LoginPhase.PROTOCOL_SWITCHING) { protocolError(ctx, "Unexpected login acknowledgement packet"); return; }
                loginPhase = LoginPhase.ACCEPTED;
                state = ConnectionState.CONFIGURATION;
                if (!anySubscriber(org.domi.furnace.api.event.player.PlayerLinksSendEvent.class)
                        || !handToMain(ctx, () -> { onEnterConfiguration(ctx); return true; }, t -> { if (t != null) exceptionCaught(ctx, t); })) onEnterConfiguration(ctx);
            }
            default -> closeFlushed(ctx);
        }
    }

    // ------------------------------------------------------------------ 채팅(바닐라 ServerGamePacketListenerImpl)

    private static boolean isChatMessageIllegal(String s) { return org.domi.furnace.server.chat.ChatCharacters.isChatMessageIllegal(s); }

    /**
     * 바닐라 tryHandleChat: 금지 문자면 끊고, 채팅을 숨긴 설정이면 알리고, 아니면 이 연결의 채팅 사슬(T-035)에 넣는다.
     * 넣기(enqueue)는 사슬의 append·appendGlobal 중 하나 — 채팅은 채팅 실행기에서, 명령은 전역 스레드에서 돈다. 한 연결 안의
     * 채팅·명령·세션 갱신은 도착 순서대로 하나씩 끝난다(Paper: 채팅은 비동기 채팅 스레드, 명령은 주 스레드).
     */
    private void tryHandleChat(String message, java.util.function.Predicate<org.domi.furnace.server.chat.ChatChain> enqueue) {
        Player p = player;
        if (isChatMessageIllegal(message)) {
            kickWithCause(ctx, Text.translatable("multiplayer.disconnect.illegal_characters"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.ILLEGAL_CHARACTERS);
        } else if (p.chat().visibility() == org.domi.furnace.server.chat.PlayerChatState.VISIBILITY_HIDDEN) {
            p.send(new org.domi.furnace.server.net.protocol.play.SystemChat(Text.translatable("chat.disabled.options").color(org.domi.furnace.api.text.NamedTextColor.RED), false));
        } else {
            p.resetLastActionTime();   // 바닐라 resetLastActionTime — 채팅·명령도 "행동"
            if (!enqueue.test(p.chat().chain())) chatChainOverflow(p);
        }
    }

    /** 넘침 킥을 이미 넘겼다(루프에서만 읽고 쓴다) — 이미 읽힌 뒤 패킷마다 경고·킥 이벤트를 또 내지 않게. */
    private boolean chatChainOverflowKicked;

    /** 채팅 사슬이 넘쳤다(처리기가 막힌 채 수백 개를 보냄) — 바닐라 스팸 킥과 같은 사유로, 킥 이벤트는 전역에서 한 번만. */
    private void chatChainOverflow(Player p) {
        if (chatChainOverflowKicked) return;
        chatChainOverflowKicked = true;
        log.warn(Lang.t("net.chat-backlog", p.name(), org.domi.furnace.server.chat.ChatChain.MAX_PENDING));
        login.core.kickOnGlobal(p, Text.translatable("disconnect.spam"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.SPAM);
    }

    /** Paper detectRateSpam(글 — 명령이면 '/' 부터). */
    private Runnable detectRateSpam(String message) {
        Player p = player;
        org.domi.furnace.server.ServerCore core = login.core;
        return () -> core.detectRateSpam(p, message);   // 채팅 스레드에서 불릴 수 있다 — 킥 이벤트는 전역에서(Paper disconnectAsync)
    }

    private java.util.Optional<org.domi.furnace.server.chat.LastSeenMessages> unpackAndApplyLastSeen(
            org.domi.furnace.server.chat.LastSeenMessages.Update update) {
        var r = player.chat().lastSeen.applyUpdate(update);
        if (r.isEmpty()) {
            log.warn("Failed to validate message acknowledgements from {}", player.name());
            kickWithCause(ctx, Text.translatable("multiplayer.disconnect.chat_validation_failed"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.CHAT_VALIDATION_FAILED);
        }
        return r;
    }

    private void handleChatAck(int offset) {
        Player p = player;
        if (p == null) return;
        if (!p.chat().lastSeen.applyOffset(offset)) {
            log.warn("Failed to validate message acknowledgements from {}", p.name());
            kickWithCause(ctx, Text.translatable("multiplayer.disconnect.chat_validation_failed"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.CHAT_VALIDATION_FAILED);
        }
    }

    private void handleMessageDecodeFailure(org.domi.furnace.server.chat.SignedMessageChain.DecodeException e) {
        log.warn("Failed to update secure chat state for {}: '{}'", player.name(), e.component().getString());
        player.sendSystemMessage(Text.empty().append(e.component()).color(org.domi.furnace.api.text.NamedTextColor.RED), false);
    }

    /** chat.strict-order=false 로 체인에 이어 붙인 순서 어긋난 메시지·명령은 여기서 버린다(알림만 보낸다). */
    private boolean dropIfOutOfOrder() {
        if (!player.chat().decoder().consumeOutOfOrder()) return false;
        handleMessageDecodeFailure(new org.domi.furnace.server.chat.SignedMessageChain.DecodeException(
                org.domi.furnace.server.chat.SignedMessageChain.DecodeException.OUT_OF_ORDER_CHAT));
        return true;
    }

    private void handleChat(ByteBuf frame) {
        Player p = player;
        org.domi.furnace.server.ServerCore core = login.core;
        if (p == null || core == null) return;
        String message = Types.readString(frame, limits().chatLength());
        java.time.Instant timeStamp = java.time.Instant.ofEpochMilli(frame.readLong());
        long salt = frame.readLong();
        org.domi.furnace.server.chat.MessageSignature signature =
                frame.readBoolean() ? org.domi.furnace.server.chat.MessageSignature.read(frame) : null;
        var update = org.domi.furnace.server.chat.LastSeenMessages.Update.read(frame);
        var lastSeen = unpackAndApplyLastSeen(update);
        if (lastSeen.isEmpty()) return;
        Runnable spam = detectRateSpam(message);
        // 채팅 실행기 스레드에서: 서명 풀기 → AsyncChatEvent → 방송. 처리기가 막혀도 전역 틱은 멈추지 않는다(T-035).
        tryHandleChat(message, chain -> chain.appendThen(() -> {
            org.domi.furnace.server.chat.PlayerChatMessage msg;
            try {
                msg = p.chat().decoder().unpack(signature,
                        new org.domi.furnace.server.chat.SignedMessageBody(message, timeStamp, salt, lastSeen.get()));
            } catch (org.domi.furnace.server.chat.SignedMessageChain.DecodeException e) {
                handleMessageDecodeFailure(e);
                return null;
            }
            if (dropIfOutOfOrder()) return null;
            return deliverChat(core, p, msg, message, spam);
        }));
    }

    /** 바닐라 handleChatSessionUpdate: 키가 바뀌었으면 Mojang 서비스 키로 검증하고 세션을 바꾼 뒤 모두에게 알린다. */
    private void handleChatSessionUpdate(org.domi.furnace.server.chat.RemoteChatSession.Data data) {
        Player p = player;
        org.domi.furnace.server.ServerCore core = login.core;
        if (p == null || core == null) return;
        var old = p.chat().session();
        var oldKey = old != null ? old.profilePublicKey().data() : null;
        var newKey = data.profilePublicKey();
        if (java.util.Objects.equals(oldKey, newKey)) return;
        if (oldKey != null && newKey.expiresAt().isBefore(oldKey.expiresAt())) {
            kickWithCause(ctx, org.domi.furnace.server.chat.ProfilePublicKey.EXPIRED_PROFILE_PUBLIC_KEY, org.domi.furnace.api.event.player.PlayerKickEvent.Cause.EXPIRED_PROFILE_PUBLIC_KEY);
            return;
        }
        var validator = core.servicesKeys().profileKeySignatureValidator();
        if (validator == null) {
            log.warn("Ignoring chat session from {} due to missing Services public key", p.name());
            return;
        }
        try {
            var session = data.validate(p.profile().id(), validator);   // 키 검증만 프로필 id(Paper handleChatSessionUpdate) — 디코더·INITIALIZE_CHAT 는 엔티티 UUID
            // 채팅 사슬에서(전역 스레드) — 앞서 온 채팅은 옛 세션으로, 뒤에 온 채팅은 새 세션으로 풀린다(T-035)
            boolean queued = p.chat().chain().appendGlobal(core.scheduler().global(), () -> {
                p.chat().decodeWith(session);
                core.announceChatSession(p, session);
            });
            if (!queued) chatChainOverflow(p);
        } catch (org.domi.furnace.server.chat.ProfilePublicKey.ValidationException e) {
            log.error("Failed to validate profile key: {}", e.getMessage());
            kickWithCause(ctx, e.component(), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.INVALID_PUBLIC_KEY_SIGNATURE);
        }
    }

    /**
     * 풀어낸(또는 플러그인이 만든 서명 없는) 채팅 메시지를 처리해 방송한다: 입력 가로채기 → 꾸밈 → AsyncChatEvent → 방송.
     * 패킷 처리와 {@link #chatAsPlayer}(Paper CraftPlayer.chat)가 같이 쓴다. detectSpam 은 처리 끝에 부른다(플러그인 채팅은 아무것도 안 함).
     */
    private static java.util.concurrent.CompletableFuture<?> deliverChat(org.domi.furnace.server.ServerCore core, Player p,
            org.domi.furnace.server.chat.PlayerChatMessage msg, String message, Runnable detectSpam) {
        // 플러그인이 이 플레이어의 채팅 입력을 가로챘다(Bukkit Conversation) — CraftBukkit chat() 처럼 채팅 이벤트·방송 없이,
        // 주 스레드(전역)에서 넘긴다(CraftBukkit processQueue). 사슬은 그 처리가 끝난 뒤 다음 채팅으로 간다.
        java.util.function.Consumer<String> capture = p.chatInputHandler();
        if (capture != null && !message.isEmpty()) {
            return core.scheduler().global().execute(() -> {
                try {
                    capture.accept(message);
                } catch (Throwable t) {
                    log.error(Lang.t("net.chat-input-failed", p.name()), t);
                }
                detectSpam.run();
            });
        }
        var chatBridge = core.plugins().internalsQuiet().chat();
        msg = msg.withUnsignedContent(chatBridge.decorate(p, msg.decoratedContent()));   // 채팅 꾸밈(Paper AsyncChatDecorateEvent 자리)
        var events = core.events();
        org.domi.furnace.api.event.player.ChatRenderer renderer = null;
        java.util.Set<java.util.UUID> recipients = null;
        boolean latePhase = chatBridge.phaseActive();
        if (latePhase || events.hasSubscribers(org.domi.furnace.api.event.player.AsyncChatEvent.class)) {
            Text original = msg.decoratedContent();
            var ev = events.call(new org.domi.furnace.api.event.player.AsyncChatEvent(core.plugins().player(p), message, original,
                    msg.signature() == null ? null : msg.signature().bytes(), () -> core.plugins().onlinePlayers()));
            // Paper: 옛 AsyncPlayerChatEvent 처리기가 모두 끝난 뒤 새 AsyncChatEvent(취소 상태를 이어받아)
            if (latePhase) chatBridge.runPhase(ev, msg);
            if (ev.isCancelled()) {
                detectSpam.run();
                return null;
            }
            if (!ev.message().equals(original)) msg = msg.withUnsignedContent(ev.message());
            renderer = ev.renderer();
            if (ev.recipientsTouched()) {   // 플러그인이 받는 사람을 만졌다 — 남은 사람에게만 보낸다
                recipients = new java.util.HashSet<>();
                for (var r : ev.recipients()) recipients.add(r.uniqueId());
            }
        }
        // 이름은 플러그인이 setDisplayName 으로 정했으면 그것, 아니면 바닐라 getDisplayName(팀 서식)
        var bound = org.domi.furnace.server.chat.ChatType.CHAT.bind(p.chatDisplayName());
        if (renderer != null) {
            core.broadcastRenderedChat(p, msg, bound.name(), msg.decoratedContent(), renderer, recipients);
            detectSpam.run();
            return null;
        }
        if (org.domi.furnace.server.config.OperatorOptions.current().unsignedChatAsSystem()) core.broadcastChatAsSystem(msg, bound, recipients);
        else core.broadcastChatMessage(msg, p, bound, recipients);
        detectSpam.run();
        return null;
    }

    /** chat_command(서명 없음): 바닐라 performUnsignedChatCommand. */
    /**
     * PlayerCommandPreprocessEvent(구독자가 있을 때만): 취소면 null, 아니면 실행할 명령('/' 없이). 바뀐 명령은 서명 없이 실행된다.
     */
    private static String preprocessCommand(org.domi.furnace.server.ServerCore core, Player p, String command) {
        var events = core.events();
        if (!events.hasSubscribers(org.domi.furnace.api.event.player.PlayerCommandPreprocessEvent.class)) return command;
        var ev = events.call(new org.domi.furnace.api.event.player.PlayerCommandPreprocessEvent(core.plugins().player(p), "/" + command));
        if (ev.isCancelled()) return null;
        return ev.message().substring(1);
    }

    private void handleChatCommand(String rawCommand) {
        Player p = player;
        org.domi.furnace.server.ServerCore core = login.core;
        if (p == null || core == null) return;
        Runnable spam = detectRateSpam("/" + rawCommand);
        tryHandleChat(rawCommand, chain -> chain.appendGlobal(core.scheduler().global(), () -> runChatCommand(core, p, rawCommand, spam)));
    }

    /** 명령 한 줄('/' 없이)을 이 플레이어로 실행한다: 이벤트 → 서명 검사 → 실행. 전역 스레드에서 부른다. */
    private static void runChatCommand(org.domi.furnace.server.ServerCore core, Player p, String rawCommand, Runnable detectSpam) {
        if (p.isDisconnected()) return;   // 막힌 채팅 뒤에 줄 섰다가 그사이 나갔다 — 실행하지 않는다(CraftBukkit SPIGOT-7346)
        if (org.domi.furnace.server.config.PaperSettings.current().logCommands()) {
            log.info("{} issued server command: /{}", p.name(), rawCommand);   // Paper: 이벤트 전에 원문으로 남긴다(취소돼도 남음)
        }
        String command = preprocessCommand(core, p, rawCommand);
        if (command == null) {
            detectSpam.run();
            return;
        }
        var source = org.domi.furnace.server.command.CommandSource.player(core, p);
        var parse = core.commands().getDispatcher().parse(command, source);
        if (core.enforceSecureProfile() && org.domi.furnace.server.command.SignableCommand.hasSignableArguments(parse)) {
            log.error("Received unsigned command packet from {}, but the command requires signable arguments: {}", p.name(), command);
            p.sendSystemMessage(Text.translatable("chat.disabled.invalid_command_signature").color(org.domi.furnace.api.text.NamedTextColor.RED), false);
        } else {
            core.commands().performCommand(parse, command);
        }
        detectSpam.run();
    }

    /**
     * Paper CraftPlayer.chat(msg): 이 플레이어가 그 글을 친 것처럼 처리한다. 빈 글·채팅 숨김은 아무것도 안 하고, '/' 로 시작하면 명령,
     * 채팅 설정이 시스템 메시지만이면 버리고, 아니면 서명 없는 채팅으로 방송한다(AsyncChatEvent 포함). 패킷이 아니라 스팸 셈은 하지 않는다.
     */
    public static void chatAsPlayer(org.domi.furnace.server.ServerCore core, Player p, String message) {
        int visibility = p.chat().visibility();
        if (message.isEmpty() || visibility == org.domi.furnace.server.chat.PlayerChatState.VISIBILITY_HIDDEN) return;
        Runnable noSpam = () -> {};
        if (message.startsWith("/")) {
            String raw = message.substring(1);
            p.chat().chain().appendVia(core.commands().inbox()::execute, () -> runChatCommand(core, p, raw, noSpam));
        } else if (visibility != org.domi.furnace.server.chat.PlayerChatState.VISIBILITY_SYSTEM) {
            java.util.function.Supplier<java.util.concurrent.CompletableFuture<?>> step =
                    () -> deliverChat(core, p, org.domi.furnace.server.chat.PlayerChatMessage.system(message), message, noSpam);
            // 퇴장 이벤트 처리기가 부른 채팅은 사슬이 닫힌 뒤에도 나간다(Paper 는 이 길에서 사슬을 쓰지 않는다)
            if (p.chat().chain().isClosed()) org.domi.furnace.server.chat.ChatChain.executor().execute(step::get);
            else p.chat().chain().appendThen(step);
        }
    }

    /** chat_command_signed: 바닐라 performSignedChatCommand — 인자 서명을 검증해 서명된 메시지로 명령에 넘긴다. */
    private void handleSignedChatCommand(ByteBuf frame) {
        Player p = player;
        org.domi.furnace.server.ServerCore core = login.core;
        if (p == null || core == null) return;
        String command = Types.readString(frame, limits().commandLength());
        java.time.Instant timeStamp = java.time.Instant.ofEpochMilli(frame.readLong());
        long salt = frame.readLong();
        int n = Types.readVarInt(frame);
        if (n < 0 || n > 8) throw new org.domi.furnace.server.net.protocol.ProtocolException("invalid argument signature count: " + n);
        java.util.LinkedHashMap<String, org.domi.furnace.server.chat.MessageSignature> sigs = new java.util.LinkedHashMap<>();
        for (int i = 0; i < n; i++) sigs.put(Types.readString(frame, 16), org.domi.furnace.server.chat.MessageSignature.read(frame));
        var update = org.domi.furnace.server.chat.LastSeenMessages.Update.read(frame);
        var lastSeen = unpackAndApplyLastSeen(update);
        if (lastSeen.isEmpty()) return;
        Runnable spam = detectRateSpam("/" + command);
        tryHandleChat(command, chain -> chain.appendVia(core.commands().inbox()::execute, () -> {
            if (p.isDisconnected()) return;   // 막힌 채팅 뒤에 줄 섰다가 그사이 나갔다 — 실행하지 않는다(CraftBukkit SPIGOT-7346)
            if (org.domi.furnace.server.config.PaperSettings.current().logCommands()) {
                log.info("{} issued server command: /{}", p.name(), command);   // Paper: 이벤트 전에 원문으로 남긴다(취소돼도 남음)
            }
            String changed = preprocessCommand(core, p, command);
            var source = org.domi.furnace.server.command.CommandSource.player(core, p);
            var parse = core.commands().getDispatcher().parse(command, source);
            java.util.Map<String, org.domi.furnace.server.chat.PlayerChatMessage> signed;
            try {
                signed = collectSignedArguments(command, sigs, org.domi.furnace.server.command.SignableCommand.of(parse), timeStamp, salt, lastSeen.get());
            } catch (org.domi.furnace.server.chat.SignedMessageChain.DecodeException e) {
                handleMessageDecodeFailure(e);
                return;
            }
            if (dropIfOutOfOrder()) return;
            // 서명 체인은 원문으로 진행했다 — 플러그인이 취소했으면 여기서 끝, 바꿨으면 서명 없이 바뀐 명령을 실행한다.
            if (changed == null) {
                spam.run();
                return;
            }
            if (!changed.equals(command)) {
                core.commands().performPrefixedCommand(source, changed);
            } else {
                // 서명된 인자를 담은 소스로 다시 파싱한다(바닐라 Commands.mapSource 와 같은 효과).
                core.commands().performCommand(core.commands().getDispatcher().parse(command, source.withSignedArguments(signed)), command);
            }
            spam.run();
        }));
    }

    private java.util.Map<String, org.domi.furnace.server.chat.PlayerChatMessage> collectSignedArguments(
            String command, java.util.Map<String, org.domi.furnace.server.chat.MessageSignature> sigs,
            org.domi.furnace.server.command.SignableCommand signable, java.time.Instant timeStamp, long salt,
            org.domi.furnace.server.chat.LastSeenMessages lastSeen) throws org.domi.furnace.server.chat.SignedMessageChain.DecodeException {
        var decoder = player.chat().decoder();
        java.util.Map<String, org.domi.furnace.server.chat.PlayerChatMessage> out = new java.util.HashMap<>();
        if (sigs.isEmpty()) {
            for (var a : signable.arguments()) {
                out.put(a.name(), decoder.unpack(null, org.domi.furnace.server.chat.SignedMessageBody.unsigned(a.value())));
            }
            return out;
        }
        for (var e : sigs.entrySet()) {
            var arg = signable.get(e.getKey());
            if (arg == null) {
                decoder.setChainBroken();
                throw signedCommandMismatch(command, sigs, signable);
            }
            out.put(arg.name(), decoder.unpack(e.getValue(),
                    new org.domi.furnace.server.chat.SignedMessageBody(arg.value(), timeStamp, salt, lastSeen)));
        }
        for (var a : signable.arguments()) if (!out.containsKey(a.name())) throw signedCommandMismatch(command, sigs, signable);
        return out;
    }

    private static org.domi.furnace.server.chat.SignedMessageChain.DecodeException signedCommandMismatch(
            String command, java.util.Map<String, ?> sigs, org.domi.furnace.server.command.SignableCommand signable) {
        String got = String.join(", ", sigs.keySet());
        String expected = String.join(", ", signable.arguments().stream().map(org.domi.furnace.server.command.SignableCommand.Argument::name).toList());
        log.error("Signed command mismatch between server and client ('{}'): got [{}] from client, but expected [{}]", command, got, expected);
        return new org.domi.furnace.server.chat.SignedMessageChain.DecodeException(
                Text.translatable("chat.disabled.invalid_command_signature").color(org.domi.furnace.api.text.NamedTextColor.RED));
    }

    /** 바닐라 handleCustomCommandSuggestions — 서버 측 자동완성(ask_server 노드). */
    private void handleCommandSuggestion(int transactionId, String text) {
        Player p = player;
        org.domi.furnace.server.ServerCore core = login.core;
        if (p == null || core == null) return;
        var events = core.events();
        if (!events.hasSubscribers(org.domi.furnace.api.event.server.AsyncTabCompleteEvent.class)) {
            sendServerSuggestions(core, p, transactionId, text);
            return;
        }
        // Paper AsyncTabCompleteEvent: 전용 스레드에서 이벤트를 먼저 부른다. 후보를 채웠거나 handled 면 그 후보만 보내고(명령 트리는 묻지 않는다),
        // 취소면 아무것도 보내지 않으며, 둘 다 아니면 평소처럼 전역 스레드에서 명령 트리로 후보를 만든다.
        TAB_COMPLETE_EXECUTOR.execute(() -> {
            try {
                var ev = events.call(new org.domi.furnace.api.event.server.AsyncTabCompleteEvent(core.plugins().player(p), text, true));
                if (!ev.isHandled()) {
                    if (ev.isCancelled()) return;
                    sendServerSuggestions(core, p, transactionId, text);
                } else if (!ev.isCancelled() && !ev.completions().isEmpty()) {
                    // Paper: 후보를 만든 뒤 AsyncPlayerSendSuggestionsEvent(자동완성 스레드, 비동기) — 취소면 보내지 않는다
                    var out = core.commands().fireSendSuggestions(p, true, text, eventSuggestions(text, ev.completions()));
                    if (out != null) p.send(new org.domi.furnace.server.net.protocol.play.CommandSuggestionsResponse(transactionId, out));
                }
            } catch (RuntimeException | StackOverflowError e) {
                log.warn(Lang.t("net.tab-complete-failed", e.toString()));
            }
        });
    }

    private static void sendServerSuggestions(org.domi.furnace.server.ServerCore core, Player p, int transactionId, String text) {
        core.scheduler().global().execute(() -> core.commands()
                .suggestions(org.domi.furnace.server.command.CommandSource.player(core, p), text)
                .thenAccept(s -> {
                    var out = core.commands().fireSendSuggestions(p, false, text, s);   // Paper: 후보를 만든 스레드(메인)에서 동기로
                    if (out != null) p.send(new org.domi.furnace.server.net.protocol.play.CommandSuggestionsResponse(transactionId, out));
                }));
    }

    /** 자동완성 전용 스레드(Paper "Async Tab Complete Thread - #n", 고정 4개 — 이벤트 처리기가 느려도 서버 틱·연결 스레드를 막지 않는다). */
    private static final java.util.concurrent.ExecutorService TAB_COMPLETE_EXECUTOR = java.util.concurrent.Executors.newFixedThreadPool(4, new java.util.concurrent.ThreadFactory() {
        private final java.util.concurrent.atomic.AtomicInteger n = new java.util.concurrent.atomic.AtomicInteger();

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "Async Tab Complete Thread - #" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        }
    });

    /**
     * AsyncTabCompleteEvent 가 낸 후보를 클라이언트 응답으로 만든다(Paper handleCustomCommandSuggestions0): 마지막 공백 뒤가 바뀔 자리이고,
     * 후보가 10진 정수 꼴이면 정수 후보로 낸다(Guava Ints.tryParse 와 같다 — 앞의 '+' 는 정수가 아니다).
     */
    static org.domi.furnace.server.command.brigadier.Suggestions eventSuggestions(String text, java.util.List<org.domi.furnace.api.event.server.AsyncTabCompleteEvent.Completion> completions) {
        var builder0 = new org.domi.furnace.server.command.brigadier.SuggestionsBuilder(text, text.length());
        var builder = builder0.createOffset(builder0.getInput().lastIndexOf(' ') + 1);
        for (var c : completions) {
            Integer asInt = tryParseInt(c.suggestion());
            if (asInt != null) builder.suggest(asInt, c.tooltip());
            else builder.suggest(c.suggestion(), c.tooltip());
        }
        return builder.build();
    }

    /** Guava Ints.tryParse: ASCII 10진수와 앞의 '-' 만, int 범위 밖이면 null. */
    private static Integer tryParseInt(String s) {
        int n = s.length(), i = 0;
        if (n == 0) return null;
        if (s.charAt(0) == '-') {
            if (n == 1) return null;
            i = 1;
        }
        long v = 0;
        for (; i < n; i++) {
            char ch = s.charAt(i);
            if (ch < '0' || ch > '9') return null;
            v = v * 10 + (ch - '0');
            if (v > 2147483648L) return null;
        }
        if (s.charAt(0) == '-') v = -v;
        return v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE ? (int) v : null;
    }

    /** Velocity 포워딩 응답: 서명 확인 → 실제 주소·프로필로 로그인 검사 진행. 그 밖의 질의 응답은 바닐라처럼 끊는다. */
    private void handleCustomQueryAnswer(ChannelHandlerContext ctx, ByteBuf frame) {
        int messageId = Types.readVarInt(frame);
        var pending = loginQueries.remove(messageId);
        if (pending != null) {
            byte[] answer = null;
            if (frame.readBoolean()) {
                answer = new byte[frame.readableBytes()];
                frame.readBytes(answer);
            }
            completeAsync(pending, java.util.Optional.ofNullable(answer), null);
            return;
        }
        if (login.velocity == null || loginPhase != LoginPhase.KEY || messageId != velocityMessageId) {
            disconnect(ctx, Text.translatable("multiplayer.disconnect.unexpected_query_response"));
            return;
        }
        if (!frame.readBoolean()) {
            disconnect(ctx, Text.text(login.proxyRequiredMessageOr("This server requires you to connect with Velocity.")));
            return;
        }
        org.domi.furnace.server.net.auth.VelocityForwarding.Forwarded fwd;
        try {
            fwd = login.velocity.read(frame);
        } catch (Exception e) {
            protocolError(ctx, e.getMessage());
            return;
        }
        if (fwd == null) {
            disconnect(ctx, Text.text("Unable to verify player details"));
            return;
        }
        int port = ctx.channel().remoteAddress() instanceof java.net.InetSocketAddress isa ? isa.getPort() : 0;
        forwardedAddress = new java.net.InetSocketAddress(fwd.address(), port);
        log.info("UUID of player {} is {}", fwd.profile().name(), fwd.profile().id());
        startVerifying(ctx, fwd.profile());
    }

    /** 실제 클라이언트 주소(Velocity·BungeeCord 포워딩이면 프록시가 알려 준 주소). */
    java.net.SocketAddress clientAddress(ChannelHandlerContext ctx) {
        if (forwardedAddress != null) return forwardedAddress;
        java.net.InetSocketAddress proxied = ProxyProtocolHandler.sourceOf(ctx.channel());   // PROXY 프로토콜 헤더로 받은 실제 주소
        if (proxied != null) return proxied;
        var adopted = ctx.channel().attr(WireAccess.ADOPTED_REMOTE).get();
        java.net.SocketAddress named = adopted == null ? null : adopted.get();
        return named != null ? named : ctx.channel().remoteAddress();
    }

    /** 바닐라 handleKey: 토큰 확인 → 공유 비밀 복호화 → 스트림 암호 켜기 → 세션 서버에 hasJoined(비동기). */
    private void handleEncryptionResponse(ChannelHandlerContext ctx, ByteBuf frame) {
        if (loginPhase != LoginPhase.KEY) { protocolError(ctx, "Unexpected key packet"); return; }
        String serverIdHash;
        try {
            EncryptionResponse resp = EncryptionResponse.read(frame);
            java.security.KeyPair keys = loginKeys;
            java.security.PrivateKey priv = keys.getPrivate();
            byte[] token = org.domi.furnace.server.net.auth.Crypt.decryptUsingKey(priv, resp.verifyToken());
            if (!java.util.Arrays.equals(verifyToken, token)) throw new IllegalStateException("Protocol error");
            javax.crypto.SecretKey secret = org.domi.furnace.server.net.auth.Crypt.decryptByteToSecretKey(priv, resp.sharedSecret());
            javax.crypto.Cipher decrypt = org.domi.furnace.server.net.auth.Crypt.getCipher(javax.crypto.Cipher.DECRYPT_MODE, secret);
            javax.crypto.Cipher encrypt = org.domi.furnace.server.net.auth.Crypt.getCipher(javax.crypto.Cipher.ENCRYPT_MODE, secret);
            serverIdHash = org.domi.furnace.server.net.auth.Crypt.serverIdHash("", keys.getPublic(), secret);
            loginPhase = LoginPhase.AUTHENTICATING;
            // 암호는 가장 바깥: 수신은 프레임 분리 전에 풀고, 송신은 프레임(·압축) 뒤에 감싼다.
            org.domi.furnace.server.net.io.FrameEncoder.writePending(ctx.channel());
            ctx.pipeline().addBefore("frameDecoder", "decrypt", new org.domi.furnace.server.net.auth.CipherDecoder(decrypt));
            ctx.pipeline().addBefore("frameDecoder", "encrypt", new org.domi.furnace.server.net.auth.CipherEncoder(encrypt));
        } catch (java.security.GeneralSecurityException | RuntimeException e) {
            protocolError(ctx, "Protocol error");
            return;
        }
        String name = playerName;
        java.net.InetAddress ip = login.preventProxyConnections && clientAddress(ctx) instanceof java.net.InetSocketAddress isa
                ? isa.getAddress() : null;
        login.sessions.hasJoinedServer(name, serverIdHash, ip).whenComplete((profile, err) -> ctx.executor().execute(() -> {
            if (!ctx.channel().isActive()) return;
            if (err != null) {
                disconnect(ctx, org.domi.furnace.server.config.PaperSettings.message(org.domi.furnace.server.config.PaperSettings.current().authServersDownMessage(), Text.translatable("multiplayer.disconnect.authservers_down")));
                log.error("Couldn't verify username because servers are unavailable");
            } else if (profile.isEmpty()) {
                disconnect(ctx, Text.translatable("multiplayer.disconnect.unverified_username"));
                log.error("Username '{}' tried to join with an invalid session", name);
            } else {
                log.info("UUID of player {} is {}", profile.get().name(), profile.get().id());
                startVerifying(ctx, profile.get());
            }
        }));
    }

    /** 바닐라 verifyLoginAndFinishConnectionSetup: 로그인 검사 → 압축 → 중복 접속 정리 → Login Success. */
    private void startVerifying(ChannelHandlerContext ctx, org.domi.furnace.server.players.GameProfile profile) {
        loginPhase = LoginPhase.VERIFYING;
        useProfile(profile);
        org.domi.furnace.server.ServerCore core = login.core;
        java.net.InetAddress addr = clientAddress(ctx) instanceof java.net.InetSocketAddress isa ? isa.getAddress() : null;
        if (core != null && core.events().hasSubscribers(org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.class)) {
            // 플러그인이 블로킹 작업(DB 등)을 해도 되도록 접속 이벤트 전용 플랫폼 스레드("User Authenticator #N", Paper 와 같은 풀 모양)에서
            // 부르고, 결과를 들고 연결 스레드로 돌아온다. 플러그인 비동기 실행기와 나눠 두어 그쪽이 밀려도 접속이 줄 서지 않는다(T-034).
            java.util.concurrent.Executor loginEvents = core.plugins().loginEventExecutor();
            try {
                loginEvents.execute(() -> {
                    var ev = core.events().call(new org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent(
                            org.domi.furnace.server.plugin.ProfileEvents.data(profile), addr, info));
                    var wanted = org.domi.furnace.server.plugin.ProfileEvents.profile(ev.profile());
                    // Paper profile.complete(true): 처리기가 스킨 없는 프로필로 바꿨으면 그 UUID 의 스킨을 세션 서버에서 받는다(이 스레드는 막아도 된다)
                    var chosen = wanted.equals(profile) ? profile : core.profileEvents().withSkin(wanted, core.profileCache().profileLookups(),
                            id -> core.sessionService().fetchProfile(id));
                    ctx.channel().eventLoop().execute(() -> {
                        if (!ctx.channel().isActive()) return;
                        useProfile(chosen);   // Paper: 처리기가 바꾼 프로필(이름·UUID·스킨)로 이어 간다
                        syncPreLogin(ctx, chosen, addr, ev.result(), ev.kickMessage());
                    });
                });
            } catch (java.util.concurrent.RejectedExecutionException closed) {
                disconnect(ctx, org.domi.furnace.server.config.PaperSettings.current().shutdownText());   // 서버 종료 중(실행기가 닫혔다)
            }
            return;
        }
        syncPreLogin(ctx, profile, addr, org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED, Text.empty());
    }

    private void useProfile(org.domi.furnace.server.players.GameProfile profile) {
        this.playerName = profile.name();
        this.playerUuid = profile.id();
        info.name = profile.name();
        info.uniqueId = profile.id();
        this.profileProperties = profile.properties();
    }

    /** Paper callPlayerPreLoginEvents 의 뒷부분: PlayerPreLoginEvent 를 듣는 쪽이 있으면 전역 스레드에서 한 번 더 묻고, 그 답이 앞 이벤트의 답을 대신한다. */
    private void syncPreLogin(ChannelHandlerContext ctx, org.domi.furnace.server.players.GameProfile profile, java.net.InetAddress addr,
                              org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.Result result, Text message) {
        org.domi.furnace.server.ServerCore core = login.core;
        if (core == null || !core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerPreLoginEvent.class)) {
            if (result != org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED) disconnect(ctx, message);
            else finishVerifying(ctx, profile);
            return;
        }
        core.scheduler().global().execute(() -> {
            var ev = core.events().call(new org.domi.furnace.api.event.player.PlayerPreLoginEvent(profile.name(), profile.id(), addr, result, message));
            ctx.channel().eventLoop().execute(() -> {
                if (!ctx.channel().isActive()) return;
                if (ev.result() != org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED) disconnect(ctx, ev.kickMessage());
                else finishVerifying(ctx, profile);
            });
        });
    }

    /**
     * 바닐라 접속 검사(+PlayerLoginEvent·PlayerAdmitEvent) → 압축 → 로그인 성공. PlayerAdmitEvent 를 듣는 플러그인이 있으면 Paper canPlayerLogin 처럼
     * 같은 계정의 옛 접속부터 내보낸다 — 그 퇴장 이벤트가 새 플레이어의 접속 이벤트보다 먼저 온다.
     */
    private void finishVerifying(ChannelHandlerContext ctx, org.domi.furnace.server.players.GameProfile profile) {
        if (anySubscriber(org.domi.furnace.api.event.player.PlayerAdmitEvent.class)) {
            java.util.List<Player> dupes = duplicateSessions(playerUuid);
            if (!dupes.isEmpty()) { kickDuplicatesThen(ctx, dupes, () -> checkLogin(ctx, profile)); return; }
        }
        checkLogin(ctx, profile);
    }

    private void checkLogin(ChannelHandlerContext ctx, org.domi.furnace.server.players.GameProfile profile) {
        org.domi.furnace.server.ServerCore core = login.core;
        var result = org.domi.furnace.api.event.player.PlayerLoginEvent.Result.ALLOWED;
        Text reason = null;
        if (login.lists != null) {
            int online = 0;
            for (Player p : world.onlinePlayers()) if (!p.isDisconnected()) online++;
            var refusal = login.lists.loginRefusal(clientAddress(ctx), profile, online, login.maxPlayers);
            result = loginResult(refusal);
            reason = refusal == null ? null : refusal.message();
            if (core != null && core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerLoginEvent.class)) {
                java.net.InetAddress addr = clientAddress(ctx) instanceof java.net.InetSocketAddress isa ? isa.getAddress() : null;
                var ev = core.events().call(new org.domi.furnace.api.event.player.PlayerLoginEvent(profile.name(), profile.id(), addr,
                        result, reason, info));
                result = ev.result();
                reason = result == org.domi.furnace.api.event.player.PlayerLoginEvent.Result.ALLOWED ? null : ev.kickMessage();
            }
        }
        if (anySubscriber(org.domi.furnace.api.event.player.PlayerAdmitEvent.class) && admitOnMain(ctx, profile, result, reason)) return;
        if (reason != null) { disconnect(ctx, reason); return; }
        acceptLogin(ctx, profile);
    }

    /** 전역 스레드에서 플레이어를 만들어 PlayerAdmitEvent 를 부르고 그 답대로 잇는다. 전역 스레드가 닫혔으면(종료 중) 거짓. */
    private boolean admitOnMain(ChannelHandlerContext ctx, org.domi.furnace.server.players.GameProfile profile,
                                org.domi.furnace.api.event.player.PlayerLoginEvent.Result result, Text reason) {
        Text[] refused = new Text[1];
        return handToMain(ctx, () -> {
            Player p = earlyPlayer(ctx);
            admitted = p;
            admitting = true;
            try {
                refused[0] = callAdmitEvent(p, result, reason);
            } finally {
                admitting = false;
            }
            return true;
        }, failed -> {
            if (failed != null) { exceptionCaught(ctx, failed); return; }
            if (closing || !ctx.channel().isActive()) return;
            if (refused[0] != null) { disconnect(ctx, refused[0]); return; }
            if (!pendingCookies.isEmpty()) {   // Paper WAITING_FOR_COOKIES: 처리기가 요청한 쿠키가 다 올 때까지 로그인을 잇지 않는다
                loginProfile = profile;
                loginPhase = LoginPhase.WAITING_FOR_COOKIES;
                return;
            }
            acceptLogin(ctx, profile);
        });
    }

    /** 거부면 그 사유, 허용이면 null. */
    private Text callAdmitEvent(Player p, org.domi.furnace.api.event.player.PlayerLoginEvent.Result result, Text reason) {
        var core = login.core;
        var ev = core.events().call(new org.domi.furnace.api.event.player.PlayerAdmitEvent(core.plugins().player(p), info, result, reason));
        return ev.isAllowed() ? null : ev.kickMessage();
    }

    /** PlayerAdmitEvent 를 거친 플레이어(없으면 null) — 월드에 들어갈 때 다시 부르지 않는다. */
    private Player admitted;
    /** PlayerAdmitEvent 를 부르는 중인가 — 로그인 단계에서 쿠키를 요청할 수 있는 때(Paper 와 같다). */
    private volatile boolean admitting;
    /** 쿠키를 기다린 뒤 이어 갈 프로필. */
    private org.domi.furnace.server.players.GameProfile loginProfile;

    /** 접속을 받기로 했다: 압축 → 중복 접속 정리 → 로그인 성공. */
    private void acceptLogin(ChannelHandlerContext ctx, org.domi.furnace.server.players.GameProfile profile) {
        lastDropped = false;
        // 플러그인이 넘긴 메모리 채널(Geyser 직접 연결)은 압축하지 않는다 — 바닐라 isMemoryConnection 과 같은 뜻. Geyser 의 채널은 LocalChannel 을 감싼 것이라 표지로 본다.
        // Paper 에서도 Geyser 의 압축 끄개가 압축을 못 켜게 하는 자리다(여기서는 켜 두면 끄개가 처리기만 떼어 접속이 끊긴다).
        boolean compress = compressionThreshold >= 0 && ctx.channel().attr(WireAccess.ADOPTED_REMOTE).get() == null
                && !(ctx.channel() instanceof io.netty.channel.local.LocalChannel);
        if (compress) send(ctx, new SetCompression(compressionThreshold)); // 비압축으로 나감
        if (compress && !lastDropped) {   // 바닐라: 그 패킷이 나간 뒤에 압축을 켠다 — 플러그인이 버렸으면 켜지 않는다
            ctx.pipeline().addAfter("frameDecoder", "decompress", new CompressionDecoder(compressionThreshold));
            ctx.pipeline().addAfter("frameEncoder", "compress", new CompressionEncoder(compressionThreshold));
            ChannelHooks hook = login.core == null ? null : login.core.channelHooks();
            if (hook != null) hook.compressed(ctx.channel());
        }
        java.util.List<Player> dupes = duplicateSessions(playerUuid);
        if (dupes.isEmpty()) { completeLogin(ctx, profile); return; }
        kickDuplicatesThen(ctx, dupes, () -> completeLogin(ctx, profile));
    }

    private static final JoinGate JOINS = new JoinGate();

    /** 로그인 마무리: 이름 캐시 갱신 → LoginSuccess. 중복 세션 정리가 끝난 뒤(이벤트 루프)에 한다. */
    private void completeLogin(ChannelHandlerContext ctx, org.domi.furnace.server.players.GameProfile profile) {
        // Paper misc.max-joins-per-tick: 넘친 접속은 다음 틱에 다시 시도한다. 네트워크 접속만(로컬 채널은 제외).
        if (ctx.channel() instanceof io.netty.channel.socket.SocketChannel
                && !JOINS.tryPass(org.domi.furnace.server.config.PaperSettings.current().maxJoinsPerTick(), System.nanoTime())) {
            ctx.executor().schedule(() -> {
                if (ctx.channel().isActive() && !closing && state == ConnectionState.LOGIN) completeLogin(ctx, profile);
            }, 50, java.util.concurrent.TimeUnit.MILLISECONDS);
            return;
        }
        if (login.profileCache != null) {
            // 바닐라 placeNewPlayer: 캐시에 있던 이름과 다르면 "joined.renamed" 로 알린다.
            previousName = login.profileCache.get(profile.id()).map(org.domi.furnace.server.players.GameProfile::name).orElse(profile.name());
            login.profileCache.add(profile);
        }
        loginPhase = LoginPhase.PROTOCOL_SWITCHING;
        send(ctx, new LoginSuccess(playerUuid, playerName, profileProperties));
        loginSuccessSent = true;
    }

    /** 바닐라 Connection.exceptionCaught 의 사유: disconnect.genericReason("Internal Exception: " + 예외). */
    private void protocolError(ChannelHandlerContext ctx, String message) {
        disconnect(ctx, Text.translatable("disconnect.genericReason",
                "Internal Exception: java.lang.IllegalStateException: " + message));
    }

    /** 로그에 쓰는 접속 주소(log-ips=false 면 가린다, 바닐라 Connection.getLoggableAddress). */
    private String loggableAddress(ChannelHandlerContext ctx) {
        return loggableAddress(login.logIps, clientAddress(ctx));
    }

    /** 접속 로그 주소 하나 — 같은 규칙을 파이프라인 앞쪽 핸들러(WritabilityGuard·ProxyProtocolHandler)도 쓴다. */
    static String loggableAddress(boolean logIps, Object address) {
        if (!logIps) return "<ip address withheld>";
        return address == null ? "local" : address.toString();
    }

    /** 사유를 로그에 남기고(로그인 단계는 바닐라 "Disconnecting {}: {}") 단계에 맞는 Disconnect 로 끊는다. */
    void disconnect(ChannelHandlerContext ctx, Text reason) {
        if (state == ConnectionState.LOGIN) {
            String who = playerName != null ? playerName + " (" + loggableAddress(ctx) + ")" : loggableAddress(ctx);
            log.info("Disconnecting {}: {}", who, reason.getString());
        }
        kick(ctx, reason);
    }

    /**
     * 로그인 때 만든 플레이어(Paper PlayerList.canPlayerLogin 이 구성 단계 앞에 오버월드에 만든 ServerPlayer 와 같다): 월드 공유 스폰에 놓이고
     * 기본 클라이언트 설정이며 저장 데이터는 아직 없다. 로그인·구성 단계 이벤트(PlayerAdmitEvent·PlayerLinksSendEvent)가 이 객체를 받고, 월드에 들어갈 때
     * 같은 객체에 저장 데이터를 입힌다. PlayerAdmitEvent 를 듣는 플러그인이 없으면 구성 단계에서 만든다.
     */
    private Player earlyPlayer;

    /** 플러그인이 만든 플레이어의 접속인가(통로가 {@link DrivenChannel}). 생존 확인·수신 속도 감시가 없다(Paper 도 돌지 않는다). */
    private boolean driven;
    /** 플러그인이 만든 플레이어가 다 들어왔는가를 기다리는 쪽. */
    private java.util.concurrent.CompletableFuture<Void> drivenEntered;

    /**
     * 플러그인이 만든 플레이어를 접속시키는 처리기를 만든다(docs/compat/plugin-made-player-2026-12-23.md 5·6장). 돌려받은 처리기를 새 {@link DrivenChannel}
     * 파이프라인에 넣고 그 이벤트 루프에서 {@link #enterDriven} 을 부른다.
     */
    void prepareDriven(org.domi.furnace.server.entity.DrivenPlayer p, java.util.concurrent.CompletableFuture<Void> entered) {
        driven = true;
        state = ConnectionState.PLAY;
        playerUuid = p.uuid();
        playerName = p.name();
        profileProperties = p.profileProperties();
        earlyPlayer = p;
        drivenEntered = entered;
        if (login.core != null) {
            World at = login.core.world(p.dimension());   // 저장 파일에 차원이 있으면 onEnterPlay 가 다시 고른다
            if (at != null) world = at;
        }
        spawnWaitCut = true;   // 받을 클라이언트가 없으니 스폰 청크를 기다리지 않고 바로 region 에 넣는다
    }

    /**
     * 부른 틱 스레드(전역·region)에서 바로 들어온다 — Paper {@code placeNewPlayer} 는 돌아올 때 접속자 목록과 접속 이벤트까지 끝나 있다. 월드(region) 편입은
     * 곧 뒤따른다. 같은 UUID 로 접속 중인 사람이 있거나, 그 저장이 아직 나가는 중이거나, 창·접속 상태를 지금 못 잡으면 거짓 — 부른 쪽이
     * {@link #enterDriven} 으로 잇는다(그때는 돌아온 뒤에 끝난다).
     */
    boolean enterDrivenHere(ChannelHandlerContext ctx) {
        java.nio.file.Path dir = world.worldDir();
        if (!duplicateSessions(playerUuid).isEmpty() || org.domi.furnace.server.entity.PlayerData.hasPendingSave(dir, playerUuid)) return false;
        boolean[] handled = new boolean[1];
        runHere(ctx, () -> {
            playerFileStamp = org.domi.furnace.server.entity.PlayerFileGate.writeStamp(playerUuid);
            var saved = org.domi.furnace.server.entity.PlayerData.load(dir, playerUuid);
            boolean[] entered = new boolean[1];
            // 거짓이면 플러그인 창이 바빠 아무것도 하지 않은 것 — 부른 쪽이 비동기로 잇는다
            handled[0] = enterOnMain(ctx, saved, System.nanoTime() + JOIN_WINDOW_WAIT_MS * 1_000_000L, entered);
            if (entered[0]) completeDriven(null);   // 저장 파일이 바빠 다시 읽기를 걸었으면 그 길(replayPendingFrames)이 끝낸다
        });
        return handled[0];
    }

    /** 처음 들어오는 가짜 플레이어의 자리: 월드 스폰(청크가 이 스레드에 있으면 spawnRadius 흩뿌림까지, 아니면 스폰 지점 그대로). */
    private org.domi.furnace.server.world.RespawnFinder.Spot drivenSpawn() {
        SpawnPoint ws = world.defaultSpawn();
        var plain = new org.domi.furnace.server.world.RespawnFinder.Spot(ws.playerX(), ws.playerY(), ws.playerZ(), 0.0F);
        if (login.core == null) return plain;
        var spot = new org.domi.furnace.server.world.RespawnFinder.Spot[1];
        org.domi.furnace.server.world.RespawnFinder.worldSpawn(world, world.levelServices().gameRuleInt("spawnRadius"), world.levelServices().worldAdventure(),
                org.domi.furnace.server.block.CollisionContext.newPlayer(ws.y() + 1), ws.x() + 0.5, ws.z() + 0.5, true, s -> spot[0] = s);
        return spot[0] != null ? spot[0] : plain;
    }

    /** 이벤트 루프에서: 같은 UUID 로 접속 중인 사람을 내보낸 뒤 저장 파일을 읽어 들어간다(접속자 목록·추적은 UUID 하나를 전제한다). */
    void enterDriven(ChannelHandlerContext ctx) {
        java.util.List<Player> dupes = duplicateSessions(playerUuid);
        if (dupes.isEmpty()) {
            beginEnterPlay(ctx);
            return;
        }
        for (Player other : dupes) {
            if (other.isDisconnected()) continue;
            var global = login.core != null ? login.core.scheduler().global() : null;
            Runnable kick = () -> other.kick(new Disconnect(Text.translatable("multiplayer.disconnect.duplicate_login")),
                    org.domi.furnace.api.event.player.PlayerKickEvent.Cause.DUPLICATE_LOGIN);
            if (global == null) kick.run();
            else global.execute(kick);
        }
        awaitDrivenDuplicates(ctx, dupes, System.nanoTime() + DUPLICATE_WAIT_NANOS);
    }

    private void awaitDrivenDuplicates(ChannelHandlerContext ctx, java.util.List<Player> dupes, long deadline) {
        if (!ctx.channel().isActive()) return;
        if (dupes.stream().allMatch(o -> o.isDisconnected() && !world.onlinePlayers().contains(o))) {
            beginEnterPlay(ctx);
        } else if (System.nanoTime() - deadline >= 0) {
            disconnect(ctx, Text.translatable("multiplayer.disconnect.slow_login"));
        } else {
            ctx.executor().schedule(() -> awaitDrivenDuplicates(ctx, dupes, deadline), 10, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    private Player earlyPlayer(ChannelHandlerContext ctx) {
        Player p = earlyPlayer;
        if (p == null) {
            p = new Player(idAllocator.next(), playerUuid, playerName, ctx.channel());
            p.vitals().clientLoaded(false);
            var profileHook = login.profileForTest;
            if (profileHook != null) p.profileForTest(profileHook.apply(p.profile()));   // 시험 전용: 엔티티 UUID 와 다른 프로필(E11c-2a)
            p.dimension(world.dimension());
            p.profileProperties(profileProperties);
            p.connection(info);
            p.remoteAddress(clientAddress(ctx));
            p.haProxyAddress(ProxyProtocolHandler.sourceOf(ctx.channel()) != null ? ctx.channel().remoteAddress() : null);
            SpawnPoint spawn = world.defaultSpawn();
            p.setPosRaw(spawn.playerX(), spawn.playerY(), spawn.playerZ());
            p.beginEntering();
            earlyPlayer = p;
        }
        return p;
    }

    private void onEnterConfiguration(ChannelHandlerContext ctx) {
        send(ctx, new BrandPayload(org.domi.furnace.server.config.OperatorOptions.current().serverBrand()));         // 바닐라 순서: brand → 기능 플래그 → Known Packs
        var links = serverLinks(earlyPlayer(ctx));
        if (!links.isEmpty()) send(ctx, new org.domi.furnace.server.net.protocol.play.ServerLinksPacket(links, false));   // 바닐라 순서: brand → 서버 링크 → 기능 플래그
        send(ctx, FeatureFlags.enabled());
        send(ctx, new KnownPacksClientbound());
    }

    /** 바닐라 DedicatedServer.serverLinks 를 와이어 항목으로(목록은 ServerCore 가 들고 있고 플러그인이 바꿀 수 있다). */
    private java.util.List<org.domi.furnace.server.net.protocol.play.ServerLinksPacket.Entry> serverLinks(Player early) {
        if (login.core == null) return java.util.List.of();
        var out = new java.util.ArrayList<org.domi.furnace.server.net.protocol.play.ServerLinksPacket.Entry>();
        // Paper PlayerLinksSendEvent: 이 접속자에게 보낼 목록(사본)을 플러그인이 바꾼다
        for (var l : login.core.gameEvents().playerLinksSend(early, login.core.serverLinks())) {
            out.add(new org.domi.furnace.server.net.protocol.play.ServerLinksPacket.Entry(
                    l.type() != null ? l.type().ordinal() : -1, l.label(), l.url().toString()));
        }
        return out;
    }

    private void handleConfiguration(ChannelHandlerContext ctx, int packetId, ByteBuf frame) {
        switch (packetId) {
            case PacketIds.CONFIGURATION_SERVERBOUND_CLIENT_INFORMATION -> readClientInformation(ctx, frame); // Client Information: view distance 읽음
            case PacketIds.CONFIGURATION_SERVERBOUND_COOKIE_RESPONSE -> handleCookieResponse(ctx, frame); // cookie_response: 플러그인이 requestCookie 로 요청한 것만 받는다
            case PacketIds.CONFIGURATION_SERVERBOUND_CUSTOM_PAYLOAD -> handleCustomPayload(frame, false); // custom_payload: minecraft:brand 만 읽는다(바닐라는 나머지를 버린다)
            case PacketIds.CONFIGURATION_SERVERBOUND_SELECT_KNOWN_PACKS -> { // Serverbound Known Packs → 레지스트리 전송 후 종료
                if (knownPacksHandled) return;                           // 반복 요청은 무시(증폭 방지)
                knownPacksHandled = true;
                boolean knowsCore = KnownPacksClientbound.matches(frame);   // 다르면 바닐라처럼 레지스트리 내용을 전부 보낸다
                RegistrySet regs = registries();
                regs.lateTail().close();   // 첫 접속이 레지스트리를 받은 뒤로는 늦은 바이옴을 받지 않는다(클라이언트가 모른다)
                for (String registry : regs.registryKeys()) {
                    send(ctx, new RegistryData(registry, java.util.List.copyOf(regs.entries(registry)), regs, knowsCore));
                }
                // 레지스트리 뒤, Finish 앞(바닐라 순서). 데이터 팩이 있으면 거기서 읽은 태그, 없으면 미리 만든 태그 파일.
                var dp = login.core != null ? login.core.dataPacks() : null;
                send(ctx, new UpdateTags(dp != null ? dp.tags() : TAGS));
                // 바닐라 구성 작업 순서: 레지스트리·태그 → server_resource_pack(응답이 끝 상태일 때까지 기다림) → 구성 끝
                var pack = serverPack();
                if (pack != null) {
                    send(ctx, packPush(pack, false));
                    awaitingPack = true;
                    scheduleConfigKeepAlive(ctx);   // 큰 팩을 내려받는 동안 읽기 타임아웃(30초)에 걸리지 않게 바닐라처럼 15초마다 핑
                } else {
                    finishConfiguration(ctx);
                }
            }
            case PacketIds.CONFIGURATION_SERVERBOUND_CUSTOM_CLICK_ACTION -> readCustomClickAction(frame);
            case PacketIds.CONFIGURATION_SERVERBOUND_RESOURCE_PACK -> { // resource_pack(구성): UUID, VarInt 상태
                int action = readPackResponse(ctx, frame);
                if (action < 0) return;
                if (awaitingPack && !lastPackResponseWasPlugin && ResourcePackResponses.isTerminal(action)) {
                    awaitingPack = false;
                    finishConfiguration(ctx);
                }
            }
            case PacketIds.CONFIGURATION_SERVERBOUND_FINISH_CONFIGURATION -> { // Acknowledge Finish Configuration
                if (!finishConfigSent) { closeFlushed(ctx); return; }          // Finish를 보내기 전의 ack는 프로토콜 위반
                state = ConnectionState.PLAY;
                beginEnterPlay(ctx);
            }
            default -> log.debug("미처리 config 패킷 id=0x{}", Integer.toHexString(packetId));
        }
    }

    /**
     * 구성 작업이 다 끝났다 → 구성 끝(FinishConfiguration). 플러그인 AsyncPlayerConfigureEvent 구독자가 있으면 처음 한 번은
     * 접속 이벤트 전용 플랫폼 스레드("User Authenticator #N", T-034)에서 이벤트를 부르고(블로킹 허용) 돌아와서 보낸다 — 기다리는 동안 구성 keep-alive 로 클라이언트 시간 초과를 막는다.
     * 구독자가 없으면 바닐라와 똑같이 바로 보낸다.
     */
    private void finishConfiguration(ChannelHandlerContext ctx) {
        org.domi.furnace.server.ServerCore core = login.core;
        if (!configureEventFired && core != null
                && core.events().hasSubscribers(org.domi.furnace.api.event.player.AsyncPlayerConfigureEvent.class)) {
            configureEventFired = true;
            awaitingConfigure = true;
            try {
                core.plugins().loginEventExecutor().execute(() -> {
                    org.domi.furnace.api.event.player.AsyncPlayerConfigureEvent ev = null;
                    boolean run;
                    synchronized (configureLock) {   // 연결이 이미 끊겼으면 돌리지 않고, 돌리는 동안 끊기면 channelInactive 가 인터럽트로 깨운다
                        run = !configureWaitersClosed;
                        if (run) configureThread = Thread.currentThread();
                    }
                    if (run) {
                        try {
                            ev = core.events().call(new org.domi.furnace.api.event.player.AsyncPlayerConfigureEvent(info));
                        } catch (Throwable t) {
                            if (ctx.channel().isActive()) log.error(Lang.t("net.configure-event-failed", playerName), t);
                        } finally {
                            synchronized (configureLock) {
                                configureThread = null;
                                Thread.interrupted();   // 끊김 인터럽트가 실행기 스레드에 남지 않게
                            }
                        }
                    }
                    final var done = ev;
                    try {
                        ctx.channel().eventLoop().execute(() -> {
                            awaitingConfigure = false;
                            // 끊겼거나(플러그인이 PlayerConnection.disconnect 를 불렀을 때 포함) 단계가 바뀌었으면 구성 끝을 보내지 않는다
                            if (!ctx.channel().isActive() || kickReason != null || state != ConnectionState.CONFIGURATION) return;
                            if (done != null && !done.isAllowed()) {
                                disconnect(ctx, done.kickMessage());
                                return;
                            }
                            sendFinishConfiguration(ctx);
                        });
                    } catch (java.util.concurrent.RejectedExecutionException closed) {
                        awaitingConfigure = false;   // 이벤트루프가 끝났다(서버 종료)
                    }
                });
            } catch (java.util.concurrent.RejectedExecutionException closed) {
                awaitingConfigure = false;   // 접속 이벤트 실행기가 닫혔다(종료 중) — 이벤트 없이 진행
                sendFinishConfiguration(ctx);
                return;
            }
            scheduleConfigKeepAlive(ctx);
            return;
        }
        sendFinishConfiguration(ctx);
    }

    private void sendFinishConfiguration(ChannelHandlerContext ctx) {
        send(ctx, new FinishConfiguration());
        finishConfigSent = true;
    }

    /**
     * ClientInformation 파싱(config·play 양쪽) — 바닐라처럼 패킷 전체를 먼저 읽고(여덟 필드 모두, 열거형 범위 포함) 한 번에 적용한다.
     * 잘렸거나 범위를 벗어난 패킷은 일부만 반영한 채 두지 않고 디코드 실패로 연결을 끊는다.
     */
    private void readClientInformation(ChannelHandlerContext ctx, ByteBuf frame) {
        String locale;
        int vd, chatMode, skinParts, mainArm, particles;
        boolean listing, colors, filtering;
        try {
            locale = Types.readString(frame, 16);                 // locale(en_us 등)
            vd = frame.readByte();                                // view distance (chunks)
            chatMode = Types.readVarInt(frame);                   // chat mode: 0 전부, 1 시스템만, 2 숨김
            if (chatMode < 0 || chatMode > 2) throw new IndexOutOfBoundsException("chat visibility " + chatMode);
            colors = frame.readBoolean();                         // chat colors
            skinParts = frame.readUnsignedByte();                 // displayed skin parts(겉옷·겉머리 등 비트)
            mainArm = Types.readVarInt(frame);                    // main hand: 0 왼손, 1 오른손
            if (mainArm < 0 || mainArm > 1) throw new IndexOutOfBoundsException("main hand " + mainArm);
            filtering = frame.readBoolean();                      // text filtering
            listing = frame.readBoolean();                        // 서버 목록(상태 응답 sample)에 이름 공개 허용
            particles = Types.readVarInt(frame);                  // particle status: 0 전부, 1 줄임, 2 최소
            if (particles < 0 || particles > 2) throw new IndexOutOfBoundsException("particle status " + particles);
        } catch (RuntimeException e) {
            protocolError(ctx, "Client Information", e);
            return;
        }
        this.clientLocale = locale;
        this.clientRawViewDistance = vd;
        this.clientChatColors = colors;
        this.clientTextFiltering = filtering;
        this.clientParticleStatus = particles;
        this.clientViewDistance = Math.max(Config.MIN_VIEW_DISTANCE, Math.min(Config.MAX_VIEW_DISTANCE, vd));
        this.chatVisibility = chatMode;
        this.clientSkinParts = skinParts;
        this.clientMainArm = mainArm;
        this.clientAllowsListing = listing;
        Player p = this.player;
        if (p != null) {
            p.viewDistance(clientViewDistance);   // 게임 중 렌더거리 변경 반영(청크 보내기) — 서버 쪽 상한은 Player.sendCap
            final int distance = clientViewDistance;
            onPlayerRegion(ctx, p, () -> {
                // Paper ServerPlayer.updateOptions: 새 값을 적용하기 전에 — 설정 이벤트는 올 때마다, 손과 언어는 바뀐 때만
                var core = login.core;
                if (core != null) {
                    boolean right = mainArm != 0;
                    if (core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerClientOptionsChangeEvent.class)) {
                        core.events().call(new org.domi.furnace.api.event.player.PlayerClientOptionsChangeEvent(core.plugins().player(p), locale, vd, chatMode,
                                colors, skinParts, right, filtering, listing, particles));
                    }
                    if (right != (p.mainArm() != 0) && core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerChangedMainHandEvent.class)) {
                        core.events().call(new org.domi.furnace.api.event.player.PlayerChangedMainHandEvent(core.plugins().player(p), right));
                    }
                }
                if (!locale.equals(p.locale()) && core != null && core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerLocaleChangeEvent.class)) {
                    core.events().call(new org.domi.furnace.api.event.player.PlayerLocaleChangeEvent(core.plugins().player(p), locale));
                }
                p.locale(locale);
                p.clientViewDistance(distance);
                p.chat().visibility(chatMode);
                boolean hat = p.showsHat();
                p.clientOptions(skinParts, mainArm);
                // 바닐라 handleClientInformation: 겉머리 표시가 바뀌면 모두의 탭 목록 머리도 바꾼다
                if (p.showsHat() != hat) p.vitals().broadcastHat();
                p.allowsListing(listing);
                p.clientInfoRaw(vd, colors, filtering, particles);
            }, org.domi.furnace.api.event.player.PlayerClientOptionsChangeEvent.class, org.domi.furnace.api.event.player.PlayerChangedMainHandEvent.class,
                    org.domi.furnace.api.event.player.PlayerLocaleChangeEvent.class);
        }
    }

    /**
     * 플레이어를 지금 월드({@link #world})에 둔다: 차원, 바탕 거리(클라이언트 요청), 서버 쪽 상한(월드·플레이어 거리). 거리 잠금 안에서 함께 바꿔 그 사이
     * 플러그인이 월드·플레이어 거리를 바꿔도 옛 월드 값이 남지 않는다. 돌려준 값은 클라이언트가 아는 시야·시뮬레이션 거리와 달라졌는가.
     */
    private boolean enterDistances(Player p) {
        synchronized (p.distanceLock) {
            p.dimension(world.dimension());
            p.viewDistance(clientViewDistance);
            int limit = world.sendLimit(p), tick = tickDistance(p);
            boolean changed = limit != p.sendCap() || tick != p.sentTickDistance();
            p.sendCap(limit);
            p.sentTickDistance(tick);
            return changed;
        }
    }

    /** 이 월드에서 p 의 시뮬레이션 거리(서버 핸들 없이 — 시험 — 는 시야 거리). */
    private int tickDistance(Player p) { return login.core != null ? world.sentTickDistance(p) : world.viewDistance(); }

    /**
     * D-14: 저장 데이터를 플레이어 데이터 전용 직렬 실행기(world.playerIo)에서 읽고(이벤트루프 블로킹 제거) 이벤트루프로 돌아와
     * onEnterPlay 를 부른다. 그 사이 play 패킷은 보관했다가 onEnterPlay 직후 순서대로 처리한다. 실행기가 거부하면 동기로 읽는다.
     * 퇴장 저장(savePlayerSnapshot)도 같은 단일 스레드 실행기라, 먼저 제출된 저장이 끝난 뒤에 읽는다(청크 IO 대기열과도 분리).
     */
    private void beginEnterPlay(ChannelHandlerContext ctx) {
        if (reconfigured) {
            if (!duplicateSessions(playerUuid).isEmpty()) {   // 붙들려 있는 동안 같은 계정이 새로 들어왔다
                disconnect(ctx, Text.translatable("multiplayer.disconnect.duplicate_login"));
                return;
            }
            if (ctx.pipeline().get(ReconfigurationGate.NAME) != null) ctx.pipeline().remove(ReconfigurationGate.NAME);
        }
        java.util.concurrent.Executor io = world.playerIo();
        java.nio.file.Path dir = world.worldDir();
        java.util.UUID uuid = playerUuid;
        if (io != null) {
            if (pendingPlayFrames == null) pendingPlayFrames = new java.util.ArrayDeque<>();   // 다시 읽기(플러그인이 파일을 고친 뒤)면 모아 둔 것을 잇는다
            try {
                Runnable read = () -> {
                    org.domi.furnace.server.entity.PlayerData.Snapshot saved = null;
                    Throwable fail = null;
                    playerFileStamp = org.domi.furnace.server.entity.PlayerFileGate.writeStamp(uuid);
                    try {
                        saved = org.domi.furnace.server.entity.PlayerData.load(dir, uuid);
                    } catch (Throwable t) {
                        fail = t;
                    }
                    final var s = saved;
                    final Throwable f = fail;
                    if (s == null && f == null && login.core != null && !driven) {
                        // 처음 들어오는 플레이어: ServerPlayer 생성자의 adjustSpawnLocation(오버월드 공유 스폰) — 오버월드 region 에서 계산
                        // 계산이 늦으면(청크 생성 대기) FIRST_SPAWN_TIMEOUT_MS 뒤 흩뿌리지 않은 월드 스폰으로 들어간다 — 클라이언트 읽기 시간 초과(30초) 방지
                        World over = login.core.world();
                        java.util.concurrent.atomic.AtomicBoolean once = new java.util.concurrent.atomic.AtomicBoolean();
                        SpawnPoint ws = over.defaultSpawn();
                        var spawnTimer = new io.netty.util.concurrent.ScheduledFuture<?>[1];
                        var plain = new org.domi.furnace.server.world.RespawnFinder.Spot(ws.playerX(), ws.playerY(), ws.playerZ(), 0.0F);
                        try {
                            spawnTimer[0] = ctx.executor().schedule(() -> {
                                if (!once.compareAndSet(false, true)) return;
                                log.warn(Lang.t("net.first-spawn-timeout", FIRST_SPAWN_TIMEOUT_MS, playerName));
                                firstSpawn = plain;
                                finishEnterPlay(ctx, null, null);
                            }, FIRST_SPAWN_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
                        } catch (java.util.concurrent.RejectedExecutionException closed) {
                            java.util.ArrayDeque<Object[]> q = pendingPlayFrames;
                            pendingPlayFrames = null;
                            releasePendingFrames(q);
                            return;
                        }
                        org.domi.furnace.server.world.RespawnFinder.worldSpawn(over, over.levelServices().gameRuleInt("spawnRadius"),
                                over.levelServices().worldAdventure(),
                                // Player 생성자가 이미 공유 스폰 (x+0.5, y+1, z+0.5) 에 놓았다 — 그 자리의 갓 만든 플레이어 문맥·보더 판정
                                org.domi.furnace.server.block.CollisionContext.newPlayer(ws.y() + 1), ws.x() + 0.5, ws.z() + 0.5, spot -> {
                                    try {
                                        onLoop(ctx, () -> {
                                            if (!once.compareAndSet(false, true)) return;
                                            spawnTimer[0].cancel(false);   // 남겨 두면 곧 나간 플레이어를 시한까지 붙든다
                                            firstSpawn = spot;
                                            finishEnterPlay(ctx, null, null);
                                        });
                                    } catch (java.util.concurrent.RejectedExecutionException closed) {
                                        java.util.ArrayDeque<Object[]> q = pendingPlayFrames;
                                        pendingPlayFrames = null;
                                        releasePendingFrames(q);
                                    }
                                });
                        return;
                    }
                    try {
                        onLoop(ctx, () -> finishEnterPlay(ctx, s, f));
                    } catch (java.util.concurrent.RejectedExecutionException closed) {
                        // 이벤트루프가 이미 끝났다(서버 종료) — 보관 패킷을 만질 스레드가 없으니 여기서 해제한다
                        java.util.ArrayDeque<Object[]> q = pendingPlayFrames;
                        pendingPlayFrames = null;
                        releasePendingFrames(q);
                    }
                };
                // 같은 UUID 의 퇴장 저장이 아직 플레이어 인벤토리 줄에서 떠지는 중이면 그 저장이 IO 에 들어간 뒤 읽는다(A04-02)
                if (!org.domi.furnace.server.entity.PlayerData.hasPendingSave(dir, uuid)) {
                    io.execute(read);   // 거부되면 아래 동기 경로
                    return;
                }
                org.domi.furnace.server.entity.PlayerData.afterPendingSaves(dir, uuid, () -> {
                    try {
                        io.execute(read);
                    } catch (java.util.concurrent.RejectedExecutionException closed) {
                        read.run();   // 종료 중: 이 스레드에서 바로 읽는다(이어서 이벤트 루프로 넘긴다)
                    }
                });
                return;
            } catch (java.util.concurrent.RejectedExecutionException e) {
                pendingPlayFrames = null;   // 종료 중 — 아래 동기 경로
            }
        }
        onEnterPlay(ctx, org.domi.furnace.server.entity.PlayerData.load(dir, uuid));
    }

    /** 파일을 읽기 직전의 플러그인 쓰기 번호({@link org.domi.furnace.server.entity.PlayerFileGate}). 읽는 스레드가 쓰고 이벤트 루프가 읽는다. */
    private volatile long playerFileStamp;
    /** 플러그인이 이 플레이어의 저장 파일을 다루는 동안 접속을 기다리는 한도의 끝(0 이면 기다리는 중이 아니다). 연결 스레드 전용. */
    private long playerFileDeadline;
    /** 들어오는 중 표시를 쥐고 있는가. 연결 스레드 전용(잡은 스레드가 푼다). */
    private boolean playerFileClaimed;

    /** 접속자 목록에 올렸거나 들어오기가 실패했다 — 들어오는 중 표시를 푼다(기다리던 플러그인이 접속자 목록을 다시 본다). 여러 번 불러도 된다. */
    private void leavePlayerFile() {
        if (!playerFileClaimed) return;
        playerFileClaimed = false;
        org.domi.furnace.server.entity.PlayerFileGate.entered(playerUuid, playerName);
    }

    /** 플러그인이 저장 파일을 오래 쥐면 이만큼 기다린 뒤 접속을 물린다(옛 내용으로 들이면 아이템이 복사된다). 클라이언트 읽기 한도(30초)보다 짧다. */
    static final long PLAYER_FILE_WAIT_MS = 20_000L;

    /**
     * 읽은 저장 데이터로 들어가도 되는가({@link org.domi.furnace.server.entity.PlayerFileGate}). 되면 들어오는 중으로 표시하고 참 — 부른 쪽이 같은 스레드에서, 접속자 목록에 올린 뒤 푼다.
     * 플러그인이 이 플레이어의 파일을 보거나 고치는 중이면 끝난 뒤, 이미 고쳤으면 바로 파일을 다시 읽고 거짓. 보관한 패킷은 그대로 둔다.
     */
    private boolean claimPlayerFile(ChannelHandlerContext ctx) {
        java.util.concurrent.atomic.AtomicBoolean once = new java.util.concurrent.atomic.AtomicBoolean();
        var deadline = new java.util.concurrent.ScheduledFuture<?>[1];
        Runnable again = () -> {   // 자리를 놓은 플러그인 스레드에서 불린다
            try {
                onLoop(ctx, () -> {
                    if (!once.compareAndSet(false, true)) return;
                    if (deadline[0] != null) deadline[0].cancel(false);
                    if (ctx.channel().isActive()) beginEnterPlay(ctx);
                });
            } catch (java.util.concurrent.RejectedExecutionException closed) {
                // 서버 종료 — 채널이 닫히며 정리한다
            }
        };
        switch (org.domi.furnace.server.entity.PlayerFileGate.enter(playerUuid, playerName, playerFileStamp, again)) {
            case GO -> {
                playerFileDeadline = 0;
                playerFileClaimed = true;
                return true;
            }
            case REREAD -> onLoop(ctx, () -> beginEnterPlay(ctx));
            case WAIT -> {
                long now = System.nanoTime();
                if (playerFileDeadline == 0) playerFileDeadline = now + PLAYER_FILE_WAIT_MS * 1_000_000L;
                deadline[0] = ctx.executor().schedule(() -> onLoop(ctx, () -> {
                    if (!once.compareAndSet(false, true)) return;
                    org.domi.furnace.server.entity.PlayerFileGate.giveUp(playerUuid, playerName, again);
                    if (!ctx.channel().isActive()) return;
                    log.warn(Lang.t("net.player-file-busy", PLAYER_FILE_WAIT_MS, playerName));
                    java.util.ArrayDeque<Object[]> q = pendingPlayFrames;
                    pendingPlayFrames = null;
                    releasePendingFrames(q);
                    kick(ctx, Text.translatable("multiplayer.disconnect.generic"));
                }), Math.max(0L, playerFileDeadline - now), java.util.concurrent.TimeUnit.NANOSECONDS);
            }
        }
        return false;
    }

    /**
     * 이벤트루프에서: 읽은 저장 데이터로 진입을 마치고 보관한 패킷을 도착 순서대로 처리한다. 접속 이벤트를 듣는 플러그인이 있으면 진입은 Paper 처럼
     * 전역 스레드에서 한다 — 그동안 받은 패킷은 계속 보관한다.
     */
    private void finishEnterPlay(ChannelHandlerContext ctx, org.domi.furnace.server.entity.PlayerData.Snapshot saved, Throwable fail) {
        if (!ctx.channel().isActive() || fail != null) {
            java.util.ArrayDeque<Object[]> queued = pendingPlayFrames;
            pendingPlayFrames = null;
            releasePendingFrames(queued);
            if (ctx.channel().isActive()) exceptionCaught(ctx, fail);   // 예전엔 channelRead0 예외 → exceptionCaught
            return;   // 읽는 동안 끊겼으면 플레이어를 만들지 않는다(저장할 것도 없다)
        }
        if (anySubscriber(
                org.domi.furnace.api.event.player.PlayerAdmitEvent.class, org.domi.furnace.api.event.player.PlayerCreateEvent.class,
                org.domi.furnace.api.event.player.PlayerSpawnLocationEvent.class, org.domi.furnace.api.event.player.PlayerChannelEvent.class, org.domi.furnace.api.event.player.PlayerJoinEvent.class,
                org.domi.furnace.api.event.player.PlayerCommandSendEvent.class) || firesAdvancementEvents()) {
            if (pendingPlayFrames == null) pendingPlayFrames = new java.util.ArrayDeque<>();
            boolean[] entered = new boolean[1];
            long until = System.nanoTime() + JOIN_WINDOW_WAIT_MS * 1_000_000L;
            // 못 들어갔으면(플러그인이 저장 파일을 다루는 중) 보관한 패킷을 그대로 두고 다시 읽을 때를 기다린다
            if (handToMain(ctx, () -> enterOnMain(ctx, saved, until, entered), t -> { if (entered[0] || t != null) replayPendingFrames(ctx, t); })) return;
        }
        if (!claimPlayerFile(ctx)) return;   // 플러그인이 저장 파일을 다루는 중 — 끝난 뒤 다시 읽어 들어온다
        Throwable failed = null;
        java.util.ArrayDeque<Object[]> queued = pendingPlayFrames;
        pendingPlayFrames = null;
        try {
            onEnterPlay(ctx, saved);
        } catch (Throwable t) {
            failed = t;
        } finally {
            leavePlayerFile();
        }
        pendingPlayFrames = queued;
        replayPendingFrames(ctx, failed);
    }

    /**
     * 전역 스레드에서 들어온다. 저장 파일의 자리는 여기서 잡는다 — 넘기기 전에 잡으면 앞서 줄 선 전역 스레드의 플러그인이 그 자리를 기다리고, 접속은 그
     * 플러그인이 끝나기를 기다린다. 플러그인이 만든 창의 자리(클릭·닫기와 겹치지 않게)는 전역 스레드를 세워 기다리지 않고, 못 잡으면 거짓을 돌려 다시 불린다.
     */
    private boolean enterOnMain(ChannelHandlerContext ctx, org.domi.furnace.server.entity.PlayerData.Snapshot saved, long until, boolean[] entered) {
        boolean windows = org.domi.furnace.server.menu.PluginWindowGate.used();
        if (windows && !org.domi.furnace.server.menu.PluginWindowGate.enter(MAIN_WINDOW_TRY_MS)) {
            if (System.nanoTime() < until) return false;
            windows = false;   // 더는 못 기다린다 — 접속 이벤트에서 알린다
        }
        try {
            if (!claimPlayerFile(ctx)) return true;
            entered[0] = true;
            try {
                onEnterPlay(ctx, saved);
            } finally {
                leavePlayerFile();
            }
            return true;
        } finally {
            if (windows) org.domi.furnace.server.menu.PluginWindowGate.leave();
        }
    }

    /** 이벤트루프에서: 진입이 끝났다(실패면 failed) — 보관한 패킷을 도착 순서대로 처리한다. */
    private void replayPendingFrames(ChannelHandlerContext ctx, Throwable failed) {
        completeDriven(failed);
        java.util.ArrayDeque<Object[]> queued = pendingPlayFrames;
        pendingPlayFrames = null;
        try {
            if (failed != null) {
                exceptionCaught(ctx, failed);
                return;
            }
            try {
                while (queued != null && !queued.isEmpty() && ctx.channel().isActive() && kickReason == null) {   // 생성 거부로 끊는 중이면 재생하지 않는다
                    Object[] q = queued.poll();
                    ByteBuf frame = (ByteBuf) q[1];
                    try {
                        dispatch(ctx, (Integer) q[0], frame);
                    } finally {
                        frame.release();
                    }
                    if (pendingPlayFrames != null) {
                        // 재생 중 재구성(play→config→ack)으로 새 진입이 시작됐다 — 남은 패킷은 새 진입 뒤로 넘겨 순서를 지킨다
                        while (!queued.isEmpty()) pendingPlayFrames.add(queued.poll());
                        break;
                    }
                }
            } catch (Throwable t) {
                exceptionCaught(ctx, t);
            }
        } finally {
            releasePendingFrames(queued);
        }
    }

    /** 들어오기가 끝났다(실패면 failed, 끊겨서 못 들어왔으면 그 사실). */
    private void completeDriven(Throwable failed) {
        var f = drivenEntered;
        if (f == null) return;
        drivenEntered = null;
        if (failed != null) f.completeExceptionally(failed);
        else if (player == null) f.completeExceptionally(new IllegalStateException("could not place player " + playerName));
        else f.complete(null);
    }

    private static void releasePendingFrames(java.util.ArrayDeque<Object[]> queued) {
        if (queued == null) return;
        Object[] q;
        while ((q = queued.poll()) != null) ((ByteBuf) q[1]).release();
    }

    /** 플러그인이 월드에 들어가기 직전에 거부했다: 월드에 넣기 전이라(this.player 가 비어 있다) 퇴장 처리·저장 없이 끊는다. */
    private void refuseEntry(ChannelHandlerContext ctx, Player p, Text why) {
        log.info("Disconnecting {} ({}): {}", playerName, loggableAddress(ctx), why.getString());
        if (p.apiHandle() instanceof org.domi.furnace.server.plugin.PlayerHandle ph) ph.dispose();
        this.joining = null;
        kick(ctx, why);
    }

    /** 월드에 들어오기 전에 끊겼다: 로그인·구성 단계 이벤트가 받은 플레이어를 접속 끊김으로 바꾸고 붙은 것을 걷는다(PlayerQuitEvent 는 없다). */
    private void discardEarlyPlayer() {
        Player p = earlyPlayer;
        if (p == null || driven) return;
        earlyPlayer = null;
        if (p.apiHandle() instanceof org.domi.furnace.server.plugin.PlayerHandle ph) ph.dispose();
        p.markDisconnected();
    }

    private void onEnterPlay(ChannelHandlerContext ctx, org.domi.furnace.server.entity.PlayerData.Snapshot saved) {
        Player early = earlyPlayer;
        earlyPlayer = null;
        int eid = early != null ? early.id() : idAllocator.next();
        int dimIndex = Math.max(0,
                registries().indexOf("minecraft:dimension_type", "minecraft:overworld"));
        org.domi.furnace.server.ServerCore coreJ = login.core;
        // 저장 데이터는 beginEnterPlay 가 먼저 읽었다 — 게임 모드·체력 등이 LoginPlay 부터 들어간다(바닐라 placeNewPlayer: load → loadGameTypes).
        // 바닐라 placeNewPlayer: 저장된 Dimension 의 레벨(없는 차원이면 경고 후 오버월드 — 위치는 저장된 그대로)
        if (saved != null && coreJ != null && saved.root() != null && saved.root().tags().get("Dimension") instanceof String savedDim) {
            World w = coreJ.world(savedDim);
            if (w != null) world = w;
            else log.warn("Unknown respawn dimension {}, defaulting to overworld", savedDim);
        }
        dimIndex = Math.max(0, registries().indexOf("minecraft:dimension_type", world.dimensionType().typeKey()));
        Player p = early != null ? early : new Player(eid, playerUuid, playerName, ctx.channel());
        if (early == null) {
            p.vitals().clientLoaded(false);
            var profileHook = login.profileForTest;
            if (profileHook != null) p.profileForTest(profileHook.apply(p.profile()));   // 시험 전용: 엔티티 UUID 와 다른 프로필(E11c-2a)
        }
        this.joining = p;
        p.endEntering();
        // 전역 스레드에서 도는 동안: LoginPlay 전에 처리기(PlayerCreateEvent 등)가 보낸 패킷이 이벤트 루프로 먼저 나가지 않게 조인 이벤트 직전까지 모은다
        if (mainRunner != null) p.holdSends();
        if (login.core != null) {
            login.core.plugins().packetsImpl().attach(p);   // 플러그인 패킷 리스너 — 첫 play 패킷(login)부터
            ChannelHooks hook = login.core.channelHooks();
            if (hook != null) hook.entering(ctx.channel(), p);   // 통로에 단 플러그인 처리기도 같은 때부터
        }
        p.clientBrand(clientBrand);   // 바닐라 클라이언트는 brand 를 구성 단계에서 보낸다 — Player 가 생기기 전이라 여기서 넘긴다
        p.pluginChannels(pluginChannels);
        p.dimension(world.dimension());
        if (driven) {   // 접속 전에 플러그인이 넣어 둔 물건(Paper 는 같은 인벤토리 객체다). 저장이 있으면 아래에서 덮인다
            var before = p.inventory();
            for (int i = 0; i < org.domi.furnace.server.entity.PlayerInventory.SIZE; i++) {
                if (!before.get(i).isEmpty()) inv.set(i, before.get(i));
            }
        }
        p.inventory(inv);
        p.inventoryHost(new Player.InventoryHost() {
            public ItemStack slot(int windowSlot) { return inv.get(windowSlot); }

            public org.domi.furnace.server.menu.MenuPlayer menuPlayer() { return menus; }

            @Override
            public org.domi.furnace.server.menu.BlockAccess blockMenuAccess(int x, int y, int z, java.util.Set<String> blocks, boolean force) {
                return ConnectionHandler.this.blockAccess(p, x, y, z, blocks, force);
            }

            @Override
            public void initMenu(org.domi.furnace.server.menu.AbstractContainerMenu menu) {
                menu.addSlotListener(menus);
                menu.setSynchronizer(menus);
            }

            public int selected() { return inv.selected(); }

            public void replace(int windowSlot, ItemStack expect, ItemStack now) {
                // 그 사이 인벤토리가 바뀌었으면 손대지 않는다. 클라이언트·inventory_changed 는 다음 틱 broadcastChanges 가.
                inv.replace(windowSlot, expect, now);
            }

            public void inventoryChanged(int windowSlot) { inventoryChangedLater(p, windowSlot); }

            public void openMerchant(org.domi.furnace.server.trade.Merchant merchant, Text title, int villagerLevel) { openMerchantScreen(merchant, title, villagerLevel); }

            public void closeContainer(org.domi.furnace.server.menu.AbstractContainerMenu expect) {
                closeContainer(expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.CANT_USE);
            }

            public void closeContainer(org.domi.furnace.server.menu.AbstractContainerMenu expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason) {
                try (var menuHeld = p.menuLock().hold()) {
                    if (p.containerMenu() == expect && p.hasOpenContainer()) ConnectionHandler.this.closeContainer(p, reason);
                }
            }

            public void closeContainerFromAnyThread(org.domi.furnace.server.menu.AbstractContainerMenu expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason) {
                // handleContainerClose 와 같은 규칙: 블록에 매인 창(상자 stopOpen·신호기 등)은 그 블록의 region 스레드에서 닫는다
                int[] bp = expect.containerBlockPos();
                Runnable close = () -> {
                    if (p.containerMenu() == expect && p.hasOpenContainer()) ConnectionHandler.this.closeContainer(p, reason);
                };
                if (bp == null) {
                    try (var menuHeld = p.menuLock().hold()) { close.run(); }
                } else {
                    world.runAt(bp[0], bp[2], region -> runOnBlockRegion(region, p, expect, bp, close));
                }
            }

            public void nmsCloseContainer(org.domi.furnace.server.menu.AbstractContainerMenu expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason,
                                          boolean close, boolean packet, boolean removed, boolean skipIfImmobile) {
                if (p.containerMenu() != expect) return;
                if (skipIfImmobile && (p.vitals().isDeadOrDying() || p.isSleeping())) return;   // Paper handleContainerClose: isImmobile
                ConnectionHandler.this.nmsCloseContainer(p, expect, reason, close, packet, removed);
            }

            public void nmsCloseContainerLater(org.domi.furnace.server.menu.AbstractContainerMenu expect, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason,
                                               boolean close, boolean packet, boolean removed, boolean skipIfImmobile) {
                int[] bp = expect.containerBlockPos();   // 블록 매인 창만 온다(다른 region 의 틱 스레드가 기다릴 수 없을 때)
                world.runAt(bp[0], bp[2], region -> runOnBlockRegion(region, p, expect, bp,
                        () -> nmsCloseContainer(expect, reason, close, packet, removed, skipIfImmobile)));
            }

            public boolean menuStillValid(org.domi.furnace.server.menu.AbstractContainerMenu menu) { return menu.stillValid(menus); }

            public void validateBlockMenu(org.domi.furnace.server.world.Region region, org.domi.furnace.server.menu.AbstractContainerMenu menu) {
                int[] bp = menu.containerBlockPos();
                try (var menuHeld = p.menuLock().hold()) {
                    if (p.containerMenu() != menu) return;
                    org.domi.furnace.server.world.MenuBlockContext.runIn(region, () -> {
                        // force 작업 창: stillValid 가 늘 참이고 청크도 부르지 않는다(Paper). 용기 창은 거리만 빼고 청크·용기는 계속 본다(사라진 용기에 쓰지 않게).
                        if (bp != null && !menu.checkReachable && !(menu instanceof org.domi.furnace.server.menu.ContainerBackedMenu)) return;
                        if (bp == null || !region.chunkLoaded(ChunkPos.ofBlock(bp[0], bp[2]))) ConnectionHandler.this.closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.UNLOADED);
                        else if (!menu.stillValid(menus)) ConnectionHandler.this.closeContainer(p, menu.invalidCloseReason());
                    });
                }
            }

            public void openHorseInventory(org.domi.furnace.server.entity.AbstractHorse horse, org.domi.furnace.server.menu.Container container) {
                int columns = horse.inventoryColumns();   // 말 region 에서 읽어 둔다
                queueMenuTask(ctx, p, () -> ConnectionHandler.this.openHorseInventory(p, horse, container, columns));
            }

            public void openEnderChest(Player owner) {
                queueMenuTask(ctx, p, () -> ConnectionHandler.this.openEnderChest(p, owner));   // 앞서 부른 closeMenu 가 이 창을 닫지 않게
            }

            public void openContainerAt(int x, int y, int z) {
                onLoop(ctx, () -> ConnectionHandler.this.openContainer(x, y, z));
            }

            public void retitleOpenContainer(Text title) {
                queueMenuTask(ctx, p, () -> {
                    try (var menuHeld = p.menuLock().hold()) {
                        var menu = p.containerMenu();
                        if (menu == null || menu == p.inventoryMenu()) return;
                        menus.out(new OpenScreen(menu.containerId, menuTypeId(menu), p.localize(title)));
                        menu.sendAllDataToRemote();
                    }
                });
            }

            public void openPlayerView(Player target) {
                queueMenuTask(ctx, p, () -> ConnectionHandler.this.openPlayerView(p, target));
            }

            public void openStorageAt(int x, int y, int z) {
                queueMenuTask(ctx, p, () -> ConnectionHandler.this.openContainer(x, y, z, null, true));
            }

            public void openBlockMenu(org.domi.furnace.api.menu.BlockMenu kind, int x, int y, int z, boolean force, Text title,
                    java.util.concurrent.CompletableFuture<Boolean> done) {
                Runnable open = () -> {
                    try {
                        boolean opened = switch (kind) {
                            case CRAFTING_TABLE -> ConnectionHandler.this.openCraftingTable(x, y, z, force, title);
                            case ANVIL -> ConnectionHandler.this.openAnvil(x, y, z, force, title);
                            case LOOM -> ConnectionHandler.this.openLoom(x, y, z, force, title);
                            case GRINDSTONE -> ConnectionHandler.this.openGrindstone(x, y, z, force, title);
                            case STONECUTTER -> ConnectionHandler.this.openStonecutter(x, y, z, force, title);
                            case CARTOGRAPHY_TABLE -> ConnectionHandler.this.openCartography(x, y, z, force, title);
                            case SMITHING_TABLE -> ConnectionHandler.this.openSmithing(x, y, z, force, title);
                            case ENCHANTING_TABLE -> ConnectionHandler.this.openEnchanting(x, y, z, force, title);
                            default -> ConnectionHandler.this.openDetachedMenu(kind, x, y, z, title);
                        };
                        done.complete(opened);
                    } catch (Throwable e) {
                        done.completeExceptionally(e);
                    }
                };
                // 부른 쪽이 결과를 막고 기다릴 수 있다. 연결 스레드나 틱 스레드(전역·region)면 이 자리에서 — 다른 데 넣고 기다리면 그 일을 할 스레드가 스스로를 기다린다
                if (onConnectionThread()) {
                    open.run();
                    return;
                }
                if (scheduler.isTickThread()) {
                    try (var access = org.domi.furnace.server.world.RegionBorrow.open()) {
                        // 창 잠금을 두고 플레이어 region 과 서로 기다리지 않게 그 region 부터 빌린다
                        if (p.ownerRegion == null || org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion)) {
                            runMenuTasks();   // 앞서 부른 closeMenu·openMenu 가 이 창 뒤로 밀리지 않게
                            open.run();
                            return;
                        }
                    }
                    onLoopAwaited(ctx, open);
                    return;
                }
                onLoopAwaited(ctx, () -> onPlayerRegion(ctx, p, open, org.domi.furnace.api.event.inventory.InventoryOpenEvent.class,
                        org.domi.furnace.api.event.inventory.InventoryCloseEvent.class));
            }

            public void openPluginMenu(org.domi.furnace.server.plugin.MenuSession session) {
                queueMenuTask(ctx, p, () -> ConnectionHandler.this.openPluginMenu(p, session));
            }

            public void retitlePluginMenu(org.domi.furnace.server.plugin.MenuSession session, Text title) {
                ConnectionHandler.this.retitlePluginMenu(p, session, title);
            }

            public void menuTask(Runnable task) { ConnectionHandler.this.queueMenuTask(ctx, p, task); }

            public void requestRespawn() { onLoop(ctx, () -> ConnectionHandler.this.requestRespawn(ctx, true)); }

            public boolean respawn(boolean keepAll, RemovalReason removal, RespawnReason reason, World at, org.domi.furnace.api.world.Location spot) {
                return respawnForPlugin(ctx, p, keepAll, removal, reason, at, spot);
            }

            public Text leave(Text message, Text why, boolean broadcast) { return leaveForPlugin(ctx, p, message, why, broadcast); }

            public boolean switchToConfig(Runnable held) { return switchToConfigForPlugin(ctx, p, held); }

            public void saveData(java.util.concurrent.CompletableFuture<Void> written) {
                onConnection(() -> afterDeath(ctx, () -> {   // 위치(ix…)는 이 연결 스레드의 것
                    World w = world;
                    writePlayerSnapshot(p, w, ix, iy, iz, iyaw, ipitch, org.domi.furnace.server.entity.PlayerData.nextSeq(), false, written);
                    var io = w.playerIo();
                    var dir = w.worldDir();
                    p.runOnOwner(() -> {
                        org.domi.furnace.server.entity.PlayerVehicleSave.autosave(p, io, dir);   // RootVehicle·ender_pearls 는 주인 region 이 덧쓴다
                        org.domi.furnace.server.entity.PlayerPearlSave.autosave(p, io, dir);
                    });
                }), written);
            }

            public void readData(java.util.concurrent.CompletableFuture<org.domi.furnace.server.entity.PlayerData.Snapshot> read) {
                onConnection(() -> {
                    World w = world;
                    w.playerIo().execute(() -> {   // 저장과 같은 직렬 실행기 — 앞서 부른 saveData 가 쓴 파일을 읽는다
                        try {
                            read.complete(org.domi.furnace.server.entity.PlayerData.load(w.worldDir(), p.uuid()));
                        } catch (Throwable t) {
                            read.completeExceptionally(t);
                        }
                    });
                }, read);
            }

            /** 이 연결 스레드에서(이미 그 스레드면 바로) 돌린다. 던지면 done 을 실패로. */
            private void onConnection(Runnable task, java.util.concurrent.CompletableFuture<?> done) {
                Runnable guarded = () -> {
                    try {
                        task.run();
                    } catch (Throwable t) {
                        done.completeExceptionally(t);
                    }
                };
                if (onConnectionThread()) guarded.run();
                else onLoopAwaited(ctx, guarded);
            }

            public void openEntityContainer(org.domi.furnace.server.entity.ContainerEntity entity) {
                // createMenu: 전리품 표가 있으면 관전자는 못 열고, 아니면 연 플레이어로 표를 푼다(엔티티 region 에서)
                boolean blocked = entity.lootTable() != null && p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR;
                org.domi.furnace.server.ServerCore c = login.core;
                if (!blocked && c != null) c.unpackLoot(entityWorld(entity), entity, p);
                Text title = entity.containerTitle();   // 이름·팀은 엔티티 region 에서 읽는다
                boolean hopper = entity instanceof org.domi.furnace.server.entity.MinecartHopper;
                queueMenuTask(ctx, p, () -> ConnectionHandler.this.openEntityContainer(p, entity, blocked, title, hopper));
            }

            public int permissionLevel() {
                org.domi.furnace.server.ServerCore c = login.core;
                return c == null ? 0 : c.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(p));
            }

            public boolean mayInteract(int x, int z) {
                org.domi.furnace.server.ServerCore c = login.core;
                return c == null || c.mayInteract(p, x, z);
            }

            public boolean allowBreak(int x, int y, int z, int state) { return breakDecision(x, y, z, state, 0).allowed(); }

            public boolean controlsBreak() {
                org.domi.furnace.server.ServerCore c = login.core;
                return c != null && (c.events().hasSubscribers(org.domi.furnace.api.event.block.BlockBreakEvent.class)
                        || c.events().hasSubscribers(org.domi.furnace.api.event.block.BlockDropItemEvent.class));
            }

            public org.domi.furnace.server.block.BlockBreaking.BreakDecision breakDecision(int x, int y, int z, int state, int exp) {
                org.domi.furnace.server.ServerCore c = login.core;
                if (c == null || !c.events().hasSubscribers(org.domi.furnace.api.event.block.BlockBreakEvent.class)) {
                    return new org.domi.furnace.server.block.BlockBreaking.BreakDecision(true, true, exp);
                }
                var ev = c.events().call(new org.domi.furnace.api.event.block.BlockBreakEvent(p.dimension(),
                        new org.domi.furnace.api.world.BlockPos(x, y, z), world.blockRegistry().nameOf(state), c.plugins().player(p), exp));
                return new org.domi.furnace.server.block.BlockBreaking.BreakDecision(!ev.isCancelled(), ev.dropItems(), ev.expToDrop());
            }
        });
        var vitals = p.vitals();
        if (coreJ != null) vitals.env(coreJ.vitalsEnv());
        vitals.deathListener((keepInventory, drops, originals, keep) -> onDeath(p, region -> onPlayerDied(region, keepInventory, drops, originals, keep)));
        if (saved != null && saved.root() != null) {
            p.loadAttributes(saved.root());   // 바닐라 순서: attributes → active_effects → Health
            vitals.load(saved.root());
            p.loadSleepTimer(saved.root());
        }
        org.domi.furnace.server.world.GameMode forced = coreJ != null ? coreJ.forcedGameMode() : null;
        org.domi.furnace.server.world.GameMode defaultMode = coreJ != null ? coreJ.defaultGameMode() : org.domi.furnace.server.world.GameMode.CREATIVE;
        vitals.loadGameTypes(saved != null ? saved.root() : null, forced != null ? forced : defaultMode, forced != null);
        var prevMode = vitals.previousGameMode();
        p.connection(info);
        p.remoteAddress(clientAddress(ctx));
        p.haProxyAddress(ProxyProtocolHandler.sourceOf(ctx.channel()) != null ? ctx.channel().remoteAddress() : null);   // Paper: PROXY 머리가 있었으면 프록시 쪽 주소
        // 구성 단계로 되돌아갔다가 다시 들어오는 접속은 로그인을 거치지 않아 새 객체다 — 권한 플러그인이 붙을 수 있게 여기서 부른다.
        if (coreJ != null && !driven && p != admitted && coreJ.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerAdmitEvent.class)) {
            Text why = callAdmitEvent(p, org.domi.furnace.api.event.player.PlayerLoginEvent.Result.ALLOWED, null);
            if (why != null) { refuseEntry(ctx, p, why); return; }
        }
        admitted = null;
        // 플러그인 PlayerCreateEvent: 저장 데이터를 읽은 직후·플레이 패킷(login·권한·명령 트리) 전 — 여기서 붙인 권한이 첫 명령 트리부터 반영된다.
        if (coreJ != null && coreJ.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerCreateEvent.class)) {
            var created = coreJ.events().call(new org.domi.furnace.api.event.player.PlayerCreateEvent(coreJ.plugins().player(p), info, driven));
            if (!created.isAllowed()) { refuseEntry(ctx, p, created.kickMessage()); return; }
        }
        // 첫 위치: 저장된 자리, 없으면 흩뿌린 월드 스폰(새 플레이어 — 회전 0, ServerPlayer 생성자), 그것도 없으면 월드 기본 스폰.
        SpawnPoint fallbackSpawn = world.defaultSpawn();
        var first = firstSpawn;
        firstSpawn = null;
        // Paper placeNewPlayer: 저장이 없는 플레이어는 플러그인이 둔 자리가 아니라 그 월드의 스폰에 선다
        if (driven && saved == null) first = drivenSpawn();
        double sx = saved != null ? saved.x() : first != null ? first.x() : fallbackSpawn.playerX();
        double sy = saved != null ? saved.y() : first != null ? first.y() : fallbackSpawn.playerY();
        double sz = saved != null ? saved.z() : first != null ? first.z() : fallbackSpawn.playerZ();
        float syaw = saved != null ? saved.yaw() : first != null ? first.yaw() : 0.0F;
        float spitch = saved != null ? saved.pitch() : 0f;
        // 플러그인 PlayerSpawnLocationEvent: 차원을 알리기(LoginPlay) 전에 첫 위치·차원을 바꿀 수 있다. 없는 차원이면 무시.
        if (coreJ != null && coreJ.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerSpawnLocationEvent.class)) {
            var ev = coreJ.events().call(new org.domi.furnace.api.event.player.PlayerSpawnLocationEvent(coreJ.plugins().player(p),
                    new org.domi.furnace.api.world.Location(world.dimension(), sx, sy, sz, syaw, spitch), saved == null));
            org.domi.furnace.api.world.Location l = ev.spawnLocation();
            World target = coreJ.world(l.world());
            if (target == null) {
                log.warn(Lang.t("net.spawn-location-unknown-dimension", l.world(), playerName));
            } else if (Double.isFinite(l.x()) && Double.isFinite(l.y()) && Double.isFinite(l.z())) {
                if (target != world) {
                    world = target;
                    p.dimension(world.dimension());
                    dimIndex = Math.max(0, registries().indexOf("minecraft:dimension_type", world.dimensionType().typeKey()));
                }
                sx = l.x(); sy = l.y(); sz = l.z(); syaw = l.yaw(); spitch = l.pitch();
            }
        }
        // 바닐라처럼 서버의 view distance를 보낸다(클라 렌더 거리는 min(자기 설정, 이 값)). 스트리밍은 Player.viewDistance(= min(서버, 클라 요청))로 한다.
        enterDistances(p);
        if (coreJ != null) {
            var props = coreJ.settings().get();
            var rules = coreJ.rulesOf(world);
            var level = coreJ.levelData();
            vitals.setReducedDebugInfo(rules.getBoolean("reducedDebugInfo"));
            send(ctx, new LoginPlay(eid, coreJ.difficultyOf(world).hardcore(), loginLevelKeys(coreJ),
                    login.maxPlayers, p.sendCap(), p.sentTickDistance(), rules.getBoolean("reducedDebugInfo"),
                    !rules.getBoolean("doImmediateRespawn"), rules.getBoolean("doLimitedCrafting"), dimIndex, world.dimension(),
                    coreJ.clientHashedSeed(world), vitals.gameMode().id(), prevMode == null ? -1 : prevMode.id(),
                    world.isDebugLevel(), world.isFlatLevel(), vitals.lastDeathDimension(), vitals.lastDeathPos(), world.seaLevel(), coreJ.enforceSecureProfile()));
            send(ctx, coreJ.difficultyPacket(world));   // Paper PlayerList.placeNewPlayer: 들어간 월드의 level.dat 값
        } else {
            send(ctx, new LoginPlay(eid, "minecraft:overworld", dimIndex, world.viewDistance()));
            send(ctx, new ChangeDifficulty(1, false));          // 바닐라 기본 easy
        }
        send(ctx, vitals.abilitiesPacket());
        // 바닐라 placeNewPlayer: 능력 → 손에 든 슬롯 → 레시피 목록 → 권한·명령 → 레시피 북 INIT
        if (saved != null && saved.root() != null) {
            int saved0 = saved.root().getIntOr0("SelectedItemSlot");
            if (saved0 >= 0 && saved0 < 9) inv.setSelected(saved0);
        }
        send(ctx, new SetHeldSlot(inv.selected()));
        org.domi.furnace.server.ServerCore core = login.core;
        var recipes = core != null ? core.recipes() : null;
        if (recipes != null) send(ctx, new org.domi.furnace.server.net.protocol.play.UpdateRecipes(recipes.networkBody()));
        if (core != null) {
            // 바닐라 placeNewPlayer → sendPlayerPermissionLevel: 권한 레벨 이벤트 + 쓸 수 있는 명령 트리
            int level = core.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(p));
            send(ctx, org.domi.furnace.server.net.protocol.play.EntityEvent.permissionLevel(eid, level));
            // 바닐라 sendCommands 처럼 플레이어 소스로 거른다 — 플러그인 명령의 권한(PlayerCreateEvent 에서 붙인 첨부 포함)이 첫 트리부터 맞다.
            // PlayerCommandSendEvent 구독자가 있으면 Paper 처럼 PlayerJoinEvent 뒤에 보낸다(Paper 는 트리를 비동기로 만들어 메인에서 이벤트·전송 — Join 뒤).
            // 거르지 않은 트리를 먼저 보냈다 다시 보내면 숨길 명령이 새므로 구독자가 있으면 여기서는 보내지 않는다.
            deferCommandTree = core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerCommandSendEvent.class)
                    || core.events().hasSubscribers(org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent.class);
            if (!deferCommandTree) {
                send(ctx, core.commands().treeFor(org.domi.furnace.server.command.CommandSource.player(core, p)));
            }
        }
        if (saved != null && saved.root() != null && saved.root().tags().get("recipeBook") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound book) {
            p.recipeBook().load(book, recipes);
        }
        send(ctx, p.recipeBook().settingsPacket());
        if (recipes != null) send(ctx, p.recipeBook().initialPacket(recipes));
        // 첫 위치(sx..spitch)는 위에서 정했다(PlayerSpawnLocationEvent). 나침반 스폰은 들어갈 차원의 것.
        SpawnPoint defaultSpawn = world.defaultSpawn();
        if (saved != null) inv.load(saved.slots());
        menus = new ServerMenus(p);
        p.initMenus(new org.domi.furnace.server.menu.InventoryMenu(inv, menus));
        if (!driven || saved != null) {
            p.enderChest().load(org.domi.furnace.server.entity.PlayerData.enderItemsFromNbt(saved != null ? saved.root() : null,
                    org.domi.furnace.server.entity.EnderChestInventory.SIZE));
        }
        p.inventoryMenu().addSlotListener(menus);   // 바닐라 initInventoryMenu: 리스너(inventory_changed) 먼저, 동기기는 첫 패킷 때
        spawnX = sx; spawnY = sy; spawnZ = sz; spawnYaw = syaw; spawnPitch = spitch;
        ix = sx; iy = sy; iz = sz; iyaw = syaw; ipitch = spitch; ig = true;
        // 바닐라 placeNewPlayer 처럼 레벨 정보(보더·시간·인벤토리)를 보내기 전에 접속자 목록에 올린다 — 명령·방송이 곧바로 이 플레이어를 본다.
        p.profileProperties(profileProperties);
        // 플러그인이 만든 플레이어의 클라이언트 설정은 만들 때 객체에 넣었다(Paper ServerPlayer 생성자) — 이 연결에는 받은 설정이 없다
        int madeVisibility = driven ? p.chat().visibility() : 0;
        if (!driven) {
            p.allowsListing(clientAllowsListing);
            p.clientInfoRaw(clientRawViewDistance, clientChatColors, clientTextFiltering, clientParticleStatus);
        }
        if (login.core != null) {
            org.domi.furnace.server.ServerCore core0 = login.core;
            p.chat(new org.domi.furnace.server.chat.PlayerChatState(playerUuid, core0::enforceSecureProfile));
        }
        p.chat().visibility(driven ? madeVisibility : chatVisibility);
        if (!driven) {
            p.locale(clientLocale);
            p.clientOptions(clientSkinParts, clientMainArm);
        }
        log.info("{}[{}] logged in with entity id {} at ({}, {}, {})", p.name(), loggableAddress(ctx), eid, sx, sy, sz);
        // 서버 쪽 위치도 지금 정한다 — 조인 이벤트(region 편입 전)의 getLocation·상대 텔레포트가 스폰 자리를 본다(Paper: 이미 그 자리의 ServerPlayer).
        // 아직 어느 region 에도 없어 이 연결 스레드가 쓴다.
        p.setPosRaw(sx, sy, sz);
        p.setRotRaw(syaw, spitch);
        p.publishPosition(sx, sy, sz, syaw, spitch, true);
        p.pushTeleport(sx, sy, sz);
        p.clientViewDistance(clientViewDistance);
        this.player = p;
        // 서버가 플레이어를 옮긴다(엔더 진주 등): 어느 스레드에서 불러도 IO 스레드에서 한다.
        p.teleporter(t -> runTeleport(ctx, () -> {
            if (t.length == 0) { resyncPosition(ctx); return; }   // Player.resyncPosition: 내린 뒤 지금 자리
            if (t.length >= 11) { teleportPlayerFlagged(ctx, t); return; }   // Player.relativeCorrectTo·sendTeleport: 축별 상대 깃발
            if (t.length == 8) { teleportPlayerRelative(ctx, t[0], t[1], t[2], t[5], t[6], t[7]); return; }   // Player.teleportRelative
            if (t.length >= 5) { iyaw = (float) t[3]; ipitch = (float) t[4]; }
            teleportPlayer(ctx, t[0], t[1], t[2]);
        }));
        p.joinHurry(() -> {
            try {
                onLoop(ctx, this::cutSpawnWait);
            } catch (java.util.concurrent.RejectedExecutionException ignored) {   // 이벤트 루프가 닫혔다(끊기는 중) — 들어갈 일이 없다
            }
        });
        p.connectionTasks(r -> onLoop(ctx, r));   // 텔레포트 뒤에 이어 할 일(탈것째 관문을 건넌 승객 편입)
        // 플러그인 다른 월드 텔레포트: 조인 이벤트 안(이 연결 스레드)이면 Paper 처럼 그 자리에서 옮기고 접속 순서를 목적 월드에서 잇는다. 퇴장 이벤트
        // 안이면 그 자리에서 옮겨 이어서 뜨는 저장이 목적 월드·자리를 쓴다.
        // 그 밖에는 소유 region 이 다음 틱에 떼어 보낸다(목적 region 이 changeForPlugin 으로 돌려준다).
        p.worldTeleporter(req -> {
            if (joinEventRunning && onConnectionThread()) {
                joinWorldChange(ctx, req);
            } else if (quitEventRunning && onConnectionThread()) {
                quitWorldChange(ctx, req);
            } else {
                p.requestWorldTeleport(req);
                p.hurryJoin();   // 아직 region 에 없으면 꺼내 줄 region 이 생기게
            }
        });
        p.profileRefresher(v -> onLoop(ctx, () -> refreshAfterProfileChange(ctx, v)));   // setPlayerProfile 뒤 본인 화면(Paper refreshPlayer)
        // 차원 이동 도착(목적 region 스레드에서 부른다): 연결 스레드에서 리스폰 패킷부터 보내고 목적 region 에 넣는다.
        // 패킷을 다 보내면 handoff 로 편입을 넘긴다 — 기다리던 목적 region 이 그 자리에서 편입한다(같은 틱 도착, M10).
        p.dimensionChanger(new Player.DimensionChanger() {
            @Override public void change(World target, org.domi.furnace.server.entity.TeleportTransition t, int cooldown) {
                Player.ArrivalHandoff h = new Player.ArrivalHandoff();
                h.detach();   // 기다리는 쪽 없음 — 보낸 뒤 편입 작업을 보낸다
                change(target, t, cooldown, h);
            }

            @Override public void change(World target, org.domi.furnace.server.entity.TeleportTransition t, int cooldown, Player.ArrivalHandoff handoff) {
                onLoop(ctx, () -> applyDimensionChange(ctx, target, t, cooldown, handoff));
            }

            @Override public void changeForPlugin(World target, org.domi.furnace.server.entity.TeleportTransition t, Player.ArrivalHandoff handoff,
                                                  java.util.function.Consumer<Boolean> done) {
                onLoop(ctx, () -> applyPluginWorldChange(ctx, target, t, handoff, done));
            }
        });
        joinSavedRoot = saved != null ? saved.root() : null;   // RootVehicle 은 region 에 들어간 뒤 태운다
        p.loginTime = System.currentTimeMillis();   // Paper placeNewPlayer 첫 줄
        if (saved != null && saved.root() != null) {
            p.loadPlayHistory(saved.root());
            p.loadEnteredNether(saved.root());
            p.seenCredits = saved.root().getBoolean("seenCredits");
            p.loadTags(saved.root());
            p.loadPersistentData(saved.root());
            p.loadShoulders(saved.root());
            p.loadFire(saved.root());
            p.loadMotion(saved.root());
        }
        // Paper placeNewPlayer(Fire-PlayerJoinEvent-when-Player-is-actually-ready): 위치 → server_data → 접속자 목록에 넣기(탭·추적 보류)
        // → 보스바 → PlayerJoinEvent·접속 알림 → 탭(본인, 그다음 기존 접속자) → sendLevelInfo → 청크 중심 → 인벤토리
        send(ctx, new SyncPlayerPosition(sx, sy, sz, syaw, spitch, SPAWN_TELEPORT_ID));
        pendingTeleportId = SPAWN_TELEPORT_ID; // 스폰 청크 도착(타이머)까지 클라 이동 무시
        if (coreJ != null) send(ctx, new org.domi.furnace.server.net.protocol.play.ServerData(
                Motd.parse(login.motd), login.faviconBytes()));
        // 조인 이벤트 안에서 getOnlinePlayers·명령·방송이 이 플레이어를 본다(Paper 는 이벤트 전에 players 에 넣는다). 다른 접속자의 탭·엔티티에는
        // 이벤트가 끝나 접속 탭을 보낸 뒤에 올라간다(Paper supressTrackerForLogin·sentListPacket) — 그때까지 관찰자 region 이 건너뛴다.
        p.holdTabListing();
        world.playerOnline(p);   // 해제는 소유 region이 disconnect 처리 때
        if (coreJ != null) coreJ.applyPlayerDistances(p, false, false);   // login 패킷 뒤 접속자 목록에 들기 전에 바뀐 월드 거리
        leavePlayerFile();   // 이제 플러그인이 접속한 플레이어로 본다 — 저장 파일은 이 접속의 것이다
        world.updateSleepingPlayerList();   // ServerLevel EntityCallbacks.onTrackingStart
        // 조인 이벤트 처리기가 읽는 상태(발전 과제·통계·스코어보드)는 이벤트 전에 붙인다 — Paper 는 ServerPlayer 를 만들 때 이미 있다.
        var advancements = coreJ != null ? coreJ.attachAdvancements(p) : null;
        if (p.stats() == null && org.domi.furnace.server.item.ItemContext.installed()) {   // 통계(world/stats/<uuid>.json) — 바닐라 placeNewPlayer 가 markAllDirty
            var st = new org.domi.furnace.server.stats.PlayerStats(world.worldDir(), p.uuid());
            st.markAllDirty();
            p.stats(st);
        }
        if (coreJ != null) p.scoreboard(coreJ.scoreboard());
        if (login.core != null) login.core.scoreboard().sendTo(p);   // 바닐라 placeNewPlayer: updateEntireScoreboard 뒤 접속 알림
        if (login.core != null) login.core.plugins().sendRegisteredChannels(p);   // CraftBukkit sendSupportedChannels: 서버 플러그인이 받는 채널을 알린다
        // CraftBukkit 은 구성 단계의 REGISTER 마다 PlayerRegisterChannelEvent 를 부른다 — 그때 알린 채널을 접속 알림 직전에 한꺼번에
        if (login.core != null) fireChannelEvents(p, java.util.List.copyOf(pluginChannels.snapshot()), org.domi.furnace.api.event.player.PlayerChannelEvent.Action.REGISTER);
        if (login.core != null) login.core.customBossEvents().onPlayerConnect(p);   // Paper: 조인 이벤트 전(addNewPlayer 와 함께)
        Text joinMessage;
        // Paper placeNewPlayer 는 이벤트 뒤 sendLevelInfo 를 접속한 월드(worldserver1)로 한다 — 이벤트에서 다른 월드로 옮겼어도
        final World loginWorld = world;
        p.releaseSends();
        joinEventRunning = true;   // 이벤트 안 텔레포트는 Paper 처럼 이벤트 중에 보내고 위치를 바꾼다(아래 청크 중심·스폰 청크가 그 자리를 쓴다)
        try {
            joinMessage = login.core != null ? callJoinEvent(login.core, p) : null;
        } finally {
            joinEventRunning = false;
        }
        // CraftBukkit: 조인 이벤트에서 내보냈으면(isAcceptingMessages 거짓) 접속 알림·탭·레벨 정보 없이 끝낸다 — 다른 접속자의 탭에도 올라가지 않는다.
        // 남은 정리(퇴장 이벤트·저장·접속자 목록에서 빼기)는 연결이 닫힐 때 channelInactive 가 한다.
        if (p.kickReason() != null || !ctx.channel().isActive()) return;
        int effVd = p.viewDistance();   // 이벤트에서 다른 월드로 옮겼으면 그 월드 시야 — 스폰 청크도 그 모양으로
        if (joinMessage != null) login.core.broadcastSystemMessage(joinMessage, false);   // 접속 알림은 내보내기를 확인한 뒤(Paper)
        // 접속 탭: 본인 항목 먼저, 그다음 이 플레이어가 볼 수 있는 기존 접속자를 한 패킷으로(없으면 보내지 않는다 — Paper
        // Use-single-player-info-update-packet-on-join). 조인 이벤트에서 숨긴 접속자는 처음부터 빠진다. 아직 adopt 전이라 p.listed()는 이 스레드 전용.
        Player.ProfileState ps = p.profileState();   // 조인 이벤트에서 바꿨으면 새 프로필(Paper: 탭을 보내기 전엔 gameProfile 만 바꾼다)
        Player.ListName pn = p.listName();
        send(ctx, new org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate(java.util.List.of(org.domi.furnace.server.world.Region.tabEntry(p, ps, pn, p.uuid()))));
        p.listed().put(p.entityId(), new Player.Listed(p.uuid(), ps.generation(), pn.generation()));
        java.util.List<org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate.Entry> existing = new java.util.ArrayList<>();
        for (Player b : world.onlinePlayers()) {
            // 아직 조인 이벤트 중인 다른 접속자는 그쪽이 보류를 풀 때 이 플레이어의 region 이 올린다
            if (b == p || b.isDisconnected() || b.tabListingHeld() || !org.domi.furnace.server.entity.view.EntityViewRules.canSee(p, b.uuid())) continue;
            Player.ProfileState bs = b.profileState();
            Player.ListName bn = b.listName();
            existing.add(org.domi.furnace.server.world.Region.tabEntry(b, bs, bn, b.uuid()));
            p.listed().put(b.entityId(), new Player.Listed(b.uuid(), bs.generation(), bn.generation()));
        }
        if (!existing.isEmpty()) send(ctx, new org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate(existing));
        p.releaseTabListing();   // 이제 다른 접속자의 region 이 다음 틱에 이 플레이어를 탭·엔티티에 올린다(Paper sentListPacket = true)
        // 바닐라 sendLevelInfo: 보더 → 시간 → 월드 공유 스폰(나침반) → 비 → 청크 대기 → 틱 상태
        send(ctx, coreJ != null ? InitializeBorder.of(coreJ.commandBorder(loginWorld)) : InitializeBorder.vanillaDefault());
        if (coreJ != null) {
            send(ctx, loginWorld.clock().timePacket(coreJ.rulesOf(loginWorld)));
        } else {
            send(ctx, new SetTime(world.gameTime(), world.dayTime(), true));
        }
        send(ctx, defaultSpawnPacket(world));
        if (coreJ != null && loginWorld.clock().isRaining() && loginWorld.dimensionType().hasSkyLight()) {
            // Paper PlayerList.sendLevelInfo: setPlayerWeather(DOWNFALL, false)(날씨를 정했으면 건너뜀) → updateWeather(-비, 비, -천둥, 천둥)
            if (player != null) {
                player.setPlayerWeather(org.domi.furnace.api.entity.PlayerWeather.DOWNFALL, false);
                player.updatePluginWeather(-loginWorld.clock().rainLevel(), loginWorld.clock().rainLevel(), -loginWorld.clock().thunderLevel(), loginWorld.clock().thunderLevel());
            } else {   // 플레이어 객체가 아직 없으면 기존 바닐라 패킷
                send(ctx, new GameEvent(GameEvent.START_RAINING, 0f));
                send(ctx, new GameEvent(GameEvent.RAIN_LEVEL_CHANGE, loginWorld.clock().rainLevel()));
                send(ctx, new GameEvent(GameEvent.THUNDER_LEVEL_CHANGE, loginWorld.clock().thunderLevel()));
            }
        }
        send(ctx, new GameEvent(GameEvent.START_WAITING_FOR_CHUNKS, 0f));
        send(ctx, new org.domi.furnace.server.net.protocol.play.TickingState(loginWorld.effectiveTickRate(), loginWorld.tickState().frozen()));
        send(ctx, new org.domi.furnace.server.net.protocol.play.TickingStep(loginWorld.tickState().globalStepsLeft()));
        for (Packet effectPacket : p.vitals().effectPackets()) send(ctx, effectPacket);   // 바닐라: sendLevelInfo 다음 활성 효과
        // 조인 이벤트에서 옮겼으면 그 자리(ix·iz)가 청크 중심 — Paper 는 틱에서 지금 위치 둘레 청크를 보낸다(스폰 자리 청크를 보내지 않는다).
        final double cx = ix, cz = iz;
        ChunkPos centerCp = ChunkPos.ofBlock(cx, cz);
        // SetCenterChunk 먼저 — 클라 viewCenter를 스폰으로 맞춰 스폰 청크가 "not in view range"로 안 버려지게.
        send(ctx, new SetCenterChunk(centerCp.x(), centerCp.z()));
        // 서버가 아는 인벤토리를 클라이언트에도 맞춘다(바닐라 initInventoryMenu).
        try (var menuHeld = p.menuLock().hold()) { p.inventoryMenu().setSynchronizer(menus); }   // 첫 container_set_content(상태 번호 1)
        // 바닐라 첫 틱: 엔티티 데이터 → (ServerPlayer.tick 끝) 발전 과제 tick 트리거·flushDirty → (doTick) 체력·허기·경험치.
        // 발전 과제 쪽 패킷(레시피 ADD 등)은 Player.send 로 이벤트 루프 대기열에 들어가므로 뒤 패킷도 같은 대기열로 보낸다.
        java.util.List<Packet> firstTick = vitals.joinPackets();
        int ft = 0;
        while (ft < firstTick.size() && firstTick.get(ft) instanceof org.domi.furnace.server.net.protocol.play.SetEntityData) send(ctx, firstTick.get(ft++));
        if (advancements != null) {
            advancements.trigger("minecraft:tick", null);
            advancements.flushDirty();
        }
        for (; ft < firstTick.size(); ft++) p.send(firstTick.get(ft));

        // 스폰 청크를 join 버스트에 동기 전송 — 클라가 발밑 청크 있는 채로 스폰(낙하 방지, M2 방식).
        // adopt 전이라 p.loadedChunks는 이 스레드 전용(레이스 없음). region streamLoads는 이미 로드된 중앙을 건너뜀.
        // spawn-chunk-radius 반경을 nearest-first로 동기 전송. gen은 genPool 병렬, 여기선 순서대로 수거.
        int r = world.spawnChunkRadius();
        java.util.List<ChunkPos> spawnChunks = new java.util.ArrayList<>();
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                ChunkPos cp = new ChunkPos(centerCp.x() + dx, centerCp.z() + dz);
                // 바닐라 ChunkTrackingView: 시야 밖(둥근 모양 바깥) 모서리는 보내지 않는다 — 큰 spawn-chunk-radius 가 시야보다 클 때도 시야 모양을 따른다
                if (ChunkTrackingView.contains(centerCp.x(), centerCp.z(), effVd, cp.x(), cp.z())) spawnChunks.add(cp);
            }
        spawnChunks.sort(java.util.Comparator.comparingInt(
                c -> Math.max(Math.abs(c.x() - centerCp.x()), Math.abs(c.z() - centerCp.z()))));
        // 스냅샷을 뜨기 전에 먼저 구독한다 — 구독이 청크 전달 전까지 블록 변경을 보류했다가 청크 뒤에 보낸다.
        // (예전엔 청크를 보낸 뒤 구독해, 스냅샷과 구독 사이의 편집이 아예 전달되지 않았다.)
        java.util.Map<ChunkPos, World.Subscription> subs = new java.util.HashMap<>();
        for (ChunkPos cp : spawnChunks) subs.put(cp, world.subscribeChunk(cp, p));
        boolean plain = world.seesThroughAntiXray(p);
        java.util.List<java.util.concurrent.CompletableFuture<byte[]>> futs =
                spawnChunks.stream().map(cp -> world.serializedChunkBodyFor(cp, false, plain)).toList();
        sendSpawnChunkBatchAsync(ctx, p, spawnChunks, subs, futs, cx, cz);
        if (!driven) scheduleKeepAlive();
        scheduleAutosave(ctx);
        final ChannelHandlerContext saveCtx = ctx;
        p.saveRequest(() -> {   // save-all·백업: 이벤트 루프에서 스냅샷 → 플레이어 데이터 실행기(넣은 뒤 완료)
            java.util.concurrent.CompletableFuture<Void> f = new java.util.concurrent.CompletableFuture<>();
            try {
                onLoop(saveCtx, () -> afterDeath(saveCtx, () -> {
                    try {
                        if (saveCtx.channel().isActive()) savePlayerSnapshot();
                        f.complete(null);
                    } catch (Throwable t) {
                        f.completeExceptionally(t);
                    }
                }));
            } catch (java.util.concurrent.RejectedExecutionException e) {
                f.complete(null);   // 이벤트 루프가 닫혔다(끊기는 중) — 퇴장 저장이 맡는다
            }
            return f;
        });
        if (login.core == null) scheduleTimeUpdate(ctx); // 서버 핸들이 있으면 전역 틱이 20틱마다 동기화한다
        scheduleSpawnGateRelease();
        // 구독자가 있어 접속 순서의 트리 전송을 건너뛰었다면 PlayerJoinEvent 뒤에 한 번 보낸다(PlayerCommandSendEvent 가 이때 불린다).
        if (login.core != null && deferCommandTree) {
            login.core.commands().sendCommands(p);
        }
    }

    /** 서버 아이템 → 전리품 스택(조건 비교용) — 컴포넌트 패치까지. */
    private org.domi.furnace.server.loot.LootStack lootStack(ItemStack s) {
        var items = world.itemRegistry();
        if (s == null || s.isEmpty() || items == null) return org.domi.furnace.server.loot.LootStack.empty();
        String name = items.nameOf(s.itemId());
        return name == null ? org.domi.furnace.server.loot.LootStack.empty()
                : org.domi.furnace.server.loot.LootStack.of(name, s.count(), s.patch().entries());
    }

    /** 바닐라 Inventory 칸(0..8 핫바, 9..35 주 인벤토리, 36..39 발·다리·가슴·머리, 40 왼손) → 창 칸. */
    private static int inventoryToWindowSlot(int i) {
        if (i <= 8) return i + 36;
        if (i <= 35) return i;
        if (i <= 39) return 8 - (i - 36);
        return 45;
    }

    /** 발전 과제를 이룰 때(보상 포함) 나는 이벤트를 듣는 플러그인이 있는가. */
    private boolean firesAdvancementEvents() { return anySubscriber(ADVANCEMENT_EVENTS); }

    @SuppressWarnings("unchecked")
    private static final Class<? extends org.domi.furnace.api.event.Event>[] ADVANCEMENT_EVENTS = new Class[] {
            org.domi.furnace.api.event.player.PlayerAdvancementDoneEvent.class,
            org.domi.furnace.api.event.player.PlayerExpChangeEvent.class, org.domi.furnace.api.event.player.PlayerLevelChangeEvent.class};

    /** 인벤토리 칸이 바뀐 발전 과제 판정을 이 연결의 앞선 일 뒤에(아무 스레드에서나 부른다). 이룬 이벤트를 들을 플러그인이 있으면 플레이어 region 에서. */
    private void inventoryChangedLater(Player p, int windowSlot) {
        onLoop(ctx, () -> onPlayerRegion(ctx, p, () -> fireInventoryChanged(windowSlot), ADVANCEMENT_EVENTS));
    }

    /** 바닐라 inventory_changed — 플레이어 인벤토리 칸이 바뀔 때마다(제작 칸 제외). */
    private void fireInventoryChanged(int windowSlot) {
        Player p = player;
        var adv = p == null ? null : p.advancements();
        if (adv == null || windowSlot < 5 || windowSlot > 45 || !adv.hasListeners("minecraft:inventory_changed")) return;
        ItemStack[] now = this.inv.snapshot();
        ItemStack changed = now[windowSlot];
        // 스택 변환(깊은 복사)은 후보 기준이 필요로 할 때만(Criterion.InventoryEvent 가 미룬다). 스냅숏의 스택은 바뀌지 않는다.
        adv.trigger("minecraft:inventory_changed", new org.domi.furnace.server.advancement.Criterion.InventoryEvent(
                lootItemName(changed), () -> lootStack(changed), () -> {
                    org.domi.furnace.server.loot.LootStack[] all = new org.domi.furnace.server.loot.LootStack[41];
                    for (int i = 0; i < all.length; i++) all[i] = lootStack(now[inventoryToWindowSlot(i)]);
                    return all;
                }, () -> {
                    int oc = 0;
                    for (int i = 0; i < 41; i++) if (lootItemName(now[inventoryToWindowSlot(i)]) != null) oc++;
                    return oc;
                }));
    }

    /** lootStack 가 비지 않은 스택을 돌려줄 때의 아이템 이름, 아니면 null. */
    private String lootItemName(ItemStack s) {
        var items = world.itemRegistry();
        if (s == null || s.isEmpty() || items == null) return null;
        return items.nameOf(s.itemId());
    }

    /**
     * 스폰 청크를 비동기로 수거한 뒤 연결 스레드에서 한 묶음으로 보내고 region 에 넣는다(연결 스레드를 세우지 않는다). 청크 생성이 오래 걸리면 그만큼
     * 늦게 들어가는데, 그동안 플레이어를 옮기는 등 region 이 할 일이 오면({@link Player#hurryJoin}) 다 된 청크만 보내고 바로 넣는다 —
     * 나머지는 바닐라처럼 region 이 되는 대로 보낸다.
     */
    private void sendSpawnChunkBatchAsync(ChannelHandlerContext ctx, Player p,
            java.util.List<ChunkPos> spawnChunks,
            java.util.Map<ChunkPos, World.Subscription> subs,
            java.util.List<java.util.concurrent.CompletableFuture<byte[]>> futs,
            double sx, double sz) {
        finishSpawnChunks = () -> finishSpawnChunkBatch(ctx, p, spawnChunks, subs, futs, sx, sz);
        if (spawnWaitCut) {   // 부탁이 먼저 왔다 — 접속 순서를 마친 뒤 바로
            onLoop(ctx, this::cutSpawnWait);
            return;
        }
        java.util.concurrent.CompletableFuture
                .allOf(futs.toArray(new java.util.concurrent.CompletableFuture[0]))
                .whenComplete((v, err) -> onLoop(ctx, this::cutSpawnWait));
    }

    /** 스폰 청크를 더 기다리지 않고 마무리한다(연결 스레드, 한 번만). 아직 부탁하기 전이면 부탁하자마자 마무리하게 적어 둔다. */
    private void cutSpawnWait() {
        spawnWaitCut = true;
        Runnable finish = finishSpawnChunks;
        finishSpawnChunks = null;
        if (finish != null) finish.run();
    }

    /** 다 된 스폰 청크를 한 묶음으로 보내고(안 된 것은 구독을 푼다 — 편입 뒤 region 이 다시 구독해 보낸다) region 에 넣는다. */
    private void finishSpawnChunkBatch(ChannelHandlerContext ctx, Player p,
            java.util.List<ChunkPos> spawnChunks,
            java.util.Map<ChunkPos, World.Subscription> subs,
            java.util.List<java.util.concurrent.CompletableFuture<byte[]>> futs,
            double sx, double sz) {
        if (!ctx.channel().isActive()) {
            // 편입 전이라 region 이 구독을 정리해 주지 않는다 — 직접 해제해 누수를 막는다
            for (ChunkPos cp : spawnChunks) world.unsubscribeChunk(cp, p);
            return;
        }
        java.util.List<byte[]> bodies = new java.util.ArrayList<>(spawnChunks.size());
        int ready = 0;
        for (int i = 0; i < spawnChunks.size(); i++) {
            byte[] body = null;
            try {
                body = futs.get(i).getNow(null);
            } catch (Exception e) {
                log.warn(Lang.t("net.spawn-chunk-send-failed", spawnChunks.get(i)), e);
            }
            bodies.add(body);
            if (body == null) world.unsubscribeChunk(spawnChunks.get(i), p);
            else ready++;
        }
        if (ready > 0) {
            p.chunkSendRate().batchSent(ready);   // 이 배치의 chunk_batch_received 도 센다
            send(ctx, new ChunkBatchStart());
            int sent = 0;
            for (int i = 0; i < spawnChunks.size(); i++) {
                if (bodies.get(i) == null) continue;
                ChunkPos cp = spawnChunks.get(i);
                try {
                    send(ctx, LevelChunkWithLight.ofShared(bodies.get(i)));
                    p.loadedChunks().add(cp);
                    world.chunkDelivered(cp, p, subs.get(cp));   // 청크를 쓴 뒤 보류된 변경을 흘려보낸다
                    sent++;
                } catch (Exception e) {
                    world.unsubscribeChunk(cp, p);
                    log.warn(Lang.t("net.spawn-chunk-send-failed", cp), e);
                }
            }
            send(ctx, new ChunkBatchFinished(sent));
        }
        final var savedRoot = joinSavedRoot;
        joinSavedRoot = null;
        world.runAt(sx, sz, r -> {
            r.adopt(p);
            p.joinHurry(null);
            org.domi.furnace.server.entity.PlayerPearlSave.restore(p, world, savedRoot);   // placeNewPlayer 의 ender_pearls
            org.domi.furnace.server.entity.PlayerVehicleSave.restore(p, r.level(), savedRoot);   // placeNewPlayer 의 RootVehicle
        });
        spawnChunksDelivered = true;
        maybeReleaseSpawnGate();
    }

    /** confirm과 스폰 청크 전송 완료 둘 다 충족했을 때만 게이트 해제. 채널 이벤트루프에서만 호출됨. */
    private void maybeReleaseSpawnGate() {
        if (shouldReleaseSpawnGate(spawnConfirmReceived, spawnChunksDelivered)) {
            releaseSpawnGate();
        }
    }

    /** 순수 게이트 판정 — confirm 왕복과 스폰 청크 배치 전송이 둘 다 끝났을 때만 해제. */
    static boolean shouldReleaseSpawnGate(boolean confirmReceived, boolean chunksDelivered) {
        return confirmReceived && chunksDelivered;
    }

    /** 게이트 해제 fallback(6틱) — confirm+청크완료가 그전에 둘 다 안 갖춰지면 무조건 해제(위치 재확정 포함). */
    private void scheduleSpawnGateRelease() {
        // 벽시계 300ms(6틱 몫) — /tick rate 와 무관한 접속 처리라 서버 틱으로 세지 않는다
        org.domi.furnace.server.sched.GlobalThread.executeAfterMillis(scheduler.global(), () -> {
            if (ctx == null || !ctx.channel().isActive()) return;
            onLoop(ctx, this::releaseSpawnGate);
        }, 300);
    }

    private void releaseSpawnGate() {
        if (pendingTeleportId == -1 || switching) return;
        pendingTeleportId = -1;
        // 게이트 동안 서버가 다시 옮겼으면(조인 이벤트·접속 직후 플러그인 텔레포트 등) 그 텔레포트가 최종 위치다 — 재고정하지 않는다.
        // Paper 에는 게이트가 없어 그 텔레포트가 남는다. 클라 이동은 그 텔레포트 확인(correctionTpId) 뒤부터 받는다.
        if (teleportId != SPAWN_TELEPORT_ID) return;
        // 스폰 좌표로 위치 재확정(클라가 갭 중 떨어졌으면 끌어올림) 후 클라 이동 수용 시작.
        send(ctx, new SyncPlayerPosition(spawnX, spawnY, spawnZ, spawnYaw, spawnPitch, ++teleportId));
        ix = spawnX; iy = spawnY; iz = spawnZ; iyaw = spawnYaw; ipitch = spawnPitch; ig = true;   // 클라가 스폰으로 되돌아간다
        Player p = player;
        if (p != null) {
            p.pushTeleport(ix, iy, iz);
            publishInput(p);
        }
    }

    /**
     * 서버 텔레포트를 연결 스레드에서 한다. 조인 이벤트 안(이 연결의 이벤트 루프)에서 불렀으면 그 자리에서 — Paper 처럼 텔레포트 패킷이
     * 이벤트 중에 나가고 접속 순서의 뒤(청크 중심·스폰 청크·region 편입)가 옮긴 자리를 쓴다. 그 밖에는 대기열 순서대로.
     */
    private void runTeleport(ChannelHandlerContext ctx, Runnable r) {
        if (quitEventRunning && onConnectionThread()) {
            r.run();   // 퇴장 이벤트 안: 이어서 뜨는 저장이 옮긴 자리를 쓴다(Paper). 서버 위치는 아직 그 플레이어를 가진 region 의 것이라 쓰지 않는다
        } else if (joinEventRunning && onConnectionThread()) {
            r.run();
            Player p = player;
            if (p != null) placeServerPosition(p);   // Paper: 이벤트 안 getLocation() 이 곧바로 목적지
        } else {
            onLoop(ctx, r);
            Player p = player;
            if (p != null) p.hurryJoin();   // 스폰 청크를 기다리는 중이면 떠난 자리의 청크를 더 기다리지 않는다
        }
    }

    /**
     * 수락 위치(ix·iy·iz·회전)를 서버 위치로 곧바로 쓴다 — 플레이어가 어느 region 에도 없을 때만(조인 이벤트 안·차원 이동 도착 전) 이 연결
     * 스레드가 쓸 수 있다. 보낸 텔레포트 이동 표본은 그대로 남아 편입 뒤 region 이 같은 자리로 처리한다.
     */
    private void placeServerPosition(Player p) {
        p.setPosRaw(ix, iy, iz);
        p.setRotRaw(iyaw, ipitch);
        p.publishPosition(ix, iy, iz, iyaw, ipitch, ig);
    }

    /** 서버가 처리한 플레이 패킷 수(감시·충돌 보고서용 — 호환 계층의 {@code PacketUtils#getTotalProcessedPackets}). */
    private static final java.util.concurrent.atomic.LongAdder PLAY_PACKETS = new java.util.concurrent.atomic.LongAdder();

    public static long playPacketsProcessed() { return PLAY_PACKETS.sum(); }

    private void handlePlay(ChannelHandlerContext ctx, int packetId, ByteBuf frame) {
        PLAY_PACKETS.increment();
        switch (packetId) {
            case PacketIds.PLAY_SERVERBOUND_ACCEPT_TELEPORTATION -> { // Confirm Teleportation: 스폰 텔포 confirm이면 spawn 좌표로 재고정+게이트 해제.
                // bare 해제(pendingTeleportId=-1)만 하면 갭 중 클라 추락이 보정 안 됨 → 땅 끼임.
                // Pumpkin식: confirm 시 위치를 텔포 목표로 되돌림(releaseSpawnGate가 SyncPlayerPosition+publish).
                // 스폰 청크 전송은 비동기(sendSpawnChunkBatchAsync)라 confirm이 먼저 올 수 있음 —
                // confirm만으로는 해제 안 하고 스폰 청크 배치 전송 완료(spawnChunksDelivered)까지 기다림(maybeReleaseSpawnGate).
                int tpId = Types.readVarInt(frame);
                if (tpId == pendingTeleportId) {
                    spawnConfirmReceived = true;
                    maybeReleaseSpawnGate();
                } else if (tpId == correctionTpId) {
                    correctionTpId = -1;   // 보정 완료 — 이후 위치 패킷 수락 재개
                    if (player != null) player.changingDimension = false;   // ServerPlayer.hasChangedDimension
                }
            }
            case PacketIds.PLAY_SERVERBOUND_COOKIE_RESPONSE -> handleCookieResponse(ctx, frame); // cookie_response(play): 플러그인이 requestCookie 로 요청한 것만 받는다
            case PacketIds.PLAY_SERVERBOUND_CLIENT_INFORMATION -> readClientInformation(ctx, frame); // Client Information(play): 게임중 렌더거리 변경
            case PacketIds.PLAY_SERVERBOUND_CHAT_ACK -> handleChatAck(Types.readVarInt(frame));                    // chat_ack
            case PacketIds.PLAY_SERVERBOUND_CHAT_COMMAND -> handleChatCommand(Types.readString(frame, limits().commandLength()));          // chat_command
            case PacketIds.PLAY_SERVERBOUND_CHAT_COMMAND_SIGNED -> handleSignedChatCommand(frame);                            // chat_command_signed
            case PacketIds.PLAY_SERVERBOUND_CHAT -> handleChat(frame);                                         // chat
            case PacketIds.PLAY_SERVERBOUND_CHAT_SESSION_UPDATE -> handleChatSessionUpdate(org.domi.furnace.server.chat.RemoteChatSession.Data.read(frame)); // chat_session_update
            case PacketIds.PLAY_SERVERBOUND_COMMAND_SUGGESTION -> {
                int transaction = Types.readVarInt(frame);
                String text = Types.readString(frame, 32500);
                if (allowSuggestion(ctx, text) && org.domi.furnace.server.config.PaperSettings.current().tabComplete()) handleCommandSuggestion(transaction, text);
            }
            case PacketIds.PLAY_SERVERBOUND_EDIT_BOOK -> { // edit_book: 칸(VarInt), 쪽 목록(최대 100, 각 1024자), 제목(Optional, 32자)
                int slot = Types.readVarInt(frame);
                int count = Types.readVarInt(frame);
                if (count < 0 || count > 100) throw new org.domi.furnace.server.net.protocol.ProtocolException("Edit book pages out of bounds: " + count);
                java.util.List<String> pages = new java.util.ArrayList<>(count);
                int pageMax = limits().bookPageLength() > 0 ? Math.min(1024, limits().bookPageLength()) : 1024;   // limits.item.book-page
                for (int i = 0; i < count; i++) pages.add(Types.readString(frame, pageMax));
                String title = frame.readBoolean() ? Types.readString(frame, 32) : null;
                if (limits().bookPageBytes() > 0) {   // Paper handleEditBook 의 앞 검사
                    if (BookLimits.tooLarge(pages, limits().bookPageBytes(), limits().bookTotalPercent())) {
                        log.warn(Lang.t("net.book-too-large", playerName));
                        kickWithCause(ctx, Text.text("Book too large!"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.ILLEGAL_ACTION);
                        return;
                    }
                    long now = System.nanoTime();
                    if (bookEdited && now - lastBookEdit < BookLimits.EDIT_INTERVAL_NANOS) {
                        kickWithCause(ctx, Text.text("Book edited too quickly!"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.ILLEGAL_ACTION);
                        return;
                    }
                    bookEdited = true;
                    lastBookEdit = now;
                }
                Player actor = player;
                if (actor != null) onLine(actor, r -> handleEditBook(actor, slot, pages, title));   // 손의 책을 바꾼다 — 인벤토리 줄(A04)
            }
            case PacketIds.PLAY_SERVERBOUND_INTERACT -> { // use_entity(interact): 엔티티 번호, 0 상호작용·1 공격·2 위치 상호작용, [x,y,z], [손], 웅크리기
                if (loadedPlayer() == null) return;   // 바닐라 hasClientLoaded: 접속을 마치기 전의 행동은 조용히 버린다
                touchLastAction();
                int entityId = Types.readVarInt(frame);
                int action = Types.readVarInt(frame);
                int hand = 0;
                float hitX = 0.0F, hitY = 0.0F, hitZ = 0.0F;
                if (action == 2) { hitX = frame.readFloat(); hitY = frame.readFloat(); hitZ = frame.readFloat(); }
                if (action != 1) hand = Types.readVarInt(frame);
                boolean secondary = frame.readBoolean();
                if (action < 0 || action > 2 || hand < 0 || hand > 1) {   // 바닐라 readEnum — 디코드 실패
                    protocolError(ctx, "Interact", new IllegalArgumentException("bad enum"));
                    break;
                }
                Player actor = player;
                int h = hand;
                float hx = hitX, hy = hitY, hz = hitZ;
                if (actor != null) {   // 관전자도 온다: 왼쪽 클릭은 그 엔티티의 시점으로, 오른쪽 클릭은 상자 수레 같은 창 열기
                    int shiftAt = shiftSeq;
                    onLine(actor, region -> {   // 손으로 먹이·이름표 — 인벤토리 줄(A04)
                        actor.sneaking(secondary);   // 바닐라 handleInteract: setShiftKeyDown(isUsingSecondaryAction) — 이벤트 없이 패킷 값이 웅크림을 정한다
                        try {
                            handleInteractEntity(region, actor, entityId, action, h, hx, hy, hz);
                        } finally {
                            if (shiftSeq != shiftAt) actor.sneaking(shiftKey);   // 줄을 기다리는 사이에 온 웅크림 패킷이 이긴다
                        }
                    });
                }
            }
            case PacketIds.PLAY_SERVERBOUND_KEEP_ALIVE -> { // Keep Alive (serverbound)
                long echoed = frame.readLong();
                // 바닐라 handleKeepAlive: 기다리는 중이고 id 가 같을 때만 받는다 — 아니면(보낸 적 없는 id·이미 답한 id) 시간 초과로 끊는다.
                if (keepAlive.pending() && echoed == keepAlive.challenge()) {
                    // Paper handleKeepAlive: 지연 = 지금 − 보낸 시각(밀리초), 평활은 Player.recordLatency
                    Player lp = player;
                    if (lp != null) lp.recordLatency((int) (KeepAliveState.millis() - keepAlive.time()));
                    keepAlive.pending(false);   // 다음 보낼 때를 다시 잡는다
                } else {
                    kickWithCause(ctx, Text.translatable("disconnect.timeout"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.TIMEOUT, org.domi.furnace.api.net.QuitReason.TIMED_OUT);
                }
            }
            case PacketIds.PLAY_SERVERBOUND_DEBUG_SUBSCRIPTION_REQUEST -> { // debug_subscription_request: debug_subscription 번호 집합 — 앞 요청을 통째로 바꾼다
                int n = Types.readVarInt(frame);
                if (n < 0 || n > frame.readableBytes()) { protocolError(ctx, "Debug Subscription Request", new IllegalArgumentException("bad set size " + n)); return; }
                boolean tickTime = false;
                for (int k = 0; k < n; k++) {
                    int kind = Types.readVarInt(frame);
                    if (kind < 0 || kind >= org.domi.furnace.server.item.ItemContext.size("minecraft:debug_subscription")) {
                        protocolError(ctx, "Debug Subscription Request", new IndexOutOfBoundsException("type " + kind));
                        return;
                    }
                    if (kind == DebugSampleSubscribers.TICK_TIME_SUBSCRIPTION) tickTime = true;
                }
                Player dp = player;
                if (dp != null && login.core != null) login.core.debugSamples().request(dp, tickTime);   // OP 인지는 보낼 때 본다(바닐라 debugSubscriptions())
            }
            case PacketIds.PLAY_SERVERBOUND_PING_REQUEST -> send(ctx, new org.domi.furnace.server.net.protocol.play.PlayPongResponse(frame.readLong()));   // ping_request → pong_response(바닐라: 주 스레드를 거치지 않고 바로)
            case PacketIds.PLAY_SERVERBOUND_MOVE_PLAYER_POS -> { // move_player_pos: Double x,y,z, 깃발(1 땅 위, 2 옆 막힘)
                double x = frame.readDouble(), y = frame.readDouble(), z = frame.readDouble();
                int flags = frame.readUnsignedByte();
                boolean g = (flags & 1) != 0;   // 1 땅 위, 2 옆으로 막힘
                if (invalidMovement(ctx, x, y, z, 0f, 0f)) return;
                Player p = loadedPlayer();
                if (p != null && pendingTeleportId == -1 && p.isSleeping()) {
                    acceptSleeping(ctx, p, x, y, z, iyaw, ipitch);
                } else if (p != null && pendingTeleportId == -1 && p.vehicle() != null) {
                    acceptRiding(p, iyaw, ipitch, g);
                } else if (p != null && pendingTeleportId == -1 && acceptPosition(ctx, x, y, z)) {
                    ig = g;
                    acceptMove(p, true, false, (flags & 2) != 0);
                }
            }
            case PacketIds.PLAY_SERVERBOUND_MOVE_PLAYER_POS_ROT -> { // move_player_pos_rot: Double x,y,z, Float yaw,pitch, 깃발(1 땅 위, 2 옆 막힘)
                double x = frame.readDouble(), y = frame.readDouble(), z = frame.readDouble();
                float yaw = frame.readFloat(), pitch = frame.readFloat();
                int flags = frame.readUnsignedByte();
                boolean g = (flags & 1) != 0;
                if (invalidMovement(ctx, x, y, z, yaw, pitch)) return;
                Player p = loadedPlayer();
                if (p != null && correctionTpId != -1) {
                    acceptRotationWhileAwaiting(p, yaw, pitch);
                } else if (p != null && pendingTeleportId == -1 && p.isSleeping()) {
                    acceptSleeping(ctx, p, x, y, z, yaw, pitch);
                } else if (p != null && pendingTeleportId == -1 && p.vehicle() != null) {
                    acceptRiding(p, yaw, pitch, g);
                } else if (p != null && pendingTeleportId == -1 && acceptPosition(ctx, x, y, z)) {
                    iyaw = yaw;
                    ipitch = pitch;
                    ig = g;
                    acceptMove(p, true, true, (flags & 2) != 0);
                }
            }
            case PacketIds.PLAY_SERVERBOUND_MOVE_PLAYER_ROT -> { // move_player_rot: Float yaw,pitch, 깃발(1 땅 위, 2 옆 막힘)
                float yaw = frame.readFloat(), pitch = frame.readFloat();
                int flags = frame.readUnsignedByte();
                boolean g = (flags & 1) != 0;
                if (invalidMovement(ctx, 0.0, 0.0, 0.0, yaw, pitch)) return;
                Player p = loadedPlayer();
                if (p != null && correctionTpId != -1) {
                    acceptRotationWhileAwaiting(p, yaw, pitch);
                } else if (p != null && pendingTeleportId == -1 && p.isSleeping()) {
                    acceptSleeping(ctx, p, p.x(), p.y(), p.z(), yaw, pitch);
                } else if (p != null && pendingTeleportId == -1 && p.vehicle() != null) {
                    acceptRiding(p, yaw, pitch, g);
                } else if (p != null && pendingTeleportId == -1 && correctionTpId == -1) {
                    iyaw = yaw;
                    ipitch = pitch;
                    ig = g;
                    acceptMove(p, false, true, (flags & 2) != 0);
                }
            }
            case PacketIds.PLAY_SERVERBOUND_MOVE_PLAYER_STATUS_ONLY -> { // move_player_status_only: 깃발(1 땅 위, 2 옆 막힘) — 위치·회전 없이 땅 위 여부만(바닐라 StatusOnly)
                int flags = frame.readUnsignedByte();
                boolean g = (flags & 1) != 0;
                Player p = loadedPlayer();
                if (p != null && pendingTeleportId == -1 && p.isSleeping()) {
                    acceptSleeping(ctx, p, p.x(), p.y(), p.z(), iyaw, ipitch);
                } else if (p != null && pendingTeleportId == -1 && p.vehicle() != null) {
                    acceptRiding(p, iyaw, ipitch, g);
                } else if (p != null && pendingTeleportId == -1 && correctionTpId == -1) {
                    ig = g;
                    acceptMove(p, false, false, (flags & 2) != 0);
                }
            }
            case PacketIds.PLAY_SERVERBOUND_MOVE_VEHICLE -> { // move_vehicle: Double x,y,z, Float yRot,xRot, Boolean 땅에 닿음 — 조종 중인 탈것의 위치(클라이언트 권위)
                double x = frame.readDouble(), y = frame.readDouble(), z = frame.readDouble();
                float yRot = frame.readFloat(), xRot = frame.readFloat();
                boolean onGround = frame.readBoolean();
                Player p = loadedPlayer();
                if (p == null) return;
                if (org.domi.furnace.server.entity.VehicleMoves.invalid(x, y, z, yRot, xRot)) {
                    kickWithCause(ctx, Text.translatable("multiplayer.disconnect.invalid_vehicle_movement"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.INVALID_VEHICLE_MOVEMENT);
                } else if (pendingTeleportId == -1 && correctionTpId == -1) {
                    world.runAt(p.x(), p.z(), region -> region.vehicleMove(p, x, y, z, yRot, xRot, onGround));
                }
            }
            case PacketIds.PLAY_SERVERBOUND_PADDLE_BOAT -> { // paddle_boat: Boolean 왼쪽, Boolean 오른쪽 — 조종 중인 배의 노 상태
                boolean left = frame.readBoolean(), right = frame.readBoolean();
                Player p = player;
                if (p != null) world.runAt(p.x(), p.z(), region -> {
                    if (p.vehicle() instanceof org.domi.furnace.server.entity.Boat b && b.getControllingPassenger() == p) b.setPaddleState(left, right);
                });
            }
            case PacketIds.PLAY_SERVERBOUND_PLAYER_INPUT -> { // player_input: 누른 키 비트(1 앞, 2 뒤, 4 왼, 8 오른, 16 점프, 32 웅크림, 64 달리기)
                int keys = frame.readUnsignedByte();
                Player p = player;
                if (p != null) {
                    boolean changed = keys != p.clientInput();
                    p.setClientInput(keys);
                    if (changed && pluginEvents().has(org.domi.furnace.api.event.player.PlayerInputEvent.class)) {
                        p.runOnOwner(() -> pluginEvents().playerInput(p, keys));
                    }
                    if (loadedPlayer() != null) {   // 웅크림은 1.21.6 부터 이 패킷이 알린다(player_command 의 웅크림 둘은 없어졌다)
                        touchLastAction();
                        boolean shift = (keys & 32) != 0;
                        if (shift != shiftKey) setShiftKeyDown(p, shift);
                    }
                }
            }
            case PacketIds.PLAY_SERVERBOUND_CLIENT_TICK_END -> {   // client_tick_end: 이 틱에 이동이 없었으면 knownMovement 0
                Player p = player;
                // 이동 패킷과 같은 차례로 처리한다 — 탄 동안은 탈것 이동(region 작업) 뒤, 아니면 이동 대기열 끝
                if (p != null && p.vehicle() != null) world.runAt(p.x(), p.z(), region -> p.handleClientTickEnd());
                else if (p != null) p.pushTickEnd();
            }
            case PacketIds.PLAY_SERVERBOUND_BUNDLE_ITEM_SELECTED -> {   // bundle_item_selected: 칸, 고른 번호(-1 = 없음)
                int slotId = Types.readVarInt(frame), selected = Types.readVarInt(frame);
                if (selected < 0 && selected != -1) {
                    protocolError(ctx, "Select Bundle Item", new IllegalArgumentException("Invalid selectedItemIndex: " + selected));
                    break;
                }
                Player p = player;
                if (p != null) onLineAwait(p, r -> handleBundleItemSelected(r, p, slotId, selected));   // 앞뒤 클릭과 차례대로 — 인벤토리 줄(A04)
            }
            case PacketIds.PLAY_SERVERBOUND_CLIENT_COMMAND -> { // client_command: 0 = 리스폰, 1 = 통계 요청
                touchLastAction();
                int action = Types.readVarInt(frame);
                if (action == 0) requestRespawn(ctx, false);
                else if (action == 1) {   // REQUEST_STATS: 바뀐 통계를 award_stats 로
                    Player sp = player;
                    if (sp != null && sp.stats() != null) sp.send(sp.stats().takeDirtyPacket());
                }
            }
            case PacketIds.PLAY_SERVERBOUND_PLACE_RECIPE -> { // place_recipe: 창 번호, 레시피 표시 번호, shift
                touchLastAction();
                int containerId = Types.readVarInt(frame);
                int display = Types.readVarInt(frame);
                boolean shift = frame.readBoolean();
                if (limits().recipeSpam() > 0) {
                    if (recipeBucket == null) recipeBucket = new TokenBucket(limits().recipeSpam(), 20);
                    if (!recipeBucket.tryAcquire(1)) {
                        kickSpam(ctx);
                        return;
                    }
                }
                Player p = player;
                if (p != null) onLineAwait(p, r -> handlePlaceRecipe(r, p, containerId, display, shift));   // 열린 창은 인벤토리 줄에서 확인한다(A04)
            }
            case PacketIds.PLAY_SERVERBOUND_PLAYER_ABILITIES -> { // player_abilities(serverbound): 비행 시작/끝 — 비행 가능할 때만 반영
                byte flags = frame.readByte();
                Player p = player;
                if (p != null) {
                    boolean fly = (flags & 0x02) != 0;
                    var ge = pluginEvents();
                    // 플러그인 PlayerToggleFlightEvent: 날 수 있고 상태가 바뀔 때만(Bukkit). 취소하면 능력 패킷을 다시 보내 클라이언트 비행을 되돌린다
                    if (ge.has(org.domi.furnace.api.event.player.PlayerToggleFlightEvent.class) && p.vitals().mayfly() && p.vitals().isFlying() != fly) {
                        p.runOnOwner(() -> {
                            if (ge.playerToggle(p, 2, fly)) p.vitals().setFlying(fly);
                            else p.send(p.vitals().abilitiesPacket());
                        });
                    } else {
                        p.vitals().setFlying(fly);
                    }
                }
            }
            case PacketIds.PLAY_SERVERBOUND_PLAYER_COMMAND -> { // player_command: eid, action, data
                if (loadedPlayer() == null) return;
                touchLastAction();
                Types.readVarInt(frame);
                int action = Types.readVarInt(frame);
                int jumpData = Types.readVarInt(frame);
                Player p = player;
                if (p != null) {
                    switch (action) {
                        case 0 -> world.runAt(p.x(), p.z(), region -> {   // STOP_SLEEPING: 침대에서 나가기 버튼
                            if (p.isSleeping()) org.domi.furnace.server.entity.PlayerSleeping.stopSleepInBed(p, region.level(), false, true);
                        });
                        case 1 -> toggle(p, 1, true, () -> p.sprinting(true));     // START_SPRINTING
                        case 2 -> toggle(p, 1, false, () -> p.sprinting(false));   // STOP_SPRINTING
                        case 3, 4, 5 -> { int act = action; int data = jumpData; world.runAt(p.x(), p.z(), region -> handleRidingCommand(p, act, data)); }
                        case 6 -> world.runAt(p.x(), p.z(), region -> {   // START_FALL_FLYING: 안 되면 stopFallFlying(플래그 다시 보냄)
                            if (region.hasPlayer(p)) org.domi.furnace.server.entity.ElytraFlight.handleStartCommand(p);
                        });
                        default -> { }
                    }
                }
            }
            case PacketIds.PLAY_SERVERBOUND_PLAYER_ACTION -> { // player_action: 0 시작, 1 취소, 2 완료(파괴), 3·4 버리기, 5 사용 끝, 6 손 바꾸기
                if (loadedPlayer() == null) return;
                touchLastAction();
                int status = Types.readVarInt(frame);
                int[] bp = Types.readBlockPos(frame);
                int face = frame.readByte();        // face
                int seq = Types.readVarInt(frame); // 예측 sequence — block_update 후 ack로 회신
                Player actor = player;
                if (actor != null && status >= 0 && status <= 2) handleBlockBreak(actor, status, bp[0], bp[1], bp[2], face, seq);
                if (actor != null && status == 5) onLine(actor, r -> r.handleReleaseUsing(actor));   // 사용 끝(release) — 화살을 쓴다, 인벤토리 줄(A04)
                if (actor != null && status == 6) onLine(actor, r -> swapHands(actor));   // SWAP_ITEM_WITH_OFFHAND(F 키)
                if (actor != null && (status == 3 || status == 4)) {   // DROP_ALL_ITEMS · DROP_ITEM
                    boolean all = status == 3;
                    onLine(actor, r -> {
                        if (actor.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR) dropFromSelected(r, actor, all);
                    });
                }
            }
            case PacketIds.PLAY_SERVERBOUND_RECIPE_BOOK_CHANGE_SETTINGS -> { // recipe_book_change_settings: 책 종류, 열림, 필터
                int type = Types.readVarInt(frame);
                boolean open = frame.readBoolean(), filtering = frame.readBoolean();
                Player p = player;
                if (p == null) return;
                if (type < 0 || type >= org.domi.furnace.server.recipe.RecipeBook.TYPES || !p.gameEvents().wantsRecipeBookSettings()) {
                    p.recipeBook().setBookSetting(type, open, filtering);
                } else {
                    onLine(p, r -> {   // Paper: 값을 바꾸기 직전에 이벤트(플레이어 스레드에서)
                        p.gameEvents().recipeBookSettings(p, type, open, filtering);
                        p.recipeBook().setBookSetting(type, open, filtering);
                    });
                }
            }
            case PacketIds.PLAY_SERVERBOUND_RECIPE_BOOK_SEEN_RECIPE -> { // recipe_book_seen_recipe: 표시 번호의 조합법 강조 해제
                int display = Types.readVarInt(frame);
                Player p = player;
                var rm = menus == null ? null : menus.recipes();
                var entry = rm == null ? null : rm.display(display);
                if (p != null && entry != null) p.recipeBook().removeHighlight(entry.recipe());
            }
            case PacketIds.PLAY_SERVERBOUND_RENAME_ITEM -> { // rename_item: 이름(String) — 모루가 열려 있을 때만
                String name = Types.readString(frame, 32767);
                Player p = player;
                if (p != null) handleRenameItem(p, name);
            }
            case PacketIds.PLAY_SERVERBOUND_SEEN_ADVANCEMENTS -> { // seen_advancements: 0 탭 열기(+ id), 1 화면 닫기(바닐라는 닫기에 아무것도 하지 않는다)
                int action = Types.readVarInt(frame);
                if (action == 0) {
                    var tab = org.domi.furnace.server.data.ResourceId.tryParse(Types.readString(frame, 32767));
                    Player sp = player;
                    if (tab != null && sp != null && sp.advancements() != null && sp.advancements().manager().get(tab) != null) {
                        sp.advancements().setSelectedTab(tab);
                    }
                }
            }
            case PacketIds.PLAY_SERVERBOUND_SELECT_TRADE -> { // select_trade: 거래 번호(VarInt)
                int tradeIndex = Types.readVarInt(frame);
                Player p = player;
                if (p != null) onLine(p, r -> handleSelectTrade(p, tradeIndex));   // 인벤토리에서 지불 칸으로 옮긴다 — 인벤토리 줄(A04)
            }
            case PacketIds.PLAY_SERVERBOUND_SET_BEACON -> { // set_beacon: Optional<효과> 둘 (불리언 + VarInt 레지스트리 id)
                String primary = frame.readBoolean() ? org.domi.furnace.server.item.ItemContext.name("minecraft:mob_effect", Types.readVarInt(frame)) : null;
                String secondary = frame.readBoolean() ? org.domi.furnace.server.item.ItemContext.name("minecraft:mob_effect", Types.readVarInt(frame)) : null;
                Player p = player;
                if (p != null) handleSetBeacon(p, primary, secondary);
            }
            case PacketIds.PLAY_SERVERBOUND_SWING -> { // swing: 손(VarInt) — ServerGamePacketListenerImpl.handleAnimate → player.swing(hand): 보는 사람에게 animate(본인 제외)
                touchLastAction();
                int hand = Types.readVarInt(frame);
                if (hand < 0 || hand > 1) {
                    protocolError(ctx, "Swing", new IllegalArgumentException("bad enum"));
                    break;
                }
                Player actor = player;
                if (actor != null) onLine(actor, r -> {   // 플러그인의 왼쪽 클릭 처리기가 인벤토리를 바꿀 수 있다 — 인벤토리 줄(A04)
                    if (immobile(actor)) return;   // Paper handleAnimate
                    r.swingLeftClick(actor, hand);   // 플러그인 LEFT_CLICK_AIR(Spigot: 휘두르기 앞, 취소해도 휘두르기는 보인다)
                    if (!r.armSwing(actor, hand)) return;   // Paper PlayerArmSwingEvent 취소 — 휘두르기를 보내지 않는다
                    actor.swing(hand, false);
                    actor.attackStrengthTicker = 0;   // ServerPlayer.swing: resetAttackStrengthTicker(Paper 는 이것과 피해가 들어갈 때만 초기화)
                });
            }
            case PacketIds.PLAY_SERVERBOUND_PICK_ITEM_FROM_BLOCK -> { // pick_item_from_block: 블록 좌표, 블록 데이터까지(크리에이티브의 Ctrl) — 가운데 클릭
                int[] at = Types.readBlockPos(frame);
                boolean includeData = frame.readBoolean();
                Player pp = player;
                if (pp != null) onLine(pp, r -> org.domi.furnace.server.world.PickItems.fromBlock(r, pp, at[0], at[1], at[2], includeData));   // 인벤토리 줄(A04)
            }
            case PacketIds.PLAY_SERVERBOUND_PICK_ITEM_FROM_ENTITY -> { // pick_item_from_entity: 엔티티 번호(VarInt), 데이터까지(서버는 쓰지 않는다)
                int entityId = Types.readVarInt(frame);
                frame.readBoolean();
                Player pp = player;
                if (pp != null) onLine(pp, r -> org.domi.furnace.server.world.PickItems.fromEntity(r, pp, entityId));
            }
            case PacketIds.PLAY_SERVERBOUND_PLAYER_LOADED -> { // player_loaded(내용 없음): 클라이언트가 지형을 다 그렸다 — 이제부터 이동·행동을 받는다
                Player p = player != null ? player : joining;   // 접속을 마치는 사이에 와도 잃지 않는다
                if (p != null && !p.vitals().hasClientLoaded()) {
                    p.vitals().clientLoaded(true);   // 뒤따르는 행동 패킷을 버리지 않게 바로 켜고, 이벤트는 소유 스레드에서
                    p.runOnOwner(() -> p.gameEvents().clientLoadedWorld(p, false));
                } else if (p != null) {
                    p.vitals().clientLoaded(true);
                }
            }
            case PacketIds.PLAY_SERVERBOUND_SET_CARRIED_ITEM -> { // Set Held Item(serverbound): Short slot(0~8)
                int slot = frame.readShort();
                if (slot >= 0 && slot < 9) {
                    Player p = player;
                    var ge = pluginEvents();
                    // 고른 칸도 인벤토리 줄에서 바꾼다 — 앞서 받은 설치·버리기가 바뀌기 전 칸으로 돌게(A04)
                    if (p != null) onLine(p, r -> {
                        if (ge.has(org.domi.furnace.api.event.player.PlayerItemHeldEvent.class)) {
                            // 플러그인 PlayerItemHeldEvent: 취소하면 이전 칸을 다시 보낸다
                            int prev = inv.selected();
                            if (ge.playerItemHeld(p, prev, slot)) inv.setSelected(slot);
                            else p.send(new SetHeldSlot(prev));
                        } else {
                            inv.setSelected(slot);
                        }
                    });
                    touchLastAction();
                }
            }
            case PacketIds.PLAY_SERVERBOUND_JIGSAW_GENERATE -> { // jigsaw_generate: 칸, 단계 수(VarInt), 직소 블록 유지(bool) — handleJigsawGenerate
                int[] bp = Types.readBlockPos(frame);
                int levels = Types.readVarInt(frame);
                boolean keep = frame.readBoolean();
                Player actor = player;
                if (actor != null) handleJigsawGenerate(actor, bp, levels, keep);
            }
            case PacketIds.PLAY_SERVERBOUND_SET_JIGSAW_BLOCK -> { // set_jigsaw_block: 칸, 이름·대상·풀(ResourceLocation 문자열), 최종 상태(String), 연결 종류(String), 선택 우선순위·배치 우선순위(VarInt)
                int[] bp = Types.readBlockPos(frame);
                String name = Types.readString(frame, 32767), target = Types.readString(frame, 32767), pool = Types.readString(frame, 32767);
                String finalState = Types.readString(frame, 32767), joint = Types.readString(frame, 32767);
                int selection = Types.readVarInt(frame), placement = Types.readVarInt(frame);
                org.domi.furnace.server.data.ResourceId n = org.domi.furnace.server.data.ResourceId.tryParse(name), t = org.domi.furnace.server.data.ResourceId.tryParse(target),
                        pl = org.domi.furnace.server.data.ResourceId.tryParse(pool);
                if (n == null || t == null || pl == null) {   // readResourceLocation 이 잘못된 이름이면 디코드 실패 → 연결 종료
                    protocolError(ctx, "Set Jigsaw Block", new IllegalArgumentException("bad resource location"));
                    break;
                }
                Player actor = player;
                if (actor != null) handleSetJigsawBlock(actor, bp, n, t, pl, finalState, joint, selection, placement);
            }
            case PacketIds.PLAY_SERVERBOUND_SET_TEST_BLOCK -> { // set_test_block: 칸, 모드(VarInt), 메시지(String)
                int[] bp = Types.readBlockPos(frame);
                int mode = Types.readVarInt(frame);
                String message = Types.readString(frame, 32767);
                Player actor = player;
                if (actor != null) handleSetTestBlock(actor, bp, org.domi.furnace.server.gametest.TestBlockMode.byId(mode), message);
            }
            case PacketIds.PLAY_SERVERBOUND_TEST_INSTANCE_BLOCK_ACTION -> { // 칸, 동작(VarInt), 데이터(시험 id?, 크기 VarInt 3, 회전, 엔티티 무시, 상태, 오류 글?)
                int[] bp = Types.readBlockPos(frame);
                int action = Types.readVarInt(frame);
                String test = frame.readBoolean() ? Types.readString(frame, 32767) : null;
                int sx = Types.readVarInt(frame), sy = Types.readVarInt(frame), sz = Types.readVarInt(frame);
                int rotation = Types.readVarInt(frame);
                boolean ignore = frame.readBoolean();
                int status = Types.readVarInt(frame);
                org.domi.furnace.api.text.Text error = frame.readBoolean()
                        ? org.domi.furnace.server.item.Codecs.textOrNull(org.domi.furnace.server.item.NbtVals.readNetwork(frame)) : null;
                var data = new org.domi.furnace.server.block.entity.TestInstanceBlockEntity.Data(test, sx, sy, sz, rotation >= 0 && rotation < 4 ? rotation : 0,
                        ignore, org.domi.furnace.server.block.entity.TestInstanceBlockEntity.Status.byId(status), error);
                Player actor = player;
                if (actor != null) handleTestInstanceAction(actor, bp, action >= 0 && action <= 6 ? action : 0, data);
            }
            case PacketIds.PLAY_SERVERBOUND_SET_STRUCTURE_BLOCK -> { // set_structure_block: 칸, 동작·모드(VarInt), 이름(String), 오프셋 3 byte(±48), 크기 3 byte(0~48), 미러·회전(VarInt), 메타데이터(String 128), 완전성 float(0~1), 시드 VarLong, 플래그 byte(1 엔티티 무시·2 공기 보기·4 상자 보기·8 엄격하게 놓기)
                int[] bp = Types.readBlockPos(frame);
                int update = Types.readVarInt(frame), mode = Types.readVarInt(frame);
                String name = Types.readString(frame, 32767);
                int[] offset = {Math.max(-48, Math.min(48, frame.readByte())), Math.max(-48, Math.min(48, frame.readByte())), Math.max(-48, Math.min(48, frame.readByte()))};
                int[] size = {Math.max(0, Math.min(48, frame.readByte())), Math.max(0, Math.min(48, frame.readByte())), Math.max(0, Math.min(48, frame.readByte()))};
                int mirror = Types.readVarInt(frame), rotation = Types.readVarInt(frame);
                String metadata = Types.readString(frame, 128);
                float integrity = Math.max(0.0F, Math.min(1.0F, frame.readFloat()));
                long seed = Types.readVarLong(frame);
                int flags = frame.readByte();
                if (update < 0 || update > 3 || mode < 0 || mode > 3 || mirror < 0 || mirror > 2 || rotation < 0 || rotation > 3) {   // readEnum: 범위 밖 번호는 디코드 실패
                    protocolError(ctx, "Set Structure Block", new IllegalArgumentException("bad enum"));
                    break;
                }
                Player actor = player;
                if (actor != null) handleSetStructureBlock(actor, bp, update, mode, name, offset, size, mirror, rotation, metadata, integrity, seed,
                        (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0);
            }
            case PacketIds.PLAY_SERVERBOUND_SET_COMMAND_BLOCK -> { // set_command_block: 칸, 명령(String 32767), 모드(VarInt 0 체인·1 반복·2 임펄스), 플래그 byte(1 출력 기록·2 조건부·4 항상 활성)
                int[] bp = Types.readBlockPos(frame);
                String command = Types.readString(frame, 32767);
                int mode = Types.readVarInt(frame);
                int flags = frame.readByte();
                if (mode < 0 || mode > 2) {   // readEnum: 범위 밖 번호는 디코드 실패 → 연결 종료
                    protocolError(ctx, "Set Command Block", new IllegalArgumentException("bad enum"));
                    break;
                }
                Player actor = player;
                if (actor != null) { boolean[] f = org.domi.furnace.server.block.entity.CommandBlockEntity.decodeFlags(flags); handleSetCommandBlock(actor, bp, command, mode, f[0], f[1], f[2]); }
            }
            case PacketIds.PLAY_SERVERBOUND_SET_COMMAND_MINECART -> { // set_command_minecart: 엔티티 번호(VarInt), 명령(String 32767), 출력 기록(bool)
                int entityId = Types.readVarInt(frame);
                String command = Types.readString(frame, 32767);
                boolean track = frame.readBoolean();
                Player actor = player;
                if (actor != null) handleSetCommandMinecart(actor, entityId, command, track);
            }
            case PacketIds.PLAY_SERVERBOUND_SET_CREATIVE_MODE_SLOT -> { // Set Creative Mode Slot: Short slot + Slot
                int slot = frame.readShort();
                ItemStack stack;
                try {
                    stack = readUntrustedSlot(frame);
                    // 바닐라 ItemStack.validatedStreamCodec: 저장 코덱(개수 1..99)으로 다시 쓸 수 없으면 디코드 실패
                    if (!stack.isEmpty() && (stack.count() < 1 || stack.count() > 99)) {
                        throw new org.domi.furnace.server.item.CodecException("Value must be within range [1;99]: " + stack.count());
                    }
                } catch (org.domi.furnace.server.item.CodecException | IndexOutOfBoundsException e) {
                    protocolError(ctx, "Set Creative Mode Slot", e);   // 바닐라: 디코드 실패는 연결 종료
                    break;
                }
                // 바닐라: 슬롯 1..45만, 개수·아이템 유효. 비정상 값은 다른 플레이어(공유 상자 경유)까지 클라이언트를 깨뜨린다.
                Player cp = player;
                boolean creative = cp != null && cp.gameMode() == org.domi.furnace.server.world.GameMode.CREATIVE && !cp.vitals().isDeadOrDying();
                boolean inSlot = slot >= 1 && slot < org.domi.furnace.server.entity.PlayerInventory.SIZE;
                boolean valid = validStack(stack) && org.domi.furnace.server.data.FeatureFlags.stackEnabled(stack);   // 바닐라: 기능이 꺼진 아이템은 무시
                // Paper InventoryCreativeEvent: 버리기(-) 는 늘, 칸 놓기는 그 칸의 지금 아이템과 다를 때
                if (creative && (inSlot || slot < 0)) {
                    onLine(cp, r -> {   // 인벤토리 줄(A04)
                        if (cp.vitals().isDeadOrDying()) return;   // 큐에서 기다리는 사이 죽었다 — 사망 드롭 목록 뒤에 아이템이 생기지 않게
                        var core = login.core;
                        ItemStack item = withServerBlockData(r, core, cp, stack);
                        boolean changes = true;
                        if (inSlot) {
                            try (var menuHeld = cp.menuLock().hold()) {
                                var now = cp.inventoryMenu().getSlot(slot).getItem();
                                changes = !org.domi.furnace.server.menu.Stacks.matches(now, item);
                            }
                        }
                        var set = core == null || !changes ? new org.domi.furnace.server.plugin.GameEvents.CreativeSet(item, false)
                                : core.gameEvents().creativeSlot(cp, inSlot ? slot : -1, item);
                        try (var menuHeld = cp.menuLock().hold()) {
                            var im = cp.inventoryMenu();
                            if (set == null) {   // 취소: 클라이언트가 놓은 것을 서버 값으로 되돌린다
                                if (inSlot) im.sendAllDataToRemote();
                                return;
                            }
                            if (!set.allow() && !valid) return;   // 바닐라: 검사를 못 넘는 값은 조용히 무시
                            if (inSlot) {
                                // 바닐라 handleSetCreativeModeSlot: 인벤토리 창의 칸에 놓고, 클라이언트가 이미 아는 값으로 받아들이고, 변경을 방송한다.
                                im.getSlot(slot).setByPlayer(set.item());
                                im.setRemoteSlot(slot, stack);
                                im.broadcastChanges();
                                return;
                            }
                        }
                        if (!set.item().isEmpty() && cp.tryCreativeDrop()) spawnDrop(set.item(), false, true);   // 크리에이티브 창 밖으로 버리기 — player.drop(stack, true)
                    });
                }
            }
            case PacketIds.PLAY_SERVERBOUND_USE_ITEM_ON -> { // Use Item On: hand, pos, face, cursorXYZ, insideBlock, worldBorderHit, sequence
                int hand = Types.readVarInt(frame);
                int[] bp = Types.readBlockPos(frame);
                int face = Types.readVarInt(frame);
                float cx = frame.readFloat(), cy = frame.readFloat(), cz = frame.readFloat();
                boolean inside = frame.readBoolean();
                frame.readBoolean();   // 보더에 닿은 시선(서버는 쓰지 않는다)
                int seq = Types.readVarInt(frame);
                if (hand < 0 || hand > 1 || face < 0 || face > 5) {
                    protocolError(ctx, "Use Item On", new IllegalArgumentException("bad enum"));
                    break;
                }
                if (seq < 0) {   // 바닐라 ackBlockChangesUpTo: 음수면 예외 → 연결 종료
                    protocolError(ctx, "Use Item On", new IllegalArgumentException("Expected packet sequence nr >= 0"));
                    break;
                }
                Player actor = player;
                if (actor == null || !acceptsUse(actor)) break;
                actor.resetLastActionTime();
                handleUseItemOn(ctx, actor, hand, bp, face, cx, cy, cz, inside, seq);
            }
            case PacketIds.PLAY_SERVERBOUND_SIGN_UPDATE -> { // sign_update: pos, 앞면인가, 줄 4개(각 384자)
                touchLastAction();
                int[] bp = Types.readBlockPos(frame);
                boolean front = frame.readBoolean();
                java.util.List<String> lines = new java.util.ArrayList<>(4);
                for (int i = 0; i < 4; i++) lines.add(stripFormatting(signLine(Types.readString(frame, 384))));
                Player actor = player;
                if (actor != null) handleSignUpdate(actor, bp, front, lines);
            }
            case PacketIds.PLAY_SERVERBOUND_USE_ITEM -> { // Use Item: hand, sequence, yRot, xRot
                int hand = Types.readVarInt(frame);
                int seq = Types.readVarInt(frame);
                float yRot = frame.readFloat(), xRot = frame.readFloat();
                if (hand < 0 || hand > 1) {
                    protocolError(ctx, "Use Item", new IllegalArgumentException("bad enum"));
                    break;
                }
                if (seq < 0) {
                    protocolError(ctx, "Use Item", new IllegalArgumentException("Expected packet sequence nr >= 0"));
                    break;
                }
                Player actor = player;
                if (actor == null || !acceptsUse(actor)) break;
                actor.resetLastActionTime();
                if (!actor.inventory().get(hand == 0 ? actor.inventory().heldWindowSlot() : 45).isEmpty()) {   // absRotateTo: 저장·다음 이동 발행도 보낸 시선을 쓴다
                    iyaw = org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(yRot);
                    ipitch = Math.clamp(org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(xRot), -90.0F, 90.0F);
                }
                onLine(actor, region -> region.handleUseItem(actor, hand, seq, yRot, xRot));   // 손의 아이템을 쓴다 — 인벤토리 줄(A04)
            }
            case PacketIds.PLAY_SERVERBOUND_CONTAINER_CLICK -> { // Container Click: containerId, stateId, slotNum, button, clickType, changedSlots, carried
                touchLastAction();
                int containerId = Types.readVarInt(frame);
                int stateId = Types.readVarInt(frame);
                int slotNum = frame.readShort();
                int button = frame.readByte();
                int clickTypeId = Types.readVarInt(frame);
                int numChanged = Types.readVarInt(frame);
                if (numChanged < 0 || numChanged > MAX_CLICK_CHANGED_SLOTS) {   // 바닐라는 128 초과를 거부한다
                    closeFlushed(ctx);
                    break;
                }
                java.util.Map<Integer, org.domi.furnace.server.item.HashedStack> changed = new java.util.HashMap<>();
                org.domi.furnace.server.item.HashedStack newCarried;
                try {
                    for (int i = 0; i < numChanged; i++) {
                        int changedSlot = frame.readShort();
                        changed.put(changedSlot, org.domi.furnace.server.item.HashedStack.read(frame));
                    }
                    newCarried = org.domi.furnace.server.item.HashedStack.read(frame);
                } catch (org.domi.furnace.server.item.CodecException | IndexOutOfBoundsException e) {
                    protocolError(ctx, "Container Click", e);   // 바닐라: 디코드 실패는 연결 종료
                    break;
                }
                var clickType = org.domi.furnace.server.menu.ClickType.byId(clickTypeId);
                if (clickType == null) {
                    protocolError(ctx, "Container Click", new IllegalArgumentException("clickType " + clickTypeId));
                    break;
                }
                Player p = player;
                // 열린 창 확인부터 인벤토리 줄에서(A04): 앞서 받은 닫기·설치·버리기가 반영된 뒤의 창·인벤토리로 클릭을 처리한다
                if (p != null) onLineAwait(p, r -> handleContainerClick(r, p, containerId, stateId, slotNum, button, clickType, changed, newCarried));
            }
            case PacketIds.PLAY_SERVERBOUND_CONTAINER_BUTTON_CLICK -> { // Container Button Click: containerId, buttonId (VarInt 둘)
                touchLastAction();
                int containerId = Types.readVarInt(frame);
                int buttonId = Types.readVarInt(frame);
                Player p = player;
                if (p != null) onLineAwait(p, r -> handleContainerButtonClick(r, p, containerId, buttonId));   // 인벤토리 줄(A04)
            }
            case PacketIds.PLAY_SERVERBOUND_CONTAINER_SLOT_STATE_CHANGED -> { // container_slot_state_changed: VarInt slotId, VarInt containerId, Boolean newState(true = 풀림)
                int slotId = Types.readVarInt(frame);
                int containerId = Types.readVarInt(frame);
                boolean newState = frame.readBoolean();
                Player p = player;
                if (p != null) handleContainerSlotStateChanged(p, slotId, containerId, newState);
            }
            case PacketIds.PLAY_SERVERBOUND_CONTAINER_CLOSE -> { // Container Close(serverbound): VarInt containerId — 바닐라는 번호를 보지 않고 열린 창을 닫는다(doCloseContainer)
                Types.readVarInt(frame);
                Player p = player;
                if (p != null) onLineAwait(p, r -> p.containerMenu() != null ? handleContainerClose(r, p) : null);   // 커서·제작 격자를 인벤토리로 — 인벤토리 줄(A04)
            }
            case PacketIds.PLAY_SERVERBOUND_BLOCK_ENTITY_TAG_QUERY -> { // block_entity_tag_query: VarInt 처리 번호, 위치 — op(2)만
                int tx = Types.readVarInt(frame);
                int[] bp = Types.readBlockPos(frame);
                Player p = player;
                if (p != null && hasPermission(p, 2)) handleBlockEntityTagQuery(p, tx, bp[0], bp[1], bp[2]);
            }
            case PacketIds.PLAY_SERVERBOUND_ENTITY_TAG_QUERY -> { // entity_tag_query: VarInt 처리 번호, VarInt 엔티티 번호 — op(2)만
                int tx = Types.readVarInt(frame);
                int eid = Types.readVarInt(frame);
                Player p = player;
                if (p != null && hasPermission(p, 2)) handleEntityTagQuery(p, tx, eid);
            }
            case PacketIds.PLAY_SERVERBOUND_CHANGE_DIFFICULTY -> { // change_difficulty: Paper(CraftBukkit) 는 읽고 버린다 — 난이도는 월드마다라 /difficulty·플러그인만 바꾼다
                Types.readVarInt(frame);
            }
            case PacketIds.PLAY_SERVERBOUND_CHANGE_GAME_MODE -> { // change_game_mode: VarInt 게임 모드(F3+F4 등) — op(2)만
                var mode = org.domi.furnace.server.world.GameMode.byId(Types.readVarInt(frame));
                Player p = player;
                if (p == null || login.core == null) break;
                if (hasPermission(p, 2)) org.domi.furnace.server.command.builtin.PlayerStateCommands.changeOwnGameMode(org.domi.furnace.server.command.CommandSource.player(login.core, p), p, mode);
                else log.warn("Player {} tried to change game mode to {} without required permissions", p.name(), mode);
            }
            case PacketIds.PLAY_SERVERBOUND_CUSTOM_CLICK_ACTION -> readCustomClickAction(frame);
            case PacketIds.PLAY_SERVERBOUND_LOCK_DIFFICULTY -> { // lock_difficulty: boolean — op(2)만
                boolean locked = frame.readBoolean();
                Player p = player;
                if (p != null && login.core != null && hasPermission(p, 2)) login.core.setDifficultyLocked(locked);
            }
            case PacketIds.PLAY_SERVERBOUND_CHUNK_BATCH_RECEIVED -> { // chunk_batch_received: float 틱당 청크 수(바닐라 PlayerChunkSender.onChunkBatchReceivedByClient)
                float cpt = frame.readFloat();
                Player p = player;
                if (p != null) p.chunkSendRate().onBatchReceived(cpt);
                if (org.domi.furnace.server.world.ChunkTrace.ON) org.domi.furnace.server.world.ChunkTrace.value("client.want", Math.round(cpt * 100));
            }
            case PacketIds.PLAY_SERVERBOUND_RESOURCE_PACK -> readPackResponse(ctx, frame); // resource_pack(play): 필수 팩 거절만 쫓아낸다
            case PacketIds.PLAY_SERVERBOUND_CUSTOM_PAYLOAD -> handleCustomPayload(frame, true); // custom_payload
            case PacketIds.PLAY_SERVERBOUND_TELEPORT_TO_ENTITY -> { // teleport_to_entity: UUID — 관전자만
                java.util.UUID target = Types.readUuid(frame);
                Player p = player;
                if (p != null && p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) handleTeleportToEntity(p, target);
            }
            default -> { /* 그 외 무시 */ }
        }
    }

    private volatile boolean awaitingPack;

    /**
     * 구성 단계 keep-alive(바닐라는 구성 단계에서도 15초마다 보낸다). 팩 응답을 기다리는 동안에만 돈다 — 팩이 없는 서버의 접속 순서는 그대로다.
     * 클라이언트는 구성 keep_alive(0x04)로 답하고, 그 입력이 읽기 타임아웃을 갱신한다. 응답 검사는 읽기 타임아웃에 맡긴다.
     */
    private void scheduleConfigKeepAlive(ChannelHandlerContext c) {
        c.executor().schedule(() -> {
            if (!(awaitingPack || awaitingConfigure || heldInConfiguration) || !c.channel().isActive() || state != ConnectionState.CONFIGURATION) return;
            send(c, new org.domi.furnace.server.net.protocol.configuration.ConfigKeepAlive(System.nanoTime()));
            scheduleConfigKeepAlive(c);
        }, CONFIG_KEEPALIVE_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
    }

    /** 구성 keep-alive 간격(초). 읽기 타임아웃(30초)의 절반. */
    static final int CONFIG_KEEPALIVE_SECONDS = 15;

    /** server.properties 의 리소스 팩(resource-pack 이 비어 있으면 null). */
    private org.domi.furnace.server.config.ServerProperties.ResourcePackInfo serverPack() {
        return login.resourcePack;
    }

    private static org.domi.furnace.server.net.protocol.play.ResourcePackPush packPush(
            org.domi.furnace.server.config.ServerProperties.ResourcePackInfo i, boolean inPlay) {
        Text prompt = null;
        if (i.prompt() != null) {
            try {
                prompt = org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(i.prompt());
            } catch (RuntimeException e) {
                log.warn("Failed to parse resource pack prompt '{}'", i.prompt(), e);
            }
        }
        String hash = i.hash().length() > org.domi.furnace.server.net.protocol.play.ResourcePackPush.MAX_HASH
                ? i.hash().substring(0, org.domi.furnace.server.net.protocol.play.ResourcePackPush.MAX_HASH) : i.hash();
        return new org.domi.furnace.server.net.protocol.play.ResourcePackPush(i.id(), i.url(), hash, i.isRequired(), prompt, inPlay);
    }

    /**
     * resource_pack 응답 읽기(구성·play 공통). 상태가 범위 밖이면 연결을 닫는다(-1). 필수 팩을 거절하면 바닐라 메시지로 쫓아낸다(-1).
     * 그 밖에는 상태 번호를 돌려준다.
     */
    private int readPackResponse(ChannelHandlerContext ctx, ByteBuf frame) {
        java.util.UUID id;
        int action;
        try {
            id = Types.readUuid(frame);
            action = Types.readVarInt(frame);
        } catch (RuntimeException e) {
            closeFlushed(ctx);
            return -1;
        }
        if (action < 0 || action >= ResourcePackResponses.ACTION_COUNT) { closeFlushed(ctx); return -1; }
        var status = org.domi.furnace.api.net.ResourcePackStatus.values()[action];
        lastPackStatus = status;
        // 플러그인이 sendResourcePack 으로 보낸 팩의 응답: 끝 상태면 Future 를 끝내고, 필수 팩 거절이면 쫓아낸다
        PendingPack mine = pluginPacks.get(id);
        lastPackResponseWasPlugin = mine != null;
        boolean kick;
        if (mine != null) {
            if (status.isTerminal() && pluginPacks.remove(id, mine)) completeAsync(mine.future(), status, null);
            kick = ResourcePackResponses.kicksRequired(action, mine.required());
        } else {
            var pack = serverPack();
            kick = pack != null && ResourcePackResponses.kicksRequired(action, pack.isRequired());
        }
        if (kick) {
            log.info("Disconnecting {} due to resource pack {} rejection", playerName, id);
            kickWithCause(ctx, Text.translatable("multiplayer.requiredTexturePrompt.disconnect"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.RESOURCE_PACK_REJECTION);
        }
        packResponded(id, status);   // Paper: 내보내기 뒤에도 콜백·상태 이벤트는 간다
        return kick ? -1 : action;
    }

    /** 마지막 리소스 팩 응답 상태(없으면 null). */
    org.domi.furnace.api.net.ResourcePackStatus lastPackStatus() { return lastPackStatus; }

    void packCallback(UUID id, java.util.function.Consumer<org.domi.furnace.api.net.ResourcePackStatus> callback) { packCallbacks.put(id, callback); }

    private volatile org.domi.furnace.api.net.ResourcePackStatus lastPackStatus;
    /** Paper packCallbacks: 팩 번호별 응답 처리기. 끝 상태에서 뗀다. */
    private final java.util.concurrent.ConcurrentHashMap<UUID, java.util.function.Consumer<org.domi.furnace.api.net.ResourcePackStatus>> packCallbacks =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Paper handleResourcePackResponse 뒷부분: 팩 콜백 → (플레이 중이면) 상태 이벤트. 플레이어 region, 구성 단계의 콜백은 전역 스레드. */
    private void packResponded(UUID id, org.domi.furnace.api.net.ResourcePackStatus status) {
        var cb = status.isTerminal() ? packCallbacks.remove(id) : packCallbacks.get(id);
        Player p = state == ConnectionState.PLAY ? player : null;
        org.domi.furnace.server.ServerCore c = login.core;
        if (cb == null && (p == null || !anySubscriber(org.domi.furnace.api.event.player.PlayerResourcePackStatusEvent.class))) return;
        Runnable tell = () -> tellPackResponse(p, cb, id, status);
        try {
            if (p != null) world.runAt(p.x(), p.z(), new OnRegion(tell, tell));
            else if (c != null) c.scheduler().global().execute(tell);
            else tell.run();
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            tell.run();   // 서버가 멈추는 중
        }
    }

    private void tellPackResponse(Player p, java.util.function.Consumer<org.domi.furnace.api.net.ResourcePackStatus> cb, UUID id,
                                  org.domi.furnace.api.net.ResourcePackStatus status) {
        if (cb != null) {
            try {
                cb.accept(status);
            } catch (RuntimeException e) {
                log.warn(Lang.t("net.resource-pack-callback-failed", playerName, id), e);
            }
        }
        org.domi.furnace.server.ServerCore c = login.core;
        if (p == null || c == null || !c.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerResourcePackStatusEvent.class)) return;
        c.events().call(new org.domi.furnace.api.event.player.PlayerResourcePackStatusEvent(c.plugins().player(p), id, status));
    }

    /** 바닐라 ServerPlayer.resetLastActionTime — player-idle-timeout 의 기준. 이동 패킷은 갱신하지 않는다. */
    /** Paper awaitingPositionFromClient != null(호환 계층이 읽는다): 순간이동 확인을 기다리는 중. 아무 스레드. */
    boolean awaitingTeleport() { return correctionTpId != -1 || pendingTeleportId != -1; }

    /** Paper checkLimit(호환 계층이 부른다): 패킷 처리와 같은 창을 쓴다. */
    boolean allowUse(long now) { return useLimiter.allow(now, limits().useWindowMs()); }

    /** Paper handleUseItem·handleUseItemOn 의 머리: 죽었거나 자는 플레이어의 요청과 너무 잦은 요청은 블록 확인(ack)도 하지 않고 버린다. */
    private boolean acceptsUse(Player p) {
        return p.vitals().hasClientLoaded() && !p.vitals().isDeadOrDying() && !p.isSleeping() && useLimiter.allow(System.currentTimeMillis(), limits().useWindowMs());
    }

    /** 지금 플레이어. 없거나 아직 접속을 마치지 않았으면(바닐라 Player.hasClientLoaded 거짓) null. */
    private Player loadedPlayer() {
        Player p = player;
        return p != null && p.vitals().hasClientLoaded() ? p : null;
    }

    private void touchLastAction() {
        Player p = player;
        if (p != null) p.resetLastActionTime();
    }

    private boolean hasPermission(Player p, int level) {
        org.domi.furnace.server.ServerCore c = login.core;
        return c != null && c.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(p)) >= level;
    }

    /**
     * custom_payload(채널 이름 문자열 + 나머지 바이트, 상한 32767바이트). minecraft:brand 는 문자열 하나로 읽어 기억하고,
     * play 단계의 나머지 채널은 PluginMessageEvent 로 넘긴다. 잘못된 입력은 조용히 버린다.
     */
    private void handleCustomPayload(ByteBuf frame, boolean inPlay) {
        try {
            String channel = Types.readString(frame, 32767);
            int n = frame.readableBytes();
            if (n > org.domi.furnace.server.net.protocol.play.CustomPayloadPacket.MAX_SERVERBOUND) {
                log.debug("custom_payload 가 너무 크다({}바이트): {}", n, channel);
                return;
            }
            if (channel.equals("minecraft:brand")) {
                String brand = Types.readString(frame, 32767);
                this.clientBrand = brand;
                Player p = player;
                if (p != null) p.clientBrand(brand);
                return;
            }
            // Bukkit 관례: 클라이언트(모드)가 듣는 채널을 알린다. 구성·play 두 단계 모두 받는다(Fabric 은 구성 단계에서 보낸다). 플러그인 메시지 이벤트로는 넘기지 않는다.
            if (channel.equals(PluginChannels.REGISTER) || channel.equals(PluginChannels.UNREGISTER)) {
                byte[] data = new byte[n];
                frame.readBytes(data);
                boolean reg = channel.equals(PluginChannels.REGISTER);
                java.util.List<String> changed;
                try {
                    changed = reg ? pluginChannels.add(data) : pluginChannels.remove(data);
                } catch (PluginChannels.InvalidChannelException e) {
                    // Paper: addChannel/removeChannel 예외 → "Invalid payload REGISTER!"/"UNREGISTER!" 로 연결 종료
                    log.debug("잘못된 {} 본문: {}", channel, e.getMessage());
                    ChannelHandlerContext cx = ctx;
                    if (cx != null) kick(cx, reg ? "Invalid payload REGISTER!" : "Invalid payload UNREGISTER!");
                    return;
                }
                // play 단계면 바로 알린다. 구성 단계(Player 가 아직 없다)에서 알린 채널은 play 진입 때 한꺼번에(announceChannels)
                Player p = player;
                if (inPlay && p != null && !changed.isEmpty()) {
                    onMain(ctx, p, () -> fireChannelEvents(p, changed, reg ? org.domi.furnace.api.event.player.PlayerChannelEvent.Action.REGISTER
                            : org.domi.furnace.api.event.player.PlayerChannelEvent.Action.UNREGISTER), org.domi.furnace.api.event.player.PlayerChannelEvent.class);
                }
                return;
            }
            if (!inPlay) return;
            Player p = player;
            org.domi.furnace.server.ServerCore c = login.core;
            if (p == null || c == null || !c.events().hasSubscribers(org.domi.furnace.api.event.player.PluginMessageEvent.class)) return;
            byte[] data = new byte[n];
            frame.readBytes(data);
            onMain(ctx, p, () -> c.events().call(new org.domi.furnace.api.event.player.PluginMessageEvent(c.plugins().player(p), channel, data)),
                    org.domi.furnace.api.event.player.PluginMessageEvent.class);
        } catch (Exception e) {
            log.debug("custom_payload 파싱 실패", e);
        }
    }

    /** 채널마다 PlayerChannelEvent 하나(Bukkit addChannel·removeChannel 처럼 실제로 바뀐 채널만). 전역 스레드에서(접속 중에는 접속 처리를 맡은 스레드). */
    private void fireChannelEvents(Player p, java.util.List<String> channels, org.domi.furnace.api.event.player.PlayerChannelEvent.Action action) {
        org.domi.furnace.server.ServerCore c = login.core;
        if (p == null || c == null || channels.isEmpty() || !c.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerChannelEvent.class)) return;
        org.domi.furnace.api.entity.Player handle = c.plugins().player(p);
        for (String ch : channels) c.events().call(new org.domi.furnace.api.event.player.PlayerChannelEvent(handle, ch, action));
    }

    private volatile String clientBrand;
    /** 이 연결의 클라이언트가 등록한 플러그인 채널(구성 단계부터 모으고 play 진입 때 Player 에 넘긴다). */
    private final PluginChannels pluginChannels = new PluginChannels();

    /** 바닐라 handleBlockEntityTagQuery: 그 칸의 블록 엔티티 NBT(saveWithoutMetadata)를 tag_query 로. 로드 안 됐거나 블록 엔티티가 아니면 null 로 답한다(바닐라는 null 태그를 보낸다). */
    private void handleBlockEntityTagQuery(Player p, int tx, int bx, int by, int bz) {
        var pos = new org.domi.furnace.server.block.Pos(bx, by, bz);
        org.domi.furnace.server.command.builtin.DataCommands.blockEntityTag(world, pos)
                .thenAccept(tag -> p.send(new org.domi.furnace.server.net.protocol.play.TagQuery(tx,
                        tag == null ? null : (org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.freeze(tag))));
    }

    /**
     * 바닐라 handleEntityTagQuery: 같은 레벨에서 있는 엔티티면 saveWithoutId 를 tag_query 로(없으면 아무것도 안 보낸다).
     * 질의 플레이어가 추적 중인(tracked) 엔티티만 찾는다. tracked 는 질의 플레이어의 소유 region 이 갱신하는 맵이라 그 region 에서 읽고,
     * 대상 엔티티·플레이어의 NBT 는 그 대상의 소유 region(추적 위치의 region)에서 읽어 응답을 보낸다. 소유 region 이 아니면(이동 중) 버린다.
     */
    private void handleEntityTagQuery(Player p, int tx, int eid) {
        world.runAt(p.x(), p.z(), own -> {
            if (own.players().get(p.entityId()) != p) return;   // 이 틱의 소유 region 이 아님(차원 이동·넘기기 중)
            if (eid == p.entityId()) {
                sendEntityTag(p, tx, p);
                return;
            }
            var seen = p.tracked().get(eid);
            if (seen == null) return;   // 추적하지 않는 엔티티는 클라이언트가 알 수 없다
            world.runAt(seen.sent.x, seen.sent.z, region -> {
                Player target = region.players().get(eid);
                if (target != null) {
                    if (!target.isDisconnected()) sendEntityTag(p, tx, target);
                    return;
                }
                var lvl = region.level();
                if (lvl == null) return;
                var e = lvl.entities().get(eid);
                if (e == null) return;
                p.send(new org.domi.furnace.server.net.protocol.play.TagQuery(tx,
                        (org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.freeze(e.saveWithoutId(new org.domi.furnace.server.net.io.nbt.NbtCompound()))));
            });
        });
    }

    // 응답 NBT 는 배열을 byte[]/int[]/long[] 꼴(freeze)로 보낸다 — /data 경로 연산용 NbtArray(thaw)는 NbtWriter 가 못 쓴다
    // (2026-11-03 봇 시험: UUID int 배열 때문에 엔티티 질의 응답이 쓰기 예외로 사라졌다).
    private void sendEntityTag(Player to, int tx, Player target) {
        org.domi.furnace.server.net.io.nbt.NbtCompound tag;
        try (var menuHeld = target.menuLock().hold()) { tag = org.domi.furnace.server.entity.PlayerData.snapshotNbt(target); }
        to.send(new org.domi.furnace.server.net.protocol.play.TagQuery(tx, (org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.net.io.nbt.NbtTags.freeze(tag)));
    }

    /**
     * 바닐라 handleTeleportToEntityPacket(관전자만): UUID 의 엔티티가 있는 레벨로 옮긴다. 이 서버는 접속 중인 플레이어만 찾는다
     * (바닐라 관전자 메뉴는 플레이어 목록뿐이다 — 다른 엔티티 UUID 는 무시).
     */
    private void handleTeleportToEntity(Player p, java.util.UUID target) {
        org.domi.furnace.server.ServerCore c = login.core;
        if (c == null) return;
        for (Player o : c.players()) {
            if (o != p && !o.isDisconnected() && target.equals(o.uuid())) {
                org.domi.furnace.server.command.builtin.SpectatorTeleports.toPlayer(c, p, o);
                return;
            }
        }
    }

    /**
     * 블록 파괴 요청(player_action 0 시작·1 취소·2 완료 — 바닐라 handlePlayerAction → ServerPlayerGameMode.handleBlockBreakAction → ack).
     * 거리·높이·스폰 보호·게임 모드 판정과 서바이벌 진행도 검증·드롭은 그 플레이어의 region 에서(BlockBreaking).
     * 인벤토리 줄에서 돈다(A04): 도구 내구도와 플러그인의 왼쪽 클릭 처리기(상점 표지판 등)가 인벤토리를 바꾼다 — 퇴장 저장 뒤에 돌면 안 된다.
     */
    private void handleBlockBreak(Player actor, int status, int bx, int by, int bz, int face, int seq) {
        org.domi.furnace.server.ServerCore core = login.core;
        var pos = new org.domi.furnace.server.block.Pos(bx, by, bz);
        onBlockLine(actor, bx, bz, region -> {
            // 이미 로드된 청크만 — 임의 좌표 요청이 청크를 새로 생성(수백 ms)시키지 못하게 한다.
            if (by >= world.dimensionType().minY() && by < world.dimensionType().maxY() && region.chunkLoaded(ChunkPos.ofBlock(bx, bz))) {
                boolean mayInteract = core == null || core.mayInteract(actor, bx, bz);
                region.handleBlockBreakAction(actor, pos, status, face, mayInteract);
                region.touchedByPlayer(bx, bz);
            }
            region.level().ackBlockChangesUpTo(actor, seq);   // 바닐라: 처리 뒤 ack(실제 전송은 틱 끝 변경 방송 뒤)
        });
    }

    // ------------------------------------------------------------------ 컨테이너 메뉴(4-2)

    private ServerMenus menus;

    /**
     * 바닐라 ServerGamePacketListenerImpl.handleContainerClick: 서버가 클릭을 재현하고(AbstractContainerMenu.clicked), 클라이언트가 보고한
     * 바뀐 칸·커서는 "클라이언트가 이미 아는 값"으로만 받아들여 서버 결과와 같으면 추가 패킷이 나가지 않게 한다. stateId 가 다르면 전체를 다시 보낸다.
     * 블록에 매인 창(상자)은 그 블록을 가진 region 스레드에서 처리한다 — 같은 상자에 대한 클릭·닫기가 그 region 큐에서 차례로 돈다.
     */
    private java.util.concurrent.CompletableFuture<?> handleContainerClick(org.domi.furnace.server.world.Region here, Player p, int containerId, int stateId, int slotNum, int button,
            org.domi.furnace.server.menu.ClickType type, java.util.Map<Integer, org.domi.furnace.server.item.HashedStack> changed, org.domi.furnace.server.item.HashedStack carried) {
        var menu = p.containerMenu();
        if (menu == null || menu.containerId != containerId) return null;   // 바닐라: 열린 창과 다르면 무시
        if (p.vitals().isDeadOrDying()) return null;   // 죽은 플레이어의 창 클릭은 무시(Paper isImmobile) — 사망 드롭 목록을 떠 간 뒤 아이템이 빠져나가지 않게
        Runnable body = () -> {
            if (!menu.runClick(() -> applyContainerClick(p, menu, stateId, slotNum, button, type, changed, carried)) && p.containerMenu() == menu) menu.sendAllDataToRemote();
        };
        if (menu instanceof org.domi.furnace.server.menu.PlayerViewMenu view) return clickPlayerView(p, view, body);
        int[] bp = menu.containerBlockPos();
        if (bp == null) {   // 블록 없는 창(인벤토리 창·플러그인 창·거래 등): 인벤토리 줄(지금 스레드)에서 바로
            menu.runWhole(() -> {
                try (var menuHeld = p.menuLock().hold()) {
                    // 플러그인 보관함 메뉴: 보는 사람들의 클릭을 한 줄로 세우고 결과를 메뉴에 되돌려 쓴다
                    if (menu.pluginOwner() instanceof org.domi.furnace.server.plugin.MenuSession ms && ms.api().isStorage()) ms.runStorageClick(body);
                    else body.run();
                }
            });
            return null;
        }
        return runOnMenuBlock(here, p, menu, bp, body);
    }

    /** 바닐라 handlePlaceRecipe: 레시피 북이 열린 창의 격자를 채운다(스펙테이터는 안 된다). */
    private java.util.concurrent.CompletableFuture<?> handlePlaceRecipe(org.domi.furnace.server.world.Region here, Player p, int containerId, int displayId, boolean shift) {
        if (p.vitals().isDeadOrDying()) return null;   // 죽은 플레이어의 창 조작은 무시
        var rm = menus.recipes();
        var menu = p.containerMenu();
        if (menu == null || menu.containerId != containerId || !(menu instanceof org.domi.furnace.server.menu.RecipeBookMenu rbm)) return null;
        int[] bp = menu.containerBlockPos();
        Runnable body = () -> {
            if (p.containerMenu() != menu || p.vitals().isDeadOrDying()) return;   // 큐에서 기다리는 사이 닫혔거나 죽었다
            if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) { menu.sendAllDataToRemote(); return; }
            if (!menu.stillValid(menus)) { log.debug("Player {} interacted with invalid menu {}", p.name(), menu); return; }
            var shown = rm == null ? null : rm.display(displayId);
            if (shown == null || !p.recipeBook().contains(shown.recipe())) return;
            var recipe = rm.recipe(shown.recipe());
            if (recipe == null || !rbm.accepts(recipe)) return;
            if (org.domi.furnace.server.recipe.RecipeDisplays.impossible(recipe, rm.context())) {
                log.debug("Player {} tried to place impossible recipe {}", p.name(), shown.recipe());
                return;
            }
            var clicked = p.gameEvents().recipeBookClick(p, shown.recipe().toString(), shift);   // Paper: 창·조합법 확인 뒤
            var chosen = clicked == null ? null : org.domi.furnace.server.data.ResourceId.tryParse(clicked.recipe());
            var found = chosen == null ? null : rm.recipe(chosen);
            if (found == null || !rbm.accepts(found) || p.containerMenu() != menu) return;   // 막혔거나 그런 조합법이 없거나 처리기가 창을 닫았다
            var entry = new org.domi.furnace.server.recipe.RecipeManager.CraftingEntry(chosen, found);
            boolean ghost;
            rbm.beginPlacingRecipe();
            try {
                ghost = new org.domi.furnace.server.menu.ServerPlaceRecipe(rbm, menus, inv).recipeClicked(entry, clicked.makeAll());
            } finally {
                rbm.finishPlacingRecipe(entry);
            }
            var view = rm.displayOf(chosen);
            if (ghost && view != null) p.send(new org.domi.furnace.server.net.protocol.play.PlaceGhostRecipe(containerId, view.display()));
            menu.broadcastChanges();
        };
        if (bp == null) {
            try (var menuHeld = p.menuLock().hold()) { body.run(); }   // 인벤토리 줄(지금 스레드)
            return null;
        }
        return runOnMenuBlock(here, p, menu, bp, body);
    }

    /** 바닐라 handleBundleItemSelectedPacket: 열린 창의 그 칸에 있는 꾸러미에서 고른 아이템을 바꾼다. */
    private java.util.concurrent.CompletableFuture<?> handleBundleItemSelected(org.domi.furnace.server.world.Region here, Player p, int slotId, int selected) {
        var menu = p.containerMenu();
        if (menu == null || p.vitals().isDeadOrDying()) return null;
        Runnable body = () -> {
            if (p.containerMenu() == menu && !p.vitals().isDeadOrDying()) menu.setSelectedBundleItemIndex(slotId, selected);
        };
        int[] bp = menu.containerBlockPos();
        if (bp == null) {
            try (var menuHeld = p.menuLock().hold()) { body.run(); }   // 인벤토리 줄(지금 스레드)
            return null;
        }
        return runOnMenuBlock(here, p, menu, bp, body);
    }

    /** 바닐라 handleSelectTrade: 열린 창이 상인 거래이면 고른 거래의 재료를 지불 칸으로 옮겨 준다. */
    private void handleSelectTrade(Player p, int index) {
        var menu = p.containerMenu();
        if (!(menu instanceof org.domi.furnace.server.menu.MerchantMenu merchantMenu)) return;
        try (var menuHeld = p.menuLock().hold()) {   // 인벤토리 줄(지금 스레드)
            if (p.containerMenu() != menu || p.vitals().isDeadOrDying()) return;
            if (!merchantMenu.stillValid(menus)) {
                log.debug("Player {} interacted with invalid menu {}", p.name(), menu);
                return;
            }
            if (login.core != null && !login.core.gameEvents().tradeSelect(p, merchantMenu, index)) {   // 플러그인 TradeSelectEvent 취소 — 거래 선택을 받지 않고 창을 다시 보낸다
                merchantMenu.sendAllDataToRemote();
                return;
            }
            merchantMenu.setSelectionHint(index);
            merchantMenu.tryMoveItems(index);
            merchantMenu.broadcastChanges();
        }
    }

    /** ServerPlayer.openHorseInventory: 열린 창을 닫고 → 번호를 올리고 → horse_screen_open → HorseInventoryMenu → 첫 내용. */
    private void openHorseInventory(Player p, org.domi.furnace.server.entity.AbstractHorse horse, org.domi.furnace.server.menu.Container container, int columns) {
        if (player != p || p.isDisconnected()) return;
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            var menu = new org.domi.furnace.server.menu.HorseInventoryMenu(containerId, p.inventoryMenu().inventoryContainer(), container, horse, columns, menus);
            if (login.core != null && !login.core.gameEvents().inventoryOpen(p, menu)) {   // Paper callInventoryOpenEvent(제목 덮개 없음) 취소
                menu.removed(menus);
                return;
            }
            menus.out(new org.domi.furnace.server.net.protocol.play.HorseScreenOpen(containerId, columns, horse.id()));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);
        }
    }

    /**
     * ServerPlayer.openMenu(엔티티 용기): 열린 창을 닫고 → 번호를 올리고 → 메뉴(상자 수레·상자 배는 9×3, 깔때기 수레는 깔때기) → open_screen.
     * 관전자가 전리품 표 있는 것을 열려 하면 메뉴가 없다(container.spectatorCantOpen 를 액션 바로).
     */
    private void openPlayerView(Player p, Player target) {
        if (player != p || p.isDisconnected() || target.isDisconnected()) return;
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            var menu = new org.domi.furnace.server.menu.PlayerViewMenu(containerId, p, target, menus);
            Text shown = Text.text("Player");
            if (login.core != null && (shown = login.core.gameEvents().inventoryOpen(p, menu, shown)) == null) {
                menu.removed(menus);
                return;
            }
            menus.out(new OpenScreen(containerId, menuTypeId(menu), p.localize(shown)));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);
        }
    }

    /** 다른 플레이어 인벤토리 창의 클릭: 대상의 region 스레드에서(그쪽에서 일어나는 줍기·사망과 겹치지 않게). 대상이 없으면 적용하지 않고 창을 닫는다. */
    private java.util.concurrent.CompletableFuture<?> clickPlayerView(Player p, org.domi.furnace.server.menu.PlayerViewMenu view, Runnable body) {
        var target = view.target();
        var level = target.currentLevel;
        if (target.isDisconnected() || !(level instanceof org.domi.furnace.server.world.RegionLevel targetLevel)) {
            try (var menuHeld = p.menuLock().hold()) {
                if (p.containerMenu() == view) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.CANT_USE);
            }
            return null;
        }
        Runnable locked = () -> {
            boolean ran = view.runWhole(() -> {
                try (var menuHeld = p.menuLock().hold()) {
                    if (p.containerMenu() == view) body.run();
                }
            });
            if (!ran) try (var menuHeld = p.menuLock().hold()) { view.sendAllDataToRemote(); }
        };
        java.util.concurrent.CompletableFuture<Void> done = new java.util.concurrent.CompletableFuture<>();
        try {
            targetLevel.world().runAt((int) Math.floor(target.x()), (int) Math.floor(target.z()), region -> {
                try {
                    locked.run();
                } finally {
                    done.complete(null);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            return null;
        }
        return done;
    }

    private void openEntityContainer(Player p, org.domi.furnace.server.entity.ContainerEntity entity, boolean blocked, Text title, boolean hopper) {
        if (player != p || p.isDisconnected()) return;
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            if (blocked) {
                p.send(new org.domi.furnace.server.net.protocol.play.SystemChat(
                        Text.translatable("container.spectatorCantOpen").color(org.domi.furnace.api.text.NamedTextColor.RED), true));
                return;
            }
            var inventory = p.inventoryMenu().inventoryContainer();
            var c = new org.domi.furnace.server.world.EntityContainer(entity, p, world::runAt);
            org.domi.furnace.server.menu.AbstractContainerMenu menu = hopper
                    ? new org.domi.furnace.server.menu.HopperMenu(containerId, inventory, c, null, menus)
                    : org.domi.furnace.server.menu.ChestMenu.threeRows(containerId, inventory, c, null, menus);
            Text shown = login.core == null ? title : login.core.gameEvents().inventoryOpen(p, menu, title);
            if (shown == null) {   // 플러그인 InventoryOpenEvent 취소 — 용기의 startOpen 을 되돌린다
                menu.removed(menus);
                return;
            }
            menus.out(new OpenScreen(containerId, menuTypeId(menu), shown));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);
        }
    }

    /** 플러그인 Menu 화면 열기: 열린 창을 닫고 → 번호를 올리고 → 메뉴 → InventoryOpenEvent(취소되면 그만) → open_screen. */
    private void openPluginMenu(Player p, org.domi.furnace.server.plugin.MenuSession session) {
        if (player != p || p.isDisconnected()) {
            session.openFailed();
            return;
        }
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            var menu = session.createMenu(containerId, p.inventoryMenu().inventoryContainer(), menus);
            Text shown = session.titleForOpen();
            if (login.core != null && (shown = login.core.gameEvents().inventoryOpen(p, menu, shown)) == null) {   // 플러그인 InventoryOpenEvent 취소
                session.openFailed();
                return;
            }
            menus.out(new OpenScreen(containerId, menuTypeId(menu), p.localize(shown)));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);
            session.opened();
        }
    }

    /** Paper CraftHumanEntity#openInventory(엔더 상자 인벤토리): 블록에 매이지 않은 3줄 창, 제목은 "Ender Chest". */
    private void openEnderChest(Player p, Player owner) {
        if (player != p || p.isDisconnected()) return;
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            var c = new org.domi.furnace.server.world.EnderChestContainer(owner.enderChest(), null, world::runAt);
            p.setEnderChestViewOwner(owner);
            var menu = new org.domi.furnace.server.menu.EnderChestMenu(containerId, p.inventoryMenu().inventoryContainer(), c, null, menus);
            Text shown = Text.text("Ender Chest");
            if (login.core != null && (shown = login.core.gameEvents().inventoryOpen(p, menu, shown)) == null) return;
            menus.out(new OpenScreen(containerId, menuTypeId(menu), p.localize(shown)));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);
        }
    }

    /** 열린 플러그인 Menu 의 제목 바꾸기: 같은 창 번호로 open_screen 을 다시 보내고 전체 내용·커서를 다시 맞춘다. */
    private void retitlePluginMenu(Player p, org.domi.furnace.server.plugin.MenuSession session, Text title) {
        if (player != p || p.isDisconnected()) return;
        try (var menuHeld = p.menuLock().hold()) {
            var menu = p.containerMenu();
            if (menu == null || menu.pluginOwner() != session) return;
            menus.out(new OpenScreen(menu.containerId, menuTypeId(menu), p.localize(title)));
            menu.sendAllDataToRemote();
        }
    }

    /**
     * 바닐라 Merchant.openTradingScreen(player, title, villagerLevel): 거래 화면을 열고 거래 목록을 보낸다.
     * 주민·떠돌이 상인 엔티티가 생기면 그쪽에서 부른다(이벤트 루프 밖에서 불러도 된다).
     */
    public void openMerchantScreen(org.domi.furnace.server.trade.Merchant merchant, Text title, int villagerLevel) {
        Player p = player;
        if (p == null) return;
        queueMenuTask(ctx, p, () -> {
            if (p.isDisconnected()) return;
            try (var menuHeld = p.menuLock().hold()) {
                if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
                int containerId = p.nextContainerCounter();
                merchant.setTradingPlayer(menus);
                var menu = new org.domi.furnace.server.menu.MerchantMenu(containerId, p.inventoryMenu().inventoryContainer(), menus, merchant);
                Text shown = login.core == null ? title : login.core.gameEvents().inventoryOpen(p, menu, title);
                if (shown == null) {   // 플러그인 InventoryOpenEvent 취소
                    merchant.setTradingPlayer(null);
                    return;
                }
                menus.out(new OpenScreen(containerId, menuTypeId(menu), shown));
                menu.addSlotListener(menus);
                p.setContainerMenu(menu);
                menu.setSynchronizer(menus);
                var offers = merchant.offers();
                if (!offers.isEmpty()) {
                    menus.out(new org.domi.furnace.server.net.protocol.play.MerchantOffersPacket(containerId, offers, villagerLevel,
                            merchant.villagerXp(), merchant.showProgressBar(), merchant.canRestock()));
                }
            }
        });
    }

    /**
     * 바닐라 handleEditBook: 핫바(0~8)·보조 손(40) 칸의 깃펜 책을 저장(제목 없음)하거나 서명(제목 있음)한다. 창 칸으로 바꿔 넣고 바뀐 칸을 방송한다.
     * 글자 걸러내기는 없다. 값이 코덱 한도(쪽 1024자·제목 32자)를 넘으면 무시한다(바닐라는 일단 담고 이후 저장·전송에서 실패한다).
     */
    private void handleEditBook(Player p, int slot, java.util.List<String> pages, String title) {
        if (!org.domi.furnace.server.entity.BookEditing.validSlot(slot)) return;
        int ws = org.domi.furnace.server.entity.BookEditing.windowSlot(slot);
        try (var menuHeld = p.menuLock().hold()) {
            ItemStack cur = p.inventory().get(ws);
            ItemStack out;
            String bookAuthor = null;
            java.util.List<org.domi.furnace.api.text.Text> bookPageTexts = null;
            var core = login.core;
            if (core != null && org.domi.furnace.server.entity.BookEditing.write(cur, java.util.List.of()) != null) {   // 깃펜 책일 때만 플러그인 PlayerEditBookEvent
                var edit = core.gameEvents().editBook(p, slot, org.domi.furnace.server.entity.BookEditing.pagesOf(cur), pages, title);
                if (edit == null) return;
                pages = edit.pages();
                title = edit.title();
                bookAuthor = edit.author();
                bookPageTexts = edit.pageTexts();
            }
            try {
                out = title == null ? org.domi.furnace.server.entity.BookEditing.write(cur, pages)
                        : org.domi.furnace.server.entity.BookEditing.sign(cur, title, pages, bookAuthor == null ? p.name() : bookAuthor, bookPageTexts);
            } catch (RuntimeException e) {   // 코덱 한도 초과 등: 연결을 끊지 않고 무시
                log.warn(Lang.t("net.edit-book-ignored", p.name(), e.toString()));
                return;
            }
            if (out == null) return;
            var im = p.inventoryMenu();
            im.getSlot(ws).setByPlayer(out);
            im.broadcastChanges();
        }
    }

    /** 바닐라·Paper handleInteract: 손이 닿는 엔티티만(상호작용 거리 + 1). 공격(1)은 때리고, 상호작용(0·2)은 주민이면 거래 화면을 연다. */
    private void handleInteractEntity(org.domi.furnace.server.world.Region region, Player p, int entityId, int action, int hand, float hitX, float hitY, float hitZ) {
        if (action != 1 && p.followsBehaviorUse(hand, false)) {   // 플러그인 아이템 동작이 받아들인 클릭에 딸려 온 왼손 패킷
            org.domi.furnace.server.plugin.ClientResync.hand(p, hand);
            return;
        }
        // 바닐라 handleInteract: 기능이 꺼진 아이템을 든 손은 상호작용도 공격(주 손)도 하지 않는다
        final boolean handEnabled = org.domi.furnace.server.data.FeatureFlags.stackEnabled(
                p.inventory().get(action == 1 || hand == 0 ? p.inventory().heldWindowSlot() : 45));
        Player tp = region.players().get(entityId);
        if (tp != null) {   // 다른 플레이어: 공격만(상호작용은 플레이어에게 할 것이 없다). 관전자는 공격 대신 시점이라 넘어간다
            boolean inReach = p.canInteractWithEntity(tp.boundingBox(), 3.0);
            if (action == 1 && tp == p && inReach && p.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR) {   // Paper: 관전자의 자기 공격은 끊지 않는다
                kickInvalidAttack(p);
                return;
            }
            inReach &= handEnabled;
            if (action == 1 && inReach) {
                // ServerPlayer.attack: 관전자는 때리지 않고 그 대상의 시점으로
                if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) { if (tp != p) region.setCamera(p, tp); }
                else region.attackPlayer(p, tp);
            } else if (action != 1 && tp != p && inReach) {
                final ItemStack held = p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45);
                var ge = region.level().gameEvents();
                if (action == 2 ? ge.playerInteractAtEntity(p, tp, hand, held, hitX, hitY, hitZ) : ge.playerInteractPlayer(p, tp, hand, held)) {
                    if (action == 0) region.useItemOnEntity(p, hand, tp);   // 플러그인 아이템 동작(Item.interactLivingEntity)
                } else {
                    org.domi.furnace.server.plugin.ClientResync.hand(p, hand);
                }
            }
            return;
        }
        var e = region.level().entities().get(entityId);
        final ItemStack heldBefore = p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45);   // 바닐라 handleInteract: 상호작용 전 손에 든 것의 사본
        if (e == null) {   // 엔더 드래곤 파트(본체 id+1..+8): 바닐라 getEntityOrPart
            for (int k = 1; k <= 8 && e == null; k++) {
                if (region.level().entities().get(entityId - k) instanceof org.domi.furnace.server.entity.EnderDragon dragon) {
                    var part = dragon.partById(entityId);
                    if (action == 1 && handEnabled && dragon.isAlive() && p.canInteractWithEntity(part.boundingBox(), 3.0)) region.attackDragonPart(p, part);
                    return;
                }
            }
        }
        if ((e == null || e.isRemoved()) && p.gameEvents().wantsUseUnknownEntity()) {
            var elsewhere = region.level().world().entityIndex().get(entityId);   // 다른 region 의 엔티티는 모르는 엔티티가 아니다
            if (elsewhere == null || elsewhere == e) p.gameEvents().useUnknownEntity(p, entityId, action == 1, action == 1 ? 0 : hand, action == 2 ? new double[] {hitX, hitY, hitZ} : null);
        }
        if (e == null || e.isRemoved()) return;
        if (!p.canInteractWithEntity(e.boundingBox(), 3.0)) return;
        if (action == 1 && (e instanceof org.domi.furnace.server.entity.ItemEntity || e instanceof org.domi.furnace.server.entity.ExperienceOrb
                || e instanceof org.domi.furnace.server.entity.AbstractArrow arrow && !arrow.isAttackable())) {
            kickInvalidAttack(p);
            return;
        }
        if (!handEnabled) return;
        if (action != 1) {
            var ge = region.level().gameEvents();
            boolean go = action == 2 ? ge.playerInteractAtEntity(p, e, hand, heldBefore, hitX, hitY, hitZ) : ge.playerInteractEntity(p, e, hand, heldBefore);
            if (!go) {   // 플러그인 취소: 아무 상호작용도 하지 않고, 클라이언트가 예측한 손 아이템과 엔티티 모습을 되돌린다
                org.domi.furnace.server.plugin.ClientResync.hand(p, hand);
                resendInteracted(p, e, heldBefore);
                return;
            }
            // Paper: 처리기가 든 것을 바꿨으면 클라이언트가 예측한 모습을 되돌리고 상호작용은 이어 간다
            if (p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45).itemId() != heldBefore.itemId()) resendInteracted(p, e, heldBefore);
            if (e.isRemoved()) return;
            if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) {   // Player.interactOn: 관전자는 창이 있는 것(MenuProvider)만 연다
                if (action == 0 && e instanceof org.domi.furnace.server.entity.AbstractMinecartContainer c) c.interact(p, hand);
                else if (action == 0 && e instanceof org.domi.furnace.server.entity.ChestBoat boat) boat.interactWithContainerVehicle(p);
                return;
            }
        }
        if (action != 0 || p.gameMode() != org.domi.furnace.server.world.GameMode.CREATIVE) {
            interactEntity(region, p, e, action, hand, hitY, heldBefore);
            return;
        }
        // Player.interactOn: 크리에이티브는 상호작용이 줄인 손 스택의 개수를 되돌린다(INTERACT_AT 은 아니다)
        final int slot = hand == 0 ? p.inventory().heldWindowSlot() : 45;
        final ItemStack inHand = p.inventory().get(slot);
        interactEntity(region, p, e, action, hand, hitY, heldBefore);
        ItemStack after = p.inventory().get(slot), kept = org.domi.furnace.server.block.BlockPlacement.creativeKeeps(inHand, after);
        if (kept != after) p.inventory().set(slot, kept);
    }

    /** 바닐라 handleInteract.onAttack: 때릴 수 없는 것(떨어진 아이템·경험치·박힌 화살·자기 자신)을 때렸다는 패킷은 끊는다. */
    private static void kickInvalidAttack(Player p) {
        p.kick(new Disconnect(Text.translatable("multiplayer.disconnect.invalid_entity_attacked")),
                org.domi.furnace.api.event.player.PlayerKickEvent.Cause.INVALID_ENTITY_ATTACKED);
        log.warn("Player {} tried to attack an invalid entity", p.name());
    }

    /** {@link #handleInteractEntity} 의 상호작용 몸통: 거리·플러그인 이벤트를 지난 뒤. */
    private void interactEntity(org.domi.furnace.server.world.Region region, Player p, org.domi.furnace.server.entity.Entity e, int action, int hand, float hitY,
            ItemStack heldBefore) {
        var hooks = e.overrides;
        if (action == 0 && hooks != null && hooks.interact(p, hand)) {   // 사용자 엔티티 종류의 상호작용(Entity#interact 재정의)
            interactedWith(p, heldBefore, e);
            return;
        }
        // 플러그인 아이템 동작(Item.interactLivingEntity). 갑옷 거치대는 클라이언트가 위치 상호작용(2)에서 멈춰 0 을 보내지 않는다(이름표를 들었을 때만 0)
        int itemAction = e instanceof org.domi.furnace.server.entity.ArmorStand
                && !org.domi.furnace.server.item.ItemTools.itemName(heldBefore).equals("minecraft:name_tag") ? 2 : 0;
        if (action == itemAction) {
            var r = region.useItemOnEntity(p, hand, e);
            if (r instanceof org.domi.furnace.server.block.InteractionResult.Success s) interactedWith(p, s.wasItemInteraction() ? heldBefore : ItemStack.EMPTY, e);
            if (r != org.domi.furnace.server.block.InteractionResult.PASS) return;
        }
        boolean unleashing = e instanceof org.domi.furnace.server.entity.Leashable l && l.getLeashHolder() == p;
        if (action == 1 && p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) {
            // ServerPlayer.attack: 관전자의 왼쪽 클릭은 공격 대신 그 엔티티의 시점으로
            if (e instanceof org.domi.furnace.server.entity.LivingEntity || e.isPickable()) region.setCamera(p, e);
        } else if (action == 1) {
            if (e instanceof org.domi.furnace.server.entity.LivingEntity le) region.attack(p, le);
            else if (e.isPickable()) region.attackEntity(p, e);
        } else if (action == 0 && e instanceof org.domi.furnace.server.entity.Mob nameMob
                && org.domi.furnace.server.entity.ItemEffects.nameTag(p, hand, p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45), nameMob)) {
            // Mob.checkAndHandleImportantInteractions: 이름표가 끈·mobInteract 보다 먼저
            interactedWith(p, heldBefore, e);
        } else if (action == 0 && e instanceof org.domi.furnace.server.entity.Mob eggMob
                && org.domi.furnace.server.entity.ItemEffects.spawnEggOffspring(p, hand, p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45), eggMob)) {
            // 같은 checkAndHandleImportantInteractions 의 스폰 알: 이름표 다음, 끈·mobInteract 보다 먼저 같은 종류 새끼를 낳는다
            interactedWith(p, heldBefore, e);
            p.swing(hand, true);   // SUCCESS_SERVER
        } else if (action == 0 && e.shearInteract(p, hand, p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45))) {
            interactedWith(p, heldBefore, e);   // Entity.interact 의 가위(끈 끊기·장비 깎기)
        } else if (action == 0 && e instanceof org.domi.furnace.server.entity.Leashable leashMob
                && leashMob.interactLeash(p, hand, heldBefore)) {
            // Entity.interact 의 끈 맺기·풀기(mobInteract 보다 먼저). 1.21.4: 풀기는 아이템을 쓰지 않은 성공(withoutItem)
            interactedWith(p, unleashing ? ItemStack.EMPTY : heldBefore, e);
        } else if (e instanceof org.domi.furnace.server.entity.LeashFenceKnotEntity knot) {
            if (action == 0) {
                knot.interact(p, hand);
                interactedWith(p, heldBefore, e);
            }
        } else if (e instanceof org.domi.furnace.server.entity.Boat boat) {
            if (action == 0 && boat.interact(p, hand)) interactedWith(p, heldBefore, e);
        } else if (e instanceof org.domi.furnace.server.entity.AbstractMinecart cart) {
            if (action == 0) {
                boolean used = false;
                if (cart instanceof org.domi.furnace.server.entity.Minecart m) used = m.interact(p, hand);
                else if (cart instanceof org.domi.furnace.server.entity.MinecartFurnace f) used = f.interact(p, hand);
                else if (cart instanceof org.domi.furnace.server.entity.AbstractMinecartContainer c) used = c.interact(p, hand);
                if (used) interactedWith(p, heldBefore, e);
            }
        } else if (e instanceof org.domi.furnace.server.entity.HangingEntity hanging) {
            if (action == 0 && hanging.interact(p, hand)) interactedWith(p, heldBefore, e);
        } else if (e instanceof org.domi.furnace.server.entity.Interaction box) {
            if (action == 0 && box.interact(p)) interactedWith(p, heldBefore, e);   // 서버 결과 CONSUME: 소비한 상호작용
        } else if (e instanceof org.domi.furnace.server.entity.ArmorStand stand) {
            if (action == 2) {
                if (stand.interactAt(p, hitY, hand)) {
                    interactedWith(p, heldBefore, e);
                    p.swing(hand, true);   // SUCCESS_SERVER
                }
            } else if (action == 0) {   // Player.interactOn: Entity.interact 가 PASS 면 아이템의 interactLivingEntity(이름표)
                if (org.domi.furnace.server.entity.ItemEffects.nameTag(p, hand, p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45), stand)) interactedWith(p, heldBefore, e);
            }
        } else if (e instanceof org.domi.furnace.server.entity.WanderingTrader wt && action == 0) {
            // 바닐라 WanderingTrader.mobInteract: 거래가 있으면 거래 화면(레벨 1), 없으면 소비만. 주 손이면 대화 통계. 주민 스폰 알을 들면 넘긴다.
            switch (wt.mobInteract(p, hand == 0, holdsVillagerSpawnEgg(p, hand))) {
                case OPEN_TRADE -> {
                    openMerchantScreen(wt, wt.tradeTitle(), 1);
                    interactedWith(p, heldBefore, e);
                }
                case CONSUME -> interactedWith(p, heldBefore, e);
                case PASS -> { }
            }
        } else if (e instanceof org.domi.furnace.server.entity.Mob mob && !(e instanceof org.domi.furnace.server.entity.Villager) && action == 0) {
            var inv = p.inventory();
            var held = inv.get(hand == 0 ? inv.heldWindowSlot() : 45);
            if (mob.interact(p, hand, held, region) || mob.equipOnInteract(p, hand, held)) interactedWith(p, mob.takeItemlessInteraction() ? ItemStack.EMPTY : heldBefore, e);
        } else if (e instanceof org.domi.furnace.server.entity.Villager vv && action == 0) {
            // 바닐라 Villager.mobInteract(웅크려도 같다): 아기·거래 없음은 불만 표시, 거래가 있으면 특별 가격을 갱신하고 거래 화면
            switch (vv.mobInteract(p, hand == 0, holdsVillagerSpawnEgg(p, hand))) {
                case OPEN_TRADE -> {
                    openMerchantScreen(vv, vv.tradeTitle(), vv.villagerLevel());
                    interactedWith(p, heldBefore, e);
                }
                case CONSUME -> interactedWith(p, heldBefore, e);
                case PASS -> { }
            }
        }
    }

    /**
     * 플러그인이 클릭을 막은 뒤 클라이언트가 미리 바꿔 그린 모습을 되돌린다(Paper performInteraction): 엔티티 데이터 모두, 끈을 들었으면 끈,
     * 알레이·말은 장비, 물 양동이로 담기는 것은 스폰 묶음 통째로.
     */
    private void resendInteracted(Player p, org.domi.furnace.server.entity.Entity e, ItemStack held) {
        if (e.isRemoved()) return;
        String item = org.domi.furnace.server.item.ItemTools.itemName(held);
        if (e.tracker != null && e instanceof org.domi.furnace.server.entity.Bucketable && item.equals("minecraft:water_bucket")) p.sendBundle(e.tracker.pairingPackets());
        if (e instanceof org.domi.furnace.server.entity.Mob m && item.equals("minecraft:lead")) {
            p.send(new org.domi.furnace.server.net.protocol.play.SetEntityLink(e.id(), m.isLeashed() ? m.getLeashHolder().id() : 0));
        }
        p.send(new org.domi.furnace.server.net.protocol.play.SetEntityData(e.id(), e.entityData().allValues()));
        if (e instanceof org.domi.furnace.server.entity.Allay || e instanceof org.domi.furnace.server.entity.AbstractHorse) {
            var le = (org.domi.furnace.server.entity.LivingEntity) e;
            java.util.List<org.domi.furnace.server.net.protocol.play.SetEquipment.Entry> eq = new java.util.ArrayList<>();
            for (var slot : org.domi.furnace.server.entity.EquipmentSlot.values()) eq.add(new org.domi.furnace.server.net.protocol.play.SetEquipment.Entry(slot, le.getItemBySlot(slot)));
            p.send(new org.domi.furnace.server.net.protocol.play.SetEquipment(e.id(), eq));
        }
    }

    /** 그 손에 든 것이 주민 스폰 알(Items.VILLAGER_SPAWN_EGG)인가. 주민·떠돌이 상인의 mobInteract 가 이것만 거른다. */
    private static boolean holdsVillagerSpawnEgg(Player p, int hand) {
        return org.domi.furnace.server.item.ItemTools.itemName(p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45)).equals("minecraft:villager_spawn_egg");
    }

    /**
     * 바닐라 handleInteract: 상호작용이 행동을 소비했으면 player_interacted_with_entity(상호작용 전 손 아이템 사본, 대상).
     * 아이템으로 한 일이 아니면(wasItemInteraction 거짓) 부르는 쪽이 빈 스택을 넘긴다.
     */
    private void interactedWith(Player p, ItemStack held, org.domi.furnace.server.entity.Entity target) {
        var item = org.domi.furnace.server.ServerCore.lootStackOf(held);
        var ent = org.domi.furnace.server.entity.KillCredit.lootOf(target);
        p.triggerAdvancement(a -> a.triggerItemEntity("minecraft:player_interacted_with_entity", item, ent));
    }

    /** 바닐라 handleSetBeaconPacket. */
    private void handleSetBeacon(Player p, String primary, String secondary) {
        var menu = p.containerMenu();
        if (!(menu instanceof org.domi.furnace.server.menu.BeaconMenu beacon)) return;
        Runnable body = () -> {
            if (p.containerMenu() != menu) return;
            if (!beacon.stillValid(menus)) log.debug("Player {} interacted with invalid menu {}", p.name(), menu);
            else {
                var bpos = menu.containerBlockPos();
                beacon.updateEffects(primary, secondary, login.core == null ? null : (pe, se) -> {
                    var c = login.core.gameEvents().playerChangeBeaconEffect(p, p.dimension(), new org.domi.furnace.server.block.Pos(bpos[0], bpos[1], bpos[2]), pe, se);
                    return new org.domi.furnace.server.menu.BeaconMenu.Change(c.cancelled(), c.primary(), c.secondary(), c.consumeItem());
                });
                beacon.broadcastChanges();
            }
        };
        int[] bp = menu.containerBlockPos();
        world.runAt(bp[0], bp[2], region -> runOnBlockRegion(region, p, menu, bp, body));
    }

    /** 바닐라 handleRenameItem: 열린 창이 모루이면 유효성을 보고 이름을 바꾼다. */
    private void handleRenameItem(Player p, String name) {
        var menu = p.containerMenu();
        if (!(menu instanceof org.domi.furnace.server.menu.AnvilMenu anvil)) return;
        Runnable body = () -> {
            if (p.containerMenu() != menu) return;
            if (!anvil.stillValid(menus)) log.debug("Player {} interacted with invalid menu {}", p.name(), menu);
            else {
                anvil.setItemName(name);
                anvil.broadcastChanges();
            }
        };
        int[] bp = menu.containerBlockPos();
        if (bp == null) {   // 블록에 매이지 않은 모루(플러그인이 NMS 로 만든 창, checkReachable 거짓): 플레이어 쪽 메뉴 잠금에서
            try (var menuHeld = p.menuLock().hold()) { body.run(); }
            return;
        }
        world.runAt(bp[0], bp[2], region -> runOnBlockRegion(region, p, menu, bp, body));
    }

    /**
     * 바닐라 handleContainerSlotStateChanged: 관전자가 아니고 열린 창 번호가 같고 제작기 창이면 setSlotState(빈 칸만 바뀐다).
     * 바닐라는 stillValid 를 보지 않는다. 데이터 칸 변경은 다음 틱 broadcastChanges 가 보낸다.
     */
    private void handleContainerSlotStateChanged(Player p, int slotId, int containerId, boolean newState) {
        if (!(p.containerMenu() instanceof org.domi.furnace.server.menu.CrafterMenu menu) || menu.containerId != containerId) return;
        int[] bp = menu.containerBlockPos();
        world.runAt(bp[0], bp[2], region -> runOnBlockRegion(region, p, menu, bp, () -> {
            if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return;
            menu.crafter().setSlotState(slotId, newState, region.level());
        }));
    }

    /** 바닐라 handleContainerButtonClick: 열린 창이 맞고 관전자가 아니며 유효하면 clickMenuButton, 바뀌었으면 broadcastChanges. */
    private java.util.concurrent.CompletableFuture<?> handleContainerButtonClick(org.domi.furnace.server.world.Region here, Player p, int containerId, int buttonId) {
        var menu = p.containerMenu();
        if (menu == null || menu.containerId != containerId) return null;
        Runnable body = () -> {
            if (p.containerMenu() != menu) return;
            if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR || p.vitals().isDeadOrDying()) return;
            if (!menu.stillValid(menus)) {
                log.debug("Player {} interacted with invalid menu {}", p.name(), menu);
            } else if (menu.clickMenuButton(menus, buttonId)) {
                menu.broadcastChanges();
            }
        };
        int[] bp = menu.containerBlockPos();
        if (bp == null) {
            menu.runWhole(() -> {   // 인벤토리 줄(지금 스레드)
                try (var menuHeld = p.menuLock().hold()) { body.run(); }
            });
            return null;
        }
        return runOnMenuBlock(here, p, menu, bp, body);
    }

    private void applyContainerClick(Player p, org.domi.furnace.server.menu.AbstractContainerMenu menu, int stateId, int slotNum, int button,
            org.domi.furnace.server.menu.ClickType type, java.util.Map<Integer, org.domi.furnace.server.item.HashedStack> changed, org.domi.furnace.server.item.HashedStack carried) {
        if (p.containerMenu() != menu) return;   // 그 사이 닫혔다
        if (p.vitals().isDeadOrDying()) return;   // 큐에서 기다리는 사이 죽었다
        try {
            if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) {
                menu.sendAllDataToRemote();
            } else if (!menu.stillValid(menus)) {
                log.debug("Player {} interacted with invalid menu {}", p.name(), menu);
            } else if (!menu.isValidSlotIndex(slotNum)) {
                log.debug("Player {} clicked invalid slot index: {}, available slots: {}", p.name(), slotNum, menu.slots.size());
            } else if (type == org.domi.furnace.server.menu.ClickType.QUICK_CRAFT && menu.singleSlotQuickCraftEnd(button) >= 0) {
                // 한 칸 끌기: 바닐라는 그 칸 PICKUP 으로 바꾼다. Paper 처럼 PICKUP 클릭으로 다시 처리해 플러그인이 그 클릭을 보고 막을 수 있게 한다
                int only = menu.singleSlotQuickCraftEnd(button);
                int pickupButton = menu.quickcraftType();
                menu.abortQuickCraft();
                applyContainerClick(p, menu, stateId, only, pickupButton, org.domi.furnace.server.menu.ClickType.PICKUP, changed, carried);
            } else if (login.core != null && !login.core.gameEvents().inventoryClick(p, menu, slotNum, button, type)) {   // 플러그인 InventoryClickEvent 취소: 적용하지 않고 전체 재전송
                menu.sendAllDataToRemote();
            } else {
                boolean stateMismatch = stateId != menu.getStateId();
                menu.suppressRemoteUpdates();
                menu.clicked(slotNum, button, type, menus);
                var cursorAfter = login.core == null ? null : login.core.gameEvents().takeCursorAfterClick();
                if (cursorAfter != null) menu.setCarried(cursorAfter);
                for (var e : changed.entrySet()) menu.receiveRemoteSlot(e.getKey(), e.getValue());
                menu.receiveRemoteCarried(carried);
                menu.resumeRemoteUpdates();
                if (stateMismatch) menu.broadcastFullState();
                else menu.broadcastChanges();
            }
        } catch (RuntimeException e) {
            menu.resumeRemoteUpdates();
            log.warn(Lang.t("net.container-click-failed", menu, e.toString()));
            closeFlushed(ctx);
        }
    }

    /**
     * 인벤토리 줄에서 확인한 블록 창 작업: 그 블록 칸의 주인이 지금 region 이면 바로 돌려 줄의 순서를 지키고(같은 region 이 보통이다),
     * 아니면 그 블록의 region 으로 넘기고 그 Future 를 돌려준다 — 줄은 use_item_on 처럼 끝날 때까지 멈춘다(뒤 패킷이 앞지르지 않게).
     */
    private java.util.concurrent.CompletableFuture<?> runOnMenuBlock(org.domi.furnace.server.world.Region here, Player p,
            org.domi.furnace.server.menu.AbstractContainerMenu menu, int[] bp, Runnable body) {
        if (here != null && here.isOwnerThread() && world.regionizer().ownerOf(bp[0] >> 4, bp[2] >> 4) == here) {
            runOnBlockRegion(here, p, menu, bp, body);
            return null;
        }
        return forwardToBlockRegion(bp[0], bp[2], region -> runOnBlockRegion(region, p, menu, bp, body));
    }

    /** 블록에 매인 창의 작업을 그 블록의 region 스레드에서 돌린다 — 청크가 내려갔거나 창이 바뀌었으면 body 를 돌리지 않는다. */
    private void runOnBlockRegion(org.domi.furnace.server.world.Region region, Player p,
            org.domi.furnace.server.menu.AbstractContainerMenu menu, int[] bp, Runnable body) {
        try (var menuHeld = p.menuLock().hold()) {
            if (p.containerMenu() != menu) return;
            if (!region.chunkLoaded(ChunkPos.ofBlock(bp[0], bp[2]))) {   // 청크 없이 상자를 읽거나 쓰지 않는다
                if (menu.checkReachable) {
                    closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.UNLOADED);
                    return;
                }
                // force 로 연 창(Paper stillValid 는 검사만 건너뛴다): 닫지 않는다. 블록을 읽는 동작(모루 손상·책장 세기)만 그때 청크를 불러온다(아래 forceLoad)
            }
            org.domi.furnace.server.world.MenuBlockContext.runIn(region, body);
            region.touchedByPlayer(bp[0], bp[2]);
        }
    }

    /** 제작대 화면 열기(CraftingTableBlock.useWithoutItem → openMenu): 3×3 격자 + 결과 칸. */
    private boolean openCraftingTable(int x, int y, int z, boolean force, Text title) {
        Player p = player;
        if (p == null || p.isDisconnected()) return false;
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            var menu = new org.domi.furnace.server.menu.CraftingMenu(containerId, p.inventoryMenu().inventoryContainer(), menus, new int[]{x, y, z}, () -> {
                // 제작대 블록이 아직 그 자리에 있는가 — 블록을 가진 region 스레드(MenuBlockContext 안)에서만 부른다
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                return region == null || "minecraft:crafting_table".equals(world.blockRegistry().nameOf(region.getBlock(x, y, z)));
            });
            menu.checkReachable = !force;   // CraftHumanEntity.openWorkbench(force): 열린 뒤 곧바로 거리·블록 검사를 끈다
            menu.titleKey = "container.crafting";
            menu.titleText = title;
            Text shown = title != null ? title : Text.translatable("container.crafting");
            if (login.core != null && (shown = login.core.gameEvents().inventoryOpen(p, menu, shown)) == null) return false;   // 플러그인 InventoryOpenEvent 취소
            menus.out(new OpenScreen(containerId, menuTypeId(menu), shown));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);
            return true;
        }
    }

    private interface BlockMenuFactory {
        org.domi.furnace.server.menu.AbstractContainerMenu create(int containerId, org.domi.furnace.server.menu.Container playerInventory,
                int[] pos, org.domi.furnace.server.menu.BlockAccess access);
    }

    /** 블록에 매인 화면(석재 절단기·숫돌 등) 열기 — 그 좌표가 아직 block 인 동안만 유효하다. */
    /**
     * 블록 창의 접근(openBlockMenu 가 여는 모루·제작대·마법 부여대 …와 같은 몸통). 아래는 블록을 가진 region 스레드(MenuBlockContext 안)에서만 불린다 —
     * 문맥이 없으면 읽기는 기본값, 쓰기는 하지 않는다. 플러그인이 NMS 로 만들어 그 칸에 매인 모루도 이 접근을 쓴다(InventoryHost#blockMenuAccess).
     */
    private org.domi.furnace.server.menu.BlockAccess blockAccess(Player p, int x, int y, int z, java.util.Set<String> blocks, boolean force) {
        return new org.domi.furnace.server.menu.BlockAccess() {
            // 아래는 블록을 가진 region 스레드(MenuBlockContext 안)에서만 불린다
            @Override public boolean stillBlock() {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                return region == null || blocks.contains(world.blockRegistry().nameOf(region.getBlock(x, y, z)));
            }

            @Override public long gameTime() {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                return region == null ? 0L : region.level().gameTime();
            }

            @Override public void playSound(String sound) {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                if (region != null) region.level().playSound(null, x + 0.5, y + 0.5, z + 0.5, sound, "blocks", 1.0F, 1.0F);
            }

            @Override public void levelEvent(int type) {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                if (region != null) region.level().levelEvent(null, type, new org.domi.furnace.server.block.Pos(x, y, z), 0);
            }

            /** Paper: level.getBlockState(pos) 는 getChunk(.., FULL, true) 라 force 창이 쓰는 블록 읽기는 안 불러온 청크를 불러온다. */
            private void forceLoad(org.domi.furnace.server.world.Region region) {
                if (force && !region.chunkLoaded(ChunkPos.ofBlock(x, z))) region.chunkAtBlocking(ChunkPos.ofBlock(x, z));
            }

            @Override public void anvilUsed(boolean infiniteMaterials) {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                if (region == null) return;
                forceLoad(region);
                var pos = new org.domi.furnace.server.block.Pos(x, y, z);
                int state = region.getBlock(x, y, z);
                String name = world.blockRegistry().nameOf(state);
                boolean anvil = "minecraft:anvil".equals(name) || "minecraft:chipped_anvil".equals(name) || "minecraft:damaged_anvil".equals(name);
                if (!infiniteMaterials && anvil && p.random().nextFloat() < 0.12F) {
                    int damaged = org.domi.furnace.server.block.types.AnvilBlock.damage(state);
                    var c = login.core;
                    if (c != null) {   // Paper AnvilDamagedEvent: 손상 뒤 모양을 바꾸거나 취소(취소하면 소리도 없다)
                        String shape = damaged < 0 ? null : world.blockRegistry().nameOf(damaged);
                        var r = c.gameEvents().anvilDamaged(p, p.containerMenu(), shape);
                        if (r != null) {
                            if (r.cancelled()) return;
                            damaged = r.block() == null ? -1 : org.domi.furnace.server.block.types.AnvilBlock.withDamage(state, r.block());
                        }
                    }
                    if (damaged < 0) {
                        region.level().setBlock(pos, 0, 3);
                        region.level().levelEvent(null, 1029, pos, 0);
                    } else {
                        region.level().setBlock(pos, damaged, 2);
                        region.level().levelEvent(null, 1030, pos, 0);
                    }
                } else {
                    region.level().levelEvent(null, 1030, pos, 0);
                }
            }

            @Override public MapInfo mapInfo(ItemStack map) {
                var m = org.domi.furnace.server.map.MapStore.of(map);
                return m == null ? null : new MapInfo(m.locked(), m.scale());
            }

            @Override public void playSound(String sound, float volume, float pitch) {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                if (region != null) region.level().playSound(null, x + 0.5, y + 0.5, z + 0.5, sound, "blocks", volume, pitch);
            }

            @Override public float nextFloat() {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                return region == null ? 0.5F : region.level().random().nextFloat();
            }

            /** EnchantingTableBlock.isValidBookShelf 를 세는 값: 둘레 5×5 의 가장자리(높이 0·1)에 책장이 있고 사이가 비어 있다. */
            @Override public int enchantingPower() {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                if (region == null) return 0;
                forceLoad(region);
                int n = 0;
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) != 2 && Math.abs(dz) != 2) continue;
                    for (int dy = 0; dy <= 1; dy++) {
                        if (org.domi.furnace.server.block.B.isTag(region.getBlock(x + dx, y + dy, z + dz), "minecraft:enchantment_power_provider")
                                && org.domi.furnace.server.block.B.isTag(region.getBlock(x + dx / 2, y + dy, z + dz / 2), "minecraft:enchantment_power_transmitter")) n++;
                    }
                }
                return n;
            }

            /** 숫돌 등: 블록 가운데에 경험치 구슬. */
            @Override public void awardExperience(int amount) {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                if (region != null) region.level().awardExperience(x + 0.5, y + 0.5, z + 0.5, amount,
                        org.domi.furnace.server.entity.ExperienceOrb.GRINDSTONE, p.uuid(), null);
            }

            @Override public int nextInt(int bound) {
                var region = org.domi.furnace.server.world.MenuBlockContext.current();
                return region == null ? 0 : region.level().random().nextInt(bound);
            }
        };
    }

    private boolean openBlockMenu(int x, int y, int z, java.util.Set<String> blocks, String titleKey, BlockMenuFactory factory, boolean force, Text titleOverride) {
        Player p = player;
        if (p == null || p.isDisconnected()) return false;
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            var menu = factory.create(containerId, p.inventoryMenu().inventoryContainer(), new int[]{x, y, z},
                    blockAccess(p, x, y, z, blocks, force));
            menu.checkReachable = !force;   // CraftHumanEntity.openInventory(location, force, material)
            menu.titleKey = titleKey;
            menu.titleText = titleOverride;
            Text shown = titleOverride != null ? titleOverride : Text.translatable(titleKey);
            if (login.core != null && (shown = login.core.gameEvents().inventoryOpen(p, menu, shown)) == null) return false;   // 플러그인 InventoryOpenEvent 취소
            menus.out(new OpenScreen(containerId, menuTypeId(menu), shown));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);
            return true;
        }
    }

    private boolean openStonecutter(int x, int y, int z, boolean force, Text title) {
        return openBlockMenu(x, y, z, java.util.Set.of("minecraft:stonecutter"), "container.stonecutter",
                (id, inv, pos, access) -> new org.domi.furnace.server.menu.StonecutterMenu(id, inv, menus, pos, access), force, title);
    }

    private boolean openSmithing(int x, int y, int z, boolean force, Text title) {
        return openBlockMenu(x, y, z, java.util.Set.of("minecraft:smithing_table"), "container.upgrade",
                (id, inv, pos, access) -> new org.domi.furnace.server.menu.SmithingMenu(id, inv, menus, pos, access), force, title);
    }

    private boolean openLoom(int x, int y, int z, boolean force, Text title) {
        return openBlockMenu(x, y, z, java.util.Set.of("minecraft:loom"), "container.loom",
                (id, inv, pos, access) -> new org.domi.furnace.server.menu.LoomMenu(id, inv, menus, pos, access), force, title);
    }

    private boolean openCartography(int x, int y, int z, boolean force, Text title) {
        return openBlockMenu(x, y, z, java.util.Set.of("minecraft:cartography_table"), "container.cartography_table",
                (id, inv, pos, access) -> new org.domi.furnace.server.menu.CartographyMenu(id, inv, menus, pos, access), force, title);
    }

    private boolean openAnvil(int x, int y, int z, boolean force, Text title) {
        return openBlockMenu(x, y, z, java.util.Set.of("minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil"), "container.repair",
                (id, inv, pos, access) -> new org.domi.furnace.server.menu.AnvilMenu(id, inv, menus, pos, access), force, title);
    }

    private boolean openEnchanting(int x, int y, int z, boolean force, Text title) {
        return openBlockMenu(x, y, z, java.util.Set.of("minecraft:enchanting_table"), "container.enchant",
                (id, inv, pos, access) -> new org.domi.furnace.server.menu.EnchantmentMenu(id, inv, menus, pos, access), force, title);
    }

    private boolean openGrindstone(int x, int y, int z, boolean force, Text title) {
        return openBlockMenu(x, y, z, java.util.Set.of("minecraft:grindstone"), "container.grindstone_title",
                (id, inv, pos, access) -> new org.domi.furnace.server.menu.GrindstoneMenu(id, inv, menus, pos, access), force, title);
    }

    /**
     * 블록 없이 여는 창(Paper MenuType#create 의 화로·양조대·신호기·책 선반·제작기). 안 놓인 블록 엔티티 하나를 창의 용기로 붙인다 —
     * 굽기·양조는 돌지 않고(Paper 의 이런 창도 그렇다) 거리·블록 검사도 없다. (x,y,z) 는 클릭을 처리할 region 을 정하는 칸일 뿐이다.
     */
    private boolean openDetachedMenu(org.domi.furnace.api.menu.BlockMenu kind, int x, int y, int z, Text title) {
        Player p = player;
        if (p == null || p.isDisconnected()) return false;
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            int[] bp = {x, y, z};
            var inv = p.inventoryMenu().inventoryContainer();
            var pos = new org.domi.furnace.server.block.Pos(x, y, z);
            String titleKey;
            org.domi.furnace.server.menu.AbstractContainerMenu menu;
            switch (kind) {
                case FURNACE -> {
                    titleKey = "container.furnace";
                    menu = new org.domi.furnace.server.menu.FurnaceMenu("minecraft:furnace", containerId, inv,
                            new org.domi.furnace.server.world.DetachedContainer(org.domi.furnace.server.block.entity.FurnaceBlockEntity.furnace(pos, 0)), bp, menus);
                }
                case BLAST_FURNACE -> {
                    titleKey = "container.blast_furnace";
                    menu = new org.domi.furnace.server.menu.FurnaceMenu("minecraft:blast_furnace", containerId, inv,
                            new org.domi.furnace.server.world.DetachedContainer(org.domi.furnace.server.block.entity.FurnaceBlockEntity.blastFurnace(pos, 0)), bp, menus);
                }
                case SMOKER -> {
                    titleKey = "container.smoker";
                    menu = new org.domi.furnace.server.menu.FurnaceMenu("minecraft:smoker", containerId, inv,
                            new org.domi.furnace.server.world.DetachedContainer(org.domi.furnace.server.block.entity.FurnaceBlockEntity.smoker(pos, 0)), bp, menus);
                }
                case BREWING_STAND -> {
                    titleKey = "container.brewing";
                    menu = new org.domi.furnace.server.menu.BrewingStandMenu(containerId, inv,
                            new org.domi.furnace.server.world.DetachedContainer(new org.domi.furnace.server.block.entity.BrewingStandBlockEntity(pos, 0)), bp);
                }
                case CRAFTER -> {
                    titleKey = "container.crafter";
                    menu = new org.domi.furnace.server.menu.CrafterMenu(containerId, inv,
                            new org.domi.furnace.server.world.DetachedContainer(new org.domi.furnace.server.block.entity.CrafterBlockEntity(pos, 0)), bp, menus);
                }
                case BEACON -> {
                    titleKey = "container.beacon";
                    menu = new org.domi.furnace.server.menu.BeaconMenu(containerId, inv, new org.domi.furnace.server.block.entity.BeaconBlockEntity(pos, 0), bp,
                            new org.domi.furnace.server.menu.BlockAccess() {
                                @Override public boolean stillBlock() { return true; }

                                @Override public long gameTime() { return 0L; }

                                @Override public void playSound(String sound) { }
                            });
                }
                case LECTERN -> {
                    titleKey = "container.lectern";
                    menu = new org.domi.furnace.server.menu.LecternMenu(containerId,
                            new org.domi.furnace.server.world.LecternContainer(new org.domi.furnace.server.block.entity.LecternBlockEntity(pos, 0), true), bp);
                }
                default -> throw new IllegalArgumentException("not a blockless window kind: " + kind);
            }
            menu.checkReachable = false;
            menu.titleKey = titleKey;
            menu.titleText = title;
            Text shown = title != null ? title : Text.translatable(titleKey);
            if (login.core != null && (shown = login.core.gameEvents().inventoryOpen(p, menu, shown)) == null) return false;   // 플러그인 InventoryOpenEvent 취소
            menus.out(new OpenScreen(containerId, menuTypeId(menu), shown));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);
            return true;
        }
    }

    /** minecraft:menu 레지스트리 번호(generic_9x1.. 이 앞에서부터 0..5). */
    private static int menuTypeId(org.domi.furnace.server.menu.AbstractContainerMenu menu) {
        String type = menu.menuType();
        Integer id = org.domi.furnace.server.item.ItemContext.installed() ? org.domi.furnace.server.item.ItemContext.id("minecraft:menu", type) : null;
        if (id != null) return id;
        if (type.startsWith("minecraft:generic_9x")) return type.charAt(type.length() - 1) - '1';
        throw new IllegalStateException("menu type id unknown: " + type);
    }

    /** 바닐라 handleContainerClose → ServerPlayer.doCloseContainer. */
    private java.util.concurrent.CompletableFuture<?> handleContainerClose(org.domi.furnace.server.world.Region here, Player p) {
        var menu = p.containerMenu();
        int[] bp = menu.containerBlockPos();
        Runnable close = () -> {
            if (p.containerMenu() == menu) doCloseContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.PLAYER);
        };
        if (bp == null) {
            try (var menuHeld = p.menuLock().hold()) { close.run(); }   // 인벤토리 줄(지금 스레드)
            return null;
        }
        return runOnMenuBlock(here, p, menu, bp, close);
    }

    /**
     * 서버가 스스로 닫을 때(Paper handleContainerClose·closeContainer 의 이벤트 + doCloseContainer): 닫기 이벤트 → 창의 removed(커서·제작 격자 돌려주기) →
     * 동기 상태를 인벤토리 창에 넘기고 인벤토리 창으로 돌아간다.
     */
    private void doCloseContainer(Player p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason) {
        var menu = p.containerMenu();
        menu.runClosing(() -> {
            if (login.core != null) login.core.gameEvents().inventoryClose(p, menu, reason);   // 플러그인 InventoryCloseEvent(메뉴 세션은 이벤트 뒤에 끝난다)
            closeMenuQuietly(p, menu, true);
        });
    }

    /**
     * Paper ServerPlayer.doCloseContainer(이벤트 없이): removed 면 창의 removed·동기 상태 넘기기 뒤 인벤토리 창으로 돌아간다. 플러그인 메뉴 세션은 여기서 끝난다
     * (이벤트를 낸 닫기는 이미 끝냈다 — 두 번 끝나지 않는다).
     */
    private void closeMenuQuietly(Player p, org.domi.furnace.server.menu.AbstractContainerMenu menu, boolean removed) {
        if (menu.pluginOwner() instanceof org.domi.furnace.server.plugin.MenuSession ms) ms.closed();
        if (removed) {
            menu.removed(menus);
            p.inventoryMenu().transferState(menu);
        }
        p.setContainerMenu(p.inventoryMenu());
    }

    /**
     * 플러그인이 NMS 로 부른 닫기 조각(ChunkInternals#closeMenuNow — 메뉴 잠금 안, 블록 매인 창은 그 칸 region 문맥). reason 이 있으면 이벤트만 내고(Paper
     * CraftEventFactory.handleInventoryCloseEvent — 창은 그대로), close 면 packet 일 때 알리고 조용히 닫는다(Paper doCloseContainer·closeUnloadedInventory).
     */
    void nmsCloseContainer(Player p, org.domi.furnace.server.menu.AbstractContainerMenu menu,
                           org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason, boolean close, boolean packet, boolean removed) {
        if (reason != null && login.core != null) menu.runClosing(() -> login.core.gameEvents().inventoryCloseEvent(p, menu, reason));
        if (!close) return;
        var now = p.containerMenu();   // Paper 처럼 이벤트 뒤의 지금 창(처리기가 다른 창을 열었으면 그 창)을 닫는다
        if (packet) menus.out(new ContainerClose(now.containerId));
        closeMenuQuietly(p, now, removed);
    }

    /** ServerPlayer.closeContainer: 클라이언트에 닫으라고 알리고 닫는다. */
    private void closeContainer(Player p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reason) {
        var menu = p.containerMenu();
        menus.out(new ContainerClose(menu.containerId));
        doCloseContainer(p, reason);
    }

    /** 메뉴 ↔ 플레이어·연결 어댑터: MenuPlayer(메뉴가 플레이어에게 바라는 것) + MenuSynchronizer(패킷) + MenuListener(inventory_changed). */
    private final class ServerMenus implements org.domi.furnace.server.menu.MenuPlayer, org.domi.furnace.server.menu.MenuSynchronizer,
            org.domi.furnace.server.menu.MenuListener {
        private final Player p;

        ServerMenus(Player p) { this.p = p; }

        @Override public Player entityPlayer() { return p; }

        /** 이벤트 루프 안이면 바로, 아니면(region 스레드) 대기열로 — 접속 순서의 패킷은 바로 나가야 순서가 맞다. */
        void out(Packet pkt) {
            if (onConnectionThread()) send(ctx, pkt);
            else p.send(pkt);
        }

        // --- MenuPlayer
        @Override public boolean isCreative() { return p.gameMode() == org.domi.furnace.server.world.GameMode.CREATIVE; }
        @Override public boolean instabuild() { return p.hasInfiniteMaterials(); }
        @Override public boolean isSpectator() { return p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR; }
        @Override public boolean isDeadOrDying() { return p.vitals().isDeadOrDying(); }
        @Override public boolean hasDisconnected() { return !ctx.channel().isActive(); }

        @Override public void drop(ItemStack stack, boolean includeThrower) {
            if (!stack.isEmpty()) spawnDrop(stack, false, includeThrower);
        }

        @Override public void placeItemBackInInventory(ItemStack stack) {
            if (stack.isEmpty()) return;
            // 바닐라는 칸마다 최대 개수만큼 나눠 넣는다 — 닳은 아이템의 과적 스택도 통째로 한 칸에 두지 않는다
            ItemStack left = inv.placeBack(stack);
            if (!left.isEmpty()) spawnDrop(left, false, false);
        }

        @Override public ItemStack addToInventory(ItemStack stack) {
            return inv.add(stack, false, org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(stack),
                    org.domi.furnace.server.item.ItemTools.damage(stack) > 0);
        }

        @Override public ItemStack inventoryItem(int i) { return inv.get(org.domi.furnace.server.entity.PlayerInventory.windowSlot(i)); }

        @Override public void setInventoryItem(int i, ItemStack s) { inv.set(org.domi.furnace.server.entity.PlayerInventory.windowSlot(i), s); }

        @Override public org.domi.furnace.server.menu.EquipSlot equipmentSlotFor(ItemStack s) {
            return org.domi.furnace.server.menu.EquipSlots.forItem(s);
        }

        @Override public boolean hasBindingCurse(ItemStack s) {
            return org.domi.furnace.server.item.ItemTools.enchantmentLevel(s, "minecraft:binding_curse") > 0;
        }

        @Override public org.domi.furnace.server.recipe.RecipeManager recipes() {
            var c = login.core;
            return c == null ? null : c.recipes();
        }

        @Override public int furnaceExtract(ItemStack stack, int count, int experience, int[] blockPos) {
            var c = login.core;
            return c == null || blockPos == null ? experience : c.gameEvents().furnaceExtract(p, stack, count, experience, blockPos);
        }

        @Override public ItemStack prepareCraft(org.domi.furnace.server.menu.AbstractContainerMenu menu, String recipe, ItemStack result) {
            var c = login.core;
            return c == null ? result : c.gameEvents().prepareCraft(p, menu, recipe, result);   // 플러그인 PrepareItemCraftEvent
        }

        @Override public org.domi.furnace.server.plugin.GameEvents.EnchantOffer[] prepareEnchant(org.domi.furnace.server.menu.AbstractContainerMenu menu, int[] table,
                ItemStack item, int bookshelves, org.domi.furnace.server.plugin.GameEvents.EnchantOffer[] offers, boolean cancelled) {
            var c = login.core;
            return c == null ? offers : c.gameEvents().prepareEnchant(p, menu, table, item, bookshelves, offers, cancelled);   // 플러그인 PrepareItemEnchantEvent
        }

        @Override public org.domi.furnace.server.plugin.GameEvents.EnchantApply enchantItem(org.domi.furnace.server.menu.AbstractContainerMenu menu, int[] table,
                ItemStack item, int button, int cost, java.util.Map<String, Integer> enchants) {
            var c = login.core;
            return c == null ? new org.domi.furnace.server.plugin.GameEvents.EnchantApply(cost, enchants) : c.gameEvents().enchantItem(p, menu, table, item, button, cost, enchants);   // 플러그인 EnchantItemEvent
        }

        @Override public ItemStack prepareResult(org.domi.furnace.server.menu.AbstractContainerMenu menu, ItemStack result) {
            var c = login.core;
            return c == null ? null : c.gameEvents().prepareResult(p, menu, result);
        }

        @Override public org.domi.furnace.server.plugin.GameEvents.AnvilPrepared prepareAnvil(org.domi.furnace.server.menu.AbstractContainerMenu menu, ItemStack result,
                int repairCost, int maximumRepairCost, String renameText) {
            var c = login.core;
            return c == null ? null : c.gameEvents().prepareAnvil(p, menu, result, repairCost, maximumRepairCost, renameText);   // 플러그인 PrepareAnvilEvent
        }

        @Override public boolean doLimitedCrafting() {
            var c = login.core;
            return c != null && c.rulesOf(p.dimension()).getBoolean("doLimitedCrafting");
        }

        @Override public boolean hasRecipe(org.domi.furnace.server.data.ResourceId id) { return p.recipeBook().contains(id); }

        @Override public void awardRecipes(java.util.List<org.domi.furnace.server.data.ResourceId> ids) {
            var rm = recipes();
            if (rm != null) p.awardRecipes(ids, rm);
        }

        @Override public void triggerRecipeCrafted(org.domi.furnace.server.data.ResourceId recipe, java.util.List<ItemStack> grid) {
            var adv = p.advancements();
            if (adv == null) return;
            java.util.List<org.domi.furnace.server.loot.LootStack> items = new java.util.ArrayList<>(grid.size());
            for (ItemStack s : grid) items.add(lootStack(s));
            adv.trigger("minecraft:recipe_crafted", new org.domi.furnace.server.advancement.Criterion.RecipeCraftedEvent(recipe, items));
        }

        @Override public void onItemCrafted(ItemStack stack, int count) {
            // 바닐라 ItemStack.onCraftedBy → awardStat(crafted:<item>, count). TODO(아이템 제작 훅): Item.onCraftedBy(stack, level, player).
            if (!stack.isEmpty() && count > 0) p.awardStat("minecraft:crafted:" + org.domi.furnace.server.item.ItemTools.itemName(stack), count);
        }

        @Override public void awardStat(String stat, int amount) { p.awardStat(stat, amount); }

        @Override
        public void onEquipItem(org.domi.furnace.server.menu.EquipSlot slot, ItemStack oldItem, ItemStack newItem) {
            p.onEquipItem(org.domi.furnace.server.entity.EquipmentSlot.valueOf(slot.name()), oldItem, newItem);
        }

        @Override public boolean mayBuild() {
            var gm = p.gameMode();
            return gm != org.domi.furnace.server.world.GameMode.ADVENTURE && gm != org.domi.furnace.server.world.GameMode.SPECTATOR;
        }

        @Override public int enchantmentSeed() { return p.vitals().enchantmentSeed(); }

        @Override public void onEnchantmentPerformed(int levels) { p.vitals().onEnchantmentPerformed(levels); }

        @Override public org.domi.furnace.server.loot.LootRegistries lootRegistries() {
            var core = login.core;
            return core == null ? null : core.dataPacks().loot().registries();
        }

        /** 경험치 구슬을 플레이어 자리에 낸다(화로 꺼내기 — 바닐라 createExperience(player.position())). */
        @Override public void awardExperience(int amount) {
            double px = p.x(), py = p.y(), pz = p.z();
            java.util.UUID who = p.uuid();
            world.runAt(px, pz, region -> region.level().awardExperience(px, py, pz, amount, org.domi.furnace.server.entity.ExperienceOrb.FURNACE, who, null));
        }

        /** Bundle 소리: 본인은 빼고(클라이언트가 직접 낸다), 높이는 0.8 + 레벨 난수 × 0.4(못 담는 소리는 1). */
        @Override public void playBundleSound(String sound) {
            double px = p.x(), pz = p.z();
            boolean fail = sound.equals("minecraft:item.bundle.insert_fail");
            world.runAt(px, pz, region -> org.domi.furnace.server.entity.Shields.playSoundExceptSelf(p, region.level(), sound, fail ? 1.0F : 0.8F,
                    fail ? 1.0F : 0.8F + region.level().random().nextFloat() * 0.4F));
        }

        @Override public int experienceLevel() { return p.vitals().xpLevel(); }

        @Override public void giveExperienceLevels(int levels) { p.vitals().giveExperienceLevels(levels); }

        @Override public org.domi.furnace.server.loot.Enchantment enchantment(String id) {
            var core = login.core;
            return core == null ? null : core.dataPacks().loot().registries().enchantment(id);
        }

        @Override public boolean enchantmentsCompatible(String a, String b) {
            var core = login.core;
            var ea = enchantment(a);
            var eb = enchantment(b);
            if (core == null || ea == null || eb == null) return true;
            return org.domi.furnace.server.loot.Enchantment.areCompatible(ea, eb, core.dataPacks().loot().registries());
        }

        @Override public boolean enchantmentSupports(String enchantment, ItemStack stack) {
            var core = login.core;
            var e = enchantment(enchantment);
            return core == null || e == null || e.supports(org.domi.furnace.server.item.ItemTools.itemName(stack), core.dataPacks().loot().registries());
        }

        @Override public int enchantmentMinCost(String enchantment, int level) {
            var core = login.core;
            var e = core == null ? null : core.dataPacks().loot().registries().enchantment(enchantment);
            return e == null ? 0 : e.minCost(level);
        }

        @Override public boolean canInteractWithEntity(org.domi.furnace.server.entity.AABB box, double buffer) { return p.canInteractWithEntity(box, buffer); }

        @Override public boolean canReachBlock(int[] pos, double buffer) { return p.canInteractWithBlock(pos[0], pos[1], pos[2], buffer); }

        @Override public boolean isRiding(Object entity) { return p.vehicle() == entity; }

        @Override public double distanceToSqr(double x, double y, double z) {
            double dx = p.x() - x, dy = p.y() - y, dz = p.z() - z;
            return dx * dx + dy * dy + dz * dz;
        }

        // --- MenuSynchronizer (바닐라 ServerPlayer.containerSynchronizer — 패킷마다 상태 번호를 올린다)
        @Override public void sendInitialData(org.domi.furnace.server.menu.AbstractContainerMenu m, java.util.List<ItemStack> items, ItemStack carried, int[] data) {
            out(new ContainerSetContent(m.containerId, m.incrementStateId(), items.toArray(new ItemStack[0]), carried));
            for (int i = 0; i < data.length; i++) out(new ContainerSetData(m.containerId, i, data[i]));
        }

        @Override public void sendSlotChange(org.domi.furnace.server.menu.AbstractContainerMenu m, int slot, ItemStack stack) {
            out(new ContainerSetSlot(m.containerId, m.incrementStateId(), slot, stack));
        }

        @Override public void sendCarriedChange(org.domi.furnace.server.menu.AbstractContainerMenu m, ItemStack stack) {
            out(new org.domi.furnace.server.net.protocol.play.SetCursorItem(stack));
        }

        @Override public void sendDataChange(org.domi.furnace.server.menu.AbstractContainerMenu m, int id, int value) {
            out(new ContainerSetData(m.containerId, id, value));
        }

        // --- MenuListener (ServerPlayer.slotListener: 플레이어 인벤토리 칸이 바뀌면 inventory_changed)
        @Override public void slotChanged(org.domi.furnace.server.menu.AbstractContainerMenu m, int slotIndex, ItemStack stack) {
            var slot = m.getSlot(slotIndex);
            if (!(slot.container instanceof org.domi.furnace.server.menu.PlayerInventoryContainer)) return;
            int ws = org.domi.furnace.server.entity.PlayerInventory.windowSlot(slot.containerIndex());
            if (onConnectionThread() && !firesAdvancementEvents()) fireInventoryChanged(ws);
            else inventoryChangedLater(p, ws);
        }

        /** Paper 의 4인자 판: 듣는 처리기가 있으면 플레이어 region 에서 PlayerInventorySlotChangeEvent 를 부르고, 처리기가 막지 않으면 발전 과제 판정을 잇는다. */
        @Override public void slotChanged(org.domi.furnace.server.menu.AbstractContainerMenu m, int slotIndex, ItemStack before, ItemStack stack) {
            if (login.core == null || !anySubscriber(org.domi.furnace.api.event.player.PlayerInventorySlotChangeEvent.class)) {
                slotChanged(m, slotIndex, stack);
                return;
            }
            var slot = m.getSlot(slotIndex);
            if (!(slot.container instanceof org.domi.furnace.server.menu.PlayerInventoryContainer)) return;
            int inventorySlot = slot.containerIndex(), ws = org.domi.furnace.server.entity.PlayerInventory.windowSlot(inventorySlot);
            onLoop(ctx, () -> onPlayerRegion(ctx, p, () -> {
                if (login.core.gameEvents().playerInventorySlotChange(p, slotIndex, inventorySlot, before, stack)) fireInventoryChanged(ws);
            }, org.domi.furnace.api.event.player.PlayerInventorySlotChangeEvent.class));
        }
    }

    private String previousName;
    private Text kickReason;   // 우리가 끊은 사유(퇴장 로그 "lost connection: 사유"용)
    /** kick 이 사유를 보내기 시작했다(바닐라 handlingFault + setReadOnly). 이벤트 루프 전용. */
    private boolean closing;

    /** 바닐라 접속 거부 사유 → PlayerLoginEvent 결과 종류. */
    private static org.domi.furnace.api.event.player.PlayerLoginEvent.Result loginResult(org.domi.furnace.server.players.PlayerLists.Refusal refusal) {
        if (refusal == null) return org.domi.furnace.api.event.player.PlayerLoginEvent.Result.ALLOWED;
        return switch (refusal.kind()) {
            case BANNED -> org.domi.furnace.api.event.player.PlayerLoginEvent.Result.KICK_BANNED;
            case WHITELIST -> org.domi.furnace.api.event.player.PlayerLoginEvent.Result.KICK_WHITELIST;
            case FULL -> org.domi.furnace.api.event.player.PlayerLoginEvent.Result.KICK_FULL;
        };
    }

    /** 접속 때 PlayerCommandSendEvent 구독자가 있어 명령 트리 전송을 PlayerJoinEvent 뒤로 미뤘는가(접속 순서에서 한 번만 정한다). */
    private boolean deferCommandTree;

    /** 접속 이벤트가 플러그인 창의 클릭이 끝나기를 기다리는 한도. */
    private static final long JOIN_WINDOW_WAIT_MS = 10_000L;
    /** 전역 스레드가 플러그인 창의 자리를 한 번에 기다리는 한도 — 못 잡으면 전역 스레드를 놓았다가 다시 온다(그 창의 클릭이 전역 스레드를 기다릴 수 있다). */
    private static final long MAIN_WINDOW_TRY_MS = 5L;

    /**
     * 바닐라 placeNewPlayer 의 접속 알림을 만들고 PlayerJoinEvent 를 불러 방송할 알림을 돌려준다(없으면 null).
     * 방송은 부른 쪽이 내보내기를 확인한 뒤에 한다(Paper). 접속자 본인도 받는다.
     */
    private Text callJoinEvent(org.domi.furnace.server.ServerCore core, Player p) {
        p.vitals().markSpawnOrigin(p.x(), p.y(), p.z(), p.dimensionKey());   // Paper Entity#getOrigin
        p.worldKnown(p.dimensionKey(), world.levelServices().gameEvents());   // Paper: addNewPlayer 가 조인 이벤트보다 먼저
        Text msg = previousName == null || previousName.equalsIgnoreCase(p.name())
                ? Text.translatable("multiplayer.player.joined", p.displayName())
                : Text.translatable("multiplayer.player.joined.renamed", p.displayName(), previousName);
        msg = msg.color(org.domi.furnace.api.text.NamedTextColor.YELLOW);
        if (core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerJoinEvent.class)) {
            // 접속하지 않은 이 플레이어를 비추던 플러그인 창을 처리기가 접속한 플레이어로 옮긴다 — 그동안 그 창의 클릭이 끼지 않게
            var event = new org.domi.furnace.api.event.player.PlayerJoinEvent(core.plugins().player(p), msg);
            if (!org.domi.furnace.server.menu.PluginWindowGate.beside(() -> core.events().call(event),
                    org.domi.furnace.server.sched.GlobalThread.isGlobalThread() ? 0L : JOIN_WINDOW_WAIT_MS)) {
                log.warn(Lang.t("net.plugin-window-busy-join", p.name(), JOIN_WINDOW_WAIT_MS / 1000));
            }
            msg = event.joinMessage();
        }
        return msg;
    }

    /**
     * CraftInventory.addItem(플레이어 인벤토리): 주 인벤토리 0..35 에서 같은 아이템이 덜 찬 첫 칸부터 채우고, 없으면 첫 빈 칸에 최대 묶음씩 넣는다.
     * 자리가 없으면 남은 것은 버린다(Paper processKeep 은 addItem 의 남은 것을 쓰지 않는다).
     */
    private void addLikeBukkit(ItemStack stack) {
        int left = stack.count();
        int max = Math.min(org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(stack), 99);
        while (left > 0) {
            int partial = -1, empty = -1;
            for (int i = 0; i < 36; i++) {
                ItemStack cur = inv.get(org.domi.furnace.server.entity.PlayerInventory.windowSlot(i));
                if (cur.isEmpty()) {
                    if (empty < 0) empty = i;
                } else if (cur.count() < Math.min(org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(cur), 99) && cur.sameItemSameComponents(stack)) {
                    partial = i;
                    break;
                }
            }
            if (partial >= 0) {
                int ws = org.domi.furnace.server.entity.PlayerInventory.windowSlot(partial);
                ItemStack cur = inv.get(ws);
                int room = Math.min(org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(cur), 99) - cur.count();
                int put = Math.min(room, left);
                inv.set(ws, cur.withCount(cur.count() + put));
                left -= put;
            } else if (empty >= 0) {
                int put = Math.min(max, left);
                inv.set(org.domi.furnace.server.entity.PlayerInventory.windowSlot(empty), stack.withCount(put));
                left -= put;
            } else {
                return;
            }
        }
    }

    /** 아직 돌지 않은 죽음 뒷일(창 닫기·떨구기·비우기). 넣기와 {@link #quitSaved} 는 이 객체의 잠금 안에서. */
    private final java.util.ArrayDeque<java.util.function.Consumer<org.domi.furnace.server.world.Region>> deaths = new java.util.ArrayDeque<>();
    /** 죽음 뒷일이 남아 있으면 그 끝을 알리는 것, 없으면 null. */
    private volatile java.util.concurrent.CompletableFuture<Void> deathSettled;
    /** 죽음 뒷일은 한 스레드만 — 저장이 반쯤 비운 인벤토리를 뜨지 않게 끝을 기다린다. */
    private final java.util.concurrent.locks.ReentrantLock settling = new java.util.concurrent.locks.ReentrantLock();
    /** 퇴장 저장이 인벤토리를 떴다 — 그 뒤의 죽음은 아이템을 떨어뜨리지 않는다(저장에 이미 있다). */
    private boolean quitSaved;

    /**
     * 죽음(아무 스레드): 바닐라는 die 안에서 바로 떨구고 비우지만, 여기서는 그 피해를 부른 코드가 손에 쥔 스택을 마저 쓴 뒤(무기 내구도 등) 플레이어
     * region 의 다음 작업으로 한다. 저장·되살리기는 이것이 끝난 상태만 본다({@link #settleDeath}·{@link #afterDeath}).
     */
    private void onDeath(Player p, java.util.function.Consumer<org.domi.furnace.server.world.Region> work) {
        synchronized (deaths) {
            if (quitSaved) return;
            deaths.add(work);
            if (deathSettled == null) deathSettled = new java.util.concurrent.CompletableFuture<>();
        }
        try {
            world.runAt(p.x(), p.z(), this::settleDeath);
        } catch (java.util.concurrent.RejectedExecutionException e) {   // 내린 월드 — 옮겨지거나 나갈 때 되살리기·저장이 마저 한다
            log.debug("내린 월드라 죽음 뒷일을 미룬다: {}", p.name());
        }
    }

    /** 남은 죽음 뒷일을 지금 끝낸다. region 은 플레이어가 선 region(그 스레드에서 부를 때), 모르면 null. */
    private void settleDeath(org.domi.furnace.server.world.Region region) {
        if (deathSettled == null) return;
        java.util.concurrent.CompletableFuture<Void> f = null;
        settling.lock();
        try {
            while (f == null) {
                java.util.function.Consumer<org.domi.furnace.server.world.Region> work;
                synchronized (deaths) {
                    work = deaths.poll();
                    if (work == null) {
                        f = deathSettled;
                        deathSettled = null;
                        if (f == null) return;
                        continue;
                    }
                }
                try {
                    work.accept(region);
                } catch (Throwable t) {
                    log.warn(Lang.t("net.inventory-row-failed", playerName), t);
                }
            }
        } finally {
            settling.unlock();
        }
        f.complete(null);
    }

    /** 이벤트 루프에서: 죽음 뒷일이 남아 있으면 그 뒤에(다시 이벤트 루프에서), 없으면 바로. */
    private void afterDeath(ChannelHandlerContext c, Runnable next) {
        var f = deathSettled;
        if (f == null) next.run();
        else f.whenComplete((v, e) -> onLoop(c, next));
    }

    /**
     * 죽었을 때(플레이어 region 스레드, {@link #settleDeath}): 열린 창을 닫고, 떨어뜨릴 목록(PlayerDeathEvent 가 바꿀 수 있다 — 바닐라 기본은 인벤토리 전부)을 던지고,
     * keepInventory 가 아니면 인벤토리를 비운다. 목록과 keepInventory 는 독립이다(CraftBukkit/Paper 와 같다 — keepInventory 여도 목록에 남은 아이템은 떨어진다).
     * 비울 때 itemsToKeep(Paper getItemsToKeep)와 같은 값의 칸은 남기고, 맞는 칸이 없던 남은 아이템은 Bukkit addItem 처럼 새로 넣는다(Paper processKeep).
     * 던지는 순서·방식은 Inventory.dropAll 과 같고(아무 쪽으로, 던진 이의 소유권 없음) Paper 처럼 PlayerDropItemEvent 는 부르지 않는다.
     */
    private void onPlayerDied(org.domi.furnace.server.world.Region at, boolean keepInventory, java.util.List<ItemStack> drops, java.util.List<ItemStack> originals,
                              java.util.List<ItemStack> itemsToKeep) {
        Player p = player;
        if (p == null) return;
        java.util.List<ItemStack> toDrop = new java.util.ArrayList<>();
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.DEATH);
            // 버리기·창 클릭은 인벤토리 줄(region)에서 죽음을 확인하고 돌므로 죽은 뒤에는 인벤토리를 바꾸지 않는다. 죽는 순간 뜬 목록과 맞춰 그 사이 일어난 일을 바로잡는다.
            java.util.Set<ItemStack> original = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            if (originals != null) original.addAll(originals);
            java.util.Set<ItemStack> present = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (int i = 0; i <= 40; i++) {
                ItemStack cur = inv.get(org.domi.furnace.server.entity.PlayerInventory.windowSlot(i));
                if (!cur.isEmpty()) present.add(cur);
            }
            if (drops != null) {
                // 원래 스택인데 그 사이 인벤토리에서 나갔으면(이미 바닥·상자로 갔다) 다시 던지지 않는다
                for (ItemStack d : drops) if (!original.contains(d) || present.contains(d)) toDrop.add(d);
            }
            if (!keepInventory) {
                // Paper processKeep: 칸마다(주 인벤토리 → 갑옷 → 왼손) 소멸 저주·남길 목록이 빔·빈 칸이면 비우고, 아니면 남길 목록의 같은 값을 하나 지우고 남긴다.
                java.util.List<ItemStack> keep = new java.util.ArrayList<>(itemsToKeep == null ? java.util.List.of() : itemsToKeep);
                for (int i = 0; i <= 40; i++) {
                    int ws = org.domi.furnace.server.entity.PlayerInventory.windowSlot(i);
                    ItemStack cur = inv.get(ws);
                    if (cur.isEmpty()) continue;
                    boolean vanishing = org.domi.furnace.server.item.ItemTools.enchantmentLevel(cur, "minecraft:vanishing_curse") > 0;
                    if (!vanishing && !keep.isEmpty() && keep.remove(cur)) continue;   // 값(종류·개수·컴포넌트)이 같은 첫 항목 — Bukkit ItemStack.equals
                    // 그 사이 버리기로 쪼개져 남은 아이템(죽는 순간 목록에 없던 새 스택)은 비우면 사라지므로 함께 던진다
                    if (!vanishing && !original.contains(cur)) toDrop.add(cur);
                    inv.set(ws, ItemStack.EMPTY);
                }
                for (ItemStack k : keep) addLikeBukkit(k);   // 맞는 칸이 없던 남길 아이템(플러그인이 새로 준 것 등)
            }
        }
        if (!toDrop.isEmpty()) {
            java.util.function.Consumer<org.domi.furnace.server.world.Region> drop = region -> {
                java.util.List<org.domi.furnace.server.entity.ItemEntity> spawned = new java.util.ArrayList<>(toDrop.size());
                for (ItemStack s : toDrop) {
                    var item = region.playerDrop(p, s, true, false, false);
                    if (item != null && region.level().entities().get(item.uuid()) == item) spawned.add(item);   // ItemSpawnEvent 취소분 제외
                }
                region.level().gameEvents().deathDrops(p, spawned);
            };
            if (at != null && at.ownsPlayer(p)) drop.accept(at);
            else world.runAt(p.x(), p.z(), drop);
        }
    }

    /**
     * ServerPlayer.drop(all), 인벤토리 줄(플레이어 region 스레드)에서: 든 칸에서 하나(또는 다) 꺼내 바로 던진다(바닐라처럼 칸 줄이기·
     * PlayerDropItemEvent·던지기가 한 차례 — 취소면 그 자리에서 칸으로 돌아간다). 열린 창에서 그 칸을 찾아, 클라이언트가 이미 비운 값을
     * 아는 것으로 맞춘다(setRemoteSlot).
     */
    private void dropFromSelected(org.domi.furnace.server.world.Region region, Player p, boolean all) {
        dropSelected(region, p, all, ws -> inventoryChangedLater(p, ws));
    }

    /** ServerPlayer.drop(all) 몸통(연결과 무관 — 플러그인 dropItem 도 쓴다). 던진 아이템이 있으면 true(비었거나 죽은 중이거나 취소면 false). */
    public static boolean dropSelected(org.domi.furnace.server.world.Region region, Player p, boolean all, java.util.function.IntConsumer changed) {
        if (p.vitals().isDeadOrDying()) return false;   // 죽은 플레이어의 버리기는 무시(Paper isImmobile) — 사망 드롭을 가져간 무덤 플러그인과 바닥에 둘 다 생기는 복제를 막는다
        var inv = p.inventory();
        int ws = inv.heldWindowSlot();
        ItemStack held = inv.get(ws);
        ItemStack left = held;
        boolean dropped = false;
        if (!held.isEmpty()) {
            int n = all ? held.count() : 1;
            left = held.withCount(held.count() - n);
            // 죽음 확인과 칸 바꾸기를 인벤토리 잠금 안에서 함께 한다: 사망 스냅샷(같은 잠금)이 먼저면 이 확인에서 막히고, 이 바꾸기가 먼저면 스냅샷에 반영된다
            try (var slotsHeld = inv.holdSlots()) {
                if (p.vitals().isDeadOrDying()) return false;
                if (!inv.replace(ws, held, left)) return false;
            }
            changed.accept(ws);
            dropped = region.playerDrop(p, held.withCount(n), false, true) != null;
        }
        if (p.containerMenu() != null) {
            try (var menuHeld = p.menuLock().hold()) {
                var menu = p.containerMenu();
                int idx = menu.findSlot(p.inventoryMenu().inventoryContainer(), inv.selected());
                if (idx >= 0) menu.setRemoteSlot(idx, left);
            }
        }
        return dropped;
    }

    /** 인벤토리 줄의 작업 하나. 다른 region 으로 넘겨 끝을 기다려야 하면 그 Future 를, 아니면 null 을 돌려준다(그동안 줄은 멈춘다). */
    @FunctionalInterface
    private interface LineTask {
        java.util.concurrent.CompletableFuture<?> run(org.domi.furnace.server.world.Region region);
    }

    /**
     * 플레이어 인벤토리 줄(A04): 이 연결의 인벤토리·손·고른 칸을 만지는 패킷 처리(버리기·손 바꾸기·고른 칸·창 클릭·크리에이티브 칸·책 쓰기,
     * 블록 설치·아이템 사용·엔티티 상호작용·사용 끝)와 퇴장 저장을 받은 순서대로 한 번에 하나씩 돌린다. 비우기 차례마다 그때 플레이어가 선 칸의
     * region 스레드에서 돈다 — region 나누기·합치기·텔레포트로 칸 주인이 바뀌어도 같은 플레이어 작업은 겹치지도 앞지르지도 않는다(바닐라는 한
     * 서버 스레드가 패킷을 받은 순서대로). 작업 안에서 손 스택을 읽으므로 "읽어 둔 손"과 다른 쓰기가 섞이는 틈이 없다.
     */
    private final class InventoryLine {
        private final java.util.concurrent.ConcurrentLinkedQueue<LineTask> queue = new java.util.concurrent.ConcurrentLinkedQueue<>();
        private final java.util.concurrent.atomic.AtomicBoolean scheduled = new java.util.concurrent.atomic.AtomicBoolean();
        /** 비우기 차례를 보낼 칸의 기준(가장 최근에 넣은 작업의 플레이어). */
        private volatile Player owner;

        void submit(Player p, LineTask t) {
            owner = p;
            queue.add(t);
            schedule();
        }

        private void schedule() {
            while (!queue.isEmpty() && scheduled.compareAndSet(false, true)) {
                Player p = owner;
                World w = world;
                try {
                    w.runAt(p.x(), p.z(), this::drain);
                    return;
                } catch (java.util.concurrent.RejectedExecutionException e) {   // 내린 월드 — 돌릴 곳이 없다(퇴장 저장은 스스로 대신 뜬다)
                    log.debug("내린 월드라 인벤토리 작업 {}개를 버린다: {}", queue.size(), p.name());
                    queue.clear();
                    scheduled.set(false);
                }
            }
        }

        /** 플레이어가 도착하기를 기다린 횟수(줄을 도는 차례만 만진다). */
        private int transitTries;

        /**
         * 플레이어가 region 을 옮기는 중이거나 아직 첫 region 에 들어가지 않았다: 새 region 이 받은 뒤에 차례를 잇는다(scheduled 는 참으로 둔다). 편입은 보통 바로 뒤에 줄 서 있거나 떠나는
         * region 의 이번 틱 끝에 온다.
         */
        private void awaitArrival() {
            Runnable again = () -> { scheduled.set(false); schedule(); };
            if (transitTries++ == 0) again.run();
            else java.util.concurrent.CompletableFuture.delayedExecutor(LINE_TRANSIT_WAIT_MS, java.util.concurrent.TimeUnit.MILLISECONDS).execute(again);
        }

        /** 한 차례: 지금 region 에서 차례로 돌린다. 다른 region 으로 넘긴 작업이 있으면 그 끝까지 멈췄다가 다음 차례를 보낸다. */
        private void drain(org.domi.furnace.server.world.Region region) {
            Player p = owner;
            if (p != null && region.ownsPlayer(p)) try {
                transitTries = 0;
                p.runOwnerTasks();   // 이 패킷들보다 먼저 미뤄 둔 플러그인 쓰기부터 — 창 클릭이 그 앞을 지나 옛 칸을 옮기지 않게
            } catch (Throwable e) {
                log.warn(Lang.t("net.inventory-row-failed", p.name()), e);
            }
            for (int n = 0; n < LINE_BATCH; n++) {
                if (p != null && p.inTransitFrom(region) && transitTries < (p.hasEntered() ? LINE_TRANSIT_TRIES : LINE_JOIN_TRIES)) {
                    awaitArrival();
                    return;
                }
                LineTask t = queue.poll();
                if (t == null) break;
                java.util.concurrent.CompletableFuture<?> wait = null;
                try {
                    wait = t.run(region);
                } catch (Throwable e) {   // Error 도 잡는다 — 놓치면 scheduled 가 참으로 남아 이 연결의 줄이 영원히 멈춘다
                    log.warn(Lang.t("net.inventory-row-failed", owner == null ? "?" : owner.name()), e);
                }
                if (wait != null && !wait.isDone()) {
                    wait.whenComplete((v, e) -> { scheduled.set(false); schedule(); });
                    return;
                }
            }
            scheduled.set(false);
            schedule();
        }
    }

    /** region 을 옮기는 플레이어를 기다리는 간격과 횟수(2초) — 넘으면 갇힌 것으로 보고 그 자리의 region 에서 돌린다. */
    private static final long LINE_TRANSIT_WAIT_MS = 5L;
    private static final int LINE_TRANSIT_TRIES = 400;
    /** 접속한 플레이어가 첫 region 에 들어가기를 기다리는 횟수(30초 — 스폰 청크를 만드는 동안). */
    private static final int LINE_JOIN_TRIES = 6_000;

    /** 인벤토리 줄 한 차례에 돌리는 작업 수 상한(넘으면 다음 차례로 — region 의 다른 작업을 굶기지 않게). */
    private static final int LINE_BATCH = 256;

    private final InventoryLine inventoryLine = new InventoryLine();

    /** 인벤토리 줄에 넣는다(InventoryLine). 끊긴 뒤 꺼낸 작업은 버린다(바닐라 PacketUtils: 연결이 닫히면 남은 패킷을 처리하지 않는다). */
    private void onLine(Player p, java.util.function.Consumer<org.domi.furnace.server.world.Region> task) {
        inventoryLine.submit(p, region -> {
            if (!p.isDisconnected()) task.accept(region);
            return null;
        });
    }

    /** onLine 과 같되, 작업이 다른 region 으로 넘긴 일의 Future 를 돌려주면 그 끝까지 줄을 멈춘다(블록 창 작업). */
    private void onLineAwait(Player p, java.util.function.Function<org.domi.furnace.server.world.Region, java.util.concurrent.CompletableFuture<?>> task) {
        inventoryLine.submit(p, region -> p.isDisconnected() ? null : task.apply(region));
    }

    /**
     * 블록 (bx, bz) 를 만지는 패킷을 인벤토리 줄에서: 그 칸의 주인이 지금 region 이거나 없으면(플레이어 칸 region 이 "로드 안 된 칸"으로 본다) 바로,
     * 다른 region 이면 그쪽으로 넘기고 끝날 때까지 줄을 멈춘다 — 뒤에 받은 패킷과 퇴장 저장이 앞지르지 않게. 끊긴 뒤 꺼낸 것은 버리고(바닐라),
     * 큐에서 기다리는 사이 죽었거나 자는 플레이어의 것도 버린다(Paper isImmobile — ack 도 없다). 죽을 때 뜬 목록과 인벤토리가 어긋나지 않게 한다.
     */
    private void onBlockLine(Player p, int bx, int bz, java.util.function.Consumer<org.domi.furnace.server.world.Region> task) {
        java.util.function.Consumer<org.domi.furnace.server.world.Region> body = region -> {
            if (!p.isDisconnected() && !immobile(p)) task.accept(region);
        };
        inventoryLine.submit(p, here -> {
            if (p.isDisconnected() || immobile(p)) return null;
            var owner = world.regionizer().ownerOf(bx >> 4, bz >> 4);
            if (owner == null || owner == here) {
                body.accept(here);
                return null;
            }
            return forwardToBlockRegion(bx, bz, body);
        });
    }

    /** Paper Player#isImmobile: 죽었거나 자는 중이면 손으로 하는 패킷을 처리하지 않는다. */
    private static boolean immobile(Player p) { return p.vitals().isDeadOrDying() || p.isSleeping(); }

    /** 블록 (bx, bz) 의 region 으로 넘기고, 그 작업이 끝나면 완료되는 Future 를 돌려준다(내린 월드면 null — 줄을 멈추지 않는다). */
    private java.util.concurrent.CompletableFuture<Void> forwardToBlockRegion(int bx, int bz, java.util.function.Consumer<org.domi.furnace.server.world.Region> task) {
        java.util.concurrent.CompletableFuture<Void> done = new java.util.concurrent.CompletableFuture<>();
        try {
            world.runAt(bx, bz, region -> {
                try {
                    task.accept(region);
                } finally {
                    done.complete(null);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            return null;
        }
        return done;
    }

    /** 플러그인 이벤트 입구(코어가 없는 시험 연결은 NONE). */
    private org.domi.furnace.server.plugin.GameEvents pluginEvents() {
        var c = login.core;
        return c == null ? org.domi.furnace.server.plugin.GameEvents.NONE : c.gameEvents();
    }

    /** 웅크림(0)·달리기(1) 전환: 플러그인이 들으면 소유 스레드에서 물은 뒤 적용, 아니면 지금처럼 바로 적용. */
    /** 마지막으로 받은 웅크림 키 패킷(연결 스레드가 쓰고 인벤토리 줄이 읽는다). */
    /** Player.setShiftKeyDown: 웅크림이 바뀌었을 때(플러그인 이벤트를 거친다). 웅크리면 어깨의 앵무새도 내린다. */
    private void setShiftKeyDown(Player p, boolean shift) {
        shiftKey = shift;
        shiftSeq++;
        toggle(p, 0, shift, () -> p.sneaking(shift));
        if (!shift) return;
        var at = p.currentLevel;
        if (at != null && at.game().bool(org.domi.furnace.server.config.game.GameKeys.PARROTS_STAY))
            world.runAt(p.x(), p.z(), region -> { if (region.hasPlayer(p)) p.removeEntitiesOnShoulder(); });
    }

    private volatile boolean shiftKey;
    private volatile int shiftSeq;

    private void toggle(Player p, int kind, boolean on, Runnable apply) {
        var ge = pluginEvents();
        var type = kind == 0 ? org.domi.furnace.api.event.player.PlayerToggleSneakEvent.class : org.domi.furnace.api.event.player.PlayerToggleSprintEvent.class;
        if (!ge.has(type)) { apply.run(); return; }
        p.runOnOwner(() -> { if (ge.playerToggle(p, kind, on)) apply.run(); });
    }

    /**
     * 바닐라 handlePlayerAction(SWAP_ITEM_WITH_OFFHAND), 플레이어 소유 스레드: 관전자가 아니면 보조 손 ← 주 손, 주 손 ← 보조 손, 쓰던 아이템을 멈춘다.
     * 클라이언트는 예측하지 않으므로 바뀐 칸은 평소 인벤토리 동기화로 간다. 플러그인 PlayerSwapHandItemsEvent 로 취소하거나 결과를 바꿀 수 있다.
     */
    private void swapHands(Player p) {
        if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR || p.vitals().isDeadOrDying()) return;
        int ws = inv.heldWindowSlot();
        ItemStack main = inv.get(ws), off = inv.get(45);
        ItemStack[] now = pluginEvents().playerSwapHands(p, off, main);
        if (now == null) return;
        try (var slotsHeld = inv.holdSlots()) {   // 이벤트 사이에 창 클릭(연결 스레드)이 칸을 바꿨으면 버린다 — 두 칸을 한 번에
            if (p.vitals().isDeadOrDying()) return;
            if (inv.get(ws) != main || inv.get(45) != off) return;
            inv.set(45, now[1]);
            inv.set(ws, now[0]);
        }
        // Paper setItemInHand(OFF_HAND) → setItemSlot → onEquipItem(주 손은 입는 아이템이 없어 아무것도 없다)
        p.onEquipItem(org.domi.furnace.server.entity.EquipmentSlot.OFFHAND, off, now[1]);
        p.stopUsingItem();
    }

    /** 플레이어가 서 있는 칸의 region 에서 아이템을 던진다. */
    private void spawnDrop(ItemStack stack, boolean dropAround, boolean includeThrower) {
        Player p = player;
        if (p == null || stack.isEmpty()) return;
        world.runAt(p.x(), p.z(), region -> region.playerDrop(p, stack, dropAround, includeThrower));
    }

    /**
     * client_command 0(또는 플러그인의 되살리기 요청): 크레딧 화면이면 저장 데이터를 모두 지닌 채, 죽어 있으면 처음 상태로 되살린다. 아니면 아무것도 하지 않는다.
     * Paper handleClientCommand 의 까닭은 END_PORTAL·DEATH, 플러그인이 불렀으면 PLUGIN.
     */
    private void requestRespawn(ChannelHandlerContext ctx, boolean byPlugin) {
        Player p = player;
        if (p == null || respawnPending) return;
        var plugin = byPlugin ? RespawnReason.PLUGIN : null;
        if (p.wonGame) {
            new Respawning(ctx, p, true, RemovalReason.CHANGED_DIMENSION, plugin != null ? plugin : RespawnReason.END_PORTAL, false).start();
        } else if (p.vitals().isDeadOrDying()) {
            new Respawning(ctx, p, false, RemovalReason.KILLED, plugin != null ? plugin : RespawnReason.DEATH, false).start();
        }
    }

    /**
     * 플러그인이 부른 Paper PlayerList.respawn(플레이어, keepAll, removal, reason, at). 전역 스레드에서 부르면 돌아가기 전에 다 끝낸다: 플레이어의 region 과
     * 되살아날 자리의 청크를 먼저 빌리고(부작용 전에) 연결 상태를 넘겨받아 그 자리에서 한다(비동기 스레드면 전역 스레드에 맡기고 기다린다). 참이면 끝났다.
     * 거짓이면 연결 스레드에 넘겼다 — region 틱 안(사망 처리 중 포함)이거나 그 region·연결을 지금 받을 수 없을 때. at 이 있으면 그 자리로 가고 PlayerRespawnEvent 는 없다.
     */
    private boolean respawnForPlugin(ChannelHandlerContext ctx, Player p, boolean keepAll, RemovalReason removal, RespawnReason reason,
                                     World at, org.domi.furnace.api.world.Location spot) {
        if (p.isDisconnected()) return false;
        if (offTick(ctx)) return onGlobal(() -> respawnForPlugin(ctx, p, keepAll, removal, reason, at, spot), () -> false);
        if (org.domi.furnace.server.sched.GlobalThread.isGlobalThread() && !p.inDeathEvent) {
            boolean[] ran = new boolean[1];
            try (var access = org.domi.furnace.server.world.RegionBorrow.open()) {
                boolean mine = p.ownerRegion == null || org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion);
                if (mine && (at != null || org.domi.furnace.server.world.RespawnFinder.readyHere(login.core.world(p.dimension()), p))) {
                    boolean got = runHere(ctx, () -> {
                        if (player != p || respawnPending || p.isDisconnected()) return;
                        ran[0] = true;
                        if (p.ownerRegion != null) p.runOwnerTasks();   // 앞서 미뤄 둔 쓰기부터
                        begin(ctx, p, keepAll, removal, reason, at, spot, true);
                    });
                    if (got) return ran[0];
                }
            }
        }
        onLoop(ctx, () -> {
            if (player == p && !respawnPending && !p.isDisconnected()) begin(ctx, p, keepAll, removal, reason, at, spot, false);
        });
        return false;
    }

    private void begin(ChannelHandlerContext ctx, Player p, boolean keepAll, RemovalReason removal, RespawnReason reason, World at,
                       org.domi.furnace.api.world.Location spot, boolean here) {
        var r = new Respawning(ctx, p, keepAll, removal, reason, here);
        if (at == null) r.start();
        else r.startAt(at, spot);
    }

    /**
     * 되살리기 한 번(Paper PlayerList.respawn): 탈것에서 내리고 효과의 죽음 발동 → 자리 찾기 → PlayerRespawnEvent(아직 떠나온 월드에서, 떠나온 region 의
     * 스레드) → 이벤트가 정한 월드로 옮기며 패킷. here 면 모든 단계를 부른 스레드에서 이어서 한다(그 스레드가 연결과 region 을 빌려 두었다), 아니면 단계마다
     * 연결 스레드·region 스레드를 오간다. 모든 메서드는 따로 적지 않으면 연결 스레드에서.
     */
    private final class Respawning {
        final ChannelHandlerContext ctx;
        final Player p;
        final boolean keepAll, here, wasDead;
        final RemovalReason removal;
        final RespawnReason reason;
        final World from = world;

        Respawning(ChannelHandlerContext ctx, Player p, boolean keepAll, RemovalReason removal, RespawnReason reason, boolean here) {
            this.ctx = ctx;
            this.p = p;
            this.keepAll = keepAll;
            this.removal = removal;
            this.reason = reason;
            this.here = here;
            this.wasDead = p.vitals().isDeadOrDying();
        }

        void start() {
            respawnPending = true;
            p.wonGame = false;
            settled(() -> leaving(this::find));
        }

        /** 죽음 뒷일(떨구기·비우기)이 끝난 뒤에 — 되살아난 자리에 떨어지거나 되살아난 뒤 비워지지 않게. */
        private void settled(Runnable next) {
            if (here) {
                settleDeath(p.ownerRegion);
                next.run();
            } else {
                afterDeath(ctx, next);
            }
        }

        /** 정한 자리로(이벤트 없음). */
        void startAt(World target, org.domi.furnace.api.world.Location l) {
            respawnPending = true;
            p.wonGame = false;
            settled(() -> leaving(() -> target.completeTravel(new org.domi.furnace.server.entity.PortalTravel(target.dimension(), l.blockX(), l.blockZ(), 0, 0,
                    lvl -> new TeleportTransition(lvl, l.x(), l.y(), l.z(), 0, 0, 0, l.yaw(), l.pitch())), here, (lvl, t) -> loop(() -> {
                        if (gone()) return;
                        move(() -> arriveAt(target, t != null ? t : new TeleportTransition(null, l.x(), l.y(), l.z(), 0, 0, 0, l.yaw(), l.pitch())));
                    }))));
        }

        /** 연결 스레드에서 이어서. */
        private void loop(Runnable next) {
            if (here) next.run();
            else onLoop(ctx, next);
        }

        /** 이벤트가 나는 일을 그 월드 (x, z) region 의 스레드에서(듣는 플러그인이 있을 때만 넘긴다 — Paper 는 주 스레드). */
        private void hand(World w, double x, double z, Runnable work) {
            if (!here && anySubscriber(org.domi.furnace.api.event.player.PlayerRespawnEvent.class, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.class,
                    org.domi.furnace.api.event.player.PlayerSetSpawnEvent.class)
                    && handToRegion(ctx, w, x, z, () -> { work.run(); return true; }, t -> {
                        if (t == null) return;
                        respawnPending = false;
                        exceptionCaught(ctx, t);
                    })) return;
            work.run();
        }

        /** 이 일을 그만둬야 하는가(그사이 나갔거나 월드가 바뀌었다). */
        private boolean gone() {
            if (player == p && ctx.channel().isActive() && world == from) return false;
            respawnPending = false;
            return true;
        }

        /** 떠나는 자리에서 하는 일(그 region 의 스레드): 살아 있으면 탈것·침대에서 내리고, 죽거나 버려지는 까닭이면 효과가 발동한다(돌풍·거미줄·슬라임). */
        private void leaving(Runnable next) {
            boolean effects = (removal == RemovalReason.KILLED || removal == RemovalReason.DISCARDED) && p.vitals().hasAnyEffect();
            boolean menuItems = p.inventoryMenu() != null && p.inventoryMenu().holdsLooseItems();
            if (p.ownerRegion == null || wasDead && !effects && !menuItems) {
                next.run();
                return;
            }
            java.util.function.Consumer<org.domi.furnace.server.world.Region> leave = r -> {
                if (!wasDead) p.leaveSeatsForTeleport();
                if (effects) org.domi.furnace.server.effect.MobEffectTriggers.triggerOnDeath(r.level(), p, removal);
                // 바닐라 removePlayerImmediately → Player.remove: 인벤토리 창의 커서·제작 격자는 죽었으면 떠나는 자리에 떨어지고 살았으면 인벤토리로 간다
                if (menuItems) try (var held = p.menuLock().hold()) { p.inventoryMenu().removed(menus); }
            };
            if (here) {
                leave.accept(p.ownerRegion);
                next.run();
                return;
            }
            from.runAt(p.x(), p.z(), r -> {
                try {
                    leave.accept(r);
                } finally {
                    onLoop(ctx, next);
                }
            });
        }

        private void find() {
            if (gone()) return;
            org.domi.furnace.server.world.RespawnFinder.find(from, p, keepAll, here, o -> loop(() -> found(o)));
        }

        private void found(org.domi.furnace.server.world.RespawnFinder.Outcome o) {
            if (gone()) return;
            if (o.transition() != null) {
                var t = o.transition();
                ask(o, o.world(), t.x(), t.y(), t.z(), t.yRot());
                return;
            }
            // 리스폰 블록 없음: 오버월드 월드 스폰에서 흩뿌린 자리(adjustSpawnLocation — 블록을 읽으므로 오버월드 region 에서)
            World over = login.core != null ? login.core.world() : org.domi.furnace.server.world.RespawnFinder.overworld(world);
            org.domi.furnace.server.world.RespawnFinder.worldSpawn(over, over.levelServices().gameRuleInt("spawnRadius"), over.levelServices().worldAdventure(),
                    org.domi.furnace.server.block.CollisionContext.of(p).snapshot(), p.x(), p.z(), here, s -> loop(() -> {
                        // TeleportTransition.missingRespawnBlock·createDefault: 월드 스폰의 각도를 본다
                        if (!gone()) ask(o, over, s.x(), s.y(), s.z(), over.defaultSpawn().yaw());
                    }));
        }

        /** 자리가 정해졌다: PlayerRespawnEvent 를 떠나온 자리에서 부르고(플레이어는 아직 옛 월드·옛 자리로 보인다) 그 결과로 간다. */
        private void ask(org.domi.furnace.server.world.RespawnFinder.Outcome o, World target, double x, double y, double z, float yaw) {
            if (!here && deathSettled != null) {   // 죽음 이벤트 안에서 부른 되살리기 — 시작할 때는 뒷일이 아직 없었다
                afterDeath(ctx, () -> { if (!gone()) ask(o, target, x, y, z, yaw); });
                return;
            }
            if (wasDead && !keepAll && !p.vitals().isDeadOrDying()) {   // 찾는 사이 플러그인이 살렸다
                respawnPending = false;
                return;
            }
            hand(from, p.x(), p.z(), () -> {
                Landing at = respawnEvent(p, new Landing(target, x, y, z, yaw, 0f, o.missing(), o.depleteSoundSeed(), o.transition() == null, o.kind()), reason);
                if (p.isDisconnected() || !ctx.channel().isActive()) {   // 처리기가 끊었다 — 퇴장이 곧 뒤따른다
                    respawnPending = false;
                    return;
                }
                if (!keepAll && at.world() == from) finishRespawn(ctx, at, null, here);
                else loop(() -> move(() -> {
                    if (keepAll) hand(from, p.x(), p.z(), () -> finishWinRespawn(ctx, at, here));
                    else hand(at.world(), at.x(), at.z(), () -> finishRespawn(ctx, at, from.dimension(), here));
                }));
            });
        }

        /** 떠나온 월드의 region 에서 뗀 뒤 next. */
        private void move(Runnable next) {
            if (gone()) return;
            if (here) {
                var r = p.ownerRegion;
                if (r != null) {
                    r.removeForDimensionChange(p);
                    p.ownerRegion = null;
                }
                next.run();
                return;
            }
            java.util.concurrent.CompletableFuture.allOf(from.forEachRegion(r -> r.removeForDimensionChange(p))
                    .toArray(new java.util.concurrent.CompletableFuture[0])).whenComplete((v, e) -> onLoop(ctx, () -> {
                        if (!gone()) next.run();
                    }));
        }

        /** 정한 자리로 되살리는 길의 뒷부분 — 플러그인 다른 월드 텔레포트와 같은 패킷 순서({@link #sendPluginWorldChange}). */
        private void arriveAt(World target, TeleportTransition t) {
            respawnPending = false;
            World arrived = sendPluginWorldChange(ctx, p, target, t.x(), t.y(), t.z(), t.yRot(), t.xRot(),
                    keepAll ? org.domi.furnace.server.net.protocol.play.Respawn.KEEP_ATTRIBUTES : (byte) 0);
            TeleportTransition tr = arrived != target ? spawnTransition(arrived) : t;
            ChunkPos c = ChunkPos.ofBlock(tr.x(), tr.z());
            send(ctx, new SetCenterChunk(c.x(), c.z()));
            p.lastCenter(c);
            if (!keepAll) sendDepleteSound(ctx, depleteSeed(login.core, p), p.vitals().respawnPos());
            sendPluginWorldChangeTail(ctx, p);
            String left = from.dimension();
            adoptAt(arrived, tr.x(), tr.z(), here, r -> r.adoptAfterDimensionChange(p, tr, arrived.dimension(), left));
        }
    }

    /** 되살아날 자리: 월드·위치, 리스폰 블록이 없어졌는가, 정박기 소리 씨앗, 월드 스폰인가, 자리 종류. */
    private record Landing(World world, double x, double y, double z, float yaw, float pitch, boolean missing, Long depleteSeed, boolean worldSpawn, int kind) {}

    /** PlayerRespawnEvent 를 부르고 처리기가 정한 자리를 돌려준다(다른 월드로 바꿀 수도 있다). */
    private Landing respawnEvent(Player p, Landing at, RespawnReason reason) {
        org.domi.furnace.server.ServerCore core = login.core;
        if (core == null || !pluginEvents().listensPlayerRespawn()) return at;
        var first = new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(at.world().dimension(), at.x(), at.y(), at.z(), at.yaw(), at.pitch());
        var l = pluginEvents().playerRespawn(p, first, at.worldSpawn(), at.kind(), reason, at.missing());
        if (l.equals(first)) return at;
        World to = core.world(l.dimension());
        if (to == null || worldGone(core, to)) return at;   // 그사이 내린 월드
        return new Landing(to, l.x(), l.y(), l.z(), l.yaw(), l.pitch(), at.missing(), at.depleteSeed(), at.worldSpawn(), at.kind());
    }

    /** PlayerList.respawn: 리스폰 지점 칸이 정박기면 그 소리의 씨앗(레벨 난수). 그 칸을 지금 읽을 수 없으면(안 올라왔거나 남의 region) 소리 없음. */
    private static Long depleteSeed(org.domi.furnace.server.ServerCore core, Player p) {
        int[] rp = p.vitals().respawnPos();
        World w = rp == null || core == null ? null : core.world(p.vitals().respawnDimension());
        if (w == null) return null;
        int cx = rp[0] >> 4, cz = rp[2] >> 4;
        if (!w.isChunkLoaded(cx, cz) || !org.domi.furnace.server.world.RegionBorrow.claimChunk(w, cx, cz)) return null;
        var level = w.regionizer().ownerOf(cx, cz).level();
        return org.domi.furnace.server.block.B.is(level.getBlockState(new org.domi.furnace.server.block.Pos(rp[0], rp[1], rp[2])), "minecraft:respawn_anchor")
                ? level.random().nextLong() : null;
    }

    private void sendDepleteSound(ChannelHandlerContext ctx, Long seed, int[] pos) {
        if (seed == null || pos == null) return;   // 리스폰 지점 칸이 정박기: 그 칸 좌표에서 deplete 소리(본인에게만)
        send(ctx, new org.domi.furnace.server.net.protocol.play.SoundPacket(
                org.domi.furnace.server.item.ItemContext.id("minecraft:sound_event", "minecraft:block.respawn_anchor.deplete"), null,
                org.domi.furnace.server.net.protocol.play.SoundPacket.source("blocks"), pos[0], pos[1], pos[2], 1.0F, 1.0F, seed));
    }

    /** 편입: here 면 그 칸 region 을 빌려 이 자리에서, 못 빌리거나 here 가 아니면 그 region 의 다음 차례에. */
    private static void adoptAt(World w, double x, double z, boolean here, java.util.function.Consumer<org.domi.furnace.server.world.Region> adopt) {
        ChunkPos c = ChunkPos.ofBlock(x, z);
        if (here) org.domi.furnace.server.world.RegionBorrow.loadChunkForPrimary(w, c.x(), c.z());
        if (here && org.domi.furnace.server.world.RegionBorrow.claimChunk(w, c.x(), c.z())) adopt.accept(w.regionizer().ownerOf(c.x(), c.z()));
        else w.runAt(x, z, adopt);
    }

    private boolean respawnPending;
    /** 첫 접속 스폰 흩뿌리기를 기다리는 최대 시간(바닐라는 기다림 없이 메인 스레드에서 청크를 불러온다). */
    static final long FIRST_SPAWN_TIMEOUT_MS = 5000;
    /** 처음 들어오는 플레이어의 스폰 자리(beginEnterPlay 가 정하고 onEnterPlay 가 한 번 쓴다). 이벤트루프 전용. */
    private org.domi.furnace.server.world.RespawnFinder.Spot firstSpawn;

    /** 바닐라 sendLevelInfo(그 레벨): 보더(오버월드 것) → 시간 → 공유 스폰 → [비] → 청크 대기 → 틱 상태. */
    private void sendLevelInfo(ChannelHandlerContext ctx, World level) {
        org.domi.furnace.server.ServerCore core = login.core;
        send(ctx, core != null ? InitializeBorder.of(core.commandBorder(level)) : InitializeBorder.vanillaDefault());
        if (core != null) {
            send(ctx, level.clock().timePacket(core.rulesOf(level)));
        } else {
            send(ctx, new SetTime(level.gameTime(), level.dayTime(), true));
        }
        SpawnPoint spawn = level.defaultSpawn();
        send(ctx, defaultSpawnPacket(level));
        if (core != null && level.clock().isRaining() && level.dimensionType().hasSkyLight()) {
            // Paper PlayerList.sendLevelInfo: setPlayerWeather(DOWNFALL, false)(날씨를 정했으면 건너뜀) → updateWeather(-비, 비, -천둥, 천둥)
            if (player != null) {
                player.setPlayerWeather(org.domi.furnace.api.entity.PlayerWeather.DOWNFALL, false);
                player.updatePluginWeather(-level.clock().rainLevel(), level.clock().rainLevel(), -level.clock().thunderLevel(), level.clock().thunderLevel());
            } else {   // 플레이어 객체가 아직 없으면 기존 바닐라 패킷
                send(ctx, new GameEvent(GameEvent.START_RAINING, 0f));
                send(ctx, new GameEvent(GameEvent.RAIN_LEVEL_CHANGE, level.clock().rainLevel()));
                send(ctx, new GameEvent(GameEvent.THUNDER_LEVEL_CHANGE, level.clock().thunderLevel()));
            }
        }
        send(ctx, new GameEvent(GameEvent.START_WAITING_FOR_CHUNKS, 0f));
        send(ctx, new org.domi.furnace.server.net.protocol.play.TickingState(world.effectiveTickRate(), world.tickState().frozen()));
        send(ctx, new org.domi.furnace.server.net.protocol.play.TickingStep(world.tickState().globalStepsLeft()));
    }

    /**
     * LoginPlay 의 차원 이름 목록(바닐라 levelKeys — 클라이언트가 차원 인자 제안에 쓴다). 기본 세 차원은 예전 순서 그대로, 추가 월드는 올린 순서로 뒤에.
     * 접속 뒤 올린 월드는 다시 접속해야 제안에 나온다(Paper 와 같다).
     */
    private static java.util.List<String> loginLevelKeys(org.domi.furnace.server.ServerCore core) {
        java.util.List<String> out = new java.util.ArrayList<>(java.util.List.of("minecraft:overworld", "minecraft:the_end", "minecraft:the_nether"));
        var dims = core.dimensions();
        if (dims != null) for (String k : dims.levelKeys()) if (!out.contains(k)) out.add(k);
        return out;
    }

    private int dimensionTypeIndex(World w) {
        return Math.max(0, registries().indexOf("minecraft:dimension_type", w.dimensionType().typeKey()));
    }

    /**
     * 바닐라 ServerPlayer.changeDimension(다른 차원): [리스폰 블록 없음] → respawn(데이터 모두 보존) → 난이도 → 권한 → 위치 →
     * 청크 중심(addDuringTeleport) → 능력 → sendLevelInfo → sendAllPlayerInfo(인벤토리·든 칸) → 효과 → 포털 소리. 그 뒤 목적 region 이
     * 편입하고(다음 틱부터 청크·체력·경험치) 포털 티켓을 건다. 플레이어는 원천 region 에서 이미 떼어졌다.
     */
    private void applyDimensionChange(ChannelHandlerContext ctx, World target, org.domi.furnace.server.entity.TeleportTransition t, int portalCooldown,
                                      Player.ArrivalHandoff handoff) {
        Player p = player;
        if (p == null || p.isDisconnected() || !ctx.channel().isActive()) {
            handoff.detach();   // 편입하지 않는다 — 기다리는 쪽을 놓아준다
            return;
        }
        org.domi.furnace.server.ServerCore core = login.core;
        if (worldGone(core, target)) {
            // 오는 사이 그 추가 월드를 내렸다(다중 월드) — 없는 차원으로 접속할 때처럼 오버월드로, 위치는 월드 스폰
            log.warn(Lang.t("net.target-world-unloaded", p.name(), target.dimension()));
            target = core.world();
            t = spawnTransition(target);
        }
        var vitals = p.vitals();
        String from = world.dimension();
        if ("minecraft:overworld".equals(from) && "minecraft:the_nether".equals(target.dimension())) {
            p.enteredNetherPosition = new double[] {p.x(), p.y(), p.z()};   // 바닐라: 오버월드 → 네더 이동 때 떠나는 위치 기록
        }
        p.changingDimension = true;   // 클라이언트가 새 위치를 확인할 때까지(ACCEPT_TELEPORTATION)
        if (t.missingRespawnBlock()) send(ctx, new GameEvent(GameEvent.NO_RESPAWN_BLOCK_AVAILABLE, 0f));
        var prev = vitals.previousGameMode();
        long hashedSeed = core != null ? core.clientHashedSeed(target) : 0L;
        send(ctx, new org.domi.furnace.server.net.protocol.play.Respawn(dimensionTypeIndex(target), target.dimension(), hashedSeed,
                vitals.gameMode().id(), prev == null ? -1 : prev.id(), target.isDebugLevel(), target.isFlatLevel(),
                vitals.lastDeathDimension(), vitals.lastDeathPos(), portalCooldown, target.seaLevel(),
                org.domi.furnace.server.net.protocol.play.Respawn.KEEP_ALL));
        if (core != null) {
            send(ctx, core.difficultyPacket(target));   // Paper ServerPlayer.changeDimension: 도착 월드 값
            core.sendPlayerPermissionLevel(p);
        } else {
            send(ctx, new ChangeDifficulty(1, false));   // 서버 핸들 없이(시험): 접속 때와 같은 바닐라 기본 easy
        }
        for (Packet removed : p.takeLeftBehind()) send(ctx, removed);   // removePlayerImmediately — 바닐라는 부활 패킷 뒤다
        world = target;
        boolean distances = enterDistances(p);
        if (worldGone(core, target)) {   // 차원을 바꾸는 바로 그 순간 내렸다(내리기는 플레이어를 이미 봤으므로 여기서만 걸린다)
            applyDimensionChange(ctx, core.world(), spawnTransition(core.world()), 0, handoff);
            return;
        }
        if (distances) sendViewDistances(ctx, p);   // 월드마다 거리가 다르다(Paper 는 청크 로더를 새 월드에 붙이며 보낸다). 같으면 바닐라처럼 보내지 않는다
        placeAfterDimensionChange(ctx, p, target, t);
        send(ctx, vitals.abilitiesPacket());
        sendLevelInfo(ctx, target);
        try (var menuHeld = p.menuLock().hold()) { p.inventoryMenu().sendAllDataToRemote(); }
        send(ctx, new SetHeldSlot(inv.selected()));
        for (Packet effectPacket : vitals.effectPackets()) send(ctx, effectPacket);
        if (t.portalSound()) send(ctx, new org.domi.furnace.server.net.protocol.play.LevelEventPacket(1032, 0, 0, 0, 0, false));
        final var arrived = t;
        handoff.sent(target, t.x(), t.z(), r -> r.adoptAfterDimensionChange(p, arrived, from));
    }

    /**
     * 플러그인 다른 월드 텔레포트 도착(목적 region 이 넘긴 연결 스레드 작업): Paper PlayerList.respawn(플레이어, true, CHANGED_DIMENSION, null,
     * 목적지) 순서 — {@link #sendPluginWorldChange} 다음 목적 월드에 넣고(addRespawnedPlayer) sendAllPlayerInfo(인벤토리·엔티티 데이터·든 칸)
     * → 능력 → 효과. 편입은 목적 region 이 하고 그 뒤 차원 발전 과제·PlayerChangedWorldEvent, 끝으로 done(참).
     */
    private void applyPluginWorldChange(ChannelHandlerContext ctx, World target, org.domi.furnace.server.entity.TeleportTransition t,
                                        Player.ArrivalHandoff handoff, java.util.function.Consumer<Boolean> done) {
        Player p = player;
        if (p == null || p.isDisconnected() || !ctx.channel().isActive()) {
            handoff.detach();
            done.accept(false);
            return;
        }
        String from = world.dimension();
        World arrived = sendPluginWorldChange(ctx, p, target, t.x(), t.y(), t.z(), t.yRot(), t.xRot());
        if (arrived != target) t = spawnTransition(arrived);   // 가는 사이 내린 추가 월드 — 오버월드 스폰으로 갔다
        ChunkPos c = ChunkPos.ofBlock(t.x(), t.z());
        send(ctx, new SetCenterChunk(c.x(), c.z()));   // addRespawnedPlayer: 목적 월드 청크 추적의 중심
        p.lastCenter(c);   // 어느 region 에도 없는 동안이라 연결 스레드가 써도 된다 — 편입 뒤 region 이 이 중심으로 청크를 보낸다
        sendPluginWorldChangeTail(ctx, p);
        final var tr = t;
        // CraftBukkit 은 triggerDimensionChangeTriggers 에 목적 월드를 넘긴다 — changed_dimension 이 (목적 → 목적)이고 nether_travel 은 없다.
        handoff.sent(arrived, t.x(), t.z(), r -> {
            r.adoptAfterDimensionChange(p, tr, arrived.dimension(), from);
            done.accept(true);
        });
    }

    /**
     * 조인 이벤트 안 플러그인 다른 월드 텔레포트(Paper: 이벤트 중 PlayerList.respawn(위치) 를 그 자리에서): 같은 패킷을 이벤트 중(접속 탭 앞)에
     * 보내고, 서버 위치·차원을 목적지로 바꾼다. 접속 순서의 뒤(청크 중심·스폰 청크·region 편입)는 바뀐 world·자리(ix·iz)로 이어진다.
     * 차원 발전 과제는 편입 뒤 소유 스레드에서, PlayerChangedWorldEvent 는 Paper 처럼 이벤트 안에서 곧바로.
     */
    private void joinWorldChange(ChannelHandlerContext ctx, Player.WorldTeleport req) {
        Player p = player;
        if (p == null || p.isDisconnected() || !ctx.channel().isActive()) {
            req.done().accept(false);
            return;
        }
        worldChangeInEvent(ctx, p, req);
    }

    /**
     * 퇴장 이벤트 안 플러그인 다른 월드 텔레포트(Paper: PlayerList.respawn(위치) 를 그 자리에서 하고, 이벤트 뒤의 저장이 옮긴 월드·자리를 쓴다). 빌려 둔 원래
     * region 에서 떼어 내고 조인 이벤트 안과 같이 옮긴다 — 어느 region 에도 다시 넣지 않는다(곧 나간다). region 을 못 빌렸으면(종료 중) 거짓.
     */
    private void quitWorldChange(ChannelHandlerContext ctx, Player.WorldTeleport req) {
        Player p = player;
        var region = p.ownerRegion;
        if (region != null) {
            if (!p.isOnOwnerThread()) {
                req.done().accept(false);
                return;
            }
            if (p.itemHold != null) p.stopUsingItem();
            p.leaveSeatsForTeleport();
            region.removeForDimensionChange(p);
            p.ownerRegion = null;
        }
        worldChangeInEvent(ctx, p, req);
    }

    /** 접속·퇴장 이벤트 안에서(어느 region 에도 없는 플레이어) 다른 월드로 옮긴다. */
    private void worldChangeInEvent(ChannelHandlerContext ctx, Player p, Player.WorldTeleport req) {
        String from = world.dimension();
        p.portalProcess(null);
        // 탈것·잠은 없다(접속: RootVehicle 은 편입 뒤에 태운다, 퇴장: 방금 내렸다)
        World arrived = sendPluginWorldChange(ctx, p, req.target(), req.x(), req.y(), req.z(), req.yaw(), req.pitch());
        sendPluginWorldChangeTail(ctx, p);
        p.vitals().resetSentInfo();
        // 잠 목록: 떠난 월드와 온 월드(EntityCallbacks.onTrackingStart/End)
        if (login.core != null) {
            for (World w : login.core.worlds()) w.updateSleepingPlayerList();
        }
        String to = arrived.dimension();
        p.runOnOwner(() -> org.domi.furnace.server.world.Region.triggerDimensionChange(p, to, to));
        p.worldKnown(null, arrived.levelServices().gameEvents());
        p.worldKnown(to, arrived.levelServices().gameEvents());
        if (!from.equals(to)) arrived.levelServices().gameEvents().playerChangedWorld(p, from);
        req.done().accept(true);
    }

    /**
     * Paper PlayerList.respawn(위치) 의 앞부분(편입 전): 리스폰(목적 월드, 속성만 유지) → 청크 반경(월드 시야) → 시뮬레이션 거리 → 위치(텔레포트)
     * → 스폰 지점 → 난이도 → 경험치 → 효과 → 레벨 정보 → 권한. 연결의 world·플레이어 차원·접속자 목록 순서(players 끝)도 바꾼다.
     * 가는 사이 내린 추가 월드면 오버월드 스폰으로 간다. 실제로 간 월드를 돌려준다.
     */
    private World sendPluginWorldChange(ChannelHandlerContext ctx, Player p, World target, double x, double y, double z, float yaw, float pitch) {
        return sendPluginWorldChange(ctx, p, target, x, y, z, yaw, pitch, org.domi.furnace.server.net.protocol.play.Respawn.KEEP_ATTRIBUTES);
    }

    private World sendPluginWorldChange(ChannelHandlerContext ctx, Player p, World target, double x, double y, double z, float yaw, float pitch, byte keep) {
        org.domi.furnace.server.ServerCore core = login.core;
        if (worldGone(core, target)) {
            log.warn(Lang.t("net.target-world-unloaded", p.name(), target.dimension()));
            target = core.world();
            var sp = spawnTransition(target);
            x = sp.x(); y = sp.y(); z = sp.z(); yaw = sp.yRot(); pitch = sp.xRot();
        }
        for (Packet removed : p.takeLeftBehind()) send(ctx, removed);   // PlayerList.respawn: removePlayerImmediately 가 부활 패킷보다 먼저
        var vitals = p.vitals();
        var prev = vitals.previousGameMode();
        long hashedSeed = core != null ? core.clientHashedSeed(target) : 0L;
        send(ctx, new org.domi.furnace.server.net.protocol.play.Respawn(dimensionTypeIndex(target), target.dimension(), hashedSeed,
                vitals.gameMode().id(), prev == null ? -1 : prev.id(), target.isDebugLevel(), target.isFlatLevel(),
                vitals.lastDeathDimension(), vitals.lastDeathPos(), p.portalCooldown, target.seaLevel(), keep));
        world = target;
        enterDistances(p);   // 목적 월드 시야로 스트리밍 — 어느 region 에도 없는 동안
        sendViewDistances(ctx, p);   // Spigot 월드 시야
        target.playerRespawned(p);   // PlayerList.respawn: players 에서 빼고 끝에 다시
        p.clearMoves();
        ix = x; iy = y; iz = z; iyaw = yaw; ipitch = pitch; ig = false;
        correctionTpId = ++teleportId;
        send(ctx, new SyncPlayerPosition(x, y, z, yaw, pitch, correctionTpId));
        p.pushTeleport(x, y, z);
        publishInput(p);
        placeServerPosition(p);   // PlayerList.respawn: forceSetPositionRotation — 끝났을 때 location() 이 목적지
        SpawnPoint spawn = target.defaultSpawn();
        send(ctx, defaultSpawnPacket(target));
        if (core != null) {
            send(ctx, core.difficultyPacket(target));   // Paper PlayerList.respawn: 되살아난 월드 값
        } else {
            send(ctx, new ChangeDifficulty(1, false));
        }
        send(ctx, vitals.experiencePacket());
        for (Packet effectPacket : vitals.effectPackets()) send(ctx, effectPacket);
        sendLevelInfo(ctx, target);
        if (core != null) core.sendPlayerPermissionLevel(p);
        return target;
    }

    /**
     * Paper PlayerList.respawn(위치) 의 뒷부분(addRespawnedPlayer 뒤): sendAllPlayerInfo(인벤토리 전체 → 본인 엔티티 데이터 다시 → 든 칸) →
     * 능력 → 효과. 리스폰이 속성만 유지해 클라이언트는 엔티티 데이터를 기본값으로 새로 만들었다 — 다음 동기화에서 다시 보낸다.
     */
    private void sendPluginWorldChangeTail(ChannelHandlerContext ctx, Player p) {
        var vitals = p.vitals();
        try (var menuHeld = p.menuLock().hold()) { p.inventoryMenu().sendAllDataToRemote(); }
        p.resendOwnEntityData();
        send(ctx, new SetHeldSlot(inv.selected()));
        send(ctx, vitals.abilitiesPacket());
        for (Packet effectPacket : vitals.effectPackets()) send(ctx, effectPacket);
    }

    /**
     * Paper CraftPlayer.refreshPlayer(setPlayerProfile 뒤, 본인 탭 Remove·Update 다음): 같은 차원 Respawn(데이터 모두 보존) → 능력 →
     * internalTeleport(이벤트 없이 지금 위치·회전, 승인 번호만 — 연결이 아는 서버 확정 위치) → 권한 엔티티 이벤트만(명령 트리는 다시 보내지 않는다 — sendPlayerPermissionLevel(…, false)) →
     * sendLevelInfo → sendAllPlayerInfo(인벤토리 전체, 최대 체력을 바꿔 끼운 속성 + 체력, 엔티티 데이터 전부, 든 칸, reducedDebugInfo 22/23,
     * 즉시 리스폰 게임 이벤트) → 경험치 → 효과(blend 끔). 청크 재전송·추적 초기화·리스폰 이벤트·체력 초기화는 없다.
     */
    private void refreshAfterProfileChange(ChannelHandlerContext ctx, Player.ProfileRefresh v) {
        Player p = player;
        if (p == null || p.isDisconnected() || !ctx.channel().isActive()) return;
        org.domi.furnace.server.ServerCore core = login.core;
        var vitals = p.vitals();
        var prev = vitals.previousGameMode();
        long hashedSeed = core != null ? core.clientHashedSeed(world) : 0L;
        send(ctx, new org.domi.furnace.server.net.protocol.play.Respawn(dimensionTypeIndex(world), world.dimension(), hashedSeed,
                vitals.gameMode().id(), prev == null ? -1 : prev.id(), world.isDebugLevel(), world.isFlatLevel(),
                vitals.lastDeathDimension(), vitals.lastDeathPos(), v.portalCooldown(), world.seaLevel(),
                org.domi.furnace.server.net.protocol.play.Respawn.KEEP_ALL));
        send(ctx, vitals.abilitiesPacket());
        // internalTeleport(getLocation): 검증을 거친 region 위치·회전. ix 는 보통 region 검증 전의 클라이언트 위치라 쓰지 않는다 — 서버 텔레포트
        // (스폰 게이트·보정·플러그인 텔레포트)가 확인을 기다리는 동안만 ix 가 서버가 정한 목적지다(막 보낸 텔레포트를 되돌리지 않게).
        // 확인은 왔지만 region 이 그 텔레포트를 아직 반영하지 않았으면(뜬 위치가 텔레포트 전) 대기열에 남은 그 목적지를 쓴다. 지금 대기열이 비었으면
        // 위치를 뜬 순간의 대기열 것(v.teleport) — 그 사이 region 이 텔레포트를 꺼내 반영했어도 v 의 위치는 텔레포트 전이다.
        Player.MoveSample tp = p.pendingTeleport();
        if (tp == null) tp = v.teleport();
        if (correctionTpId != -1 || pendingTeleportId != -1) {
            teleportPlayer(ctx, ix, iy, iz);
        } else if (tp != null) {
            teleportPlayer(ctx, tp.x(), tp.y(), tp.z());
        } else {
            iyaw = v.yaw();
            ipitch = v.pitch();
            teleportPlayer(ctx, v.x(), v.y(), v.z());
        }
        if (core != null) send(ctx, org.domi.furnace.server.net.protocol.play.EntityEvent.permissionLevel(p.entityId(), core.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(p))));
        sendLevelInfo(ctx, world);
        try (var menuHeld = p.menuLock().hold()) { p.inventoryMenu().sendAllDataToRemote(); }
        send(ctx, v.attributes());   // CraftPlayer.updateScaledHealth: 속성 → 체력
        send(ctx, vitals.currentHealthPacket());
        send(ctx, v.entityData());   // refreshEntityData
        send(ctx, new SetHeldSlot(inv.selected()));
        var rules = core != null ? core.rulesOf(world) : null;
        send(ctx, new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) (rules != null && rules.getBoolean("reducedDebugInfo") ? 22 : 23)));
        send(ctx, new GameEvent(GameEvent.IMMEDIATE_RESPAWN, rules != null && rules.getBoolean("doImmediateRespawn") ? 1.0F : 0.0F));
        send(ctx, vitals.experiencePacket());
        for (Packet effectPacket : vitals.effectPackets()) send(ctx, effectPacket);
    }

    /** 내린 추가 월드인가(목록에서 떼었거나 닫혔다). */
    private static boolean worldGone(org.domi.furnace.server.ServerCore core, World w) {
        return core != null && w.isExtraWorld() && (w.isUnloaded() || core.world(w.dimension()) != w);
    }

    /** 그 월드 스폰 칸 가운데로 가는 이동(도착 뒤 처리 없음). */
    private static org.domi.furnace.server.entity.TeleportTransition spawnTransition(World w) {
        var sp = w.defaultSpawn();
        return new org.domi.furnace.server.entity.TeleportTransition(null, sp.x() + 0.5, sp.y(), sp.z() + 0.5, 0, 0, 0, sp.yaw(), 0f);
    }

    /** connection.teleport + addDuringTeleport 의 청크 중심: 이동 대기열을 비우고 위치를 보낸 뒤 새 청크 중심을 알린다. */
    private void placeAfterDimensionChange(ChannelHandlerContext ctx, Player p, World target, TeleportTransition t) {
        p.clearMoves();
        // 시선의 상대 축은 마지막으로 받은 시선에 더한다. 속도는 클라이언트가 제 것으로 셈한다
        var at = t.absoluteFrom(new org.domi.furnace.server.entity.PositionMoveRotation(ix, iy, iz, 0.0, 0.0, 0.0, iyaw, ipitch));
        double x = at.x(), z = at.z();
        ix = x; iy = at.y(); iz = z; iyaw = at.yRot(); ipitch = at.xRot(); ig = false;
        correctionTpId = ++teleportId;
        send(ctx, new SyncPlayerPosition(t.x(), t.y(), t.z(), t.vx(), t.vy(), t.vz(), t.yRot(), t.xRot(), t.relatives(), correctionTpId));
        p.pushTeleport(x, iy, z);
        publishInput(p);
        ChunkPos c = ChunkPos.ofBlock(x, z);
        send(ctx, new SetCenterChunk(c.x(), c.z()));
        p.lastCenter(c);   // 어느 region 에도 없는 동안이라 연결 스레드가 써도 된다 — 편입 뒤 region 이 이 중심으로 청크를 보낸다
    }

    /** 바닐라 PlayerList.respawn 이 보내는 순서대로 — 능력, (스폰 블록 없음), Respawn, 위치, 스폰 지점, 난이도, 경험치, 레벨 정보, 권한, 인벤토리. */
    private void finishRespawn(ChannelHandlerContext ctx, Landing at, String changedFrom, boolean here) {
        respawnPending = false;
        Player p = player;
        if (p == null || !ctx.channel().isActive()) return;
        org.domi.furnace.server.ServerCore core = login.core;
        if (changedFrom != null) {   // 다른 차원에서 왔다(어느 region 에도 없다)
            if (worldGone(core, at.world())) {
                var sp = spawnTransition(core.world());
                at = new Landing(core.world(), sp.x(), sp.y(), sp.z(), sp.yRot(), sp.xRot(), at.missing(), null, true, at.kind());
            }
            world = at.world();
        }
        enterDistances(p);
        final double x = at.x(), y = at.y(), z = at.z();
        final float yaw = at.yaw(), pitch = at.pitch();
        boolean missingRespawnBlock = at.missing();
        for (Packet removed : p.takeLeftBehind()) send(ctx, removed);   // PlayerList.respawn: removePlayerImmediately 가 맨 먼저
        var vitals = p.vitals();
        // Paper ServerPlayer.reset: 효과는 removeAllEffects(DEATH) 로 지운다(효과마다 EntityPotionEffectEvent — 취소된 효과는 리스폰 뒤에도 남는다)
        vitals.removeAllEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.DEATH);
        vitals.respawn();
        p.sprinting(false);   // 새 ServerPlayer: 달리기·웅크리기는 이어지지 않는다
        p.sneaking(false);
        vitals.setSpawnOrigin(x, y, z, world.dimension());   // 부활은 새 ServerPlayer — 새 origin
        world.playerRespawned(p);   // PlayerList.respawn: 옛 플레이어를 빼고 새 플레이어를 차원 목록 끝에(같은 차원이어도 순서가 바뀐다)
        p.markEntityDataResend();   // 새 ServerPlayer: 클라가 기본값 엔티티를 만든다
        p.resetArrowsOnRespawn();
        // PlayerList.respawn: 리스폰 블록이 없었으면 새 플레이어는 리스폰 지점을 이어받지 않는다
        if (missingRespawnBlock) vitals.setRespawnPosition(null, null, 0.0F, false, false, org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause.PLAYER_RESPAWN);
        p.bumpSpawnGeneration();
        send(ctx, vitals.abilitiesPacket());
        if (missingRespawnBlock) send(ctx, new GameEvent(GameEvent.NO_RESPAWN_BLOCK_AVAILABLE, 0f));
        var prev = vitals.previousGameMode();
        long hashedSeed = core != null ? core.clientHashedSeed(world) : 0L;
        send(ctx, new org.domi.furnace.server.net.protocol.play.Respawn(dimensionTypeIndex(world), world.dimension(), hashedSeed,
                vitals.gameMode().id(), prev == null ? -1 : prev.id(), world.isDebugLevel(), world.isFlatLevel(),
                vitals.lastDeathDimension(), vitals.lastDeathPos(), 0, world.seaLevel(), (byte) 0));
        p.resendAllChunks();
        sendViewDistances(ctx, p);
        // 서버가 정한 위치로 텔레포트 — 확인 전까지 클라 이동은 받지 않는다.
        p.clearMoves();
        ix = x; iy = y; iz = z; iyaw = yaw; ipitch = pitch; ig = false;
        correctionTpId = ++teleportId;
        send(ctx, new SyncPlayerPosition(x, y, z, yaw, pitch, correctionTpId));
        p.pushTeleport(x, y, z);
        publishInput(p);
        SpawnPoint spawn = world.defaultSpawn();   // 되살아난 월드의 스폰(네더·엔드는 갈라지지 않았으면 오버월드 것)
        send(ctx, defaultSpawnPacket(world));
        if (core != null) {
            send(ctx, core.difficultyPacket(world));   // Paper PlayerList.respawn: 되살아난 월드 값
        }
        send(ctx, vitals.experiencePacket());
        for (var pk : vitals.effectPackets()) send(ctx, pk);   // PlayerList.sendActivePlayerEffects(남은 효과는 Paper 에서 취소된 것뿐)
        // sendLevelInfo
        send(ctx, core != null ? InitializeBorder.of(core.commandBorder(world)) : InitializeBorder.vanillaDefault());
        if (core != null) {
            send(ctx, world.clock().timePacket(core.rulesOf(world)));
        } else {
            send(ctx, new SetTime(world.gameTime(), world.dayTime(), true));
        }
        send(ctx, defaultSpawnPacket(world));
        if (core != null && world.clock().isRaining() && world.dimensionType().hasSkyLight()) {
            // Paper PlayerList.sendLevelInfo: setPlayerWeather(DOWNFALL, false)(날씨를 정했으면 건너뜀) → updateWeather(-비, 비, -천둥, 천둥)
            if (player != null) {
                player.setPlayerWeather(org.domi.furnace.api.entity.PlayerWeather.DOWNFALL, false);
                player.updatePluginWeather(-world.clock().rainLevel(), world.clock().rainLevel(), -world.clock().thunderLevel(), world.clock().thunderLevel());
            } else {   // 플레이어 객체가 아직 없으면 기존 바닐라 패킷
                send(ctx, new GameEvent(GameEvent.START_RAINING, 0f));
                send(ctx, new GameEvent(GameEvent.RAIN_LEVEL_CHANGE, world.clock().rainLevel()));
                send(ctx, new GameEvent(GameEvent.THUNDER_LEVEL_CHANGE, world.clock().thunderLevel()));
            }
        }
        send(ctx, new GameEvent(GameEvent.START_WAITING_FOR_CHUNKS, 0f));
        if (core != null) core.sendPlayerPermissionLevel(p);
        try (var menuHeld = p.menuLock().hold()) { p.inventoryMenu().sendAllDataToRemote(); }
        send(ctx, new SetHeldSlot(inv.selected()));
        sendDepleteSound(ctx, at.depleteSeed(), p.vitals().respawnPos());
        if (here) placeServerPosition(p);   // 부른 쪽이 돌아가자마자 보는 위치
        if (core != null && core.difficultyOf(core.world()).hardcore()) {   // handleClientCommand: 하드코어에서 죽으면 관전자로
            vitals.setGameMode(org.domi.furnace.server.world.GameMode.SPECTATOR, org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause.HARDCORE_DEATH, null);
            core.setGameRule(world, "spectatorsGenerateChunks", 0);
        }
        final String dim = world.dimension();
        var events = world.levelServices().gameEvents();
        if (changedFrom != null) {   // 이제 이 차원 region 에 넣는다
            var t = new TeleportTransition(null, x, y, z, 0, 0, 0, yaw, pitch);
            // PlayerChangedWorldEvent 다음에 PlayerPostRespawnEvent(Paper PlayerList.respawn 맨 끝). 발전 과제는 CraftBukkit 처럼 (목적 → 목적)
            adoptAt(world, x, z, here, r -> {
                r.adoptAfterDimensionChange(p, t, dim, changedFrom);
                events.playerPostRespawn(p, dim, x, y, z, yaw, pitch);
            });
        } else {
            p.runOnOwner(() -> {
                p.worldKnown(null, events);   // 20틱이 지나기 전에 되살아났으면 아직 들어 있다
                p.worldKnown(dim, events);
                org.domi.furnace.server.world.Region.triggerDimensionChange(p, dim, dim);
                events.playerPostRespawn(p, dim, x, y, z, yaw, pitch);
            });
        }
    }

    /** Paper PlayerList.respawn: 그 월드에서 이 플레이어의 시야와 시뮬레이션 거리({@link #enterDistances} 가 잡은 값). */
    /** 월드의 기본 스폰 패킷. 자기 스폰이 없는 네더·엔드는 오버월드 스폰을 오버월드 이름으로 보낸다(RespawnData 의 GlobalPos). */
    public static SetDefaultSpawnPosition defaultSpawnPacket(World w) {
        SpawnPoint s = w.defaultSpawn();
        String dimension = w.isExtraWorld() || w.hasOwnSpawn() ? w.dimension() : "minecraft:overworld";
        return new SetDefaultSpawnPosition(dimension, s.x(), s.y(), s.z(), s.yaw(), 0.0F);
    }

    private void sendViewDistances(ChannelHandlerContext ctx, Player p) {
        synchronized (p.distanceLock) {   // 다른 스레드의 거리 변경(applyPlayerDistances)과 차례가 바뀌어 옛 값이 나중에 가지 않게
            send(ctx, new org.domi.furnace.server.net.protocol.play.SetChunkCacheRadius(p.sendCap()));
            send(ctx, new org.domi.furnace.server.net.protocol.play.SetSimulationDistance(p.sentTickDistance()));
        }
    }

    /**
     * 크레딧 뒤 리스폰(PlayerList.respawn(keepAll = true)): 저장 데이터를 모두 유지한 채 리스폰 차원으로. [리스폰 블록 없음] → respawn(속성
     * 보존 1) → 위치 → 공유 스폰 → 난이도 → 경험치 → sendLevelInfo → 권한 → 인벤토리 → 효과 → 체력. 그 뒤 목적 region 이 편입한다.
     */
    private void finishWinRespawn(ChannelHandlerContext ctx, Landing at, boolean here) {
        respawnPending = false;
        Player p = player;
        if (p == null || p.isDisconnected() || !ctx.channel().isActive()) return;
        org.domi.furnace.server.ServerCore core = login.core;
        var vitals = p.vitals();
        String from = world.dimension();
        World target = worldGone(core, at.world()) ? core.world() : at.world();
        var t = target != at.world() ? spawnTransition(target) : new TeleportTransition(null, at.x(), at.y(), at.z(), 0, 0, 0, at.yaw(), at.pitch());
        for (Packet removed : p.takeLeftBehind()) send(ctx, removed);
        p.bumpSpawnGeneration();   // 바닐라: 새 ServerPlayer — 관찰자가 지웠다 다시 스폰한다
        p.runOnOwner(p::restoreAfterWinning);
        p.markEntityDataResend();
        p.sprinting(false);
        p.sneaking(false);
        if (at.missing()) {
            send(ctx, new GameEvent(GameEvent.NO_RESPAWN_BLOCK_AVAILABLE, 0f));
            vitals.setRespawnPosition(null, null, 0.0F, false, false, org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause.PLAYER_RESPAWN);   // 리스폰 지점을 이어받지 않는다
        }
        var prev = vitals.previousGameMode();
        long hashedSeed = core != null ? core.clientHashedSeed(target) : 0L;
        send(ctx, new org.domi.furnace.server.net.protocol.play.Respawn(dimensionTypeIndex(target), target.dimension(), hashedSeed,
                vitals.gameMode().id(), prev == null ? -1 : prev.id(), target.isDebugLevel(), target.isFlatLevel(),
                vitals.lastDeathDimension(), vitals.lastDeathPos(), 0, target.seaLevel(),
                org.domi.furnace.server.net.protocol.play.Respawn.KEEP_ATTRIBUTES));
        world = target;
        enterDistances(p);
        sendViewDistances(ctx, p);
        target.playerRespawned(p);   // PlayerList.respawn: 차원 목록 끝에(같은 차원이어도)
        placeAfterDimensionChange(ctx, p, target, t);
        SpawnPoint spawn = target.defaultSpawn();
        send(ctx, defaultSpawnPacket(target));
        if (core != null) send(ctx, core.difficultyPacket(target));
        send(ctx, vitals.experiencePacket());
        sendLevelInfo(ctx, target);
        if (core != null) core.sendPlayerPermissionLevel(p);
        try (var menuHeld = p.menuLock().hold()) { p.inventoryMenu().sendAllDataToRemote(); }
        send(ctx, new SetHeldSlot(inv.selected()));
        for (Packet effectPacket : vitals.effectPackets()) send(ctx, effectPacket);
        if (here) placeServerPosition(p);
        adoptAt(target, t.x(), t.z(), here, r -> {
            r.adoptAfterDimensionChange(p, t, target.dimension(), from);
            // Paper PlayerList.respawn(keepAll): 위치를 정하지 않은 길이라 PlayerChangedWorldEvent 다음에 PlayerPostRespawnEvent 도 부른다
            target.levelServices().gameEvents().playerPostRespawn(p, target.dimension(), t.x(), t.y(), t.z(), t.yRot(), t.xRot());
        });
    }

    /** 서버가 정한 위치로 플레이어를 옮긴다(IO 스레드): 이동 대기열을 비우고, 클라이언트가 확인하기 전까지 옛 위치 패킷은 버린다. */
    /**
     * ServerGamePacketListenerImpl.teleport(…, RelativeMovement.ALL): 수락 위치는 절대 (x,y,z), 패킷에는 차이(dx,dy,dz)와 회전 0 을
     * 상대 깃발 다섯 개와 함께 보낸다.
     */
    private void teleportPlayerRelative(ChannelHandlerContext ctx, double x, double y, double z, double dx, double dy, double dz) {
        Player p = this.player;
        if (p == null || p.isDisconnected()) return;
        p.clearMoves();
        ix = x;
        iy = y;
        iz = z;
        ig = false;
        correctionTpId = ++teleportId;
        send(ctx, new SyncPlayerPosition(dx, dy, dz, 0.0F, 0.0F, SyncPlayerPosition.RELATIVE_ALL, correctionTpId));
        p.pushTeleport(x, y, z);
        publishInput(p);
    }

    /**
     * ServerGamePacketListenerImpl.internalTeleport(…, Set&lt;RelativeMovement&gt;): 수락 위치(t[0..4])는 절대, 패킷에는 요청한 값(t[5..9])과
     * 상대 축 비트(t[10]), 속도(t[11..13], 없으면 0)를 그대로 보낸다.
     */
    private void teleportPlayerFlagged(ChannelHandlerContext ctx, double[] t) {
        Player p = this.player;
        if (p == null || p.isDisconnected()) return;
        p.clearMoves();
        ix = t[0];
        iy = t[1];
        iz = t[2];
        iyaw = (float) t[3];
        ipitch = (float) t[4];
        ig = false;
        correctionTpId = ++teleportId;
        send(ctx, new SyncPlayerPosition(t[5], t[6], t[7], t.length > 11 ? t[11] : 0.0, t.length > 11 ? t[12] : 0.0, t.length > 11 ? t[13] : 0.0,
                (float) t[8], (float) t[9], (int) t[10], correctionTpId));
        p.pushTeleport(ix, iy, iz);
        publishInput(p);
    }

    /** 지금 자리로 보정한다. region 이 아직 처리하지 않은 텔레포트가 있으면 그 자리가 지금 자리다. */
    private void resyncPosition(ChannelHandlerContext ctx) {
        Player p = this.player;
        if (p == null || p.isDisconnected()) return;
        var queued = p.unappliedTeleport();
        if (queued != null) teleportPlayer(ctx, queued.x(), queued.y(), queued.z());
        else teleportPlayer(ctx, p.x(), p.y(), p.z());
    }

    private void teleportPlayer(ChannelHandlerContext ctx, double x, double y, double z) {
        Player p = this.player;
        if (p == null || p.isDisconnected()) return;
        p.clearMoves();
        ix = x;
        iy = y;
        iz = z;
        ig = false;
        correctionTpId = ++teleportId;
        send(ctx, new SyncPlayerPosition(x, y, z, iyaw, ipitch, correctionTpId));
        p.pushTeleport(x, y, z);
        publishInput(p);
    }

    /**
     * 탄 동안의 이동 패킷(바닐라 handleMovePlayer 의 isPassenger 가지): 위치는 버리고 회전만 받는다. 수락 위치는 서버가 정한
     * 지금 위치(탈것이 옮긴 것)로 맞춰 둔다 — 도달 거리 검사와 내린 뒤 이동 검증의 기준점.
     */
    /**
     * 자는 동안의 이동 패킷(바닐라 handleMovePlayer 의 isSleeping 가지): 받아들이지 않는다. 서버 위치(침대 위)와 제곱 거리가 1 을 넘으면
     * 서버 위치로 되돌리는 텔레포트(패킷의 회전). 수락 위치는 서버 위치로 맞춘다.
     */
    private void acceptSleeping(ChannelHandlerContext ctx, Player p, double x, double y, double z, float yaw, float pitch) {
        double sx = p.x(), sy = p.y(), sz = p.z();
        ix = sx;
        iy = sy;
        iz = sz;
        double dx = x - sx, dy = y - sy, dz = z - sz;
        if (dx * dx + dy * dy + dz * dz > 1.0) {
            iyaw = yaw;
            ipitch = pitch;
            teleportPlayer(ctx, sx, sy, sz);
        }
    }

    /** 바닐라 handleMovePlayer: 텔레포트 확인을 기다리는 동안의 이동 패킷은 위치는 버리고 회전만 받는다(absSnapRotationTo). */
    private void acceptRotationWhileAwaiting(Player p, float yaw, float pitch) {
        iyaw = org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(yaw);
        ipitch = Math.clamp(org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(pitch), -90.0F, 90.0F);
        float y = iyaw, x = ipitch;
        p.runOnOwner(() -> p.applyRotation(y, x, p.onGround()));
    }

    private void acceptRiding(Player p, float yaw, float pitch, boolean g) {
        ix = p.x();
        iy = p.y();
        iz = p.z();
        iyaw = yaw;
        ipitch = pitch;
        ig = g;
        publishInput(p);
    }

    /**
     * player_command 의 탈것 쪽(바닐라 handlePlayerCommand): 3 START_RIDING_JUMP(조종 중인 말이 점프할 수 있고 세기 > 0),
     * 4 STOP_RIDING_JUMP, 5 OPEN_INVENTORY(탄 것이 HasCustomInventoryScreen 이면 그 창 — 말·상자 배).
     */
    private static void handleRidingCommand(Player p, int action, int data) {
        var v = p.vehicle();
        if (action == 5) {
            if (v instanceof org.domi.furnace.server.entity.AbstractHorse h) h.openCustomInventoryScreen(p);
            else if (v instanceof org.domi.furnace.server.entity.ChestBoat b) b.openCustomInventoryScreen(p);
            return;
        }
        if (!(v instanceof org.domi.furnace.server.entity.AbstractHorse h) || v.getControllingPassenger() != p) return;
        if (action == 3) {
            if (h.canJump() && data > 0) h.handleStartJump(data);
        } else {
            h.handleStopJump();
        }
    }

    /** 마지막으로 수락한 위치·회전·onGround의 합을 발행한다(region 스레드가 다음 틱에 drain). */
    private void publishInput(Player p) {
        p.publishPosition(ix, iy, iz, iyaw, ipitch, ig);
    }

    /**
     * 수락한 이동 패킷 하나를 넘긴다. region 이 검증 중이면(validatesMoves) 위치 발행 없이 검증 대기열에만 넣고(받아들이면 region 이 위치를 정한다),
     * 아니면(region 이 아직 이 플레이어를 돌리지 않음) 이전처럼 바로 발행한다.
     */
    private void acceptMove(Player p, boolean hasPos, boolean hasRot, boolean horizontalCollision) {
        if (p.validatesMoves) {
            p.pushCheckedMove(new org.domi.furnace.server.entity.PlayerMoveValidator.Check(hasPos, hasRot, ix, iy, iz, iyaw, ipitch, horizontalCollision), ig);
        } else {
            publishInput(p);
            p.pushMove(ix, iy, iz, ig);
        }
    }

    /** containsInvalidValues: 좌표 NaN 이거나 각도가 유한하지 않으면 바닐라는 연결을 끊는다(multiplayer.disconnect.invalid_player_movement). */
    private boolean invalidMovement(ChannelHandlerContext ctx, double x, double y, double z, float yaw, float pitch) {
        if (Double.isNaN(x) || Double.isNaN(y) || Double.isNaN(z) || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            kickWithCause(ctx, Text.translatable("multiplayer.disconnect.invalid_player_movement"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.INVALID_PLAYER_MOVEMENT);
            return true;
        }
        return false;
    }

    /**
     * 이동 수용 검사. 통과하면 수락 위치로 기록하고 true. 비유한·월드 경계 밖·패킷당 {@link #MAX_STEP} 초과 이동이면
     * 마지막 수락 위치로 되돌리는 보정 텔레포트를 보내고 false(서버 권위). 보정 확인 전엔 위치 패킷을 조용히 버린다.
     */
    private boolean acceptPosition(ChannelHandlerContext ctx, double x, double y, double z) {
        if (correctionTpId != -1) return false;   // 보정 응답 대기 중 — 클라가 옛 위치로 보낸 패킷은 무시
        boolean ok = Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Math.abs(x) <= MAX_COORD && Math.abs(y) <= MAX_COORD && Math.abs(z) <= MAX_COORD;
        if (ok) {
            double dx = x - ix, dy = y - iy, dz = z - iz;
            double d2 = dx * dx + dy * dy + dz * dz;
            ok = d2 <= MAX_STEP * MAX_STEP && moveBucket.tryAcquire(Math.sqrt(d2));
        }
        // furnace.yml misc.prevent-moving-into-unloaded-chunks: 아직 안 올라온 청크로 가는 이동은 되돌린다(기본 끔)
        Player who = player;
        var at = who == null ? null : who.currentLevel;
        if (ok && at != null && at.game().bool(org.domi.furnace.server.config.game.GameKeys.NO_UNLOADED_MOVE))
            ok = world.isChunkLoaded((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        if (!ok) {
            correctionTpId = ++teleportId;
            // 회전도 IO 전용 iyaw/ipitch로 — Player.yaw()/pitch()는 region이 아직 drain 안 한 옛 값(비volatile, 다른 스레드 소유)이다.
            send(ctx, new SyncPlayerPosition(ix, iy, iz, iyaw, ipitch, correctionTpId));
            return false;
        }
        ix = x; iy = y; iz = z;
        return true;
    }

    private static final java.util.regex.Pattern FORMATTING_CODE = java.util.regex.Pattern.compile("(?i)\u00A7[0-9A-FK-OR]");

    /** Paper -DPaper.maxSignLength(기본 80): 표지판 한 줄의 글자(코드 포인트) 수. 0 이하면 끔(바닐라). */
    private static final int MAX_SIGN_LINE = Integer.getInteger("Paper.maxSignLength", 80);

    /** 표지판 한 줄을 {@link #MAX_SIGN_LINE} 글자로 자른다(이모지를 반으로 가르지 않는다). */
    static String signLine(String s) {
        return MAX_SIGN_LINE <= 0 || s.codePointCount(0, s.length()) <= MAX_SIGN_LINE ? s : s.substring(0, s.offsetByCodePoints(0, MAX_SIGN_LINE));
    }

    /** ChatFormatting.stripFormatting. */
    static String stripFormatting(String s) { return FORMATTING_CODE.matcher(s).replaceAll(""); }

    /** canUseGameMasterBlocks = 크리에이티브 + 권한 2 이상. */
    private boolean canUseGameMasterBlocks(Player actor) {
        var core = login.core;
        return core != null && actor.vitals().instabuild() && core.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(actor)) >= 2;
    }

    /**
     * 바닐라 handleSetStructureBlock: 권한이 없으면 아무 일도 없다. 블록 엔티티에 필드를 쓰고, 이름이 있으면 동작(저장·불러오기·크기 감지)을 해
     * 결과를 본인에게 채팅 메시지로 알린다. 이름이 올바르지 않으면 invalid_structure_name. 끝에 setChanged 와 블록 갱신 방송.
     */
    private void handleSetStructureBlock(Player actor, int[] bp, int update, int mode, String name, int[] offset, int[] size, int mirror, int rotation,
                                         String metadata, float integrity, long seed, boolean ignoreEntities, boolean showAir, boolean showBoundingBox, boolean strict) {
        if (!canUseGameMasterBlocks(actor)) return;
        var pos = new org.domi.furnace.server.block.Pos(bp[0], bp[1], bp[2]);
        world.runAtRequested(bp[0], bp[2], actor.x(), actor.z(), region -> {
            var level = region.level();
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.StructureBlockEntity be)) return;
            be.applyEdit(org.domi.furnace.server.block.entity.StructureBlockEntity.Mode.values()[mode], name, offset, size, mirror, rotation, metadata,
                    ignoreEntities, showAir, showBoundingBox, strict, integrity, seed, level);
            var type = org.domi.furnace.server.block.entity.StructureBlockEntity.UpdateType.values()[update];
            if (be.hasStructureName()) {
                String s = be.getStructureName();
                switch (type) {
                    case SAVE_AREA -> actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable(
                            be.saveStructure(level) ? "structure_block.save_success" : "structure_block.save_failure", s), false);
                    case LOAD_AREA -> {
                        if (!be.isStructureLoadable(level)) actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable("structure_block.load_not_found", s), false);
                        else if (be.placeStructureIfSameSize(level)) actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable("structure_block.load_success", s), false);
                        else actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable("structure_block.load_prepare", s), false);
                    }
                    case SCAN_AREA -> actor.sendSystemMessage(be.detectSize(level)
                            ? org.domi.furnace.api.text.Text.translatable("structure_block.size_success", s)
                            : org.domi.furnace.api.text.Text.translatable("structure_block.size_failure"), false);
                    default -> { }
                }
            } else {
                actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable("structure_block.invalid_structure_name", name), false);
            }
            be.setChanged(level);
            level.sendBlockUpdated(pos);
        });
    }

    private void handleSetTestBlock(Player actor, int[] bp, org.domi.furnace.server.gametest.TestBlockMode mode, String message) {
        if (!canUseGameMasterBlocks(actor)) return;
        var pos = new org.domi.furnace.server.block.Pos(bp[0], bp[1], bp[2]);
        world.runAtRequested(bp[0], bp[2], actor.x(), actor.z(), region -> {
            var level = region.level();
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.TestBlockEntity be)) return;
            be.setMode(mode, level);
            be.setMessage(message);
            be.setChanged(level);
            level.sendBlockUpdated(pos);
        });
    }

    /** 바닐라 handleTestInstanceBlockAction: 0 INIT·1 QUERY 는 설명만 답하고, 나머지는 데이터를 넣고 동작한다(3 RESET·4 SAVE·5 EXPORT·6 RUN). */
    private void handleTestInstanceAction(Player actor, int[] bp, int action,
                                          org.domi.furnace.server.block.entity.TestInstanceBlockEntity.Data data) {
        if (!canUseGameMasterBlocks(actor)) return;
        var core = login.core;
        var pos = new org.domi.furnace.server.block.Pos(bp[0], bp[1], bp[2]);
        world.runAtRequested(bp[0], bp[2], actor.x(), actor.z(), region -> {
            var level = (org.domi.furnace.server.world.RegionLevel) region.level();
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.TestInstanceBlockEntity be)) return;
            if (action <= 1) {
                actor.send(org.domi.furnace.server.gametest.TestStatusPacket.of(level.world(), data.test(), action == 1));
                return;
            }
            be.set(data, level);
            java.util.function.Consumer<org.domi.furnace.api.text.Text> feedback = t -> actor.sendSystemMessage(t, false);
            switch (action) {
                case 3 -> be.resetTest(level, feedback);
                case 4 -> be.saveTest(level, feedback);
                case 5 -> org.domi.furnace.server.gametest.TestActions.export(be, level, feedback);
                case 6 -> org.domi.furnace.server.gametest.TestActions.run(core, be, level, feedback);
                default -> { }
            }
            level.sendBlockUpdated(pos);
        });
    }

    /** 바닐라 handleSetJigsawBlock: 권한이 없으면 아무 일도 없다. 블록 엔티티가 직소 블록이면 필드를 쓰고 setChanged + 블록 갱신 방송. */
    private void handleSetJigsawBlock(Player actor, int[] bp, org.domi.furnace.server.data.ResourceId name, org.domi.furnace.server.data.ResourceId target,
                                      org.domi.furnace.server.data.ResourceId pool, String finalState, String joint, int selection, int placement) {
        if (!canUseGameMasterBlocks(actor)) return;
        var pos = new org.domi.furnace.server.block.Pos(bp[0], bp[1], bp[2]);
        world.runAtRequested(bp[0], bp[2], actor.x(), actor.z(), region -> {
            var level = region.level();
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.JigsawBlockEntity be)) return;
            be.setName(name);
            be.setTarget(target);
            be.setPool(pool);
            be.setFinalState(finalState);
            var j = org.domi.furnace.server.block.entity.JigsawBlockEntity.JointType.byName(joint);
            be.setJoint(j != null ? j : org.domi.furnace.server.block.entity.JigsawBlockEntity.JointType.ALIGNED);   // 패킷 디코드의 orElse(ALIGNED)
            be.setPlacementPriority(placement);
            be.setSelectionPriority(selection);
            be.setChanged(level);
            level.sendBlockUpdated(pos);
        });
    }

    /** 바닐라 handleJigsawGenerate: 권한이 없으면 아무 일도 없다. 직소 블록이면 앞 칸에서 구조물을 펼친다. */
    private void handleJigsawGenerate(Player actor, int[] bp, int levels, boolean keepJigsaws) {
        if (!canUseGameMasterBlocks(actor)) return;
        var pos = new org.domi.furnace.server.block.Pos(bp[0], bp[1], bp[2]);
        world.runAtRequested(bp[0], bp[2], actor.x(), actor.z(), region -> {
            var level = region.level();
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.JigsawBlockEntity be)) return;
            be.generate(level, levels, keepJigsaws);
        });
    }

    /**
     * 바닐라 handleSetCommandBlock: 명령 블록이 꺼져 있으면 advMode.notEnabled, 크리에이티브 + 권한 2 가 아니면 advMode.notAllowed(둘 다 본인에게),
     * 아니면 그 칸 region 스레드에서 블록 종류·조건부 상태·명령·출력 기록·항상 활성을 바꾼다. 명령이 비지 않았으면 advMode.setCommand.success.
     */
    private void handleSetCommandBlock(Player actor, int[] bp, String command, int mode, boolean trackOutput, boolean conditional, boolean automatic) {
        var core = login.core;
        if (core == null) return;
        int permission = core.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(actor));
        var pos = new org.domi.furnace.server.block.Pos(bp[0], bp[1], bp[2]);
        world.runAtRequested(bp[0], bp[2], actor.x(), actor.z(), region -> {
            var level = region.level();
            String deny = org.domi.furnace.server.block.entity.CommandBlockEntity.denyReason(level.commandBlockEnabled(), actor.vitals().instabuild(), permission);
            if (deny != null) {
                actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable(deny), false);
            } else if (level.hasChunkAt(pos) && org.domi.furnace.server.block.entity.CommandBlockEntity.applyEdit(
                    level, pos, command, org.domi.furnace.server.block.entity.CommandBlockEntity.Mode.values()[mode], trackOutput, conditional, automatic)) {
                if (!command.isEmpty()) actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable("advMode.setCommand.success", command), false);
            }
        });
    }

    /**
     * 바닐라 handleSetCommandMinecart: 같은 검사. 수레는 플레이어가 있는 region 에서만 찾는다(바닐라는 레벨 전체) — 다른 region 의 수레는 무시.
     * 찾으면 명령·출력 기록을 바꾸고 advMode.setCommand.success 를 늘 보낸다.
     */
    private void handleSetCommandMinecart(Player actor, int entityId, String command, boolean trackOutput) {
        var core = login.core;
        if (core == null) return;
        int permission = core.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(actor));
        world.runAt(actor.x(), actor.z(), region -> {
            var level = region.level();
            String deny = org.domi.furnace.server.block.entity.CommandBlockEntity.denyReason(level.commandBlockEnabled(), actor.vitals().instabuild(), permission);
            if (deny != null) {
                actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable(deny), false);
            } else if (level.entities().get(entityId) instanceof org.domi.furnace.server.entity.MinecartCommandBlock cart) {
                cart.applyEdit(command, trackOutput);
                actor.sendSystemMessage(org.domi.furnace.api.text.Text.translatable("advMode.setCommand.success", command), false);
            }
        });
    }

    /** 바닐라 updateSignText: 그 칸 region 스레드에서, 청크가 있고 표지판이면 글을 바꾼다(거르기 없음). 표지판을 놓은 설치와 같은 줄에서. */
    private void handleSignUpdate(Player actor, int[] bp, boolean front, java.util.List<String> lines) {
        var pos = new org.domi.furnace.server.block.Pos(bp[0], bp[1], bp[2]);
        onBlockLine(actor, bp[0], bp[2], region -> {
            var level = region.level();
            if (!level.hasChunkAt(pos)) return;
            if (level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.SignBlockEntity sign) {
                sign.updateSignText(actor.uuid(), actor, false, front, lines, level);
                region.touchedByPlayer(bp[0], bp[2]);
            }
        });
    }

    /** 블록 요청(파괴/설치) 허용 여부 — 월드 높이 안이고, 마지막 수락 위치(눈 높이)에서 도달 거리 안인가. */
    private boolean blockRequestAllowed(int bx, int by, int bz) {
        if (by < world.dimensionType().minY() || by >= world.dimensionType().maxY()) return false;
        double dx = bx + 0.5 - ix, dy = by + 0.5 - (iy + 1.62), dz = bz + 0.5 - iz;
        return dx * dx + dy * dy + dz * dz <= REACH_SQ;
    }

    /**
     * 바닐라 ServerGamePacketListenerImpl.handleUseItemOn. 클릭한 칸의 region 스레드에서 거리·위치 검사 → useItemOn →
     * 클릭 칸과 면 너머 칸의 블록 갱신을 바로 보내고, ack 는 그 region 의 틱 끝(변경 방송 뒤)에 보낸다.
     * 고른 칸과 손의 스택은 그 region 작업 안에서 읽는다 — 버리기·창 클릭·고른 칸 바꾸기도 같은 인벤토리 줄(onLine)에서 받은 순서대로 돌므로
     * 앞서 받은 것은 이미 반영돼 있고 뒤에 받은 것은 이 설치가 끝난 뒤에 돈다(A04-01). 바뀐 손은 그 칸이 그대로일 때만 반영한다.
     */
    private void handleUseItemOn(ChannelHandlerContext ctx, Player actor, int hand, int[] bp, int face,
                                 float cx, float cy, float cz, boolean inside, int seq) {
        org.domi.furnace.server.ServerCore core = login.core;
        int permission = core == null ? 0 : core.profilePermissions(org.domi.furnace.server.ServerCore.profileOf(actor));
        var pos = new org.domi.furnace.server.block.Pos(bp[0], bp[1], bp[2]);
        var hit = new org.domi.furnace.server.block.Hit(pos, face, bp[0] + (double) cx, bp[1] + (double) cy, bp[2] + (double) cz, inside);
        java.util.function.Consumer<org.domi.furnace.server.world.Region> use = region -> {
            final int heldSlot = 36 + inv.selected();
            final int handSlot = hand == 0 ? heldSlot : 45;
            final ItemStack main = inv.get(heldSlot), off = inv.get(45);
            final ItemStack before = hand == 0 ? main : off;
            var level = region.level();
            level.ackBlockChangesUpTo(actor, seq);
            region.touchedByPlayer(bp[0], bp[2]);   // 저장은 틱 끝에 — 아래에서 놓거나 바꾼 것이 든다
            if (!org.domi.furnace.server.data.FeatureFlags.stackEnabled(before)) return;   // 바닐라 handleUseItemOn: 기능이 꺼진 아이템을 든 손은 아무것도 안 한다
            ItemStack head = inv.get(5);
            boolean[] cancelled = new boolean[1];   // 플러그인이 우클릭·설치를 취소했나(되돌려 보낼 때 블록 엔티티까지)
            var pa = new org.domi.furnace.server.block.BreakerActor(actor, main, off, head, permission, false, heldSlot) {
                @Override
                protected void brokenEvent(int h, ItemStack broken) { region.broadcastEntityEvent(actor, (byte) (47 + h)); }

                @Override
                public void trigger(String criterion, org.domi.furnace.server.block.Pos p, ItemStack stack) {
                    fireBlockTrigger(actor, criterion, p.x(), p.y(), p.z(), level.getBlockState(p), stack);
                }

                @Override
                public void openContainer(org.domi.furnace.server.block.Pos p) {
                    // 바닐라 canUnlock 은 누르는 그 순간의 주 손을 본다 — 열기가 다른 차례로 넘어가는 사이 칸을 바꿔도 같게 지금 손을 들고 간다
                    final ItemStack heldNow = itemInHand(org.domi.furnace.server.block.BlockActor.MAIN_HAND);
                    onLoop(ctx, () -> ConnectionHandler.this.openContainer(p.x(), p.y(), p.z(), heldNow));
                }

                @Override
                public void openSmithing(org.domi.furnace.server.block.Pos p) {
                    queueMenuTask(ctx, actor, () -> ConnectionHandler.this.openSmithing(p.x(), p.y(), p.z(), false, null));
                }

                @Override
                public void openLoom(org.domi.furnace.server.block.Pos p) {
                    queueMenuTask(ctx, actor, () -> ConnectionHandler.this.openLoom(p.x(), p.y(), p.z(), false, null));
                }

                @Override
                public void openCartography(org.domi.furnace.server.block.Pos p) {
                    queueMenuTask(ctx, actor, () -> ConnectionHandler.this.openCartography(p.x(), p.y(), p.z(), false, null));
                }

                @Override
                public void openAnvil(org.domi.furnace.server.block.Pos p) {
                    queueMenuTask(ctx, actor, () -> ConnectionHandler.this.openAnvil(p.x(), p.y(), p.z(), false, null));
                }

                @Override
                public void openEnchanting(org.domi.furnace.server.block.Pos p, Text title) {
                    queueMenuTask(ctx, actor, () -> ConnectionHandler.this.openEnchanting(p.x(), p.y(), p.z(), false, title));
                }

                @Override
                public void openGrindstone(org.domi.furnace.server.block.Pos p) {
                    queueMenuTask(ctx, actor, () -> ConnectionHandler.this.openGrindstone(p.x(), p.y(), p.z(), false, null));
                }

                @Override
                public void openStonecutter(org.domi.furnace.server.block.Pos p) {
                    queueMenuTask(ctx, actor, () -> ConnectionHandler.this.openStonecutter(p.x(), p.y(), p.z(), false, null));
                }

                @Override
                public void openCraftingTable(org.domi.furnace.server.block.Pos p) {
                    queueMenuTask(ctx, actor, () -> ConnectionHandler.this.openCraftingTable(p.x(), p.y(), p.z(), false, null));
                }

                @Override
                public boolean allowPlace(org.domi.furnace.server.block.Pos p, int state, org.domi.furnace.server.block.Pos against) {
                    org.domi.furnace.server.ServerCore pc = login.core;
                    if (pc == null || !pc.gameEvents().wantsBlockPlace()) return true;
                    boolean ok = pc.gameEvents().blockPlace(actor, p, state, level.getBlockState(p), against, before, hand == 0);
                    if (!ok) {
                        cancelled[0] = true;
                        org.domi.furnace.server.plugin.ClientResync.hands(actor);   // 클라이언트가 먼저 줄인 손 아이템을 되돌린다(칸은 호출 뒤 sendBlockState)
                    }
                    return ok;
                }
            };
            pa.withInventory(actor.inventoryHost());
            if (!pa.canInteractWithBlock(pos, 1.0)) return;   // 바닐라: 조용히 무시(패킷 없음, ack 만)
            double dx = hit.x() - (bp[0] + 0.5), dy = hit.y() - (bp[1] + 0.5), dz = hit.z() - (bp[2] + 0.5);
            if (!(Math.abs(dx) < 1.0000001 && Math.abs(dy) < 1.0000001 && Math.abs(dz) < 1.0000001)) {
                log.warn("Rejecting UseItemOnPacket from {}: Location ({}, {}, {}) too far away from hit block {}.",
                        actor.name(), hit.x(), hit.y(), hit.z(), pos.toShortString());
                return;
            }
            if (actor.followsBehaviorUse(hand, false)) {   // 플러그인 아이템 동작이 받아들인 클릭에 딸려 온 왼손 패킷: 클라이언트 예측만 되돌린다
                sendBlockState(actor, region, pos, true);
                sendBlockState(actor, region, pos.relative(face), true);
                org.domi.furnace.server.plugin.ClientResync.hand(actor, hand);
                return;
            }
            int maxY = level.maxBuildHeight();
            if (bp[1] < maxY) {
                org.domi.furnace.server.ServerCore c = login.core;
                boolean may = c == null || c.mayInteract(actor, bp[0], bp[2])   // Paper spawn.allow-using-signs-inside-spawn-protection
                        || level.game().bool(org.domi.furnace.server.config.game.GameKeys.SPAWN_PROTECTION_SIGNS)
                        && level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.SignBlockEntity;
                if (may && !interactAllowed(c, actor, hand, bp, face, before, handSlot, level, pos)) cancelled[0] = true;   // 플러그인 PlayerInteractEvent
                else if (may) {
                    var r = org.domi.furnace.server.block.BlockPlacement.useItemOn(level, pa, hand, hit);
                    if (r.consumesAction()) pa.trigger("minecraft:any_block_use", pos, before);
                    if (face == org.domi.furnace.server.block.Dir.UP && !r.consumesAction() && bp[1] >= maxY - 1
                            && org.domi.furnace.server.block.BlockPlacement.wasBlockPlacementAttempt(pa, before)) {
                        actor.sendSystemMessage(org.domi.furnace.server.block.BlockPlacement.tooHigh(maxY - 1), true);
                    }
                    else if (r.swingsFromServer()) actor.swing(hand, true);   // handleUseItemOn: SwingSource.SERVER 면 본인 포함 animate
                }
            } else {
                actor.sendSystemMessage(org.domi.furnace.server.block.BlockPlacement.tooHigh(maxY - 1), true);
            }
            sendBlockState(actor, region, pos, cancelled[0]);
            sendBlockState(actor, region, pos.relative(face), cancelled[0]);
            for (int h = 0; h < 2; h++) {
                if (!pa.handChanged(h)) continue;
                int slot = h == 0 ? heldSlot : 45;
                ItemStack expect = h == 0 ? main : off, now = pa.itemInHand(h);
                inv.replace(slot, expect, now);
            }
            for (int ws = 5; ws <= 8; ws++) {
                if (!pa.armorChanged(ws)) continue;
                int slot = ws;
                ItemStack expect = pa.originalArmor(ws), now = pa.equipment(ws);
                inv.replace(slot, expect, now);
            }
        };
        onBlockLine(actor, bp[0], bp[2], use);   // 인벤토리 줄에서(A04-01) — 뒤에 받은 버리기·창 클릭이 이 설치를 앞지르지 않게
    }

    /**
     * 플러그인 PlayerInteractEvent(블록 우클릭) 허가. 구독자가 없으면 아무것도 평가하지 않는다. 취소하면 손 아이템을 다시 보낸다 —
     * 블록 상태는 호출 뒤의 sendBlockState 가 이미 다시 보낸다(클라이언트가 예측한 설치·소모를 되돌린다).
     */
    private boolean interactAllowed(org.domi.furnace.server.ServerCore c, Player actor, int hand, int[] bp, int face, ItemStack held, int handSlot,
            org.domi.furnace.server.block.ChunkLevel level, org.domi.furnace.server.block.Pos pos) {
        if (c == null || !c.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerInteractEvent.class)) return true;
        int state = level.getBlockState(pos);
        if (c.gameEvents().playerInteract(actor, hand, bp, state, face, held)) return true;
        org.domi.furnace.server.plugin.ClientResync.slot(actor, handSlot);
        // CraftBukkit SPIGOT-1341: 케이크 우클릭을 막으면 클라이언트가 미리 올린 허기를 되돌린다(초 케이크는 CakeBlock 이 아니라 제외)
        if (org.domi.furnace.server.block.B.behavior(state) instanceof org.domi.furnace.server.block.types.CakeBlock) actor.send(actor.vitals().currentHealthPacket());
        return false;
    }

    /**
     * 그 칸의 지금 상태를 행위자에게(바닐라 ClientboundBlockUpdatePacket(level, pos) 하나). 플러그인이 취소한 우클릭(withEntity)이면 블록 엔티티까지
     * (docs/api/event-cancel-contract.md). 다른 region 의 칸은 그 region 에서 읽어 보낸다.
     */
    private void sendBlockState(Player actor, Region here, org.domi.furnace.server.block.Pos p, boolean withEntity) {
        boolean inWorld = p.y() >= world.dimensionType().minY() && p.y() < world.dimensionType().maxY();
        if (!inWorld || here.level().hasChunkAt(p)) {
            if (withEntity) org.domi.furnace.server.plugin.ClientResync.block(actor, here.level(), p);
            else actor.send(new org.domi.furnace.server.net.protocol.play.BlockUpdate(p.x(), p.y(), p.z(), here.level().clientBlockState(p)));
            return;
        }
        // 다른 region 의 칸(합쳐지기 전). 주인이 없는 칸이면 클라도 그 청크가 없다 — 보낼 것 없음.
        if (world.regionizer().ownerOf(p.x() >> 4, p.z() >> 4) == null) return;
        world.runAt(p.x(), p.z(), r -> {
            if (withEntity) r.resendBlock(actor, p.x(), p.y(), p.z());
            else r.resendBlockState(actor, p.x(), p.y(), p.z());
        });
    }

    /** 위치 기준 발전 과제(placed_block·item_used_on_block·default_block_use·any_block_use). */
    private void fireBlockTrigger(Player actor, String criterion, int x, int y, int z, int state, ItemStack stack) {
        var adv = actor.advancements();
        org.domi.furnace.server.ServerCore core = login.core;
        if (adv == null || core == null || core.dataPacks() == null || core.dataPacks().loot() == null) return;
        if (criterion.equals("minecraft:filled_bucket")) {   // 바닐라 FilledBucketTrigger.trigger(player, stack) — 위치 문맥이 아니라 채운 양동이
            adv.trigger(criterion, lootStack(stack));
            return;
        }
        adv.trigger(criterion, new org.domi.furnace.server.advancement.Criterion.LocationEvent(
                core.locationContext(actor, x, y, z, world.blockRegistry().canonicalKeyOf(state), lootStack(stack))));
    }

    /** 거부한 블록 요청 — 클라 예측이 어긋나지 않게 (로드된 청크면) 실제 블록 상태를 되돌려 보내고 ack. */
    private void rejectBlockRequest(Player actor, int seq, int bx, int by, int bz) {
        if (by < world.dimensionType().minY() || by >= world.dimensionType().maxY()) {
            ackLater(actor, bx, bz, seq);
            return;
        }
        world.runAtRequested(bx, bz, actor.x(), actor.z(), r -> {
            r.resendBlock(actor, bx, by, bz);
            r.level().ackBlockChangesUpTo(actor, seq);
        });
    }

    /** 블록 요청 ack 를 그 칸 region 의 틱 끝으로(바닐라: 연결 틱 첫머리 — 그 틱의 블록 변경 방송 뒤). */
    private void ackLater(Player actor, int bx, int bz, int seq) {
        if (seq < 0) return;
        world.runAtRequested(bx, bz, actor.x(), actor.z(), r -> r.level().ackBlockChangesUpTo(actor, seq));
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        if (drivenEntered != null && !handedOver) completeDriven(new IllegalStateException("disconnected while joining: " + playerName));
        releaseWaiters();   // 기다리던 리소스 팩·쿠키 Future 와 구성 이벤트 처리기를 풀어 준다(스레드가 매달리지 않게)
        if (reconfigured && login.core != null) login.core.heldConnections().remove(playerUuid);
        if (handedOver) held.add(() -> onClosed(ctx));   // 접속 이벤트가 전역 스레드에서 도는 중 — 다 들어온 뒤에 나간다(Paper: 같은 주 스레드)
        else onClosed(ctx);
    }

    /** Paper messages.use-display-name-in-quit-message: 켜면 플러그인 표시 이름(없으면 계정 이름), 끄면(Paper 기본) 바닐라 이름. */
    private static Text quitName(Player p) {
        if (!org.domi.furnace.server.config.PaperSettings.current().displayNameInQuit()) return p.displayName();
        Text custom = p.customDisplayName();
        return custom != null ? custom : Text.text(p.name());
    }

    private void onClosed(ChannelHandlerContext ctx) {
        org.domi.furnace.api.net.QuitReason quit = finalQuitReason();
        if (stateDeadline != null) { stateDeadline.cancel(false); stateDeadline = null; }
        if (rateTick != null) { rateTick.cancel(false); rateTick = null; }
        cancelAutosave();
        java.util.ArrayDeque<Object[]> queued = pendingPlayFrames;
        if (queued != null) {   // 저장 데이터 읽는 중에 끊김 — 보관 패킷 해제(finishEnterPlay 는 비활성 채널이라 진입하지 않는다)
            pendingPlayFrames = null;
            releasePendingFrames(queued);
        }
        Player p = player;
        if (p == null) {
            discardEarlyPlayer();
            fireConnectionClose(ctx, false, quit);
            return;
        }
        if (left) {   // 플러그인이 이미 내보냈다(leaveForPlugin)
            if (switching) fireConnectionClose(ctx, true, quit);   // 되돌리는 중에 끊김 — 퇴장 때는 접속을 남겨 알리지 않았다
            return;
        }
        // 저장을 뜨기 전에 같은 UUID 가 다시 들어와 옛 데이터를 읽거나 종료(PlayerData.awaitIo)가 저장을 앞지르지 않게 자리부터 잡는다 — 저장이 IO 에 들어가면 푼다
        var quitSave = org.domi.furnace.server.entity.PlayerData.reserveQuitSave(world.worldDir(), p);
        if (anySubscriber(org.domi.furnace.api.event.player.PlayerQuitEvent.class, org.domi.furnace.api.event.inventory.InventoryCloseEvent.class,
                org.domi.furnace.api.event.player.PlayerConnectionCloseEvent.class, org.domi.furnace.api.event.player.PlayerStatisticIncrementEvent.class)
                && handToMain(ctx, () -> leave(ctx, p, quit, quitSave, null),
                        t -> { if (t != null) log.error(Lang.t("net.quit-failed", p.name()), t); })) return;
        leave(ctx, p, quit, quitSave, null);
    }

    /** 틱 스레드(전역·region)도 이 연결의 스레드도 아닌가 — 전역 스레드에 맡기고 기다려도 되는 자리. */
    private static boolean offTick(ChannelHandlerContext ctx) {
        return !org.domi.furnace.server.sched.GlobalThread.isGlobalThread() && !org.domi.furnace.server.world.Regionizer.isRegionWorkerThread()
                && !ctx.executor().inEventLoop();
    }

    /** 전역 스레드에서 하고 결과를 기다린다. 서버가 닫혔으면 closed. */
    private <T> T onGlobal(java.util.function.Supplier<T> work, java.util.function.Supplier<T> closed) {
        try {
            return login.core.scheduler().global().submit(work).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return closed.get();
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (java.util.concurrent.RejectedExecutionException e) {
            return closed.get();
        }
    }

    /** 퇴장 처리를 했다(두 번 하지 않는다). 연결 스레드 전용. */
    private boolean left;

    /** 플러그인이 부른 내보내기: message 는 PlayerQuitEvent 에 넣을 퇴장 문구(null 이면 보통 문구), broadcast 면 그 문구를 여기서 알린다. result 는 이벤트가 정한 문구. */
    private static final class PluginLeave {
        final Text message, why;
        final boolean broadcast;
        boolean keepConnection;   // 설정 단계로 되돌리기: 접속은 남는다
        Text result;

        PluginLeave(Text message, Text why, boolean broadcast) {
            this.message = message;
            this.why = why;
            this.broadcast = broadcast;
        }
    }

    /**
     * 플러그인이 부른 Paper PlayerList.remove(broadcast 거짓)·onDisconnect(참): 부른 자리에서 퇴장 처리(통계 → 창 닫기 → PlayerQuitEvent → 저장 → 목록에서 빼기)를
     * 다 하고 퇴장 문구를 돌려준다. 끝나면 접속도 끊는다 — Paper 의 remove 는 접속을 남기지만 월드에 없는 플레이어의 접속은 다음 패킷에서 오류가 난다.
     * 전역 스레드와 region 틱 스레드는 그 자리에서, 다른 스레드는 전역 스레드에 맡기고 기다린다. 지금 연결을 받을 수 없으면(다른 스레드가 이 접속의 일을 하는 중)
     * 끊기만 하고 null — 퇴장 처리와 알림은 곧 보통 길로 이어진다. 이미 나갔으면 null.
     */
    private Text leaveForPlugin(ChannelHandlerContext ctx, Player p, Text message, Text why, boolean broadcast) {
        if (offTick(ctx)) return onGlobal(() -> leaveForPlugin(ctx, p, message, why, broadcast), () -> {
            ctx.close();
            return null;
        });
        var call = new PluginLeave(message, why, broadcast);
        boolean[] done = new boolean[1];
        try (var access = org.domi.furnace.server.world.RegionBorrow.open()) {
            if (p.ownerRegion == null || org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion)) {
                runHere(ctx, () -> {
                    if (player != p || left || p.isDisconnected()) return;
                    var quitSave = org.domi.furnace.server.entity.PlayerData.reserveQuitSave(world.worldDir(), p);
                    done[0] = leave(ctx, p, finalQuitReason(), quitSave, call);
                    if (!done[0]) quitSave.release();
                });
            }
        }
        ctx.close();
        return done[0] ? call.result : null;
    }

    /**
     * 플러그인이 부른 Paper {@code ServerGamePacketListenerImpl.switchToConfig}: 퇴장(removePlayerFromWorld — PlayerQuitEvent·저장·알림)은 하되 접속은
     * 남기고 StartConfiguration 을 보낸다. 스레드 규칙은 {@link #leaveForPlugin} 과 같다. 지금 할 수 없으면(이미 나감·연결 닫힘) 거짓.
     */
    private boolean switchToConfigForPlugin(ChannelHandlerContext ctx, Player p, Runnable held) {
        if (offTick(ctx)) return onGlobal(() -> switchToConfigForPlugin(ctx, p, held), () -> false);
        boolean[] done = new boolean[1];
        try (var access = org.domi.furnace.server.world.RegionBorrow.open()) {
            if (p.ownerRegion == null || org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion)) {
                runHere(ctx, () -> {
                    if (player != p || left || switching || closing || p.isDisconnected() || !ctx.channel().isActive()) return;
                    if (joinEventRunning) {   // 접속 이벤트 안: 들어오기를 마친 뒤에
                        onLoop(ctx, () -> switchToConfigForPlugin(ctx, p, held));
                        done[0] = true;
                        return;
                    }
                    var call = new PluginLeave(null, null, true);
                    call.keepConnection = true;
                    var quitSave = org.domi.furnace.server.entity.PlayerData.reserveQuitSave(world.worldDir(), p);
                    switching = true;
                    done[0] = leave(ctx, p, org.domi.furnace.api.net.QuitReason.DISCONNECTED, quitSave, call);
                    if (!done[0]) {
                        switching = false;
                        quitSave.release();
                        return;
                    }
                    stopPlayTimers();
                    onHeld = held;
                    // 앞서 channel.write 를 부른 패킷이 모두 나간 뒤에 문을 닫고, 문을 지나지 않는 ctx.write 로 StartConfiguration 을 보낸다
                    ctx.executor().execute(() -> {
                        ctx.pipeline().addLast(ReconfigurationGate.NAME, new ReconfigurationGate());
                        ctx.executor().execute(() -> sendStartConfiguration(ctx));
                    });
                });
            }
        }
        return done[0];
    }

    private void stopPlayTimers() {
        keepAliveStarted = false;
        keepAliveGen.incrementAndGet();
    }

    private void sendStartConfiguration(ChannelHandlerContext ctx) {
        if (!ctx.channel().isActive() || closing) return;
        send(ctx, new org.domi.furnace.server.net.protocol.play.StartConfiguration());
        ctx.flush();
        awaitingConfigAck = true;
        ctx.channel().attr(PacketTap.KEY).set(null);   // 옛 플레이어의 패킷 리스너가 설정 단계 패킷을 play 로 읽지 않게 — 다시 들어올 때 새로 단다
        if (stateDeadline != null) stateDeadline.cancel(false);
        int seconds = limits().of(ConnectionState.CONFIGURATION).timeoutSeconds();
        stateDeadline = ctx.executor().schedule(() -> kick(ctx, Text.translatable("disconnect.timeout"), org.domi.furnace.api.net.QuitReason.TIMED_OUT),
                seconds > 0 ? seconds : 30, java.util.concurrent.TimeUnit.SECONDS);
    }

    /** 설정 확인을 받았다(이벤트 루프): 이 통로를 새 처리기에 넘긴다. 접속 신원·클라이언트 설정·{@link #info} 만 옮긴다. */
    private void holdInConfiguration(ChannelHandlerContext ctx) {
        var next = new ConnectionHandler(login, compressionThreshold, scheduler, homeWorld, idAllocator);
        next.info = info;
        next.state = ConnectionState.CONFIGURATION;
        next.loginPhase = LoginPhase.ACCEPTED;
        next.loginSuccessSent = true;
        next.statusHandled = statusHandled;
        next.transferred = transferred;
        next.playerName = playerName;
        next.playerUuid = playerUuid;
        next.profileProperties = profileProperties;
        next.forwardedAddress = forwardedAddress;
        next.knownPacksHandled = true;      // 레지스트리는 다시 보내지 않는다(Paper returnToWorld 는 구성 끝만 보낸다)
        next.configureEventFired = true;
        next.clientAllowsListing = clientAllowsListing;
        next.clientRawViewDistance = clientRawViewDistance;
        next.clientChatColors = clientChatColors;
        next.clientTextFiltering = clientTextFiltering;
        next.clientParticleStatus = clientParticleStatus;
        next.clientLocale = clientLocale;
        next.clientSkinParts = clientSkinParts;
        next.clientMainArm = clientMainArm;
        next.chatVisibility = chatVisibility;
        next.clientViewDistance = clientViewDistance;
        next.clientBrand = clientBrand;
        next.lastPackStatus = lastPackStatus;
        next.pluginPacks.putAll(pluginPacks);
        next.pendingCookies.putAll(pendingCookies);
        next.packCallbacks.putAll(packCallbacks);
        pluginPacks.clear();
        pendingCookies.clear();
        packCallbacks.clear();
        next.heldInConfiguration = true;
        next.reconfigured = true;
        if (stateDeadline != null) { stateDeadline.cancel(false); stateDeadline = null; }
        if (rateTick != null) { rateTick.cancel(false); rateTick = null; }
        cancelAutosave();
        info.handler(next);
        ctx.pipeline().replace(this, ctx.name(), next);
        ChannelHandlerContext c = next.ctx;
        next.scheduleConfigKeepAlive(c);
        if (login.core != null) login.core.heldConnections().put(playerUuid, next::returnToWorld);
        if (onHeld != null) {
            try {
                onHeld.run();
            } catch (RuntimeException e) {
                log.warn(Lang.t("net.connection-error", e.toString()), e);
            }
        }
    }

    /** Paper {@code ServerConfigurationPacketListenerImpl.returnToWorld}: 구성 끝을 보내 다시 들어오게 한다. 아무 스레드. */
    private void returnToWorld() {
        ChannelHandlerContext c = this.ctx;
        if (c == null) return;
        try {
            onLoop(c, () -> {
                if (!heldInConfiguration || closing || !c.channel().isActive()) return;
                heldInConfiguration = false;
                applyStateLimits(c);   // 구성 단계 시간 제한을 다시 건다
                sendFinishConfiguration(c);
                c.flush();
            });
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            // 이벤트 루프가 끝났다(서버 종료)
        }
    }

    /**
     * 돌려주는 값: 다 했는가. 거짓이면 아무것도 하지 않았다 — 잠시 뒤 다시 부른다(handToMain). 전역 스레드 밖에서는 늘 참.
     * 연결 스레드에서(듣는 플러그인이 있으면 전역 스레드): 바닐라 onDisconnect → removePlayerFromWorld. 순서는 Paper PlayerList.remove —
     * leave_game 통계 → 열린 창 닫기(InventoryCloseEvent DISCONNECT) → PlayerQuitEvent → 저장 → 월드·접속자 목록에서 빼기 → 퇴장 알림 → PlayerConnectionCloseEvent.
     */
    private boolean leave(ChannelHandlerContext ctx, Player p, org.domi.furnace.api.net.QuitReason quit,
                          org.domi.furnace.server.entity.PlayerData.QuitSave quitSave, PluginLeave plugin) {
        boolean saving = false, windows = false;
        Text msg;
        // 전역 스레드면 저장까지 플레이어의 region 을 빌려 둔다(연결 스레드에서는 빈 손잡이). Paper 처럼 처리기의 플레이어 쓰기(인벤토리·체력 …)가 다음 틱으로
        // 밀리지 않고 그 자리에서 적용돼 저장에 남고, 그 region 의 틱과 메뉴 잠금을 두고 서로 기다리지 않는다.
        try (var access = org.domi.furnace.server.world.RegionBorrow.open()) {
            boolean mine = (org.domi.furnace.server.world.RegionBorrow.active() || org.domi.furnace.server.world.Regionizer.isRegionWorkerThread())
                    && org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion);
            // 그 region 이 창 클릭 안에서 전역 결과(월드 만들기 등)를 기다린다 — 메뉴 잠금을 쥐었을 수 있다. 여기서 그 잠금을 기다리면 둘 다 영영 서므로
            // 전역 스레드를 놓아 그 일부터 끝나게 한다.
            if (!mine && org.domi.furnace.server.sched.GlobalThread.isGlobalThread()
                    && org.domi.furnace.server.world.RegionBorrow.waitsOnGlobal(p.ownerRegion)) {
                saving = true;   // 자리는 다음 번에 푼다
                return false;
            }
            // 플러그인이 만든 창의 클릭은 남의 region 에서 이 플레이어의 메뉴 잠금을 쥐고, 그 안에서 전역 결과를 기다릴 수도 있다 — 창의 자리부터 잡고, 못 잡으면 놓았다 다시
            if (org.domi.furnace.server.sched.GlobalThread.isGlobalThread() && org.domi.furnace.server.menu.PluginWindowGate.used()) {
                windows = org.domi.furnace.server.menu.PluginWindowGate.enter(MAIN_WINDOW_TRY_MS);
                if (!windows) {
                    saving = true;
                    return false;
                }
            }
            if (mine) p.runOwnerTasks();   // 끊기기 전에 미뤄 둔 쓰기부터(넣은 순서) — 처리기의 쓰기가 그 뒤에서 바로 적용된다
            left = true;
            quitSave.leaving();
            msg = leaveEvents(p, quit, plugin);
            saving = true;
            saveOnLine(p, quitSave);
        } finally {
            if (windows) org.domi.furnace.server.menu.PluginWindowGate.leave();
            if (!saving) quitSave.release();   // 저장까지 못 갔다 — 다시 접속·종료가 이 자리를 끝없이 기다리지 않게
        }
        if (plugin != null) plugin.result = msg;
        removeFromServer(ctx, p, quit, plugin == null || plugin.broadcast ? msg : null);
        if (plugin == null || !plugin.keepConnection) fireConnectionClose(ctx, true, quit);
        return true;
    }

    /** 퇴장의 저장 앞부분. 돌려주는 값은 알릴 퇴장 메시지(없으면 null). */
    private Text leaveEvents(Player p, org.domi.furnace.api.net.QuitReason quit, PluginLeave plugin) {
        org.domi.furnace.server.ServerCore core = login.core;
        Text msg = null;
        final int teleports = teleportId;
        if (core != null) {
            Text why = plugin != null && plugin.why != null ? plugin.why : kickReason != null ? kickReason : p.kickReason() != null ? p.kickReason() : Text.translatable("disconnect.disconnected");
            if (plugin == null || plugin.broadcast && !plugin.keepConnection) log.info("{} lost connection: {}", p.name(), why.getString());
        }
        p.awardStat("minecraft:leave_game", 1);
        if (menus != null && p.inventoryMenu() != null) {
            try (var menuHeld = p.menuLock().hold()) {
                if (p.hasOpenContainer()) doCloseContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.DISCONNECT);
            }
        }
        if (core != null) {
            msg = plugin != null && plugin.message != null ? plugin.message : p.hasKickLeaveMessage() ? p.kickLeaveMessage()   // 플러그인 PlayerKickEvent#leaveMessage
                    : Text.translatable("multiplayer.player.left", quitName(p)).color(org.domi.furnace.api.text.NamedTextColor.YELLOW);
            if (core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerQuitEvent.class)) {
                quitEventRunning = true;
                try {
                    msg = core.events().call(new org.domi.furnace.api.event.player.PlayerQuitEvent(core.plugins().player(p), msg, quit)).quitMessage();
                } finally {
                    quitEventRunning = false;
                }
                // 들어오자마자 나가 아직 region 에 들어가지 않은 플레이어 — 미뤄진 쓰기를 해 줄 region 이 없다
                if (p.ownerRegion == null) p.runOwnerTasks();
            }
        }
        // 바닐라 Player.remove: 인벤토리 창의 removed(커서·제작 격자는 끊긴 플레이어라 월드에 떨어진다) — 제작 격자가 저장과 겹치지 않게 저장 전에.
        if (menus != null && p.inventoryMenu() != null) {
            try (var menuHeld = p.menuLock().hold()) {
                p.inventoryMenu().removed(menus);
                if (p.hasOpenContainer()) doCloseContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.DISCONNECT);   // 퇴장 처리기가 새로 연 창
            }
        }
        // 바닐라 ServerPlayer.disconnect 는 자고 있으면 stopSleepInBed 로 일어선 뒤 저장한다 — 저장 위치는 침대 위가 아니라 일어선 자리·침대를 보는 방향.
        // 소유 region 이 자는 동안 떠 둔 값을 쓴다(연결 스레드는 블록을 읽을 수 없다).
        double[] standUp = p.sleepStandUp();
        if (p.isSleeping() && standUp != null && teleportId == teleports) {   // 퇴장 이벤트에서 옮겼으면 옮긴 자리
            ix = standUp[0]; iy = standUp[1]; iz = standUp[2];
            iyaw = (float) standUp[3]; ipitch = 0.0F;
            ig = true;
        }
        p.markDisconnected(); // 소유 region이 다음 틱에 정리(라우팅 불필요). 이제부터 인벤토리 줄에서 꺼낸 패킷 작업은 버려진다
        p.cancelWorldTeleport();   // 걸어 둔 플러그인 텔레포트는 거짓으로(편입 전에 끊겨 꺼낼 region 이 없을 수도 있다)
        return msg;
    }

    /** 퇴장의 저장 뒷부분: 보스바·점수판·접속자 목록에서 빼고 퇴장을 알린다. */
    private void removeFromServer(ChannelHandlerContext ctx, Player p, org.domi.furnace.api.net.QuitReason quit, Text msg) {
        org.domi.furnace.server.ServerCore core = login.core;
        if (core != null) {
            core.customBossEvents().onPlayerDisconnect(p);
            core.scoreboards().playerLeft(p.uuid());   // Paper PlayerList.remove 의 getScoreboardManager().removePlayer
            if (p.apiHandle() instanceof org.domi.furnace.server.plugin.PlayerHandle ph) ph.dispose();   // 플러그인 보스바·사이드바 구독 정리
        }
        // 접속자 집합에서 즉시 뺀다 — adopt 전에 끊긴 경우의 누수를 막고(관찰자는 다음 틱에 탭 제거), 퇴장자는 자기 퇴장 메시지를 받지 않는다(바닐라)
        world.playerOffline(p.entityId());
        if (core != null) core.dropStaleRoster();
        if (core != null && msg != null) core.broadcastSystemMessage(msg, false);
    }

    /** Paper PlayerConnectionCloseEvent: 인증을 마친 연결만(PlayerQuitEvent 뒤). */
    private void fireConnectionClose(ChannelHandlerContext ctx, boolean joined, org.domi.furnace.api.net.QuitReason quit) {
        org.domi.furnace.server.ServerCore core = login.core;
        if (core == null || playerUuid == null
                || !core.events().hasSubscribers(org.domi.furnace.api.event.player.PlayerConnectionCloseEvent.class)) return;
        java.net.InetAddress addr = clientAddress(ctx) instanceof java.net.InetSocketAddress isa ? isa.getAddress() : null;
        var phase = switch (state) {
            case CONFIGURATION -> org.domi.furnace.api.net.ConnectionPhase.CONFIGURATION;
            case PLAY -> org.domi.furnace.api.net.ConnectionPhase.PLAY;
            default -> org.domi.furnace.api.net.ConnectionPhase.LOGIN;
        };
        core.events().call(new org.domi.furnace.api.event.player.PlayerConnectionCloseEvent(playerName, playerUuid, addr, phase, joined, quit));
    }

    /** 퇴장 저장이 인벤토리 줄에서 이만큼 안에 돌지 않으면(그 region 이 멈췄다) 아무 스레드에서나 뜬다. */
    static final long QUIT_SAVE_LINE_TIMEOUT_MS = 5_000L;

    /**
     * 퇴장 저장(A04-02·03): 끊기기 전에 받아 인벤토리 줄에 넣은 패킷 작업(설치·버리기·창 클릭)이 다 끝난 뒤에 뜨도록 저장도 그 줄 끝에 넣는다.
     * 지금 돌고 있는 작업은 끝까지 가고, 아직 안 돈 작업은 끊긴 것을 보고 버려진다 — 저장된 인벤토리와 월드가 늘 맞는다(바닐라는 끊김 처리와
     * 패킷 처리가 같은 서버 스레드). 위치는 지금(이벤트 루프의 IO 위치)·순서 번호도 지금 받는다 — 늦게 뜬 저장이 새 접속의 저장을 덮지 못하게.
     * 그 사이 같은 UUID 의 다시 접속·플러그인 읽기는 이 저장이 IO 에 들어갈 때까지 기다린다(PlayerData.QuitSave — 뜨면 그 자리를 푼다). 줄에 넣지 못하면 바로 뜬다.
     */
    private void saveOnLine(Player p, org.domi.furnace.server.entity.PlayerData.QuitSave quitSave) {
        final double sx = ix, sy = iy, sz = iz;
        final float syaw = iyaw, spitch = ipitch;
        final long seq = org.domi.furnace.server.entity.PlayerData.nextSeq();
        final World w = world;
        final java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.function.Consumer<org.domi.furnace.server.world.Region> save = r -> {
            if (!done.compareAndSet(false, true)) return;
            try {
                synchronized (deaths) { quitSaved = true; }   // 이 뒤의 죽음은 떨구지 않는다
                settleDeath(r);   // 앞선 죽음은 떨구고 비운 뒤에 뜬다
                if (r != null) lastOwnerTasks(p);   // 다른 region 의 처리기가 끊긴 뒤에 넣은 쓰기까지
                p.sealItems();
                writePlayerSnapshot(p, w, sx, sy, sz, syaw, spitch, seq);
                if (r != null) lastOwnerTasks(p);   // 뜨는 사이에 들어온 쓰기는 거절로 끝낸다 — 기다리는 쪽이 매달리지 않게
            } finally {
                quitSave.release();
            }
        };
        quitSave.arm(() -> save.accept(null));
        if (w.isUnloaded() || w.regionizer().isClosed()) {   // 내린 월드·멈춘 region — 줄이 없다
            save.accept(null);
            return;
        }
        inventoryLine.submit(p, r -> {   // 줄 끝: 앞서 넣은 작업이 다 돈 뒤(끊긴 뒤 꺼낸 것은 버려진다)
            save.accept(r);
            return null;
        });
        java.util.concurrent.CompletableFuture.delayedExecutor(QUIT_SAVE_LINE_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS).execute(() -> {
            if (done.get()) return;
            log.warn(Lang.t("net.quit-save-timeout", QUIT_SAVE_LINE_TIMEOUT_MS, p.name()));
            save.accept(null);
        });
    }

    /** 남은 플레이어 쓰기를 마저 돌린다. 하나가 던져도 퇴장 저장은 한다. */
    private static void lastOwnerTasks(Player p) {
        try {
            p.runOwnerTasks();
        } catch (Throwable t) {
            log.warn(Lang.t("net.inventory-row-failed", p.name()), t);
        }
    }

    /**
     * 이벤트 루프가 가진 위치·인벤토리를 스냅샷 떠서 플레이어 데이터 직렬 실행기(world.playerIo)로 저장한다(퇴장·자동저장 공용).
     * 시퀀스 번호로 풀에서 순서가 뒤바뀌어도 옛 스냅샷이 최신을 덮어쓰지 못한다. 종료 훅이 PlayerData.awaitIo 로 대기하므로 종료 시 저장도 마무리된다.
     */
    private void savePlayerSnapshot() {
        Player p = player;
        if (p == null) return;
        // IO 전용 최신 위치(Player.x()는 region drain 전이면 0,0,0)
        writePlayerSnapshot(p, world, ix, iy, iz, iyaw, ipitch, org.domi.furnace.server.entity.PlayerData.nextSeq());
    }

    /** 인벤토리·나머지 필드를 지금 떠서 플레이어 데이터 직렬 실행기에 넣는다. 위치·순서 번호는 부르는 쪽이 뜬 값. 어느 스레드에서나. */
    private void writePlayerSnapshot(Player p, World world, double sx, double sy, double sz, float syaw, float spitch, long seq) {
        writePlayerSnapshot(p, world, sx, sy, sz, syaw, spitch, seq, true, null);
    }

    /**
     * @param statsToo 통계·발전 과제도 쓴다(퇴장·자동 저장 — 바닐라 savePlayerData). Paper saveData 는 플레이어 파일만 쓴다.
     * @param written 파일을 다 쓰면(또는 못 쓰면) 완료한다. null 이면 알리지 않는다.
     */
    private void writePlayerSnapshot(Player p, World world, double sx, double sy, double sz, float syaw, float spitch, long seq,
                                     boolean statsToo, java.util.concurrent.CompletableFuture<Void> written) {
        final ItemStack[] snapshot = inv.snapshot();
        final boolean onGround = p.motion().serverOnGround();   // 바닐라 onGround 한 칸(패킷 값 또는 서버 travel 의 결과) — 패킷 값(ig)만이 아니다
        final var extra = p.vitals().saveData();
        extra.putInt("SelectedItemSlot", inv.selected());
        if (org.domi.furnace.server.entity.PlayerData.hasItemRegistry()) {   // 엔더 상자(바닐라 EnderItems)
            extra.putList("EnderItems", org.domi.furnace.server.entity.PlayerData.enderItemsToNbt(p.enderChest().snapshot()));
        }
        extra.putCompound("recipeBook", p.recipeBook().save());
        extra.putString("Dimension", p.dimension());   // 바닐라 ServerPlayer.addAdditionalSaveData — 지금 레벨
        p.saveEnteredNether(extra);
        extra.putBoolean("seenCredits", p.seenCredits);
        p.saveTags(extra);
        p.savePersistentData(extra);
        p.saveShoulders(extra);
        p.saveFire(extra);
        p.saveAttributes(extra);
        p.saveMotion(extra);
        p.savePlayHistory(extra);
        final var advancements = statsToo ? p.advancements() : null;
        final var statsToSave = statsToo ? p.stats() : null;
        try {
            world.playerIo().execute(() -> {   // 읽기와 같은 직렬 실행기(UUID 별 저장→재접속 읽기 순서)
                try {
                    if (!org.domi.furnace.server.config.PaperSettings.current().disablePlayerSaving()) {   // Spigot players.disable-saving
                        org.domi.furnace.server.entity.PlayerData.saveSequenced(seq, world.worldDir(), p.uuid(),
                                sx, sy, sz, syaw, spitch, onGround, snapshot, extra);
                    }
                    if (written != null) written.complete(null);
                    if (statsToSave != null) statsToSave.save();
                    if (advancements != null) advancements.save();   // 바닐라 savePlayerData: 플레이어 NBT·통계·발전 과제
                } catch (RuntimeException e) {
                    log.error(Lang.t("net.player-save-failed", p.name()), e);
                    if (written != null) written.completeExceptionally(e);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            log.error(Lang.t("net.player-save-refused", p.name()));
            if (written != null) written.completeExceptionally(e);
        }
    }

    /** 접속 때 읽은 플레이어 데이터(RootVehicle 을 region 편입 때 태운다). 이벤트 루프 전용. */
    private org.domi.furnace.server.net.io.nbt.NbtCompound joinSavedRoot;

    /** 바닐라처럼 20틱(1초)마다 월드 시간을 보낸다 — 모든 플레이어가 같은 시계를 본다. */
    private void scheduleTimeUpdate(ChannelHandlerContext c) {
        c.executor().schedule(() -> {
            if (!c.channel().isActive() || switching) return;
            send(c, new SetTime(world.gameTime(), world.dayTime(), true));
            scheduleTimeUpdate(c);
        }, 1000, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    /** 자동저장 주기(autosave-ticks)마다 접속 중인 플레이어를 저장한다. 연결이 닫히면 멈춘다. */
    private void scheduleAutosave(ChannelHandlerContext c) {
        int rate = org.domi.furnace.server.config.PaperSettings.current().playerSaveRate();   // -1 = 청크 자동 저장 주기를 따른다
        int every = rate > 0 ? rate : world.autosaveTicks();
        long periodMs = Math.max(50L, (long) Math.min(every, Integer.MAX_VALUE / 100) * 50L);
        if (every == Integer.MAX_VALUE) return;   // 비활성(테스트 기본)
        autosaveTimer = c.executor().schedule(() -> {
            if (!c.channel().isActive() || switching) return;   // 설정 단계로 되돌리면 퇴장 저장이 마지막이다
            afterDeath(c, () -> { if (!switching) savePlayerSnapshot(); });
            Player p = player;   // 탈것(RootVehicle)은 주인 region 이 떠서 덧쓴다
            if (p != null) {
                var io = world.playerIo();
                var dir = world.worldDir();
                p.runOnOwner(() -> {
                    org.domi.furnace.server.entity.PlayerVehicleSave.autosave(p, io, dir);
                    org.domi.furnace.server.entity.PlayerPearlSave.autosave(p, io, dir);
                });
            }
            scheduleAutosave(c);
        }, periodMs, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    private void scheduleKeepAlive() {
        keepAliveStarted = true;
        keepAlive.onChange(() -> rearmKeepAlive(0));
        rearmKeepAlive(0);
    }

    /**
     * 다음 판정을 채널 이벤트 루프의 시계로 잡는다 — 전역 스레드가 오래 막혀도(무거운 명령 묶음·플러그인) keep-alive 는 제때 나가, 클라이언트가 30초 동안
     * 아무것도 못 받았다며 스스로 끊지 않는다. 시험의 수동 시계·이벤트 루프가 스스로 돌지 않는 시험 채널은 전역 스케줄러로 센다.
     * 바닐라 keepConnectionAlive 는 Util.getMillis() 로 잰다(벽시계) — /tick rate 가 낮아도 클라이언트가 시간 초과로 끊기지 않게.
     * Paper 는 틱마다 보지만 여기서는 식이 참이 되는 시각에 한 번 본다 — 플러그인이 값을 바꾸면 다시 잡으므로 결과가 같다.
     */
    private void rearmKeepAlive(long minDelayMs) {
        if (!keepAliveStarted || keepAliveKicking) return;
        int gen = keepAliveGen.incrementAndGet();
        long delay = Math.max(minDelayMs, keepAlive.delayToNextCheck(KeepAliveState.millis()));
        // 약한 참조: 열린 연결은 파이프라인이 이 처리기를 붙들고, 끊긴 연결은 최대 15초 남는 이 예약이 플레이어를 붙들지 않는다
        var self = new java.lang.ref.WeakReference<>(this);
        Runnable due = () -> {
            ConnectionHandler h = self.get();
            if (h != null) h.keepAliveDue(gen);
        };
        ChannelHandlerContext c = ctx;
        if (c != null && !(c.channel() instanceof io.netty.channel.embedded.EmbeddedChannel)
                && scheduler.global() instanceof org.domi.furnace.server.sched.GlobalThread g && !g.manualClock()) {
            try {
                c.channel().eventLoop().schedule(due, delay, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // 이벤트 루프가 닫혔다 — 연결도 끝났다
            }
        } else {
            org.domi.furnace.server.sched.GlobalThread.executeAfterMillis(scheduler.global(), due, delay);
        }
    }

    private void keepAliveDue(int gen) {
        ChannelHandlerContext c = ctx;
        if (c == null || !c.channel().isActive() || keepAliveGen.get() != gen) return;
        onLoop(c, () -> { if (keepAliveGen.get() == gen) checkKeepAlive(); });
    }

    /** Paper keepConnectionAlive: 15초가 지났으면 기다리는 중일 때 한도(기본 30초)를 넘으면 끊고, 아니면 새 것을 보낸다. */
    private void checkKeepAlive() {
        long now = KeepAliveState.millis();
        long elapsed = now - keepAlive.time();
        if (elapsed >= KeepAliveState.INTERVAL_MS) {
            if (keepAlive.pending() || keepAlive.closed()) {
                if (quitReason.get() != null) return;   // 끊김 처리가 이미 됐다(processedDisconnect)
                if (keepAlive.pending() ? elapsed >= KeepAliveState.LIMIT_MS : now - keepAlive.closedTime() >= KeepAliveState.INTERVAL_MS) {
                    log.info(Lang.t("net.keepalive-timeout", playerName));
                    // Paper 는 PlayerKickEvent(TIMEOUT)를 내고, 플러그인이 취소하면 다음 틱에 다시 검사한다
                    keepAliveKicking = true;
                    kickWithCause(ctx, Text.translatable("disconnect.timeout"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.TIMEOUT,
                            org.domi.furnace.api.net.QuitReason.TIMED_OUT, () -> {
                                keepAliveKicking = false;
                                rearmKeepAlive(50);
                            });
                    return;
                }
            } else {
                keepAlive.sent(now);
                send(ctx, new KeepAliveClientbound(now));
            }
        }
        rearmKeepAlive(0);
    }

    /** 응답 패킷 전송: [VarInt id][body] 프레임으로 인코딩 → FrameEncoder가 길이 prefix. */
    void send(ChannelHandlerContext ctx, Packet packet) {
        // 이 연결에 직접 쓰는 패킷(접속 직후 스폰 청크·차원 이동·보더 초기화 …)도 플레이어별 층(가상 블록·바이옴·개인 보더·변장)을 거친다 —
        // Player.send 로 나가는 것과 같은 ViewRewriter 이고, 차원 이름도 여기서 LoginPlay·Respawn 을 지나며 알게 된다.
        Player view = player != null ? player : joining;
        if (view != null) view.observeOutgoing(packet);
        if (mainRunner == Thread.currentThread()) {   // 전역 스레드가 맡은 동안: 인코딩·쓰기는 이벤트 루프에서, 부른 순서대로(Player.send 와 같은 대기열)
            try {
                ctx.executor().execute(() -> sendNow(ctx, view, packet));
            } catch (java.util.concurrent.RejectedExecutionException closed) {
                // 닫힌 루프(서버 종료) — 보낼 곳이 없다
            }
            return;
        }
        sendNow(ctx, view, packet);
    }

    private void sendNow(ChannelHandlerContext ctx, Player view, Packet packet) {
        if (view != null) {
            Object out = view.viewRewriter().rewrite(view, packet);
            if (out != packet) {
                if (out instanceof Packet[] many) {
                    for (Packet one : many) write(ctx, one);
                } else if (out instanceof Packet one) {
                    write(ctx, one);
                }
                scheduleFlush(ctx);
                return;
            }
        }
        write(ctx, packet);
        scheduleFlush(ctx);
    }

    private void write(ChannelHandlerContext ctx, Packet packet) {
        if (awaitingConfigAck) return;   // 클라이언트는 설정 단계로 넘어간다 — 늦게 온 play 패킷은 버린다
        Object msg = org.domi.furnace.server.net.io.SharedChunkFrames.encode(ctx.channel(), packet);
        if (msg == null) return;   // 플러그인 패킷 리스너가 취소
        ctx.write(msg);
    }

    // 같은 이벤트 루프 순간에 쌓인 패킷(접속 직후 스폰 청크 수백 개 등)은 시스템 호출 한 번으로 내보낸다.
    // 쓰기 순서는 그대로고, 플래그는 이벤트 루프 스레드에서만 만진다(Player.send 와 같은 방식).
    private boolean flushPending;

    /** 접속 처리 중인(아직 player 에 넣기 전) 플레이어 — LoginPlay 가 나갈 때부터 ViewRewriter 가 차원을 알게 한다. */
    private Player joining;

    private void scheduleFlush(ChannelHandlerContext ctx) {
        if (flushPending) return;
        flushPending = true;
        ctx.executor().execute(() -> {
            flushPending = false;
            ctx.flush();
        });
    }

    /** 밀린 쓰기를 먼저 내보낸 뒤 닫는다 — 닫으면 flush 안 된 쓰기는 버려지기 때문이다. */
    private void closeFlushed(ChannelHandlerContext ctx) {
        markQuit(org.domi.furnace.api.net.QuitReason.ERRONEOUS_STATE);   // 사유 없이 닫는 곳은 잘못된 패킷·상태뿐이다
        ctx.flush();
        ctx.close();
    }

    /** 서버 종료: 이벤트 루프에서 현재 단계에 맞는 Disconnect로 사유를 알리고 닫는다. */
    void kickForShutdown() {
        ChannelHandlerContext c = this.ctx;
        if (c == null) return;
        onLoop(c, () -> kick(c, org.domi.furnace.server.config.PaperSettings.current().shutdownText(),
                org.domi.furnace.api.net.QuitReason.SERVER_SHUTDOWN));
    }

    // ------------------------------------------------------------------ 끊긴 이유(QuitReason)

    private final java.util.concurrent.atomic.AtomicReference<org.domi.furnace.api.net.QuitReason> quitReason = new java.util.concurrent.atomic.AtomicReference<>();

    /** 끊는 이유를 남긴다. 처음 남긴 것만 남는다(킥 패킷을 보낸 뒤 닫는 흐름이 그 이유를 덮어쓰지 않게). */
    void markQuit(org.domi.furnace.api.net.QuitReason r) { quitReason.compareAndSet(null, r); }

    /** 끊긴 뒤의 최종 이유: 서버가 남긴 이유가 있으면 그것, 없으면 사유 있는 킥이었는지(Player.kick) 보고, 아니면 클라이언트가 스스로 나간 것. */
    org.domi.furnace.api.net.QuitReason finalQuitReason() {
        Player p = player;
        quitReason.compareAndSet(null, p != null && p.kickReason() != null
                ? org.domi.furnace.api.net.QuitReason.KICKED : org.domi.furnace.api.net.QuitReason.DISCONNECTED);
        return quitReason.get();
    }

    /** 플러그인 PlayerConnection.quitReason: 연결이 끊기기 전에는 null. */
    org.domi.furnace.api.net.QuitReason quitReasonOrNull() { return isChannelOpen() ? null : finalQuitReason(); }

    // ------------------------------------------------------------------ 구성·플레이 중 플러그인이 주고받기(PlayerConnection 의 sendResourcePack·쿠키·transfer)

    /** 플러그인이 보낸 리소스 팩 한 개를 기다리는 중. */
    private record PendingPack(java.util.concurrent.CompletableFuture<org.domi.furnace.api.net.ResourcePackStatus> future, boolean required) { }

    private final java.util.concurrent.ConcurrentHashMap<UUID, PendingPack> pluginPacks = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<byte[]>> pendingCookies = new java.util.concurrent.ConcurrentHashMap<>();
    private boolean lastPackResponseWasPlugin;     // 방금 읽은 팩 응답이 플러그인 팩의 것(서버 리소스 팩 대기에 쓰지 않는다) — 이벤트 루프 전용
    private final Object configureLock = new Object();
    private Thread configureThread;                // AsyncPlayerConfigureEvent 를 돌리는 중인 스레드(끊기면 깨운다)
    private boolean configureWaitersClosed;        // 연결이 끊겼다 — 더 돌리지 않는다

    private static final java.util.regex.Pattern COOKIE_KEY = java.util.regex.Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    /** 응답이 netty 스레드가 아니라 플러그인 실행기에서 완료되게 한다(thenApply 같은 후속 처리가 이벤트 루프를 막지 않게). 실행기가 닫혔으면 직접. */
    private <T> void completeAsync(java.util.concurrent.CompletableFuture<T> f, T value, Throwable error) {
        Runnable r = () -> { if (error != null) f.completeExceptionally(error); else f.complete(value); };
        var core = login.core;
        if (core != null) {
            try {
                core.plugins().asyncExecutor().execute(r);
                return;
            } catch (java.util.concurrent.RejectedExecutionException closed) {
                // 종료 중 — 아래에서 직접
            }
        }
        r.run();
    }

    /** 연결이 끊겼다: 기다리던 Future 를 ConnectionClosedException 으로 끝내고, 구성 이벤트 처리기가 블로킹 중이면 인터럽트로 깨운다. */
    private void releaseWaiters() {
        var closed = new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed");
        for (var e : pluginPacks.entrySet()) {
            if (pluginPacks.remove(e.getKey(), e.getValue())) completeAsync(e.getValue().future(), null, closed);
        }
        for (var e : loginQueries.entrySet()) {
            if (loginQueries.remove(e.getKey(), e.getValue())) completeAsync(e.getValue(), null, closed);
        }
        for (var e : pendingCookies.entrySet()) {
            if (pendingCookies.remove(e.getKey(), e.getValue())) completeAsync(e.getValue(), null, closed);
        }
        Thread running;
        synchronized (configureLock) {
            configureWaitersClosed = true;
            running = configureThread;
        }
        if (running != null) {
            // 위에서 끝낸 Future 를 기다리던 처리기는 스스로 돌아온다. 그래도 남아 있는(다른 일로 블로킹 중인) 처리기만 유예 뒤에 인터럽트로 깨운다
            io.netty.util.concurrent.GlobalEventExecutor.INSTANCE.schedule(() -> {
                synchronized (configureLock) {
                    if (configureThread == running) running.interrupt();
                }
            }, CONFIGURE_INTERRUPT_GRACE_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    /** 연결이 끊긴 뒤 구성 이벤트 처리기가 안 돌아오면 인터럽트를 거는 유예(밀리초). */
    static final long CONFIGURE_INTERRUPT_GRACE_MS = 1000;

    /** 구성·플레이 중 패킷을 보낼 수 있는가: 구성 단계는 구성 끝(Finish)을 보내기 전까지만. 이벤트 루프에서 확인한다. */
    private boolean canSendDuringConfigurationOrPlay() {
        return state == ConnectionState.PLAY || (state == ConnectionState.CONFIGURATION && !finishConfigSent);
    }

    private static <T> java.util.concurrent.CompletableFuture<T> notAllowed(String what) {
        return java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException(what));
    }

    private boolean eventLoopRun(ChannelHandlerContext c, Runnable r) {
        try {
            onLoop(c, r);
            return true;
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            return false;
        }
    }

    java.util.concurrent.CompletableFuture<org.domi.furnace.api.net.ResourcePackStatus> apiSendResourcePack(org.domi.furnace.api.net.ResourcePack pack) {
        java.util.Objects.requireNonNull(pack, "pack");
        ChannelHandlerContext c = this.ctx;
        if (c == null || !c.channel().isActive()) return java.util.concurrent.CompletableFuture.failedFuture(new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed"));
        ConnectionState st = state;
        if (st != ConnectionState.CONFIGURATION && st != ConnectionState.PLAY) return notAllowed("A resource pack can only be sent in the configuration or play stage: " + st);
        var fresh = new PendingPack(new java.util.concurrent.CompletableFuture<>(), pack.required());
        PendingPack prev = pluginPacks.putIfAbsent(pack.id(), fresh);
        if (prev != null) return prev.future();
        Runnable send = () -> {
            if (!c.channel().isActive() || !canSendDuringConfigurationOrPlay()) {
                pluginPacks.remove(pack.id(), fresh);
                fresh.future().completeExceptionally(c.channel().isActive()
                        ? new IllegalStateException("resource packs cannot be sent in this state: " + state)
                        : new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed"));
                return;
            }
            send(c, new org.domi.furnace.server.net.protocol.play.ResourcePackPush(pack.id(), pack.url(), pack.hash(), pack.required(), pack.prompt(), state == ConnectionState.PLAY));
        };
        if (!eventLoopRun(c, send)) {
            pluginPacks.remove(pack.id(), fresh);
            fresh.future().completeExceptionally(new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed"));
        }
        return fresh.future();
    }

    void apiRemoveResourcePack(UUID id) {
        ChannelHandlerContext c = this.ctx;
        if (c == null || !c.channel().isActive()) return;
        requireConfigurationOrPlay();
        eventLoopRun(c, () -> {
            if (!c.channel().isActive() || !canSendDuringConfigurationOrPlay()) return;
            if (id != null) {
                PendingPack pp = pluginPacks.remove(id);
                if (pp != null) completeAsync(pp.future(), org.domi.furnace.api.net.ResourcePackStatus.DISCARDED, null);   // 바닐라 클라이언트는 뺀 팩에 DISCARDED 로 답한다
            } else {
                for (var e : pluginPacks.entrySet()) {
                    if (pluginPacks.remove(e.getKey(), e.getValue())) completeAsync(e.getValue().future(), org.domi.furnace.api.net.ResourcePackStatus.DISCARDED, null);
                }
            }
            send(c, new ResourcePackPop(id, state == ConnectionState.PLAY));
        });
    }

    private void requireConfigurationOrPlay() {
        ConnectionState st = state;
        if (st != ConnectionState.CONFIGURATION && st != ConnectionState.PLAY) throw new IllegalStateException("only usable in the configuration and play states: " + st);
    }

    private static String checkCookieKey(String key) {
        java.util.Objects.requireNonNull(key, "key");
        if (key.length() > 32767 || !COOKIE_KEY.matcher(key).matches()) throw new IllegalArgumentException("a cookie key must look like namespace:path: " + key);
        return key;
    }

    java.util.concurrent.CompletableFuture<java.util.Optional<byte[]>> apiLoginQuery(String channel, byte[] data) {
        java.util.Objects.requireNonNull(channel, "channel");
        if (channel.length() > 32767 || !COOKIE_KEY.matcher(channel).matches()) throw new IllegalArgumentException("a login query channel must look like namespace:path: " + channel);
        byte[] payload = java.util.Objects.requireNonNull(data, "data").clone();
        if (payload.length > 1_048_576) throw new IllegalArgumentException("login query data is larger than 1048576 bytes: " + payload.length);
        ChannelHandlerContext c = this.ctx;
        if (c == null || !c.channel().isActive()) return java.util.concurrent.CompletableFuture.failedFuture(new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed"));
        if (state != ConnectionState.LOGIN || playerName == null) return notAllowed("A login query can only be used during login, after the client sent its name: " + state);
        var fresh = new java.util.concurrent.CompletableFuture<java.util.Optional<byte[]>>();
        int id;
        do id = java.util.concurrent.ThreadLocalRandom.current().nextInt(); while (id == velocityMessageId || loginQueries.putIfAbsent(id, fresh) != null);
        int queryId = id;
        if (!eventLoopRun(c, () -> {
            if (!c.channel().isActive() || state != ConnectionState.LOGIN) {
                loginQueries.remove(queryId, fresh);
                fresh.completeExceptionally(new org.domi.furnace.api.net.ConnectionClosedException("the login is over"));
                return;
            }
            send(c, new org.domi.furnace.server.net.protocol.login.LoginPluginRequest(queryId, channel, payload));
        })) {
            loginQueries.remove(queryId, fresh);
            fresh.completeExceptionally(new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed"));
        }
        return fresh;
    }

    java.util.concurrent.CompletableFuture<byte[]> apiRequestCookie(String key) {
        checkCookieKey(key);
        ChannelHandlerContext c = this.ctx;
        if (c == null || !c.channel().isActive()) return java.util.concurrent.CompletableFuture.failedFuture(new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed"));
        boolean inLogin = admitting && state == ConnectionState.LOGIN;
        if (!inLogin && state != ConnectionState.CONFIGURATION && state != ConnectionState.PLAY) return notAllowed("A cookie request can only be used in the configuration and play stages: " + state);
        var fresh = new java.util.concurrent.CompletableFuture<byte[]>();
        var prev = pendingCookies.putIfAbsent(key, fresh);
        if (prev != null) return prev;
        if (!eventLoopRun(c, () -> {
            if (!c.channel().isActive() || !inLogin && !canSendDuringConfigurationOrPlay()) {
                pendingCookies.remove(key, fresh);
                fresh.completeExceptionally(c.channel().isActive() ? new IllegalStateException("cookies cannot be requested in this state: " + state)
                        : new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed"));
                return;
            }
            send(c, switch (state) {
                case PLAY -> new org.domi.furnace.server.net.protocol.play.PlayCookieRequest(key);
                case LOGIN -> new org.domi.furnace.server.net.protocol.login.LoginCookieRequest(key);
                default -> new CookieRequest(key);
            });
        })) {
            pendingCookies.remove(key, fresh);
            fresh.completeExceptionally(new org.domi.furnace.api.net.ConnectionClosedException("the connection is closed"));
        }
        return fresh;
    }

    void apiStoreCookie(String key, byte[] value) {
        checkCookieKey(key);
        var pkt = new StoreCookie(key, java.util.Objects.requireNonNull(value, "value").clone());
        ChannelHandlerContext c = this.ctx;
        if (c == null || !c.channel().isActive()) return;
        requireConfigurationOrPlay();   // Paper CraftPlayer#storeCookie: 구성·플레이 단계만
        eventLoopRun(c, () -> {
            if (c.channel().isActive() && canSendDuringConfigurationOrPlay()) send(c, state == ConnectionState.PLAY ? new org.domi.furnace.server.net.protocol.play.PlayStoreCookie(pkt.key(), pkt.payload()) : pkt);
        });
    }

    void apiTransfer(String host, int port) {
        java.util.Objects.requireNonNull(host, "host");
        if (port < 0 || port > 65535) throw new IllegalArgumentException("port: " + port);
        ChannelHandlerContext c = this.ctx;
        if (c == null || !c.channel().isActive()) return;
        requireConfigurationOrPlay();
        eventLoopRun(c, () -> {
            if (!c.channel().isActive() || !canSendDuringConfigurationOrPlay()) return;
            send(c, state == ConnectionState.PLAY ? new org.domi.furnace.server.net.protocol.play.Transfer(host, port) : new ConfigTransfer(host, port));
        });
    }

    /** 구성 cookie_response(0x01): 키 + Optional<바이트 배열>(바닐라 상한 5120). 요청한 적 없는 응답은 버리고 거짓. */
    private boolean handleCookieResponse(ChannelHandlerContext ctx, ByteBuf frame) {
        String key = Types.readString(frame, 32767);
        byte[] payload = null;
        if (frame.readBoolean()) {
            int n = Types.readVarInt(frame);
            if (n < 0 || n > StoreCookie.MAX_PAYLOAD || n > frame.readableBytes()) { closeFlushed(ctx); return true; }
            payload = new byte[n];
            frame.readBytes(payload);
        }
        var f = pendingCookies.remove(key);
        if (f == null) {
            log.debug("요청하지 않은 쿠키 응답 무시: {} ({})", key, playerName);
            return false;
        }
        completeAsync(f, payload, null);
        return true;
    }

    // ------------------------------------------------------------------ ConnectionInfo(플러그인 PlayerConnection) 용

    boolean isChannelOpen() {
        ChannelHandlerContext c = this.ctx;
        return c != null && c.channel().isActive();
    }

    ConnectionState connectionState() { return state; }

    java.net.InetSocketAddress apiAddress() {
        java.net.InetSocketAddress f = forwardedAddress;
        if (f != null) return f;
        ChannelHandlerContext c = this.ctx;
        return c != null && c.channel().remoteAddress() instanceof java.net.InetSocketAddress isa ? isa : null;
    }

    String clientBrandValue() { return clientBrand; }

    String clientLocaleValue() { return clientLocale; }

    /** 플러그인 PlayerConnection.disconnect: 플레이 중이면 Player.kick(PlayerKickEvent), 그 전이면 단계에 맞는 끊기 패킷. */
    void disconnectFromApi(Text reason) {
        ChannelHandlerContext c = this.ctx;
        if (c == null || !c.channel().isActive()) return;
        Player p = player;
        if (p != null) {
            p.kick(new Disconnect(reason), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.PLUGIN);
            return;
        }
        try {
            onLoop(c, () -> {
                if (!c.channel().isActive()) return;
                if (player != null) { player.kick(new Disconnect(reason), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.PLUGIN); return; }
                disconnect(c, reason);
            });
        } catch (java.util.concurrent.RejectedExecutionException closed) {
            // 이벤트루프가 끝났다 — 이미 닫히는 중
        }
    }

    /** 바닐라 StringUtil.isValidPlayerName: 길이 1..16, 문자 코드 33..126만. */
    static boolean isValidPlayerName(String name) {
        if (name == null || name.isEmpty() || name.length() > 16) return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c <= 32 || c >= 127) return false;
        }
        return true;
    }

    /** 현재 단계에 맞는 Disconnect 패킷으로 사유를 알리고 연결을 닫는다. 사유를 보낼 수 없는 단계면 그냥 닫는다. */
    void kick(ChannelHandlerContext ctx, String reason) {
        kick(ctx, Text.text(reason));
    }

    void kick(ChannelHandlerContext ctx, Text reason) {
        kick(ctx, reason, org.domi.furnace.api.net.QuitReason.KICKED);
    }

    /** 끊는 이유(QuitReason)를 함께 남기는 kick — 처음 남긴 이유가 이긴다(markQuit). */
    void kick(ChannelHandlerContext ctx, Text reason, org.domi.furnace.api.net.QuitReason why) {
        if (handedOver && !onConnectionThread()) {   // 전역 스레드가 접속·퇴장을 하는 중(읽기 시간 초과·속도 제한 등) — 돌려받은 뒤에
            onLoop(ctx, () -> kick(ctx, reason, why));
            return;
        }
        if (closing) return;   // 이미 사유를 보내는 중(바닐라 Double fault 는 사유 없이 닫는다 — 여기선 첫 사유가 나가도록 둔다)
        if (awaitingConfigAck) {   // 어느 단계의 사유 패킷인지 알 수 없는 사이 — 사유 없이 닫는다
            closing = true;
            markQuit(why);
            closeFlushed(ctx);
            return;
        }
        closing = true;
        ctx.channel().config().setAutoRead(false);
        markQuit(why);
        kickReason = reason;
        Packet pkt = switch (state) {
            case LOGIN -> new LoginDisconnect(reason);
            case CONFIGURATION -> new ConfigDisconnect(reason);
            case PLAY -> new Disconnect(reason);
            default -> null;
        };
        if (pkt == null) { closeFlushed(ctx); return; }
        // 다른 패킷처럼 플러그인 패킷 리스너·처리기를 거친다(play 단계에만 붙어 있다). 버려도 내보내기는 그대로다(사유 없이 닫힌다)
        Object msg = org.domi.furnace.server.net.io.SharedChunkFrames.encode(ctx.channel(), pkt);
        if (msg == null) { closeFlushed(ctx); return; }
        ctx.writeAndFlush(msg).addListener(io.netty.channel.ChannelFutureListener.CLOSE);
    }

    /**
     * 플레이 단계에서 Paper 가 PlayerKickEvent(원인)로 내는 끊기. 전역 스레드에서 이벤트를 내고, 플러그인이 취소하면 끊지 않는다(Paper 와 같다).
     * 플레이어가 없거나 플레이 단계가 아니면(구성·로그인) 이벤트 없이 지금처럼 바로 끊는다.
     */
    private void kickWithCause(ChannelHandlerContext ctx, Text reason, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause,
                               org.domi.furnace.api.net.QuitReason why) {
        kickWithCause(ctx, reason, cause, why, null);
    }

    private void kickWithCause(ChannelHandlerContext ctx, Text reason, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause,
                               org.domi.furnace.api.net.QuitReason why, Runnable onCancelled) {
        Player p = player;
        if (state != ConnectionState.PLAY || p == null || p.isDisconnected() || login == null || login.core == null) {
            kick(ctx, reason, why);
            return;
        }
        if (why != org.domi.furnace.api.net.QuitReason.KICKED) markQuit(why);
        login.core.kickOnGlobal(p, reason, cause, () -> {
            quitReason.compareAndSet(why, null);
            if (onCancelled != null) onCancelled.run();
        });   // 취소되면 남겨 둔 이유도 되돌린다
    }

    private void kickWithCause(ChannelHandlerContext ctx, Text reason, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause) {
        kickWithCause(ctx, reason, cause, org.domi.furnace.api.net.QuitReason.KICKED);
    }

    private java.util.List<Player> duplicateSessions(java.util.UUID uuid) {
        java.util.List<Player> out = new java.util.ArrayList<>();
        for (Player other : world.onlinePlayers()) {
            if (other != player && !other.isDisconnected() && uuid.equals(other.uuid())) out.add(other);
        }
        return out;
    }

    /**
     * 같은 UUID로 이미 접속 중인 세션을 바닐라·Paper 처럼 끊고 로그인을 잇는다. PlayerKickEvent(DUPLICATE_LOGIN)는 Paper 처럼 전역 스레드에서 내며,
     * 플러그인이 취소해 옛 세션이 남으면 새 연결은 같은 계정 이중 접속이 되지 않도록 로그인을 마치지 않고 끊는다
     * (Paper 는 옛 세션이 나갈 때까지 기다리다 로그인 시간 초과로 끝난다 — 여기서는 같은 문구로 바로 끝낸다).
     */
    private void kickDuplicatesThen(ChannelHandlerContext ctx, java.util.List<Player> dupes, Runnable next) {
        Runnable kickAll = () -> {
            boolean allKicked = true;
            for (Player other : dupes) {
                if (other.isDisconnected()) continue;
                if (!other.kick(new Disconnect(Text.translatable("multiplayer.disconnect.duplicate_login")),
                        org.domi.furnace.api.event.player.PlayerKickEvent.Cause.DUPLICATE_LOGIN)) allKicked = false;
            }
            final boolean ok = allKicked;
            onLoop(ctx, () -> {
                if (closing || !ctx.channel().isActive()) return;
                if (ok) awaitDuplicatesGone(ctx, dupes, next, System.nanoTime() + DUPLICATE_WAIT_NANOS);
                else disconnect(ctx, Text.translatable("multiplayer.disconnect.slow_login"));
            });
        };
        var global = login.core != null ? login.core.scheduler().global() : null;
        if (global == null) { kickAll.run(); return; }
        try {
            global.execute(kickAll);
        } catch (java.util.concurrent.RejectedExecutionException closing) {
            disconnect(ctx, org.domi.furnace.server.config.PaperSettings.current().shutdownText());
        }
    }

    /**
     * 옛 세션이 나가길 기다리는 한도(바닐라 로그인 시간 초과 600틱 = 30초). 연결 단계 시한(stateDeadline, 로그인 단계 30초)과 같은 값이라
     * 그쪽이 먼저 끊으면 slow_login 사유는 같고, 이 한도는 시한이 풀린 뒤에도 무한정 기다리지 않게 하는 안전장치다.
     */
    private static final long DUPLICATE_WAIT_NANOS = 30_000_000_000L;

    /**
     * 바닐라 WAITING_FOR_DUPE_DISCONNECT: 쫓아낸 옛 플레이어가 월드에서 완전히 빠질 때까지(퇴장 이벤트·접속자 목록 정리·저장 예약이 끝날 때까지)
     * 새 접속의 로그인을 마치지 않고 기다린다. 한도 안에 안 나가면 로그인 시간 초과로 끊는다.
     */
    private void awaitDuplicatesGone(ChannelHandlerContext ctx, java.util.List<Player> dupes, Runnable next, long deadline) {
        if (closing || !ctx.channel().isActive()) return;
        boolean gone = true;
        for (Player other : dupes) {
            if (!other.isDisconnected() || world.onlinePlayers().contains(other)) { gone = false; break; }
        }
        if (gone) { next.run(); return; }
        if (System.nanoTime() - deadline >= 0) { disconnect(ctx, Text.translatable("multiplayer.disconnect.slow_login")); return; }
        ctx.executor().schedule(() -> awaitDuplicatesGone(ctx, dupes, next, deadline), 10, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    void state(ConnectionState newState) {
        this.state = newState;
        ChannelHandlerContext c = this.ctx;
        if (c != null && newState != frameLimitState) applyStateLimits(c);   // 시험용: 단계 제한도 새 단계 것으로
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        if (cause instanceof io.netty.handler.timeout.ReadTimeoutException) {
            log.debug("읽기 타임아웃, 종료: {}", playerName);   // 정상적인 유휴 정리 — 경고 로그 대상 아님
            kick(ctx, Text.translatable("disconnect.timeout"), org.domi.furnace.api.net.QuitReason.TIMED_OUT);
            return;
        }
        log.warn(Lang.t("net.connection-error", cause.toString()));
        if (!ctx.channel().isActive()) { closeFlushed(ctx); return; }
        // 바닐라 Connection.exceptionCaught: 그 밖의 예외는 "Internal Exception: …" 사유를 단계에 맞는 Disconnect 로 보내고 닫는다.
        internalException(ctx, cause);
    }

    /** 바닐라 disconnect.genericReason("Internal Exception: " + 예외) 로 끊는다(상태·핸드셰이크 단계는 보낼 패킷이 없어 그냥 닫힌다). */
    private void internalException(ChannelHandlerContext ctx, Throwable cause) {
        Text reason = Text.translatable("disconnect.genericReason", "Internal Exception: " + cause);
        if (state == ConnectionState.LOGIN) log.info("Disconnecting {}: {}", playerName != null ? playerName + " (" + loggableAddress(ctx) + ")" : loggableAddress(ctx), reason.getString());
        kick(ctx, reason, org.domi.furnace.api.net.QuitReason.ERRONEOUS_STATE);
    }

    private static final int MAX_CLICK_CHANGED_SLOTS = 128;
    private static final int MAX_STACK_COUNT = 99;

    /** 클라이언트가 보낸 아이템이 서버가 저장·재전송해도 안전한가(빈 스택은 허용). */
    private boolean validStack(ItemStack s) {
        if (s == null || s.isEmpty()) return s == null || s.count() == 0 || s.itemId() == 0;
        if (s.count() < 1 || s.count() > MAX_STACK_COUNT) return false;
        if (!world.isValidItem(s.itemId())) return false;
        // 바닐라 handleSetCreativeModeSlot: 최대 스택 크기를 넘는 아이템은 조용히 무시
        if (org.domi.furnace.server.item.ItemContext.installed() && s.count() > org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(s)) return false;
        return true;
    }

    /** 아이템 스택(바닐라 ItemStack.OPTIONAL_STREAM_CODEC) — 컴포넌트 패치까지 정확히 읽는다. */
    private ItemStack readSlot(ByteBuf frame) {
        ItemStack s = org.domi.furnace.server.item.ItemStackCodecs.readFromClient(frame);
        ItemValidation.check(s, limits());   // item-validation 상한(기본 꺼짐 = 바닐라)
        return s;
    }

    /** custom_click_action: 이름, 길이가 앞에 붙은(64KiB 까지) NBT(없으면 END). 글자·대화창의 "custom" 누름 — 바닐라 서버는 기록만 하고, 플러그인에는 알린다. */
    private void readCustomClickAction(ByteBuf frame) {
        String id = Types.readString(frame, 32767);
        int length = Types.readVarInt(frame);
        if (length < 0 || length > 65536 || length > frame.readableBytes()) throw new org.domi.furnace.server.item.CodecException("Buffer size " + length + " is larger than allowed limit of 65536");
        byte[] payload = new byte[length];
        frame.readBytes(payload);
        Object tag = org.domi.furnace.server.net.io.nbt.NbtIo.readUnnamed(payload);
        log.debug("Received custom click action {} with payload {}", id, tag);
        Player p = player;
        if (p != null && login.core != null) login.core.gameEvents().customClick(p, id, tag);
    }

    /** 크리에이티브 칸의 아이템(바닐라 ItemStack.OPTIONAL_UNTRUSTED_STREAM_CODEC) — 컴포넌트 값마다 길이가 앞에 붙는다. */
    private ItemStack readUntrustedSlot(ByteBuf frame) {
        ItemStack s = org.domi.furnace.server.item.ItemStackCodecs.readUntrusted(frame);
        ItemValidation.check(s, limits());
        return s;
    }

    /** 바닐라처럼 패킷 디코드 실패는 연결을 끊는다(클라이언트 화면: 네트워크 프로토콜 오류). */
    private void protocolError(ChannelHandlerContext ctx, String packet, RuntimeException e) {
        log.warn(Lang.t("net.packet-decode-failed", packet, e.toString()));
        internalException(ctx, e);
    }

    /**
     * 바닐라 handleSetCreativeModeSlot: 자리(x·y·z)가 든 block_entity_data 를 실은 아이템(컨트롤+가운데 클릭)에는 그 칸 블록 엔티티의 서버 값을 싣는다.
     * 클라이언트는 상자 속처럼 서버만 아는 값을 모른다. 이 region 에 없는 칸이면 보낸 그대로 둔다(집은 블록은 손이 닿는 곳이라 같은 region 이다).
     */
    private static ItemStack withServerBlockData(org.domi.furnace.server.world.Region region, org.domi.furnace.server.ServerCore core, Player p, ItemStack sent) {
        if (!(org.domi.furnace.server.item.ItemTools.component(sent, "minecraft:block_entity_data") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound data)
                || !data.contains("x") || !data.contains("y") || !data.contains("z")) return sent;
        if (core != null) {   // Paper: 권한 플러그인이 minecraft.nbt.copy 를 뺏은 플레이어는 보낸 그대로
            var handle = core.plugins().player(p);
            if (handle.isPermissionSet("minecraft.nbt.copy") && !handle.hasPermission("minecraft.nbt.copy")) return sent;
        }
        var pos = new org.domi.furnace.server.block.Pos(data.getInt("x"), data.getInt("y"), data.getInt("z"));
        double dx = p.x() - pos.x(), dy = p.y() - pos.y(), dz = p.z() - pos.z();
        if (dx * dx + dy * dy + dz * dz >= 1024.0 || !region.level().hasChunkAt(pos)) return sent;
        return region.level().getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.BlockEntity be ? be.saveToItem(sent) : sent;
    }

    /** 용기를 열 때 region 스레드에서 정한 것: 주 블록 엔티티·(더블 상자의) 둘째·제목. */
    private record OpenSpec(org.domi.furnace.server.block.entity.ContainerBlockEntity first,
            org.domi.furnace.server.block.entity.ContainerBlockEntity second,
            org.domi.furnace.server.block.entity.EnderChestBlockEntity ender, Text title,
            org.domi.furnace.server.block.entity.LecternBlockEntity lectern,
            org.domi.furnace.server.block.entity.BeaconBlockEntity beacon) { }

    /**
     * 용기를 클릭했을 때 화면 열기(ServerPlayer.openMenu(getMenuProvider)): 그 블록의 region 스레드에서 블록 엔티티(와 더블 상자의 짝)를 찾고
     * 열지 않은 전리품을 채운 뒤, 같은 region 작업 안에서 열려 있던 창을 닫고 → 번호를 올리고 → 메뉴를 만들어 open_screen → 첫 container_set_content.
     * 메뉴 생성(제작기 결과 미리보기)과 첫 내용은 블록 엔티티를 읽으므로 이벤트 루프가 아니라 소유 region 에서 한다(틱 도중의 반쯤 바뀐 칸을 보내지 않게).
     */
    private void openContainer(int x, int y, int z) { openContainer(x, y, z, null); }

    /** heldAtUse: 누를 때의 주 손(null 이면 지금 손). */
    private void openContainer(int x, int y, int z, ItemStack heldAtUse) { openContainer(x, y, z, heldAtUse, false); }

    /** byPlugin: 플러그인이 연 창 — 잠금·막힘·거리를 보지 않는다(Paper openInventory). */
    private void openContainer(int x, int y, int z, ItemStack heldAtUse, boolean byPlugin) {
        Player p = player;
        if (p == null) return;
        world.submitAtChunk(ChunkPos.ofBlock(x, z), region -> {
            OpenSpec spec = resolveOpenSpec(region, p, new org.domi.furnace.server.block.Pos(x, y, z), heldAtUse, byPlugin);
            if (spec != null) org.domi.furnace.server.world.MenuBlockContext.runIn(region, () -> openResolved(p, spec, x, y, z, byPlugin));
            return null;
        });
    }

    /** openContainer 의 뒷부분 — 블록의 region 스레드, MenuBlockContext 안. 패킷은 menus.out(p.send) 으로 이 순서대로 나간다. */
    private void openResolved(Player p, OpenSpec spec, int x, int y, int z, boolean byPlugin) {
        try (var menuHeld = p.menuLock().hold()) {
            if (p.hasOpenContainer()) closeContainer(p, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
            int containerId = p.nextContainerCounter();
            int[] bp = {x, y, z};
            var inventory = p.inventoryMenu().inventoryContainer();
            org.domi.furnace.server.menu.AbstractContainerMenu menu;
            var f = spec.first();
            if (spec.beacon() != null) {
                menu = new org.domi.furnace.server.menu.BeaconMenu(containerId, inventory, spec.beacon(), bp, new org.domi.furnace.server.menu.BlockAccess() {
                    @Override public boolean stillBlock() {
                        var region = org.domi.furnace.server.world.MenuBlockContext.current();
                        return region == null || "minecraft:beacon".equals(world.blockRegistry().nameOf(region.getBlock(bp[0], bp[1], bp[2])));
                    }

                    @Override public long gameTime() { return 0L; }

                    @Override public void playSound(String sound) { }
                });
            } else if (spec.lectern() != null) {
                menu = new org.domi.furnace.server.menu.LecternMenu(containerId, new org.domi.furnace.server.world.LecternContainer(spec.lectern()), bp);
            } else if (spec.ender() != null) {   // 엔더 상자: 이 플레이어의 엔더 인벤토리(엔더 상자 블록이 여는 수·소리를 센다)
                var c = new org.domi.furnace.server.world.EnderChestContainer(p.enderChest(), spec.ender(), world::runAt);
                p.setEnderChestViewOwner(p);
                menu = new org.domi.furnace.server.menu.EnderChestMenu(containerId, inventory, c, bp, menus);
            } else if (spec.second() != null) {
                var c = new org.domi.furnace.server.menu.CompoundContainer(new org.domi.furnace.server.world.BlockEntityContainer(f, world::runAt),
                        new org.domi.furnace.server.world.BlockEntityContainer(spec.second(), world::runAt));
                menu = org.domi.furnace.server.menu.ChestMenu.sixRows(containerId, inventory, c, bp, menus);
            } else {
                var c = new org.domi.furnace.server.world.BlockEntityContainer(f, world::runAt);
                menu = switch (f.type()) {
                    case org.domi.furnace.server.block.entity.CustomBlockEntity.TYPE -> new org.domi.furnace.server.menu.CustomBlockMenu(containerId, inventory, c, bp, menus,
                            (org.domi.furnace.server.block.entity.CustomContainerBlockEntity) f);
                    case "minecraft:shulker_box" -> new org.domi.furnace.server.menu.ShulkerBoxMenu(containerId, inventory, c, bp, menus);
                    case "minecraft:hopper" -> new org.domi.furnace.server.menu.HopperMenu(containerId, inventory, c, bp, menus);
                    case "minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker" ->
                        new org.domi.furnace.server.menu.FurnaceMenu(f.type(), containerId, inventory, c, bp, menus);
                    case "minecraft:brewing_stand" -> new org.domi.furnace.server.menu.BrewingStandMenu(containerId, inventory, c, bp);
                    case "minecraft:dispenser", "minecraft:dropper" -> new org.domi.furnace.server.menu.DispenserMenu(containerId, inventory, c, bp, menus);
                    case "minecraft:crafter" -> new org.domi.furnace.server.menu.CrafterMenu(containerId, inventory, c, bp, menus);
                    default -> org.domi.furnace.server.menu.ChestMenu.threeRows(containerId, inventory, c, bp, menus);   // 상자·통
                };
            }
            if (byPlugin) menu.checkReachable = false;
            Text shown = login.core == null ? spec.title() : login.core.gameEvents().inventoryOpen(p, menu, spec.title());
            if (shown == null) {   // 플러그인 InventoryOpenEvent 취소: Paper 처럼 연 용기의 startOpen 을 되돌린다(메뉴의 removed — 빈 커서라 stopOpen 만)
                menu.removed(menus);
                return;
            }
            menus.out(new OpenScreen(containerId, menuTypeId(menu), shown));
            menu.addSlotListener(menus);
            p.setContainerMenu(menu);
            menu.setSynchronizer(menus);   // 첫 container_set_content
        }
    }

    /** 엔티티 용기가 있는 월드(전리품의 탐험 지도·바이옴 조건용). region 레벨이 아니면 null → 주 월드. */
    private static World entityWorld(org.domi.furnace.server.entity.ContainerEntity entity) {
        return entity.asEntity().level() instanceof org.domi.furnace.server.world.RegionLevel rl ? rl.world() : null;
    }

    /** region 스레드: 그 칸 용기와 짝(더블 상자)을 찾고 전리품을 풀어 OpenSpec 을 만든다(막혔거나 용기가 없으면 null). */
    private OpenSpec resolveOpenSpec(org.domi.furnace.server.world.Region region, Player p, org.domi.furnace.server.block.Pos pos, ItemStack held, boolean byPlugin) {
        var level = region.level();
        if (level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.EnderChestBlockEntity ender) {
            if (org.domi.furnace.server.block.types.ChestBlock.isBlockedChestByBlock(level, pos)) return null;
            return new OpenSpec(null, null, ender, Text.translatable("container.enderchest"), null, null);
        }
        if (level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.BeaconBlockEntity beacon) {
            Text title;
            try {
                title = beacon.customName != null ? org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(beacon.customName) : Text.translatable("container.beacon");
            } catch (RuntimeException e) {
                title = Text.translatable("container.beacon");
            }
            if (!canUnlock(p, held, level.world().dimension(), pos, beacon.lock, title)) return null;   // BeaconBlockEntity.createMenu
            return new OpenSpec(null, null, null, title, null, beacon);
        }
        if (level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.LecternBlockEntity lectern) {
            return new OpenSpec(null, null, null, Text.translatable("container.lectern"), lectern, null);
        }
        if (!(level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.ContainerBlockEntity be)) return null;
        int state = level.getBlockState(pos);
        org.domi.furnace.server.block.entity.ContainerBlockEntity first = be, second = null;
        if (org.domi.furnace.server.block.B.behavior(state) instanceof org.domi.furnace.server.block.types.ChestBlock chestBlock) {
            if (!byPlugin && org.domi.furnace.server.block.types.ChestBlock.isChestBlockedAt(level, pos)) return null;
            var partnerPos = chestBlock.doubleChestPartner(level, pos, state);
            if (partnerPos != null) {
                if (!byPlugin && org.domi.furnace.server.block.types.ChestBlock.isChestBlockedAt(level, partnerPos)) return null;
                if (level.getBlockEntity(partnerPos) instanceof org.domi.furnace.server.block.entity.ContainerBlockEntity other) {
                    // DoubleBlockCombiner: 오른쪽 상자가 첫째(칸 0..26), 왼쪽이 둘째
                    boolean selfFirst = chestBlock.isRightChest(state);
                    first = selfFirst ? be : other;
                    second = selfFirst ? other : be;
                }
            }
        }
        // BaseContainerBlockEntity.canOpen(잠금) — 큰 상자는 첫째부터(DoubleInventory.createMenu 의 &&), 막히면 전리품도 풀지 않는다
        if (!byPlugin && !canUnlock(p, held, level.world().dimension(), first.pos(), first.lock, first.displayName())) return null;
        if (!byPlugin && second != null && !canUnlock(p, held, level.world().dimension(), second.pos(), second.lock, second.displayName())) return null;
        // RandomizableContainerBlockEntity.canOpen: 전리품 표가 남은 용기는 관전자가 못 연다(풀지도 않는다) →
        // ServerPlayer.openMenu 가 메뉴 없음 + 관전자면 빨간 container.spectatorCantOpen 액션 바
        if (p.isSpectator() && (first.lootTable != null || second != null && second.lootTable != null)) {
            p.sendSystemMessage(Text.translatable("container.spectatorCantOpen").color(org.domi.furnace.api.text.NamedTextColor.RED), true);
            return noMenu(p);
        }
        var core = login.core;
        for (var c : second == null ? java.util.List.of(first) : java.util.List.of(first, second)) {
            if (c.lootTable != null && core != null) {
                core.unpackLoot(region.level().world(), c, p);   // 바닐라 startOpen → unpackLootTable(player)
                region.markBlockEntityChanged(c);
            }
        }
        return new OpenSpec(first, second, null, containerTitle(first, second), null, null);
    }

    /** ServerPlayer.openMenu: createMenu 가 null 이어도(관전자 전리품) 창 번호는 이미 올랐다. 잠김은 denyLocked 가 올린다. */
    private static OpenSpec noMenu(Player p) {
        try (var menuHeld = p.menuLock().hold()) { p.nextContainerCounter(); }
        return null;
    }

    /** 바닐라 잠금 알림 소리(SoundEvents.CHEST_LOCKED, BLOCKS, 1, 1). */
    private static final org.domi.furnace.api.audience.Sound CHEST_LOCKED =
            org.domi.furnace.api.audience.Sound.sound("minecraft:block.chest.locked", org.domi.furnace.api.audience.Sound.Source.BLOCK);

    /**
     * BaseContainerBlockEntity.canUnlock(Paper BlockLockCheckEvent 판): 관전자이거나 든 아이템이 열쇠면 연다. 아니면 "container.isLocked"(액션 바)와
     * block.chest.locked 소리를 그 플레이어에게만(playNotifySound — 씨앗은 플레이어 난수) 보내고 막는다. 구독자가 있으면 이벤트가 결과(ALLOW·DENY)·
     * 열쇠·알림 글·소리를 바꿀 수 있다 — 잠기지 않은 블록·관전자에게도 불린다(Paper 와 같다). held 는 누를 때의 주 손(null 이면 지금 손).
     */
    private boolean canUnlock(Player p, ItemStack held, String dim, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.item.LockCode lock, Text displayName) {
        ItemStack key = held != null ? held : p.inventory().get(p.inventory().heldWindowSlot());
        var c = login.core;
        var events = c == null ? null : c.gameEvents();
        // 구독자가 없으면 이벤트도 알림 글도 만들지 않는다(막힐 때만 글을 만든다)
        var ev = events == null || !events.wantsBlockLockCheck() ? null
                : events.blockLockCheck(p, dim, pos, lock, key, Text.translatable("container.isLocked", displayName), CHEST_LOCKED);
        if (ev == null) {
            if (p.isSpectator() || org.domi.furnace.server.item.LockCode.unlocks(lock, key)) return true;
            denyLocked(p, Text.translatable("container.isLocked", displayName), CHEST_LOCKED);
            return false;
        }
        var result = ev.result();
        if (result == org.domi.furnace.api.event.block.BlockLockCheckEvent.Result.ALLOW) return true;
        if (result == org.domi.furnace.api.event.block.BlockLockCheckEvent.Result.DENY || (!p.isSpectator()
                && !org.domi.furnace.server.item.LockCode.unlocks(lock,
                        ev.isUsingCustomKeyItem() ? org.domi.furnace.server.plugin.ApiConvert.item(ev.keyItem(), world.itemRegistry()) : key))) {
            denyLocked(p, ev.lockedMessage(), ev.lockedSound());
            return false;
        }
        return true;
    }

    /** 막힌 알림: 글은 액션 바, 소리는 그 플레이어 자리에서 그 플레이어에게만. null 이면 보내지 않는다. */
    private static void denyLocked(Player p, Text message, org.domi.furnace.api.audience.Sound sound) {
        p.nextContainerCounter();   // openMenu 는 창을 만들어 보기 전에 번호부터 올린다
        if (message != null) p.sendSystemMessage(message, true);
        if (sound == null) return;
        // 플레이어 난수는 그 플레이어의 region 스레드에서만 — 큰 상자를 경계 너머에서 연 드문 경우는 씨앗만 따로(들리는 소리 이름·크기는 같다)
        long seed = p.onOwnerThread() ? p.random().nextLong() : java.util.concurrent.ThreadLocalRandom.current().nextLong();
        p.send(org.domi.furnace.server.plugin.ApiEffects.soundAt(sound, p.x(), p.y(), p.z(), seed));
    }

    /** 제목: 첫째의 이름 → 둘째의 이름 → 더블이면 container.chestDouble, 아니면 그 종류의 기본 번역 키. */
    private static Text containerTitle(org.domi.furnace.server.block.entity.ContainerBlockEntity first,
            org.domi.furnace.server.block.entity.ContainerBlockEntity second) {
        if (first instanceof org.domi.furnace.server.block.entity.CustomContainerBlockEntity c) return c.displayName();
        var json = org.domi.furnace.api.text.serializer.JsonTextSerializer.json();
        try {
            if (first.customName != null) return json.deserialize(first.customName);
            if (second != null && second.customName != null) return json.deserialize(second.customName);
        } catch (RuntimeException e) {
            // 이상한 이름은 기본 제목으로
        }
        return Text.translatable(second != null ? "container.chestDouble" : first.defaultTitleKey());
    }

}
