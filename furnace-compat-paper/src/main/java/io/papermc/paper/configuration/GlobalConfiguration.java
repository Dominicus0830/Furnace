package io.papermc.paper.configuration;

import io.papermc.paper.configuration.type.number.DoubleOr;
import io.papermc.paper.configuration.type.number.IntOr;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.kyori.adventure.text.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import org.domi.furnace.compat.CompatInternals;

/**
 * Paper 전역 설정({@code GlobalConfiguration.get()}). Furnace 는 Paper 설정 파일을 읽지 않는다 — 구역 구조·기본값은 Paper 1.21.1 jar 의 필드 초기화 그대로이고
 * (대조 2026-12-05), 서버 설정에 같은 뜻의 값이 있는 칸만 서버 값으로 채운다:
 * <ul>
 *   <li>{@code proxies.velocity.enabled·secret}: furnace.properties velocity-secret(빈 값이면 꺼짐)</li>
 *   <li>{@code proxies.proxyProtocol}: furnace.properties proxy-protocol</li>
 *   <li>{@code itemValidation.displayName·loreLine·book.page·book.author}: furnace.properties limits.item.* — Furnace 기본은 제한 없음(바닐라)이라
 *       0 이면 {@link Integer#MAX_VALUE}. {@code book.title} 은 서버에 그런 제한이 없어 늘 MAX_VALUE.</li>
 *   <li>{@code itemValidation.bookSize}: limits.book.*(0 이면 disabled). {@code spamLimiter.tabSpamLimit·recipeSpamLimit}: limits.tab-spam·recipe-spam</li>
 *   <li>{@code spark.enabled}: Furnace 는 spark 를 내장하지 않아 거짓.</li>
 * </ul>
 * <p>글 칸(Component)은 Paper 기본값과 같은 글을 JSON 으로 만든다. Adventure 는 쓰는 플러그인이 있을 때만 서버에 붙으므로, 없으면 그 칸은 null 이다
 * (그때는 어떤 플러그인도 Component 를 다룰 수 없다).
 * <p>Paper 는 구역 필드를 설정 읽기(configurate)가 채우지만 여기서는 선언과 함께 만든다. 설정 읽기 뒤처리({@code postProcess})는 두지 않았다.
 */
public class GlobalConfiguration extends ConfigurationPart {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(GlobalConfiguration.class);
    static final int CURRENT_VERSION = 29;
    private static GlobalConfiguration instance;
    public static boolean isFirstStart = false;

    public ChunkLoadingBasic chunkLoadingBasic = new ChunkLoadingBasic();
    public ChunkLoadingAdvanced chunkLoadingAdvanced = new ChunkLoadingAdvanced();
    public int version = CURRENT_VERSION;
    public Messages messages = new Messages();
    public Spark spark = new Spark();
    public Timings timings = new Timings();
    public Proxies proxies = new Proxies();
    public Console console = new Console();
    public Watchdog watchdog = new Watchdog();
    public SpamLimiter spamLimiter = new SpamLimiter();
    public UnsupportedSettings unsupportedSettings = new UnsupportedSettings();
    public Commands commands = new Commands();
    public Logging logging = new Logging();
    public Scoreboards scoreboards = new Scoreboards();
    public ChunkSystem chunkSystem = new ChunkSystem();
    public ItemValidation itemValidation = new ItemValidation();
    public PacketLimiter packetLimiter = new PacketLimiter();
    public Collisions collisions = new Collisions();
    public PlayerAutoSave playerAutoSave = new PlayerAutoSave();
    public Misc misc = new Misc();
    public BlockUpdates blockUpdates = new BlockUpdates();

    public GlobalConfiguration() {}

    /** Paper: 기동 때 읽은 설정. Furnace: {@link #set} 하지 않았으면 처음 부를 때 서버 설정으로 한 번 만든 값. */
    public static GlobalConfiguration get() {
        GlobalConfiguration c = instance;
        return c != null ? c : FurnaceValues.VALUE;
    }

    static void set(GlobalConfiguration c) { instance = c; }

