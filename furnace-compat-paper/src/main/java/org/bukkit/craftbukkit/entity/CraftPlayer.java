package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.AdventureBridge;
import java.net.InetSocketAddress;
import java.util.Locale;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.domi.furnace.compat.paper.Compat;
import org.bukkit.craftbukkit.inventory.CraftInventoryPlayer;

/** Furnace 플레이어 위의 Bukkit Player. 접속이 끊긴 뒤에도 객체는 남지만 isOnline() 이 false 다. */
@org.bukkit.configuration.serialization.DelegateDeserialization(org.bukkit.craftbukkit.CraftOfflinePlayer.class)
public class CraftPlayer extends CraftHumanEntity implements Player, org.domi.furnace.compat.paper.FurnacePermissibleSource {

    // 플레이어는 엔티티 상태 손잡이가 없어 LivingEntity 것 대신 플레이어 손잡이를 쓴다.
    @Override
    public void setCollidable(boolean collidable) { handle.setCollidable(collidable); }

    @Override
    public boolean isCollidable() { return handle.isCollidable(); }

    private final org.domi.furnace.api.entity.Player handle;

    /** 호환 모듈 전용(Compat 캐시가 만든다). 접속마다 새 Furnace 플레이어 핸들이므로 새 CraftPlayer 다. */
    public CraftPlayer(org.domi.furnace.api.entity.Player handle) {
        super(handle);
        this.handle = handle;
    }

    /**
     * Paper {@code CraftPlayer(server, entity)}: 플러그인이 만든 {@code ServerPlayer} 하위 객체의 Bukkit 쪽을 플러그인 하위 클래스로 만든다. 월드 밖
     * 플레이어면 이 객체가 그 플레이어의 CraftPlayer 가 된다(이벤트의 플레이어 칸·{@code getBukkitEntity} 도 이것).
     */
    public CraftPlayer(org.bukkit.craftbukkit.CraftServer server, net.minecraft.server.level.ServerPlayer entity) {
        super(server, entity);
        this.handle = (org.domi.furnace.api.entity.Player) super.furnaceHandle();
        if (entity.furnaceOutsideWorld()) {
            furnaceUntwin();   // 이 객체가 그 플레이어의 CraftPlayer 자리를 대신한다
            ((CraftPlayer) entity.furnaceBukkitRaw()).clearPermissionState();   // 앞 객체와 equals 가 같아 구독 칸을 함께 쓴다 — 걷고 다시 셈한다
            Compat.adoptDetachedPlayer(this);
            recalculatePermissions();
        }
    }

    /**
     * Paper {@code setExtraData}: 저장 태그에 CraftBukkit·Paper 묶음(처음·마지막 접속, 마지막 이름, 죽음 경험치)을 넣는다. 플러그인이 재정의한다.
     * 이미 있는 묶음에는 그 키들만 덧쓴다.
     */
    public void setExtraData(net.minecraft.nbt.CompoundTag tag) {
        var extra = net.minecraft.nbt.CompoundTag.fromFurnace(org.domi.furnace.compat.nms.NmsPlayerFiles.port().extraData(handle));
        for (String k : extra.getAllKeys()) {
            var into = tag.getCompound(k);
            var from = extra.getCompound(k);
            for (String key : from.getAllKeys()) into.put(key, from.get(key));
            tag.put(k, into);
        }
    }

    /** Paper {@code readExtraData}: 저장 태그의 처음·마지막 접속과 죽음 경험치를 읽는다. */
    public void readExtraData(net.minecraft.nbt.CompoundTag tag) {
        org.domi.furnace.compat.nms.NmsPlayerFiles.port().loadExtraData(handle, tag.furnace());
    }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile getPlayerProfile() { return new com.destroystokyo.paper.profile.CraftPlayerProfile(this); }

    /**
     * Paper setPlayerProfile: asAuthlibCopy 처럼 빈 id 는 NIL UUID, 빈 이름은 "" 로 복사해 넘긴다(고친 프로필 객체는 이어지지 않는다).
     * 적용(관찰자 재등록·본인 갱신)은 서버가 소유 스레드에서 한다.
     */
    @Override
    public void setPlayerProfile(com.destroystokyo.paper.profile.PlayerProfile profile) {
        java.util.Objects.requireNonNull(profile, "profile");
        java.util.UUID id = profile.getId() != null ? profile.getId() : new java.util.UUID(0L, 0L);
        String name = profile.getName() != null ? profile.getName() : "";
        java.util.List<org.domi.furnace.api.entity.ProfileProperty> props = new java.util.ArrayList<>();
        for (var q : profile.getProperties()) props.add(new org.domi.furnace.api.entity.ProfileProperty(q.getName(), q.getValue(), q.getSignature()));
        if (!id.equals(handle.uniqueId())) warnUuidChangeOnce(id);
        handle.profile(new org.domi.furnace.api.entity.ProfileData(id, name, props));
    }

    private static final java.util.concurrent.atomic.AtomicBoolean UUID_CHANGE_WARNED = new java.util.concurrent.atomic.AtomicBoolean();

    /**
     * D1: 프로필 id 를 엔티티 UUID 와 다르게 두면 Paper 와 같은 패킷이 나가 관찰자 화면에 플레이어가 안 보일 수 있다 — 개발자가 원인을 알 수 있게
     * 서버 전체에서 한 번만 콘솔에 알린다(패킷은 이 경고와 무관하게 같다). 호출한 플러그인을 알면 이름을 함께 적는다.
     */
    private void warnUuidChangeOnce(java.util.UUID profileId) {
        if (!UUID_CHANGE_WARNED.compareAndSet(false, true)) return;
        String plugin = org.domi.furnace.compat.nms.NmsCaller.pluginName();
        var log = org.slf4j.LoggerFactory.getLogger("Furnace");
        if (plugin != null) log.warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.profile-uuid-changed", plugin, handle.name(), profileId, handle.uniqueId()));
        else log.warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.profile-uuid-changed-unknown", handle.name(), profileId, handle.uniqueId()));
    }

    /** 시험용: "한 번만" 기록을 비운다. */
    public static void resetUuidChangeWarning() { UUID_CHANGE_WARNED.set(false); }

    // ---- 접속 기록(Paper CraftPlayer firstPlayed·lastPlayed·hasPlayedBefore 필드, ServerPlayer.loginTime, lastSaveTime)

    @Override
    public boolean isConnected() { return handle.isOnline(); }

    @Override
    public boolean hasPlayedBefore() { return handle.hasPlayedBefore(); }

    @Override
    public long getFirstPlayed() { return handle.firstPlayed(); }

    /** Paper CraftPlayer#setFirstPlayed. */
    public void setFirstPlayed(long firstPlayed) { handle.setFirstPlayed(firstPlayed); }

    /** Paper CraftPlayer#setHandle. */
    public void setHandle(net.minecraft.server.level.ServerPlayer entity) { super.setHandle(entity); }

    /** Paper CraftPlayer#disconnect(이유): 대화를 모두 끝내고 Bukkit 권한 계산을 걷는다(접속을 끊지는 않는다). */
    public void disconnect(String reason) {
        var t = conversations;
        if (t != null) t.abandonAllConversations();
        clearPermissionState();
    }

    @Override
    public long getLastPlayed() { return handle.lastPlayed(); }

    @Override
    public long getLastLogin() { return handle.lastLogin(); }

    @Override
    public long getLastSeen() { return handle.lastSeen(); }

    /** 호환 모듈 전용 — 이 플레이어의 Furnace 핸들(접속 동안 같다). */
    @Override
    public org.domi.furnace.api.entity.Player furnaceHandle() { return handle; }

    // ---- 리스폰 지점(Paper CraftPlayer)

    @Override
    @Deprecated
    public org.bukkit.Location getBedSpawnLocation() { return getRespawnLocation(); }

    /** Paper: 지금 되살아날 자리(침대·정박기 둘레, 충전은 쓰지 않는다). 지점이 없거나 블록이 없어졌으면 null. */
    @Override
    public org.bukkit.Location getRespawnLocation() { return handle.respawnLocationNow().map(Compat::location).orElse(null); }

    @Override
    @Deprecated
    public void setBedSpawnLocation(org.bukkit.Location location) { setBedSpawnLocation(location, false); }

    @Override
    @Deprecated
    public void setBedSpawnLocation(org.bukkit.Location location, boolean override) { setRespawnLocation(location, override); }

    @Override
    public void setRespawnLocation(org.bukkit.Location location) { setRespawnLocation(location, false); }

    @Override
    public void setRespawnLocation(org.bukkit.Location location, boolean force) { handle.setRespawnPoint(Compat.location(location), force); }

    @Override
    public void furnaceHandle(org.domi.furnace.api.entity.Entity fresh) {
        if (fresh != handle) throw new IllegalArgumentException("the player handle does not change while connected");
    }

    @Override
    public net.minecraft.server.level.ServerPlayer getHandle() {
        var sp = (net.minecraft.server.level.ServerPlayer) super.getHandle();
        sp.furnaceRefreshMenus();   // containerMenu·inventoryMenu 필드를 서버 창에 맞춘다(필드는 바닐라처럼 공개 필드라 읽는 쪽이 부를 곳이 없다)
        return sp;
    }

    /** Paper {@code CraftPlayer#getProfile}: 서버 플레이어의 GameProfile(바닐라 {@code getGameProfile} 과 같은 객체). */
    public com.mojang.authlib.GameProfile getProfile() { return getHandle().getGameProfile(); }

    @Override
    protected net.minecraft.world.entity.Entity createHandle() { return new net.minecraft.server.level.ServerPlayer(this); }

    private org.bukkit.craftbukkit.inventory.CraftInventory enderChest;

    @Override
    public org.bukkit.inventory.Inventory getEnderChest() {
        if (furnaceOutsideWorld()) return super.getEnderChest();
        var e = enderChest;
        if (e == null) enderChest = e = new org.bukkit.craftbukkit.inventory.CraftInventory(furnaceHandle().enderChest(),
                org.bukkit.event.inventory.InventoryType.ENDER_CHEST, () -> this);
        return e;
    }

    private CraftInventoryPlayer inventory;

    @Override
    public org.bukkit.inventory.PlayerInventory getInventory() {
        if (furnaceOutsideWorld()) return super.getInventory();
        CraftInventoryPlayer i = inventory;
        if (i == null) inventory = i = new CraftInventoryPlayer(this);
        return i;
    }

    @Override
    public org.bukkit.inventory.ItemStack getItemInHand() { return getInventory().getItemInHand(); }

    @Override
    public void setItemInHand(org.bukkit.inventory.ItemStack item) { getInventory().setItemInHand(item); }

    @Override
    public void updateInventory() {}

    @Override
    public org.bukkit.inventory.InventoryView openInventory(org.bukkit.inventory.Inventory inventory) {
        java.util.Objects.requireNonNull(inventory, "inventory");
        if (furnaceOutsideWorld()) return null;   // Paper: connection 이 null 이면 null
        return org.bukkit.craftbukkit.inventory.CraftInventoryCustom.open(this, inventory);
    }

    @Override
    public void openInventory(org.bukkit.inventory.InventoryView view) {
        com.google.common.base.Preconditions.checkArgument(this.equals(view.getPlayer()), "InventoryView must belong to the opening player");
        if (furnaceOutsideWorld()) return;
        if (org.domi.furnace.compat.paper.LazyMenuView.openIfLazy(view)) return;   // MenuType#create 의 아직 열리지 않은 창
        // Paper: 지금 창을 OPEN_NEW 로 닫고(열기가 알아서 바꿈) 그 창의 위 인벤토리를 그 창의 제목으로 연다
        org.bukkit.inventory.InventoryView opened = org.bukkit.craftbukkit.inventory.CraftInventoryCustom.open(this, view.getTopInventory());
        String title = view.getTitle();
        if (!title.equals(opened.getTitle())) opened.setTitle(title);
    }

    @Override
    public org.bukkit.inventory.InventoryView openMerchant(org.bukkit.entity.Villager trader, boolean force) {
        java.util.Objects.requireNonNull(trader, "trader");
        return openMerchant((org.bukkit.inventory.Merchant) trader, force);
    }

    /** Paper CraftHumanEntity#openMerchant: 거래 중이면 force 일 때만, 열 수 없으면 null. 창 열기는 연결 스레드에서 이뤄진다. */
    @Override
    public org.bukkit.inventory.InventoryView openMerchant(org.bukkit.inventory.Merchant merchant, boolean force) {
        java.util.Objects.requireNonNull(merchant, "merchant");
        if (furnaceOutsideWorld()) return null;
        org.domi.furnace.api.inventory.MerchantLink link;
        boolean opened;
        String title = org.bukkit.event.inventory.InventoryType.MERCHANT.getDefaultTitle();
        if (merchant instanceof org.bukkit.craftbukkit.inventory.CraftMerchantCustom c) {
            opened = handle.openMerchant(c.furnaceHandle(), force);
            link = new org.domi.furnace.api.inventory.MerchantLink(null, c.furnaceHandle(), () -> liveSelected(false), () -> liveSelected(true));
            title = Compat.legacy(c.furnaceHandle().title());
        } else if (merchant instanceof org.bukkit.craftbukkit.entity.CraftAbstractVillager v && v.furnaceHandle() instanceof org.domi.furnace.api.entity.Merchant m) {
            opened = handle.openMerchant(m, force);
            link = new org.domi.furnace.api.inventory.MerchantLink(m, null, () -> liveSelected(false), () -> liveSelected(true));
        } else {
            throw new IllegalArgumentException("Can't open merchant " + merchant);   // Paper: 주민·createMerchant 것만
        }
        if (!opened) return null;
        return org.domi.furnace.compat.paper.CompatInventories.merchantView(this, org.domi.furnace.compat.paper.SnapshotInventory.slots("minecraft:merchant", null, 3),
                title, null, link);
    }

    /** 창이 열린 뒤의 고른 거래(active 면 지불 칸에 맞는 거래 번호, 아니면 -1 대신 0) — 아직 안 열렸으면 기본값. */
    private int liveSelected(boolean active) {
        var l = handle.openMerchantLink();
        return l == null ? (active ? -1 : 0) : (active ? l.activeIndex() : l.selectedIndex()).getAsInt();
    }

    @Override
    public void closeInventory() {
        if (furnaceOutsideWorld()) super.closeInventory();
        else handle.closeContainer();
    }

    @Override
    public org.bukkit.inventory.InventoryView getOpenInventory() {
        return furnaceOutsideWorld() ? super.getOpenInventory() : org.bukkit.craftbukkit.inventory.CraftInventoryCustom.openView(this);
    }

    @Override
    public String getName() { return handle.name(); }

