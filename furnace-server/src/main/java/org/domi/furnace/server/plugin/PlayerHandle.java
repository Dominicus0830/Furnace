// 플러그인이 보는 플레이어 — 서버 Player 를 감싼다. 상태 변경은 스레드 안전한 PlayerVitals·패킷 전송으로 간다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.server.i18n.Lang;
import java.net.InetSocketAddress;
import java.util.Locale;
import java.util.UUID;
import org.domi.furnace.api.audience.Title;
import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.permission.PermissionAttachment;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.ClearTitles;
import org.domi.furnace.server.net.protocol.play.Disconnect;
import org.domi.furnace.server.net.protocol.play.TabListHeaderFooter;
import org.domi.furnace.server.net.protocol.play.TextOnlyPacket;
import org.domi.furnace.server.net.protocol.play.TitleTimes;

public final class PlayerHandle implements org.domi.furnace.api.entity.Player {

    private final Player p;
    private final PluginHost host;
    private final PermissibleBase perms;

    /** 이식 다리(PortGuards.onMenu)용: 이 플레이어가 지금 있는 서버 월드(없으면 null). */
    public org.domi.furnace.server.world.World serverWorldNow() { return host.core().world(p.dimension()); }

    PlayerHandle(Player p, PluginHost host) {
        this.p = p;
        this.host = host;
        this.perms = new PermissibleBase(host.permissionsImpl(), this::isOp);
    }

    @Override
    public void sendPacket(org.domi.furnace.api.packet.ClientboundPacket packet) { host.packets().send(this, packet); }

    @Override
    public void hideEntity(org.domi.furnace.api.plugin.FurnacePlugin plugin, org.domi.furnace.api.entity.Entity target) { host.entityViews().hide(plugin, this, target); }

    @Override
    public void showEntity(org.domi.furnace.api.plugin.FurnacePlugin plugin, org.domi.furnace.api.entity.Entity target) { host.entityViews().show(plugin, this, target); }

    @Override
    public boolean canSee(org.domi.furnace.api.entity.Entity target) { return host.entityViews().canSee(this, target); }

    /** 서버 내부 플레이어. */
    public Player handle() { return p; }

    PermissibleBase perms() { return perms; }

    private ServerCore core() { return host.core(); }

    @Override
    public String name() { return p.name(); }

    @Override
    public UUID uniqueId() { return p.uuid(); }

    @Override
    public java.util.List<org.domi.furnace.api.entity.ProfileProperty> profileProperties() {
        java.util.List<org.domi.furnace.api.entity.ProfileProperty> out = new java.util.ArrayList<>();
        for (var q : p.profileProperties()) out.add(new org.domi.furnace.api.entity.ProfileProperty(q.name(), q.value(), q.signature()));
        return java.util.List.copyOf(out);
    }

    @Override
    public int entityId() { return p.entityId(); }

    @Override
    public org.domi.furnace.api.entity.ProfileData profile() {
        var g = p.profile();
        java.util.List<org.domi.furnace.api.entity.ProfileProperty> props = new java.util.ArrayList<>();
        for (var q : g.properties()) props.add(new org.domi.furnace.api.entity.ProfileProperty(q.name(), q.value(), q.signature()));
        return new org.domi.furnace.api.entity.ProfileData(g.id(), g.name(), props);
    }

    @Override
    public void profile(org.domi.furnace.api.entity.ProfileData profile) {
        java.util.Objects.requireNonNull(profile, "profile");
        // Paper CraftPlayerProfile 도 16자 넘는 이름을 받지 않는다(탭 항목 이름 칸 최대 16자 — 넘으면 클라이언트가 끊긴다)
        if (profile.name().length() > 16) throw new IllegalArgumentException("Name cannot be longer than 16 characters");
        java.util.List<org.domi.furnace.server.players.GameProfile.Property> props = new java.util.ArrayList<>();
        for (var q : profile.properties()) props.add(new org.domi.furnace.server.players.GameProfile.Property(q.name(), q.value(), q.signature()));
        p.changeProfile(new org.domi.furnace.server.players.GameProfile(profile.id(), profile.name(), java.util.List.copyOf(props)));
    }

    @Override
    public Text displayName() { return p.displayName(); }

    @Override
    public Text customDisplayName() { return p.customDisplayName(); }

    @Override
    public void customDisplayName(Text name) { p.customDisplayName(name); }

    @Override
    public Text listName() { return p.listName().text(); }

    @Override
    public void listName(Text name) { p.setListName(name); }

    @Override
    public boolean isOnline() { return !p.isDisconnected(); }

    @Override
    public long firstPlayed() { return p.firstPlayed; }

    @Override
    public long lastPlayed() { return p.lastPlayed; }

    @Override
    public boolean hasPlayedBefore() { return p.hasPlayedBefore; }

    @Override
    public long lastLogin() { return p.loginTime; }

    @Override
    public long lastSeen() { return isOnline() ? System.currentTimeMillis() : p.lastSaveTime; }

    @Override
    public Location location() { return new Location(p.dimension(), p.x(), p.y(), p.z(), p.yaw(), p.pitch()); }

    @Override
    public float headYaw() { return p.headYaw(); }

    @Override
    public RespawnPoint respawnPoint() {
        var v = p.vitals();
        int[] rp = v.respawnPos();
        return rp == null ? null : new RespawnPoint(v.respawnDimension(), rp[0], rp[1], rp[2], v.respawnAngle(), v.respawnForced());
    }

    @Override
    public boolean setRespawnPoint(Location at, boolean forced) {
        // Paper CraftPlayer#setRespawnLocation: null 이면 지우기(강제 아님), 아니면 그 월드·칸·yaw, 알림 없음, 까닭 PLUGIN
        var cause = org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause.PLUGIN;
        if (at == null) return p.vitals().setRespawnPosition(null, null, 0.0F, forced, false, cause);
        return p.vitals().setRespawnPosition(at.world(), new int[] {at.blockX(), at.blockY(), at.blockZ()}, at.yaw(), forced, false, cause);
    }

    @Override
    public boolean setRespawnPosition(String dimension, int[] pos, float angle, boolean forced, boolean sendMessage,
                                      org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause cause) {
        return p.vitals().setRespawnPosition(dimension, pos, angle, forced, sendMessage, cause);
    }

    /** 리스폰 자리를 보는 동기 대기 한도(주인 region 이 멈췄거나 서버가 멈출 때 영원히 서 있지 않게). */
    private static final long RESPAWN_LOOKUP_SECONDS = 30;

