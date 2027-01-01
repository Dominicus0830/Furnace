package org.domi.furnace.compat.nms;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.domi.furnace.compat.CompatInternals;

/**
 * 필드 리다이렉트 대상(명세 {@code =>} 줄 — 서버·명령·속성 영역, 읽기 전용): 서버에 같은 상태가 있는 NMS 인스턴스 필드를 보여 준다.
 * 서버 객체는 하나({@link MinecraftServer#getServer()})라 접속 연결·명령 출처의 {@code server} 는 늘 그것이다.
 */
public final class NmsServerFields {

    private NmsServerFields() {}

    /** {@code ServerCommonPacketListenerImpl.server}. */
    public static MinecraftServer packetListenerServer(ServerCommonPacketListenerImpl self) { return MinecraftServer.getServer(); }

    /** {@code ServerConnectionListener.server}. */
    public static MinecraftServer connectionListenerServer(net.minecraft.server.network.ServerConnectionListener self) { return MinecraftServer.getServer(); }

    /**
     * {@code ServerCommonPacketListenerImpl.processedDisconnect}: 이 접속의 끊김 처리가 끝났는가(Paper 는 onDisconnect 첫머리에서 켠다).
     * 서버는 연결이 닫히면 퇴장 처리(퇴장 이벤트·저장)를 하고 끊긴 이유를 남긴다 — 이유가 있으면 처리된 것이다.
     */
    public static boolean processedDisconnect(ServerCommonPacketListenerImpl self) {
        if (self.compatOwn()) return false;
        var c = self.furnacePlayer().connection();
        return c != null && c.quitReason() != null;
    }

    /** 그 접속의 keep-alive 상태(서버 판정에 쓰는 값). 접속이 이미 없으면 던진다 — Paper 의 칸이 사라진 처리기와 달리 값이 없다. */
    private static org.domi.furnace.api.internal.Internals.KeepAlive keepAlive(ServerCommonPacketListenerImpl self) {
        if (self.compatOwn()) return self.compatKeepAlive();
        var k = CompatInternals.get().keepAlive(self.furnacePlayer());
        if (k == null) throw new IllegalStateException("no server connection for " + self.furnacePlayer().name());
        return k;
    }

    /** {@code ServerCommonPacketListenerImpl.keepAliveTime}: 마지막 keep-alive 를 보낸 시각(Util.getMillis 밀리초). 쓰면 다음 보내기·시간 초과 판정이 그 시각부터 잰다. */
    public static long keepAliveTime(ServerCommonPacketListenerImpl self) { return keepAlive(self).time(); }

    public static void keepAliveTime(ServerCommonPacketListenerImpl self, long value) { keepAlive(self).time(value); }

    /** {@code ServerCommonPacketListenerImpl.keepAlivePending}: 답을 기다리는 중인가. */
    public static boolean keepAlivePending(ServerCommonPacketListenerImpl self) { return keepAlive(self).pending(); }

    public static void keepAlivePending(ServerCommonPacketListenerImpl self, boolean value) { keepAlive(self).pending(value); }

    /** {@code closed}·{@code closedListenerTime}: 닫는 중 — 서버 keep-alive 가 새 것을 보내지 않고 15초 뒤 끊는다. */
    public static boolean closed(ServerCommonPacketListenerImpl self) { return keepAlive(self).closed(); }

    public static void closed(ServerCommonPacketListenerImpl self, boolean value) { keepAlive(self).closed(value); }

    public static long closedListenerTime(ServerCommonPacketListenerImpl self) { return keepAlive(self).closedTime(); }

    public static void closedListenerTime(ServerCommonPacketListenerImpl self, long value) { keepAlive(self).closedTime(value); }

    /** 접속자 지연 갱신까지 센 틱(바닐라 PlayerList.tick 의 수). 서버는 스스로 보내고, 이 수는 플러그인이 tick() 을 부를 때만 센다. */
    private static int sendAllPlayerInfoIn;

    public static int sendAllPlayerInfoIn(net.minecraft.server.players.PlayerList self) { return sendAllPlayerInfoIn; }

    public static void sendAllPlayerInfoIn(net.minecraft.server.players.PlayerList self, int value) { sendAllPlayerInfoIn = value; }

    /** {@code ServerCommonPacketListenerImpl.keepAliveChallenge}: 기다리는 답의 값(이 값과 같은 답만 받는다). */
    public static long keepAliveChallenge(ServerCommonPacketListenerImpl self) { return keepAlive(self).challenge(); }