    /** 호환 모듈 전용: 서버 설정을 비춘 새 값(서버가 없으면 Furnace 기본 설정의 값). */
    public static GlobalConfiguration furnaceCurrent() {
        var f = org.domi.furnace.api.Furnace.serverOrNull();
        var g = f == null ? org.domi.furnace.api.internal.Internals.ServerGlobals.DEFAULT : CompatInternals.get().serverGlobals();
        GlobalConfiguration c = new GlobalConfiguration();
        c.proxies.velocity.secret = g.velocitySecret();
        c.proxies.velocity.enabled = !g.velocitySecret().isEmpty();
        c.proxies.proxyProtocol = g.proxyProtocol();
        c.itemValidation.displayName = limit(g.displayNameLength());
        c.itemValidation.loreLine = limit(g.loreLineLength());
        c.itemValidation.book.page = limit(g.bookPageLength());
        c.itemValidation.book.author = limit(g.bookAuthorLength());
        c.itemValidation.book.title = Integer.MAX_VALUE;
        c.itemValidation.bookSize.pageMax = g.bookSizeBytes() > 0 ? new IntOr.Disabled(OptionalInt.of(g.bookSizeBytes())) : IntOr.Disabled.DISABLED;
        c.itemValidation.bookSize.totalMultiplier = g.bookTotalPercent() / 100.0;
        c.spamLimiter.tabSpamLimit = g.tabSpam();
        c.spamLimiter.recipeSpamLimit = g.recipeSpam();
        c.spark.enabled = false;
        if (f != null) {
            var values = CompatInternals.of(f).paperSettings();
            c.unsupportedSettings.allowPistonDuplication = flag(values, "unsupported-settings.allow-piston-duplication", false);
            c.itemValidation.resolveSelectorsInBooks = flag(values, "item-validation.resolve-selectors-in-books", false);
            c.blockUpdates.disableNoteblockUpdates = flag(values, "block-updates.disable-noteblock-updates", false);
            c.blockUpdates.disableTripwireUpdates = flag(values, "block-updates.disable-tripwire-updates", false);
            c.blockUpdates.disableChorusPlantUpdates = flag(values, "block-updates.disable-chorus-plant-updates", false);
            c.blockUpdates.disableMushroomBlockUpdates = flag(values, "block-updates.disable-mushroom-block-updates", false);
            c.misc.maxJoinsPerTick = Integer.parseInt(values.getOrDefault("misc.max-joins-per-tick", "5"));
            c.messages.noPermission = configured(values, "messages.no-permission", c.messages.noPermission);
            c.messages.kick.authenticationServersDown = configured(values, "messages.kick.authentication-servers-down", c.messages.kick.authenticationServersDown);
            c.messages.kick.connectionThrottle = configured(values, "messages.kick.connection-throttle", c.messages.kick.connectionThrottle);
            c.messages.kick.flyingPlayer = configured(values, "messages.kick.flying-player", c.messages.kick.flyingPlayer);
            c.messages.kick.flyingVehicle = configured(values, "messages.kick.flying-vehicle", c.messages.kick.flyingVehicle);
            c.messages.useDisplayNameInQuitMessage = flag(values, "messages.use-display-name-in-quit-message", true);
        }
        return c;
    }

    private static boolean flag(java.util.Map<String, String> values, String key, boolean def) {
        String v = values.get(key);
        return v == null ? def : Boolean.parseBoolean(v);
    }

    /** 설정에 적은 문구(& 색 코드)가 있으면 그것, 없으면 Paper 기본 Component. */
    private static Component configured(java.util.Map<String, String> values, String key, Component def) {
        String raw = values.getOrDefault(key, "");
        if (raw.isEmpty() || def == null) return def;
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacyAmpersand().deserialize(raw.replace("\\n", "\n"));
    }

    private static int limit(int furnaceLength) { return furnaceLength > 0 ? furnaceLength : Integer.MAX_VALUE; }

