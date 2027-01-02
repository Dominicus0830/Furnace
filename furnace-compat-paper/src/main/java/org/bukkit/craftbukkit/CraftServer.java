package org.bukkit.craftbukkit;

import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.i18n.CompatLang;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.scheduler.BukkitScheduler;
import net.minecraft.server.dedicated.DedicatedServer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatBlockData;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/**
 * Furnace 서버를 Bukkit Server 로 보여 준다. 상태는 없고 부를 때마다 지금 떠 있는 Furnace 서버에 물어본다.
 * 클래스 이름이 Paper 1.20.5 이후와 같은 접미사 없는 {@code org.bukkit.craftbukkit.CraftServer} 라서, 서버 클래스·패키지 이름으로
 * 구현을 고르는 라이브러리가 Paper 로 본다. {@link #getServer()} 가 NMS 서버 shim 을 준다(H6).
 */
public final class CraftServer implements Server {

    /** Paper CraftServer.reloadCount — {@code /reload} 횟수(CraftCrashReport 가 읽는다). */
    public int reloadCount;

    public static final CraftServer INSTANCE = new CraftServer();

    /** Paper: 바닐라 명령 권한(minecraft.command.*) 검사를 건너뛸지(기본 거짓). 바닐라 몸통 복사가 읽는다. */
    public boolean ignoreVanillaPermissions = false;

    private static final Logger LOG = Logger.getLogger("Minecraft");

    /**
     * CraftBukkit 의 월드 표(이름 소문자 → 월드, N2b-6). 서버가 들고 있는 월드 목록을 그대로 비추는 읽기 보기라 리플렉션으로 읽는 플러그인에게도
     * Paper 처럼 지금 월드가 보인다. 월드 만들기는 {@link #createWorld}, 내리기는 Furnace API {@code unloadWorld} 로 하므로 표에 직접 넣거나 지우는 것은 길이 없다
     * (이미 없는 이름을 지우는 것은 아무 일도 없다 — 월드를 내린 뒤 표를 정리하는 코드가 그렇게 부른다).
     */
    private final java.util.Map<String, org.bukkit.World> worlds = new WorldsView();

    private final class WorldsView extends java.util.AbstractMap<String, org.bukkit.World> {
        /** 지금 월드(서버 순서)를 이름 소문자로 묶은 새 표. */
        private java.util.Map<String, org.bukkit.World> snapshot() {
            java.util.Map<String, org.bukkit.World> out = new java.util.LinkedHashMap<>();
            for (World w : getWorlds()) out.put(w.getName().toLowerCase(Locale.ROOT), w);
            return out;
        }

        @Override
        public java.util.Set<Entry<String, org.bukkit.World>> entrySet() { return java.util.Collections.unmodifiableMap(snapshot()).entrySet(); }

        @Override
        public org.bukkit.World get(Object key) { return key instanceof String s ? snapshot().get(s) : null; }

        @Override
        public boolean containsKey(Object key) { return get(key) != null; }

        @Override
        public org.bukkit.World put(String key, org.bukkit.World value) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftServer#worlds.put", "worlds are created with Server#createWorld, not by putting them into the table");
        }

        @Override
        public org.bukkit.World remove(Object key) {
            if (get(key) == null) return null;
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftServer#worlds.remove", "worlds are unloaded with the Furnace API (Furnace#unloadWorld), not by removing them from the table");
        }