    public static void keepAliveChallenge(ServerCommonPacketListenerImpl self, long value) { keepAlive(self).challenge(value); }

    /** {@code ServerCommonPacketListenerImpl.latency}: 평활한 지연(밀리초) — 탭 목록 지연과 같은 값. */
    public static int listenerLatency(ServerCommonPacketListenerImpl self) { return self.compatOwn() ? self.compatLatency() : self.furnacePlayer().ping(); }

    public static void listenerLatency(ServerCommonPacketListenerImpl self, int value) {
        if (self.compatOwn()) {
            self.compatLatency(value);
            return;
        }
        CompatInternals.get().setLatency(self.furnacePlayer(), value);
    }

    /** {@code PlayerList.players}: 지금 접속자의 사본(바꿀 수 없음). */
    public static java.util.List<ServerPlayer> playerListPlayers(net.minecraft.server.players.PlayerList self) { return self.getPlayers(); }

    /** {@code CommandSourceStack.server}. */
    public static MinecraftServer stackServer(CommandSourceStack self) { return MinecraftServer.getServer(); }

    /**
     * {@code CommandSourceStack.source}: 바닐라처럼 플레이어 보낸이는 그 플레이어의 {@code commandSource()}, 콘솔은 서버 자신(둘 다 {@code CommandSource}).
     * 명령 블록·그 밖 보낸이는 바닐라의 출처 객체(BaseCommandBlock 등)가 shim 에 없어 값을 줄 수 없다 — 지어내지 않고 거절한다.
     */
    public static CommandSource stackSource(CommandSourceStack self) {
        if (self.furnaceSourceOverride() != null) return self.furnaceSourceOverride();
        var entity = self.getEntity();
        // 1.21.3: 엔티티 보낸이의 출처는 엔티티가 아니라 그 엔티티의 명령 출처 객체다(플레이어는 commandSource(), 그 밖은 createCommandSourceStackForNameResolution 등)
        if (entity instanceof ServerPlayer player) return player.commandSource();
        if (self.getBukkitSender() instanceof org.bukkit.command.ConsoleCommandSender) return MinecraftServer.getServer();
        throw new UnsupportedNmsCall("CommandSourceStack.source", "the command source of a " + self.getBukkitSender().getClass().getSimpleName()
                + " has no NMS object here (only player and console sources do)");
    }

    /** {@code CommandSourceStack.silent}: Furnace 가 만든 출처는 늘 소리를 낸다(바닐라 {@code /execute run} 의 silent 는 명령 안에서만 켜진다). */
    public static boolean stackSilent(CommandSourceStack self) { return self.furnaceSilentOverride(); }

    /**
     * {@code CommandSourceStack.permissionLevel}: 서버가 준 실행 자리면 그 자리의 단계(함수·명령 블록 안은 보낸이와 다르다), 플레이어는 그 플레이어의 권한 단계(서버 op 목록), 콘솔은 4, 명령 블록은 바닐라 값 2, 엔티티가 아닌 그 밖의 보낸이는 값을
     * 알 수 없어 거절, 플레이어가 아닌 엔티티는 바닐라 {@code Entity#getPermissionLevel} 처럼 0.
     */
    public static int stackPermissionLevel(CommandSourceStack self) {
        if (self.furnacePermissionOverride() != null) return self.furnacePermissionOverride();
        if (self.furnaceView() != null && self.furnaceView().permissionLevel().isPresent()) return self.furnaceView().permissionLevel().getAsInt();
        var sender = self.getBukkitSender();
        if (sender instanceof org.bukkit.entity.Player p) return org.domi.furnace.compat.paper.Compat.furnace().offlinePlayer(p.getUniqueId()).opLevel();
        if (sender instanceof org.bukkit.command.ConsoleCommandSender) return 4;
        if (sender instanceof org.bukkit.command.BlockCommandSender) return 2;
        if (sender instanceof org.bukkit.entity.Entity) return 0;
        throw new UnsupportedNmsCall("CommandSourceStack.permissionLevel", "the permission level of a " + sender.getClass().getSimpleName() + " source is unknown here");
    }

    /** {@code CommandSourceStack.textName}: 바닐라 콘솔 출처 이름은 "Server", 엔티티는 그 이름. */
    public static String stackTextName(CommandSourceStack self) {
        if (self.furnaceNameOverride() != null) return self.furnaceNameOverride();
        var sender = self.getBukkitSender();
        if (sender instanceof org.bukkit.command.ConsoleCommandSender) return "Server";
        if (sender instanceof org.bukkit.entity.Entity) return sender.getName();
        throw new UnsupportedNmsCall("CommandSourceStack.textName", "the name of a " + sender.getClass().getSimpleName() + " source is unknown here");
    }