    /** Paper 기본 글과 같은 Component(JSON). Adventure 가 없으면 null. */
    private static Component text(String json) {
        try {
            Class.forName("net.kyori.adventure.text.serializer.gson.GsonComponentSerializer", false, GlobalConfiguration.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError noAdventure) {
            return null;
        }
        return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(json);
    }

    private static final class FurnaceValues {
        static final GlobalConfiguration VALUE = furnaceCurrent();
    }

    public class ChunkLoadingBasic extends ConfigurationPart {
        public double playerMaxChunkSendRate = 75.0;
        public double playerMaxChunkLoadRate = 100.0;
        public double playerMaxChunkGenerateRate = -1.0;
    }

    public class ChunkLoadingAdvanced extends ConfigurationPart {
        public boolean autoConfigSendDistance = true;
        public int playerMaxConcurrentChunkLoads = 0;
        public int playerMaxConcurrentChunkGenerates = 0;
    }

    public class Messages extends ConfigurationPart {
        public Kick kick = new Kick();
        public Component noPermission = text("{\"text\":\"I'm sorry, but you do not have permission to perform this command. Please contact the server"
                + " administrators if you believe that this is in error.\",\"color\":\"red\"}");
        public boolean useDisplayNameInQuitMessage = false;

        public class Kick extends ConfigurationPart {
            public Component authenticationServersDown = text("{\"translate\":\"multiplayer.disconnect.authservers_down\"}");
            public Component connectionThrottle = text("{\"text\":\"Connection throttled! Please wait before reconnecting.\"}");
            public Component flyingPlayer = text("{\"translate\":\"multiplayer.disconnect.flying\"}");
            public Component flyingVehicle = text("{\"translate\":\"multiplayer.disconnect.flying\"}");
        }
    }

    public class Spark extends ConfigurationPart {
        public boolean enabled = true;
        public boolean enableImmediately = false;
    }

    public class Timings extends ConfigurationPart {
        public boolean enabled = false;
        public boolean verbose = true;
        public String url = "https://timings.aikar.co/";
        public boolean serverNamePrivacy = false;
        public List<String> hiddenConfigEntries = List.of("database", "proxies.velocity.secret");
        public int historyInterval = 300;
        public int historyLength = 3600;
        public String serverName = "Unknown Server";
    }

    public class Proxies extends ConfigurationPart {
        public BungeeCord bungeeCord = new BungeeCord();
        public Velocity velocity = new Velocity();
        public boolean proxyProtocol = false;

        /** Paper 그대로: 서버가 오프라인이어도 앞단 프록시(BungeeCord·Velocity)가 정품 인증을 하면 참. */
        public boolean isProxyOnlineMode() {
            return org.bukkit.Bukkit.getOnlineMode() || org.spigotmc.SpigotConfig.bungee && bungeeCord.onlineMode || velocity.enabled && velocity.onlineMode;
        }

        public class BungeeCord extends ConfigurationPart {
            public boolean onlineMode = true;
        }

        public class Velocity extends ConfigurationPart {
            public boolean enabled = false;
            public boolean onlineMode = true;
            public String secret = "";
        }
    }

    public class Console extends ConfigurationPart {
        public boolean enableBrigadierHighlighting = true;
        public boolean enableBrigadierCompletions = true;
        public boolean hasAllPermissions = false;
    }

    public class Watchdog extends ConfigurationPart {
        public int earlyWarningEvery = 5000;
        public int earlyWarningDelay = 10000;
    }

    public class SpamLimiter extends ConfigurationPart {
        public int tabSpamIncrement = 1;
        public int tabSpamLimit = 500;
        public int recipeSpamIncrement = 1;
        public int recipeSpamLimit = 20;
        public int incomingPacketThreshold = 300;
    }

    public class UnsupportedSettings extends ConfigurationPart {
        public boolean allowTripwireDisarmingExploits = false;
        public boolean allowUnsafeEndPortalTeleportation = false;
        public boolean allowPermanentBlockBreakExploits = false;
        public boolean allowPistonDuplication = false;
        public boolean performUsernameValidation = true;
        public boolean allowHeadlessPistons = false;
        public boolean skipVanillaDamageTickWhenShieldBlocked = false;
        public CompressionFormat compressionFormat = CompressionFormat.ZLIB;
        public boolean simplifyRemoteItemMatching = false;

        public enum CompressionFormat { GZIP, ZLIB, NONE }
    }

    public class Commands extends ConfigurationPart {
        public boolean suggestPlayerNamesWhenNullTabCompletions = true;
        public boolean rideCommandAllowPlayerAsVehicle = false;
        public boolean timeCommandAffectsAllWorlds = false;
    }

    public class Logging extends ConfigurationPart {
        public boolean deobfuscateStacktraces = true;
    }

    public class Scoreboards extends ConfigurationPart {
        public boolean trackPluginScoreboards = false;
        public boolean saveEmptyScoreboardTeams = true;
    }

    public class ChunkSystem extends ConfigurationPart {
        public int ioThreads = -1;
        public int workerThreads = -1;
        public String genParallelism = "default";
    }

    public class ItemValidation extends ConfigurationPart {
        public int displayName = 8192;
        public int loreLine = 8192;
        public Book book = new Book();
        public BookSize bookSize = new BookSize();
        public boolean resolveSelectorsInBooks = false;

        public class Book extends ConfigurationPart {
            public int title = 8192;
            public int author = 8192;
            public int page = 16384;
        }

        public class BookSize extends ConfigurationPart {
            public IntOr.Disabled pageMax = new IntOr.Disabled(OptionalInt.of(2560));
            public double totalMultiplier = 0.98;
        }
    }

    public class PacketLimiter extends ConfigurationPart {
        public Component kickMessage = text("{\"translate\":\"disconnect.exceeded_packet_rate\",\"color\":\"red\"}");
        public PacketLimit allPackets = new PacketLimit(7.0, 500.0, PacketLimit.ViolateAction.KICK);
        public Map<Class<? extends Packet<?>>, PacketLimit> overrides =
                Map.of(ServerboundPlaceRecipePacket.class, new PacketLimit(4.0, 5.0, PacketLimit.ViolateAction.DROP));

        public record PacketLimit(double interval, double maxPacketRate, ViolateAction action) {
            public PacketLimit(double interval, double maxPacketRate, ViolateAction action) {
                this.interval = interval;
                this.maxPacketRate = maxPacketRate;
                this.action = java.util.Objects.requireNonNullElse(action, ViolateAction.KICK);
            }

            public boolean isEnabled() { return interval > 0.0 && maxPacketRate > 0.0; }

            public enum ViolateAction { KICK, DROP }
        }
    }

    public class Collisions extends ConfigurationPart {
        public boolean enablePlayerCollisions = true;
        public boolean sendFullPosForHardCollidingEntities = true;
    }

    public class PlayerAutoSave extends ConfigurationPart {
        public int rate = -1;
        private int maxPerTick = -1;

        public int maxPerTick() {
            if (maxPerTick < 0) return rate == 1 || rate > 100 ? 10 : 20;
            return maxPerTick;
        }
    }

    public class Misc extends ConfigurationPart {
        public ChatThreads chatThreads = new ChatThreads();
        public int maxJoinsPerTick = 5;
        public boolean fixEntityPositionDesync = true;
        public boolean loadPermissionsYmlBeforePlugins = true;
        public int regionFileCacheSize = 256;
        public boolean useAlternativeLuckFormula = false;
        public boolean useDimensionTypeForCustomSpawners = false;
        public boolean strictAdvancementDimensionCheck = false;
        public IntOr.Default compressionLevel = IntOr.Default.USE_DEFAULT;
        public DoubleOr.Default clientInteractionLeniencyDistance = DoubleOr.Default.USE_DEFAULT;

        public class ChatThreads extends ConfigurationPart {
            private int chatExecutorCoreSize = -1;
            private int chatExecutorMaxSize = -1;
        }
    }

    public class BlockUpdates extends ConfigurationPart {
        public boolean disableNoteblockUpdates = false;
        public boolean disableTripwireUpdates = false;
        public boolean disableChorusPlantUpdates = false;
        public boolean disableMushroomBlockUpdates = false;
    }
}