        @Override
        public void clear() {
            if (!snapshot().isEmpty()) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftServer#worlds.clear", "worlds are unloaded with the Furnace API (Furnace#unloadWorld), not by clearing the table");
        }
    }

    // Paper 와 같은 이름의 필드: 플러그인이 형으로 찾거나(TinyProtocol 의 MinecraftServer 필드) 이름으로 읽는다(lamp 의 warningState)
    protected DedicatedServer console;
    private org.bukkit.Warning.WarningState warningState = org.bukkit.Warning.WarningState.value(System.getProperty("furnace.compat.deprecated-verbose"));

    private CraftServer() {}

    /** NMS 서버 객체의 정적 초기화가 {@link #INSTANCE} 를 읽으므로 생성자가 아니라 첫 플러그인을 만들 때 채운다. */
    public void furnaceBindConsole() { console = DedicatedServer.INSTANCE; }

    /** NMS 서버 shim(Paper·CraftBukkit 의 {@code getServer()} 처럼 DedicatedServer). 늘 같은 객체다. */
    public DedicatedServer getServer() { return DedicatedServer.INSTANCE; }

    private static Furnace f() { return Compat.furnace(); }

    @Override
    public org.bukkit.craftbukkit.inventory.CraftItemFactory getItemFactory() { return org.bukkit.craftbukkit.inventory.CraftItemFactory.instance(); }   // Paper 와 같은 좁은 반환형

    @Override
    public org.bukkit.block.data.BlockData createBlockData(org.bukkit.Material material) { return CompatBlockData.create(material); }

    @Override
    public org.bukkit.block.data.BlockData createBlockData(String data) { return CompatBlockData.create(data); }

    @Override
    public org.bukkit.profile.PlayerProfile createPlayerProfile(java.util.UUID uniqueId) { return new org.bukkit.craftbukkit.profile.CraftPlayerProfile(uniqueId, null); }

    @Override
    public org.bukkit.profile.PlayerProfile createPlayerProfile(String name) { return new org.bukkit.craftbukkit.profile.CraftPlayerProfile(null, name); }

    @Override
    public org.bukkit.profile.PlayerProfile createPlayerProfile(java.util.UUID uniqueId, String name) { return new org.bukkit.craftbukkit.profile.CraftPlayerProfile(uniqueId, name); }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile createProfile(java.util.UUID uuid) { return createProfile(uuid, null); }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile createProfile(String name) { return createProfile(null, name); }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile createProfile(java.util.UUID uuid, String name) {
        Player player = uuid != null ? getPlayer(uuid) : (name != null ? getPlayerExact(name) : null);
        if (player != null) return new com.destroystokyo.paper.profile.CraftPlayerProfile((org.bukkit.craftbukkit.entity.CraftPlayer) player);
        return new com.destroystokyo.paper.profile.CraftPlayerProfile(uuid, name);
    }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile createProfileExact(java.util.UUID uuid, String name) {
        Player player = uuid != null ? getPlayer(uuid) : (name != null ? getPlayerExact(name) : null);
        if (player == null) return new com.destroystokyo.paper.profile.CraftPlayerProfile(uuid, name);
        if (java.util.Objects.equals(uuid, player.getUniqueId()) && java.util.Objects.equals(name, player.getName())) {
            return new com.destroystokyo.paper.profile.CraftPlayerProfile((org.bukkit.craftbukkit.entity.CraftPlayer) player);
        }
        com.destroystokyo.paper.profile.PlayerProfile profile = new com.destroystokyo.paper.profile.CraftPlayerProfile(uuid, name);
        profile.setProperties(new com.destroystokyo.paper.profile.CraftPlayerProfile((org.bukkit.craftbukkit.entity.CraftPlayer) player).getProperties());
        return profile;
    }

    @Override
    public org.bukkit.block.data.BlockData createBlockData(org.bukkit.Material material, String data) { return CompatBlockData.create(material, data); }

    @Override
    public org.bukkit.inventory.Merchant createMerchant(net.kyori.adventure.text.Component title) {
        return new org.bukkit.craftbukkit.inventory.CraftMerchantCustom(title);
    }

    @Override
    public org.bukkit.inventory.Merchant createMerchant(String title) {
        return new org.bukkit.craftbukkit.inventory.CraftMerchantCustom(title);
    }

    @Override
    public org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, int size) {
        return org.bukkit.craftbukkit.inventory.CraftInventoryCustom.chest(owner, size, (String) null);
    }

    @Override
    public org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, int size, String title) {
        return org.bukkit.craftbukkit.inventory.CraftInventoryCustom.chest(owner, size, title);
    }

    @Override
    public org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, org.bukkit.event.inventory.InventoryType type) {
        return org.bukkit.craftbukkit.inventory.CraftInventoryCustom.ofType(owner, type, (String) null);
    }

    @Override
    public org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, org.bukkit.event.inventory.InventoryType type, String title) {
        return org.bukkit.craftbukkit.inventory.CraftInventoryCustom.ofType(owner, type, title);
    }

    @Override
    public org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, int size, net.kyori.adventure.text.Component title) {
        return org.bukkit.craftbukkit.inventory.CraftInventoryCustom.chest(owner, size, title);
    }

    @Override
    public org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, org.bukkit.event.inventory.InventoryType type, net.kyori.adventure.text.Component title) {
        return org.bukkit.craftbukkit.inventory.CraftInventoryCustom.ofType(owner, type, title);
    }

    @Override
    public org.bukkit.boss.BossBar createBossBar(String title, org.bukkit.boss.BarColor color, org.bukkit.boss.BarStyle style, org.bukkit.boss.BarFlag... flags) {
        return new org.bukkit.craftbukkit.boss.CraftBossBar(title, color, style, flags);
    }

    @Override
    public org.bukkit.boss.KeyedBossBar createBossBar(org.bukkit.NamespacedKey key, String title, org.bukkit.boss.BarColor color, org.bukkit.boss.BarStyle style, org.bukkit.boss.BarFlag... flags) {
        com.google.common.base.Preconditions.checkArgument(key != null, "key");
        com.google.common.base.Preconditions.checkArgument(color != null, "BarColor");
        com.google.common.base.Preconditions.checkArgument(style != null, "BarStyle");
        var entry = f().serverBossBars().create(key.toString(), Compat.text(title == null ? "" : title));
        org.bukkit.boss.KeyedBossBar bar = new org.bukkit.craftbukkit.boss.CraftKeyedBossbar(entry);
        bar.setColor(color);
        bar.setStyle(style);
        for (org.bukkit.boss.BarFlag flag : flags) if (flag != null) bar.addFlag(flag);
        return bar;
    }

    @Override
    public void setMotd(String motd) {
        com.google.common.base.Preconditions.checkArgument(motd != null, "motd");
        CompatInternals.get().setMotd(motd);
    }

    /** Paper: Component 를 § 서식 글자로 바꿔 MOTD 원문으로 둔다. */
    @Override
    public void motd(net.kyori.adventure.text.Component motd) {
        setMotd(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(motd));
    }

    @Override
    public void setMaxPlayers(int maxPlayers) { CompatInternals.get().setMaxPlayers(maxPlayers); }

    @Override
    public void setWhitelistEnforced(boolean value) { CompatInternals.get().setWhitelistEnforced(value); }

    @Override
    public org.bukkit.util.CachedServerIcon loadServerIcon(java.io.File file) throws Exception {
        com.google.common.base.Preconditions.checkArgument(file != null, "File cannot be null");
        if (!file.isFile()) throw new IllegalArgumentException(file + " is not a file");
        return loadServerIcon0(javax.imageio.ImageIO.read(file));
    }

    @Override
    public org.bukkit.util.CachedServerIcon loadServerIcon(java.awt.image.BufferedImage image) throws Exception {
        com.google.common.base.Preconditions.checkArgument(image != null, "BufferedImage cannot be null");
        return loadServerIcon0(image);
    }

    private static org.bukkit.util.CachedServerIcon loadServerIcon0(java.awt.image.BufferedImage image) throws Exception {
        if (image == null) throw new IllegalArgumentException("Unable to read image");
        com.google.common.base.Preconditions.checkArgument(image.getWidth() == 64, "Must be 64 pixels wide");
        com.google.common.base.Preconditions.checkArgument(image.getHeight() == 64, "Must be 64 pixels high");
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "PNG", out);
        return new org.bukkit.craftbukkit.util.CraftIconCache(out.toByteArray());
    }

    /** Paper 처럼 아이콘이 없어도 빈 CraftIconCache(null 아님). */
    @Override
    public org.bukkit.craftbukkit.util.CraftIconCache getServerIcon() {
        return new org.bukkit.craftbukkit.util.CraftIconCache(CompatInternals.get().serverIconPng());
    }

    @Override
    public io.papermc.paper.datapack.PaperDatapackManager getDatapackManager() { return org.domi.furnace.compat.paper.CompatDatapacks.INSTANCE; }

    // ---- CraftServer 의 Bukkit API 밖 메서드(Paper 와 같은 이름·반환형)

    public org.bukkit.craftbukkit.metadata.EntityMetadataStore getEntityMetadata() { return Compat.entityMetadata(); }

    public org.bukkit.craftbukkit.metadata.PlayerMetadataStore getPlayerMetadata() { return Compat.playerMetadata(); }

    public org.bukkit.craftbukkit.metadata.WorldMetadataStore getWorldMetadata() { return Compat.worldMetadata(); }

    /** bukkit.yml 이 없어 settings.spawn-radius 는 없는 값(-1: server.properties 를 따른다). */
    public int getBukkitSpawnRadius() { return -1; }

    /** bukkit.yml settings.warn-on-overload 의 기본값. */
    public boolean getWarnOnOverload() { return true; }

    /** commands.yml command-block-overrides("*" 은 전부). */
    public boolean getCommandBlockOverride(String command) {
        var overrides = commandsConfiguration().getStringList("command-block-overrides");
        return overrides.contains("*") || overrides.contains(command);
    }

    /** bukkit.yml 자리(Furnace 는 만들지 않는다 — Paper 의 기본 경로). */
    public java.io.File getConfigFile() { return new java.io.File("bukkit.yml"); }

    public void disablePlugins() { getPluginManager().disablePlugins(); }

    public void enablePlugin(org.bukkit.plugin.Plugin plugin) { getPluginManager().enablePlugin(plugin); }

    public void enablePlugins(org.bukkit.plugin.PluginLoadOrder type) {
        for (org.bukkit.plugin.Plugin p : getPluginManager().getPlugins()) {
            if (!p.isEnabled() && p.getDescription().getLoad() == type) enablePlugin(p);
        }
    }

    @Override
    public void savePlayers() { f().saveOnlinePlayers().join(); }

    @Override
    public boolean unloadWorld(String name, boolean save) { return unloadWorld(getWorld(name), save); }

    /**
     * Paper unloadWorld: 월드가 없거나 오버월드이거나 플레이어가 있거나 WorldUnloadEvent 가 취소되면 false. Furnace 는 기본 세 차원(오버월드·네더·엔드)을 내리지 않는다
     * (Paper 는 네더·엔드는 내린다) — 거절하면 false. 동기로 기다린다(전역 스레드에서 불러도 된다).
     */
    @Override
    public boolean unloadWorld(World world, boolean save) {
        if (world == null) return false;
        try {
            return f().unloadWorldNow(((org.bukkit.craftbukkit.CraftWorld) world).furnaceHandle(), save);
        } catch (IllegalArgumentException | UnsupportedOperationException notUnloadable) {   // 기본 차원이거나 다중 월드가 꺼져 있다(올린 추가 월드가 없다)
            return false;
        }
    }

    @Override
    public org.bukkit.WorldBorder createWorldBorder() {
        return new org.bukkit.craftbukkit.CraftWorldBorder(new net.minecraft.world.level.border.WorldBorder());
    }

    @Override
    public org.bukkit.block.data.BlockData createBlockData(org.bukkit.Material material, java.util.function.Consumer<? super org.bukkit.block.data.BlockData> consumer) {
        org.bukkit.block.data.BlockData data = createBlockData(material);
        if (consumer != null) consumer.accept(data);
        return data;
    }

    @Override
    public java.util.Iterator<org.bukkit.boss.KeyedBossBar> getBossBars() {
        java.util.List<org.bukkit.boss.KeyedBossBar> out = new java.util.ArrayList<>();
        for (var entry : f().serverBossBars().all()) out.add(new org.bukkit.craftbukkit.boss.CraftKeyedBossbar(entry));
        return java.util.Collections.unmodifiableList(out).iterator();
    }

    @Override
    public org.bukkit.boss.KeyedBossBar getBossBar(org.bukkit.NamespacedKey key) {
        com.google.common.base.Preconditions.checkArgument(key != null, "key");
        var entry = f().serverBossBars().get(key.toString());
        return entry == null ? null : new org.bukkit.craftbukkit.boss.CraftKeyedBossbar(entry);
    }

    @Override
    public boolean removeBossBar(org.bukkit.NamespacedKey key) {
        com.google.common.base.Preconditions.checkArgument(key != null, "key");
        return f().serverBossBars().remove(key.toString());
    }

    @Override
    public org.bukkit.craftbukkit.scoreboard.CraftScoreboardManager getScoreboardManager() { return org.bukkit.craftbukkit.scoreboard.CraftScoreboardManager.get(); }

    @Override
    public org.bukkit.scoreboard.Criteria getScoreboardCriteria(String name) { return org.bukkit.craftbukkit.scoreboard.CraftCriteria.getFromBukkit(name); }

    @Override
    public String getName() { return "Furnace"; }

    @Override
    public String getVersion() {
        // Paper 처럼 "-" 앞이 마크 버전이다. 공개 빌드 이름은 이미 마크 버전으로 시작한다.
        String mc = f().minecraftVersion();
        String build = f().version();
        return (build.startsWith(mc + "-") ? build : mc + "-DEV") + " (MC: " + mc + ")";
    }

    @Override
    public String getBukkitVersion() { return f().minecraftVersion() + "-R0.1-SNAPSHOT"; }

    @Override
    public String getMinecraftVersion() { return f().minecraftVersion(); }

    @Override
    @Deprecated
    public org.bukkit.UnsafeValues getUnsafe() { return org.bukkit.craftbukkit.util.CraftMagicNumbers.INSTANCE; }

    @Override
    public Logger getLogger() { return LOG; }

    /** Paper: 플레이어가 친 명령을 처리하는 동안 true(그 안의 저장은 경고하지 않는다). */
    public boolean playerCommandState;
    private boolean printSaveWarning;

    /** Paper CraftServer#checkSaveState: 자동 저장이 켜진 서버에서 플러그인이 부른 첫 저장에 경고 한 번. */
    public void checkSaveState() {
        if (playerCommandState || printSaveWarning || CompatInternals.get().autosavePeriodTicks() <= 0) return;
        printSaveWarning = true;
        getLogger().log(java.util.logging.Level.WARNING, "A manual (plugin-induced) save has been detected while server is configured to auto-save. This may affect performance.", (Throwable) null);
    }

    @Override
    public PluginManager getPluginManager() { return Compat.pluginManager(); }

    /** Paper reloadPermissions: 모두 지우고 permissions.yml(앞 또는 뒤)·플러그인 권한·Bukkit 기본 권한 순으로 다시 올린다. */
    @Override
    public void reloadPermissions() {
        org.bukkit.plugin.SimplePluginManager pm = (org.bukkit.plugin.SimplePluginManager) getPluginManager();
        pm.clearPermissions();
        boolean before = org.domi.furnace.compat.paper.CustomPermissions.beforePlugins();
        if (before) loadCustomPermissions();
        for (org.bukkit.plugin.Plugin plugin : pm.getPlugins()) {
            for (org.bukkit.permissions.Permission perm : plugin.getDescription().getPermissions()) {
                try {
                    pm.addPermission(perm);
                } catch (IllegalArgumentException ex) {
                    getLogger().log(java.util.logging.Level.WARNING, "Plugin " + plugin.getDescription().getFullName() + " tried to register permission '"
                            + perm.getName() + "' but it's already registered", ex);
                }
            }
        }
        // Furnace 고유 플러그인의 권한도 지워졌으니 같은 자리에서 다시 올린다(Paper 에는 없는 종류 — 지운 채 두면 그 플러그인이 깨진다)
        org.domi.furnace.api.Furnace furnace = org.domi.furnace.api.Furnace.server();
        for (org.domi.furnace.api.plugin.FurnacePlugin fp : furnace.plugins().plugins()) {
            if (fp instanceof org.domi.furnace.compat.paper.BukkitPluginAdapter) continue;
            for (org.domi.furnace.api.permission.Permission perm : fp.description().permissions()) {
                try {
                    furnace.permissions().register(perm);
                } catch (IllegalArgumentException ex) {
                    getLogger().log(java.util.logging.Level.WARNING, "Plugin " + fp.description().fullName() + " tried to register permission '"
                            + perm.name() + "' but it's already registered", ex);
                }
            }
        }
        if (!before) loadCustomPermissions();
        org.bukkit.util.permissions.DefaultPermissions.registerCorePermissions();
        org.bukkit.craftbukkit.util.permissions.CraftDefaultPermissions.registerCorePermissions();
    }

    /** Paper loadCustomPermissions: 서버 권한 파일(bukkit.yml settings.permissions-file 자리, 기본 permissions.yml). 없으면 빈 파일을 만든다. */
    private void loadCustomPermissions() { org.domi.furnace.compat.paper.CustomPermissions.load(this); }

    /**
     * Paper 의 playerView 처럼 고칠 수 없는 살아 있는 보기(A15-08): 받아 둔 컬렉션도 지금 접속자를 보이고, add·remove·clear 는
     * UnsupportedOperationException. 순회는 그때의 접속자 목록을 하나씩 어댑터로 바꾼다(목록을 미리 복사하지 않는다).
     */
    /** Paper: Collections.unmodifiableList(Lists.transform(...)) — 살아 있는 고칠 수 없는 List. 고치는 메서드는 비어 있어도 언제나 던진다. */
    private final List<Player> onlineView = new OnlineView();

    private final class OnlineView extends java.util.AbstractList<Player> implements java.util.RandomAccess {
        /** 감싼 배열 캐시: 서버가 준 접속자 목록(동일성)과 그것을 Bukkit 객체로 감싼 배열. 서버가 같은 목록 객체를 주는 동안 다시 만들지 않는다. */
        private record Wrapped(Collection<?> source, Player[] players) {}

        private volatile Wrapped wrapped;

        /**
         * 지금 접속자(접속 순)를 감싼 배열. 읽기 전용 — 고치거나 밖으로 내보내지 않는다.
         * 접속자 집합이 그대로이면 서버가 같은 목록 객체를 주므로 바로 돌려준다(size·get 이 O(1)).
         */
        private Player[] array() {
            Collection<? extends org.domi.furnace.api.entity.Player> all = f().onlinePlayers();
            Wrapped w = wrapped;
            if (w != null && w.source == all) return w.players;
            Player[] out = new Player[all.size()];
            int n = 0;
            for (var p : all) {
                if (n == out.length) out = java.util.Arrays.copyOf(out, n + 1);   // 세는 사이 늘었다(서버가 같은 목록을 안 줄 때만)
                out[n++] = Compat.player(p);
            }
            if (n != out.length) out = java.util.Arrays.copyOf(out, n);
            wrapped = new Wrapped(all, out);
            return out;
        }

        @Override
        public Player get(int index) {
            Player[] a = array();
            java.util.Objects.checkIndex(index, a.length);
            return a[index];
        }

        /** 순회는 시작 때의 배열 하나를 끝까지 본다(도중에 접속·퇴장이 있어도 건너뛰거나 겹치지 않는다). */
        @Override
        public java.util.Iterator<Player> iterator() {
            Player[] a = array();
            return new java.util.Iterator<>() {
                private int i;

                @Override
                public boolean hasNext() { return i < a.length; }

                @Override
                public Player next() {
                    if (i >= a.length) throw new java.util.NoSuchElementException();
                    return a[i++];
                }
            };
        }

        @Override
        public java.util.Spliterator<Player> spliterator() {
            return java.util.Spliterators.spliterator(array(), java.util.Spliterator.ORDERED | java.util.Spliterator.NONNULL);
        }

        @Override
        public Object[] toArray() { return array().clone(); }

        @Override
        public int size() { return array().length; }

        private static UnsupportedOperationException ro() { return new UnsupportedOperationException(); }

        @Override public boolean add(Player p) { throw ro(); }
        @Override public void add(int i, Player p) { throw ro(); }
        @Override public boolean addAll(Collection<? extends Player> c) { throw ro(); }
        @Override public boolean addAll(int i, Collection<? extends Player> c) { throw ro(); }
        @Override public Player set(int i, Player p) { throw ro(); }
        @Override public Player remove(int i) { throw ro(); }
        @Override public boolean remove(Object o) { throw ro(); }
        @Override public boolean removeAll(Collection<?> c) { throw ro(); }
        @Override public boolean retainAll(Collection<?> c) { throw ro(); }
        @Override public boolean removeIf(java.util.function.Predicate<? super Player> f) { throw ro(); }
        @Override public void replaceAll(java.util.function.UnaryOperator<Player> op) { throw ro(); }
        @Override public void sort(java.util.Comparator<? super Player> c) { throw ro(); }
        @Override public void clear() { throw ro(); }
    }

    @Override
    public java.util.List<Player> getOnlinePlayers() { return onlineView; }

    @Override
    public int getMaxPlayers() { return f().maxPlayers(); }

    @Override
    public Player getPlayerExact(String name) {
        if (name == null) return null;
        return org.domi.furnace.compat.nms.NmsPlayerFiles.lookup(name, () -> Compat.player(f().player(name)));
    }

    @Override
    public Player getPlayer(String name) {
        if (name == null) return null;
        Player exact = getPlayerExact(name);
        if (exact != null) return exact;
        String lower = name.toLowerCase(Locale.ROOT);
        Player found = null;
        int delta = Integer.MAX_VALUE;
        for (var p : f().onlinePlayers()) {
            String n = p.name();
            if (n.toLowerCase(Locale.ROOT).startsWith(lower)) {
                int d = n.length() - lower.length();
                if (d < delta) {
                    found = Compat.player(p);
                    delta = d;
                }
                if (d == 0) break;
            }
        }
        return found;
    }

    @Override
    public Player getPlayer(UUID id) { return id == null ? null : org.domi.furnace.compat.nms.NmsPlayerFiles.lookup(id, () -> Compat.player(f().player(id))); }

    /** 월드 순서대로 찾는다(찾는 규칙은 Compat.entityByUuid — 틱 스레드에서는 그 엔티티를 가진 region 에서만 보인다). */
    @Override
    public org.bukkit.entity.Entity getEntity(UUID uuid) {
        if (uuid == null) throw new IllegalArgumentException("UUID id cannot be null");
        for (World w : getWorlds()) {
            var e = w instanceof org.bukkit.craftbukkit.CraftWorld cw ? Compat.entityByUuid(cw.furnaceHandle(), uuid) : null;
            if (e != null) return e;
        }
        return null;
    }

    @Override
    public org.bukkit.OfflinePlayer getOfflinePlayer(UUID id) {
        if (id == null) throw new IllegalArgumentException("UUID id cannot be null");
        Player online = getPlayer(id);
        return online != null ? online : new CraftOfflinePlayer(id, null);
    }

    /** Paper CraftServer 전용: 그 프로필의 오프라인 플레이어(접속 중이어도 {@code CraftOfflinePlayer}). */
    public org.bukkit.OfflinePlayer getOfflinePlayer(com.mojang.authlib.GameProfile profile) {
        return new CraftOfflinePlayer(profile.getId(), profile.getName());
    }

    /** Paper: playerdata 의 .dat 파일 UUID 마다 getOfflinePlayer(접속자는 Player) + 접속자 전부(집합이라 겹치지 않는다). */
    @Override
    public org.bukkit.OfflinePlayer[] getOfflinePlayers() {
        java.util.Set<org.bukkit.OfflinePlayer> players = new java.util.HashSet<>();
        for (UUID id : org.domi.furnace.compat.paper.Compat.furnace().savedPlayerIdsNow()) players.add(getOfflinePlayer(id));
        players.addAll(getOnlinePlayers());
        return players.toArray(new org.bukkit.OfflinePlayer[0]);
    }

    @Override
    public org.bukkit.OfflinePlayer getOfflinePlayer(String name) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        if (name.isBlank()) throw new IllegalArgumentException("name cannot be empty");
        Player online = getPlayerExact(name);
        if (online != null) return online;
        if (getOnlineMode()) {
            var known = f().offlinePlayerCached(name);
            if (known != null) return getOfflinePlayer(known.uniqueId(), known.name());
        }
        // 바닐라 UUIDUtil.createOfflinePlayerUUID
        UUID offline = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return getOfflinePlayer(offline, name);
    }

    /** Paper: 접속자면 그 플레이어(일시 캐시 항목은 버림), 아니면 프로필 캐시에 있을 때만. */
    @Override
    public org.bukkit.OfflinePlayer getOfflinePlayerIfCached(String name) {
        com.google.common.base.Preconditions.checkArgument(name != null, "Name cannot be null");
        com.google.common.base.Preconditions.checkArgument(!name.isEmpty(), "Name cannot be empty");
        Player online = getPlayerExact(name);
        if (online != null) return online;
        var known = f().offlinePlayerCached(name);
        return known == null ? null : getOfflinePlayer(known.uniqueId(), known.name());
    }

    /** Paper: 접속자 → (프록시 온라인 모드면 프로필 캐시, 아니면 "OfflinePlayer:이름" 의 오프라인 UUID). */
    @Override
    public UUID getPlayerUniqueId(String playerName) {
        Player online = org.bukkit.Bukkit.getPlayerExact(playerName);
        if (online != null) return online.getUniqueId();
        if (io.papermc.paper.configuration.GlobalConfiguration.get().proxies.isProxyOnlineMode()) {
            var known = f().offlinePlayerCached(playerName);
            return known == null ? null : known.uniqueId();
        }
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + playerName).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Paper: 이름이 정확히 같은(대소문자 무시) 접속자가 있으면 그 하나, 아니면 이름에 들어 있는(소문자 비교) 접속자 전부. */
    @Override
    public List<Player> matchPlayer(String partialName) {
        com.google.common.base.Preconditions.checkArgument(partialName != null, "partialName cannot be null");
        List<Player> matches = new java.util.ArrayList<>();
        for (Player player : getOnlinePlayers()) {
            String name = player.getName();
            if (partialName.equalsIgnoreCase(name)) {
                matches.clear();
                matches.add(player);
                break;
            }
            if (name.toLowerCase(Locale.ROOT).contains(partialName.toLowerCase(Locale.ROOT))) matches.add(player);
        }
        return matches;
    }

    /** Paper 는 틱 중 월드 목록을 훑는 동안만 참. Furnace 는 월드를 region 마다 따로 틱하므로 훑는 순간이 없어 늘 거짓. */
    @Override
    public boolean isTickingWorlds() { return false; }

    private org.bukkit.OfflinePlayer getOfflinePlayer(UUID id, String name) {
        Player online = getPlayer(id);
        return online != null ? online : new CraftOfflinePlayer(id, name);
    }

    @Override
    public java.util.Set<org.bukkit.OfflinePlayer> getOperators() {
        java.util.Set<org.bukkit.OfflinePlayer> out = new java.util.HashSet<>();
        for (var op : f().access().operators()) out.add(getOfflinePlayer(op.uniqueId(), op.name()));
        return out;
    }

    @Override
    public boolean getOnlineMode() { return f().onlineMode(); }

    @Override
    public boolean forcesDefaultGameMode() { return f().forceGameMode(); }

    @Override
    public io.papermc.paper.configuration.ServerConfiguration getServerConfig() {
        return new Configuration();
    }

    /** {@link #getServerConfig()} 의 값. 익명 클래스를 쓰면 Paper 의 {@code CraftServer$2} 와 번호가 겹친다. */
    private final class Configuration implements io.papermc.paper.configuration.ServerConfiguration {
        @Override
        public boolean isProxyOnlineMode() { return f().onlineMode() || f().proxyForwarding(); }

        @Override
        public boolean isProxyEnabled() { return f().proxyForwarding(); }
    }

    @Override
    public List<World> getWorlds() {
        List<World> out = new ArrayList<>();
        for (var w : f().worlds()) if (Compat.worldVisible(w.dimension())) out.add(Compat.world(w));   // load: STARTUP 단계엔 아직 안 보인다
        return out;
    }

    /**
     * 호환 모듈 전용: 서버의 주 월드(level-name 의 오버월드). Paper 는 월드를 만들기 전(플러그인 onLoad)에도 level.dat 과 월드 폴더를 알므로,
     * {@link #getWorlds()} 가 아직 감추는 단계에도 준다.
     */
    public CraftWorld furnaceMainWorld() {
        var worlds = f().worlds();
        if (worlds.isEmpty()) throw new IllegalStateException("no world is loaded yet");
        return (CraftWorld) Compat.world(worlds.iterator().next());
    }

    @Override
    public World getWorld(String name) { return name == null ? null : Compat.worldNamed(name); }

    /**
     * Paper CraftServer#createWorld 를 Furnace {@code createWorldNow} 위에: 같은 이름이 있으면 그 월드, 환경은 NORMAL·NETHER·THE_END,
     * 생성기 종류(type)는 오버월드에만 쓰인다(Paper 도 네더·엔드는 바닐라 그대로). FLAT 의 generatorSettings 는 바닐라 평지 JSON 을 그대로 넘긴다
     * (Paper DedicatedServerProperties.WorldDimensionData — 비면 기본 프리셋). 바이옴 공급자(T-210)는 CraftBukkit CustomWorldChunkManager 처럼
     * 생성기의 바이옴 원천을 바꾸고, Bukkit 생성기(T-217)는 CustomChunkGenerator 처럼 서버 생성 훅 객체로 단다
     * Paper 처럼 생성기·공급자가 비면 이름별 설정(bukkit.yml worlds.<이름>.generator·biome-provider 자리 — furnace.properties
     * world-generator.name.<이름>·world-biome-provider.name.<이름>, T-222)을 {@link #getGenerator}·{@link #getBiomeProvider} 로 읽는다. 하드코어 깃발은 서버 값만 쓴다(다르면 경고 한 번).
     */
    @Override
    public World createWorld(org.bukkit.WorldCreator creator) {
        if (creator == null) throw new IllegalArgumentException("WorldCreator cannot be null");
        if (Compat.startupWorldsPending()) throw new IllegalStateException("Cannot create additional worlds on STARTUP");
        String name = creator.name();
        // Paper(Expand-world-key-API): 이름(대소문자 무시)이나 키가 이미 있으면, 둘이 같은 월드일 때만 그 월드
        World existing = getWorld(name);
        World byKey = Compat.world(f().world(creator.key().toString()));   // 감춘 단계(STARTUP)는 위에서 이미 막혀 보이기 검사가 필요 없다
        if (existing != null || byKey != null) {
            if (existing == byKey) return existing;
            throw new IllegalArgumentException("Cannot create a world with key " + creator.key() + " and name " + name
                    + " one (or both) already match a world that exists");
        }
        // Paper: 같은 이름·키 검사 뒤, 환경 해석(Illegal dimension)과 level.dat 읽기 앞에서 비어 있는 쪽만 설정으로 채운다(둘은 따로 — 생성기를 줘도 공급자는 설정에서)
        org.bukkit.generator.ChunkGenerator generator = creator.generator();
        org.bukkit.generator.BiomeProvider provider = creator.biomeProvider();
        if (generator == null) generator = getGenerator(name);
        if (provider == null) provider = getBiomeProvider(name);
        var env = switch (creator.environment()) {
            case NORMAL -> org.domi.furnace.api.world.WorldEnvironment.NORMAL;
            case NETHER -> org.domi.furnace.api.world.WorldEnvironment.NETHER;
            case THE_END -> org.domi.furnace.api.world.WorldEnvironment.THE_END;
            default -> throw new IllegalArgumentException("Illegal dimension (" + creator.environment() + ")");
        };
        // Paper: 폴더에 level.dat 이 있으면 저장된 생성기·구조물·시드를 쓴다(설명서의 type·generatorSettings·generateStructures·seed 는 새 월드만)
        var stored = f().storedWorldCreator(name);
        // 공급자·생성기의 WorldInfo: 서버가 생성기를 만들기 직전에 채우고(prepare — 시드는 level.dat 의 것), 월드가 생기면 그 CraftWorld 를 따른다
        // 높이는 그 환경의 기본 월드와 같다(Paper: 같은 LevelStem 의 차원 타입 — 데이터 팩이 바꿨을 수 있다)
        World base = getWorlds().stream().filter(w -> w.getEnvironment() == creator.environment()).findFirst().orElse(null);
        boolean normal = env == org.domi.furnace.api.world.WorldEnvironment.NORMAL;
        var info = provider == null && generator == null ? null : org.domi.furnace.compat.paper.BukkitBiomeProviders.worldInfo(name,
                creator.environment(), stored != null && stored.seed().isPresent() ? stored.seed().getAsLong() : creator.seed(),
                base != null ? base.getMinHeight() : normal ? -64 : 0, base != null ? base.getMaxHeight() : normal ? 320 : 256);
        if (provider == null && generator != null) provider = generator.getDefaultBiomeProvider(info);   // CraftServer: 생성기의 기본 공급자
        var biomes = provider == null ? null : org.domi.furnace.compat.paper.BukkitBiomeProviders.adapt(provider, info);
        var hooks = generator == null ? null : org.domi.furnace.compat.paper.BukkitChunkGenerators.adapt(generator, info);   // CustomChunkGenerator
        if (stored != null) {
            var b = stored.toBuilder().key(creator.key().toString()).environment(env).biomeProvider(biomes).generationHooksObject(hooks);
            if (stored.environment() != env) {
                b.generator(org.domi.furnace.api.world.WorldGenerator.DEFAULT).dimensionType(null).flatLayers(java.util.List.of());   // 그 환경의 바닐라 줄기
            }
            if (biomes == null && stored.needsBiomeProvider() && WARNED_CREATE.add(name + "|provider")) {
                // Paper 처럼 공급자 없이 연다(새 청크는 바닐라 바이옴) — 경계가 생길 수 있다는 것만 알린다
                LOG.warning(CompatLang.t("compat.create-world-provider-dropped", name, stored.biomeProviderName()));
            }
            if (hooks == null && stored.needsGenerationHooksObject() && WARNED_CREATE.add(name + "|generator")) {
                // Paper 처럼 생성기 없이 연다(새 청크는 바닐라 생성기) — 경계가 생길 수 있다는 것만 알린다
                LOG.warning(CompatLang.t("compat.create-world-generator-dropped", name, stored.generationHooksObjectName()));
            }
            warnHardcore(creator, name);
            return bound(Compat.world(keepSpawn(creator, f().createWorldNow(b.build()))), info);
        }
        var b = org.domi.furnace.api.world.WorldCreator.named(name).key(creator.key().toString()).environment(env)
                .seed(creator.seed()).generateStructures(creator.generateStructures()).biomeProvider(biomes).generationHooksObject(hooks);
        if (env == org.domi.furnace.api.world.WorldEnvironment.NORMAL) {
            switch (creator.type()) {
                case FLAT -> flatSettings(b, name, creator.generatorSettings());
                case LARGE_BIOMES -> b.generator(org.domi.furnace.api.world.WorldGenerator.LARGE_BIOMES);
                case AMPLIFIED -> b.generator(org.domi.furnace.api.world.WorldGenerator.AMPLIFIED);
                default -> { }
            }
        }
        warnHardcore(creator, name);
        return bound(Compat.world(keepSpawn(creator, f().createWorldNow(b.build()))), info);
    }

    /**
     * Paper CraftServer#getGenerator(String) — 설정에 그 이름의 생성기 "플러그인[:id]"가 있으면 그 플러그인의 getDefaultWorldGenerator(이름, id).
     * 설정이 없거나 비면 null, 플러그인이 없거나 켜지지 않았거나 null 을 주거나 던지면 Paper 문구를 남기고 null(그 월드는 바닐라 생성기).
     */
    public org.bukkit.generator.ChunkGenerator getGenerator(String world) {
        String spec = f().configuredWorldGenerator(world).generator();
        return spec.isEmpty() ? null : org.domi.furnace.compat.paper.BukkitDefaultWorlds.generator(world, spec);
    }

    /** Paper CraftServer#getBiomeProvider(String) — {@link #getGenerator} 와 같은 규칙, 설정은 비 공급자 쪽. */
    public org.bukkit.generator.BiomeProvider getBiomeProvider(String world) {
        String spec = f().configuredWorldGenerator(world).biomeProvider();
        return spec.isEmpty() ? null : org.domi.furnace.compat.paper.BukkitDefaultWorlds.biomeProvider(world, spec);
    }

    /** 공급자의 WorldInfo 를 생긴 월드에 묶는다(CraftBukkit 은 CustomWorldChunkManager 에 그 CraftWorld 를 넘긴다). */
    /** Paper: keepSpawnLoaded 가 FALSE 면 새로 만들든 다시 열든 그 월드의 spawnChunkRadius 를 이벤트 없이 0 으로. */
    private static org.domi.furnace.api.world.World keepSpawn(org.bukkit.WorldCreator creator, org.domi.furnace.api.world.World w) {
        if (creator.keepSpawnLoaded() == net.kyori.adventure.util.TriState.FALSE) {
            w.setGameRule(org.domi.furnace.api.world.GameRule.integer("spawnChunkRadius"), 0);
        }
        // Paper CraftServer.createWorld → prepareLevels: 만든(다시 연) 월드도 spawnChunkRadius 만큼 스폰 둘레를 올려 둔다
        // (없으면 만든 직후 그 월드의 블록을 읽는 플러그인이 실패한다 — Multiverse-Portals 의 안전 위치 검사)
        w.enableSpawnChunks();
        return w;
    }

    private static World bound(World w, org.bukkit.craftbukkit.generator.CraftWorldInfo info) {
        if (info != null && w != null) org.domi.furnace.compat.paper.BukkitBiomeProviders.bind(info, w);
        return w;
    }

    private void warnHardcore(org.bukkit.WorldCreator creator, String name) {
        if (creator.hardcore() && !f().worlds().get(0).isHardcore() && WARNED_CREATE.add(name + "|hardcore")) {
            LOG.warning(CompatLang.t("compat.create-world-hardcore", name));
        }
    }

    private static final java.util.Set<String> WARNED_CREATE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * 바닐라 평지 설정 JSON(DedicatedServerProperties.WorldDimensionData → FlatLevelGeneratorSettings.CODEC)을 그대로 서버에 넘긴다 — 서버가
     * server.properties generator-settings 와 같은 규칙으로 읽는다: layers 가 없으면 기본 프리셋(기반암·흙 2·잔디, 평원, 요새·마을. Paper 는 오류 로그 뒤
     * 기본값), structure_overrides 가 없으면 모든 구조물 세트, features·lakes 그대로. 비면 Paper 처럼 "{}".
     */
    private static void flatSettings(org.domi.furnace.api.world.WorldCreator.Builder b, String name, String json) {
        b.generator(org.domi.furnace.api.world.WorldGenerator.FLAT);
        if (json == null || json.isBlank()) {
            b.flatGeneratorSettings("{}");
            return;
        }
        org.domi.furnace.api.config.ConfigSection c;
        try {
            c = org.domi.furnace.api.config.ConfigFormat.JSON.parse(json);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("createWorld('" + name + "'): generatorSettings is not a JSON object - " + e.getMessage(), e);
        }
        if (!c.isList("layers") && !c.isEmpty()) LOG.warning(CompatLang.t("compat.create-world-flat-no-layers", name));
        b.flatGeneratorSettings(json);
    }

    @Override
    public World getWorld(UUID id) {
        for (World w : getWorlds()) if (w.getUID().equals(id)) return w;
        return null;
    }

    /** Paper: {@code broadcast(message, "bukkit.broadcast.user")} — 기본값 참인 Bukkit 기본 권한이라 접속자 전원과 콘솔이 받는다. */
    @Override
    public int broadcastMessage(String message) { return broadcast(message, BROADCAST_CHANNEL_USERS); }

    /** Paper: § 글을 컴포넌트로 풀어(주소 링크 없음) {@link #broadcast(net.kyori.adventure.text.Component, String)} 로. */
    @Override
    public int broadcast(String message, String permission) {
        return broadcast(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(message), permission);
    }

    /** Paper: {@code broadcast(message, "bukkit.broadcast.user")}. */
    @Override
    public int broadcast(net.kyori.adventure.text.Component message) { return broadcast(message, BROADCAST_CHANNEL_USERS); }

    /**
     * CraftBukkit 처럼 그 권한을 구독한 대상(=값이 정해진 대상) 가운데 권한이 참인 발신자(명령 블록 제외)에게만 보낸다 — 그래서 등록되지 않은 권한이면
     * OP·콘솔도 받지 않는다(Bukkit 과 같다). 보내기 전에 BroadcastMessageEvent(주 스레드 밖이면 비동기 표시)를 부른다.
     */
    @Override
    public int broadcast(net.kyori.adventure.text.Component message, String permission) {
        java.util.Set<CommandSender> recipients = new java.util.HashSet<>();
        for (org.bukkit.permissions.Permissible p : getPluginManager().getPermissionSubscriptions(permission)) {
            if (p instanceof CommandSender s && !(p instanceof org.bukkit.command.BlockCommandSender) && p.hasPermission(permission)) recipients.add(s);
        }
        var event = new org.bukkit.event.server.BroadcastMessageEvent(!org.bukkit.Bukkit.isPrimaryThread(), message, recipients);
        getPluginManager().callEvent(event);
        if (event.isCancelled()) return 0;
        message = event.message();
        for (CommandSender s : recipients) s.sendMessage(message);
        return recipients.size();
    }

    /** Paper ForwardingAudience: 콘솔 + 접속자 전원(살아 있는 보기). */
    private final Iterable<? extends net.kyori.adventure.audience.Audience> audiences =
            () -> java.util.stream.Stream.<net.kyori.adventure.audience.Audience>concat(java.util.stream.Stream.of(getConsoleSender()),
                    getOnlinePlayers().stream()).iterator();

    @Override
    public Iterable<? extends net.kyori.adventure.audience.Audience> audiences() { return audiences; }

    @Override
    public ConsoleCommandSender getConsoleSender() { return org.domi.furnace.compat.paper.Compat.CONSOLE; }

    /**
     * 옛 방식 명령이면 Bukkit 처럼 지금 스레드가 주 스레드일 때 바로 실행해 알리고(예외는 CommandException), 아니면 Furnace 명령 큐에 넣는다.
     * 바닐라·Furnace 명령은 Paper 1.21.1 의 VanillaCommandWrapper 처럼 "이름 + 빈 칸 하나로 이은 인자" 로 다시 만들어 보낸다(빈 칸 규칙 통일, 이름 소문자).
     * 트리에 있는 이름이면 true, 없는 이름이면 false 이고 보낸 사람에게는 바닐라 오류 문장이 간다.
     * 앞의 '/' 는 떼지 않는다(Paper 와 같다): "/say hi" 는 없는 이름이라 false, 플러그인이 "/wand" 로 등록한 명령(WorldEdit 의 //wand)은 돈다.
     */
    @Override
    public boolean dispatchCommand(CommandSender sender, String commandLine) {
        if (Compat.commandMap().dispatch(sender, commandLine)) return true;
        String[] tokens = org.domi.furnace.compat.command.LegacyCommands.splitLine(commandLine);
        if (tokens.length == 0) return false;
        var commands = f().commands();
        String name = commands.hasCommand(tokens[0]) ? tokens[0] : tokens[0].toLowerCase(java.util.Locale.ROOT);
        if (!commands.hasCommand(name)) {
            // 없는 이름: 바닐라 오류 문장만 나오게 보낸다. 서버 쪽은 앞 '/' 를 하나 떼므로 하나 더 붙여 원래 줄이 그대로 파싱되게 한다
            f().dispatchCommand(Compat.furnaceSender(sender), "/" + commandLine.stripLeading());
            return false;
        }
        String line = tokens.length == 1 ? name : name + " " + String.join(" ", java.util.Arrays.copyOfRange(tokens, 1, tokens.length));
        f().dispatchCommand(Compat.furnaceSender(sender), line);
        return true;
    }

    /** Paper 처럼 서버마다 CraftScheduler 하나(상태는 스케줄러 core 에 있다 — T-264). */
    private final org.bukkit.craftbukkit.scheduler.CraftScheduler scheduler = new org.bukkit.craftbukkit.scheduler.CraftScheduler();

    @Override
    public org.bukkit.craftbukkit.scheduler.CraftScheduler getScheduler() { return scheduler; }   // Paper 와 같은 좁은 반환형

    @Override
    public io.papermc.paper.threadedregions.scheduler.AsyncScheduler getAsyncScheduler() { return org.domi.furnace.compat.paper.CompatPaperSchedulers.ASYNC; }

    /** Paper {@code tabComplete}(5개): 플레이어만. 명령 줄이면 명령 완성, 아니면 채팅 이름 완성 뒤 {@code TabCompleteEvent}. */
    public java.util.List<String> tabComplete(org.bukkit.command.CommandSender sender, String message, net.minecraft.server.level.ServerLevel world,
            net.minecraft.world.phys.Vec3 pos, boolean forCommand) {
        if (!(sender instanceof org.bukkit.entity.Player player)) return com.google.common.collect.ImmutableList.of();
        boolean command = message.startsWith("/") || forCommand;
        java.util.List<String> offers = command ? commandCompletions(player, message, pos) : tabCompleteChat(player, message);
        var event = new org.bukkit.event.server.TabCompleteEvent(player, message, offers, command,
                pos == null ? null : new org.bukkit.Location(player.getWorld(), Math.floor(pos.x), Math.floor(pos.y), Math.floor(pos.z)));
        getPluginManager().callEvent(event);
        return event.isCancelled() ? java.util.Collections.emptyList() : event.getCompletions();
    }

    private java.util.List<String> commandCompletions(org.bukkit.entity.Player player, String message, net.minecraft.world.phys.Vec3 pos) {
        int limit = org.spigotmc.SpigotConfig.tabComplete;
        if (limit >= 0 && message.length() <= limit && !message.contains(" ")) return com.google.common.collect.ImmutableList.of();
        String line = message.startsWith("/") ? message.substring(1) : message;
        java.util.List<String> found = null;
        try {
            found = pos == null ? getCommandMap().tabComplete(player, line)
                    : getCommandMap().tabComplete(player, line, new org.bukkit.Location(player.getWorld(), pos.x, pos.y, pos.z));
        } catch (org.bukkit.command.CommandException ex) {
            player.sendMessage(org.bukkit.ChatColor.RED + "An internal error occurred while attempting to tab-complete this command");
            getLogger().log(java.util.logging.Level.SEVERE, "Exception when " + player.getName() + " attempted to tab complete " + line, ex);
        }
        return found == null ? com.google.common.collect.ImmutableList.of() : found;
    }

    /** Paper {@code tabCompleteChat}: 마지막 낱말로 시작하는 (보이는) 접속자 이름, {@code PlayerChatTabCompleteEvent} 가 고칠 수 있다. */
    @SuppressWarnings("deprecation")
    public java.util.List<String> tabCompleteChat(org.bukkit.entity.Player player, String message) {
        java.util.List<String> completions = new java.util.ArrayList<>();
        var event = new org.bukkit.event.player.PlayerChatTabCompleteEvent(player, message, completions);
        String token = event.getLastToken();
        for (org.bukkit.entity.Player other : getOnlinePlayers()) {
            if (player.canSee(other) && org.bukkit.util.StringUtil.startsWithIgnoreCase(other.getName(), token)) completions.add(other.getName());
        }
        getPluginManager().callEvent(event);
        java.util.Iterator<?> it = completions.iterator();
        while (it.hasNext()) if (!(it.next() instanceof String)) it.remove();
        completions.sort(String.CASE_INSENSITIVE_ORDER);
        return completions;
    }

    /** Paper: bukkit.yml 의 spawn-radius 설정을 지운다. Furnace 에는 그 설정이 없어 지울 것이 없다({@link #getBukkitSpawnRadius} 는 늘 -1). */
    public void removeBukkitSpawnRadius() {}

    @Override
    public io.papermc.paper.threadedregions.scheduler.FoliaGlobalRegionScheduler getGlobalRegionScheduler() { return org.domi.furnace.compat.paper.CompatPaperSchedulers.GLOBAL; }

    @Override
    public io.papermc.paper.threadedregions.scheduler.RegionScheduler getRegionScheduler() { return org.domi.furnace.compat.paper.CompatPaperSchedulers.REGION; }

    @Override
    public ServicesManager getServicesManager() { return Compat.services(); }

    @Override
    public org.bukkit.plugin.messaging.Messenger getMessenger() { return Compat.messenger(); }

    private final org.bukkit.craftbukkit.help.SimpleHelpMap helpMap = new org.bukkit.craftbukkit.help.SimpleHelpMap(this);

    @Override
    public org.bukkit.help.HelpMap getHelpMap() { return helpMap; }

    /** 모든 접속자에게(각자 그 채널을 알린 클라이언트에만 간다 — CraftServer 와 같다). */
    @Override
    public void sendPluginMessage(org.bukkit.plugin.Plugin source, String channel, byte[] message) {
        org.bukkit.plugin.messaging.StandardMessenger.validatePluginMessage(getMessenger(), source, channel, message);
        for (Player player : getOnlinePlayers()) player.sendPluginMessage(source, channel, message);
    }

    /** 접속자들이 알린 채널의 합. */
    @Override
    public java.util.Set<String> getListeningPluginChannels() {
        java.util.Set<String> result = new java.util.HashSet<>();
        for (Player player : getOnlinePlayers()) result.addAll(player.getListeningPluginChannels());
        return result;
    }

    @Override
    public org.bukkit.Warning.WarningState getWarningState() {
        return warningState;
    }

    @Override
    public boolean isPrimaryThread() {
        return org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.compat.thread.PrimaryThread.inRegionEvent();
    }

    private final org.bukkit.Server.Spigot spigot = new org.domi.furnace.compat.paper.ServerSpigot(this);

    @Override
    public org.bukkit.Server.Spigot spigot() { return spigot; }

    @Override
    /** Paper 처럼 좁은 반환형(SimpleCommandMap — Paper 는 그 하위 CraftCommandMap). 넓게 두면 합친 껍데기 getCommandMap()SimpleCommandMap 이 리플렉션 getMethod 에 먼저 잡혀 던진다(T-264 덫 계측 11-23, 9개 플러그인). */
    public org.bukkit.command.SimpleCommandMap getCommandMap() {
        org.bukkit.command.SimpleCommandMap m = Compat.commandMap();
        commandMap = m;
        return m;
    }

    /**
     * Paper 의 private 필드 commandMap(CraftCommandMap). 명령 관리 플러그인(PlugMan 류 등)이 리플렉션으로 읽는다.
     * 지금 서버의 지도를 가리키게 서버 상태가 바뀔 때마다 다시 채운다({@link Compat}).
     */
    private volatile org.bukkit.command.SimpleCommandMap commandMap;

    /** Paper: 명령 트리를 다시 만들어 접속한 플레이어 모두에게 보낸다(명령을 손으로 넣고 뺀 플러그인이 부른다). */
    public void syncCommands() { f().commands().updateCommands(); }

    @Override
    public org.bukkit.command.PluginCommand getPluginCommand(String name) {
        return name != null && Compat.commandMap().getCommand(name) instanceof org.bukkit.command.PluginCommand pc ? pc : null;
    }

    @Override
    public String getMotd() { return Compat.legacy(f().motd()); }

    @Override
    public int getViewDistance() { return f().viewDistance(); }

    @Override
    public int getSimulationDistance() { return f().simulationDistance(); }

    @Override
    public void shutdown() { Compat.furnace().shutdown(); }

    @Override
    public int getCurrentTick() { return (int) Compat.furnace().currentTick(); }

    // ---- 서버 설정 조회(Paper CraftServer — server.properties·실행 값)

    private static org.domi.furnace.api.internal.Internals.ServerSettings settings() { return CompatInternals.get().serverSettings(); }

    @Override
    public int getPort() { return settings().port(); }

    @Override
    public String getIp() { return settings().ip(); }

    @Override
    public String getWorldType() { return settings().levelType(); }

    /** Paper: 오버월드 WorldData.worldGenOptions().generateStructures(). */
    @Override
    public boolean getGenerateStructures() {
        var w = f().world("minecraft:overworld");
        return w != null && w.generatesStructures();
    }

    @Override
    public int getMaxWorldSize() { return settings().maxWorldSize(); }

    @Override
    public boolean getAllowEnd() { return f().allowEnd(); }

    @Override
    public boolean getAllowNether() { return settings().allowNether(); }

    @Override
    public boolean getAllowFlight() { return settings().allowFlight(); }

    @Override
    public boolean isHardcore() { return settings().hardcore(); }

    @Override
    public boolean hasWhitelist() { return f().access().isWhitelistEnabled(); }

    @Override
    /** Paper {@code PlayerList#setUsingWhiteList}: 이벤트(WhitelistToggleEvent)는 서버의 화이트리스트가 바꾸기 직전에 낸다. */
    public void setWhitelist(boolean value) {
        f().access().setWhitelistEnabled(value);
    }

    @Override
    public boolean isWhitelistEnforced() { return settings().enforceWhitelist(); }

    @Override
    public int getIdleTimeout() { return settings().idleTimeout(); }

    @Override
    public void setIdleTimeout(int threshold) { CompatInternals.get().setIdleTimeout(threshold); }

    @Override
    public int getSpawnRadius() { return settings().spawnProtection(); }

    @Override
    public void setSpawnRadius(int value) {}

    @Override
    public org.bukkit.GameMode getDefaultGameMode() {
        return switch (settings().defaultGameMode()) {
            case "creative" -> org.bukkit.GameMode.CREATIVE;
            case "adventure" -> org.bukkit.GameMode.ADVENTURE;
            case "spectator" -> org.bukkit.GameMode.SPECTATOR;
            default -> org.bukkit.GameMode.SURVIVAL;
        };
    }

    @Override
    public void setDefaultGameMode(org.bukkit.GameMode mode) {
        com.google.common.base.Preconditions.checkArgument(mode != null, "GameMode cannot be null");
        CompatInternals.get().setDefaultGameMode(mode.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean isLoggingIPs() { return settings().logIps(); }

    @Override
    public boolean isEnforcingSecureProfiles() { return settings().enforceSecureProfile(); }

    @Override
    public boolean isAcceptingTransfers() { return settings().acceptsTransfers(); }

    @Override
    public boolean getHideOnlinePlayers() { return settings().hideOnlinePlayers(); }

    @Override
    public int getMaxChainedNeighborUpdates() { return settings().maxChainedNeighborUpdates(); }

    /** Paper: 오버월드 차원 폴더의 부모. */
    @Override
    public java.io.File getWorldContainer() {
        var w = f().world("minecraft:overworld");
        java.nio.file.Path dir = w != null ? w.folder() : CompatInternals.get().serverDirectory().resolve("world");
        java.nio.file.Path parent = dir.toAbsolutePath().getParent();
        return (parent != null ? parent : dir.toAbsolutePath()).toFile();
    }

    @Override
    public java.io.File getPluginsFolder() { return settings().pluginsDirectory().toFile(); }

    @Override
    public String getResourcePack() { var p = settings().resourcePack(); return p == null ? "" : p.url(); }

    private final org.bukkit.packs.DataPackManager dataPackManager = newDataPackManager();

    /** Paper 의 PackRepository 인자 생성자는 두지 않았으므로(호환 껍데기에 없다) 패키지 안 생성자를 반사로 부른다. */
    private static org.bukkit.packs.DataPackManager newDataPackManager() {
        try {
            var c = org.bukkit.craftbukkit.packs.CraftDataPackManager.class.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public org.bukkit.packs.DataPackManager getDataPackManager() { return dataPackManager; }

    private final org.bukkit.structure.StructureManager structureManager = org.domi.furnace.compat.paper.CompatStructures.newManager();

    @Override
    public org.bukkit.structure.StructureManager getStructureManager() { return this.structureManager; }

    @Override
    public String getResourcePackHash() { var p = settings().resourcePack(); return p == null ? "" : p.hash().toUpperCase(Locale.ROOT); }

    /** Paper: 안내 글 Component 를 CraftChatMessage.fromComponent(§ 서식)로. */
    @Override
    public String getResourcePackPrompt() {
        var p = settings().resourcePack();
        if (p == null || p.prompt() == null) return "";
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .serialize(net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(p.prompt()));
    }

    @Override
    public boolean isResourcePackRequired() { var p = settings().resourcePack(); return p != null && p.required(); }

    @Override
    public List<String> getInitialEnabledPacks() { return java.util.Collections.unmodifiableList(settings().initialEnabledPacks()); }

    @Override
    public List<String> getInitialDisabledPacks() { return java.util.Collections.unmodifiableList(settings().initialDisabledPacks()); }

    @Override
    public boolean isStopping() { return f().isStopping(); }

    /** Paper tps1·tps5·tps15(처음엔 20). Furnace 는 활성 region 평균 — 아직 잴 수 없으면 20. */
    @Override
    public double[] getTPS() {
        double[] t = f().tps().oneFiveFifteen();
        for (int i = 0; i < t.length; i++) if (Double.isNaN(t[i])) t[i] = 20.0;
        return t;
    }

    /** Paper tickTimes5s.getAverage(): 표본 전체(안 찬 칸은 0)의 평균을 밀리초로. */
    @Override
    public double getAverageTickTime() {
        long sum = 0L;
        long[] t = f().tickControl().tickTimesNanos();
        for (long n : t) sum += n;
        return ((double) sum / (double) t.length) * 1.0E-6D;
    }

    @Override
    public long[] getTickTimes() { return f().tickControl().tickTimesNanos(); }

    @Override
    public org.bukkit.ServerTickManager getServerTickManager() { return CraftServerTickManager.INSTANCE; }

    @Override
    public net.kyori.adventure.text.Component motd() { return org.domi.furnace.compat.paper.AdventureBridge.component(f().motd()); }

    /** Paper: messages.no-permission 을 &amp; 서식으로. */
    @Override
    public String getPermissionMessage() {
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacyAmpersand().serialize(permissionMessage());
    }

    @Override
    public net.kyori.adventure.text.Component permissionMessage() { return io.papermc.paper.configuration.GlobalConfiguration.get().messages.noPermission; }

    // Furnace 는 bukkit.yml spawn-limits·ticks-per 가 없고 바닐라 몹 분류 한도·주기로 스폰한다 — Paper 기본값과 같다.
    /** 서버 전체 기본 상한: furnace.properties spawn.limit.*(없으면 바닐라 값). 월드 기본값도 이걸 읽는다(Paper 의 bukkit.yml spawn-limits 자리). */
    private int baseSpawnLimit(org.domi.furnace.api.worldgen.SpawnCategory category, int vanilla) {
        var worlds = f().worlds();
        return worlds.isEmpty() ? vanilla : worlds.get(0).spawnPolicy().serverCap(category);
    }

    @Override
    public int getMonsterSpawnLimit() { return baseSpawnLimit(org.domi.furnace.api.worldgen.SpawnCategory.MONSTER, 70); }

    @Override
    public int getAnimalSpawnLimit() { return baseSpawnLimit(org.domi.furnace.api.worldgen.SpawnCategory.CREATURE, 10); }

    @Override
    public int getWaterAnimalSpawnLimit() { return baseSpawnLimit(org.domi.furnace.api.worldgen.SpawnCategory.WATER_CREATURE, 5); }

    @Override
    public int getWaterAmbientSpawnLimit() { return baseSpawnLimit(org.domi.furnace.api.worldgen.SpawnCategory.WATER_AMBIENT, 20); }

    @Override
    public int getWaterUndergroundCreatureSpawnLimit() { return baseSpawnLimit(org.domi.furnace.api.worldgen.SpawnCategory.UNDERGROUND_WATER_CREATURE, 5); }

    @Override
    public int getAmbientSpawnLimit() { return baseSpawnLimit(org.domi.furnace.api.worldgen.SpawnCategory.AMBIENT, 15); }

    private final org.bukkit.craftbukkit.ban.CraftProfileBanList profileBanList = new org.bukkit.craftbukkit.ban.CraftProfileBanList();
    private final org.bukkit.craftbukkit.ban.CraftIpBanList ipBanList = new org.bukkit.craftbukkit.ban.CraftIpBanList();

    @Override
    @Deprecated
    @SuppressWarnings("unchecked")
    public <T extends org.bukkit.BanList<?>> T getBanList(org.bukkit.BanList.Type type) {
        com.google.common.base.Preconditions.checkArgument(type != null, "BanList.Type cannot be null");
        return (T) (type == org.bukkit.BanList.Type.IP ? ipBanList : profileBanList);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <B extends org.bukkit.BanList<E>, E> B getBanList(io.papermc.paper.ban.BanListType<B> type) {
        com.google.common.base.Preconditions.checkArgument(type != null, "BanListType cannot be null");
        return (B) (type == io.papermc.paper.ban.BanListType.IP ? ipBanList : profileBanList);
    }

    @Override
    public void banIP(String address) {
        com.google.common.base.Preconditions.checkArgument(address != null && !address.isBlank(), "Address cannot be null or blank.");
        ipBanList.addBan(address, null, (java.util.Date) null, null);
    }

    @Override
    public void banIP(java.net.InetAddress address) {
        com.google.common.base.Preconditions.checkArgument(address != null, "Address cannot be null.");
        ipBanList.addBan(address, null, (java.util.Date) null, null);
    }

    @Override
    public void unbanIP(String address) {
        com.google.common.base.Preconditions.checkArgument(address != null && !address.isBlank(), "Address cannot be null or blank.");
        ipBanList.pardon(address);
    }

    @Override
    public void unbanIP(java.net.InetAddress address) {
        com.google.common.base.Preconditions.checkArgument(address != null, "Address cannot be null.");
        ipBanList.pardon(address);
    }

    @Override
    public java.util.Set<org.bukkit.OfflinePlayer> getBannedPlayers() {
        java.util.Set<org.bukkit.OfflinePlayer> out = new java.util.HashSet<>();
        for (var ban : f().access().bannedPlayers()) out.add(getOfflinePlayer(ban.uniqueId(), ban.name()));
        return out;
    }

    @Override
    public java.util.Set<String> getIPBans() {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (var ban : f().access().bannedIps()) out.add(ban.ip());
        return out;
    }

    @Override
    public java.util.Set<org.bukkit.OfflinePlayer> getWhitelistedPlayers() {
        java.util.Set<org.bukkit.OfflinePlayer> out = new java.util.LinkedHashSet<>();
        for (var p : f().access().whitelisted()) out.add(getOfflinePlayer(p.uniqueId(), p.name()));
        return out;
    }

    @Override
    public void reloadWhitelist() { f().access().reloadWhitelist(); }

    @Override
    @Deprecated
    public boolean shouldSendChatPreviews() { return false; }

    /** Paper: bukkit.yml settings.query-plugins(기본 true) — Furnace 는 bukkit.yml 이 없어 기본값. 쿼리 응답에 플러그인 목록을 싣는가. */
    public boolean getQueryPlugins() { return true; }

    /** Paper: 접속자 목록(DedicatedPlayerList). 늘 같은 shim 이다. */
    public net.minecraft.server.dedicated.DedicatedPlayerList getHandle() { return DedicatedServer.INSTANCE.getPlayerList(); }

    // Furnace 는 bukkit.yml 이 없어 settings.* 는 Paper 기본값이다.
    @Override
    public String getUpdateFolder() { return f().pluginUpdateFolder(); }

    @Override
    public java.io.File getUpdateFolderFile() { return new java.io.File(getPluginsFolder(), getUpdateFolder()); }

    @Override
    public org.bukkit.packs.ResourcePack getServerResourcePack() {
        var p = settings().resourcePack();
        if (p == null || p.url() == null || p.url().isEmpty()) return null;
        // 바닐라 DedicatedServer.getServerResourcePack: 번호는 주소의 이름 기반 UUID
        var info = new net.minecraft.server.MinecraftServer.ServerResourcePackInfo(
                java.util.UUID.nameUUIDFromBytes(p.url().getBytes(java.nio.charset.StandardCharsets.UTF_8)), p.url(), p.hash(), p.required(),
                p.prompt() == null ? null : org.bukkit.craftbukkit.util.CraftChatMessage.fromJSONOrNull(p.prompt()));
        return new org.bukkit.craftbukkit.packs.CraftResourcePack(info);
    }

    @Override
    public org.bukkit.command.CommandSender createCommandSender(java.util.function.Consumer<? super net.kyori.adventure.text.Component> feedback) {
        com.google.common.base.Preconditions.checkArgument(feedback != null, "feedback must not be null");
        return new io.papermc.paper.commands.FeedbackForwardingSender(feedback, this);
    }

    @Override
    public void reloadData() { org.domi.furnace.compat.nms.NmsChunks.bridge().reloadData(); }

    /**
     * Paper CraftServer.reload: 설정 → 데이터 팩 → 플러그인 전체 → ServerLoadEvent(RELOAD). Furnace 는 전역 스레드의 다음 차례에 돌고 기다리지 않는다
     * (부른 플러그인도 다시 읽히므로 그 코드가 스택에 있는 동안 바꾸지 않는다 — 다른 점은 user-todo 2026-12-18-plugin-reload).
     */
    @Override
    public void reload() {
        reloadCount++;
        f().reload().thenRun(() -> org.spigotmc.SpigotConfig.sendNamespaced = f().sendNamespacedCommands()).exceptionally(t -> {
            LOG.log(java.util.logging.Level.SEVERE, CompatLang.t("compat.reload-failed"), t);
            return null;
        });
    }

    @Override
    public void updateResources() { org.domi.furnace.compat.nms.NmsChunks.bridge().updateResources(); }

    // ---- commands.yml (Paper CraftServer.commandsConfiguration)

    private static final String DEFAULT_COMMANDS_YML = """
            # This is the commands configuration file for Bukkit.
            # For documentation on the options, see:
            #   https://bukkit.fandom.com/wiki/Commands.yml

            command-block-overrides: []
            ignore-vanilla-permissions: false
            aliases:
              icanhasbukkit:
              - version $1-
            """;
    private volatile org.bukkit.configuration.file.YamlConfiguration commandsConfiguration;

    /** Paper: 서버 폴더의 commands.yml. */
    public java.io.File getCommandsConfigFile() { return org.domi.furnace.compat.paper.CustomPermissions.file("commands.yml"); }

    private org.bukkit.configuration.file.YamlConfiguration commandsConfiguration() {
        var c = commandsConfiguration;
        if (c == null) {
            synchronized (this) {
                c = commandsConfiguration;
                if (c == null) {
                    java.io.File file = getCommandsConfigFile();
                    if (!file.exists()) {   // Paper(Main)는 처음 켜질 때 기본 파일을 만든다
                        try {
                            java.nio.file.Files.writeString(file.toPath(), DEFAULT_COMMANDS_YML);
                        } catch (java.io.IOException ignored) {
                            // 쓸 수 없으면 아래에서 기본값을 메모리에서 쓴다
                        }
                    }
                    c = file.exists() ? org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file) : new org.bukkit.configuration.file.YamlConfiguration();
                    commandsConfiguration = c;
                }
            }
        }
        return c;
    }

    @Override
    public java.util.Map<String, String[]> getCommandAliases() {
        org.bukkit.configuration.ConfigurationSection section = commandsConfiguration().getConfigurationSection("aliases");
        java.util.Map<String, String[]> result = new java.util.LinkedHashMap<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                java.util.List<String> commands;
                if (section.isList(key)) {
                    commands = section.getStringList(key);
                } else {
                    commands = com.google.common.collect.ImmutableList.of(section.getString(key));
                }
                result.put(key, commands.toArray(new String[0]));
            }
        }
        return result;
    }

    @Override
    public boolean reloadCommandAliases() {
        java.util.Set<String> removedAliasCommands = getCommandAliases().keySet().stream()
                .map(key -> key.toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.toSet());
        getCommandMap().getKnownCommands().keySet().removeIf(removedAliasCommands::contains);
        try {
            commandsConfiguration().load(getCommandsConfigFile());
        } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException ex) {
            getLogger().log(java.util.logging.Level.SEVERE, "Could not load " + getCommandsConfigFile(), ex);
            return false;
        }
        getCommandMap().registerServerAliases();
        return true;
    }

    @Override
    public org.bukkit.loot.LootTable getLootTable(org.bukkit.NamespacedKey key) {
        com.google.common.base.Preconditions.checkArgument(key != null, "NamespacedKey key cannot be null");
        return org.domi.furnace.compat.nms.NmsChunks.bridge().lootTableExists(key.toString()) ? CraftLootTable.ofKey(key) : null;
    }

    /** Paper CraftServer#selectEntities: 보내는 쪽의 자리로 선택자를 읽어 푼다(뒤에 남는 글이 있으면 오류). 몸통은 CompatSelectors(익명 클래스가 CraftServer$N 번호를 밀지 않게). */
    @Override
    public java.util.List<org.bukkit.entity.Entity> selectEntities(org.bukkit.command.CommandSender sender, String selector) {
        return org.domi.furnace.compat.paper.CompatSelectors.select(sender, selector);
    }

    private final io.papermc.paper.potion.PaperPotionBrewer potionBrewer = new io.papermc.paper.potion.PaperPotionBrewer();

    @Override
    public io.papermc.paper.potion.PaperPotionBrewer getPotionBrewer() { return potionBrewer; }

    private com.destroystokyo.paper.entity.ai.MobGoals mobGoals = new com.destroystokyo.paper.entity.ai.PaperMobGoals();

    @Override
    public com.destroystokyo.paper.entity.ai.MobGoals getMobGoals() { return mobGoals; }

    @Override
    public org.bukkit.craftbukkit.entity.CraftEntityFactory getEntityFactory() { return org.bukkit.craftbukkit.entity.CraftEntityFactory.instance(); }

    @Override
    public String getShutdownMessage() { return org.bukkit.ChatColor.translateAlternateColorCodes('&', f().serverMessages().shutdown()); }

    @Override
    public net.kyori.adventure.text.Component shutdownMessage() {
        String message = getShutdownMessage();
        return message != null ? net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(message) : null;
    }

    @Override
    public long getConnectionThrottle() { return f().connectionThrottleMillis(); }

    private static boolean validForLimits(org.bukkit.entity.SpawnCategory c) { return c != org.bukkit.entity.SpawnCategory.MISC; }

    @Override
    public int getSpawnLimit(org.bukkit.entity.SpawnCategory spawnCategory) {
        com.google.common.base.Preconditions.checkArgument(spawnCategory != null, "SpawnCategory cannot be null");
        com.google.common.base.Preconditions.checkArgument(validForLimits(spawnCategory), "SpawnCategory.%s are not supported", spawnCategory);
        return switch (spawnCategory) {
            case MONSTER -> getMonsterSpawnLimit();
            case ANIMAL -> getAnimalSpawnLimit();
            case WATER_ANIMAL -> getWaterAnimalSpawnLimit();
            case WATER_AMBIENT -> getWaterAmbientSpawnLimit();
            case WATER_UNDERGROUND_CREATURE -> getWaterUndergroundCreatureSpawnLimit();
            case AXOLOTL -> baseSpawnLimit(org.domi.furnace.api.worldgen.SpawnCategory.AXOLOTLS, 5);
            default -> getAmbientSpawnLimit();
        };
    }

    /** Paper: {@link #getSpawnLimit} 에서 검사를 뺀 것 — 한도가 없는 종류(MISC)는 -1. */
    public int getSpawnLimitUnsafe(org.bukkit.entity.SpawnCategory spawnCategory) { return validForLimits(spawnCategory) ? getSpawnLimit(spawnCategory) : -1; }

    @Override
    public int getTicksPerSpawns(org.bukkit.entity.SpawnCategory spawnCategory) {
        com.google.common.base.Preconditions.checkArgument(spawnCategory != null, "SpawnCategory cannot be null");
        com.google.common.base.Preconditions.checkArgument(validForLimits(spawnCategory), "SpawnCategory.%s are not supported", spawnCategory);
        return switch (spawnCategory) {
            case ANIMAL -> getTicksPerAnimalSpawns();
            case MONSTER -> getTicksPerMonsterSpawns();
            case WATER_ANIMAL -> getTicksPerWaterSpawns();
            case WATER_AMBIENT -> getTicksPerWaterAmbientSpawns();
            case WATER_UNDERGROUND_CREATURE -> getTicksPerWaterUndergroundCreatureSpawns();
            case AXOLOTL -> 1;
            default -> getTicksPerAmbientSpawns();
        };
    }

    @Override
    public boolean suggestPlayerNamesWhenNullTabCompletions() {
        return io.papermc.paper.configuration.GlobalConfiguration.get().commands.suggestPlayerNamesWhenNullTabCompletions;
    }

    @Override
    public int getTicksPerAnimalSpawns() { return 400; }

    @Override
    public int getTicksPerMonsterSpawns() { return 1; }

    @Override
    public int getTicksPerWaterSpawns() { return 1; }

    @Override
    public int getTicksPerWaterAmbientSpawns() { return 1; }

    @Override
    public int getTicksPerWaterUndergroundCreatureSpawns() { return 1; }

    @Override
    public int getTicksPerAmbientSpawns() { return 1; }

    // ---- 이름 키로 월드 찾기·지역 소유

    /** Paper: 그 차원 키의 레벨이 없으면 null. */
    @Override
    public World getWorld(net.kyori.adventure.key.Key worldKey) {
        var w = f().world(worldKey.asString());
        return w == null || !Compat.worldVisible(w.dimension()) ? null : Compat.world(w);
    }

    /** Folia TickThread.isTickThreadFor(레벨, 청크, 반경): 반경 안 청크를 모두 이 스레드가 가졌는가. */
    private static boolean owns(World world, int chunkX, int chunkZ, int radius) {
        var w = ((CraftWorld) world).furnaceHandle();
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        for (int x = chunkX - radius; x <= chunkX + radius; x++) {
            for (int z = chunkZ - radius; z <= chunkZ + radius; z++) if (!b.ownsChunk(w, x, z)) return false;
        }
        return true;
    }

    @Override
    public boolean isOwnedByCurrentRegion(org.bukkit.Location location) { return owns(location.getWorld(), location.getBlockX() >> 4, location.getBlockZ() >> 4, 0); }

    @Override
    public boolean isOwnedByCurrentRegion(org.bukkit.Location location, int squareRadiusChunks) {
        return owns(location.getWorld(), location.getBlockX() >> 4, location.getBlockZ() >> 4, squareRadiusChunks);
    }

    @Override
    public boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ) { return owns(world, chunkX, chunkZ, 0); }

    @Override
    public boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ, int squareRadiusChunks) { return owns(world, chunkX, chunkZ, squareRadiusChunks); }

    @Override
    public boolean isOwnedByCurrentRegion(World world, io.papermc.paper.math.Position position) { return owns(world, position.blockX() >> 4, position.blockZ() >> 4, 0); }

    @Override
    public boolean isOwnedByCurrentRegion(World world, io.papermc.paper.math.Position position, int squareRadiusChunks) {
        return owns(world, position.blockX() >> 4, position.blockZ() >> 4, squareRadiusChunks);
    }

    @Override
    public boolean isOwnedByCurrentRegion(World world, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ) {
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) if (!owns(world, x, z, 0)) return false;
        }
        return true;
    }

    @Override
    public int getPauseWhenEmptyTime() { return CompatInternals.get().pauseWhenEmptySeconds(); }

    @Override
    public void setPauseWhenEmptyTime(int seconds) { CompatInternals.get().setPauseWhenEmptySeconds(seconds); }

    @Override
    public boolean isPaused() { return CompatInternals.get().paused(); }

    @Override
    public void allowPausing(org.bukkit.plugin.Plugin plugin, boolean value) {
        CompatInternals.get().allowPausing(plugin.getName(), plugin::isEnabled, value);
    }

    /** Folia TickThread.isTickThreadFor(엔티티): 그 엔티티를 가진 region 스레드인가. */
    @Override
    public boolean isOwnedByCurrentRegion(org.bukkit.entity.Entity entity) {
        return ((org.bukkit.craftbukkit.entity.CraftEntity) entity).furnaceHandle().isOwnedByCurrentThread();
    }

    private final CraftServerLinks serverLinks = new CraftServerLinks();

    @Override
    public org.bukkit.ServerLinks getServerLinks() { return serverLinks; }

    @Override
    public org.bukkit.advancement.Advancement getAdvancement(org.bukkit.NamespacedKey key) {
        com.google.common.base.Preconditions.checkArgument(key != null, "NamespacedKey key cannot be null");
        return org.bukkit.craftbukkit.advancement.CraftAdvancement.of(key.toString());
    }

    @Override
    public java.util.Iterator<org.bukkit.advancement.Advancement> advancementIterator() {
        return com.google.common.collect.Iterators.unmodifiableIterator(com.google.common.collect.Iterators.transform(
                Compat.furnace().advancements().keys().iterator(), key -> org.bukkit.craftbukkit.advancement.CraftAdvancement.of(key)));
    }

    @Override
    @Deprecated
    public org.bukkit.craftbukkit.map.CraftMapView getMap(int id) {
        var info = org.domi.furnace.compat.nms.NmsChunks.bridge().mapInfo(id);
        if (info == null) return null;
        var data = net.minecraft.world.level.saveddata.maps.MapItemSavedData.furnaceOf(id, info);
        return data == null ? null : data.mapView;
    }

    @Override
    public org.bukkit.craftbukkit.map.CraftMapView createMap(org.bukkit.World world) {
        com.google.common.base.Preconditions.checkArgument(world != null, "World cannot be null");
        var spawn = world.getSpawnLocation();
        int id = org.domi.furnace.compat.nms.NmsChunks.bridge().mapCreate(world.getKey().toString(), spawn.getBlockX(), spawn.getBlockZ(), (byte) 3, false, false);
        return getMap(id);
    }

    // ---- 탐험 지도(Paper CraftServer#createExplorerMap)

    @Override
    @Deprecated
    public org.bukkit.inventory.ItemStack createExplorerMap(org.bukkit.World world, org.bukkit.Location location, org.bukkit.StructureType structureType) {
        return createExplorerMap(world, location, structureType, 100, true);
    }

    @Override
    @Deprecated
    public org.bukkit.inventory.ItemStack createExplorerMap(org.bukkit.World world, org.bukkit.Location location, org.bukkit.StructureType structureType, int radius,
                                                            boolean findUnexplored) {
        com.google.common.base.Preconditions.checkArgument(world != null, "World cannot be null");
        com.google.common.base.Preconditions.checkArgument(structureType != null, "StructureType cannot be null");
        com.google.common.base.Preconditions.checkArgument(structureType.getMapIcon() != null, "Cannot create explorer maps for StructureType %s", structureType.getName());
        org.bukkit.Location structurePosition = world.locateNearestStructure(location, structureType, radius, findUnexplored);
        if (structurePosition == null) throw new IllegalStateException("Could not find a structure for " + structureType);
        return explorerMap(world, structurePosition, structureType.getMapIcon());
    }

    @Override
    public org.bukkit.inventory.ItemStack createExplorerMap(org.bukkit.World world, org.bukkit.Location location, org.bukkit.generator.structure.StructureType structureType,
                                                            org.bukkit.map.MapCursor.Type mapIcon, int radius, boolean findUnexplored) {
        com.google.common.base.Preconditions.checkArgument(world != null, "World cannot be null");
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(structureType != null, "StructureType cannot be null");
        com.google.common.base.Preconditions.checkArgument(mapIcon != null, "mapIcon cannot be null");
        org.bukkit.util.StructureSearchResult result = world.locateNearestStructure(location, structureType, radius, findUnexplored);
        if (result == null) return null;
        return explorerMap(world, result.getLocation(), mapIcon);
    }

    /** MapItem.create(NORMAL 배율, 위치·무제한 추적) → 바이옴 미리보기 → "+" 표식. */
    private static org.bukkit.inventory.ItemStack explorerMap(org.bukkit.World world, org.bukkit.Location at, org.bukkit.map.MapCursor.Type icon) {
        var stack = ((org.bukkit.craftbukkit.CraftWorld) world).furnaceHandle().createExplorerMapNow(at.getBlockX(), at.getBlockZ(),
                org.bukkit.map.MapView.Scale.NORMAL.getValue(), icon.getKey().getKey());
        return org.domi.furnace.compat.paper.CompatItems.copyOf(stack);
    }

    // ------------------------------------------------------------------ 레시피

    private static org.domi.furnace.api.recipe.RecipeRegistry recipes() { return org.domi.furnace.compat.paper.Compat.furnace().recipes(); }

    @Override
    public void updateRecipes() { recipes().resend(); }

    @Override
    public boolean addRecipe(org.bukkit.inventory.Recipe recipe) { return addRecipe(recipe, true); }

    @Override
    public boolean addRecipe(org.bukkit.inventory.Recipe recipe, boolean resendRecipes) {
        org.bukkit.craftbukkit.inventory.CraftRecipe toAdd;
        if (recipe instanceof org.bukkit.craftbukkit.inventory.CraftRecipe craft) toAdd = craft;
        else if (recipe instanceof org.bukkit.inventory.ShapedRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftShapedRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.ShapelessRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftShapelessRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.FurnaceRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftFurnaceRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.BlastingRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftBlastingRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.CampfireRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftCampfireRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.SmokingRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftSmokingRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.StonecuttingRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftStonecuttingRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.SmithingTransformRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftSmithingTransformRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.SmithingTrimRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftSmithingTrimRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.TransmuteRecipe r) toAdd = org.bukkit.craftbukkit.inventory.CraftTransmuteRecipe.fromBukkitRecipe(r);
        else if (recipe instanceof org.bukkit.inventory.ComplexRecipe) throw new UnsupportedOperationException("Cannot add custom complex recipe");
        else return false;
        toAdd.addToCraftingManager();
        return true;
    }

    @Override
    public List<org.bukkit.inventory.Recipe> getRecipesFor(org.bukkit.inventory.ItemStack result) {
        com.google.common.base.Preconditions.checkArgument(result != null, "ItemStack cannot be null");
        List<org.bukkit.inventory.Recipe> out = new ArrayList<>();
        var registry = recipes();
        // 결과 종류가 다르면 isSimilar 가 거짓이다 — Bukkit 레시피를 만들기 전에 거른다(옛 이름 Material 은 거르지 않는다)
        String type = result.getType().isLegacy() ? null : result.getType().getKey().toString();
        for (String key : registry.keys()) {
            var r = registry.get(key);
            if (r.isEmpty() || r.get() instanceof org.domi.furnace.api.recipe.Recipe.Special) continue;
            var made = r.get().result();
            if (type != null && !made.isEmpty() && !made.type().equals(type)) continue;
            org.bukkit.inventory.Recipe b = org.domi.furnace.compat.paper.CompatRecipes.toBukkit(key, r.get());
            if (b != null && b.getResult().isSimilar(result)) out.add(b);
        }
        return out;
    }

    @Override
    public org.bukkit.inventory.Recipe getRecipe(org.bukkit.NamespacedKey recipeKey) {
        com.google.common.base.Preconditions.checkArgument(recipeKey != null, "recipeKey cannot be null");
        return recipes().get(recipeKey.toString()).map(r -> org.domi.furnace.compat.paper.CompatRecipes.toBukkit(recipeKey.toString(), r)).orElse(null);
    }

    /** Paper getNMSRecipe 의 인자 검사 — 칸은 정확히 9개. */
    private static List<org.domi.furnace.api.item.ItemStack> matrix(org.bukkit.inventory.ItemStack[] craftingMatrix, World world) {
        com.google.common.base.Preconditions.checkArgument(craftingMatrix != null, "craftingMatrix must not be null");
        com.google.common.base.Preconditions.checkArgument(craftingMatrix.length == 9, "craftingMatrix must be an array of length 9");
        com.google.common.base.Preconditions.checkArgument(world != null, "world must not be null");
        List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>(9);
        for (org.bukkit.inventory.ItemStack s : craftingMatrix) out.add(org.domi.furnace.compat.paper.CompatItems.toFurnace(s));
        return out;
    }

    @Override
    public org.bukkit.inventory.Recipe getCraftingRecipe(org.bukkit.inventory.ItemStack[] craftingMatrix, World world) {
        return recipes().findCrafting(matrix(craftingMatrix, world))
                .map(m -> org.domi.furnace.compat.paper.CompatRecipes.toBukkit(m.key(), m.recipe())).orElse(null);
    }

    @Override
    public org.bukkit.inventory.ItemStack craftItem(org.bukkit.inventory.ItemStack[] craftingMatrix, World world, org.bukkit.entity.Player player) {
        return craftItemResult(craftingMatrix, world, player).getResult();
    }

    @Override
    public org.bukkit.inventory.ItemStack craftItem(org.bukkit.inventory.ItemStack[] craftingMatrix, World world) {
        return craftItemResult(craftingMatrix, world).getResult();
    }

    @Override
    public org.bukkit.inventory.ItemCraftResult craftItemResult(org.bukkit.inventory.ItemStack[] craftingMatrix, World world, org.bukkit.entity.Player player) {
        com.google.common.base.Preconditions.checkArgument(world != null, "world cannot be null");
        com.google.common.base.Preconditions.checkArgument(player != null, "player cannot be null");
        org.bukkit.craftbukkit.entity.CraftPlayer cp = (org.bukkit.craftbukkit.entity.CraftPlayer) player;
        List<org.domi.furnace.api.item.ItemStack> grid = matrix(craftingMatrix, world);
        var found = recipes().findCrafting(grid);
        org.domi.furnace.api.item.ItemStack assembled = found.map(m -> m.result()).orElse(org.domi.furnace.api.item.ItemStack.EMPTY);
        // Paper callPreCraftEvent: 맞은 레시피가 없어도 부르고, 처리기가 결과 칸에 둔 값이 결과가 된다
        org.bukkit.inventory.Recipe recipe = found.map(m -> org.domi.furnace.compat.paper.CompatRecipes.toBukkit(m.key(), m.recipe())).orElse(null);
        var view = org.domi.furnace.compat.paper.CompatInventories.craftingView(cp, grid, recipe, assembled);
        var inventory = (org.bukkit.craftbukkit.inventory.CraftInventoryCrafting) view.getTopInventory();
        getPluginManager().callEvent(new org.bukkit.event.inventory.PrepareItemCraftEvent(inventory, view,
                found.isPresent() && "minecraft:repair_item".equals(found.get().key())));
        return createItemCraftResult(org.domi.furnace.compat.paper.CompatItems.copyOf(inventory.readSlot(0)), craftingMatrix, found);
    }

    @Override
    public org.bukkit.inventory.ItemCraftResult craftItemResult(org.bukkit.inventory.ItemStack[] craftingMatrix, World world) {
        com.google.common.base.Preconditions.checkArgument(world != null, "world must not be null");
        var found = recipes().findCrafting(matrix(craftingMatrix, world));
        return createItemCraftResult(org.domi.furnace.compat.paper.CompatItems.copyOf(found.map(m -> m.result()).orElse(org.domi.furnace.api.item.ItemStack.EMPTY)),
                craftingMatrix, found);
    }

    private static boolean emptyStack(org.bukkit.inventory.ItemStack s) { return s == null || s.getType().isAir() || s.getAmount() <= 0; }

    /**
     * Paper createItemCraftResult: 칸마다 하나씩 쓰고(removeItem 1), 남는 아이템(getRemainingItemsFor, 맞춘 입력의 칸 순서 그대로 칸 번호에 쓴다)을
     * 빈 칸이면 그 자리에, 같은 아이템이면 겹쳐서, 아니면 넘침으로 둔다. 맞는 레시피가 없으면 바닐라 getRemainingItemsFor 가 입력 칸 자신을 돌려주므로
     * 같은 스택 객체가 남는 아이템이 된다(그 동작도 그대로).
     */
    private static org.bukkit.inventory.ItemCraftResult createItemCraftResult(org.bukkit.inventory.ItemStack result, org.bukkit.inventory.ItemStack[] craftingMatrix,
            java.util.Optional<org.domi.furnace.api.recipe.RecipeRegistry.CraftMatch> found) {
        var out = new org.bukkit.craftbukkit.inventory.CraftItemCraftResult(result);
        org.bukkit.inventory.ItemStack[] slots = new org.bukkit.inventory.ItemStack[9];
        for (int i = 0; i < 9; i++) slots[i] = emptyStack(craftingMatrix[i]) ? new org.bukkit.inventory.ItemStack(org.bukkit.Material.AIR) : craftingMatrix[i].clone();
        List<org.bukkit.inventory.ItemStack> remaining = new ArrayList<>();
        if (found.isPresent()) {
            for (var r : found.get().remaining()) remaining.add(org.domi.furnace.compat.paper.CompatItems.copyOf(r));
        } else {
            // 맞춘 입력: 앞뒤 빈 줄·열을 자른 칸들(같은 스택 객체)
            int minX = 3, maxX = -1, minY = 3, maxY = -1;
            for (int y = 0; y < 3; y++) for (int x = 0; x < 3; x++) {
                if (emptyStack(slots[x + y * 3])) continue;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
            for (int y = minY; y <= maxY; y++) for (int x = minX; x <= maxX; x++) remaining.add(slots[x + y * 3]);
        }
        for (int i = 0; i < remaining.size(); i++) {
            org.bukkit.inventory.ItemStack item = slots[i];
            org.bukkit.inventory.ItemStack rest = remaining.get(i);
            if (!emptyStack(item)) item.setAmount(item.getAmount() - 1);
            if (emptyStack(rest)) continue;
            if (emptyStack(item)) slots[i] = rest;
            else if (item.isSimilar(rest)) {
                rest.setAmount(rest.getAmount() + item.getAmount());
                slots[i] = rest;
            } else out.getOverflowItems().add(rest.clone());
        }
        for (int i = 0; i < 9; i++) out.setResultMatrix(i, emptyStack(slots[i]) ? null : slots[i].clone());
        return out;
    }

    @Override
    public java.util.Iterator<org.bukkit.inventory.Recipe> recipeIterator() { return new org.bukkit.craftbukkit.inventory.RecipeIterator(); }

    @Override
    public void clearRecipes() { recipes().clear(); }

    @Override
    public void resetRecipes() { recipes().reset(); }

    @Override
    public boolean removeRecipe(org.bukkit.NamespacedKey key) { return removeRecipe(key, true); }

    @Override
    public boolean removeRecipe(org.bukkit.NamespacedKey key, boolean resendRecipes) {
        com.google.common.base.Preconditions.checkArgument(key != null, "recipeKey cannot be null");
        return recipes().remove(key.toString());
    }

    @Override
    public org.bukkit.inventory.Merchant createMerchant() { return createMerchant((net.kyori.adventure.text.Component) null); }

    /** Paper: 재시작 스크립트가 없으면 spigot().restart() 와 같이 알리고 끝낸다. */
    @Override
    public void restart() { spigot().restart(); }
}