    /** {@code MinecraftServer.console}: Bukkit 콘솔 보낸이(CraftBukkit 이 더한 필드). */
    public static org.bukkit.command.ConsoleCommandSender console(MinecraftServer self) { return org.bukkit.craftbukkit.CraftServer.INSTANCE.getConsoleSender(); }

    /** 서버 하나에 하나. Furnace 는 묻어 둔 예외가 없어 비어 있고, 플러그인이 더한 것만 담긴다. */
    private static final class Suppressed { static final net.minecraft.server.SuppressedExceptionCollector ONE = new net.minecraft.server.SuppressedExceptionCollector(); }

    /** {@code MinecraftServer.suppressedExceptions}(1.21.2 부터): 서버 보고서에 적히는 묻어 둔 예외 모음. */
    public static net.minecraft.server.SuppressedExceptionCollector suppressedExceptions(MinecraftServer self) { return Suppressed.ONE; }

    /** {@code MinecraftServer.isDemo}: Furnace 서버는 체험판 모드가 없다(바닐라 {@code --demo} 를 주지 않은 서버와 같다). */
    public static boolean isDemo(MinecraftServer self) { return false; }

    /**
     * {@code MinecraftServer.ticksUntilAutosave}: Paper 처럼 처음 6000 에서 틱마다 1씩 주는 수일 뿐 저장 시각을 정하지 않는다(서버의 저장 예약과 따로).
     * 적어 둔 값과 그때의 틱으로 셈하므로 틱마다 하는 일은 없다.
     */
    public static int ticksUntilAutosave(MinecraftServer self) {
        Autosave a = autosave(self);
        return a.value - (NmsServerState.tickCount(self) - a.atTick);
    }

    /** 바닐라 onTickRateChanged: 300초 어치의 틱(최소 100)이 남은 수보다 작으면 그것으로 줄인다. */
    public static void onTickRateChanged(MinecraftServer self) {
        var rate = self.tickRateManager();
        float perSecond = rate.isSprinting() ? 1.0E9F / (float) (averageNanos(self.tickTimes5s.getTimes()) + 1) : rate.tickrate();
        int interval = Math.max(100, (int) (perSecond * 300.0F));
        synchronized (NmsServerFields.class) {
            if (interval < ticksUntilAutosave(self)) autosave = new Autosave(self, interval, NmsServerState.tickCount(self));
        }
    }

    /** 최근 100 틱 평균(바닐라 getAverageTickTimeNanos). */
    private static long averageNanos(long[] ticks) {
        long sum = 0;
        for (long t : ticks) sum += t;
        return ticks.length == 0 ? 0 : sum / ticks.length;
    }

    private record Autosave(MinecraftServer server, int value, int atTick) {}

    private static volatile Autosave autosave;

    private static Autosave autosave(MinecraftServer self) {
        Autosave a = autosave;
        return a != null && a.server == self ? a : new Autosave(self, 6000, 0);
    }

    /** {@code ServerPlayer.seenCredits}: 엔드 크레딧을 본 적 있는가(저장되는 값). */
    public static boolean seenCredits(net.minecraft.server.level.ServerPlayer self) { return self.getBukkitEntity().furnaceHandle().seenCredits(); }

    public static void seenCredits(net.minecraft.server.level.ServerPlayer self, boolean value) { self.getBukkitEntity().furnaceHandle().setSeenCredits(value); }

    /** {@code ServerPlayer.wonGame}: 크레딧 화면을 보는 중인가. */
    public static boolean wonGame(net.minecraft.server.level.ServerPlayer self) { return self.getBukkitEntity().furnaceHandle().wonGame(); }

    public static void wonGame(net.minecraft.server.level.ServerPlayer self, boolean value) { NmsEntityFields.setNamed(self, "ServerPlayer#wonGame", value); }

    /** {@code MinecraftServer.isSaving}: 저장이 돌거나 줄에서 기다리는 동안 참. */
    public static boolean isSaving(MinecraftServer self) { return CompatInternals.get().isSaving(); }

    /** {@code ServerPlayerGameMode.level}: 그 플레이어가 있는 월드(바닐라는 월드를 옮길 때 이 필드를 맞춘다). */
    public static ServerLevel gameModeLevel(ServerPlayerGameMode self) { return self.compatPlayer().serverLevel(); }