    @Override
    public java.util.Optional<Location> respawnLocationNow() {
        RespawnPoint rp = respawnPoint();
        if (rp == null) return java.util.Optional.empty();
        var target = host.core().world(rp.dimension());
        if (target == null) return java.util.Optional.empty();
        var pos = new org.domi.furnace.server.block.Pos(rp.x(), rp.y(), rp.z());
        java.util.function.Function<org.domi.furnace.server.block.ChunkLevel, org.domi.furnace.server.world.RespawnFinder.Spot> find =
                level -> org.domi.furnace.server.world.RespawnFinder.findRespawnAndUseSpawnBlock(level, pos, rp.angle(), rp.forced(), true);
        org.domi.furnace.server.world.RespawnFinder.Spot spot;
        if (org.domi.furnace.server.world.Regionizer.isRegionWorkerThread() || org.domi.furnace.server.sched.GlobalThread.isGlobalThread()) {
            // region·전역 스레드는 남을 기다리면 서로 기다릴 수 있다 — 둘레 3×3 청크를 빌려 이 스레드에서 본다. 전역 스레드는 빌림 구간을 열고
            // (이미 열렸으면 겹쳐) 끝나면 돌려준다.
            try (var access = org.domi.furnace.server.world.RegionBorrow.open()) {
                spot = borrowedRespawnSpot(target, rp, find);
            }
        } else {
            java.util.concurrent.CompletableFuture<org.domi.furnace.server.world.RespawnFinder.Spot> f = new java.util.concurrent.CompletableFuture<>();
            org.domi.furnace.server.world.RespawnFinder.Spot[] out = new org.domi.furnace.server.world.RespawnFinder.Spot[1];
            target.completeTravel(new org.domi.furnace.server.entity.PortalTravel(target.dimension(), rp.x(), rp.z(), 0, 2, level -> {
                out[0] = find.apply(level);
                return null;
            }), (level, t) -> f.complete(out[0]));
            try {
                spot = f.get(RESPAWN_LOOKUP_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
            } catch (java.util.concurrent.TimeoutException | java.util.concurrent.ExecutionException e) {
                throw new IllegalStateException("could not read the respawn point " + rp, e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted while reading the respawn point", e);
            }
        }
        return spot == null ? java.util.Optional.empty() : java.util.Optional.of(new Location(rp.dimension(), spot.x(), spot.y(), spot.z(), spot.yaw(), 0.0F));
    }

    /** 둘레 3×3 청크를 이 스레드로 빌려 리스폰 자리를 본다. 한 region 이어야 한 레벨로 읽힌다 — 빌릴 수 없거나 올라와 있지 않은 둘레(주인 없음)는 IllegalStateException. */
    private static org.domi.furnace.server.world.RespawnFinder.Spot borrowedRespawnSpot(org.domi.furnace.server.world.World target, RespawnPoint rp,
            java.util.function.Function<org.domi.furnace.server.block.ChunkLevel, org.domi.furnace.server.world.RespawnFinder.Spot> find) {
        int cx = rp.x() >> 4, cz = rp.z() >> 4;
        org.domi.furnace.server.world.Region owner = null;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                org.domi.furnace.server.world.Region r = org.domi.furnace.server.world.RegionBorrow.claimChunk(target, cx + dx, cz + dz)
                        ? target.regionizer().ownerOf(cx + dx, cz + dz) : null;
                if (r == null || (owner != null && r != owner)) {
                    throw new IllegalStateException("the respawn point " + rp + " is not loaded or is in another region that this thread cannot borrow now - "
                            + "read it from a thread outside the server ticks or from that region");
                }
                owner = r;
            }
        }
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) owner.chunkAtBlocking(new org.domi.furnace.server.world.ChunkPos(cx + dx, cz + dz));
        }
        return find.apply(owner.level());
    }

    @Override
    public org.domi.furnace.api.world.Aabb boundingBox() { return ApiBoxes.of(p.boundingBox()); }

    @Override
    public GameMode gameMode() { return GameMode.byId(p.gameMode().id()); }

    @Override
    public java.util.Optional<GameMode> previousGameMode() {
        var prev = p.vitals().previousGameMode();
        return prev == null ? java.util.Optional.empty() : java.util.Optional.of(GameMode.byId(prev.id()));
    }

    /** 웅크리기 키 상태(volatile — 연결 스레드가 쓴다). 바닐라 ServerPlayer.isShiftKeyDown. */
    @Override
    public boolean isSneaking() { return p.sneaking(); }

    @Override
    public int inputKeys() { return p.clientInput(); }

    @Override
    public boolean isSprinting() { return p.sprinting(); }

    @Override
    public boolean setGameMode(GameMode mode) {
        return p.vitals().setGameMode(org.domi.furnace.server.world.GameMode.byId(mode.id()));
    }

    @Override
    public boolean allowFlight() { return p.vitals().mayfly(); }

    @Override
    public void setAllowFlight(boolean allow) { p.vitals().setMayfly(allow); }

    @Override
    public boolean isFlying() { return p.vitals().isFlying(); }

    @Override
    public void setFlying(boolean flying) { p.vitals().setFlyingByPlugin(flying); }

    @Override
    public float health() { return p.vitals().health(); }

    @Override
    public void setHealth(float health) { p.vitals().setHealth(health); }

    @Override
    public int foodLevel() { return p.vitals().foodLevel(); }

    @Override
    public void setFoodLevel(int food) { p.vitals().setFoodLevel(food); }

    @Override
    public int level() { return p.vitals().xpLevel(); }

    @Override
    public void setLevel(int level) { p.vitals().setExperienceLevels(level); }

    @Override
    public void giveExperience(int points) { p.vitals().giveExperiencePoints(points); }

    @Override
    public float expProgress() { return p.vitals().xpProgress(); }

    @Override
    public void setExpProgress(float progress) { p.vitals().setXpProgress(progress); }

    @Override
    public int totalExperience() { return p.vitals().xpTotal(); }

    @Override
    public void setTotalExperience(int total) { p.vitals().setXpTotal(total); }

    @Override
    public void giveExperienceLevels(int levels) { p.vitals().giveExperienceLevels(levels); }

    @Override
    public void setLevelAndProgress(int level, int remainderPoints) { p.vitals().setXpLevelAndProgress(level, remainderPoints); }

    @Override
    public int xpNeededForNextLevel() { return p.vitals().xpNeededForNextLevel(); }

    @Override
    public void setSprinting(boolean sprinting) { p.sprinting(sprinting); }

    @Override
    public boolean isCollidable() { return p.collides; }

    @Override
    public void setCollidable(boolean collidable) { p.collides = collidable; }

    @Override
    public float saturation() { return p.vitals().saturation(); }

    @Override
    public void setSaturation(float value) { p.vitals().setSaturation(value); }

    @Override
    public float exhaustion() { return p.vitals().exhaustion(); }

    @Override
    public void setExhaustion(float value) { p.vitals().setExhaustion(value); }

    @Override
    public int saturatedRegenRate() { return p.vitals().saturatedRegenRate(); }

    @Override
    public void setSaturatedRegenRate(int ticks) { p.vitals().setSaturatedRegenRate(ticks); }

    @Override
    public int unsaturatedRegenRate() { return p.vitals().unsaturatedRegenRate(); }

    @Override
    public void setUnsaturatedRegenRate(int ticks) { p.vitals().setUnsaturatedRegenRate(ticks); }

    @Override
    public int starvationRate() { return p.vitals().starvationRate(); }

    @Override
    public void setStarvationRate(int ticks) { p.vitals().setStarvationRate(ticks); }

    @Override
    public int enchantmentSeed() { return p.vitals().enchantmentSeed(); }

    @Override
    public void setEnchantmentSeed(int seed) { p.vitals().setEnchantmentSeed(seed); }

    @Override
    public int sleepTicks() { return p.sleepCounter(); }

    @Override
    public java.util.Optional<org.domi.furnace.api.world.BlockPos> sleepingPos() {
        return p.getSleepingPos().map(b -> new org.domi.furnace.api.world.BlockPos(b.x(), b.y(), b.z()));
    }

    @Override
    public float attackStrengthScale(float partialTicks) { return p.attackStrengthScale(partialTicks); }

    @Override
    public float attackStrengthDelay() { return p.attackStrengthDelay(); }

    @Override
    public void resetAttackStrength() { p.attackStrengthTicker = 0; }

    @Override
    public boolean leftHanded() { return p.mainArm() == 0; }

    @Override
    public int itemCooldown(String itemKey) {
        int id = itemId(itemKey);
        return id < 0 ? 0 : p.cooldownRemaining(id);
    }

    @Override
    public void setItemCooldown(String itemKey, int ticks) {
        int id = itemId(itemKey);
        if (id < 0) throw new IllegalArgumentException("unknown item " + itemKey);
        p.addCooldown(id, ticks);
    }

    @Override
    public String cooldownGroup(org.domi.furnace.api.item.ItemStack stack) {
        return org.domi.furnace.server.entity.Player.cooldownGroup(ApiConvert.item(stack));
    }

    @Override
    public int groupCooldown(String group) {
        int[] span = p.cooldownSpan(group);
        return span == null ? 0 : Math.max(0, span[1] - p.cooldownTick());
    }

    @Override
    public void setGroupCooldown(String group, int ticks) { p.addCooldown(group, ticks); }

    @Override
    public int playerListOrder() { return p.listOrder(); }

    @Override
    public void setPlayerListOrder(int order) { p.setListOrder(order); }

    @Override
    public java.util.List<org.domi.furnace.api.entity.Entity> enderPearls() {
        var out = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>();
        for (var pearl : p.enderPearls()) out.add(EntityHandle.of(host, pearl));
        return out;
    }

    private int itemId(String itemKey) {
        var w = core().world(p.dimension());
        return (w != null ? w.itemRegistry() : core().world().itemRegistry()).idOf(itemKey);
    }

    @Override
    public java.util.Optional<Location> lastDeathLocation() {
        int[] pos = p.vitals().lastDeathPos();
        String dim = p.vitals().lastDeathDimension();
        return pos == null || dim == null ? java.util.Optional.empty() : java.util.Optional.of(new Location(dim, pos[0], pos[1], pos[2]));
    }

    @Override
    public void setLastDeathLocation(Location at) {
        if (at == null) {
            p.vitals().setLastDeath(null, null);
            return;
        }
        p.vitals().setLastDeath(at.world(), new int[] {(int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z())});
    }

    @Override
    public boolean seenCredits() { return p.seenCredits; }

    @Override
    public boolean wonGame() { return p.wonGame; }

    @Override
    public void setSeenCredits(boolean seen) { p.seenCredits = seen; }

    @Override
    public int wardenWarningCooldown() { return p.wardenSpawnTracker().cooldownTicks(); }

    @Override
    public void setWardenWarningCooldown(int ticks) { p.wardenSpawnTracker().cooldownTicks(ticks); }

    @Override
    public int wardenTicksSinceLastWarning() { return p.wardenSpawnTracker().ticksSinceLastWarning(); }

    @Override
    public void setWardenTicksSinceLastWarning(int ticks) { p.wardenSpawnTracker().ticksSinceLastWarning(ticks); }

    @Override
    public int wardenWarningLevel() { return p.wardenSpawnTracker().getWarningLevel(); }

    @Override
    public void setWardenWarningLevel(int level) { p.wardenSpawnTracker().setWarningLevel(level); }

    @Override
    public void increaseWardenWarningLevel() { p.wardenSpawnTracker().increaseWarningLevel(); }

    @Override
    public void sendGameEvent(int event, float value) { p.send(new org.domi.furnace.server.net.protocol.play.GameEvent(event, value)); }

    @Override
    public long playerTimeOffset() { return p.timeOffset(); }

    @Override
    public boolean playerTimeRelative() { return p.relativeTime(); }

    @Override
    public long playerTime() { return p.playerTime(core().clockOf(p.dimension()).dayTime()); }

    @Override
    public void setPlayerTime(long offset, boolean relative) { p.setPlayerTime(offset, relative); }

    @Override
    public org.domi.furnace.api.entity.PlayerWeather playerWeather() { return p.playerWeather(); }

    @Override
    public float[] pluginRainPositions() { return p.pluginRainPositions(); }

    @Override
    public void pluginCraftGridChanged() {
        onOwner(() -> {
            var m = p.inventoryMenu();
            if (m != null) m.slotsChanged(m.craftSlots());
            return null;
        });
    }

    @Override
    public void setPlayerWeather(org.domi.furnace.api.entity.PlayerWeather type, boolean plugin) { p.setPlayerWeather(type, plugin); }

    @Override
    public void resetPlayerWeather() { p.resetPlayerWeather(core().clockOf(p.dimension()).isRaining()); }

    @Override
    public long lastActionTime() { return p.lastActionTime(); }

    @Override
    public void resetLastActionTime() { p.resetLastActionTime(); }

    @Override
    public boolean allowsServerListings() { return p.allowsListing(); }

    @Override
    public java.util.Optional<Location> compassTarget() {
        var t = p.compassTarget();
        return t == null ? java.util.Optional.empty() : java.util.Optional.of(new Location(t.dimension(), t.x(), t.y(), t.z()));
    }

    @Override
    public void sendCompassTarget(int x, int y, int z, float angle) { p.send(new org.domi.furnace.server.net.protocol.play.SetDefaultSpawnPosition(x, y, z, angle)); }

    @Override
    public Boolean flyingFallDamage() { return p.vitals().flyingFallDamage(); }

    @Override
    public void setFlyingFallDamage(Boolean value) { p.vitals().setFlyingFallDamage(value); }

    @Override
    public void sendHealthUpdate(float health, int food, float saturation) { p.send(new org.domi.furnace.server.net.protocol.play.SetHealth(health, food, saturation)); }

    @Override
    public void sendExperience(float progress, int total, int level) { p.send(new org.domi.furnace.server.net.protocol.play.SetExperience(progress, level, total)); }

    @Override
    public boolean usingItem() { return p.usingHand >= 0; }

    @Override
    public boolean blocking() { return p.isBlocking(); }

    @Override
    public boolean isDead() { return p.vitals().isDeadOrDying(); }

    @Override
    public Locale locale() { return p.javaLocale(); }

    @Override
    public String clientLanguage() { return p.locale(); }

    // ------------------------------------------------------------------ 플레이어별 거리(T-141 E4c, Paper Moonrise ViewDistanceHolder)

    private static final org.slf4j.Logger DIST_LOG = org.slf4j.LoggerFactory.getLogger("Furnace");
    private static final java.util.Set<String> DIST_WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public int clientViewDistance() { return p.clientViewDistance(); }

    /** Paper CraftPlayer#getViewDistance = ChunkSystem.getLoadViewDistance(player) − 1 = (불러오는 거리 − 1) − 1. Furnace 는 서버 시야 거리 + 1 보다 멀리 불러오지 않는다. */
    @Override
    public int viewDistance() {
        var d = core().playerDistances(p);
        return Math.min(d.load(), core().viewDistance() + 1) - 2;
    }

    @Override
    public void setViewDistance(int chunks) {
        synchronized (p.distanceLock) {
            p.apiDistances(p.apiTickDistance(), chunks + 1, p.apiSendDistance());
        }
        warnAbove("view", chunks, core().viewDistance(), Lang.t("player.setting-view-distance"));
        core().applyPlayerDistances(p, false);
    }

    @Override
    public int sendViewDistance() { return p.viewDistance(); }

    @Override
    public int chunkSendLimit() { return p.chunkSendLimit(); }

    @Override
    public void setChunkSendLimit(int chunksPerTick) {
        if (chunksPerTick < 0) throw new IllegalArgumentException("chunk send limit must be 0 or more: " + chunksPerTick);
        p.chunkSendLimit(chunksPerTick);
    }

    @Override
    public void setSendViewDistance(int chunks) {
        synchronized (p.distanceLock) {
            p.apiDistances(p.apiTickDistance(), p.apiLoadDistance(), chunks);
        }
        warnAbove("send", chunks, core().viewDistance(), Lang.t("player.setting-view-distance"));
        core().applyPlayerDistances(p, false);
    }

    @Override
    public int simulationDistance() { return Math.min(core().simulationDistance(), core().viewDistance() + 1); }   // Paper lastTickDistance(플레이어 값 없음) = World#getSimulationDistance

    @Override
    public void setSimulationDistance(int chunks) {
        synchronized (p.distanceLock) {
            p.apiDistances(chunks, p.apiLoadDistance(), p.apiSendDistance());
        }
        int sim = core().simulationDistance();
        if (chunks >= 0 && chunks > sim) {
            warnAbove("simulation", chunks, sim, Lang.t("player.setting-simulation-distance"));
        } else if (chunks >= 0 && chunks < sim && DIST_WARNED.add("simulation-lower")) {
            DIST_LOG.warn(Lang.t("player.simulation-lowered", chunks, sim));
        }
        core().applyPlayerDistances(p, false);
    }

    /** 서버 값보다 큰 플레이어 거리는 아직 못 한다 — 종류마다 한 번, 무엇을 올리면 되는지와 함께. */
    private static void warnAbove(String kind, int asked, int server, String setting) {
        if (asked > server && DIST_WARNED.add(kind + "-above")) {
            DIST_LOG.warn(Lang.t("player.distance-above", kind, asked, server, server, setting));
        }
    }

    @Override
    public int ping() { return p.latencyMs(); }

    @Override
    public InetSocketAddress address() {
        return p.remoteAddress() instanceof InetSocketAddress a ? a : null;
    }

    @Override
    public InetSocketAddress rawAddress() {
        return p.rawAddress() instanceof InetSocketAddress a ? a : null;
    }

    @Override
    public void kick(Text reason) { p.kick(new Disconnect(reason), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.PLUGIN); }

    @Override
    public void kick(Text reason, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause) {
        p.kick(new Disconnect(reason), java.util.Objects.requireNonNull(cause, "cause"));
    }

    @Override public boolean sleepingIgnored() { return p.sleepingIgnored(); }

    @Override
    public void setSleepingIgnored(boolean ignored) {
        p.sleepingIgnored(ignored);
        var world = host.core().world(p.dimension());
        if (world != null) world.updateSleepingPlayerList();   // Paper: ServerLevel.updateSleepingPlayerList
    }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> startSleepInBed(org.domi.furnace.api.world.BlockPos pos, boolean force) {
        return onOwner(() -> {
            var level = p.currentLevel;
            if (level == null) return false;
            var at = new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z());
            if (!org.domi.furnace.server.block.B.isTag(level.getBlockState(at), "minecraft:beds")) return false;   // Paper: BedBlock 이 아니면 false
            return org.domi.furnace.server.entity.PlayerSleeping.startSleepInBed(p, level, at, force) == null;
        });
    }

    @Override
    public java.util.concurrent.CompletableFuture<Void> wakeUp(boolean updateLevelList) {
        return onOwner(() -> {
            if (p.isSleeping()) org.domi.furnace.server.entity.PlayerSleeping.stopSleepInBed(p, p.currentLevel, true, updateLevelList);
            return null;
        });
    }

    @Override
    public int deathScreenScore() { return p.vitals().score(); }

    @Override
    public void setDeathScreenScore(int score) { p.vitals().setScore(score); }   // 다음 틱 메타데이터 동기화가 보낸다

    @Override
    public java.util.concurrent.CompletableFuture<org.domi.furnace.api.entity.Entity> dropItem(org.domi.furnace.api.item.ItemStack stack, boolean dropAround,
            boolean includeThrower, boolean callEvent, java.util.function.Consumer<org.domi.furnace.api.entity.Entity> beforeSpawn) {
        return onOwner(() -> {
            var region = p.ownerRegion;
            if (region == null) return null;   // 월드에 없으면 던질 곳이 없다
            var dropped = region.playerDrop(p, ApiConvert.item(stack), dropAround, includeThrower, callEvent,
                    beforeSpawn == null ? null : e -> beforeSpawn.accept(EntityHandle.of(host, e)));
            return dropped == null ? null : EntityHandle.of(host, dropped);
        });
    }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> dropSelected(boolean all) {
        var done = new java.util.concurrent.CompletableFuture<Boolean>();
        if (p.isDisconnected()) { done.completeExceptionally(new IllegalStateException("disconnected player: " + p.name())); return RegionFuture.wrap(done); }
        java.util.function.Consumer<org.domi.furnace.server.world.Region> drop = region -> {
            try {
                done.complete(org.domi.furnace.server.net.ConnectionHandler.dropSelected(region, p, all, ws -> { }));
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        };
        var here = org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion) ? p.ownerRegion : null;
        if (here != null && here.ownsPlayer(p)) {
            drop.accept(here);
        } else if (p.ownerRegion == null) {
            serverWorldNow().runAt(p.x(), p.z(), drop);
        } else {
            // 다른 스레드: 칸 쓰기(PlayerInventoryHandle.set)와 같은 줄에 선다 — 바로 앞에서 손에 넣은 아이템보다 먼저 돌아 빈손으로 보지 않게
            p.runOnOwner(() -> {
                var r = p.ownerRegion;
                if (r != null && r.ownsPlayer(p)) drop.accept(r);
                else serverWorldNow().runAt(p.x(), p.z(), drop);   // 그사이 다른 region 으로 옮겼다
            });
        }
        return RegionFuture.wrap(done);
    }

    @Override
    public org.domi.furnace.api.nbt.NbtCompound shoulderEntity(boolean left) {
        return ApiNbt.toApi(org.domi.furnace.server.entity.PlayerShoulders.get(p, left));
    }

    @Override
    public java.util.Optional<org.domi.furnace.api.entity.Entity> vehicle() {
        var v = p.vehicle();
        return v == null ? java.util.Optional.empty() : java.util.Optional.of(EntityStateImpl.handle(host, v));
    }

    @Override
    public java.util.List<org.domi.furnace.api.entity.Entity> passengers() {
        var riders = p.passengers();
        if (riders.isEmpty()) return java.util.List.of();
        var out = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(riders.size());
        for (var r : riders) out.add(EntityStateImpl.handle(host, r));
        return java.util.Collections.unmodifiableList(out);
    }

    /** 탑승을 바꾸는 호출: 접속 중이고 이 스레드가 플레이어를 가졌으면 참, 끊겼으면 거짓, 다른 스레드면 예외. */
    private boolean ridingWritable(String what) {
        if (p.isDisconnected()) return false;
        if (!EntityStateImpl.ownsPlayer(host, p)) {
            throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("Player." + what + "(" + p.name() + ") can only be used from the region thread that owns the player"
                    + " (current thread: " + Thread.currentThread().getName() + ") - use entityScheduler()");
        }
        return true;
    }

    @Override
    public boolean addPassenger(org.domi.furnace.api.entity.Entity passenger) {
        if (!ridingWritable("addPassenger")) return false;
        var r = EntityStateImpl.rider(host, passenger);
        return r != null && r != p && r.startRiding(p, true);
    }

    @Override
    public boolean removePassenger(org.domi.furnace.api.entity.Entity passenger) {
        if (!ridingWritable("removePassenger")) return false;
        var r = EntityStateImpl.rider(host, passenger);
        if (r == null || r.vehicle() != p) return false;
        org.domi.furnace.server.entity.Entity.dismount(r, org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
        return true;
    }

    @Override
    public boolean ejectPassengers() {
        if (!ridingWritable("ejectPassengers") || !p.isVehicle()) return false;
        org.domi.furnace.server.entity.Entity.ejectPassengers(p, org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
        return true;
    }

    @Override
    public boolean leaveVehicle() {
        if (!ridingWritable("leaveVehicle") || !p.isPassenger()) return false;
        org.domi.furnace.server.entity.Entity.dismount(p, org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
        return true;
    }

    @Override
    public void setShoulderEntity(boolean left, org.domi.furnace.api.nbt.NbtCompound tag) {
        org.domi.furnace.server.entity.PlayerShoulders.set(p, left, tag == null ? new org.domi.furnace.server.net.io.nbt.NbtCompound() : ApiNbt.toServer(tag));
    }

    @Override
    public java.util.concurrent.CompletableFuture<org.domi.furnace.api.entity.Entity> releaseShoulderEntity(boolean left) {
        return onOwner(() -> {
            var e = org.domi.furnace.server.entity.PlayerShoulders.release(p, left);
            return e == null ? null : (org.domi.furnace.api.entity.Entity) EntityHandle.of(host, e);
        });
    }

    @Override
    public java.util.concurrent.CompletableFuture<Integer> applyMending(int amount) {
        return onOwner(() -> org.domi.furnace.server.entity.ExperienceOrb.applyMendingOnce(p, amount));
    }

    @Override
    public java.util.concurrent.CompletableFuture<Void> saveData() {
        var written = new java.util.concurrent.CompletableFuture<Void>();
        var ih = p.inventoryHost();
        if (p.isDisconnected() || ih == null) written.completeExceptionally(new IllegalStateException("disconnected player: " + p.name()));
        else ih.saveData(written);
        return RegionFuture.wrap(written);
    }

    /** 읽기는 연결·IO 스레드, 입히기는 주인 스레드에서. 주인 스레드에서 불렀으면 읽기를 기다려 그 자리에서 입힌다(Paper 처럼 끝난 뒤 돌아온다). */
    @Override
    public java.util.concurrent.CompletableFuture<Boolean> loadData() {
        var read = new java.util.concurrent.CompletableFuture<org.domi.furnace.server.entity.PlayerData.Snapshot>();
        var ih = p.inventoryHost();
        if (p.isDisconnected() || ih == null) {
            return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("disconnected player: " + p.name())));
        }
        ih.readData(read);
        if (p.isOnOwnerThread()) {
            try {
                return RegionFuture.wrap(java.util.concurrent.CompletableFuture.completedFuture(
                        PlayerDataReload.apply(p, read.get(10, java.util.concurrent.TimeUnit.SECONDS), core().recipes())));
            } catch (java.util.concurrent.ExecutionException e) {
                return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(e.getCause()));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(e));
            } catch (java.util.concurrent.TimeoutException | RuntimeException e) {
                return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(e));
            }
        }
        return RegionFuture.wrap(read.thenCompose(s -> onOwner(() -> PlayerDataReload.apply(p, s, core().recipes()))));
    }

    @Override public boolean affectsSpawning() { return p.affectsSpawning(); }
    @Override public void setAffectsSpawning(boolean affects) { p.affectsSpawning(affects); }

    @Override
    public org.domi.furnace.api.entity.Entity spectatorTarget() {
        var c = p.cameraOrSelf();
        if (c == p) return null;
        return c instanceof Player pl ? host.player(pl) : c instanceof org.domi.furnace.server.entity.Entity e ? EntityHandle.of(host, e) : null;
    }

    @Override
    public java.util.concurrent.CompletableFuture<Void> setSpectatorTarget(org.domi.furnace.api.entity.Entity target) {
        org.domi.furnace.server.entity.Rider rider = null;
        if (target instanceof PlayerHandle ph) rider = ph.p;
        else if (target instanceof EntityHandle eh && eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e) rider = e;
        else if (target != null) throw new IllegalArgumentException("not a server entity: " + target);
        if (rider == p) rider = null;
        var cam = rider;
        var at = cam == null ? p : cam;
        String dim = at.dimensionKey();
        double x = at.x(), y = at.y(), z = at.z();
        var done = new java.util.concurrent.CompletableFuture<Void>();
        // Paper 처럼 바로 반영: 이 플레이어를 가진 region 스레드에서 부르면 큐에 넣지 않고 그 자리에서(setCamera 직후 getCamera 가 새 값)
        var world = host.core().world(p.dimension());
        if (world != null) {
            var cp = org.domi.furnace.server.world.ChunkPos.ofBlock(p.x(), p.z());
            var mine = world.regionizer().ownerOf(cp.x(), cp.z());
            if (mine != null && mine.ownsPlayer(p)) {
                try {
                    mine.setCamera(p, cam, dim, x, y, z, () -> done.complete(null));
                } catch (Throwable t) {
                    done.completeExceptionally(t);
                }
                return done;
            }
        }
        runOnPlayerRegion(region -> {
            try {
                region.setCamera(p, cam, dim, x, y, z, () -> done.complete(null));
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        }, () -> done.completeExceptionally(new IllegalStateException("could not find the region that owns the player: " + p.name())), 40);
        return done;
    }

    /** 플레이어를 가진 region 스레드에서 task 를 돌린다(넘기기·차원 이동 중이면 한 틱 뒤 다시, 최대 tries 번). */
    private void runOnPlayerRegion(java.util.function.Consumer<org.domi.furnace.server.world.Region> task, Runnable onFail, int tries) {
        var world = host.core().world(p.dimension());
        if (world == null) world = host.core().world();
        world.runAt(p.x(), p.z(), region -> {
            if (region.players().get(p.entityId()) == p) task.accept(region);
            else if (!p.isDisconnected() && tries > 0) java.util.concurrent.CompletableFuture.delayedExecutor(50, java.util.concurrent.TimeUnit.MILLISECONDS)
                    .execute(() -> runOnPlayerRegion(task, onFail, tries - 1));
            else onFail.run();
        });
    }

    @Override public int expCooldown() { return p.takeXpDelay; }

    @Override
    public void setExpCooldown(int ticks) {
        p.takeXpDelay = host.core().gameEvents().playerExpCooldownChange(p, ticks, org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent.Reason.PLUGIN);
    }

    /** Paper CraftPlayer#setWorldBorder: border 가 null 이면 가상 보더를 풀고 지금 월드의 보더를 보낸다. */
    public void setClientBorder(org.domi.furnace.server.world.WorldBorder border) {
        p.setClientBorder(border, host.core().borderOf(p.dimension()));
    }

    @Override
    public void lookAt(double x, double y, double z, boolean eyes, int entityId, boolean entityEyes) {
        if (p.isDisconnected()) return;
        p.runOnOwner(() -> {
            // Entity.lookAt(anchor, 점): 기준 자리(발·눈)에서 점까지의 yaw·pitch 로 서버 회전을 바꾼다
            double fromY = eyes ? p.eyeY() : p.y();
            float[] r = org.domi.furnace.server.command.builtin.Teleports.lookAt(p.x(), fromY, p.z(), new double[] {x, y, z});
            p.setRotRaw(r[0], r[1]);
            p.send(entityId >= 0
                    ? new org.domi.furnace.server.net.protocol.play.PlayerLookAt(eyes ? 1 : 0, x, y, z, entityId, entityEyes ? 1 : 0)
                    : org.domi.furnace.server.net.protocol.play.PlayerLookAt.atPosition(eyes ? 1 : 0, x, y, z));
        });
    }

    @Override public double healthScale() { return p.healthScale(); }
    @Override public boolean isHealthScaled() { return p.healthScaled(); }

    @Override
    public void setHealthScale(double scale) {
        if (!(scale > 0) || Double.isInfinite(scale)) throw new IllegalArgumentException("Must be greater than 0");
        p.healthScale(scale, true);
        pushScaledHealth();
    }

    @Override
    public void setHealthScaled(boolean scaled) {
        if (p.healthScaled() == scaled) return;
        p.healthScale(p.healthScale(), scaled);
        pushScaledHealth();
    }

    @Override public void updateScaledHealth() { pushScaledHealth(); }

    /** Paper updateScaledHealth: 최대 체력 속성(비율이면 비율 값, 아니면 진짜 최대 체력·수정자 없음)을 포함한 속성 묶음과 체력 패킷을 바로 보낸다. */
    private void pushScaledHealth() {
        onOwner(() -> {
            var attrs = new java.util.ArrayList<>(org.domi.furnace.server.net.protocol.play.UpdateAttributes.snapshot(p.entityId(), p.attributes().syncable()).attributes());
            attrs.removeIf(i -> i.attribute() == org.domi.furnace.server.attribute.Attribute.MAX_HEALTH);
            var max = new org.domi.furnace.server.attribute.AttributeInstance(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH, () -> {});
            max.setBaseValue(p.healthScaled() ? p.healthScale() : p.vitals().maxHealth());
            attrs.add(max);
            p.send(new org.domi.furnace.server.net.protocol.play.UpdateAttributes(p.entityId(), java.util.List.copyOf(attrs)));
            p.send(p.vitals().currentHealthPacket());
            return null;
        });
    }

    @Override public int skinParts() { return p.skinPartsBits(); }
    @Override public boolean chatColorsEnabled() { return p.canChatInColor(); }

    @Override
    public String chatVisibility() {
        return switch (p.chat().visibility()) {
            case org.domi.furnace.server.chat.PlayerChatState.VISIBILITY_SYSTEM -> "SYSTEM";
            case org.domi.furnace.server.chat.PlayerChatState.VISIBILITY_HIDDEN -> "HIDDEN";
            default -> "FULL";
        };
    }

    @Override public boolean textFilteringEnabled() { return p.isTextFilteringEnabled(); }

    @Override public int particleStatus() { return p.particleStatus(); }

    @Override
    public void applyClientInformation(String locale, int viewDistance, int chatVisibility, boolean chatColors, int skinParts, int mainHand,
                                       boolean textFiltering, boolean allowsListing, int particleStatus) {
        if (chatVisibility < 0 || chatVisibility > 2) throw new IllegalArgumentException("chat visibility " + chatVisibility);
        if (mainHand < 0 || mainHand > 1) throw new IllegalArgumentException("main hand " + mainHand);
        if (particleStatus < 0 || particleStatus > 2) throw new IllegalArgumentException("particle status " + particleStatus);
        try {
            onOwner(() -> {
                int clamped = Math.max(org.domi.furnace.server.config.Config.MIN_VIEW_DISTANCE, Math.min(org.domi.furnace.server.config.Config.MAX_VIEW_DISTANCE, viewDistance));
                p.locale(locale);
                p.clientViewDistance(clamped);
                p.viewDistance(Math.max(org.domi.furnace.server.config.Config.MIN_VIEW_DISTANCE, Math.min(core().viewDistance(), clamped)));
                p.chat().visibility(chatVisibility);
                boolean hat = p.showsHat();
                p.clientOptions(skinParts, mainHand);
                if (p.showsHat() != hat) p.vitals().broadcastHat();
                p.allowsListing(allowsListing);
                p.clientInfoRaw(viewDistance, chatColors, textFiltering, particleStatus);
                return null;
            }).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("client information update timed out", e);
        }
    }

    @Override
    public java.net.InetSocketAddress haProxyAddress() {
        return p.haProxyAddress() instanceof java.net.InetSocketAddress a ? a : null;
    }

    @Override
    public void chat(String message) {
        java.util.Objects.requireNonNull(message, "message");
        org.domi.furnace.server.net.ConnectionHandler.chatAsPlayer(core(), p, message);
    }

    @Override
    public void chatInputHandler(java.util.function.Consumer<String> handler) { p.chatInputHandler(handler); }

    @Override
    public org.domi.furnace.api.net.PlayerConnection connection() { return p.connection(); }

    @Override
    public String clientBrand() { return p.clientBrand(); }

    @Override
    public void deleteChatMessage(byte[] signature) {
        if (signature == null || signature.length != org.domi.furnace.server.chat.MessageSignature.BYTES)
            throw new IllegalArgumentException("the signature must be 256 bytes");
        var packed = p.chat().pack(new org.domi.furnace.server.chat.MessageSignature(signature.clone()));
        p.send(new org.domi.furnace.server.net.protocol.play.DeleteChat(packed.id(), packed.full() == null ? null : packed.full().bytes()));
    }

    @Override
    public java.util.Set<String> listeningPluginChannels() { return p.pluginChannels().snapshot(); }

    @Override
    public boolean addListeningPluginChannel(String channel) { return changeChannel(channel, true); }

    @Override
    public boolean removeListeningPluginChannel(String channel) { return changeChannel(channel, false); }

    private boolean changeChannel(String channel, boolean add) {
        java.util.Objects.requireNonNull(channel, "channel");
        byte[] name = channel.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        java.util.List<String> changed;
        try {
            changed = add ? p.pluginChannels().add(name) : p.pluginChannels().remove(name);
        } catch (org.domi.furnace.server.net.PluginChannels.InvalidChannelException e) {
            throw new IllegalArgumentException(e.getMessage());
        }
        for (String c : changed) {
            core().events().call(new org.domi.furnace.api.event.player.PlayerChannelEvent(this, c, add
                    ? org.domi.furnace.api.event.player.PlayerChannelEvent.Action.REGISTER
                    : org.domi.furnace.api.event.player.PlayerChannelEvent.Action.UNREGISTER));
        }
        return !changed.isEmpty();
    }

    @Override
    public void sendPluginMessage(String channel, byte[] data) {
        if (org.domi.furnace.server.data.ResourceId.tryParse(channel) == null) throw new IllegalArgumentException("invalid channel name: " + channel);
        p.send(new org.domi.furnace.server.net.protocol.play.CustomPayloadPacket(channel, data.clone(), true));
    }

    @Override
    public boolean performCommand(String command) { return host.commandsImpl().dispatch(this, command); }

    // ------------------------------------------------------------------ Audience

    @Override
    public void sendMessage(Text message) { p.sendSystemMessage(message, false); }

    @Override
    public void sendActionBar(Text message) { p.send(new TextOnlyPacket(TextOnlyPacket.ACTION_BAR, p.localize(message))); }

    @Override
    public void showTitle(Title title) {
        // Adventure/Paper 와 같은 순서: 시간 → 부제 → 제목(제목이 와야 화면에 뜬다).
        if (title.times() != null) p.send(new TitleTimes(title.times().fadeInTicks(), title.times().stayTicks(), title.times().fadeOutTicks()));
        p.send(new TextOnlyPacket(TextOnlyPacket.SUBTITLE, p.localize(title.subtitle())));
        p.send(new TextOnlyPacket(TextOnlyPacket.TITLE, p.localize(title.title())));
    }

    @Override
    public void clearTitle() { p.send(new ClearTitles(false)); }

    @Override
    public void resetTitle() { p.send(new ClearTitles(true)); }

    private static String soundKey(String key) {
        return key.indexOf(':') < 0 ? "minecraft:" + key : key;
    }

    @Override
    public void playSound(org.domi.furnace.api.audience.Sound s) { playSound(s, p.x(), p.y(), p.z()); }

    @Override
    public void playSound(org.domi.furnace.api.audience.Sound s, double x, double y, double z) {
        java.util.Objects.requireNonNull(s, "sound");
        p.send(new org.domi.furnace.server.net.protocol.play.SoundPacket(-1, soundKey(s.key()), s.source().ordinal(), x, y, z, s.volume(), s.pitch(),
                java.util.concurrent.ThreadLocalRandom.current().nextLong()));
    }

    @Override
    public void playSound(org.domi.furnace.api.audience.Sound s, double x, double y, double z, long seed) {
        java.util.Objects.requireNonNull(s, "sound");
        p.send(ApiEffects.soundAt(s, x, y, z, seed));   // 레지스트리 소리는 번호로(WorldHandle 과 같다)
    }

    @Override
    public void playSound(org.domi.furnace.api.audience.Sound s, org.domi.furnace.api.entity.Entity emitter, long seed) {
        java.util.Objects.requireNonNull(s, "sound");
        java.util.Objects.requireNonNull(emitter, "emitter");
        int eid;
        if (emitter instanceof PlayerHandle ph) {
            if (!ph.p.dimension().equals(p.dimension())) return;
            eid = ph.p.entityId();
        } else if (emitter instanceof EntityHandle eh && eh.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e) {
            if (e.isRemoved() || !e.dimensionKey().equals(p.dimension())) return;
            eid = e.id();
        } else {
            return;
        }
        p.send(ApiEffects.soundOn(s, eid, seed));
    }

    @Override
    public void spawnParticle(org.domi.furnace.api.world.ParticleEffect particle, double x, double y, double z, int count,
                              double offsetX, double offsetY, double offsetZ, double speed, boolean force) {
        var w = core().world(p.dimension());
        var blocks = w != null ? w.blockRegistry() : core().world().blockRegistry();
        var items = w != null ? w.itemRegistry() : core().world().itemRegistry();
        var opts = ApiEffects.particle(particle, blocks, items);
        p.send(new org.domi.furnace.server.net.protocol.play.LevelParticles(force, false, x, y, z, (float) offsetX, (float) offsetY, (float) offsetZ,
                (float) speed, count, opts));
    }

    @Override
    public void stopSound(org.domi.furnace.api.audience.Sound.Source source, String key) {
        // 바닐라 클라이언트는 stop_sound 의 이름을 ResourceLocation 으로 읽다 실패하면 접속을 끊는다 — playSound 와 같은 규칙으로 막는다
        if (key != null && !org.domi.furnace.api.audience.Sound.isValidKey(key)) throw new IllegalArgumentException("invalid sound name: " + key);
        p.send(new org.domi.furnace.server.net.protocol.play.StopSound(source == null ? -1 : source.ordinal(), key == null ? null : soundKey(key)));
    }

    // 플러그인 보스바·사이드바·메뉴

    private final java.util.concurrent.ConcurrentHashMap<org.domi.furnace.api.bossbar.BossBar, BossBarBinding> bossBars = new java.util.concurrent.ConcurrentHashMap<>();
    private SidebarBinding sidebar;   // this 로 동기화

    @Override
    public void showBossBar(org.domi.furnace.api.bossbar.BossBar bar) {
        java.util.Objects.requireNonNull(bar, "bar");
        if (p.isDisconnected()) return;
        BossBarBinding[] fresh = new BossBarBinding[1];
        bossBars.computeIfAbsent(bar, b -> fresh[0] = new BossBarBinding(p, b));
        if (fresh[0] != null) fresh[0].show();
    }

    @Override
    public void hideBossBar(org.domi.furnace.api.bossbar.BossBar bar) {
        BossBarBinding b = bossBars.remove(bar);
        if (b != null) b.hide();
    }

    /** Paper CraftPlayer.openBook(Book): 열린 창의 상태 번호로 주 손 칸(인벤토리 창 36+선택)에 책 → open_book(주 손) → 원래 칸. 소유 스레드에서. */
    @Override
    public void openBook(String title, String author, java.util.List<org.domi.furnace.api.text.Text> pages) {
        java.util.Objects.requireNonNull(title, "title");
        java.util.Objects.requireNonNull(author, "author");
        java.util.List<org.domi.furnace.api.text.Text> copy = java.util.List.copyOf(pages);
        showBook(() -> org.domi.furnace.server.entity.BookEditing.shownBook(title, author, copy));
    }

    /** Paper CraftPlayer.openBook(ItemStack): 손을 잠깐 그 책으로 바꿔 연 뒤 되돌린다 — 보이는 결과(칸 → 열기 → 칸)는 위와 같다. */
    @Override
    public void openBook(org.domi.furnace.api.item.ItemStack book) {
        java.util.Objects.requireNonNull(book, "book");
        showBook(() -> ApiConvert.item(book));
    }

    private void showBook(java.util.function.Supplier<org.domi.furnace.server.entity.ItemStack> book) {
        if (p.isDisconnected()) return;
        p.runOnOwner(() -> {
            if (p.isDisconnected()) return;
            int slot = 36 + p.inventory().selected();
            var menu = p.containerMenu();
            int stateId = menu == null ? 0 : menu.getStateId();
            p.send(new org.domi.furnace.server.net.protocol.play.ContainerSetSlot(0, stateId, slot, book.get()));
            p.send(new org.domi.furnace.server.net.protocol.play.OpenBook(0));
            p.send(new org.domi.furnace.server.net.protocol.play.ContainerSetSlot(0, stateId, slot, p.inventory().get(p.inventory().heldWindowSlot())));
        });
    }

    @Override
    public synchronized void showSidebar(org.domi.furnace.api.scoreboard.Sidebar s) {
        java.util.Objects.requireNonNull(s, "sidebar");
        if (p.isDisconnected()) return;
        if (sidebar != null) {
            if (sidebar.sidebar() == s) return;
            sidebar.hide(null);   // 곧 다른 사이드바가 걸리니 서버 것을 되살리지 않는다
        }
        sidebar = new SidebarBinding(p, s);
        sidebar.show();
    }

    @Override
    public synchronized void hideSidebar(org.domi.furnace.api.scoreboard.Sidebar s) {
        if (sidebar == null || sidebar.sidebar() != s) return;
        var real = host.core().scoreboards().boardOf(p.uuid()).getDisplayObjective(org.domi.furnace.server.scores.DisplaySlot.SIDEBAR);
        sidebar.hide(real);
        sidebar = null;
    }

    @Override
    public void requestRespawn() {
        var ih = p.inventoryHost();
        if (ih != null && !p.isDisconnected()) ih.requestRespawn();
    }

    @Override
    public void openMenu(org.domi.furnace.api.menu.Menu menu) {
        java.util.Objects.requireNonNull(menu, "menu");
        if (p.isDisconnected()) return;
        var session = new MenuSession(this, menu, host);   // 모르는 아이템이면 여기서 IllegalArgumentException
        var ih = p.inventoryHost();
        if (ih == null) return;
        lastSession = session;
        ih.openPluginMenu(session);
    }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> openBlockMenu(org.domi.furnace.api.menu.BlockMenu kind, int x, int y, int z, boolean force,
            org.domi.furnace.api.text.Text title) {
        java.util.Objects.requireNonNull(kind, "kind");
        var done = new java.util.concurrent.CompletableFuture<Boolean>();
        var ih = p.inventoryHost();
        if (p.isDisconnected() || ih == null) {
            done.complete(false);
            return done;
        }
        ih.openBlockMenu(kind, x, y, z, force, title, done);
        return done;
    }

    @Override
    public org.domi.furnace.api.item.ItemStack cursorItem() {
        p.claimForItemRead();
        try (var held = p.menuLock().hold()) {
            return ApiConvert.item(p.containerMenu().getCarried(), host.core().world().itemRegistry());
        }
    }

    @Override
    public void setCursorItem(org.domi.furnace.api.item.ItemStack item) {
        var stack = item == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(item);
        p.claimForItemRead();
        try (var held = p.menuLock().hold()) {
            var menu = p.containerMenu();
            menu.setCarried(stack);
            menu.broadcastCarriedItem();   // CraftHumanEntity.setItemOnCursor: 플레이어면 바로 알린다
        }
    }

    /** 마지막으로 연(또는 여는 중인) 메뉴 — 닫혔거나 열리지 못했으면 ended. */
    private volatile MenuSession lastSession;

    private MenuSession liveSession() {
        MenuSession s = lastSession;
        return s == null || s.ended() ? null : s;
    }

    @Override
    public void retitleMenu(org.domi.furnace.api.text.Text title) {
        java.util.Objects.requireNonNull(title, "title");
        MenuSession s = liveSession();
        if (s != null) s.setViewerTitle(title);
        else if (p.inventoryHost() != null) p.inventoryHost().retitleOpenContainer(title);
    }

    @Override
    public org.domi.furnace.api.text.Text menuTitle(org.domi.furnace.api.menu.Menu menu) {
        MenuSession s = liveSession();
        return s != null && s.api() == menu ? s.title() : null;
    }

    @Override
    public boolean openMerchant(org.domi.furnace.api.entity.Merchant merchant, boolean force) {
        if (!(merchant instanceof EntityHandle h) || !(h.tasks().owner() instanceof org.domi.furnace.server.trade.Merchant m)
                || !(h.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e) || e.isRemoved()) return false;
        org.domi.furnace.api.text.Text title;
        int level;
        if (e instanceof org.domi.furnace.server.entity.Villager v) { title = v.tradeTitle(); level = v.villagerLevel(); }
        else if (e instanceof org.domi.furnace.server.entity.WanderingTrader t) { title = t.tradeTitle(); level = 1; }
        else return false;
        return openTrade(m, title, level, force);
    }

    @Override
    public boolean openMerchant(org.domi.furnace.api.entity.CustomMerchant merchant, boolean force) {
        if (!(merchant instanceof PluginMerchantHandle h)) return false;
        return openTrade(h.merchant, h.merchant.title(), 1, force);
    }

    /** Paper CraftHumanEntity#openMerchant: 거래 중이면 force 가 아닐 때 거절, force 면 지금 거래하던 사람의 창을 닫고 연다. */
    private boolean openTrade(org.domi.furnace.server.trade.Merchant m, org.domi.furnace.api.text.Text title, int level, boolean force) {
        if (p.isDisconnected()) return false;
        var ih = p.inventoryHost();
        if (ih == null) return false;
        var cur = m.tradingPlayer();
        if (cur != null && cur != ih.menuPlayer() && !force) return false;
        ih.menuTask(() -> {
            var other = m.tradingPlayer();
            var op = other == null ? null : other.entityPlayer();
            if (op != null && op != p && op.inventoryHost() != null && op.containerMenu() instanceof org.domi.furnace.server.menu.MerchantMenu mm && mm.trader() == m) {
                op.inventoryHost().closeContainer(mm, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.PLUGIN);
            }
            ih.openMerchant(m, title, level);
        });
        return true;
    }

    @Override
    public org.domi.furnace.api.inventory.MerchantLink openMerchantLink() {
        return p.containerMenu() instanceof org.domi.furnace.server.menu.MerchantMenu mm ? PluginMerchantHandle.link(host, mm) : null;
    }

    @Override
    public void closeMenu() {
        var ih = p.inventoryHost();
        if (ih == null) return;
        ih.menuTask(() -> {
            var m = p.containerMenu();
            if (m != null && m.pluginOwner() instanceof MenuSession ms && ms.player() == this) ih.closeContainer(m, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.PLUGIN);
        });
    }

    @Override
    public void closeContainer() {
        var ih = p.inventoryHost();
        if (ih == null) return;
        ih.menuTask(() -> {
            var m = p.containerMenu();
            if (m != null) ih.closeContainer(m, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.PLUGIN);
        });
    }

    @Override
    public String openContainerType() {
        var m = p.containerMenu();
        return m == null || m == p.inventoryMenu() ? null : ApiConvert.menuType(m);
    }

    @Override
    public org.domi.furnace.api.world.BlockPos openContainerPos() {
        var m = p.containerMenu();
        int[] at = m == null ? null : m.containerBlockPos();
        return at == null ? null : new org.domi.furnace.api.world.BlockPos(at[0], at[1], at[2]);
    }

    @Override
    public org.domi.furnace.api.text.Text openContainerTitle() {
        var m = p.containerMenu();
        return m == null || m == p.inventoryMenu() ? null : m.titleText;
    }

    @Override
    public String openContainerTitleKey() {
        var m = p.containerMenu();
        return m == null || m == p.inventoryMenu() ? null : m.titleKey;
    }

    @Override
    public org.domi.furnace.api.menu.Menu currentMenu() {
        var m = p.containerMenu();
        return m != null && m.pluginOwner() instanceof MenuSession ms && ms.player() == this ? ms.api() : null;
    }

    /** 접속이 끝나면 할 일(호환 계층이 접속마다 만든 것을 놓는다). */
    final GoneTasks gone = new GoneTasks();

    /** 접속이 끊겼다 — 보스바·사이드바가 쥔 구독을 풀고(패킷 없이) {@link #gone} 에 맡긴 일을 한다. */
    public void dispose() {
        for (BossBarBinding b : bossBars.values()) b.detach();
        bossBars.clear();
        synchronized (this) {
            if (sidebar != null) sidebar.detach();
            sidebar = null;
        }
        gone.run();
    }

    @Override
    public void sendPlayerListHeaderAndFooter(Text header, Text footer) { p.send(new TabListHeaderFooter(p.localize(header), p.localize(footer))); }

    // ------------------------------------------------------------------ 권한

    @Override
    public boolean isOp() { return core().lists().isOp(ServerCore.profileOf(p)); }

    @Override
    public boolean hasPermission(String node) {
        Boolean o = perms.manager().overrideHas(this, node);   // 권한 플러그인(판정 공급자)이 맡으면 그 값
        return o != null ? o : perms.hasPermission(node);
    }

    @Override
    public boolean isPermissionSet(String node) {
        Boolean o = perms.manager().overrideIsSet(this, node);
        return o != null ? o : perms.isPermissionSet(node);
    }

    @Override
    public PermissionAttachment addAttachment(FurnacePlugin plugin) { return perms.addAttachment(plugin); }

    @Override
    public boolean equals(Object o) { return o instanceof PlayerHandle h && h.p == p; }

    @Override
    public int hashCode() { return p.hashCode(); }

    @Override
    public String toString() { return "Player{" + p.name() + "}"; }

    // ------------------------------------------------------------------ Entity / LivingEntity

    @Override
    public float maxHealth() { return p.vitals().maxHealth(); }

    // ------------------------------------------------------------------ 속성(/attribute 와 같은 맵 — 읽기는 최근 값, 쓰기는 소유 스레드)

    private final AttributeApi.Owner attrOwner = new AttributeApi.Owner() {
        @Override
        public <T> java.util.concurrent.CompletableFuture<T> run(java.util.function.Function<org.domi.furnace.server.attribute.AttributeMap, T> task) {
            // 월드에 없는 플레이어(T-212)는 어느 region 에도 없어 부른 스레드가 바로 쓴다. 주인 스레드도 바로 쓴다 — 다른 스레드가 맡긴 작업이
            // 밀려 있다고 뒤에 줄 서면 방금 쓴 값을 읽지 못한다(바닐라는 그 자리에서 읽고 쓴다)
            if (p.isDetached() || p.isOnOwnerThread()) {
                try {
                    return RegionFuture.wrap(java.util.concurrent.CompletableFuture.completedFuture(task.apply(p.attributes())));
                } catch (Throwable t) {
                    return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(t));
                }
            }
            if (p.isDisconnected()) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("disconnected player: " + p.name())));
            RegionFuture<T> f = new RegionFuture<>();
            p.runOnOwner(() -> {
                try {
                    f.complete(task.apply(p.attributes()));
                } catch (Throwable t) {
                    f.completeExceptionally(t);
                }
            });
            return f;
        }

        @Override
        public void check() {
            if (!p.isDetached() && !p.isOnOwnerThread()) {   // 월드에 없는 플레이어는 부른 스레드가 쓴다(run 과 같다)
                throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("AttributeInstance of player " + p.name()
                        + " can only be used from the region thread that owns it (current thread: " + Thread.currentThread().getName() + ") - use AttributeHandle.edit");
            }
        }
    };

    // ------------------------------------------------------------------ 상태 효과(PlayerVitals 가 잠금 안에서 들고 있다 — 읽기는 어느 스레드나, 쓰기는 소유 스레드)

    private static org.domi.furnace.server.effect.MobEffect effectType(String key) {
        String k = key.indexOf(':') < 0 ? "minecraft:" + key : key;
        var t = org.domi.furnace.server.effect.MobEffect.byName(k);
        if (t == null) throw new IllegalArgumentException("unknown effect: " + key);
        return t;
    }

    private static org.domi.furnace.api.entity.MobEffect effectApi(org.domi.furnace.server.effect.MobEffectInstance i) {
        return new org.domi.furnace.api.entity.MobEffect(i.effect().name(), i.duration(), i.amplifier(), i.ambient(), i.visible(), i.showIcon());
    }

    /** 소유 스레드에서 돌리고 결과로 완료한다(월드에 없는 플레이어는 부른 스레드, 접속이 끊겼으면 IllegalStateException). */
    private <T> java.util.concurrent.CompletableFuture<T> onOwner(java.util.function.Supplier<T> task) {
        if (p.isDetached() || p.isOnOwnerThread()) {
            try {
                return RegionFuture.wrap(java.util.concurrent.CompletableFuture.completedFuture(task.get()));
            } catch (Throwable t) {
                return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(t));
            }
        }
        if (p.isDisconnected()) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("disconnected player: " + p.name())));
        RegionFuture<T> f = new RegionFuture<>();
        p.runOnOwner(() -> {
            try {
                f.complete(task.get());
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    @Override
    public java.util.List<org.domi.furnace.api.entity.MobEffect> effects() {
        var out = new java.util.ArrayList<org.domi.furnace.api.entity.MobEffect>();
        for (var i : p.vitals().activeEffects()) out.add(effectApi(i));
        return out;
    }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> addEffect(org.domi.furnace.api.entity.MobEffect effect) { return addEffect(effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.PLUGIN); }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> addEffect(org.domi.furnace.api.entity.MobEffect effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
        java.util.Objects.requireNonNull(effect, "effect");
        java.util.Objects.requireNonNull(cause, "cause");
        var t = effectType(effect.type());
        return onOwner(() -> p.vitals().addEffect(new org.domi.furnace.server.effect.MobEffectInstance(t, effect.duration(), effect.amplifier(),
                effect.ambient(), effect.particles(), effect.icon()), cause));
    }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> removeEffect(String type) { return removeEffect(type, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.PLUGIN); }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> removeEffect(String type, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
        java.util.Objects.requireNonNull(cause, "cause");
        var t = effectType(type);
        return onOwner(() -> p.vitals().removeEffect(t, cause));
    }

    @Override
    public java.util.concurrent.CompletableFuture<Integer> clearEffects() { return clearEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.PLUGIN); }

    @Override
    public java.util.concurrent.CompletableFuture<Integer> clearEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
        java.util.Objects.requireNonNull(cause, "cause");
        return onOwner(() -> p.vitals().removeAllEffects(cause));
    }

    @Override
    public java.util.Optional<org.domi.furnace.api.entity.attribute.AttributeHandle> attribute(org.domi.furnace.api.entity.attribute.Attribute attribute) {
        java.util.Objects.requireNonNull(attribute, "attribute");
        return AttributeApi.handle(p.attributeView(), attribute, attrOwner);
    }

    @Override
    public java.util.List<org.domi.furnace.api.entity.attribute.Attribute> attributes() { return AttributeApi.keys(p.attributeView()); }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> registerAttribute(org.domi.furnace.api.entity.attribute.Attribute attribute) {
        var a = AttributeApi.server(java.util.Objects.requireNonNull(attribute, "attribute"));
        return attrOwner.run(map -> {
            if (map.has(a)) return false;
            map.register(a);
            return true;
        });
    }

    @Override
    public org.domi.furnace.api.sched.TaskScheduler scheduler() {
        var w = host.worldHandle(p.dimension());
        return host.profiled().wrap(w.handle().chunkScheduler(Math.floorDiv((int) Math.floor(p.x()), 16), Math.floorDiv((int) Math.floor(p.z()), 16)));
    }

    /**
     * 서버 텔레포트는 연결 스레드가 보정 패킷을 보내는 스레드 안전 경로다. 결과는 PlayerTeleportEvent 취소까지 반영한 진짜 값. 다른 월드로
     * 가면 도착(목적 월드 region 에 들어간 뒤)에 참으로, 갈 수 없어 되돌리면 거짓으로 끝난다(Paper teleportAsync 처럼).
     */
    @Override
    public java.util.concurrent.CompletableFuture<Boolean> teleport(Location to) { return teleport(to, "PLUGIN"); }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> teleport(Location to, String cause) { return teleport(to, cause, 0); }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> teleport(Location to, String cause, int flags) {
        if (to.world().equals(p.dimension()) && !p.worldTeleportBusy()) return java.util.concurrent.CompletableFuture.completedFuture(teleportNow(to, cause, flags));
        var f = new java.util.concurrent.CompletableFuture<Boolean>();
        if (!teleportToWorld(to, cause, flags, f::complete)) f.complete(false);
        return f;
    }

    /**
     * 이벤트가 결과를 정하므로 어느 스레드에서나 곧바로(탈것 내리기·깨우기만 소유 스레드로 넘어간다). 끊긴 접속·없는 월드·이벤트 취소는 false.
     * 다른 월드면 Paper 처럼 리스폰 순서로 옮긴다 — 조인 이벤트 안이면 그 자리에서, 아니면 소유 region 이 다음 틱에. 다른 월드 텔레포트가
     * 걸려 있거나 가는 중이면 같은 월드 텔레포트도 그 뒤에 건다 — Paper 는 둘 다 그 자리에서 해 마지막 호출의 자리가 남는다.
     */
    @Override
    public boolean teleportNow(Location to) { return teleportNow(to, "PLUGIN"); }

    @Override
    public boolean teleportNow(Location to, String cause) { return teleportNow(to, cause, 0); }

    @Override
    public boolean teleportNow(Location to, String cause, int flags) {
        if (!to.world().equals(p.dimension()) || p.worldTeleportBusy()) return teleportToWorld(to, cause, flags, ok -> { });
        return p.pluginTeleport(to.x(), to.y(), to.z(), to.yaw(), to.pitch(), cause, flags, host.core()::world);
    }

    private boolean teleportToWorld(Location to, String cause, int flags, java.util.function.Consumer<Boolean> done) {
        var target = host.core().world(to.world());
        if (target == null || target.isUnloaded()) return false;   // Paper: 월드가 없으면 Location 을 만들 수 없다
        return p.pluginTeleportToWorld(target, to.x(), to.y(), to.z(), to.yaw(), to.pitch(), cause, flags, done, host.core()::world);
    }

    private volatile EntitySchedulerImpl entityScheduler;

    @Override
    public org.domi.furnace.api.entity.EntityScheduler entityScheduler() {
        EntitySchedulerImpl s = entityScheduler;
        if (s == null) entityScheduler = s = new EntitySchedulerImpl(p.apiTasks(), host.profiled());
        return s;
    }

    /** 플레이어는 최근 값(지금 내용의 사본). */
    @Override
    public org.domi.furnace.api.persistence.PersistentDataView persistentData() {
        return p.withPersistentData(NbtPersistentData::snapshot);
    }

    /** 플레이어 소유 스레드에서(접속이 끊겼으면 false). */
    @Override
    public java.util.concurrent.CompletableFuture<Boolean> editPersistentData(java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        if (p.isDisconnected()) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.completedFuture(false));
        RegionFuture<Boolean> f = new RegionFuture<>();
        p.runOnOwner(() -> {
            try {
                p.withPersistentData(tag -> {
                    edit.accept(new NbtPersistentData(tag, false));
                    return null;
                });
                f.complete(true);
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    /** 플레이어 영속 데이터는 서버가 잠가 두므로 어느 스레드에서나 곧바로(접속이 끊겼으면 false). */
    @Override
    public boolean editPersistentDataNow(java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        if (p.isDisconnected()) return false;
        p.withPersistentData(tag -> {
            edit.accept(new NbtPersistentData(tag, false));
            return null;
        });
        return true;
    }

    /** /data get entity 와 같은 경로 — 플레이어 NBT 스냅샷은 인벤토리 잠금 아래에서 떠서 아무 스레드에서 바로 읽는다(바닐라 /data 와 같다). */
    @Override
    public java.util.concurrent.CompletableFuture<org.domi.furnace.api.nbt.NbtCompound> readNbt() {
        if (p.isDisconnected()) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("disconnected player: " + p.name())));
        try {
            return RegionFuture.wrap(java.util.concurrent.CompletableFuture.completedFuture(
                    ApiNbt.toApi(org.domi.furnace.server.command.builtin.DataCommands.entityData(p))));
        } catch (Throwable t) {
            return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(t));
        }
    }

    /** 바닐라 /data 처럼 플레이어 NBT 는 쓸 수 없다. */
    @Override
    public java.util.concurrent.CompletableFuture<Boolean> editNbt(java.util.function.Consumer<org.domi.furnace.api.nbt.NbtCompound> edit) {
        return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(
                new UnsupportedOperationException("player NBT cannot be written (same as vanilla /data) - use the Player API or Internals")));
    }

    private EnderChestHandle enderChest;

    @Override
    public void openEnderChest(org.domi.furnace.api.entity.Player owner) {
        var ih = p.inventoryHost();
        if (p.isDisconnected() || ih == null) return;
        ih.openEnderChest(((PlayerHandle) owner).p);
    }

    @Override
    public void openStorage(int x, int y, int z) {
        var ih = p.inventoryHost();
        if (p.isDisconnected() || ih == null) return;
        ih.openStorageAt(x, y, z);
    }

    @Override
    public boolean openStorage(org.domi.furnace.api.entity.Entity container) {
        var ih = p.inventoryHost();
        if (p.isDisconnected() || ih == null || !(container instanceof EntityHandle h)
                || !(h.tasks().owner() instanceof org.domi.furnace.server.entity.Entity e) || e.isRemoved()) return false;
        if (e instanceof org.domi.furnace.server.entity.ContainerEntity holder) ih.openEntityContainer(holder);
        else if (e instanceof org.domi.furnace.server.entity.AbstractHorse horse) ih.openHorseInventory(horse, horse.inventoryContainer());
        else return false;
        return true;
    }

    @Override
    public void openInventoryOf(org.domi.furnace.api.entity.Player target) {
        var ih = p.inventoryHost();
        if (p.isDisconnected() || ih == null) return;
        ih.openPlayerView(((PlayerHandle) target).p);
    }

    @Override
    public org.domi.furnace.api.entity.Player enderChestViewOwner() {
        var owner = p.enderChestViewOwner();
        return owner == null ? null : host.player(owner);
    }

    @Override
    public org.domi.furnace.api.inventory.Inventory enderChest() {
        EnderChestHandle e = enderChest;
        if (e == null) enderChest = e = new EnderChestHandle(host, p);
        return e;
    }

    private PlayerInventoryHandle inventory;

    @Override
    public org.domi.furnace.api.inventory.Inventory inventory() {
        PlayerInventoryHandle i = inventory;
        if (i == null) inventory = i = new PlayerInventoryHandle(host, p);
        return i;
    }

    @Override
    public int heldSlot() {
        p.claimForItemRead();
        return p.inventory().selected();
    }

    /** 선택은 소유 스레드에서 바꾸고(그 스레드면 곧바로) 클라이언트에 SetHeldSlot 을 보낸다. */
    @Override
    public java.util.concurrent.CompletableFuture<Void> setHeldSlot(int slot) {
        if (slot < 0 || slot > 8) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(new IllegalArgumentException("the hotbar slot must be 0..8: " + slot)));
        if (p.refusesItemWrites()) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("not connected")));
        RegionFuture<Void> f = new RegionFuture<>();
        p.runOnOwnerNow(() -> {
            try {
                p.inventory().setSelected(slot);
                ClientResync.heldSlot(p);
                f.complete(null);
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    // ------------------------------------------------------------------ 레시피 북

    private static java.util.List<org.domi.furnace.server.data.ResourceId> recipeIds(java.util.Collection<String> keys) {
        java.util.List<org.domi.furnace.server.data.ResourceId> out = new java.util.ArrayList<>();
        for (String k : keys) {
            var id = org.domi.furnace.server.data.ResourceId.tryParse(k);
            if (id != null) out.add(id);
        }
        return out;
    }

    @Override
    public java.util.concurrent.CompletableFuture<Integer> discoverRecipes(java.util.Collection<String> keys) {
        var rm = host.core().recipes();
        if (rm == null || p.isDisconnected()) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.completedFuture(0));
        var ids = recipeIds(keys);
        RegionFuture<Integer> f = new RegionFuture<>();
        onOwnerNow(() -> {
            try {
                f.complete(p.awardRecipes(ids, rm));
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    /**
     * 주인 region 이 없거나(접속 중) 지금 빌릴 수 있으면 바로, 아니면 주인 스레드에서. Paper 는 부른 자리에서 바꾸고 플러그인은 그 수를 바로 받는다
     * (접속 이벤트에서 조합법을 알려 주는 플러그인이 끝나지 않은 결과를 기다리다 실패하지 않게).
     */
    private void onOwnerNow(Runnable work) {
        if (p.ownerRegion != null) org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion);
        p.runOnOwnerOrNow(work);
    }

    @Override public boolean recipeBookOpen(int type) { return type >= 0 && type < org.domi.furnace.server.recipe.RecipeBook.TYPES && p.recipeBook().isOpen(type); }
    @Override public boolean recipeBookFiltering(int type) { return type >= 0 && type < org.domi.furnace.server.recipe.RecipeBook.TYPES && p.recipeBook().isFiltering(type); }
    @Override public void setRecipeBookSetting(int type, boolean open, boolean filtering) { p.recipeBook().setBookSetting(type, open, filtering); }

    @Override
    public boolean recipeWillHighlight(String key) {
        var id = org.domi.furnace.server.data.ResourceId.tryParse(key);
        return id != null && p.recipeBook().willHighlight(id);
    }

    @Override
    public java.util.Set<String> recipeHighlights() {
        var out = new java.util.LinkedHashSet<String>();
        for (var id : p.recipeBook().highlighted()) out.add(id.toString());
        return out;
    }

    @Override
    public void addRecipeHighlight(String key) {
        var id = org.domi.furnace.server.data.ResourceId.tryParse(key);
        if (id != null) p.recipeBook().addHighlight(id);
    }

    @Override
    public void removeRecipeHighlight(String key) {
        var id = org.domi.furnace.server.data.ResourceId.tryParse(key);
        if (id != null) p.recipeBook().removeHighlight(id);
    }

    @Override public org.domi.furnace.api.nbt.NbtCompound recipeBookNbt() { return ApiNbt.toApi(p.recipeBook().save()); }

    @Override public void loadRecipeBookNbt(org.domi.furnace.api.nbt.NbtCompound tag) { p.recipeBook().merge(ApiNbt.toServer(tag), host.core().recipes()); }

    @Override
    public java.util.concurrent.CompletableFuture<Integer> undiscoverRecipes(java.util.Collection<String> keys) {
        if (p.isDisconnected()) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.completedFuture(0));
        var ids = recipeIds(keys);
        RegionFuture<Integer> f = new RegionFuture<>();
        onOwnerNow(() -> {
            try {
                f.complete(p.resetRecipes(ids, host.core().recipes()));
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    @Override
    public org.domi.furnace.api.entity.Pose pose() { return org.domi.furnace.api.entity.Pose.byId(p.pose()); }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> setPose(org.domi.furnace.api.entity.Pose pose, boolean fixed) {
        return setPose(fixed ? pose : null);
    }

    @Override
    public boolean fixedPose() { return p.poseOverride() != -1; }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> setPose(org.domi.furnace.api.entity.Pose pose) {
        if (p.isDisconnected()) return RegionFuture.wrap(java.util.concurrent.CompletableFuture.completedFuture(false));
        RegionFuture<Boolean> f = new RegionFuture<>();
        p.runOnOwner(() -> {
            p.poseOverride(pose == null ? -1 : pose.id());
            f.complete(true);
        });
        return f;
    }

    /** 받았는지는 월드의 청크 구독이 안다(아무 스레드에서나 읽는다) — region 스레드에서 다른 region 의 플레이어를 물어도 기다리지 않는다. */
    @Override
    public java.util.Set<Long> sentChunkKeys() {
        var world = serverWorldNow();
        if (world == null) return java.util.Set.of();
        var out = new java.util.HashSet<Long>();
        for (var cp : p.loadedChunks()) {
            if (world.chunkReceived(cp, p)) out.add((cp.x() & 0xFFFFFFFFL) | ((cp.z() & 0xFFFFFFFFL) << 32));
        }
        return java.util.Collections.unmodifiableSet(out);
    }

    @Override
    public boolean hasSentChunk(int chunkX, int chunkZ) {
        var world = serverWorldNow();
        return world != null && world.chunkReceived(new org.domi.furnace.server.world.ChunkPos(chunkX, chunkZ), p);
    }

    @Override
    public java.util.UUID fishHook() {
        var h = p.fishing;
        return h == null || h.isRemoved() ? null : h.uuid();
    }

    @Override
    public java.util.Set<String> discoveredRecipes() {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (var id : p.recipeBook().knownRecipes()) out.add(id.toString());
        return out;
    }

    @Override
    public boolean hasDiscoveredRecipe(String key) {
        var id = org.domi.furnace.server.data.ResourceId.tryParse(key);
        return id != null && p.recipeBook().contains(id);
    }

    // ------------------------------------------------------------------ 불·명령 태그(바닐라 Entity 필드 — 플레이어 쪽은 volatile·동기화 집합)

    @Override
    public boolean isInvulnerable() { return p.vitals().invulnerableFlag(); }

    @Override
    public void setInvulnerable(boolean invulnerable) { p.vitals().setInvulnerableFlag(invulnerable); }

    @Override
    public boolean hasGlowingTag() { return p.hasGlowingTag(); }

    @Override
    public boolean isGlowing() { return p.isCurrentlyGlowing(); }

    @Override
    public void setGlowingTag(boolean glowing) { p.setGlowingTag(glowing); }

    @Override
    public boolean isSilent() { return p.vitals().silent(); }

    @Override
    public void setSilent(boolean silent) { p.vitals().setSilent(silent); }

    @Override
    public boolean isNoGravity() { return p.vitals().noGravity(); }

    @Override
    public void setNoGravity(boolean noGravity) { p.vitals().setNoGravity(noGravity); }

    @Override
    public boolean isCustomNameVisible() { return p.vitals().customNameVisible(); }

    @Override
    public void setCustomNameVisible(boolean visible) { p.vitals().setCustomNameVisible(visible); }

    @Override
    public float bodyYaw() { return p.yBodyRot(); }

    @Override
    public void setBodyYaw(float yaw) { p.setYBodyRot(yaw); }

    @Override
    public int fireTicks() { return p.remainingFireTicks(); }

    @Override
    public void setFireTicks(int ticks) { p.setRemainingFireTicks(ticks); }

    @Override
    public java.util.Set<String> tags() { return new java.util.LinkedHashSet<>(p.getTags()); }

    @Override
    public boolean addTag(String tag) { return p.addTag(tag); }

    @Override
    public boolean removeTag(String tag) { return p.removeTag(tag); }

    // ------------------------------------------------------------------ 바닐라·Paper 엔티티 값(플레이어 쪽 — 서버 플레이어는 따로 된 클래스)

    /** 블록을 읽는 값: 플레이어를 가진 region 스레드에서만(Paper 도 주 스레드). */
    private org.domi.furnace.server.block.ChunkLevel ownedLevel(String what) {
        var lv = p.currentLevel;
        if (lv == null || !p.isOnOwnerThread()) {
            throw new org.domi.furnace.api.concurrent.ThreadOwnershipException(what + " of a player can only be read from the region thread that owns the player (current thread: "
                    + Thread.currentThread().getName() + ")");
        }
        return lv;
    }

    @Override
    public boolean isInvisible() { return p.isInvisible(); }

    @Override
    public boolean onGround() { return p.onGround(); }

    @Override
    public boolean inWater() { return p.motion().isInWater(); }

    @Override
    public boolean inRain() { return org.domi.furnace.server.entity.PlayerFire.isInRain(ownedLevel("isInRain"), p); }

    @Override
    public boolean inBubbleColumn() { return org.domi.furnace.server.entity.PlayerFire.isInBubbleColumn(ownedLevel("isInBubbleColumn"), p); }

    @Override
    public boolean inLava() { return p.motion().isInLava(); }

    @Override
    public boolean underWater() { return p.underWaterTick; }

    @Override
    public boolean inPowderSnow() { return p.inPowderSnowThisTick(); }

    @Override
    public int ticksLived() { return p.vitals().tickCount(); }

    @Override
    public void setTicksLived(int ticks) { p.vitals().setTickCount(ticks); }

    @Override
    public float fallDistance() { return p.vitals().fallDistance(); }

    @Override
    public void setFallDistance(float distance) { p.vitals().setFallDistance(distance); }

    @Override
    public int portalCooldown() { return p.portalCooldown; }

    @Override
    public void setPortalCooldown(int ticks) { p.portalCooldown = ticks; }

    @Override
    public int ticksFrozen() { return p.vitals().ticksFrozen(); }

    @Override
    public void setTicksFrozen(int ticks) { p.vitals().setTicksFrozen(ticks); }

    @Override
    public double[] spawnOrigin() { return p.vitals().spawnOrigin(); }

    @Override
    public java.util.UUID spawnOriginWorld() { return p.vitals().spawnOriginWorld(); }

    @Override
    public boolean freezeLocked() { return p.vitals().freezeLocked(); }

    @Override
    public void setFreezeLocked(boolean locked) { p.vitals().setFreezeLocked(locked); }

    /** 바닐라 Player.getFireImmuneTicks = 20. */
    @Override
    public int fireImmuneTicks() { return org.domi.furnace.server.entity.Player.FIRE_IMMUNE_TICKS; }

    @Override
    public boolean visualFire() { return p.vitals().visualFire(); }

    @Override
    public void setVisualFire(boolean fire) { p.vitals().setVisualFire(fire); }

    @Override
    public void setInvisible(boolean invisible) { p.vitals().setPersistentInvisibility(invisible); }

    @Override
    public boolean persistent() { return p.vitals().persist(); }

    @Override
    public void setPersistent(boolean persistent) { p.vitals().setPersist(persistent); }

    @Override
    public float bbWidth() { return p.bbWidth(); }

    @Override
    public float bbHeight() { return p.bbHeight(); }

    @Override
    public int motionDirection() { return org.domi.furnace.server.block.Dir.fromYRot(p.yaw()); }

    @Override
    public void setSneaking(boolean sneaking) { p.sneaking(sneaking); }

    @Override
    public boolean sneaking() { return p.sneaking(); }

    // ---- 생물 값(플레이어)

    @Override
    public int air() { return p.vitals().air(); }

    @Override
    public void setAir(int ticks) { p.vitals().changeAir(ticks); }

    /** Paper 처럼 점프 표시만 남긴다. 플레이어의 움직임은 클라이언트가 정한다. */
    @Override
    public void setJumping(boolean jumping) { onOwner(() -> { p.setJumping(jumping); return null; }); }

    @Override
    public void knockback(double strength, double x, double z) { onOwner(() -> { p.knockback(strength, x, z); return null; }); }

    @Override
    public int maxAir() { return p.vitals().maxAir(); }

    @Override
    public void setMaxAir(int ticks) { p.vitals().setMaxAir(ticks); }

    @Override
    public int noDamageTicks() { return p.vitals().invulnerableTime(); }

    @Override
    public void setNoDamageTicks(int ticks) { p.vitals().setInvulnerableTime(ticks); }

    @Override
    public int maxNoDamageTicks() { return p.vitals().invulnerableDuration(); }

    @Override
    public void setMaxNoDamageTicks(int ticks) { p.vitals().setInvulnerableDuration(ticks); }

    @Override
    public float lastDamage() { return p.vitals().lastHurt(); }

    @Override
    public void setLastDamage(float damage) { p.vitals().setLastHurt(damage); }

    @Override
    public java.util.Optional<java.util.UUID> killer() {
        var k = p.lastHurtByPlayer();
        return k == null ? java.util.Optional.empty() : java.util.Optional.of(k.uuid());
    }

    @Override
    public void setKiller(java.util.UUID player) { p.setKillerPlayer(player == null ? null : host.core().playerByUuid(player)); }

    @Override
    public boolean gliding() { return p.isFallFlying(); }

    @Override
    public void setGliding(boolean gliding) { p.setFallFlying(gliding); }

    @Override
    public boolean swimming() { return p.swimming; }

    @Override
    public void setSwimming(boolean swimming) { p.swimming = swimming; }

    @Override
    public boolean sleeping() { return p.isSleeping(); }

    @Override
    public boolean climbing() { return p.onClimbable; }

    @Override
    public boolean jumping() { return p.inputJumping(); }

    @Override
    public boolean canPickupItems() { return p.vitals().pickUpLoot(); }

    @Override
    public void setCanPickupItems(boolean pickup) { p.vitals().setPickUpLoot(pickup); }

    /** 플레이어 종류는 #can_breathe_under_water 에 없다. */
    @Override
    public boolean canBreatheUnderwater() { return false; }

    @Override
    public int frictionState() { return p.vitals().frictionState(); }

    @Override
    public void setFrictionState(int state) { p.vitals().setFrictionState(state); }

    @Override
    public int shieldBlockingDelay() { return p.vitals().shieldBlockingDelay(); }

    @Override
    public void setShieldBlockingDelay(int ticks) { p.vitals().setShieldBlockingDelay(ticks); }

    @Override
    public int noActionTime() { return p.noActionTime(); }

    @Override
    public void setNoActionTime(int ticks) { p.setNoActionTime(ticks); }

    @Override
    public float forwardsMovement() { return p.inputZza(); }

    @Override
    public float sidewaysMovement() { return p.inputXxa(); }

    /** 서버 플레이어는 위 입력이 없다(바닐라 ServerPlayer yya 는 늘 0). */
    @Override
    public float upwardsMovement() { return 0.0F; }

    @Override
    public boolean riptiding() { return p.autoSpinAttackTicks > 0; }

    @Override
    public int usingHand() { return p.usingHand; }

    @Override
    public int useItemRemaining() { return p.usingHand < 0 ? 0 : p.usingTicks; }

    @Override
    public void setUseItemRemaining(int ticks) { p.runOnOwnerOrNow(() -> { if (p.usingHand >= 0) p.usingTicks = ticks; }); }

    @Override
    public int useItemDuration() {
        int hand = p.usingHand;
        return hand < 0 ? 0 : org.domi.furnace.server.entity.MobItemUse.duration(heldStack(hand));
    }

    private org.domi.furnace.server.entity.ItemStack heldStack(int hand) {
        var inv = p.inventory();
        return inv.get(hand == 0 ? inv.heldWindowSlot() : 45);
    }

    /** 바닐라 startUsingItem(손): 손이 비었거나 이미 쓰는 중이면 아무 일도 없다. */
    @Override
    public void startUsingItem(int hand) {
        p.runOnOwnerOrNow(() -> {
            var s = heldStack(hand);
            if (s.isEmpty() || p.usingHand >= 0) return;
            p.startUsingItem(hand, org.domi.furnace.server.entity.MobItemUse.duration(s));
        });
    }

    @Override
    public void stopUsingItem() { p.runOnOwnerOrNow(p::stopUsingItem); }

    @Override
    public int arrowCount() { return p.arrowCount(); }

    @Override
    public void setArrowCount(int count) { p.runOnOwnerOrNow(() -> p.setArrowCount(count)); }

    @Override
    public void changeArrowCount(int count) { p.runOnOwnerOrNow(() -> p.changeArrowCount(count, false)); }

    @Override
    public int removeArrowTime() { return p.removeArrowTime(); }

    @Override
    public void setRemoveArrowTime(int ticks) { p.runOnOwnerOrNow(() -> p.setRemoveArrowTime(ticks)); }

    @Override
    public int stingerCount() { return p.stingerCount(); }

    @Override
    public void setStingerCount(int count) { p.runOnOwnerOrNow(() -> p.setStingerCount(count)); }

    @Override
    public int removeStingerTime() { return p.removeStingerTime(); }

    @Override
    public void setRemoveStingerTime(int ticks) { p.runOnOwnerOrNow(() -> p.setRemoveStingerTime(ticks)); }

    /** 플레이어 피해는 소유 region 스레드에서(아니면 그 스레드로 넘긴다). 원인은 플레이어가 보는 범위에서 찾는다. */
    @Override
    public void hurt(String type, float amount, java.util.UUID attacker) {
        onOwner(() -> {
            var lv = p.currentLevel;
            var by = attacker == null || lv == null ? null : lv.getTargetableByUuid(attacker);
            return p.hurtByVia(ApiDamage.of(type, by), amount, by, null);
        });
    }

    @Override
    public void hurtSource(String type, float amount, java.util.UUID causing, java.util.UUID direct, double[] position) {
        onOwner(() -> {
            var lv = p.currentLevel;
            if (lv == null) return null;
            return p.vitals().hurt(ApiDamage.source(lv, type, causing, direct, position), amount);
        });
    }

    @Override
    public void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason) { onOwner(() -> { p.vitals().heal(amount, reason, false); return null; }); }

    @Override
    public float absorption() { return p.vitals().absorption(); }

    @Override
    public void setAbsorption(float amount) { p.vitals().setAbsorption(amount); }

    @Override
    public void swing(boolean offHand) { onOwner(() -> { p.swing(offHand ? 1 : 0, true); return null; }); }

    @Override
    public void damageEquipment(String slot, int amount) {
        onOwner(() -> {
            if (p.currentLevel != null) org.domi.furnace.server.entity.EnchantEffects.damageSlotByApi(p.currentLevel, p, slot, amount);
            return null;
        });
    }

    @Override
    public org.domi.furnace.api.item.ItemStack damageItemStack(org.domi.furnace.api.item.ItemStack stack, int amount) {
        if (p.currentLevel == null) return stack;   // 월드에 없는 플레이어는 깎지 않는다
        return onOwner(() -> ApiConvert.item(org.domi.furnace.server.entity.EnchantEffects.damageStackByApi(p.currentLevel, p, ApiConvert.item(stack), amount),
                host.core().world().itemRegistry())).join();
    }

    /** Paper: broadcastAndSend — 본인과 보는 플레이어. */
    @Override
    public void playHurtAnimation(float yaw) {
        var pkt = new org.domi.furnace.server.net.protocol.play.HurtAnimation(p.entityId(), yaw + 90.0F);
        p.send(pkt);
        p.vitals().broadcastToTrackers(pkt);
    }

    /** Paper: level.broadcastEntityEvent — 본인과 보는 플레이어. */
    @Override
    public void playEntityEvent(byte event) {
        var pkt = new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), event);
        p.send(pkt);
        p.vitals().broadcastToTrackers(pkt);
    }

    @Override
    public java.util.Set<java.util.UUID> collisionExemptions() { return p.collisionExemptions(); }

    @Override
    public boolean setCollisionExempt(java.util.UUID other, boolean exempt) { return p.setCollisionExempt(other, exempt); }

    @Override
    public float hurtDirection() { return p.vitals().hurtDir(); }

    @Override
    public void setHurtDirection(float direction) { p.vitals().setHurtDir(direction); }

    @Override
    public boolean collidesAt(double x, double y, double z) {
        double hw = p.bbWidth() / 2.0;   // EntityDimensions.makeBoundingBox
        return collidesIn(new org.domi.furnace.api.world.Aabb(x - hw, y, z - hw, x + hw, y + p.bbHeight(), z + hw));
    }

    /** 블록과 엔티티를 읽으므로 플레이어를 가진 region 스레드에서만. */
    @Override
    public boolean collidesIn(org.domi.furnace.api.world.Aabb b) {
        if (!p.isOnOwnerThread()) throw new org.domi.furnace.api.concurrent.ThreadOwnershipException(
                "Player.collidesIn can only be used from the region thread that owns the player (current thread: " + Thread.currentThread().getName() + ")");
        var level = p.currentLevel;
        return level != null && !level.noCollision(p, new org.domi.furnace.server.entity.AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
    }

    /** 바닐라 Player.getSwimSound·getSwimSplashSound·getSwimHighSpeedSplashSound. */
    @Override
    public String swimSound() { return "minecraft:entity.player.swim"; }

    @Override
    public String swimSplashSound() { return "minecraft:entity.player.splash"; }

    @Override
    public String swimHighSpeedSplashSound() { return "minecraft:entity.player.splash.high_speed"; }

    @Override
    public org.domi.furnace.api.text.Text teamDisplayName() { return p.displayName(); }

    /** 바닐라 LivingEntity.take 는 아이템·화살·경험치 구슬만 — 플레이어가 주워지는 일은 없다. */
    @Override
    public void playTakenBy(int takerId, int amount) {}

    /** Paper CraftPlayer.setRotation: 그 방향의 아주 먼 곳을 눈으로 바라보게 한다(클라이언트가 고개를 돌린다). */
    @Override
    public void setRotation(float yaw, float pitch) {
        double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch), xz = Math.cos(rp);   // Bukkit Location.getDirection
        lookAt(p.x() - xz * Math.sin(ry) * 9999999, p.eyeY() - Math.sin(rp) * 9999999, p.z() + xz * Math.cos(ry) * 9999999, true, -1, false);
    }

    /** Paper CraftHumanEntity.fireworkBoost: 붙은 폭죽을 만들어 CUSTOM 이유로 넣는다. */
    @Override
    public java.util.Optional<org.domi.furnace.api.entity.Entity> fireworkBoost(org.domi.furnace.api.item.ItemStack firework) {
        var item = ApiConvert.item(firework);
        if (!"minecraft:firework_rocket".equals(firework.type())) throw new IllegalArgumentException("firework must be of type minecraft:firework_rocket");
        if (!p.isOnOwnerThread()) throw new org.domi.furnace.api.concurrent.ThreadOwnershipException(
                "Player.fireworkBoost can only be used from the region thread that owns the player (current thread: " + Thread.currentThread().getName() + ")");
        var level = p.currentLevel;
        if (level == null) return java.util.Optional.empty();
        var rocket = new org.domi.furnace.server.entity.FireworkRocketEntity(level, level.nextEntityId(), item, p);
        rocket.spawnReason("CUSTOM");
        return level.addFreshEntity(rocket) ? java.util.Optional.of(EntityHandle.of(host, rocket)) : java.util.Optional.empty();
    }

    @Override
    public void startSpinAttack(int ticks, float damage, org.domi.furnace.api.item.ItemStack weapon) {
        var item = ApiConvert.item(weapon);
        onOwner(() -> {
            p.startAutoSpinAttack(ticks, damage, item);
            return null;
        });
    }

    /** Paper: Player.attack(target) — 바닐라 근접 공격(공격 충전·치명타·휩쓸기·무기 내구). */
    @Override
    public void attack(java.util.UUID target) {
        onOwner(() -> {
            var lv = p.currentLevel;
            var region = p.ownerRegion;
            if (lv == null || region == null) return null;
            switch (lv.getTargetableByUuid(target)) {
                case org.domi.furnace.server.entity.Player tp -> region.attackPlayer(p, tp);
                case org.domi.furnace.server.entity.LivingEntity le -> region.attack(p, le);
                case org.domi.furnace.server.entity.Entity e -> region.attackEntity(p, e);
                case null, default -> { }
            }
            return null;
        });
    }

    /** 바닐라 Player 는 getPistonPushReaction 을 바꾸지 않는다(NORMAL). */
    @Override
    public boolean ignoresPistonPush() { return false; }
}