    /** Paper CraftPlayer#getPersistentDataContainer: 반환형이 CraftPersistentDataContainer(플러그인이 이 서술자로 링크한다). */
    @Override
    public org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer getPersistentDataContainer() {
        return (org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer) super.getPersistentDataContainer();
    }

    /**
     * Paper displayName(): 표시 이름을 Adventure 글로. 바꾼 이름이 있으면 그 글, 없으면 {@link #getDisplayName()} 의 이름 그대로.
     * Adventure 라이브러리는 서버가 쓰는 플러그인이 있을 때 받아 둔다(이 호출이 닿는 플러그인은 이미 Adventure 를 쓴다).
     */
    @Override
    public net.kyori.adventure.text.Component displayName() {
        org.domi.furnace.api.text.Text custom = handle.customDisplayName();
        org.domi.furnace.api.text.Text text = custom != null ? custom : org.domi.furnace.api.text.Text.text(getDisplayName());
        return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(text.toJson());
    }

    @Override
    public void displayName(net.kyori.adventure.text.Component displayName) {
        net.kyori.adventure.text.Component c = displayName != null ? displayName : net.kyori.adventure.text.Component.text(getName());
        handle.customDisplayName(AdventureBridge.text(c));
    }

    @Override
    public String getDisplayName() {
        org.domi.furnace.api.text.Text custom = handle.customDisplayName();
        if (custom != null) return Compat.legacy(custom);
        // Paper adventure$displayName: 접속 때의 이름 — setPlayerProfile 로 이름이 바뀌어도 그대로다(설계 R4)
        var c = handle.connection();
        return c != null && c.name() != null ? c.name() : handle.name();
    }

    @Override
    public void setDisplayName(String name) { handle.customDisplayName(name == null ? null : Compat.text(name)); }

    /** Paper getPlayerListName: 정하지 않았으면 플레이어 이름, 있으면 그 글의 레거시 문자열. */
    @Override
    public String getPlayerListName() {
        org.domi.furnace.api.text.Text t = handle.listName();
        return t == null ? getName() : Compat.legacy(t);
    }

    /** Paper setPlayerListName: null·빈 문자열이거나 플레이어 이름과 같으면 기본 이름으로 되돌린다. */
    @Override
    public void setPlayerListName(String name) {
        if (name == null || name.isEmpty() || name.equals(getName())) handle.listName(null);   // Paper: fromStringOrNull("") 도 null
        else handle.listName(Compat.text(name));
    }

    /** Paper playerListName(): 정하지 않았으면 이름 글. */
    @Override
    public net.kyori.adventure.text.Component playerListName() {
        org.domi.furnace.api.text.Text t = handle.listName();
        if (t == null) t = org.domi.furnace.api.text.Text.text(getName());
        return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(t.toJson());
    }

    /** Paper playerListName(Component): null 이면 기본 이름으로 되돌린다. */
    @Override
    public void playerListName(net.kyori.adventure.text.Component name) {
        handle.listName(AdventureBridge.text(name));
    }

    @Override
    public boolean isOnline() { return handle.isOnline(); }

    @Override
    public Player getPlayer() { return handle.isOnline() ? this : null; }

    @Override
    public InetSocketAddress getAddress() { return handle.address(); }

    @Override
    public void kickPlayer(String message) { handle.kick(message == null ? org.domi.furnace.api.text.Text.empty() : Compat.text(message)); }

    @Override
    public org.bukkit.craftbukkit.scoreboard.CraftScoreboard getScoreboard() { return org.bukkit.craftbukkit.scoreboard.CraftScoreboardManager.get().getPlayerBoard(this); }

    /** Paper setScoreboard: 접속이 끊기는 중이면(경합) 조용히 넘어간다 — Paper 도 그 검사를 뺐다. */
    @Override
    public void setScoreboard(org.bukkit.scoreboard.Scoreboard scoreboard) {
        com.google.common.base.Preconditions.checkArgument(scoreboard != null, "Scoreboard cannot be null");
        org.bukkit.craftbukkit.scoreboard.CraftScoreboardManager.get().setPlayerBoard(this, scoreboard);
    }

    @Override
    public float getCooldownPeriod() { return handle.attackStrengthDelay(); }

    @Override
    public float getCooledAttackStrength(float adjustTicks) { return handle.attackStrengthScale(adjustTicks); }

    @Override
    public void resetCooldown() { handle.resetAttackStrength(); }

    @Override
    public GameMode getPreviousGameMode() { return handle.previousGameMode().map(m -> GameMode.getByValue(m.id())).orElse(null); }

    @Override
    public String getClientBrandName() { return handle.clientBrand(); }

    @Override
    public boolean hasSeenWinScreen() { return handle.seenCredits(); }

    @Override
    public void setHasSeenWinScreen(boolean hasSeenWinScreen) { handle.setSeenCredits(hasSeenWinScreen); }

    @Override
    public int getWardenWarningCooldown() { return handle.wardenWarningCooldown(); }

    @Override
    public void setWardenWarningCooldown(int cooldown) { handle.setWardenWarningCooldown(Math.max(cooldown, 0)); }

    @Override
    public int getWardenTimeSinceLastWarning() { return handle.wardenTicksSinceLastWarning(); }

    @Override
    public void setWardenTimeSinceLastWarning(int time) { handle.setWardenTicksSinceLastWarning(time); }

    @Override
    public int getWardenWarningLevel() { return handle.wardenWarningLevel(); }

    @Override
    public void setWardenWarningLevel(int warningLevel) { handle.setWardenWarningLevel(warningLevel); }

    @Override
    public void increaseWardenWarningLevel() { handle.increaseWardenWarningLevel(); }

    /** Paper: 게임 이벤트 WIN_GAME(1) — 접속이 끊겼으면 아무것도 안 한다. */
    @Override
    public void showWinScreen() { if (handle.isOnline()) handle.sendGameEvent(4, 1.0F); }

    @Override
    public void showDemoScreen() { if (handle.isOnline()) handle.sendGameEvent(5, 0.0F); }

    @Override
    public void showElderGuardian(boolean silent) { if (handle.isOnline()) handle.sendGameEvent(10, silent ? 0.0F : 1.0F); }

    @Override
    public java.time.Duration getIdleDuration() { return java.time.Duration.ofMillis(System.currentTimeMillis() - handle.lastActionTime()); }

    @Override
    public void resetIdleDuration() { handle.resetLastActionTime(); }

    @Override
    public boolean isAllowingServerListings() { return handle.allowsServerListings(); }

    @Override
    public org.bukkit.Location getCompassTarget() { return handle.compassTarget().map(Compat::location).orElse(null); }

    @Override
    public void setCompassTarget(org.bukkit.Location loc) {
        if (loc == null) throw new IllegalArgumentException("Location cannot be null");
        if (!handle.isOnline()) return;
        handle.sendCompassTarget(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(), loc.getYaw());
    }

    @Override
    public net.kyori.adventure.util.TriState hasFlyingFallDamage() { return net.kyori.adventure.util.TriState.byBoolean(handle.flyingFallDamage()); }

    @Override
    public void setFlyingFallDamage(net.kyori.adventure.util.TriState flyingFallDamage) {
        if (flyingFallDamage == null) throw new NullPointerException("flyingFallDamage");
        handle.setFlyingFallDamage(flyingFallDamage.toBoolean());
    }

    @Override
    public void sendHealthUpdate() { handle.sendHealthUpdate((float) getHealth(), handle.foodLevel(), handle.saturation()); }

    @Override
    public void sendHealthUpdate(double health, int foodLevel, float saturation) { handle.sendHealthUpdate((float) health, foodLevel, saturation); }

    @Override
    public void sendExperienceChange(float progress, int level) {
        if (!(progress >= 0.0 && progress <= 1.0)) throw new IllegalArgumentException("Experience progress must be between 0.0 and 1.0 (" + progress + ")");
        if (level < 0) throw new IllegalArgumentException("Experience level must not be negative (" + level + ")");
        if (!handle.isOnline()) return;
        handle.sendExperience(progress, getTotalExperience(), level);
    }

    @Override
    public void kick() { kick(net.kyori.adventure.text.Component.translatable("multiplayer.disconnect.kicked")); }

    /** Paper kick(Component)(NMS shim 5e-3 — Axiom 이 쓴다): Adventure 글을 JSON 으로 옮겨 그대로 이유로 보낸다. */
    @Override
    public void kick(net.kyori.adventure.text.Component message) { kick(message, org.bukkit.event.player.PlayerKickEvent.Cause.PLUGIN); }

    /** Paper kick(Component, Cause): 이유 글을 JSON 으로 옮겨 원인과 함께 내보낸다(null 이유는 빈 글). */
    @Override
    public void kick(net.kyori.adventure.text.Component message, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        handle.kick(AdventureBridge.textOrEmpty(message),
                org.domi.furnace.api.event.player.PlayerKickEvent.Cause.valueOf(cause.name()));
    }

    @Override
    public long getPlayerTime() { return handle.playerTime(); }

    @Override
    public long getPlayerTimeOffset() { return handle.playerTimeOffset(); }

    @Override
    public boolean isPlayerTimeRelative() { return handle.playerTimeRelative(); }

    @Override
    public void setPlayerTime(long time, boolean relative) { handle.setPlayerTime(time, relative); }

    @Override
    public void resetPlayerTime() { setPlayerTime(0L, true); }

    @Override
    public org.bukkit.WeatherType getPlayerWeather() {
        var w = handle.playerWeather();
        return w == null ? null : org.bukkit.WeatherType.valueOf(w.name());
    }

    @Override
    public void setPlayerWeather(org.bukkit.WeatherType type) {
        handle.setPlayerWeather(org.domi.furnace.api.entity.PlayerWeather.valueOf(type.name()), true);
    }

    @Override
    public void resetPlayerWeather() { handle.resetPlayerWeather(); }

    @Override
    @Deprecated
    public void setTexturePack(String url) { setResourcePack(url); }

    @Override
    public int getLevel() { return handle.level(); }

    @Override
    public void setLevel(int level) {
        if (level < 0) throw new IllegalArgumentException("Experience level must not be negative (" + level + ")");
        handle.setLevel(level);
    }

    @Override
    public void giveExp(int amount) { handle.giveExperience(amount); }

    // ---- 경험치(Paper CraftPlayer — 필드를 바꾸고 lastSentExp = -1 로 다음 틱에 다시 보낸다)

    @Override
    public float getExp() { return handle.expProgress(); }

    @Override
    public void setExp(float exp) {
        if (!(exp >= 0.0 && exp <= 1.0)) throw new IllegalArgumentException("Experience progress must be between 0.0 and 1.0 (" + exp + ")");
        handle.setExpProgress(exp);
    }

    @Override
    public int getTotalExperience() { return handle.totalExperience(); }

    @Override
    public void setTotalExperience(int exp) {
        if (exp < 0) throw new IllegalArgumentException("Total experience points must not be negative (" + exp + ")");
        handle.setTotalExperience(exp);
    }

    @Override
    public void giveExpLevels(int amount) { handle.giveExperienceLevels(amount); }

    @Override
    public void setExperienceLevelAndProgress(int totalExperience) {
        if (totalExperience < 0) throw new IllegalArgumentException("Total experience points must not be negative (" + totalExperience + ")");
        int level = calculateLevelsForExperiencePoints(totalExperience);
        handle.setLevelAndProgress(level, totalExperience - calculateTotalExperiencePoints(level));
    }

    @Override
    public int calculateTotalExperiencePoints() {
        return calculateTotalExperiencePoints(getLevel()) + Math.round(getExperiencePointsNeededForNextLevel() * getExp());
    }

    @Override
    public int getExperiencePointsNeededForNextLevel() { return handle.xpNeededForNextLevel(); }

    @Override
    public int getExpToLevel() { return handle.xpNeededForNextLevel(); }

    /** Paper CraftPlayer.calculateTotalExperiencePoints(int): 그 레벨까지 모인 점수(바닐라 레벨 공식의 합). */
    private int calculateTotalExperiencePoints(int level) {
        if (level <= 16) return (int) (Math.pow(level, 2) + 6 * level);
        if (level <= 31) return (int) (2.5 * Math.pow(level, 2) - 40.5 * level + 360.0);
        return (int) (4.5 * Math.pow(level, 2) - 162.5 * level + 2220.0);
    }

    /** Paper CraftPlayer.calculateLevelsForExperiencePoints(int): 위 공식의 역. */
    private int calculateLevelsForExperiencePoints(int points) {
        if (points <= 352) return (int) Math.floor(Math.sqrt(points + 9) - 3);
        if (points <= 1507) return (int) Math.floor(8.1 + Math.sqrt(0.4 * (points - 7839.0 / 40.0)));
        return (int) Math.floor(325.0 / 18.0 + Math.sqrt(2.0 / 9.0 * (points - 54215.0 / 72.0)));
    }

    // ---- 걷기·날기 속도(Paper: 능력 값의 두 배, 바꾸면 능력 패킷 + 걷기는 이동 속도 속성 기본값도)

    @Override
    public float getWalkSpeed() { return abilities().walkingSpeed() * 2; }