    /** {@code CommandSourceStack.worldPosition}: 손 getPosition 과 같은 값(출처의 위치). */
    public static net.minecraft.world.phys.Vec3 stackWorldPosition(CommandSourceStack self) { return self.getPosition(); }

    /** {@code CommandSourceStack.level}: 손 getLevel 과 같은 값. */
    public static ServerLevel stackLevel(CommandSourceStack self) { return self.getLevel(); }

    /** {@code CommandSourceStack.entity}: 손 getEntity 와 같은 값(엔티티 출처가 아니면 null). */
    public static net.minecraft.world.entity.Entity stackEntity(CommandSourceStack self) { return self.getEntity(); }

    /** {@code CommandSourceStack.rotation}: 손 getRotation 과 같은 값. */
    public static net.minecraft.world.phys.Vec2 stackRotation(CommandSourceStack self) { return self.getRotation(); }

    /**
     * {@code CommandSourceStack.displayName}: 콘솔은 바닐라 {@code MinecraftServer#createCommandSourceStack} 처럼 글자 "Server".
     * 엔티티 출처는 바닐라 {@code Entity#getDisplayName}(팀 꾸밈·마우스 올림 글)이 여기 없어 거절한다.
     */
    public static net.minecraft.network.chat.Component stackDisplayName(CommandSourceStack self) {
        if (self.furnaceDisplayNameOverride() != null) return self.furnaceDisplayNameOverride();
        var sender = self.getBukkitSender();
        if (sender instanceof org.bukkit.command.ConsoleCommandSender && self.getEntity() == null) return net.minecraft.network.chat.Component.literal("Server");
        throw new UnsupportedNmsCall("CommandSourceStack.displayName", "the display name of a " + sender.getClass().getSimpleName() + " source is not linked here (only the console)");
    }

    /** {@code ServerPlayer.server}. */
    public static MinecraftServer playerServer(ServerPlayer self) { return MinecraftServer.getServer(); }

