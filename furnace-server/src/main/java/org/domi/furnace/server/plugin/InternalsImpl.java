// Internals(플러그인의 공식 "NMS" 다리) 서버 구현. 내부 객체는 그 객체를 가진 스레드에서만 건네주고, 형이 틀리면 실제 클래스 이름을 알려 준다.
// 처음 부른 플러그인 이름을 로그에 한 번 남긴다(운영자가 MC·Furnace 버전을 올릴 때 다시 빌드가 필요한 플러그인을 알 수 있게).
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class InternalsImpl implements Internals {

    private static final Logger log = LoggerFactory.getLogger("Furnace");
    public static final int PROTOCOL_VERSION = GameVersion.PROTOCOL;
    public static final int DATA_VERSION = GameVersion.DATA_VERSION;

    private final PluginHost host;
    private final Set<String> users = ConcurrentHashMap.newKeySet();
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private final ChunkInternalsImpl chunks;
    private final LevelInternalsImpl levels;
    private final BlockStateInternalsImpl blockStates = new BlockStateInternalsImpl();
    private final PacketCodecInternalsImpl packetCodec;

    /** 공개 API 구현이 다리와 같은 서버 코드를 쓰도록 내준다(api.internal 타입 없이). */
    ChunkInternalsImpl chunksImpl() { return chunks; }

    InternalsImpl(PluginHost host) {
        // 배포 jar 의 블록·아이템 표는 cache/ 에 있다 — 호환 계층이 읽을 곳을 알린다(플러그인을 읽기 전)
        java.nio.file.Path tables = org.domi.furnace.server.data.BuiltinResources.tablesRoot();
        if (tables != null) org.domi.furnace.api.internal.BuiltinTables.install(tables);
        this.host = host;
        this.chunks = new ChunkInternalsImpl(host);
        this.levels = new LevelInternalsImpl(host);
        this.scoreboards = new ScoreboardInternalsImpl(host);
        this.stats = new StatsInternalsImpl(host);
        this.chat = new ChatInternalsImpl(host);
        this.lifecycle = new PlayerLifecycleImpl(host);
        this.packetCodec = new PacketCodecInternalsImpl(() -> host.packetsImpl().codec());
    }

    /** 청크 거울 훅을 꽂는다 — 다리를 거치지 않고 청크에 거울을 붙이는 시험·벤치용(서버는 다리가 올라올 때 스스로 꽂는다). */
    public static void installChunkMirrorOps() { ChunkInternalsImpl.installMirrorOps(); }

    /** 내부 접근을 쓴 플러그인 이름들(진단용). */
    public Set<String> users() { return Set.copyOf(users); }

    /**
     * 부른 쪽이 플러그인이면 처음 한 번 로그. 서버·공개 API 프레임을 건너뛴 첫 프레임이 플러그인 클래스로더의 클래스일 때만 남긴다 — 호환 계층이
     * NMS shim 을 위해 다리를 꺼낼 때(첫 프레임이 호환 계층) 그 순간 스택 아래에 있던 플러그인을 "내부 접근을 쓴다"로 잘못 남기지 않게.
     */
    void noteCaller() {
        ClassLoader cl = WALKER.walk(s -> s.filter(f -> !f.getClassName().startsWith("org.domi.furnace.server.")
                        && !f.getClassName().startsWith("org.domi.furnace.api."))
                .findFirst().map(f -> f.getDeclaringClass().getClassLoader())
                .filter(l -> l instanceof org.domi.furnace.api.plugin.PluginJarLoader).orElse(null));
        if (cl == null) return;
        String name = host.pluginsImpl().pluginNameOf(cl);
        if (name != null && users.add(name)) {
            log.info(Lang.t("internals.used", name));
        }
    }

    // ------------------------------------------------------------------ 버전

    @Override
    public String minecraftVersion() { return host.minecraftVersion(); }

    @Override
    public int protocolVersion() { return PROTOCOL_VERSION; }

    @Override
    public int dataVersion() { return DATA_VERSION; }

    // ------------------------------------------------------------------ 호환 어댑터 설정

    @Override
    public String compatOption(String key) { return host.compatOption(key); }

    @Override
    public java.nio.file.Path serverDirectory() { return host.core().lists().directory(); }

    @Override
    public int autosavePeriodTicks() { return host.core().world().autosaveTicks(); }

    @Override
    public int ticksUntilAutosave() { return host.core().ticksUntilAutosave(); }

    @Override public float tickRate() { return host.core().tickState().rate(); }
    @Override public void setTickRate(float rate) { host.core().setTickRate(rate); }
    @Override public boolean tickFrozen() { return host.core().tickState().frozen(); }
    @Override public void setTickFrozen(boolean frozen) { host.core().setTickFrozen(frozen); }
    @Override public int tickStepsLeft() { return host.core().tickState().globalStepsLeft(); }
    @Override public boolean stepTicks(int ticks) { return host.core().stepTicks(ticks); }
    @Override public boolean stopStepping() { return host.core().stopStepping(); }
    @Override public boolean tickSprinting() { return host.core().tickState().sprinting(); }
    @Override public boolean requestTickSprint(int ticks) { return host.core().startSprint(ticks); }
    @Override public boolean stopTickSprint() { return host.core().finishSprint(); }

    @Override
    public boolean isSaving() { return host.core().isSaving(); }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound commandStorageGet(String id) { return ApiNbt.toApi(host.core().world().commandStorage().get(id)); }

    @Override
    public void commandStorageSet(String id, org.domi.furnace.api.nbt.NbtCompound tag) { host.core().world().commandStorage().set(id, ApiNbt.toServer(tag)); }

    @Override
    public java.util.List<String> commandStorageKeys() { return host.core().world().commandStorage().keys(); }

    @Override public Thread serverThread() { return host.core().serverThread(); }

    @Override public long lastTickStartNanos() { return host.core().lastTickStartNanos(); }

    @Override public long nextTickNanos() { return host.core().nextTickNanos(); }

    @Override public void tickProgress(long nanos) { host.core().tickProgress(nanos); }

    @Override public void watchdogLimit(long millis) { host.core().watchdogLimit(millis); }

    @Override
    public ServerGlobals serverGlobals() {
        var core = host.core();
        var l = core.connectionLimits();
        return new ServerGlobals(core.velocitySecret(), l.proxyProtocol(), l.displayNameLength(), l.loreLineLength(), l.bookPageLength(), l.bookAuthorLength());
    }

    private org.domi.furnace.server.config.PaperSettings paperValuesOf;
    private java.util.Map<String, String> paperValues;

    @Override
    public synchronized java.util.Map<String, String> paperSettings() {
        var now = org.domi.furnace.server.config.PaperSettings.current();
        if (now != paperValuesOf) {
            paperValues = now.values();
            paperValuesOf = now;
        }
        return paperValues;
    }

    @Override public void setPaperSetting(String key, String value) { org.domi.furnace.server.config.PaperSettings.change(key, value); }

    @Override public void onGlobalTick(Runnable task) { host.core().onGlobalTick(task); }

    @Override public long slimeChunkSeed(org.domi.furnace.api.world.World world) {
        return org.domi.furnace.server.entity.spawn.SpawnPlacements.slimeSalt(worldHandle(world).handle().game());
    }

    @Override
    public ServerSettings serverSettings() {
        var core = host.core();
        var p = core.settings().get();
        ResourcePack pack = java.util.Optional.ofNullable(core.serverResourcePack()).map(i -> new ResourcePack(i.url(), i.hash(), i.isRequired(), i.prompt())).orElse(null);
        return new ServerSettings(core.port(), p.serverIp, p.levelType, p.maxWorldSize, p.allowNether, core.allowFlight(), p.hardcore,
                core.enforceWhitelist(), p.playerIdleTimeout.get(), p.spawnProtection, p.logIps, p.enforceSecureProfile, false,
                p.hideOnlinePlayers, p.maxChainedNeighborUpdates, pack, java.util.List.copyOf(p.initialEnabledPacks),
                java.util.List.copyOf(p.initialDisabledPacks), core.defaultGameMode().key(), host.pluginsImpl().directory());
    }

    @Override
    public void setServerResourcePack(java.util.UUID id, String url, String hash, boolean required, String promptJson) {
        host.core().setServerResourcePack(url == null || url.isEmpty() ? null
                : new org.domi.furnace.server.config.ServerProperties.ResourcePackInfo(id, url, hash == null ? "" : hash, required, promptJson));
    }

    /** server.properties 해석 하나(값이 바뀌면 새 객체)의 값 사본 — 같은 해석이면 같은 사본. */
    private record PropsCopy(Object parsed, java.util.Properties copy) {}

    private volatile PropsCopy propsCopy;

    @Override
    public java.util.Properties serverProperties() {
        var p = host.core().settings().get();
        PropsCopy c = propsCopy;
        if (c == null || c.parsed() != p) propsCopy = c = new PropsCopy(p, p.cloneProperties());
        return c.copy();
    }

    @Override
    public void profileCacheAdd(org.domi.furnace.api.entity.ProfileData profile) {
        host.core().profileCache().add(new org.domi.furnace.server.players.GameProfile(profile.id(), profile.name(), profile.properties().stream()
                .map(x -> new org.domi.furnace.server.players.GameProfile.Property(x.name(), x.value(), x.signature())).toList()));
    }

    @Override
    public java.util.Optional<org.domi.furnace.api.entity.ProfileData> profileCacheTouch(String name) {
        return host.core().profileCache().touchIfCached(name).map(PluginHost::profileData);
    }

    @Override
    public java.util.Optional<org.domi.furnace.api.entity.ProfileData> profileCacheGet(String name) {
        Player online = host.core().playerByName(name);   // 로그인 때 캐시에 넣은 그 프로필(속성 포함)
        if (online != null) return java.util.Optional.of(PluginHost.profileData(org.domi.furnace.server.ServerCore.profileOf(online)));
        return host.core().profileCache().get(name).map(PluginHost::profileData);
    }

    @Override
    public void profileCacheSave() { host.core().profileCache().save(); }

    @Override
    public org.domi.furnace.api.entity.ProfileData sessionHasJoined(String name, String serverId, java.net.InetAddress ip) throws java.io.IOException {
        try {
            return host.core().sessionService().hasJoinedServer(name, serverId, ip).join().map(PluginHost::profileData).orElse(null);
        } catch (java.util.concurrent.CompletionException e) {
            throw new java.io.IOException(e.getCause() != null ? e.getCause().getMessage() : e.getMessage(), e.getCause());
        }
    }

    @Override
    public String sessionJoin(java.util.UUID profileId, String accessToken, String serverId) throws java.io.IOException {
        try {
            host.core().sessionService().join(profileId, accessToken, serverId).join();
            return null;
        } catch (java.util.concurrent.CompletionException e) {
            if (e.getCause() instanceof org.domi.furnace.server.net.auth.SessionService.JoinRefusedException refused) return refused.getMessage();
            throw new java.io.IOException(e.getCause() != null ? e.getCause().getMessage() : e.getMessage(), e.getCause());
        }
    }

    @Override
    public org.domi.furnace.api.entity.ProfileData sessionFillProfile(org.domi.furnace.api.entity.ProfileData known, boolean signed) {
        return host.core().profileEvents().fill(ProfileEvents.profile(known), p -> host.core().sessionService().fetchProfile(p.id(), signed)).join().map(PluginHost::profileData).orElse(null);
    }

    @Override
    public org.domi.furnace.api.entity.ProfileData lookupProfileByName(String name) {
        return host.core().profileEvents().lookup(name, () -> host.core().sessionService().lookupByName(name)).join().map(PluginHost::profileData).orElse(null);
    }

    @Override
    public java.util.List<java.security.PublicKey> servicesPublicKeys(boolean profileKeys) {
        var k = host.core().servicesKeys();
        return profileKeys ? k.profileKeys() : k.propertyKeys();
    }

    @Override
    public boolean timeProfilerRunning() { return host.core().isTickProfiling(); }

    @Override
    public void startTimeProfiler() { host.core().requestTickProfile(); }

    @Override
    public long[] stopTimeProfiler() {
        long[] r = host.core().stopTickProfile();
        return r[0] == 0 && r[1] == 0 ? null : r;
    }

    @Override
    public void startRecordingMetrics(java.util.function.Consumer<double[]> stopped, java.util.function.Consumer<java.nio.file.Path> report) {
        var rec = host.core().perfRecorder();
        rec.discard();
        // 멈춤 알림은 Paper 처럼 서버 틱 스레드에서, 보고서 알림은 그 뒤에 온다(같은 줄에 차례로 넣는다)
        var global = host.core().scheduler().global();
        rec.start(r -> global.execute(() -> stopped.accept(new double[] {r.seconds(), r.ticks()})),
                zip -> global.execute(() -> report.accept(zip)), e -> {});
    }

    @Override
    public void stopRecordingMetrics() { host.core().perfRecorder().discard(); }

    @Override
    public void finishRecordingMetrics() { host.core().perfRecorder().finish(); }

    @Override
    public void cancelRecordingMetrics() { host.core().perfRecorder().cancel(); }

    @Override
    public void broadcastTags() { host.core().broadcastTags(); }

    @Override
    public void spawnCategoryAt(org.domi.furnace.api.world.World world, String category, BlockPos pos) {
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        worldHandle(world).handle().submitAtOwnedChunk(cp, r -> {
            if (r.chunkLoaded(cp) && r.level() != null) {
                org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnCategoryAt(org.domi.furnace.server.entity.spawn.MobCategory.valueOf(category),
                        r.level(), new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z()));
            }
            return null;
        });
    }

    @Override
    public boolean recordingMetrics() { return host.core().perfRecorder().isRecording(); }

    @Override
    public void perfPush(String name) {
        var s = host.core().perfRecorder().sections();
        if (s != null) s.push(name);
    }

    @Override
    public void perfPop() {
        var s = host.core().perfRecorder().sections();
        if (s != null) s.pop();
    }

    @Override
    public void perfCount(String name, int amount) {
        var s = host.core().perfRecorder().sections();
        if (s != null) s.count(name, amount);
    }

    @Override
    public void whenGone(org.domi.furnace.api.entity.Player player, Runnable task) {
        if (player instanceof PlayerHandle ph) ph.gone.add(task);
    }

    @Override
    public void whenUnloaded(org.domi.furnace.api.world.World world, Runnable task) {
        if (world instanceof WorldHandle wh) wh.gone.add(task);
    }

    @Override
    public java.util.List<java.util.UUID> trackingPlayers(Entity entity) {
        java.util.List<Player> viewers = java.util.List.of();
        if (entity instanceof PlayerHandle ph) {
            // 플레이어는 region 이 관찰자마다 추적하는 표(World.trackers)
            int eid = ph.handle().entityId();
            for (var w : host.core().worlds()) {
                viewers = w.trackersOf(eid);
                if (!viewers.isEmpty()) break;
            }
        } else if (entity instanceof EntityHandle eh && eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e && !e.isRemoved()) {
            var t = e.tracker;   // 몹·물건은 엔티티의 추적기(바닐라 TrackedEntity)
            if (t != null) viewers = t.viewersAnyThread();
        }
        java.util.List<java.util.UUID> out = new java.util.ArrayList<>(viewers.size());
        for (Player p : viewers) if (!p.isDisconnected()) out.add(p.uuid());
        return out;
    }

    @Override
    public boolean tracked(Entity target) {
        if (target instanceof PlayerHandle ph) {
            Player p = ph.handle();
            return !p.isDisconnected() && !p.pluginUntracked() && !p.vitals().removedAfterDeath();
        }
        return target instanceof EntityHandle eh && eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e && !e.isRemoved() && e.tracker != null;
    }

    @Override
    public int[] takeDirtyData(Entity target) {
        if (!(target instanceof EntityHandle eh) || !(eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e)) return new int[0];
        var dirty = e.entityData().packDirty();
        if (dirty == null) return new int[0];
        int[] out = new int[dirty.size()];
        for (int i = 0; i < out.length; i++) out[i] = dirty.get(i).index();
        return out;
    }

    @Override
    public void trackerEdit(Entity target, org.domi.furnace.api.entity.Player viewer, int op) {
        Player v = viewer instanceof PlayerHandle vh ? vh.handle() : null;
        if (target instanceof PlayerHandle ph) {
            // 플레이어는 관찰자 region 이 매 틱 관찰자마다 다시 본다(World.trackers) — 다시 정하기는 그 틱이 한다
            Player t = ph.handle();
            int eid = t.entityId();
            if (op == TRACKER_UPDATE) {
                if (v != null && v != t) v.runOnOwner(() -> v.releaseTrack(eid, true));   // 붙잡기를 풀면 관찰자 region 이 이번 틱에 다시 본다
            } else if (op == TRACKER_REMOVE) {
                if (v != null && v != t) v.runOnOwner(() -> {
                    var r = v.ownerRegion;
                    if (r != null) r.untrackPlayerEntity(v, eid);
                });
            } else if (op == TRACKER_REMOVED_ALL) {
                var pkt = new org.domi.furnace.server.net.protocol.play.RemoveEntities(java.util.List.of(eid));
                for (var w : host.core().worlds()) for (Player p : w.trackersOf(eid)) if (!p.isDisconnected()) p.send(pkt);
            } else if (op == TRACKER_ADD_PAIRING) {
                var w = worldOf(t);
                if (v != null && v != t && w != null) v.sendBundle(org.domi.furnace.server.world.Region.playerPairing(w, org.domi.furnace.server.entity.EntityView.of(t)));
            } else if (op == TRACKER_REMOVE_PAIRING) {
                if (v != null && v != t) v.send(new org.domi.furnace.server.net.protocol.play.RemoveEntities(java.util.List.of(eid)));
            } else if (op == TRACKER_SEND_CHANGES) {
                t.runOnOwner(() -> {   // 대상 플레이어 주인 스레드에서(관찰자도 같은 region)
                    var r = t.ownerRegion;
                    if (r != null) r.sendPlayerChanges(t);
                });
            } else if (op == TRACKER_DETACH || op == TRACKER_ATTACH) {
                t.runOnOwner(() -> {
                    var r = t.ownerRegion;
                    if (r == null) return;
                    if (op == TRACKER_DETACH) r.detachPlayerTracking(t);
                    else r.attachPlayerTracking(t);
                });
            }
            return;
        }
        if (!(target instanceof EntityHandle eh) || !(eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e) || e.isRemoved()) return;
        var t = e.tracker;
        var level = e.level();
        if (level != null && (op == TRACKER_DETACH || op == TRACKER_ATTACH)) {
            if (op == TRACKER_DETACH) level.detachTracking(e);
            else level.attachTracking(e);
            return;
        }
        if (t == null || level == null) return;   // 레벨에 없거나 추적하지 않는 엔티티(표지) — 바닐라도 추적 표에 없다
        switch (op) {
            case TRACKER_UPDATE -> {
                if (v == null) return;
                v.releaseTrack(e.id(), false);   // 직접 부른 updatePlayer 는 붙잡기와 상관없이 다시 본다(Paper)
                level.refreshViews(e, v, false);
            }
            case TRACKER_REMOVE -> {
                if (v != null && t.isSeenBy(v)) {
                    t.removePlayer(v);
                    v.holdTrack(e.id(), false, level.trackHoldKey(e));   // Paper: 주변 플레이어가 바뀔 때까지 다시 보이지 않는다
                }
            }
            case TRACKER_REMOVED_ALL -> t.sendRemovedKeepViewers();
            case TRACKER_ADD_PAIRING -> { if (v != null) t.sendPairing(v); }
            case TRACKER_REMOVE_PAIRING -> { if (v != null) t.sendUnpairing(v); }
            case TRACKER_SEND_CHANGES -> t.sendChanges();
            default -> throw new IllegalArgumentException("tracker op " + op);
        }
    }

    private org.domi.furnace.server.world.World worldOf(Player p) {
        for (var w : host.core().worlds()) if (w.onlinePlayer(p.entityId()) == p) return w;
        return null;
    }

    @Override
    public java.util.List<org.domi.furnace.api.packet.ClientboundPacket> trackerPairing(Entity target) {
        java.util.List<org.domi.furnace.server.net.protocol.Packet> list;
        if (target instanceof PlayerHandle ph) {
            var w = worldOf(ph.handle());
            if (w == null) return java.util.List.of();
            list = org.domi.furnace.server.world.Region.playerPairing(w, org.domi.furnace.server.entity.EntityView.of(ph.handle()));
        } else if (target instanceof EntityHandle eh && eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e && !e.isRemoved() && e.tracker != null) {
            list = e.tracker.pairingPackets();
        } else {
            return java.util.List.of();
        }
        return host.packetsImpl().toApi(list);
    }

    @Override
    public double[] trackerSentState(Entity target) {
        if (target instanceof PlayerHandle ph) {
            // 플레이어는 관찰자 region 이 매 틱 모든 관찰자에게 지금 자리·회전을 보낸다 — 마지막으로 보낸 값은 공개된 지금 값(한 틱 안)
            var v = org.domi.furnace.server.entity.EntityView.of(ph.handle());
            // 서버는 플레이어 속도를 추적 패킷으로 보내지 않는다(스폰 묶음의 속도도 0) — 마지막으로 보낸 속도는 0
            return new double[] {v.x(), v.y(), v.z(), 0, 0, 0, packed(v.yaw()), packed(v.pitch()), packed(v.yaw())};
        }
        if (!(target instanceof EntityHandle eh) || !(eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e) || e.isRemoved() || e.tracker == null) return null;
        double[] s = e.tracker.sentState();
        return new double[] {s[0], s[1], s[2], s[3], s[4], s[5], unpack((int) s[6]), unpack((int) s[7]), unpack((int) s[8])};
    }

    /** Mth.packDegrees 뒤 unpackDegrees: 256 분할로 내린 각도(도). */
    private static double packed(float deg) { return unpack((int) Math.floor(deg * 256.0F / 360.0F)); }

    /** Mth.unpackDegrees(byte): 부호 있는 바이트 × 360 / 256. */
    private static double unpack(int rotp) { return (byte) rotp * 360.0F / 256.0F; }


    @Override
    public int[] sleepCounts(org.domi.furnace.api.world.World world) {
        var st = worldHandle(world).handle().sleepStatus();
        synchronized (st) {
            return new int[] {st.activePlayers(), st.amountSleeping()};
        }
    }

    @Override
    public boolean sleepUpdate(org.domi.furnace.api.world.World world, java.util.List<java.util.UUID> players) {
        var w = worldHandle(world).handle();
        return w.sleepStatus().update(playersHere(w, players));
    }

    @Override
    public boolean sleepEnoughDeep(org.domi.furnace.api.world.World world, int percentage, java.util.List<java.util.UUID> players) {
        var w = worldHandle(world).handle();
        return w.sleepStatus().areEnoughDeepSleeping(percentage, playersHere(w, players));
    }

    @Override
    public void sleepRemoveAll(org.domi.furnace.api.world.World world) { worldHandle(world).handle().sleepStatus().removeAllSleepers(); }

    @Override
    public void updateSleepingPlayerList(org.domi.furnace.api.world.World world) { worldHandle(world).handle().updateSleepingPlayerList(); }

    /** 그 UUID 들 가운데 그 차원에 있는 플레이어(목록 순서대로 — 없는 이는 빠진다). */
    private static java.util.List<Player> playersHere(org.domi.furnace.server.world.World w, java.util.List<java.util.UUID> ids) {
        java.util.Map<java.util.UUID, Player> here = new java.util.HashMap<>();
        for (Player p : w.playersHere()) here.put(p.uuid(), p);
        java.util.List<Player> out = new java.util.ArrayList<>(ids.size());
        for (java.util.UUID id : ids) {
            Player p = here.get(id);
            if (p != null) out.add(p);
        }
        return out;
    }

    @Override
    public Boolean changeGameMode(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.entity.GameMode mode,
                                  org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause cause, boolean whole) {
        return ((PlayerHandle) player).handle().vitals().changeGameMode(org.domi.furnace.server.world.GameMode.byId(mode.id()), cause, null, whole);
    }

    @Override
    public ChatSession chatSession(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) return null;
        return ChatSigningImpl.view(ph.handle().chat().announcedSession());
    }

    @Override
    public KeepAlive keepAlive(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) return null;
        var k = org.domi.furnace.server.net.KeepAliveState.of(ph.handle().connection());
        if (k == null) return null;
        return new KeepAlive() {
            @Override public long time() { return k.time(); }
            @Override public void time(long millis) { k.time(millis); }
            @Override public boolean pending() { return k.pending(); }
            @Override public void pending(boolean value) { k.pending(value); }
            @Override public long challenge() { return k.challenge(); }
            @Override public void challenge(long value) { k.challenge(value); }
            @Override public boolean closed() { return k.closed(); }
            @Override public void closed(boolean value) { k.closed(value); }
            @Override public long closedTime() { return k.closedTime(); }
            @Override public void closedTime(long millis) { k.closedTime(millis); }
        };
    }

    @Override
    public boolean allowUse(org.domi.furnace.api.entity.Player player, long millis) {
        return !(player instanceof PlayerHandle ph) || org.domi.furnace.server.net.KeepAliveState.allowUse(ph.handle().connection(), millis);
    }

    @Override
    public double[] moveEventBase(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph) || !ph.handle().moveEventBaseSet()) return null;
        var p = ph.handle();
        return new double[] {p.moveEventX(), p.moveEventY(), p.moveEventZ(), p.moveEventYaw(), p.moveEventPitch()};
    }

    @Override
    public boolean awaitingTeleport(org.domi.furnace.api.entity.Player player) {
        return player instanceof PlayerHandle ph && org.domi.furnace.server.net.KeepAliveState.awaitingTeleport(ph.handle().connection());
    }

    @Override
    public void setLatency(org.domi.furnace.api.entity.Player player, int millis) {
        if (player instanceof PlayerHandle ph) ph.handle().setLatencyMs(millis);
    }

    private org.domi.furnace.server.players.StoredUserList<?, ?> storedList(String list) {
        var l = host.core().lists();
        return switch (list) {
            case "ops" -> l.getOps();
            case "banned-players" -> l.getBans();
            case "banned-ips" -> l.getIpBans();
            case "whitelist" -> l.getWhiteList();
            default -> throw new IllegalArgumentException("unknown stored user list: " + list);
        };
    }

    @Override
    public java.util.Map<String, String> storedUserEntries(String list) { return storedList(list).entriesJson(); }

    @Override
    public String storedUserEntry(String list, String key) { return storedList(list).entryJson(key); }

    @Override
    public void putStoredUserEntry(String list, String key, String json) { storedList(list).putJson(key, json); }

    @Override
    public void removeStoredUserEntry(String list, String key) { storedList(list).removeKey(key); }

    @Override
    public void reloadStoredUserList(String list) throws java.io.IOException { storedList(list).load(); }

    @Override
    public void storeWhiteList(boolean value) { host.core().settings().update(p -> p.whiteList.with(value)); }

    @Override
    public void setMaxPlayers(int max) { host.core().maxPlayers(max); }

    @Override
    public String motdRaw() { return host.core().motdRaw(); }

    @Override
    public void setMotd(String raw) { host.core().motdRaw(raw); }

    @Override
    public void setWhitelistEnforced(boolean value) { host.core().enforceWhitelist(value); }

    @Override
    public byte[] serverIconPng() {
        String uri = host.core().faviconDataUri();
        if (uri == null) return null;
        return java.util.Base64.getDecoder().decode(uri.substring(uri.indexOf(',') + 1));
    }

    @Override
    public void setAllowFlight(boolean value) { host.core().allowFlight(value); }

    @Override
    public boolean pvpSetting() { return host.core().pvpSetting(); }

    @Override
    public void setPvpSetting(boolean value) { host.core().pvpSetting(value); }

    @Override
    public void setOnlineMode(boolean value) { host.core().onlineMode(value); }

    @Override
    public boolean preventProxyConnections() { return host.core().requireLogin().preventProxyConnections(); }

    @Override
    public void setPreventProxyConnections(boolean value) { host.core().requireLogin().preventProxyConnections(value); }

    @Override
    public java.security.KeyPair loginKeyPair() { return host.core().requireLogin().keyPair(); }

    @Override
    public void setLoginKeyPair(java.security.KeyPair keys) { host.core().requireLogin().keyPair(keys); }

    @Override
    public void setIdleTimeout(int minutes) { host.core().settings().update(p -> p.playerIdleTimeout.with(minutes)); }

    @Override
    public void setDefaultGameMode(String mode) {
        for (var m : org.domi.furnace.server.world.GameMode.values()) {
            if (m.key().equals(mode)) {
                host.core().setDefaultGameMode(m);
                return;
            }
        }
        throw new IllegalArgumentException("unknown game mode " + mode);
    }

    @Override
    public EntityTypeMeta entityTypeMeta(String typeKey) {
        var i = org.domi.furnace.server.entity.spawn.EntityMeta.of(typeKey);
        return new EntityTypeMeta(i.category().key(), i.canSummon(), i.canSpawnFarFromPlayer(), i.fireImmune());
    }

    @Override
    public boolean entityTrackDeltas(String typeKey) {
        var t = org.domi.furnace.server.entity.EntityType.byName(typeKey);
        return t != null && t.trackDeltas();
    }

    @Override
    public EntityTypeProps entityTypeProps(String typeKey) {
        var i = org.domi.furnace.server.entity.EntityTypeProps.of(typeKey);
        return i == null ? null : new EntityTypeProps(i.width(), i.height(), i.eyeHeight(), i.fixed(), i.clientTrackingRange(), i.updateInterval(),
                i.spawnDimensionsScale(), i.features(), i.immuneTo(), i.attachments());
    }

    // ------------------------------------------------------------------ 공용

    static <H> H cast(Object o, Class<H> type, String what) {
        java.util.Objects.requireNonNull(type, "type");
        if (!type.isInstance(o)) {
            throw new ClassCastException("the internal object of " + what + " is " + o.getClass().getName() + ", not a " + type.getName());
        }
        return type.cast(o);
    }

    private static <T> CompletableFuture<T> failed(Throwable t) { return RegionFuture.wrap(CompletableFuture.failedFuture(t)); }

    private WorldHandle worldHandle(org.domi.furnace.api.world.World w) {
        if (w instanceof WorldHandle wh) return wh;
        throw new IllegalArgumentException("not a world handle created by the Furnace server: " + w);
    }

    // ------------------------------------------------------------------ 엔티티

    @Override
    public <H, T> CompletableFuture<T> withEntity(Entity entity, Class<H> type, Function<? super H, ? extends T> action) {
        java.util.Objects.requireNonNull(type, "type");
        java.util.Objects.requireNonNull(action, "action");
        if (entity instanceof PlayerHandle ph) {
            Player p = ph.handle();
            if (p.isDisconnected()) return failed(new IllegalStateException("disconnected player: " + p.name()));
            RegionFuture<T> f = new RegionFuture<>();
            p.runOnOwner(() -> {
                try {
                    f.complete(action.apply(cast(p, type, "player " + p.name())));
                } catch (Throwable t) {
                    f.completeExceptionally(t);
                }
            });
            return f;
        }
        if (entity instanceof EntityHandle eh) {
            return eh.onEntity(e -> action.apply(cast(e, type, "entity " + eh.type())), null, true);
        }
        return failed(ChunkInternalsImpl.ForeignEntity.reject(entity, "not an entity handle created by the Furnace server"));
    }

    @Override
    public <H> H entityNow(Entity entity, Class<H> type) {
        if (entity instanceof PlayerHandle ph) {
            Player p = ph.handle();
            if (p.isDetached()) return type.isInstance(p) ? type.cast(p) : cast(p, type, "player " + p.name());   // 플러그인이 만든 월드 밖 플레이어는 어느 region 의 것도 아니다
            org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion);   // 전역 빌림 구간이면 그 플레이어의 region 을 빌린다
            Region r = p.ownerRegion;
            if (r == null || !r.ownsPlayer(p)) throw notOwner("player " + p.name());
            return type.isInstance(p) ? type.cast(p) : cast(p, type, "player " + p.name());
        }
        if (entity instanceof EntityHandle eh) {
            // 지워지면 대기열이 엔티티를 놓는다 — 그 뒤에는 핸들이 기억한 마지막 객체(Paper 는 참조를 든 플러그인이 계속 읽고 쓴다)
            var e = eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity now ? now : eh.lastServerEntity();
            // 대기열까지 놓은 엔티티는 어느 region 도 움직이지 않는다 — 핸들의 isOwnedByCurrentThread 처럼 비동기 스레드에서도 읽고 쓴다
            boolean released = e != null && e.isRemoved() && !(eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity);
            if (e == null || (eh.tasks().owner() != e || e.isRemoved()) && !released && !(e.isRemoved() && ownsRemoved(e))) {
                throw new IllegalStateException("the entity is gone: " + eh.uniqueId());
            }
            if (!e.isRemoved() && !ownsOnCurrentThread(e)) throw notOwner("entity " + eh.type());
            return type.isInstance(e) ? type.cast(e) : cast(e, type, "entity " + eh.type());
        }
        throw ChunkInternalsImpl.ForeignEntity.reject(entity, "not an entity handle created by the Furnace server");
    }

    private static ThreadOwnershipException notOwner(String what) {
        return new ThreadOwnershipException("not on the region thread that owns " + what + " (current thread: " + Thread.currentThread().getName()
                + ") - use withEntity or call it inside an entityScheduler() task");
    }

    /** 지금 스레드가 e 를 가진 region 을 돌리는 중인가 — e 가 있는 청크의 주인 region 이 이 스레드이고 그 region 에 e 가 들어 있어야 한다. */
    /** 지워진 엔티티(취소된 발사 등): Paper 처럼 계속 읽고 쓴다. 판정은 핸들의 isOwnedByCurrentThread 와 같다. */
    private boolean ownsRemoved(org.domi.furnace.server.entity.Entity e) {
        return org.domi.furnace.server.world.RegionBorrow.claimEntity(e) || e.level().isOwnerThread();
    }

    private boolean ownsOnCurrentThread(org.domi.furnace.server.entity.Entity e) {
        World w = host.core().world(e.dimensionKey());
        if (w == null) return false;
        ChunkPos cp = ChunkPos.ofBlock(e.x(), e.z());
        org.domi.furnace.server.world.RegionBorrow.claimChunk(w, cp.x(), cp.z());   // 전역 빌림 구간이면 그 region 을 빌린다
        Region r = w.regionizer().ownerOf(cp.x(), cp.z());
        if (r == null || !r.isOwnerThread() || r.level() == null) return false;
        var here = r.level().entities().get(e.uuid());
        // 스폰 이벤트처럼 아직 레벨 목록에 오르기 전에도 그 레벨을 도는 스레드의 것이다(EntityHandle#stateNow 와 같다 — Paper 는 이때도 읽고 쓴다)
        return here == e || here == null && !e.isRemoved() && e.level() == r.level();
    }

    @Override
    public Entity wrapEntity(Object internalEntity) {
        if (internalEntity instanceof Player p) return host.player(p);   // 플레이어 핸들은 아무 스레드에서 안전하다
        if (internalEntity instanceof org.domi.furnace.server.entity.Entity e) {
            if (!ownsOnCurrentThread(e)) throw notOwner("entity " + e.type().name());
            return EntityHandle.of(host, e);
        }
        throw new IllegalArgumentException("not a server entity: " + (internalEntity == null ? "null" : internalEntity.getClass().getName()));
    }

    // ------------------------------------------------------------------ 칸·region

    @Override
    public <H, T> CompletableFuture<T> withLevel(org.domi.furnace.api.world.World world, BlockPos pos, Class<H> type, Function<? super H, ? extends T> action) {
        java.util.Objects.requireNonNull(type, "type");
        java.util.Objects.requireNonNull(action, "action");
        World w = worldHandle(world).handle();
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        CompletableFuture<T> f = w.submitAtOwnedChunk(cp, r -> {
            if (!r.chunkLoaded(cp) || r.level() == null) throw new IllegalStateException("the chunk is not loaded: " + cp);
            return action.apply(cast(r.level(), type, "the level at " + pos));
        });
        return f != null ? RegionFuture.wrap(f) : failed(new IllegalStateException("the chunk is not loaded: " + cp));
    }

    @Override
    public <H> H levelNow(org.domi.furnace.api.world.World world, BlockPos pos, Class<H> type) {
        World w = worldHandle(world).handle();
        ChunkPos cp = new ChunkPos(pos.chunkX(), pos.chunkZ());
        org.domi.furnace.server.world.RegionBorrow.claimChunk(w, cp.x(), cp.z());   // 전역 빌림 구간이면 그 region 을 빌린다
        Region r = w.regionizer().ownerOf(cp.x(), cp.z());
        if (r == null || !r.isOwnerThread()) {
            throw new ThreadOwnershipException("not on the region thread that owns the cell " + pos + " (current thread: " + Thread.currentThread().getName() + ") - use withLevel");
        }
        if (!r.chunkLoaded(cp) || r.level() == null) throw new IllegalStateException("the chunk is not loaded: " + cp);
        return cast(r.level(), type, "the level at " + pos);
    }

    // ------------------------------------------------------------------ 월드·서버

    @Override
    public <H> H world(org.domi.furnace.api.world.World world, Class<H> type) {
        return cast(worldHandle(world).handle(), type, "world " + world.dimension());
    }

    @Override
    public <H> H server(Class<H> type) { return cast(host.core(), type, "server"); }

    @Override
    public <H, T> CompletableFuture<T> withServer(Class<H> type, Function<? super H, ? extends T> action) {
        java.util.Objects.requireNonNull(type, "type");
        java.util.Objects.requireNonNull(action, "action");
        var core = host.core();
        return RegionFuture.wrap(core.scheduler().global().submit(() -> action.apply(cast(core, type, "server"))));
    }


    @Override
    public org.domi.furnace.api.internal.ChunkInternals chunks() {
        noteCaller();   // 플러그인이 다리를 직접 꺼내 쓰면 남긴다(호환 계층이 꺼낼 때는 남기지 않는다)
        return chunks;
    }

    @Override
    public org.domi.furnace.api.internal.PacketCodecInternals packetCodec() { return packetCodec; }

    @Override
    public org.domi.furnace.api.internal.BlockStateInternals blockStates() { return blockStates; }

    private final ScratchWorldsImpl scratchWorlds = new ScratchWorldsImpl(this::hostRef);

    private PluginHost hostRef() { return host; }

    @Override
    public org.domi.furnace.api.internal.ScratchWorlds scratchWorlds() { return scratchWorlds; }

    private final FeatureInternalsImpl features = new FeatureInternalsImpl();

    @Override
    public org.domi.furnace.api.internal.FeatureInternals features() { return features; }

    @Override
    public org.domi.furnace.api.internal.TemplateStore templateStore(org.domi.furnace.api.world.World world) { return new TemplateStoreImpl(StructuresImpl.managerOf(world)); }

    private final ScoreboardInternalsImpl scoreboards;

    @Override
    public org.domi.furnace.api.internal.ScoreboardInternals scoreboards() { return scoreboards.bridge(); }

    private final StatsInternalsImpl stats;

    @Override
    public org.domi.furnace.api.internal.StatsInternals stats() { return stats; }

    // ---- 함수(호환 계층 ServerFunctionManager·ServerFunctionLibrary)

    @Override
    public java.util.List<String> functionNames() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (var id : host.core().functions().library().functions().keySet()) out.add(id.toString());
        return out;
    }

    @Override
    public java.util.List<String> functionTagNames() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (var id : host.core().functions().library().tagIds()) out.add(id.toString());
        return out;
    }

    @Override
    public java.util.List<String> functionTag(String tag) {
        var id = org.domi.furnace.server.data.ResourceId.tryParse(java.util.Objects.requireNonNull(tag, "tag"));
        if (id == null) return java.util.List.of();
        java.util.List<String> out = new java.util.ArrayList<>();
        for (var f : host.core().functions().library().tag(id)) out.add(f.id().toString());
        return out;
    }

    @Override
    public boolean runFunction(String id, org.domi.furnace.api.nbt.NbtCompound args, org.domi.furnace.api.command.CommandSourceView where,
                               int permission, boolean silent) {
        var rid = org.domi.furnace.server.data.ResourceId.tryParse(java.util.Objects.requireNonNull(id, "id"));
        java.util.Objects.requireNonNull(where, "where");
        var core = host.core();
        if (rid == null || core.functions().library().function(rid).isEmpty()) return false;
        if (args != null) throw new UnsupportedOperationException("function macros are not available in " + org.domi.furnace.api.GameVersion.MINECRAFT);
        Runnable run = () -> core.functions().library().function(rid).ifPresent(f -> {
            var src = VanillaArgs.source(host, where);
            if (permission >= 0 && permission != src.permissionLevel()) src = src.withPermission(permission);
            if (silent) src = src.withSilent();
            core.functions().execute(f, src);
        });
        if (org.domi.furnace.server.sched.GlobalThread.isGlobalThread()) {
            run.run();
        } else if (org.domi.furnace.server.world.Regionizer.isRegionWorkerThread()) {
            core.scheduler().global().submit(() -> { run.run(); return null; });   // region 은 전역을 기다리지 않는다(서로 기다림 방지)
        } else {
            RegionFuture.wrap(core.scheduler().global().submit(() -> { run.run(); return null; })).join();
        }
        return true;
    }

    // ---- NMS 명령 디스패처 다리(호환 계층의 바닐라 Commands·CommandDispatcher)

    /** 실행 자리 → 서버 출처(권한·조용히). */
    private org.domi.furnace.server.command.CommandSource commandSource(org.domi.furnace.api.command.CommandSourceView where, int permission, boolean silent) {
        var src = VanillaArgs.source(host, java.util.Objects.requireNonNull(where, "where"));
        if (permission >= 0 && permission != src.permissionLevel()) src = src.withPermission(permission);
        if (silent) src = src.withSilent();
        return src;
    }

    private static String stripSlash(String line) {
        java.util.Objects.requireNonNull(line, "line");
        return line.startsWith("/") ? line.substring(1) : line;
    }

    @Override
    public int executeCommand(String line, org.domi.furnace.api.command.CommandSourceView where, int permission, boolean silent) {
        String cmd = stripSlash(line);
        java.util.Objects.requireNonNull(where, "where");
        var core = host.core();
        java.util.function.Supplier<Integer> run = () -> {
            var d = core.commands().getDispatcher();
            try {
                return d.execute(d.parse(cmd, commandSource(where, permission, silent)));
            } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException e) {
                throw VanillaArgs.error(e);
            }
        };
        if (org.domi.furnace.server.sched.GlobalThread.isGlobalThread()) return run.get();
        if (org.domi.furnace.server.world.Regionizer.isRegionWorkerThread()) {
            performCommand(cmd, where, permission, silent);   // region 은 전역을 기다리지 않는다(서로 기다림 방지)
            return 0;
        }
        try {
            return core.scheduler().global().submit(run).join();
        } catch (java.util.concurrent.CompletionException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error err) throw err;
            throw e;
        }
    }

    @Override
    public int performCommand(String line, org.domi.furnace.api.command.CommandSourceView where, int permission, boolean silent) {
        String cmd = stripSlash(line);
        java.util.Objects.requireNonNull(where, "where");
        var core = host.core();
        if (org.domi.furnace.server.sched.GlobalThread.isGlobalThread()) {
            return core.commands().performForResult(commandSource(where, permission, silent), cmd);
        }
        try {
            core.scheduler().global().execute(() -> core.commands().performPrefixedCommand(commandSource(where, permission, silent), cmd));
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // 종료 중: 명령을 버린다(서버 Commands 와 같다)
        }
        return 0;
    }

    @Override
    public org.domi.furnace.api.command.CommandParseException parseCommand(String line, org.domi.furnace.api.command.CommandSourceView where, int permission) {
        var d = host.core().commands().getDispatcher();
        try {
            org.domi.furnace.server.command.Commands.validateParseResults(d.parse(java.util.Objects.requireNonNull(line, "line"), commandSource(where, permission, false)));
            return null;
        } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException e) {
            return VanillaArgs.error(e);
        }
    }

    @Override
    public CompletableFuture<java.util.List<org.domi.furnace.api.command.CommandBuilder.Suggestion>> suggestCommand(
            String line, int cursor, org.domi.furnace.api.command.CommandSourceView where, int permission) {
        java.util.Objects.requireNonNull(line, "line");
        if (cursor < 0 || cursor > line.length()) throw new IndexOutOfBoundsException("cursor " + cursor);
        var d = host.core().commands().getDispatcher();
        return d.getCompletionSuggestions(d.parse(line, commandSource(where, permission, false)), cursor).thenApply(s -> {
            java.util.List<org.domi.furnace.api.command.CommandBuilder.Suggestion> out = new java.util.ArrayList<>(s.getList().size());
            for (var x : s.getList()) {
                out.add(new org.domi.furnace.api.command.CommandBuilder.Suggestion(x.getRange().start(), x.getRange().end(), x.getText(), x.getTooltip(),
                        x instanceof org.domi.furnace.server.command.brigadier.IntegerSuggestion));
            }
            return out;
        });
    }

    @Override
    public boolean canUseCommand(String name, org.domi.furnace.api.command.CommandSourceView where, int permission) {
        var n = host.core().commands().getDispatcher().getRoot().getChild(java.util.Objects.requireNonNull(name, "name"));
        return n != null && n.canUse(commandSource(where, permission, false));
    }

    private final ChatInternalsImpl chat;
    private final PlayerLifecycleImpl lifecycle;

    private final RegistryInternalsImpl registries = new RegistryInternalsImpl(this::hostRef);

    @Override
    public org.domi.furnace.api.internal.RegistryInternals registries() { return registries; }

    private final GeneratorInternalsImpl generators = new GeneratorInternalsImpl();

    @Override
    public org.domi.furnace.api.internal.GeneratorInternals generators() { return generators; }

    @Override
    public org.domi.furnace.api.internal.LevelInternals levels() { return levels; }

    @Override
    public ChatInternalsImpl chat() { return chat; }

    @Override
    public PlayerLifecycleImpl lifecycle() { return lifecycle; }

    @Override
    public org.domi.furnace.api.internal.ConnectionInternals connection(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a player of this server: " + player);
        return ph.handle().channel() == null ? null : new ConnectionInternalsImpl(host.packetsImpl(), ph.handle());
    }

    @Override
    public void onChannelOpen(org.domi.furnace.api.internal.ChannelHook hook) {
        host.core().channelHooks(hook == null ? null : new org.domi.furnace.server.net.ChannelHooks() {
            @Override
            public void opened(io.netty.channel.Channel channel) { hook.opened(channel); }

            @Override
            public void compressed(io.netty.channel.Channel channel) { hook.compressed(channel); }

            @Override
            public void entering(io.netty.channel.Channel channel, org.domi.furnace.server.entity.Player player) { hook.entering(channel, host.player(player)); }
        });
    }

    @Override
    public void acceptChannel(Object channel, java.util.function.Supplier<java.net.SocketAddress> remote) {
        var acceptor = host.core().channelAcceptor();
        if (acceptor == null) throw new IllegalStateException("the network server is not running");
        acceptor.accept((io.netty.channel.Channel) channel, remote);
    }

    @Override
    public org.domi.furnace.api.internal.WireInternals wire(Object channel) {
        var access = new org.domi.furnace.server.net.WireAccess((io.netty.channel.Channel) channel);
        return new org.domi.furnace.api.internal.WireInternals() {
            @Override
            public Stage stage() {
                return switch (access.stage()) {
                    case HANDSHAKE -> Stage.HANDSHAKE;
                    case STATUS -> Stage.STATUS;
                    case LOGIN -> Stage.LOGIN;
                    case PLAY -> Stage.PLAY;
                };
            }

            @Override
            public boolean admit() { return access.admit(); }

            @Override
            public boolean defer(Runnable task) { return access.defer(task); }

            @Override
            public void verify(java.util.UUID id, String name, java.util.List<String[]> properties, java.net.SocketAddress address) {
                access.verify(id, name, properties, address);
            }

            @Override
            public boolean encrypted() { return access.encrypted(); }

            @Override
            public void encrypt(javax.crypto.SecretKey secret) throws java.security.GeneralSecurityException { access.encrypt(secret); }

            @Override
            public void dropped() { access.dropped(); }
        };
    }

    @Override
    public org.domi.furnace.api.internal.SharedFrame sharedFrame(Object message) {
        return message instanceof org.domi.furnace.server.net.io.CompressionEncoder.Precompressed p && p.body() != null
                ? new org.domi.furnace.api.internal.SharedFrame(p, p.packetId(), p.body()) : null;
    }

    @Override
    public org.domi.furnace.api.world.World wrapWorld(Object internalWorld) {
        if (internalWorld instanceof World w) {
            WorldHandle h = host.worldHandle(w.dimension());
            if (h != null && h.handle() == w) return h;
            h = scratchWorlds.handleOf(w);
            if (h != null) return h;
        }
        throw new IllegalArgumentException("not a world of this server: " + (internalWorld == null ? "null" : internalWorld.getClass().getName()));
    }

    /** 데이터 팩 저장소(없는 서버면 null). */
    private org.domi.furnace.server.data.PackRepository packs() {
        var m = host.core().dataPacks();
        return m == null ? null : m.repository();
    }

    @Override
    public PackPlacement packPlacement(String id) {
        var repo = packs();
        var p = repo == null ? null : repo.pack(java.util.Objects.requireNonNull(id, "id"));
        if (p == null) return null;
        // 바닐라 ServerPacksSource: 바닐라 팩은 KnownPack "core", 기능 팩·Paper 팩은 제 이름. 폴더·플러그인 팩은 없음.
        String known = switch (p.source()) {
            case BUILT_IN -> org.domi.furnace.server.data.PackRepository.VANILLA.equals(p.id()) ? "core" : p.id();
            case FEATURE -> p.id();
            default -> null;
        };
        return new PackPlacement(p.fixedPosition(), p.defaultPosition() == org.domi.furnace.server.data.Pack.Position.TOP,
                java.util.List.of(), known);   // 1.20.1 에는 겹침 폴더가 없다
    }

    @Override
    public long playPacketsProcessed() { return org.domi.furnace.server.net.ConnectionHandler.playPacketsProcessed(); }

    @Override
    public PackFiles packOpen(String id) {
        var repo = packs();
        var p = repo == null ? null : repo.pack(java.util.Objects.requireNonNull(id, "id"));
        if (p == null) return null;
        var open = p.open();
        return new PackFiles() {
            @Override
            public java.util.concurrent.Callable<java.io.InputStream> root(String path) {
                var s = open.getRootResource(path);
                return s == null ? null : s::get;
            }

            @Override
            public java.util.concurrent.Callable<java.io.InputStream> resource(String namespace, String path) {
                var rid = org.domi.furnace.server.data.ResourceId.tryBuild(namespace, path);
                var s = rid == null ? null : open.getResource(rid);
                return s == null ? null : s::get;
            }

            @Override
            public void list(String namespace, String dir, java.util.function.BiConsumer<String, java.util.concurrent.Callable<java.io.InputStream>> out) {
                open.listResources(namespace, dir, (rid, s) -> out.accept(rid.namespace() + ":" + rid.path(), s::get));
            }

            @Override
            public java.util.Set<String> namespaces() { return open.namespaces(); }

            @Override
            public void close() { open.close(); }
        };
    }

    @Override
    public void packSetSelected(java.util.Collection<String> ids) {
        var repo = packs();
        if (repo == null) throw new UnsupportedOperationException("this server has no data packs");
        repo.setSelected(java.util.List.copyOf(ids));
    }

    @Override
    public boolean packAdd(String id) {
        var repo = packs();
        return repo != null && repo.addPack(java.util.Objects.requireNonNull(id, "id"));
    }

    @Override
    public boolean packRemove(String id) {
        var repo = packs();
        return repo != null && repo.removePack(java.util.Objects.requireNonNull(id, "id"));
    }

    @Override
    public CompletableFuture<Void> reloadDataPacks(java.util.Collection<String> ids, boolean plugin) {
        return reloadDataPacks(ids, plugin ? org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause.PLUGIN
                : org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause.COMMAND);
    }

    @Override
    public CompletableFuture<Void> reloadDataPacksQuietly(java.util.Collection<String> ids) { return reloadDataPacks(ids, null); }

    /** cause 가 null 이면 다시 읽기 이벤트를 부르지 않는다. */
    private CompletableFuture<Void> reloadDataPacks(java.util.Collection<String> ids, org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause cause) {
        var core = host.core();
        var m = core.dataPacks();
        if (m == null) throw new UnsupportedOperationException("this server has no data packs");
        // 다시 읽기 리스너가 전역에 넘긴 일(명령 트리 알림·이벤트)이 끝난 뒤 완료 — 전역 실행기는 들어온 차례대로 돈다
        return m.reload(java.util.List.copyOf(ids), java.util.concurrent.ForkJoinPool.commonPool(), cause)
                .thenCompose(v -> {
                    var done = new CompletableFuture<Void>();
                    core.scheduler().global().execute(() -> done.complete(null));
                    return done;
                });
    }

    // ------------------------------------------------------------------ 다시 읽히는 데이터 원문(NMS MinecraftServer.resources 다리)

    /** 서버 원문 한 벌과 그걸 옮긴 API 값(서버 쪽이 같은 객체면 같은 값을 돌려준다). */
    private record SourcesPair(org.domi.furnace.server.data.JsonSources from, DataSources to) {}

    private volatile SourcesPair advancementPair, recipePair;

    private static SourcesPair pair(SourcesPair last, org.domi.furnace.server.data.JsonSources s) {
        if (last != null && last.from == s) return last;
        return new SourcesPair(s, new DataSources(s.order(), s.fromPacks(), s.json()));
    }

    @Override
    public DataSources advancementSources() {
        var m = host.core().dataPacks();
        var a = m == null ? null : m.advancements();
        if (a == null) return null;
        var p = advancementPair = pair(advancementPair, a.sources());
        return p.to;
    }

    @Override
    public DataSources recipeSources() {
        var m = host.core().dataPacks();
        var r = m == null ? null : m.recipes();
        if (r == null) return null;
        var p = recipePair = pair(recipePair, r.sources());
        return p.to;
    }

    /** 마지막으로 만든 자원 보기(같은 서버 자원 관리자면 같은 객체). */
    private volatile ResourcesView resourcesView;

    @Override
    public DataResources dataResources() {
        var m = host.core().dataPacks();
        var rm = m == null ? null : m.resources();
        if (rm == null) return null;
        var v = resourcesView;
        if (v == null || v.rm != rm) resourcesView = v = new ResourcesView(rm);
        return v;
    }

    /** 서버 자원 관리자 보기 — id 는 바닐라 ResourceLocation 꼴 글. */
    private record ResourcesView(org.domi.furnace.server.data.ResourceManager rm) implements DataResources {
        private static org.domi.furnace.server.data.ResourceId id(String s) { return org.domi.furnace.server.data.ResourceId.parse(s); }

        private static Resource res(org.domi.furnace.server.data.ResourceManager.Resource r) {
            return new Resource(r.packId(), r.open()::get);
        }

        @Override
        public java.util.List<String> packIds() { return rm.packIds(); }

        @Override
        public java.util.Set<String> namespaces() { return java.util.Collections.unmodifiableSet(rm.namespaces()); }

        @Override
        public java.util.Optional<Resource> resource(String id) { return rm.getResource(id(id)).map(ResourcesView::res); }

        @Override
        public java.util.List<Resource> stack(String id) { return rm.getResourceStack(id(id)).stream().map(ResourcesView::res).toList(); }

        @Override
        public java.util.Map<String, Resource> list(String dir, java.util.function.Predicate<String> accept) {
            java.util.Map<String, Resource> out = new java.util.LinkedHashMap<>();
            rm.listResources(dir, r -> accept.test(r.toString())).forEach((k, v) -> out.put(k.toString(), res(v)));
            return out;
        }

        @Override
        public java.util.Map<String, java.util.List<Resource>> listStacks(String dir, java.util.function.Predicate<String> accept) {
            java.util.Map<String, java.util.List<Resource>> out = new java.util.LinkedHashMap<>();
            rm.listResourceStacks(dir, r -> accept.test(r.toString())).forEach((k, v) -> out.put(k.toString(), v.stream().map(ResourcesView::res).toList()));
            return out;
        }
    }
}