    @Override
    public void setWalkSpeed(float value) {
        validateSpeed(value);
        var a = abilities();
        float walking = value / 2;
        internals().setPlayerAbilities(handle, new org.domi.furnace.api.internal.ChunkInternals.PlayerAbilities(a.invulnerable(), a.flying(), a.mayfly(),
                a.instabuild(), a.mayBuild(), a.flyingSpeed(), walking), true);
        getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED).setBaseValue(walking);
    }

    @Override
    public float getFlySpeed() { return abilities().flyingSpeed() * 2; }

    @Override
    public void setFlySpeed(float value) {
        validateSpeed(value);
        var a = abilities();
        internals().setPlayerAbilities(handle, new org.domi.furnace.api.internal.ChunkInternals.PlayerAbilities(a.invulnerable(), a.flying(), a.mayfly(),
                a.instabuild(), a.mayBuild(), value / 2, a.walkingSpeed()), true);
    }

    private static void validateSpeed(float value) {
        if (!(value <= 1.0F && value >= -1.0F)) throw new IllegalArgumentException("Speed value (" + value + ") need to be between -1f and 1f");
    }

    private org.domi.furnace.api.internal.ChunkInternals.PlayerAbilities abilities() { return internals().playerAbilities(handle); }

    private static org.domi.furnace.api.internal.ChunkInternals internals() { return org.domi.furnace.compat.nms.NmsChunks.bridge(); }

    @Override
    public int getFoodLevel() { return handle.foodLevel(); }

    @Override
    public void setFoodLevel(int value) { handle.setFoodLevel(value); }

    @Override public boolean getAffectsSpawning() { return handle.affectsSpawning(); }

    @Override public void setAffectsSpawning(boolean affects) { handle.setAffectsSpawning(affects); }

    private volatile org.bukkit.craftbukkit.CraftWorldBorder clientWorldBorder;

    @Override public org.bukkit.WorldBorder getWorldBorder() { return clientWorldBorder; }

    @Override
    public void setWorldBorder(org.bukkit.WorldBorder border) {
        org.bukkit.craftbukkit.CraftWorldBorder craft = (org.bukkit.craftbukkit.CraftWorldBorder) border;
        if (border != null && !craft.isVirtual() && !craft.getWorld().equals(getWorld())) {
            throw new UnsupportedOperationException("Cannot set player world border to that of another world");
        }
        // Paper: 월드에 묶인 보더(또는 null)는 가상 보더를 풀고 월드 보더를 다시 보낸다
        boolean virtual = craft != null && craft.isVirtual();
        clientWorldBorder = virtual ? craft : null;
        internals().setPlayerBorder(handle, virtual ? ((org.domi.furnace.compat.nms.port.PortPeer) craft.getHandle()).furnacePortKey() : null);
    }

    @Override
    public void lookAt(double x, double y, double z, io.papermc.paper.entity.LookAnchor playerAnchor) {
        handle.lookAt(x, y, z, playerAnchor == io.papermc.paper.entity.LookAnchor.EYES, -1, false);
    }

    @Override
    public void lookAt(org.bukkit.entity.Entity entity, io.papermc.paper.entity.LookAnchor playerAnchor, io.papermc.paper.entity.LookAnchor entityAnchor) {
        var target = ((CraftEntity) entity).getHandle();
        boolean entityEyes = entityAnchor == io.papermc.paper.entity.LookAnchor.EYES;
        // EntityAnchorArgument.Anchor.apply(entity): 발은 위치, 눈은 getEyePosition(y + 눈높이)
        double ty = target.getY() + (entityEyes ? target.getEyeHeight() : 0.0);
        handle.lookAt(target.getX(), ty, target.getZ(), playerAnchor == io.papermc.paper.entity.LookAnchor.EYES, entity.getEntityId(), entityEyes);
    }

    @Override public boolean isSleepingIgnored() { return handle.sleepingIgnored(); }
    @Override public void setSleepingIgnored(boolean isSleeping) { handle.setSleepingIgnored(isSleeping); }

    @Override public double getHealthScale() { return handle.healthScale(); }
    /** Paper: 진짜 체력 값만 바꾼다(NaN 은 무시, 0 이어도 죽음 처리는 없다) — 서버 체력이 하나라 NMS setHealth 와 같은 일이다. */
    public void setRealHealth(double health) {
        if (!Double.isNaN(health)) getHandle().setHealth((float) health);
    }

    /** Paper: 사라진 엔티티의 숨김·보임 기록을 잊는다. */
    public void onEntityRemove(net.minecraft.world.entity.Entity entity) {
        org.domi.furnace.compat.CompatInternals.get().lifecycle().forgetVisibility(handle, entity.getUUID());
    }

    /** Paper: 화면에 보일 체력(배율을 켰으면 배율로). */
    public float getScaledHealth() { return (float) (isHealthScaled() ? getHealth() * getHealthScale() / getMaxHealth() : getHealth()); }

    @Override public boolean isHealthScaled() { return handle.isHealthScaled(); }

    @Override
    public void setHealthScale(double scale) {
        com.google.common.base.Preconditions.checkArgument(scale > 0F, "Must be greater than 0");
        handle.setHealthScale(scale);
    }

    @Override public void setHealthScaled(boolean scale) { handle.setHealthScaled(scale); }

    /** Paper: 비율을 켠 플레이어에게 최대 체력 속성을 비율 값으로 바꿔 속성 묶음과 체력을 다시 보낸다(서버가 한 번에 한다). */
    public void updateScaledHealth() { handle.updateScaledHealth(); }

    /** Paper {@code updateScaledHealth(sendHealth)}: 속성 묶음과 체력을 다시 보낸다(Furnace 는 둘을 늘 같이 보낸다). */
    public void updateScaledHealth(boolean sendHealth) { handle.updateScaledHealth(); }

    /** Paper: 보낼 속성 묶음에서 최대 체력을 빼고, 비율이면 비율 값(아니면 진짜 최대 체력)으로 새 최대 체력 속성을 넣는다. 비율 꺼짐·강제 아님이면 그대로. */
    public void injectScaledMaxHealth(java.util.Collection<net.minecraft.world.entity.ai.attributes.AttributeInstance> collection, boolean force) {
        if (!isHealthScaled() && !force) return;
        for (var attribute : collection) {
            if (attribute.getAttribute() == net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH) {
                collection.remove(attribute);
                break;
            }
        }
        var dummy = new net.minecraft.world.entity.ai.attributes.AttributeInstance(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, attribute -> {});
        double healthMod = isHealthScaled() ? getHealthScale() : getMaxHealth();
        if (healthMod >= Float.MAX_VALUE || healthMod <= 0) {
            healthMod = 20; // Reset health
            getServer().getLogger().warning(getName() + " tried to crash the server with a large health attribute");
        }
        dummy.setBaseValue(healthMod);
        collection.add(dummy);
    }

    /** Paper: API 의 속도 상대 표시를 바닐라 표시로. 속도 쪽이 아닌 표시는 Paper 처럼 던진다. */
    public static net.minecraft.world.entity.Relative deltaRelativeToNMS(io.papermc.paper.entity.TeleportFlag.Relative apiFlag) {
        // enum switch 는 합성 클래스(CraftPlayer$N)를 만들어 Paper 의 익명 클래스 번호와 어긋나므로 비교로 쓴다.
        if (apiFlag == io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_X) return net.minecraft.world.entity.Relative.DELTA_X;
        if (apiFlag == io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Y) return net.minecraft.world.entity.Relative.DELTA_Y;
        if (apiFlag == io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Z) return net.minecraft.world.entity.Relative.DELTA_Z;
        if (apiFlag == io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_ROTATION) return net.minecraft.world.entity.Relative.ROTATE_DELTA;
        throw new MatchException(null, null);
    }

    /** Paper: 바닐라 상대 표시를 API 의 속도 상대 표시로. 위치·각도 표시는 null. */
    public static io.papermc.paper.entity.TeleportFlag.Relative deltaRelativeToAPI(net.minecraft.world.entity.Relative nmsFlag) {
        if (nmsFlag == net.minecraft.world.entity.Relative.DELTA_X) return io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_X;
        if (nmsFlag == net.minecraft.world.entity.Relative.DELTA_Y) return io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Y;
        if (nmsFlag == net.minecraft.world.entity.Relative.DELTA_Z) return io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Z;
        if (nmsFlag == net.minecraft.world.entity.Relative.ROTATE_DELTA) return io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_ROTATION;
        return null;
    }

    /** Paper unlistedEntities: 이 플레이어의 탭 목록에서 뺀 플레이어. */
    private final java.util.Set<java.util.UUID> unlistedEntities = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private void sendListed(Player other, boolean listed) {
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoUpdatePacket(
                java.util.EnumSet.of(org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED),
                java.util.List.of(new org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoUpdatePacket.Entry(
                        other.getUniqueId(), null, null, null, listed, 0, null))));
    }

    @Override
    public boolean listPlayer(Player other) {
        com.google.common.base.Preconditions.checkNotNull(other, "hidden entity cannot be null");
        if (!handle.isOnline()) return false;
        if (!canSee(other)) throw new IllegalStateException("Player cannot see other player");
        if (unlistedEntities.remove(other.getUniqueId())) {
            sendListed(other, true);
            return true;
        }
        return false;
    }

    @Override
    public boolean unlistPlayer(Player other) {
        com.google.common.base.Preconditions.checkNotNull(other, "hidden entity cannot be null");
        if (!handle.isOnline()) return false;
        if (!canSee(other)) return false;
        if (unlistedEntities.add(other.getUniqueId())) {
            sendListed(other, false);
            return true;
        }
        return false;
    }

    @Override public boolean isListed(Player other) { return !unlistedEntities.contains(other.getUniqueId()); }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getClientOption(com.destroystokyo.paper.ClientOption<T> type) {
        Object value;
        if (com.destroystokyo.paper.ClientOption.SKIN_PARTS == type) value = new com.destroystokyo.paper.PaperSkinParts(handle.skinParts());
        else if (com.destroystokyo.paper.ClientOption.CHAT_COLORS_ENABLED == type) value = handle.chatColorsEnabled();
        else if (com.destroystokyo.paper.ClientOption.CHAT_VISIBILITY == type) value = com.destroystokyo.paper.ClientOption.ChatVisibility.valueOf(handle.chatVisibility());
        else if (com.destroystokyo.paper.ClientOption.LOCALE == type) value = getLocale();
        else if (com.destroystokyo.paper.ClientOption.MAIN_HAND == type) value = getMainHand();
        else if (com.destroystokyo.paper.ClientOption.VIEW_DISTANCE == type) value = getClientViewDistance();
        else if (com.destroystokyo.paper.ClientOption.ALLOW_SERVER_LISTINGS == type) value = isAllowingServerListings();
        else if (com.destroystokyo.paper.ClientOption.TEXT_FILTERING_ENABLED == type) value = handle.textFilteringEnabled();
        else if (com.destroystokyo.paper.ClientOption.PARTICLE_VISIBILITY == type) value = com.destroystokyo.paper.ClientOption.ParticleVisibility.values()[handle.particleStatus()];
        else throw new RuntimeException("Unknown settings type");
        return type.getType().cast(value);
    }

    @Override public java.net.InetSocketAddress getHAProxyAddress() { return handle.isOnline() ? handle.haProxyAddress() : null; }

    @Override
    public void chat(String msg) {
        com.google.common.base.Preconditions.checkArgument(msg != null, "msg");
        handle.chat(msg);
    }

    @Override
    public boolean performCommand(String command) { return handle.performCommand(command); }

    @Override
    public int getPing() { return handle.ping(); }

    @Override
    public String getLocale() { return handle.locale() == null ? "en_us" : handle.clientLanguage(); }   // Paper: 클라이언트가 보낸 글자 그대로

    @Override
    public int getClientViewDistance() { return handle.clientViewDistance(); }

    @Override
    public int getViewDistance() { return handle.viewDistance(); }

    /** Paper: 불러오는 거리를 값 + 1 로(검사 없음). */
    @Override
    public void setViewDistance(int viewDistance) { handle.setViewDistance(viewDistance); }

    @Override
    public int getSimulationDistance() { return handle.simulationDistance(); }

    @Override
    public void setSimulationDistance(int simulationDistance) { handle.setSimulationDistance(simulationDistance); }

    @Override
    public int getSendViewDistance() { return handle.sendViewDistance(); }

    @Override
    public void setSendViewDistance(int viewDistance) { handle.setSendViewDistance(viewDistance); }

    @Override
    public Locale locale() { return handle.locale() == null ? Locale.US : handle.locale(); }   // Paper ServerPlayer.adventure$locale 기본값 Locale.US

    @Override
    public void updateCommands() {
        if (handle.isOnline()) Compat.furnace().commands().updateCommands(handle);   // CraftBukkit: 접속 전(연결이 없을 때)이면 아무것도 안 한다
    }

    @Override
    public GameMode getGameMode() { return GameMode.valueOf(handle.gameMode().name()); }

    @Override
    public void setGameMode(GameMode mode) {
        if (furnaceOutsideWorld()) return;   // Paper: 접속 처리기가 없으면 아무것도 하지 않는다
        handle.setGameMode(org.domi.furnace.api.entity.GameMode.valueOf(mode.name()));
    }

    // ---- 소리·입자(H4 묶음 C) — 이 사람에게만. Paper CraftPlayer 처럼 null 인자는 조용히 넘어간다

    @Override
    public void playSound(org.bukkit.Location loc, org.bukkit.Sound sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed) {
        if (sound == null) return;
        playSound(loc, org.domi.furnace.compat.paper.CompatEffects.key(sound), category, volume, pitch, seed);
    }

    @Override
    public void playSound(org.bukkit.Location loc, String sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed) {
        if (loc == null || sound == null || category == null || !handle.isOnline()) return;
        handle.playSound(org.domi.furnace.compat.paper.CompatEffects.sound(sound, category, volume, pitch), loc.getX(), loc.getY(), loc.getZ(), seed);
    }

    @Override
    public void playSound(org.bukkit.entity.Entity entity, org.bukkit.Sound sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed) {
        if (sound == null) return;
        playSound(entity, org.domi.furnace.compat.paper.CompatEffects.key(sound), category, volume, pitch, seed);
    }

    @Override
    public void playSound(org.bukkit.entity.Entity entity, String sound, org.bukkit.SoundCategory category, float volume, float pitch, long seed) {
        if (!(entity instanceof CraftEntity ce) || sound == null || category == null || !handle.isOnline()) return;
        handle.playSound(org.domi.furnace.compat.paper.CompatEffects.sound(sound, category, volume, pitch), ce.furnaceHandle(), seed);
    }

    // ---- 레벨 이벤트(Paper CraftPlayer#playEffect) — 이 사람에게만, 거리와 관계없이

    @Override
    public void playEffect(org.bukkit.Location loc, org.bukkit.Effect effect, int data) {
        if (effect == null) throw new IllegalArgumentException("Effect cannot be null");
        if (loc == null) throw new IllegalArgumentException("Location cannot be null");
        if (!handle.isOnline()) return;
        handle.sendPacket(org.bukkit.craftbukkit.CraftEffect.packet(loc, effect, data));
    }

    @Override
    public <T> void playEffect(org.bukkit.Location loc, org.bukkit.Effect effect, T data) {
        org.bukkit.craftbukkit.CraftEffect.checkData(effect, data);
        playEffect(loc, effect, org.bukkit.craftbukkit.CraftEffect.getDataValue(effect, data));
    }

    // ---- 웅크림·달리기(Paper CraftPlayer: isShiftKeyDown·isSprinting)

    @Override
    public boolean isSneaking() { return handle.isSneaking(); }

    @Override
    public int getPlayerListOrder() { return handle.playerListOrder(); }

    @Override
    public void setPlayerListOrder(int order) {
        com.google.common.base.Preconditions.checkArgument(order >= 0, "order cannot be negative");
        handle.setPlayerListOrder(order);
    }

    @Override
    public java.util.Collection<org.bukkit.entity.EnderPearl> getEnderPearls() {
        java.util.List<org.bukkit.entity.EnderPearl> out = new java.util.ArrayList<>();
        for (var pearl : handle.enderPearls()) out.add((org.bukkit.entity.EnderPearl) org.domi.furnace.compat.paper.Compat.entity(pearl));
        return out;
    }

    @Override
    public org.bukkit.Input getCurrentInput() { return new org.bukkit.craftbukkit.CraftInput(handle.inputKeys()); }

    @Override
    public boolean isSprinting() { return handle.isSprinting(); }

    @Override
    public void setSprinting(boolean sprinting) { handle.setSprinting(sprinting); }

    /** category 가 null 이면 MASTER(CraftPlayer 와 같다 — 모든 분류가 아니다). */
    @Override
    public void stopSound(String sound, org.bukkit.SoundCategory category) {
        if (!handle.isOnline()) return;
        org.bukkit.SoundCategory c = category == null ? org.bukkit.SoundCategory.MASTER : category;
        handle.stopSound(org.domi.furnace.compat.paper.CompatEffects.source(c), sound);
    }

    @Override
    public void stopSound(org.bukkit.SoundCategory category) {
        java.util.Objects.requireNonNull(category, "category");   // CraftPlayer 도 SoundSource.valueOf(category.name()) 에서 NPE
        if (handle.isOnline()) handle.stopSound(org.domi.furnace.compat.paper.CompatEffects.source(category), null);
    }

    @Override
    public void stopAllSounds() {
        if (handle.isOnline()) handle.stopSound(null, null);
    }

    @Override
    public <T> void spawnParticle(org.bukkit.Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ,
                                  double extra, T data, boolean force) {
        org.domi.furnace.api.world.ParticleEffect effect = org.domi.furnace.compat.paper.CompatEffects.particle(particle, data);
        if (handle.isOnline()) handle.spawnParticle(effect, x, y, z, count, offsetX, offsetY, offsetZ, extra, force);
    }

    // ---- 플러그인 메시지

    /**
     * CraftPlayer.sendPluginMessage 와 같다: 검사(켜진 플러그인·보내는 채널 등록·1 MiB) 뒤, 클라이언트가 그 채널을 알렸을 때만 보낸다.
     * "BungeeCord" 는 "bungeecord:main" 으로 나간다. 접속이 끊겼으면 아무 일도 없다.
     */
    @Override
    public void sendPluginMessage(org.bukkit.plugin.Plugin source, String channel, byte[] message) {
        org.bukkit.plugin.messaging.StandardMessenger.validatePluginMessage(Compat.messenger(), source, channel, message);
        if (!handle.isOnline()) return;
        // 선 이름("bungeecord:main")으로 바꿔 찾는다 — getListeningPluginChannels().contains(channel) 과 같은 결과, 집합을 만들지 않는다
        String wire = org.bukkit.plugin.messaging.StandardMessenger.validateAndCorrectChannel(channel);
        if (handle.listeningPluginChannels().contains(wire)) handle.sendPluginMessage(wire, message);
    }

    /** Paper CraftPlayer.addChannel — 클라이언트가 알리지 않은 채널도 듣는 것으로 친다(채널 128개를 넘으면 IllegalStateException). */
    public void addChannel(String channel) {
        com.google.common.base.Preconditions.checkState(System.getProperty("paper.disableChannelLimit") != null
                || handle.listeningPluginChannels().size() < 128, "Cannot register channel. Too many channels registered!");
        handle.addListeningPluginChannel(org.bukkit.plugin.messaging.StandardMessenger.validateAndCorrectChannel(channel));
    }

    /** Paper CraftPlayer.removeChannel. */
    public void removeChannel(String channel) {
        handle.removeListeningPluginChannel(org.bukkit.plugin.messaging.StandardMessenger.validateAndCorrectChannel(channel));
    }

    /** 클라이언트가 minecraft:register 로 알린 채널(Bukkit 이름 — "bungeecord:main" 은 "BungeeCord", Bukkit 이 받지 않는 이름은 뺀다). */
    @Override
    public java.util.Set<String> getListeningPluginChannels() {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String wire : handle.listeningPluginChannels()) {
            String name = org.domi.furnace.compat.paper.CompatMessenger.bukkitName(wire);
            if (name != null) out.add(name);
        }
        return java.util.Collections.unmodifiableSet(out);
    }

    // ---- 비행·제목·가상 블록 (Paper CraftPlayer 와 같은 순서·검사)

    @Override
    public boolean getAllowFlight() { return handle.allowFlight(); }

    @Override
    public void setAllowFlight(boolean flight) { handle.setAllowFlight(flight); }

    @Override
    public boolean isFlying() { return handle.isFlying(); }

    @Override
    public void setFlying(boolean value) { handle.setFlying(value); }

    /** 다른 월드 위치여도 좌표만 보낸다(Paper 도 월드를 보지 않는다). 접속이 끊겼으면 아무것도 안 한다. */
    @Override
    public void sendBlockChange(org.bukkit.Location loc, org.bukkit.block.data.BlockData block) {
        if (loc == null) throw new IllegalArgumentException("Location cannot be null");
        if (block == null) throw new IllegalArgumentException("BlockData cannot be null");
        if (!handle.isOnline()) return;
        var pos = new org.domi.furnace.api.world.BlockPos(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundBlockUpdatePacket(pos,
                ((org.bukkit.craftbukkit.block.data.CraftBlockData) block).furnace()));
    }

    @Override
    public void sendTitle(String title, String subtitle) { sendTitle(title, subtitle, 10, 70, 20); }

    @Override
    public void sendTitle(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetTitlesAnimationPacket(fadeIn, stay, fadeOut));
        if (title != null)
            handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetTitleTextPacket(firstLine(title)));
        if (subtitle != null)
            handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetSubtitleTextPacket(firstLine(subtitle)));
    }

    /** CraftChatMessage.fromString(s)[0] — 레거시 문자열의 첫 줄만. */
    private static org.domi.furnace.api.text.Text firstLine(String legacy) {
        return net.minecraft.network.chat.Component.furnace(org.bukkit.craftbukkit.util.CraftChatMessage.fromString(legacy)[0]);
    }

    @Override
    public void resetTitle() { handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundClearTitlesPacket(true)); }

    // ---- 낡은 BungeeCord·Paper Title 제목: Paper 처럼 JSON 을 바닐라 글로 읽어 패킷을 바로 보낸다(번역은 클라이언트가)

    @Override
    public void setTitleTimes(int fadeInTicks, int stayTicks, int fadeOutTicks) {
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetTitlesAnimationPacket(fadeInTicks, stayTicks, fadeOutTicks));
    }

    @Override
    public void setSubtitle(net.md_5.bungee.api.chat.BaseComponent[] subtitle) {
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetSubtitleTextPacket(org.domi.furnace.compat.paper.BungeeChat.toText(subtitle)));
    }

    @Override
    public void setSubtitle(net.md_5.bungee.api.chat.BaseComponent subtitle) { setSubtitle(new net.md_5.bungee.api.chat.BaseComponent[] {subtitle}); }

    @Override
    public void showTitle(net.md_5.bungee.api.chat.BaseComponent[] title) {
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetTitleTextPacket(org.domi.furnace.compat.paper.BungeeChat.toText(title)));
    }

    @Override
    public void showTitle(net.md_5.bungee.api.chat.BaseComponent title) { showTitle(new net.md_5.bungee.api.chat.BaseComponent[] {title}); }

    @Override
    public void showTitle(net.md_5.bungee.api.chat.BaseComponent[] title, net.md_5.bungee.api.chat.BaseComponent[] subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        setTitleTimes(fadeInTicks, stayTicks, fadeOutTicks);
        setSubtitle(subtitle);
        showTitle(title);
    }

    @Override
    public void showTitle(net.md_5.bungee.api.chat.BaseComponent title, net.md_5.bungee.api.chat.BaseComponent subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        setTitleTimes(fadeInTicks, stayTicks, fadeOutTicks);
        setSubtitle(subtitle);
        showTitle(title);
    }

    @Override
    public void sendTitle(com.destroystokyo.paper.Title title) {
        if (title == null) throw new NullPointerException("Title is null");
        setTitleTimes(title.getFadeIn(), title.getStay(), title.getFadeOut());
        setSubtitle(title.getSubtitle() == null ? new net.md_5.bungee.api.chat.BaseComponent[0] : title.getSubtitle());
        showTitle(title.getTitle());
    }

    @Override
    public void updateTitle(com.destroystokyo.paper.Title title) {
        if (title == null) throw new NullPointerException("Title is null");
        setTitleTimes(title.getFadeIn(), title.getStay(), title.getFadeOut());
        if (title.getSubtitle() != null) setSubtitle(title.getSubtitle());
        showTitle(title.getTitle());
    }

    @Override
    public void hideTitle() { handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundClearTitlesPacket(false)); }

    // ---- 보이기·숨기기(Paper CraftPlayer hideEntity0·showEntity0 — 규칙·사건은 서버 EntityViews 가 맡는다)

    @Override
    public void hidePlayer(Player player) { hideEntity0(null, player); }

    @Override
    public void hidePlayer(org.bukkit.plugin.Plugin plugin, Player player) { hideEntity(plugin, player); }

    @Override
    public void hideEntity(org.bukkit.plugin.Plugin plugin, org.bukkit.entity.Entity entity) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null");
        if (!plugin.isEnabled()) throw new IllegalArgumentException("Plugin (" + plugin.getName() + ") cannot be disabled");
        hideEntity0(plugin, entity);
    }

    private void hideEntity0(org.bukkit.plugin.Plugin plugin, org.bukkit.entity.Entity entity) {
        if (entity == null) throw new IllegalArgumentException("Entity hidden cannot be null");
        if (!handle.isOnline() || equals(entity)) return;
        handle.hideEntity(plugin == null ? null : org.domi.furnace.compat.paper.CompatPluginManager.adapter(plugin), furnace(entity));
    }

    @Override
    public void showPlayer(Player player) { showEntity0(null, player); }

    @Override
    public void showPlayer(org.bukkit.plugin.Plugin plugin, Player player) { showEntity(plugin, player); }

    @Override
    public void showEntity(org.bukkit.plugin.Plugin plugin, org.bukkit.entity.Entity entity) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null");
        showEntity0(plugin, entity);   // Paper: 보이기는 꺼진 플러그인도 된다
    }

    private void showEntity0(org.bukkit.plugin.Plugin plugin, org.bukkit.entity.Entity entity) {
        if (entity == null) throw new IllegalArgumentException("Entity show cannot be null");
        if (!handle.isOnline() || equals(entity)) return;
        handle.showEntity(plugin == null ? null : org.domi.furnace.compat.paper.CompatPluginManager.adapter(plugin), furnace(entity));
    }

    @Override
    public boolean canSee(Player player) { return canSee((org.bukkit.entity.Entity) player); }

    @Override
    public boolean canSee(org.bukkit.entity.Entity entity) { return equals(entity) || handle.canSee(furnace(entity)); }

    /** CraftBukkit: 그 UUID 의 접속자가 보이는가. 접속 안 했으면 false. */
    public boolean canSeePlayer(java.util.UUID uuid) {
        Player other = getServer().getPlayer(uuid);
        return other != null && canSee(other);
    }

    // ---- Adventure Audience(Paper CraftPlayer 와 같은 몸통·같은 패킷 순서). 접속이 없으면 아무 일도 없다

    /** Paper: showBossBar 로 보인 Adventure 보스바(없으면 null). */
    private java.util.Set<net.kyori.adventure.bossbar.BossBar> activeBossBars;

    @Override
    public Iterable<? extends net.kyori.adventure.bossbar.BossBar> activeBossBars() {
        return activeBossBars != null ? java.util.Collections.unmodifiableSet(activeBossBars) : java.util.Set.of();
    }

    @Override
    public void showBossBar(net.kyori.adventure.bossbar.BossBar bar) {
        org.domi.furnace.compat.paper.AdventureBossBars.of(bar).playerShow(this);
        if (activeBossBars == null) activeBossBars = new java.util.HashSet<>();
        activeBossBars.add(bar);
    }

    @Override
    public void hideBossBar(net.kyori.adventure.bossbar.BossBar bar) {
        org.domi.furnace.compat.paper.AdventureBossBars.of(bar).playerHide(this);
        if (activeBossBars != null) {
            activeBossBars.remove(bar);
            if (activeBossBars.isEmpty()) activeBossBars = null;
        }
    }

    /**
     * Paper openBook(Book): 제목(32자까지 — 넘으면 IllegalArgumentException)·저자는 그 사람 언어로 번역한 평문, 쪽은 번역한 글로 서명된 책을 만들어
     * 주 손 칸에 잠깐 보이고 연다. 인벤토리는 바뀌지 않는다.
     */
    @Override
    public void openBook(net.kyori.adventure.inventory.Book book) {
        String title = plain(book.title());
        if (title.length() > 32) {
            throw new IllegalArgumentException("Field 'title' has a maximum length of 32 but was passed '" + title + "', which was " + title.length() + " characters long.");
        }
        String author = plain(book.author());
        java.util.List<org.domi.furnace.api.text.Text> pages = new java.util.ArrayList<>(book.pages().size());
        for (net.kyori.adventure.text.Component page : book.pages()) pages.add(local(AdventureBridge.text(page)));
        handle.openBook(title, author, pages);
    }

    /** Paper openBook(ItemStack): 서명된 책만(아니면 Paper 메시지로 IllegalArgumentException). 주 손 칸에 잠깐 보이고 연 뒤 되돌린다. */
    @Override
    public void openBook(org.bukkit.inventory.ItemStack book) {
        if (book == null) throw new IllegalArgumentException("ItemStack cannot be null");
        if (book.getType() != org.bukkit.Material.WRITTEN_BOOK) {
            throw new IllegalArgumentException("ItemStack Material (" + book.getType() + ") must be Material.WRITTEN_BOOK");
        }
        handle.openBook(org.domi.furnace.compat.paper.CompatItems.toFurnace(book));
    }

    // ---- 리소스 팩(Paper CraftPlayer 와 같은 검사 메시지·패킷 순서). 접속이 없으면 아무 일도 없다

    @Override
    public void setResourcePack(String url) { setResourcePack(url, (byte[]) null); }

    @Override
    public void setResourcePack(String url, byte[] hash) { setResourcePack(url, hash, false); }

    @Override
    public void setResourcePack(String url, byte[] hash, String prompt) { setResourcePack(url, hash, prompt, false); }

    @Override
    public void setResourcePack(String url, byte[] hash, boolean force) { setResourcePack(url, hash, (String) null, force); }

    @Override
    public void setResourcePack(String url, byte[] hash, String prompt, boolean force) {
        if (url == null) throw new IllegalArgumentException("Resource pack URL cannot be null");
        setResourcePack(java.util.UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)), url, hash, prompt, force);
    }

    /** 다른 팩을 모두 뺀 뒤 보낸다. 안내 문구는 § 글(주소 링크 살림). */
    @Override
    public void setResourcePack(java.util.UUID id, String url, byte[] hash, String prompt, boolean force) {
        if (id == null) throw new IllegalArgumentException("Resource pack ID cannot be null");
        if (url == null) throw new IllegalArgumentException("Resource pack URL cannot be null");
        pushPack(packPush(id, url, packHash(hash), force, legacyPrompt(prompt)), true);
    }

    /** 다른 팩을 빼지 않고 더한다. */
    @Override
    public void addResourcePack(java.util.UUID id, String url, byte[] hash, String prompt, boolean force) {
        if (url == null) throw new IllegalArgumentException("Resource pack URL cannot be null");
        pushPack(packPush(id, url, packHash(hash), force, legacyPrompt(prompt)), false);
    }

    @Override
    public void setResourcePack(java.util.UUID uuid, String url, byte[] hash, net.kyori.adventure.text.Component prompt, boolean force) {
        if (uuid == null) throw new IllegalArgumentException("Resource pack UUID cannot be null");
        if (url == null) throw new IllegalArgumentException("Resource pack URL cannot be null");
        String h = packHash(hash);
        if (!handle.isOnline()) return;
        handle.sendPacket(packPop(null));
        handle.sendPacket(packPush(uuid, url, h, force, prompt == null ? null : local(AdventureBridge.text(prompt))));
    }

    /**
     * Adventure 요청: replace 면 먼저 모두 빼고, 팩마다 push(안내 문구는 마지막 팩에만)를 번들 하나로 보낸다. 콜백이 있으면 팩마다 응답을 받을 때마다
     * (끝 상태까지) 전역 스레드에서 부른다.
     */
    @Override
    public void sendResourcePacks(net.kyori.adventure.resource.ResourcePackRequest request) {
        if (!handle.isOnline()) return;
        java.util.List<org.domi.furnace.api.packet.ClientboundPacket> packs = new java.util.ArrayList<>(request.packs().size());
        if (request.replace()) clearResourcePacks();
        org.domi.furnace.api.text.Text prompt = request.prompt() == null ? null : local(AdventureBridge.text(request.prompt()));
        var callback = request.callback();
        for (var it = request.packs().iterator(); it.hasNext(); ) {
            net.kyori.adventure.resource.ResourcePackInfo pack = it.next();
            packs.add(packPush(pack.id(), pack.uri().toASCIIString(), pack.hash(), request.required(), it.hasNext() ? null : prompt));
            if (callback != net.kyori.adventure.resource.ResourcePackCallback.noOp()) {
                java.util.UUID id = pack.id();
                handle.connection().onResourcePackStatus(id, status -> Compat.furnace().scheduler().global().execute(() ->
                        callback.packEventReceived(id, net.kyori.adventure.resource.ResourcePackStatus.valueOf(status.name()), this)));
            }
        }
        handle.sendPacketBundle(packs.toArray(org.domi.furnace.api.packet.ClientboundPacket[]::new));
    }

    @Override
    public void removeResourcePacks(java.util.UUID id, java.util.UUID... others) {
        if (!handle.isOnline()) return;
        org.domi.furnace.api.packet.ClientboundPacket[] pops = new org.domi.furnace.api.packet.ClientboundPacket[others.length + 1];
        pops[0] = packPop(id);
        for (int i = 0; i < others.length; i++) pops[i + 1] = packPop(others[i]);
        handle.sendPacketBundle(pops);
    }

    @Override
    public void clearResourcePacks() {
        if (handle.isOnline()) handle.sendPacket(packPop(null));
    }

    /** 마지막으로 받은 응답 상태(어느 팩이든, 없으면 null). */
    @Override
    public org.bukkit.event.player.PlayerResourcePackStatusEvent.Status getResourcePackStatus() {
        var s = handle.isOnline() ? handle.connection().lastResourcePackStatus() : null;
        return s == null ? null : org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.valueOf(s.name());
    }

    @Override
    public void removeResourcePack(java.util.UUID id) {
        if (id == null) throw new IllegalArgumentException("Resource pack id cannot be null");
        if (handle.isOnline()) handle.sendPacket(packPop(id));
    }

    @Override
    public void removeResourcePacks() {
        if (handle.isOnline()) handle.sendPacket(packPop(null));
    }

    /** Paper handlePushResourcePack. */
    private void pushPack(org.domi.furnace.api.packet.clientbound.ClientboundResourcePackPushPacket push, boolean replace) {
        if (!handle.isOnline()) return;
        if (replace) removeResourcePacks();
        handle.sendPacket(push);
    }

    /** 20바이트 해시 → 소문자 16진수(없으면 빈 글). */
    private static String packHash(byte[] hash) {
        if (hash == null) return "";
        if (hash.length != 20) throw new IllegalArgumentException("Resource pack hash should be 20 bytes long but was " + hash.length);
        return java.util.HexFormat.of().formatHex(hash);
    }

    private static org.domi.furnace.api.text.Text legacyPrompt(String prompt) {
        return org.bukkit.craftbukkit.util.CraftChatMessage.fromStringOrOptional(prompt, true).map(net.minecraft.network.chat.Component::furnace).orElse(null);
    }

    private static org.domi.furnace.api.packet.clientbound.ClientboundResourcePackPushPacket packPush(java.util.UUID id, String url, String hash, boolean required, org.domi.furnace.api.text.Text prompt) {
        return new org.domi.furnace.api.packet.clientbound.ClientboundResourcePackPushPacket(id, url, hash, required, java.util.Optional.ofNullable(prompt));
    }

    private static org.domi.furnace.api.packet.clientbound.ClientboundResourcePackPopPacket packPop(java.util.UUID id) {
        return new org.domi.furnace.api.packet.clientbound.ClientboundResourcePackPopPacket(java.util.Optional.ofNullable(id));
    }

    /** Paper: 표시 이름·이름·UUID·권한 검사·언어 포인터. */
    @Override
    public net.kyori.adventure.pointer.Pointers pointers() {
        if (adventure$pointers == null) {
            adventure$pointers = net.kyori.adventure.pointer.Pointers.builder()
                    .withDynamic(net.kyori.adventure.identity.Identity.DISPLAY_NAME, this::displayName)
                    .withDynamic(net.kyori.adventure.identity.Identity.NAME, this::getName)
                    .withDynamic(net.kyori.adventure.identity.Identity.UUID, this::getUniqueId)
                    .withStatic(net.kyori.adventure.permission.PermissionChecker.POINTER, this::permissionValue)
                    .withDynamic(net.kyori.adventure.identity.Identity.LOCALE, this::locale)
                    .build();
        }
        return adventure$pointers;
    }

    /** Paper PaperAdventure.asPlain: 그 사람 언어로 번역한 뒤 Adventure 평문. */
    private String plain(net.kyori.adventure.text.Component c) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(AdventureBridge.component(local(AdventureBridge.text(c))));
    }

    /** 서버 번역(GlobalTranslator 자리)을 그 사람 언어로 입힌 글 — Paper 의 Adventure 패킷 글이 보낼 때 그렇게 한다. */
    private org.domi.furnace.api.text.Text local(org.domi.furnace.api.text.Text t) {
        return org.domi.furnace.api.text.translation.GlobalRenderer.render(t, handle.locale());
    }

    /**
     * 채팅 창 시스템 메시지(ClientboundSystemChatPacket, overlay=false). Paper 처럼 패킷을 바로 보낸다 — 대화 중이거나 클라이언트가 채팅을 꺼 두어도
     * 막지 않는다(§ 글 sendMessage 는 막는다).
     */
    @Override
    @SuppressWarnings("deprecation")
    public void sendMessage(net.kyori.adventure.identity.Identity source, net.kyori.adventure.text.Component message,
                            net.kyori.adventure.audience.MessageType type) {
        if (!handle.isOnline()) return;
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSystemChatPacket(local(AdventureBridge.text(message)), false));
    }

    /**
     * Paper: 서명 없는 채팅(disguised_chat)을 채팅 타입 장식으로 — 클라이언트가 채팅을 모두 보는 설정일 때만. 레지스트리에 없는 채팅 타입이면
     * IllegalStateException(Paper getHolderOrThrow).
     */
    @Override
    public void sendMessage(net.kyori.adventure.text.Component message, net.kyori.adventure.chat.ChatType.Bound boundChatType) {
        if (!handle.isOnline()) return;
        org.domi.furnace.api.text.Text text = local(AdventureBridge.text(message));
        org.domi.furnace.compat.CompatInternals.get().chat().sendDisguised(handle, text, boundChatType.type().key().asString(),
                local(AdventureBridge.textOrEmpty(boundChatType.name())), boundChatType.target() == null ? null : local(AdventureBridge.text(boundChatType.target())));
    }

    /**
     * Paper: 채팅 이벤트의 서명 메시지(signedMessage())면 서명 메시지 그대로, 다른 시스템 메시지면 서명 안 된 내용(없으면 원문)을 위장 채팅으로,
     * 그 밖(남의 서명 메시지)은 Adventure 기본(아무 일도 없음).
     */
    @Override
    public void sendMessage(net.kyori.adventure.chat.SignedMessage signedMessage, net.kyori.adventure.chat.ChatType.Bound boundChatType) {
        if (!handle.isOnline()) return;
        if (signedMessage instanceof org.domi.furnace.compat.paper.PaperChat.View view) {
            org.domi.furnace.compat.CompatInternals.get().chat().sendSigned(handle, view.handle(), boundChatType.type().key().asString(),
                    local(AdventureBridge.textOrEmpty(boundChatType.name())), boundChatType.target() == null ? null : local(AdventureBridge.text(boundChatType.target())));
            return;
        }
        net.kyori.adventure.text.Component message = signedMessage.unsignedContent() == null
                ? net.kyori.adventure.text.Component.text(signedMessage.message()) : signedMessage.unsignedContent();
        if (signedMessage.isSystem()) sendMessage(message, boundChatType);
        else super.sendMessage(signedMessage, boundChatType);
    }

    /** Paper: 그 서명의 채팅을 이 사람 채팅 창에서 지운다(delete_chat). 서명은 256바이트(바닐라 MessageSignature 검사). */
    @Override
    public void deleteMessage(net.kyori.adventure.chat.SignedMessage.Signature signature) {
        if (!handle.isOnline()) return;
        byte[] bytes = signature.bytes();
        if (bytes.length != 256) throw new IllegalStateException("Invalid message signature size");
        handle.deleteChatMessage(bytes);
    }

    /** Paper sendActionBar(String): 옛 색 부호 글. 비었거나 null 이면 보내지 않는다. */
    @Override
    public void sendActionBar(String message) {
        if (!handle.isOnline() || message == null || message.isEmpty()) return;
        handle.sendActionBar(Compat.text(message));
    }

    @Override
    public void sendActionBar(char alternateChar, String message) {
        if (message == null || message.isEmpty()) return;
        sendActionBar(org.bukkit.ChatColor.translateAlternateColorCodes(alternateChar, message));
    }

    @Override
    public void sendActionBar(net.kyori.adventure.text.Component message) {
        if (!handle.isOnline()) return;
        handle.sendActionBar(AdventureBridge.textOrEmpty(message));
    }

    /** Paper adventure$playerListHeader·Footer: 마지막으로 보낸 탭 목록 머리말·꼬리말(한쪽만 바꾸면 다른 쪽은 그대로 다시 보낸다). */
    private volatile net.kyori.adventure.text.Component playerListHeader;
    private volatile net.kyori.adventure.text.Component playerListFooter;

    @Override
    public net.kyori.adventure.text.Component playerListHeader() { return playerListHeader; }

    @Override
    public net.kyori.adventure.text.Component playerListFooter() { return playerListFooter; }

    @Override
    public String getPlayerListHeader() {
        var h = playerListHeader;
        return h == null ? null : net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(h);
    }

    @Override
    public String getPlayerListFooter() {
        var f = playerListFooter;
        return f == null ? null : net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(f);
    }

    @Override
    public void setPlayerListHeader(String header) {
        playerListHeader = legacyOrNull(header);
        sendPlayerListHeaderAndFooter();
    }

    @Override
    public void setPlayerListFooter(String footer) {
        playerListFooter = legacyOrNull(footer);
        sendPlayerListHeaderAndFooter();
    }

    @Override
    public void setPlayerListHeaderFooter(String header, String footer) {
        playerListHeader = legacyOrNull(header);
        playerListFooter = legacyOrNull(footer);
        sendPlayerListHeaderAndFooter();
    }

    /** Paper: BungeeCord JSON 을 Adventure Gson 으로 읽어 담는다(null 은 지움). */
    @Override
    public void setPlayerListHeaderFooter(net.md_5.bungee.api.chat.BaseComponent[] header, net.md_5.bungee.api.chat.BaseComponent[] footer) {
        playerListHeader = header == null ? null : net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(net.md_5.bungee.chat.ComponentSerializer.toString(header));
        playerListFooter = footer == null ? null : net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(net.md_5.bungee.chat.ComponentSerializer.toString(footer));
        sendPlayerListHeaderAndFooter();
    }

    @Override
    public void setPlayerListHeaderFooter(net.md_5.bungee.api.chat.BaseComponent header, net.md_5.bungee.api.chat.BaseComponent footer) {
        setPlayerListHeaderFooter(header == null ? null : new net.md_5.bungee.api.chat.BaseComponent[] {header},
                footer == null ? null : new net.md_5.bungee.api.chat.BaseComponent[] {footer});
    }

    private static net.kyori.adventure.text.Component legacyOrNull(String s) {
        return s == null ? null : net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(s);
    }

    @Override
    public void sendPlayerListHeader(net.kyori.adventure.text.Component header) {
        playerListHeader = header;
        sendPlayerListHeaderAndFooter();
    }

    @Override
    public void sendPlayerListFooter(net.kyori.adventure.text.Component footer) {
        playerListFooter = footer;
        sendPlayerListHeaderAndFooter();
    }

    @Override
    public void sendPlayerListHeaderAndFooter(net.kyori.adventure.text.Component header, net.kyori.adventure.text.Component footer) {
        playerListHeader = header;
        playerListFooter = footer;
        sendPlayerListHeaderAndFooter();
    }

    private void sendPlayerListHeaderAndFooter() {
        if (!handle.isOnline()) return;
        handle.sendPlayerListHeaderAndFooter(AdventureBridge.textOrEmpty(playerListHeader), AdventureBridge.textOrEmpty(playerListFooter));
    }

    /** 시간(있으면) → 부제 → 제목 순(Paper 와 같다 — Furnace showTitle 이 그 순서로 보낸다). */
    @Override
    public void showTitle(net.kyori.adventure.title.Title title) {
        net.kyori.adventure.title.Title.Times times = title.times();
        handle.showTitle(org.domi.furnace.api.audience.Title.title(AdventureBridge.text(title.title()), AdventureBridge.text(title.subtitle()),
                times == null ? null : new org.domi.furnace.api.audience.Title.Times(
                        AdventureBridge.ticks(times.fadeIn()), AdventureBridge.ticks(times.stay()), AdventureBridge.ticks(times.fadeOut()))));
    }

    @Override
    public <T> void sendTitlePart(net.kyori.adventure.title.TitlePart<T> part, T value) {
        java.util.Objects.requireNonNull(value, "value");
        java.util.Objects.requireNonNull(part, "part");
        if (part == net.kyori.adventure.title.TitlePart.TITLE) {
            handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetTitleTextPacket(
                    local(AdventureBridge.text((net.kyori.adventure.text.Component) value))));
        } else if (part == net.kyori.adventure.title.TitlePart.SUBTITLE) {
            handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetSubtitleTextPacket(
                    local(AdventureBridge.text((net.kyori.adventure.text.Component) value))));
        } else if (part == net.kyori.adventure.title.TitlePart.TIMES) {
            net.kyori.adventure.title.Title.Times times = (net.kyori.adventure.title.Title.Times) value;
            handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetTitlesAnimationPacket(
                    AdventureBridge.ticks(times.fadeIn()), AdventureBridge.ticks(times.stay()), AdventureBridge.ticks(times.fadeOut())));
        } else {
            throw new IllegalArgumentException("Unknown TitlePart");
        }
    }

    @Override
    public void clearTitle() { handle.clearTitle(); }

    /** 그 사람 자리에서. 씨앗이 없으면 서버 난수(Paper: 플레이어 난수). */
    @Override
    public void playSound(net.kyori.adventure.sound.Sound sound) {
        if (!handle.isOnline()) return;
        var at = handle.location();
        playSound(sound, at.x(), at.y(), at.z());
    }

    /** 레지스트리에 있는 소리는 번호로(Paper asSoundPacket 과 같다 — 씨앗 있는 길이 그렇게 보낸다). */
    @Override
    public void playSound(net.kyori.adventure.sound.Sound sound, double x, double y, double z) {
        if (!handle.isOnline()) return;
        handle.playSound(AdventureBridge.sound(sound), x, y, z, seed(sound));
    }

    private static long seed(net.kyori.adventure.sound.Sound sound) {
        java.util.OptionalLong seed = sound.seed();
        return seed.isPresent() ? seed.getAsLong() : java.util.concurrent.ThreadLocalRandom.current().nextLong();
    }

    /** self() 면 자기 자신, Bukkit 엔티티면 그 엔티티를 따라 움직이는 소리. 그 밖은 IllegalArgumentException(Paper 와 같은 문구). */
    @Override
    public void playSound(net.kyori.adventure.sound.Sound sound, net.kyori.adventure.sound.Sound.Emitter emitter) {
        org.domi.furnace.api.entity.Entity source;
        if (emitter == net.kyori.adventure.sound.Sound.Emitter.self()) source = handle;
        else if (emitter instanceof CraftEntity ce) source = ce.furnaceHandle();
        else throw new IllegalArgumentException("Sound emitter must be an Entity or self(), but was: " + emitter);
        if (!handle.isOnline()) return;
        handle.playSound(AdventureBridge.sound(sound), source, seed(sound));
    }

    @Override
    public void stopSound(net.kyori.adventure.sound.SoundStop stop) {
        if (!handle.isOnline()) return;
        net.kyori.adventure.key.Key key = stop.sound();
        handle.stopSound(AdventureBridge.source(stop.source()), key == null ? null : key.asString());
    }

    @Override
    public net.kyori.adventure.text.Component name() { return net.kyori.adventure.text.Component.text(getName()); }

    // ---- Spigot(BungeeCord 채팅 컴포넌트)

    private volatile Player.Spigot spigot;

    /** 처음 부를 때 만든다 — 컴포넌트 클래스(net.md_5)는 그 라이브러리를 쓰는 플러그인이 있을 때만 있다. */
    @Override
    public Player.Spigot spigot() {
        Player.Spigot s = spigot;
        if (s == null) spigot = s = org.domi.furnace.compat.paper.BungeeChat.playerSpigot(this);
        return s;
    }

    // ---- CommandSender / Permissible

    /** 모달 대화 중이면 플러그인 메시지를 보내지 않는다(CraftPlayer.sendMessage — 대화 문구는 sendRawMessage 로 간다). */
    @Override
    public void sendMessage(String message) {
        var t = conversations;
        if (t == null || !t.isConversingModaly()) sendRawMessage(message);
    }

    // ---- Conversable (CraftBukkit ConversationTracker)

    private volatile org.domi.furnace.compat.paper.ConversationTracker conversations;

    /** 이 접속의 대화 줄 — 대화가 있는 동안 채팅을 가로챈다(가로챈 채팅은 전역 스레드에서 온다). 처음 대화를 쓸 때 만든다. */
    private org.domi.furnace.compat.paper.ConversationTracker conversations() {
        var t = conversations;
        if (t == null) {
            synchronized (this) {
                t = conversations;
                if (t == null) conversations = t = new org.domi.furnace.compat.paper.ConversationTracker(h -> player().chatInputHandler(h));
            }
        }
        return t;
    }

    @Override
    public boolean isConversing() { return conversations != null && conversations.isConversing(); }

    @Override
    public void acceptConversationInput(String input) { conversations().acceptConversationInput(input); }

    @Override
    public boolean beginConversation(org.bukkit.conversations.Conversation conversation) { return conversations().beginConversation(conversation); }

    @Override
    public void abandonConversation(org.bukkit.conversations.Conversation conversation) {
        abandonConversation(conversation, new org.bukkit.conversations.ConversationAbandonedEvent(conversation,
                new org.bukkit.conversations.ManuallyAbandonedConversationCanceller()));
    }

    @Override
    public void abandonConversation(org.bukkit.conversations.Conversation conversation, org.bukkit.conversations.ConversationAbandonedEvent details) {
        conversations().abandonConversation(conversation, details);
    }

    @Override
    public void sendRawMessage(String message) { sendRawMessage(null, message); }

    @Override
    public void sendRawMessage(java.util.UUID sender, String message) {
        if (message == null) throw new IllegalArgumentException("message cannot be null");   // CraftPlayer 와 같다
        for (var line : Compat.messageLines(message)) handle.sendMessage(line);
    }

    @Override
    public void sendMessage(String... messages) {
        for (String m : messages) sendMessage(m);
    }

    /** 상위 생성자(권한 계산 객체 생성) 도중에도 쓸 수 있는 핸들 — {@code handle} 필드는 그때 아직 비어 있다. */
    private org.domi.furnace.api.entity.Player player() { return (org.domi.furnace.api.entity.Player) super.furnaceHandle(); }

    @Override
    public org.domi.furnace.api.permission.Permissible furnacePermissible() { return player(); }

    @Override
    public boolean isOp() { return player().isOp(); }

    // ---- 패킷만 보내는 연출(Paper CraftPlayer — 접속이 끊겼으면 아무것도 안 한다)

    private void sendGeneric(org.domi.furnace.api.packet.PacketType<org.domi.furnace.api.packet.GenericPacket> type, Object... kv) {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        handle.sendPacket(org.domi.furnace.api.packet.GenericPacket.of(type, org.domi.furnace.api.packet.PacketStruct.of(m)));
    }

    /** 바닐라 EquipmentSlot 상수 이름. */
    private static String vanillaSlot(org.bukkit.inventory.EquipmentSlot slot) {
        // enum switch 는 합성 클래스 CraftPlayer$1 을 만들어 Paper 의 $1(BorderChangeListener)과 이름이 겹친다 — if 로 쓴다
        if (slot == org.bukkit.inventory.EquipmentSlot.HAND) return "MAINHAND";
        if (slot == org.bukkit.inventory.EquipmentSlot.OFF_HAND) return "OFFHAND";
        return slot.name();
    }

    @Override
    public void sendHurtAnimation(float yaw) { sendHurtAnimation(yaw, this); }

    /** Paper: target 이 맞는 흔들림을 이 플레이어에게만. */
    public void sendHurtAnimation(float yaw, org.bukkit.entity.Entity target) {
        if (!handle.isOnline()) return;
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundHurtAnimationPacket(target.getEntityId(), yaw + 90.0F));
    }

    @Override
    public void sendEntityEffect(org.bukkit.EntityEffect effect, org.bukkit.entity.Entity target) {
        if (!handle.isOnline() || !effect.isApplicableTo(target)) return;
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundEntityEventPacket(target.getEntityId(), effect.getData()));
    }

    /** Paper: 고개만 돌리는 패킷(그 방향의 먼 곳을 눈으로 보게 한다). */
    @Override
    public void setRotation(float yaw, float pitch) { handle.setRotation(yaw, pitch); }

    @Override
    public void sendBlockDamage(org.bukkit.Location loc, float progress) { sendBlockDamage(loc, progress, getEntityId()); }

    @Override
    public void sendBlockDamage(org.bukkit.Location loc, float progress, org.bukkit.entity.Entity source) {
        com.google.common.base.Preconditions.checkArgument(source != null, "source must not be null");
        sendBlockDamage(loc, progress, source.getEntityId());
    }

    @Override
    public void sendBlockDamage(org.bukkit.Location loc, float progress, int sourceId) {
        com.google.common.base.Preconditions.checkArgument(loc != null, "loc must not be null");
        com.google.common.base.Preconditions.checkArgument(progress >= 0.0 && progress <= 1.0, "progress must be between 0.0 and 1.0 (inclusive)");
        if (!handle.isOnline()) return;
        int stage = (int) (9 * progress);   // 0..9, 0 이면 금을 지운다(바닐라는 -1 을 한 바이트로 써 255)
        if (progress == 0.0F) stage = 255;
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundBlockDestructionPacket(sourceId,
                new org.domi.furnace.api.world.BlockPos(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()), stage));
    }

    @Override
    public void sendEquipmentChange(org.bukkit.entity.LivingEntity entity, org.bukkit.inventory.EquipmentSlot slot, org.bukkit.inventory.ItemStack item) {
        sendEquipmentChange(entity, java.util.Collections.singletonMap(slot, item));
    }

    @Override
    public void sendEquipmentChange(org.bukkit.entity.LivingEntity entity, java.util.Map<org.bukkit.inventory.EquipmentSlot, org.bukkit.inventory.ItemStack> items) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        com.google.common.base.Preconditions.checkArgument(items != null, "items cannot be null");
        if (!handle.isOnline()) return;
        java.util.List<org.domi.furnace.api.packet.clientbound.ClientboundSetEquipmentPacket.Entry> slots = new java.util.ArrayList<>(items.size());
        for (var e : items.entrySet()) {
            com.google.common.base.Preconditions.checkArgument(e.getKey() != null, "Cannot set null EquipmentSlot");
            org.domi.furnace.api.item.ItemStack stack = e.getValue() == null ? org.domi.furnace.api.item.ItemStack.EMPTY : org.domi.furnace.compat.paper.CompatItems.toFurnace(e.getValue());
            slots.add(new org.domi.furnace.api.packet.clientbound.ClientboundSetEquipmentPacket.Entry(org.domi.furnace.api.packet.clientbound.ClientboundSetEquipmentPacket.Slot.valueOf(vanillaSlot(e.getKey())), stack));
        }
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetEquipmentPacket(entity.getEntityId(), slots));
    }

    @Override
    public void sendPotionEffectChange(org.bukkit.entity.LivingEntity entity, org.bukkit.potion.PotionEffect effect) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        com.google.common.base.Preconditions.checkArgument(effect != null, "Effect cannot be null");
        if (!handle.isOnline()) return;
        int flags = (effect.isAmbient() ? 1 : 0) | (effect.hasParticles() ? 2 : 0) | (effect.hasIcon() ? 4 : 0) | 8;   // 8 = blend(Paper 는 늘 true)
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundUpdateMobEffectPacket(entity.getEntityId(),
                effect.getType().getKey().toString(), effect.getAmplifier(), effect.getDuration(), (byte) flags));
    }

    @Override
    public void sendPotionEffectChangeRemove(org.bukkit.entity.LivingEntity entity, org.bukkit.potion.PotionEffectType type) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        com.google.common.base.Preconditions.checkArgument(type != null, "Type cannot be null");
        if (!handle.isOnline()) return;
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundRemoveMobEffectPacket(entity.getEntityId(), type.getKey().toString()));
    }

    /** Paper: 권한 수준을 클라이언트에 알린다(엔티티 이벤트 24+수준, 자기 자신). */
    @Override
    public void sendOpLevel(byte level) {
        com.google.common.base.Preconditions.checkArgument(level >= 0 && level <= 4, "Level must be within [0, 4]");
        if (!handle.isOnline()) return;
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundEntityEventPacket(getEntityId(), (byte) (24 + level)));
    }

    @Override
    public void playNote(org.bukkit.Location loc, byte instrument, byte note) {
        playNote(loc, org.bukkit.Instrument.getByType(instrument), new org.bukkit.Note(note));
    }

    @Override
    public void playNote(org.bukkit.Location loc, org.bukkit.Instrument instrument, org.bukkit.Note note) {
        com.google.common.base.Preconditions.checkArgument(loc != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(instrument != null, "Instrument cannot be null");
        com.google.common.base.Preconditions.checkArgument(note != null, "Note cannot be null");
        if (!handle.isOnline()) return;
        org.bukkit.Sound sound = instrument.getSound();
        if (sound == null) return;
        float pitch = instrument.ordinal() < 16 ? note.getPitch() : 1.0F;   // 바닐라 NoteBlockInstrument.isTunable
        handle.playSound(org.domi.furnace.compat.paper.CompatEffects.sound(org.domi.furnace.compat.paper.CompatEffects.key(sound),
                org.bukkit.SoundCategory.RECORDS, 3.0F, pitch), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(), java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    @Override
    public void sendBlockChange(org.bukkit.Location loc, org.bukkit.Material material, byte data) {
        sendBlockChange(loc, org.domi.furnace.compat.paper.CompatBlockData.create(material));
    }

    @Override
    public void sendActionBar(net.md_5.bungee.api.chat.BaseComponent... message) {
        if (!handle.isOnline()) return;
        handle.sendActionBar(org.domi.furnace.compat.paper.BungeeChat.toText(message));
    }

    // ---- 사용자 정의 채팅 자동완성(Paper: 서버는 목록을 들고 있지 않고 패킷만 보낸다)

    private void sendCompletions(org.domi.furnace.api.packet.clientbound.ClientboundCustomChatCompletionsPacket.Action action, java.util.Collection<String> completions) {
        com.google.common.base.Preconditions.checkArgument(completions != null, "completions cannot be null");
        if (!handle.isOnline()) return;
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundCustomChatCompletionsPacket(action, new java.util.ArrayList<>(completions)));
    }

    @Override
    public void addCustomChatCompletions(java.util.Collection<String> completions) { sendCompletions(org.domi.furnace.api.packet.clientbound.ClientboundCustomChatCompletionsPacket.Action.ADD, completions); }

    @Override
    public void removeCustomChatCompletions(java.util.Collection<String> completions) { sendCompletions(org.domi.furnace.api.packet.clientbound.ClientboundCustomChatCompletionsPacket.Action.REMOVE, completions); }

    @Override
    public void setCustomChatCompletions(java.util.Collection<String> completions) { sendCompletions(org.domi.furnace.api.packet.clientbound.ClientboundCustomChatCompletionsPacket.Action.SET, completions); }

    @Override
    public void addAdditionalChatCompletions(java.util.Collection<String> completions) { sendCompletions(org.domi.furnace.api.packet.clientbound.ClientboundCustomChatCompletionsPacket.Action.ADD, completions); }

    @Override
    public void removeAdditionalChatCompletions(java.util.Collection<String> completions) { sendCompletions(org.domi.furnace.api.packet.clientbound.ClientboundCustomChatCompletionsPacket.Action.REMOVE, completions); }

    @Override
    public boolean isTransferred() { return handle.connection().isTransferred(); }

    @Override
    public boolean breakBlock(org.bukkit.block.Block block) {
        com.google.common.base.Preconditions.checkArgument(block != null, "Block cannot be null");
        com.google.common.base.Preconditions.checkArgument(block.getWorld().equals(getWorld()), "Cannot break blocks across worlds");
        return org.domi.furnace.compat.nms.NmsBreaking.destroyBlock(getHandle(), new net.minecraft.core.BlockPos(block.getX(), block.getY(), block.getZ()));
    }

    @Override
    public org.bukkit.entity.Entity getSpectatorTarget() {
        var t = handle.spectatorTarget();
        return t == null ? null : org.domi.furnace.compat.paper.Compat.entity(t);
    }

    @Override
    public void setSpectatorTarget(org.bukkit.entity.Entity entity) {
        com.google.common.base.Preconditions.checkArgument(getGameMode() == org.bukkit.GameMode.SPECTATOR, "Player must be in spectator mode");
        handle.setSpectatorTarget(entity == null ? null : ((CraftEntity) entity).furnaceHandle());
    }

    @Override
    public int applyMending(int amount) { return await(handle.applyMending(amount), "applyMending"); }

    /** Paper saveData: 플레이어 파일(통계·발전 과제 빼고)을 쓰고 돌아온다 — 돌아온 뒤 파일을 읽어도 지금 상태다. */
    @Override
    public void saveData() {
        if (furnaceOutsideWorld()) org.domi.furnace.compat.nms.NmsPlayerFiles.save(getHandle());
        else await(handle.saveData(), "saveData");
    }

    /** Paper loadData: 플레이어 파일을 다시 읽어 입히고 돌아온다(파일이 없으면 그대로). */
    @Override
    public void loadData() {
        if (furnaceOutsideWorld()) org.domi.furnace.compat.nms.NmsPlayerFiles.load(getHandle());
        else await(handle.loadData(), "loadData");
    }

    /** 소유 스레드·IO 로 넘긴 일을 Paper 처럼 끝날 때까지(10초) 기다린다. */
    private static <T> T await(java.util.concurrent.CompletableFuture<T> f, String what) {
        try {
            return f.isDone() ? f.join() : f.get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.CompletionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException(what + " did not finish in time", e);
        }
    }

    @Override
    public void giveExp(int amount, boolean applyMending) {
        if (applyMending) amount = applyMending(amount);
        handle.giveExperience(amount);
    }

    @Override public java.util.Set<Long> getSentChunkKeys() { return handle.sentChunkKeys(); }

    @Override
    public java.util.Set<org.bukkit.Chunk> getSentChunks() {
        org.bukkit.World world = getWorld();
        java.util.Set<org.bukkit.Chunk> out = new java.util.HashSet<>();
        for (long key : handle.sentChunkKeys()) out.add(world.getChunkAt((int) key, (int) (key >> 32)));
        return out;
    }

    @Override public boolean isChunkSent(long chunkKey) { return handle.hasSentChunk((int) chunkKey, (int) (chunkKey >> 32)); }

    @Override public int getExpCooldown() { return handle.expCooldown(); }

    @Override public void setExpCooldown(int ticks) { handle.setExpCooldown(ticks); }

    @Override
    public java.util.concurrent.CompletableFuture<byte[]> retrieveCookie(org.bukkit.NamespacedKey key) {
        com.google.common.base.Preconditions.checkArgument(key != null, "Cookie key cannot be null");
        return handle.connection().requestCookie(key.toString());
    }

    @Override
    public void storeCookie(org.bukkit.NamespacedKey key, byte[] value) {
        com.google.common.base.Preconditions.checkArgument(key != null, "Cookie key cannot be null");
        com.google.common.base.Preconditions.checkArgument(value != null, "Cookie value cannot be null");
        com.google.common.base.Preconditions.checkArgument(value.length <= 5120, "Cookie value too large, must be smaller than 5120 bytes");
        handle.connection().storeCookie(key.toString(), value);
    }

    /** Paper: 구성·플레이 단계에서만(그 밖이면 IllegalStateException). 접속이 끊겼으면 아무것도 안 한다. */
    @Override
    public void transfer(String host, int port) {
        com.google.common.base.Preconditions.checkArgument(host != null, "Host cannot be null");
        handle.connection().transfer(host, port);
    }

    // ---- 밴·화이트리스트(Paper CraftPlayer — 프로필·IP 밴 목록에 올리고 kickPlayer 면 내보낸다)

    private org.bukkit.ban.ProfileBanList profileBans() { return org.bukkit.craftbukkit.CraftServer.INSTANCE.getBanList(org.bukkit.BanList.Type.PROFILE); }

    @Override
    public boolean isBanned() { return profileBans().isBanned(getPlayerProfile()); }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.util.Date expires, String source) {
        return (E) profileBans().addBan(getPlayerProfile(), reason, expires, source);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Instant expires, String source) {
        return (E) profileBans().addBan(getPlayerProfile(), reason, expires, source);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Duration duration, String source) {
        return (E) profileBans().addBan(getPlayerProfile(), reason, duration, source);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.util.Date expires, String source, boolean kickPlayer) {
        E entry = (E) profileBans().addBan(getPlayerProfile(), reason, expires, source);
        if (kickPlayer) kickPlayer(reason);
        return entry;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Instant expires, String source, boolean kickPlayer) {
        return ban(reason, expires == null ? null : java.util.Date.from(expires), source, kickPlayer);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Duration duration, String source, boolean kickPlayer) {
        return ban(reason, duration == null ? null : java.util.Date.from(java.time.Instant.now().plus(duration)), source, kickPlayer);
    }

    @Override
    public org.bukkit.BanEntry<java.net.InetAddress> banIp(String reason, java.util.Date expires, String source, boolean kickPlayer) {
        com.google.common.base.Preconditions.checkArgument(getAddress() != null, "The Address of this Player is null");
        org.bukkit.ban.IpBanList ips = org.bukkit.craftbukkit.CraftServer.INSTANCE.getBanList(org.bukkit.BanList.Type.IP);
        org.bukkit.BanEntry<java.net.InetAddress> entry = ips.addBan(getAddress().getAddress(), reason, expires, source);
        if (kickPlayer) kickPlayer(reason);
        return entry;
    }

    @Override
    public org.bukkit.BanEntry<java.net.InetAddress> banIp(String reason, java.time.Instant expires, String source, boolean kickPlayer) {
        return banIp(reason, expires == null ? null : java.util.Date.from(expires), source, kickPlayer);
    }

    @Override
    public org.bukkit.BanEntry<java.net.InetAddress> banIp(String reason, java.time.Duration duration, String source, boolean kickPlayer) {
        return banIp(reason, duration == null ? null : java.util.Date.from(java.time.Instant.now().plus(duration)), source, kickPlayer);
    }

    @Override
    public boolean isWhitelisted() { return Compat.furnace().offlinePlayer(handle.uniqueId()).isWhitelisted(); }

    @Override
    public void setWhitelisted(boolean value) { Compat.furnace().offlinePlayer(handle.uniqueId()).setWhitelisted(value); }

    /** CraftBukkit 처럼 값이 같으면 아무것도 안 하고, 바꾼 뒤 권한을 다시 계산한다. */
    @Override
    public void setOp(boolean value) {
        if (value == isOp()) return;
        Compat.furnace().offlinePlayer(handle.uniqueId()).setOpLevel(value ? 4 : 0);
        perm.recalculatePermissions();
    }

    /**
     * CraftBukkit 처럼: OfflinePlayer 와는 UUID 로, 다른 CraftPlayer 와는 같은 접속(엔티티)이어야 같다 — 재접속한 새 객체는 옛 객체와 다르다
     * (권한 구독 WeakHashMap 이 옛 객체를 키로 붙들어 새 객체가 빠지는 일을 막는다). 해시는 CraftOfflinePlayer 와 같은 식.
     */
    @Override
    public boolean equals(Object o) {
        if (!(o instanceof org.bukkit.OfflinePlayer other) || other.getUniqueId() == null) return false;
        if (!getUniqueId().equals(other.getUniqueId())) return false;
        return !(o instanceof CraftPlayer cp) || cp.player() == player();
    }

    @Override
    public int hashCode() { return 97 * 5 + getUniqueId().hashCode(); }

    /** 설정에 쓸 값: {@code name} 하나(Paper 와 같다 — 되읽을 때는 이름으로 OfflinePlayer 를 찾는다). */
    @Override
    public java.util.Map<String, Object> serialize() {
        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("name", getName());
        return result;
    }

    /** 호환 모듈 전용 — 접속이 끝났다: NMS 연결의 가상 채널을 닫는다(이미 만든 shim 이 있을 때만). */
    public void disconnected() {
        // 바닐라 생성자로 만든 월드에 없는 플레이어는 연결이 없다(connection null)
        if (peekHandle() instanceof net.minecraft.server.level.ServerPlayer sp && sp.connection != null && !sp.connection.compatSwitchingToConfig()) {
            sp.connection.compatDisconnected();   // 설정 단계로 되돌리는 중이면 접속이 남는다
        }
        var t = conversations;
        if (t != null) t.abandonAllConversations();   // CraftBukkit PlayerList.remove: 퇴장하면 대화를 모두 끝낸다
    }

    /** 호환 모듈 전용 — 이 접속의 객체를 더 쓰지 않는다(재접속으로 바뀜): Bukkit 권한 계산·구독·Furnace 거울을 걷는다(CraftBukkit disconnect 의 perm.clearPermissions). */
    public void retire() {
        disconnected();
        clearPermissionState();
    }

    /** 호환 모듈 전용 — Bukkit 권한 계산·구독·Furnace 거울만 걷는다(멱등). 퇴장 때도 부른다(CraftBukkit disconnect). */
    public void clearPermissionState() {
        try {
            perm.clearPermissions();
        } catch (RuntimeException ignored) {
            // 권한 플러그인이 바꿔 끼운 객체가 던져도 새 접속을 막지 않는다
        }
    }

    @Override
    public String toString() { return "CraftPlayer{name=" + handle.name() + "}"; }

    /** 쿠키·전송 접속 계약(Paper 의 {@code ServerCommonPacketListenerImpl} 이 구현하는 안쪽 인터페이스). */
    public interface TransferCookieConnection {
        boolean isTransferred();

        net.minecraft.network.ConnectionProtocol getProtocol();

        void sendPacket(net.minecraft.network.protocol.Packet<?> packet);

        void kickPlayer(net.minecraft.network.chat.Component reason, org.bukkit.event.player.PlayerKickEvent.Cause cause);
    }

    // ---- 통계(Paper CraftStatistic 과 같은 검사·문구, 서버 통계 다리)

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, 1); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, 1); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, amount); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, amount); }

    @Override
    public void setStatistic(org.bukkit.Statistic statistic, int newValue) { org.domi.furnace.compat.paper.BukkitStatistics.set(getUniqueId(), statistic, newValue); }

    @Override
    public int getStatistic(org.bukkit.Statistic statistic) { return org.domi.furnace.compat.paper.BukkitStatistics.get(getUniqueId(), statistic); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, material, 1); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, material, 1); }

    @Override
    public int getStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material) { return org.domi.furnace.compat.paper.BukkitStatistics.get(getUniqueId(), statistic, material); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, material, amount); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, material, amount); }

    @Override
    public void setStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int newValue) { org.domi.furnace.compat.paper.BukkitStatistics.set(getUniqueId(), statistic, material, newValue); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, entityType, 1); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, entityType, 1); }

    @Override
    public int getStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType) { return org.domi.furnace.compat.paper.BukkitStatistics.get(getUniqueId(), statistic, entityType); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, entityType, amount); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, entityType, amount); }

    @Override
    public void setStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int newValue) { org.domi.furnace.compat.paper.BukkitStatistics.set(getUniqueId(), statistic, entityType, newValue); }

    // ---- 불·명령 태그(플레이어는 상태 손잡이가 없어 Furnace Player 로)

    @Override
    public boolean isInvulnerable() { return handle.isInvulnerable(); }

    @Override
    public void setInvulnerable(boolean flag) { handle.setInvulnerable(flag); }

    @Override
    public boolean isGlowing() { return handle.isGlowing(); }

    @Override
    public void setGlowing(boolean flag) { handle.setGlowingTag(flag); }

    @Override
    public boolean isSilent() { return handle.isSilent(); }

    @Override
    public void setSilent(boolean flag) { handle.setSilent(flag); }

    @Override
    public boolean hasGravity() { return !handle.isNoGravity(); }

    @Override
    public void setGravity(boolean gravity) { handle.setNoGravity(!gravity); }

    @Override
    public boolean isCustomNameVisible() { return handle.isCustomNameVisible(); }

    @Override
    public void setCustomNameVisible(boolean flag) { handle.setCustomNameVisible(flag); }

    @Override
    public int getFireTicks() { return handle.fireTicks(); }

    @Override
    public void setFireTicks(int ticks) { handle.setFireTicks(ticks); }

    @Override
    public boolean addScoreboardTag(String tag) { return handle.addTag(tag); }

    @Override
    public boolean removeScoreboardTag(String tag) { return handle.removeTag(tag); }

    @Override
    protected java.util.Set<String> scoreboardTagsNow() { return handle.tags(); }

    @Override
    public org.bukkit.advancement.AdvancementProgress getAdvancementProgress(org.bukkit.advancement.Advancement advancement) {
        com.google.common.base.Preconditions.checkArgument(advancement != null, "advancement");
        var sp = getHandle();
        if (sp.furnaceDetached()) {
            var own = org.domi.furnace.compat.nms.NmsAdvancements.detachedProgress(sp, advancement);
            com.google.common.base.Preconditions.checkState(own != null, "advancement %s has no progress for %s", advancement.getKey(), getName());
            return own;
        }
        var craft = (org.bukkit.craftbukkit.advancement.CraftAdvancement) advancement;
        var progress = org.domi.furnace.compat.paper.Compat.furnace().advancements().progress(handle, craft.getKey().toString());
        com.google.common.base.Preconditions.checkState(progress != null, "advancement %s has no progress for %s", craft.key(), getName());
        return new org.bukkit.craftbukkit.advancement.CraftAdvancementProgress(craft, handle, progress);
    }

    @Override
    public void sendMap(org.bukkit.map.MapView map) {
        if (!handle.isOnline()) return;
        var data = ((org.bukkit.craftbukkit.map.CraftMapView) map).render(this);
        // Paper sendMap 은 표식 설명을 문자열 caption 으로 읽는다(getCaption)
        var cursors = new java.util.ArrayList<org.domi.furnace.api.internal.ChunkInternals.MapCursorInfo>();
        for (var c : data.cursors) {
            if (!c.isVisible()) continue;
            String caption = c.getCaption();
            cursors.add(new org.domi.furnace.api.internal.ChunkInternals.MapCursorInfo(org.bukkit.craftbukkit.map.CraftMapCursor.CraftType.toName(c.getType()),
                    c.getX(), c.getY(), c.getDirection(), caption == null ? null : org.domi.furnace.api.text.Text.text(caption)));
        }
        org.domi.furnace.compat.nms.NmsChunks.bridge().mapSend(handle, map.getId(), map.getScale().getValue(), map.isLocked(),
                new org.domi.furnace.api.internal.ChunkInternals.MapRender(data.buffer, cursors));
    }

    // ---- 블록·표지판 연출(Paper CraftPlayer — 이 플레이어의 클라이언트에만 보낸다)

    /** SectionPos.asLong: x 22비트 &lt;&lt; 42 | z 22비트 &lt;&lt; 20 | y 20비트. */
    private static long sectionKey(int sx, int sy, int sz) {
        return ((long) (sx & 0x3FFFFF) << 42) | ((long) (sz & 0x3FFFFF) << 20) | (sy & 0xFFFFFL);
    }

    /** 구역 안 상대 좌표 짧은 값(SectionPos.sectionRelativePos: x&lt;&lt;8 | z&lt;&lt;4 | y). */
    private static short relative(int x, int y, int z) { return (short) ((x & 15) << 8 | (z & 15) << 4 | (y & 15)); }

    /** 구역 하나의 바뀜: 셀 좌표(Short)와 새 상태(BlockData)를 같은 차례로 쌓는다(합성 클래스를 만들지 않으려고 배열 두 목록). */
    private void sendSections(java.util.Map<Long, java.util.List<java.util.List<Object>>> sections) {
        for (var e : sections.entrySet()) {
            java.util.List<Short> positions = new java.util.ArrayList<>();
            java.util.List<org.domi.furnace.api.world.BlockData> states = new java.util.ArrayList<>();
            for (Object o : e.getValue().get(0)) positions.add((Short) o);
            for (Object o : e.getValue().get(1)) states.add((org.domi.furnace.api.world.BlockData) o);
            handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSectionBlocksUpdatePacket(e.getKey(), positions, states));
        }
    }

    private static void addEdit(java.util.Map<Long, java.util.List<java.util.List<Object>>> sections, int x, int y, int z,
                                org.domi.furnace.api.world.BlockData state) {
        var edits = sections.computeIfAbsent(sectionKey(x >> 4, y >> 4, z >> 4),
                k -> java.util.List.of(new java.util.ArrayList<>(), new java.util.ArrayList<>()));
        edits.get(0).add(relative(x, y, z));
        edits.get(1).add(state);
    }

    @Override
    public void sendBlockChanges(java.util.Collection<org.bukkit.block.BlockState> blocks) {
        com.google.common.base.Preconditions.checkArgument(blocks != null, "blocks must not be null");
        if (!handle.isOnline()) return;
        java.util.Map<Long, java.util.List<java.util.List<Object>>> sections = new java.util.LinkedHashMap<>();
        java.util.List<org.bukkit.craftbukkit.block.CraftBlockEntityState> tiles = new java.util.ArrayList<>();
        for (org.bukkit.block.BlockState state : blocks) {
            addEdit(sections, state.getX(), state.getY(), state.getZ(), ((org.bukkit.craftbukkit.block.data.CraftBlockData) state.getBlockData()).furnace());
            if (state instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState tile) tiles.add(tile);
        }
        sendSections(sections);
        for (var tile : tiles) sendTileData(tile.getX(), tile.getY(), tile.getZ(), tile);
    }

    @Override
    public void sendMultiBlockChange(java.util.Map<? extends io.papermc.paper.math.Position, org.bukkit.block.data.BlockData> blockChanges) {
        com.google.common.base.Preconditions.checkArgument(blockChanges != null, "blockChanges must not be null");
        if (!handle.isOnline()) return;
        java.util.Map<Long, java.util.List<java.util.List<Object>>> sections = new java.util.LinkedHashMap<>();
        for (var e : blockChanges.entrySet()) {
            io.papermc.paper.math.Position p = e.getKey();
            addEdit(sections, p.blockX(), p.blockY(), p.blockZ(), ((org.bukkit.craftbukkit.block.data.CraftBlockData) e.getValue()).furnace());
        }
        sendSections(sections);
    }

    /** 바닐라에서 getUpdatePacket 이 null 이 아닌 블록 엔티티 종류(updateTag 를 쓰는 것들 — 나머지는 패킷이 없다). */
    private static final java.util.Set<String> TILES_WITH_UPDATE_PACKET = java.util.Set.of(
            "minecraft:sign", "minecraft:hanging_sign", "minecraft:skull", "minecraft:banner", "minecraft:beacon", "minecraft:mob_spawner",
            "minecraft:trial_spawner", "minecraft:vault", "minecraft:conduit", "minecraft:end_gateway", "minecraft:jigsaw",
            "minecraft:structure_block", "minecraft:decorated_pot", "minecraft:brushable_block", "minecraft:campfire");

    /** block_entity_data: 사본 NBT 에서 위치·영속 데이터·종류 표지를 뺀 갱신 태그(Paper getUpdatePacket). 패킷이 없는 종류면 보내지 않는다. */
    private void sendTileData(int x, int y, int z, org.bukkit.craftbukkit.block.CraftBlockEntityState tile) {
        org.domi.furnace.api.nbt.NbtCompound tag = tile.furnaceSnapshotCopy();
        String type = tag.contains("id") ? tag.getString("id") : null;
        if (type == null || !TILES_WITH_UPDATE_PACKET.contains(type)) return;
        for (String k : new String[] {"id", "x", "y", "z", "PublicBukkitValues", "components", "SpawnPotentials"}) tag.remove(k);
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundBlockEntityDataPacket(new org.domi.furnace.api.world.BlockPos(x, y, z), type, tag));
    }

    @Override
    public void sendBlockUpdate(org.bukkit.Location loc, org.bukkit.block.TileState tileState) throws IllegalArgumentException {
        com.google.common.base.Preconditions.checkArgument(loc != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(tileState != null, "TileState cannot be null");
        if (!handle.isOnline()) return;
        sendTileData(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(), (org.bukkit.craftbukkit.block.CraftBlockEntityState) tileState);
    }

    private static String emptyJson() { return org.domi.furnace.api.text.serializer.JsonTextSerializer.json().serialize(org.domi.furnace.api.text.Text.empty()); }

    private void sendSign(org.bukkit.Location loc, java.util.List<String> json, org.bukkit.DyeColor dyeColor, boolean glowing) {
        com.google.common.base.Preconditions.checkArgument(loc != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(dyeColor != null, "DyeColor cannot be null");
        if (!handle.isOnline()) return;
        org.domi.furnace.api.nbt.NbtCompound front = new org.domi.furnace.api.nbt.NbtCompound();
        org.domi.furnace.api.nbt.NbtList messages = new org.domi.furnace.api.nbt.NbtList();
        for (int i = 0; i < 4; i++) messages.add(json.get(i));
        front.putList("messages", messages);
        front.putString("color", dyeColor.name().toLowerCase(java.util.Locale.ROOT));
        front.putBoolean("has_glowing_text", glowing);
        org.domi.furnace.api.nbt.NbtCompound back = new org.domi.furnace.api.nbt.NbtCompound();
        org.domi.furnace.api.nbt.NbtList blank = new org.domi.furnace.api.nbt.NbtList();
        for (int i = 0; i < 4; i++) blank.add(emptyJson());
        back.putList("messages", blank);
        back.putString("color", "black");
        back.putBoolean("has_glowing_text", false);
        org.domi.furnace.api.nbt.NbtCompound tag = new org.domi.furnace.api.nbt.NbtCompound();
        tag.putCompound("front_text", front);
        tag.putCompound("back_text", back);
        tag.putBoolean("is_waxed", false);
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundBlockEntityDataPacket(
                new org.domi.furnace.api.world.BlockPos(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()), "minecraft:sign", tag));
    }

    @Override
    public void sendSignChange(org.bukkit.Location loc, java.util.List<? extends net.kyori.adventure.text.Component> lines,
                               org.bukkit.DyeColor dyeColor, boolean hasGlowingText) throws IllegalArgumentException {
        if (lines == null) lines = new java.util.ArrayList<>(4);
        if (lines.size() < 4) throw new IllegalArgumentException("Must have at least 4 lines");
        java.util.List<String> json = new java.util.ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            net.kyori.adventure.text.Component c = lines.get(i);
            json.add(c == null ? emptyJson() : net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(c));
        }
        sendSign(loc, json, dyeColor, hasGlowingText);
    }

    @Override
    public void sendSignChange(org.bukkit.Location loc, String[] lines) throws IllegalArgumentException {
        sendSignChange(loc, lines, org.bukkit.DyeColor.BLACK, false);
    }

    @Override
    public void sendSignChange(org.bukkit.Location loc, String[] lines, org.bukkit.DyeColor dyeColor) throws IllegalArgumentException {
        sendSignChange(loc, lines, dyeColor, false);
    }

    @Override
    public void sendSignChange(org.bukkit.Location loc, String[] lines, org.bukkit.DyeColor dyeColor, boolean hasGlowingText) throws IllegalArgumentException {
        if (lines == null) lines = new String[4];
        if (lines.length < 4) throw new IllegalArgumentException("Must have at least 4 lines");
        java.util.List<String> json = new java.util.ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            json.add(lines[i] == null ? emptyJson() : org.domi.furnace.api.text.serializer.JsonTextSerializer.json().serialize(firstLine(lines[i])));
        }
        sendSign(loc, json, dyeColor, hasGlowingText);
    }

    @Override
    public void openSign(org.bukkit.block.Sign sign, org.bukkit.block.sign.Side side) {
        com.google.common.base.Preconditions.checkArgument(sign != null, "Sign cannot be null");
        com.google.common.base.Preconditions.checkArgument(side != null, "Side cannot be null");
        com.google.common.base.Preconditions.checkArgument(sign.isPlaced(), "Sign must be placed in the world");
        com.google.common.base.Preconditions.checkArgument(sign.getWorld().equals(getWorld()), "Sign must be in the same world as player");
        ((org.bukkit.craftbukkit.CraftWorld) sign.getWorld()).furnaceHandle()
                .openSignEditor(new org.domi.furnace.api.world.BlockPos(sign.getX(), sign.getY(), sign.getZ()), side == org.bukkit.block.sign.Side.FRONT, getUniqueId());
    }

    /** 바닐라 ServerLinks.KnownLinkType 이름(와이어 번호 = 서수). */
    private static final String[] KNOWN_LINK_NAMES = {"BUG_REPORT", "COMMUNITY_GUIDELINES", "SUPPORT", "STATUS", "FEEDBACK", "COMMUNITY",
            "WEBSITE", "FORUMS", "NEWS", "ANNOUNCEMENTS"};

    @Override
    public void sendLinks(org.bukkit.ServerLinks links) {
        com.google.common.base.Preconditions.checkArgument(links != null, "links cannot be null");
        if (!handle.isOnline()) return;
        var entries = new java.util.ArrayList<org.domi.furnace.api.packet.clientbound.ClientboundServerLinksPacket.Link>();
        for (org.bukkit.ServerLinks.ServerLink l : links.getLinks()) {
            org.domi.furnace.api.packet.clientbound.ClientboundServerLinksPacket.Known known = l.getType() == null ? null
                    : org.domi.furnace.api.packet.clientbound.ClientboundServerLinksPacket.Known.valueOf(KNOWN_LINK_NAMES[l.getType().ordinal()]);
            org.domi.furnace.api.text.Text label = l.getType() != null ? null : org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(
                    net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(l.displayName()));
            entries.add(new org.domi.furnace.api.packet.clientbound.ClientboundServerLinksPacket.Link(known, label, l.getUrl().toString()));
        }
        handle.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundServerLinksPacket(entries));
    }

    @Override
    public int getDeathScreenScore() { return handle.deathScreenScore(); }

    @Override
    public void setDeathScreenScore(int score) { handle.setDeathScreenScore(score); }

    /** Paper Player#give: 넘친 것은 남기거나(dropIfFull 거짓) 발밑 방향으로 던진다(PlayerDropItemEvent 없음). */
    @Override
    public io.papermc.paper.entity.PlayerGiveResult give(java.util.Collection<org.bukkit.inventory.ItemStack> items, boolean dropIfFull) {
        com.google.common.base.Preconditions.checkArgument(items != null, "items cannot be null");
        if (items.isEmpty()) return io.papermc.paper.entity.PaperPlayerGiveResult.EMPTY;
        for (org.bukkit.inventory.ItemStack stack : items) {
            com.google.common.base.Preconditions.checkArgument(stack != null, "ItemStack cannot be null");
            com.google.common.base.Preconditions.checkArgument(!stack.isEmpty(), "ItemStack cannot be empty");
            com.google.common.base.Preconditions.checkArgument(stack.getAmount() <= stack.getMaxStackSize(), "ItemStack amount cannot be greater than its max stack size");
        }
        java.util.List<org.bukkit.inventory.ItemStack> left = new java.util.ArrayList<>();
        java.util.List<org.bukkit.entity.Item> dropped = new java.util.ArrayList<>();
        for (org.bukkit.inventory.ItemStack stack : items) {
            for (org.bukkit.inventory.ItemStack over : getInventory().addItem(stack.clone()).values()) {
                left.add(over);
                if (!dropIfFull) continue;
                org.bukkit.entity.Item item = dropItem(over, false, null);
                if (item != null) dropped.add(item);
            }
        }
        return new io.papermc.paper.entity.PaperPlayerGiveResult(left, dropped);
    }
}