    /**
     * {@code ServerPlayer.camera}: 관전 중이면 보는 엔티티, 아니면 자기 자신(바닐라·Paper 처럼 늘 값이 있다).
     * 월드 밖 플레이어(바닐라 생성자로 만든 것)는 관전할 수 없으니 자기 자신이다.
     */
    public static net.minecraft.world.entity.Entity playerCamera(ServerPlayer self) {
        if (self.furnaceDetached()) return self;
        var target = self.getBukkitEntity().furnaceHandle().spectatorTarget();
        if (target == null) return self;
        return ((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(target)).getHandle();
    }

    /** {@code ServerPlayer.particleStatus}: 클라이언트가 보낸 입자 설정(월드 밖 플레이어는 바닐라 기본 ALL). */
    public static net.minecraft.server.level.ParticleStatus playerParticleStatus(ServerPlayer self) {
        if (self.furnaceDetached()) return net.minecraft.server.level.ParticleStatus.ALL;
        return net.minecraft.server.level.ParticleStatus.values()[self.getBukkitEntity().furnaceHandle().particleStatus()];
    }

    /** {@code ServerPlayer.chatVisibility}: 클라이언트가 보낸 채팅 설정(월드 밖 플레이어는 바닐라 기본 FULL). */
    public static net.minecraft.world.entity.player.ChatVisiblity playerChatVisibility(ServerPlayer self) {
        if (self.furnaceDetached()) return net.minecraft.world.entity.player.ChatVisiblity.FULL;
        return net.minecraft.world.entity.player.ChatVisiblity.valueOf(self.getBukkitEntity().furnaceHandle().chatVisibility());
    }

    /** {@code ServerPlayer.language}: 클라이언트가 보낸 언어 글자(모르면 바닐라 기본 en_us — {@code Player#getLocale} 과 같은 값). */
    public static String playerLanguage(ServerPlayer self) {
        if (self.furnaceDetached()) return "en_us";
        var player = self.getBukkitEntity().furnaceHandle();
        return player.locale() == null ? "en_us" : player.clientLanguage();
    }


    /** {@code StatsCounter.stats}: 서버 통계를 비추는 맵 보기(통계 보기마다 하나). 서버에 주인이 없는 통계 객체는 이 서버에서 만들어지지 않는다. */
    public static it.unimi.dsi.fastutil.objects.Object2IntMap statsMap(net.minecraft.stats.StatsCounter self) {
        if (self instanceof net.minecraft.stats.ServerStatsCounter server) return server.furnaceStatsView();
        if (self.furnaceOwnStats() != null) return self.furnaceOwnStats();   // new StatsCounter(): 서버와 무관한 제 표
        throw new UnsupportedOperationException("StatsCounter.stats: not a view of the server statistics");
    }

    /** {@code ServerStatsCounter.dirty}: 서버 통계의 바뀐 표시 보기(통계 보기마다 하나). */
    public static java.util.Set statsDirty(net.minecraft.stats.ServerStatsCounter self) { return self.furnaceDirtyView(); }

    /** {@code ServerStatsCounter.file}: 그 플레이어의 통계 파일(world/stats/&lt;uuid&gt;.json). 저장 폴더가 없는 서버(시험)는 파일 이름만. */
    public static java.io.File statsFile(net.minecraft.stats.ServerStatsCounter self) {
        java.util.UUID owner = self.furnaceOwner();
        java.nio.file.Path path = CompatInternals.get().stats().file(owner);
        return path != null ? path.toFile() : new java.io.File(owner + ".json");
    }

    private static final java.util.Map<java.util.UUID, net.minecraft.stats.ServerStatsCounter> STATS = new java.util.concurrent.ConcurrentHashMap<>();

    /** {@code ServerPlayer.stats}: 그 플레이어의 통계 보기(서버 통계로 이어진다, 플레이어마다 하나). 월드 밖 플레이어는 바닐라 생성자처럼 통계를 들지 않는다(S3). */
    public static net.minecraft.stats.ServerStatsCounter playerStats(ServerPlayer self) { return playerStats(self.getUUID()); }

    /** 접속하지 않은 플레이어의 통계 보기(CraftOfflinePlayer). */
    public static net.minecraft.stats.ServerStatsCounter playerStats(java.util.UUID player) {
        return STATS.computeIfAbsent(player, id -> new net.minecraft.stats.ServerStatsCounter(id));
    }

    private static final java.util.Map<java.util.UUID, net.minecraft.stats.ServerRecipeBook> RECIPE_BOOKS = new java.util.concurrent.ConcurrentHashMap<>();

    /** {@code ServerPlayer.recipeBook}: 그 플레이어의 레시피 책 보기(서버가 발견 목록을 가진다, 플레이어마다 하나). */
    public static net.minecraft.stats.ServerRecipeBook playerRecipeBook(ServerPlayer self) {
        return RECIPE_BOOKS.computeIfAbsent(self.getUUID(), id -> new net.minecraft.stats.ServerRecipeBook(id));
    }

    /** {@code ServerRecipeBook.known}: 발견 목록의 산 보기. */
    public static java.util.Set<net.minecraft.resources.ResourceKey<net.minecraft.world.item.crafting.Recipe<?>>> recipeBookKnown(net.minecraft.stats.ServerRecipeBook self) {
        return self.furnaceKnown();
    }

    /** {@code ServerRecipeBook.highlight}. */
    public static java.util.Set<net.minecraft.resources.ResourceKey<net.minecraft.world.item.crafting.Recipe<?>>> recipeBookHighlight(net.minecraft.stats.ServerRecipeBook self) {
        return self.furnaceHighlight();
    }

    /** {@code RecipeBook.bookSettings}: 플러그인이 만든 책이면 제 설정, 서버 책이면 서버 설정을 모은 사본(바꿔도 서버에 안 들어간다 — 바꾸는 길은 {@code setBookSetting}). */
    public static net.minecraft.stats.RecipeBookSettings recipeBookSettings(net.minecraft.stats.RecipeBook self) {
        if (self.furnaceOwnSettings() != null) return self.furnaceOwnSettings();
        return self instanceof net.minecraft.stats.ServerRecipeBook s ? s.getBookSettings() : new net.minecraft.stats.RecipeBookSettings();
    }

    /** {@code ServerPlayer.textFilter}: Furnace 는 채팅 필터 서비스를 쓰지 않아 바닐라·Paper 의 "필터 없음" 값(DUMMY)이다. */
    public static net.minecraft.server.network.TextFilter playerTextFilter(ServerPlayer self) {
        try {   // 인터페이스 필드는 ref 틀에 적을 수 없어 진짜 껍데기의 DUMMY 를 이름으로 읽는다
            return (net.minecraft.server.network.TextFilter) net.minecraft.server.network.TextFilter.class.getField("DUMMY").get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@code MinecraftServer.fuelValues}: 연료 표(데이터를 다시 읽을 때까지 같은 객체). */
    public static net.minecraft.world.level.block.entity.FuelValues fuelValues(MinecraftServer self) { return self.fuelValues(); }

    /** 플러그인이 연료 표를 바꾼다(CommandAPI 가 데이터를 다시 읽은 뒤 넣는다). 화로·깔때기도 이 표로 태우고, 데이터를 다시 읽으면 바닐라처럼 새 표로 돌아간다. */
    public static void fuelValues(MinecraftServer self, net.minecraft.world.level.block.entity.FuelValues values) { self.furnaceSetFuelValues(values); }

    /** 바닐라 ServerLevel.sleepStatus: 그 차원 서버 잠 상태의 보기({@link NmsSleepStatus}, 레벨마다 하나). */
    public static net.minecraft.server.players.SleepStatus levelSleepStatus(ServerLevel self) { return self.furnaceSleepStatus(); }

    /**
     * 바닐라 ChunkMap.playerMap: 그 레벨 접속자의 지금 사본(바닐라 PlayerMap — 관전자는 spectatorsGenerateChunks 가 거짓이면 "무시"로). 서버가 청크·추적을
     * 스스로 맞추므로 사본에 넣고 빼도 서버는 바뀌지 않는다(바닐라도 이 지도는 ChunkMap 안에서만 바뀐다). 아무 스레드.
     */
    public static net.minecraft.server.level.PlayerMap chunkMapPlayerMap(net.minecraft.server.level.ChunkMap self) {
        var map = new net.minecraft.server.level.PlayerMap();
        var bukkit = self.level.getWorld();
        boolean spectatorsLoad = Boolean.TRUE.equals(bukkit.getGameRuleValue(org.bukkit.GameRule.SPECTATORS_GENERATE_CHUNKS));
        for (ServerPlayer p : self.level.players()) {
            map.addPlayer(p, !spectatorsLoad && p.getBukkitEntity().getGameMode() == org.bukkit.GameMode.SPECTATOR);
        }
        return map;
    }

    /**
     * {@code ServerPlayer.chatSession}: 탭 목록에 알리는 서명 채팅 세션, 없으면 null(채팅 서명을 끈 클라이언트·월드 밖 플레이어). 보통 연결의 세션과 같다.
     * 세션이 같으면 같은 객체를 준다(키 서명 배열 때문에 레코드 equals 가 배열 동일성을 본다).
     */
    public static net.minecraft.network.chat.RemoteChatSession playerChatSession(ServerPlayer self) {
        if (self.furnaceDetached()) return null;
        var s = CompatInternals.get().chatSession(self.getBukkitEntity().furnaceHandle());
        synchronized (CHAT_SESSIONS) {
            var made = NmsChatSigning.session(s, CHAT_SESSIONS.get(self));
            if (made == null) CHAT_SESSIONS.remove(self);
            else CHAT_SESSIONS.put(self, made);
            return made;
        }
    }

    /** {@code ServerPlayer.setChatSession}: 다음에 보내는 탭 목록부터 이 세션으로 보인다(null 이면 서명 채팅을 안 쓰는 플레이어로). 해독은 그대로다. */
    public static void playerChatSession(ServerPlayer self, net.minecraft.network.chat.RemoteChatSession value) {
        if (self.furnaceDetached()) throw new UnsupportedNmsCall("ServerPlayer#setChatSession", "a player object without a connection - it has no tab list entry of its own on the server");
        CompatInternals.get().chat().signing(self.getBukkitEntity().furnaceHandle()).announceSession(NmsChatSigning.session(value));
    }

    private static final java.util.Map<ServerPlayer, net.minecraft.network.chat.RemoteChatSession> CHAT_SESSIONS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** 떨어진 처리기의 keep-alive 칸: 바닐라 생성자처럼 만든 때를 마지막 보낸 시각으로 시작한다. */
    public static final class DetachedKeepAlive implements org.domi.furnace.api.internal.Internals.KeepAlive {
        private volatile long time = net.minecraft.Util.getMillis();
        private volatile boolean pending;
        private volatile long challenge;
        private volatile boolean closed;
        private volatile long closedTime;

        @Override public long time() { return time; }
        @Override public void time(long millis) { time = millis; }
        @Override public boolean pending() { return pending; }
        @Override public void pending(boolean value) { pending = value; }
        @Override public long challenge() { return challenge; }
        @Override public void challenge(long value) { challenge = value; }
        @Override public boolean closed() { return closed; }
        @Override public void closed(boolean value) { closed = value; }
        @Override public long closedTime() { return closedTime; }
        @Override public void closedTime(long millis) { closedTime = millis; }
    }
}
