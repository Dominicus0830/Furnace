package net.minecraft.world.level;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerLevel;

/**
 * 바닐라 게임 규칙 묶음(Mojang 이름 shim, T-203·NMS shim 5c). 규칙 종류 표·값 객체·번호 배열은 바닐라 짜임 그대로다(복사·저장·옮기기·명령 인자는
 * Paper 몸통이 이 표로 돈다). 다만 월드의 묶음은 값을 베끼지 않는다: 값 객체가 그 월드의 규칙(/gamerule·Bukkit {@code World#setGameRule} 과 같은
 * 상태)을 읽고 쓴다. 아무 스레드에서 읽고 쓴다. 월드 없이 만든 묶음({@code new GameRules(기능)}·{@code copy()})은 기본값(또는 복사한 때의 값)에서
 * 시작하는 따로 떨어진 값이다.
 * <p>월드 값 쓰기는 {@code /gamerule} 처럼 서버가 효과·알림까지 하고 그 월드만 바뀐다. 이벤트({@code WorldGameRuleChangeEvent})는 바닐라 명령 길
 * ({@code setFromArgument})에서만 낸다 — Paper 와 같다.
 * 규칙 상수 53개는 바닐라 1.21.3 순서·이름·갈래·기본값 그대로다(서버 jar 에서 기계로 뽑음).
 */
class GameRules {

    static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(GameRules.class);
    /** 규칙 종류 표(이름순). 플러그인이 더한 규칙도 여기 들어가고, 그 뒤에 만든 묶음이 그 규칙을 갖는다. */
    private static final Map<Key<?>, Type<?>> GAME_RULE_TYPES = new java.util.TreeMap<>(java.util.Comparator.comparing((Key<?> k) -> k.id));

    public static final Key<BooleanValue> RULE_DOFIRETICK = register("doFireTick", Category.UPDATES, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_MOBGRIEFING = register("mobGriefing", Category.MOBS, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_KEEPINVENTORY = register("keepInventory", Category.PLAYER, BooleanValue.create(false));
    public static final Key<BooleanValue> RULE_DOMOBSPAWNING = register("doMobSpawning", Category.SPAWNING, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DOMOBLOOT = register("doMobLoot", Category.DROPS, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_PROJECTILESCANBREAKBLOCKS = register("projectilesCanBreakBlocks", Category.DROPS, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DOBLOCKDROPS = register("doTileDrops", Category.DROPS, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DOENTITYDROPS = register("doEntityDrops", Category.DROPS, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_COMMANDBLOCKOUTPUT = register("commandBlockOutput", Category.CHAT, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_NATURAL_REGENERATION = register("naturalRegeneration", Category.PLAYER, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DAYLIGHT = register("doDaylightCycle", Category.UPDATES, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_LOGADMINCOMMANDS = register("logAdminCommands", Category.CHAT, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_SHOWDEATHMESSAGES = register("showDeathMessages", Category.CHAT, BooleanValue.create(true));
    public static final Key<IntegerValue> RULE_RANDOMTICKING = register("randomTickSpeed", Category.UPDATES, IntegerValue.create(3));
    public static final Key<BooleanValue> RULE_SENDCOMMANDFEEDBACK = register("sendCommandFeedback", Category.CHAT, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_REDUCEDDEBUGINFO = register("reducedDebugInfo", Category.MISC, BooleanValue.create(false, GameRules::reducedDebugInfo));
    public static final Key<BooleanValue> RULE_SPECTATORSGENERATECHUNKS = register("spectatorsGenerateChunks", Category.PLAYER, BooleanValue.create(true));
    public static final Key<IntegerValue> RULE_SPAWN_RADIUS = register("spawnRadius", Category.PLAYER, IntegerValue.create(10));
    public static final Key<BooleanValue> RULE_DISABLE_PLAYER_MOVEMENT_CHECK = register("disablePlayerMovementCheck", Category.PLAYER, BooleanValue.create(false));
    public static final Key<BooleanValue> RULE_DISABLE_ELYTRA_MOVEMENT_CHECK = register("disableElytraMovementCheck", Category.PLAYER, BooleanValue.create(false));
    public static final Key<IntegerValue> RULE_MAX_ENTITY_CRAMMING = register("maxEntityCramming", Category.MOBS, IntegerValue.create(24));
    public static final Key<BooleanValue> RULE_WEATHER_CYCLE = register("doWeatherCycle", Category.UPDATES, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_LIMITED_CRAFTING = register("doLimitedCrafting", Category.PLAYER, BooleanValue.create(false, (l, v) -> gameEvent(l, net.minecraft.network.protocol.game.ClientboundGameEventPacket.LIMITED_CRAFTING, v)));
    public static final Key<IntegerValue> RULE_MAX_COMMAND_CHAIN_LENGTH = register("maxCommandChainLength", Category.MISC, IntegerValue.create(65536));
    public static final Key<IntegerValue> RULE_MAX_COMMAND_FORK_COUNT = register("maxCommandForkCount", Category.MISC, IntegerValue.create(65536));
    public static final Key<IntegerValue> RULE_COMMAND_MODIFICATION_BLOCK_LIMIT = register("commandModificationBlockLimit", Category.MISC, IntegerValue.create(32768));
    public static final Key<BooleanValue> RULE_ANNOUNCE_ADVANCEMENTS = register("announceAdvancements", Category.CHAT, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DISABLE_RAIDS = register("disableRaids", Category.MOBS, BooleanValue.create(false));
    public static final Key<BooleanValue> RULE_DOINSOMNIA = register("doInsomnia", Category.SPAWNING, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DO_IMMEDIATE_RESPAWN = register("doImmediateRespawn", Category.PLAYER, BooleanValue.create(false, (l, v) -> gameEvent(l, net.minecraft.network.protocol.game.ClientboundGameEventPacket.IMMEDIATE_RESPAWN, v)));
    public static final Key<IntegerValue> RULE_PLAYERS_NETHER_PORTAL_DEFAULT_DELAY = register("playersNetherPortalDefaultDelay", Category.PLAYER, IntegerValue.create(80));
    public static final Key<IntegerValue> RULE_PLAYERS_NETHER_PORTAL_CREATIVE_DELAY = register("playersNetherPortalCreativeDelay", Category.PLAYER, IntegerValue.create(0));
    public static final Key<BooleanValue> RULE_DROWNING_DAMAGE = register("drowningDamage", Category.PLAYER, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_FALL_DAMAGE = register("fallDamage", Category.PLAYER, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_FIRE_DAMAGE = register("fireDamage", Category.PLAYER, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_FREEZE_DAMAGE = register("freezeDamage", Category.PLAYER, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DO_PATROL_SPAWNING = register("doPatrolSpawning", Category.SPAWNING, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DO_TRADER_SPAWNING = register("doTraderSpawning", Category.SPAWNING, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DO_WARDEN_SPAWNING = register("doWardenSpawning", Category.SPAWNING, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_FORGIVE_DEAD_PLAYERS = register("forgiveDeadPlayers", Category.MOBS, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_UNIVERSAL_ANGER = register("universalAnger", Category.MOBS, BooleanValue.create(false));
    public static final Key<IntegerValue> RULE_PLAYERS_SLEEPING_PERCENTAGE = register("playersSleepingPercentage", Category.PLAYER, IntegerValue.create(100));
    public static final Key<BooleanValue> RULE_BLOCK_EXPLOSION_DROP_DECAY = register("blockExplosionDropDecay", Category.DROPS, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_MOB_EXPLOSION_DROP_DECAY = register("mobExplosionDropDecay", Category.DROPS, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_TNT_EXPLOSION_DROP_DECAY = register("tntExplosionDropDecay", Category.DROPS, BooleanValue.create(false));
    public static final Key<IntegerValue> RULE_SNOW_ACCUMULATION_HEIGHT = register("snowAccumulationHeight", Category.UPDATES, IntegerValue.create(1));
    public static final Key<BooleanValue> RULE_WATER_SOURCE_CONVERSION = register("waterSourceConversion", Category.UPDATES, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_LAVA_SOURCE_CONVERSION = register("lavaSourceConversion", Category.UPDATES, BooleanValue.create(false));
    public static final Key<BooleanValue> RULE_GLOBAL_SOUND_EVENTS = register("globalSoundEvents", Category.MISC, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_DO_VINES_SPREAD = register("doVinesSpread", Category.UPDATES, BooleanValue.create(true));
    public static final Key<BooleanValue> RULE_ENDER_PEARLS_VANISH_ON_DEATH = register("enderPearlsVanishOnDeath", Category.PLAYER, BooleanValue.create(true));
    public static final Key<IntegerValue> RULE_MINECART_MAX_SPEED = register("minecartMaxSpeed", Category.MISC,
            IntegerValue.create(8, 1, 1000, net.minecraft.world.flag.FeatureFlagSet.of(net.minecraft.world.flag.FeatureFlags.MINECART_IMPROVEMENTS), (l, v) -> { }));
    public static final Key<IntegerValue> RULE_SPAWN_CHUNK_RADIUS = register("spawnChunkRadius", Category.MISC, IntegerValue.create(2, 0, 32, net.minecraft.world.flag.FeatureFlagSet.of(), (l, v) -> { }));
    private final Map<Key<?>, Value<?>> rules;
    private final Value<?>[] gameruleArray;
    private final net.minecraft.world.flag.FeatureFlagSet enabledFeatures;

    private static <T extends Value<T>> Key<T> register(String name, Category category, Type<T> type) {
        Key<T> key = new Key<>(name, category);
        if (GAME_RULE_TYPES.put(key, type) != null) throw new IllegalStateException("Duplicate game rule registration for " + name);
        return key;
    }

    /** 모든 규칙을 이름순으로 돈다(바닐라: 규칙마다 visit 다음에 종류별 visitBoolean·visitInteger). */
    public void visitGameRuleTypes(GameRuleTypeVisitor visitor) {
        GAME_RULE_TYPES.forEach((key, type) -> { if (type.requiredFeatures.isSubsetOf(enabledFeatures)) callVisitorCap(visitor, key, type); });
    }

    @SuppressWarnings("unchecked")
    private static <T extends Value<T>> void callVisitorCap(GameRuleTypeVisitor visitor, Key<?> key, Type<?> type) {
        Key<T> k = (Key<T>) key;
        Type<T> t = (Type<T>) type;
        visitor.visit(k, t);
        t.callVisitor(visitor, k);
    }

    /** 새 값이 온 규칙의 알림(월드 없는 값에서만 부른다 — 월드 값은 서버가 이미 알렸다). */
    private static void reducedDebugInfo(ServerLevel level, BooleanValue value) {
        byte event = (byte) (value.get() ? 22 : 23);
        for (var player : level.players()) player.connection.send(new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(player, event));
    }

    private static void gameEvent(ServerLevel level, net.minecraft.network.protocol.game.ClientboundGameEventPacket.Type event, BooleanValue value) {
        for (var player : level.players()) player.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(event, value.get() ? 1.0F : 0.0F));
    }

    /** 호환 모듈 전용 — 월드의 규칙을 보는 묶음(서버가 모르는 규칙, 곧 플러그인이 표에 더한 규칙은 이 묶음 안의 값이다). */
    public static GameRules furnaceOf(org.domi.furnace.api.world.World world) {
        GameRules rules = new GameRules(Level.furnaceEnabledFeatures());
        var known = org.domi.furnace.api.Furnace.server().gameRules();
        rules.rules.forEach((key, value) -> {
            if (known.find(key.id).isPresent()) value.world = world;
            value.id = key.id;
        });
        return rules;
    }

    /** 바닐라 생성자: 그 기능 집합에서 쓸 수 있는 규칙의 기본값. */
    public GameRules(net.minecraft.world.flag.FeatureFlagSet enabledFeatures) { this(defaults(enabledFeatures), enabledFeatures); }

    private static Map<Key<?>, Value<?>> defaults(net.minecraft.world.flag.FeatureFlagSet enabledFeatures) {
        var values = com.google.common.collect.ImmutableMap.<Key<?>, Value<?>>builder();
        GAME_RULE_TYPES.forEach((key, type) -> {
            if (type.requiredFeatures.isSubsetOf(enabledFeatures)) values.put(key, type.createRule());
        });
        return values.build();
    }

    private GameRules(Map<Key<?>, Value<?>> rules, net.minecraft.world.flag.FeatureFlagSet enabledFeatures) {
        this.rules = rules;
        this.enabledFeatures = enabledFeatures;
        int size = 0;
        for (Key<?> key : rules.keySet()) size = Math.max(size, key.gameRuleIndex + 1);
        gameruleArray = new Value<?>[size];
        rules.forEach((key, value) -> gameruleArray[key.gameRuleIndex] = value);
    }

    /** 켜지지 않은 기능의 규칙(minecartMaxSpeed)은 바닐라처럼 IllegalArgumentException. */
    @SuppressWarnings("unchecked")
    public <T extends Value<T>> T getRule(Key<T> key) {
        T value = key == null || key.gameRuleIndex >= gameruleArray.length ? null : (T) gameruleArray[key.gameRuleIndex];
        if (value == null) throw new IllegalArgumentException("Tried to access invalid game rule");
        return value;
    }

    public boolean getBoolean(Key<BooleanValue> key) { return getRule(key).get(); }

    public int getInt(Key<IntegerValue> key) { return getRule(key).get(); }

    /** 바닐라: 규칙 이름 → 값 글. */
    public net.minecraft.nbt.CompoundTag createTag() {
        var tag = new net.minecraft.nbt.CompoundTag();
        rules.forEach((key, value) -> tag.putString(key.id, value.serialize()));
        return tag;
    }

    /** 바닐라 규칙 갈래(만들기 화면의 묶음). */
    public enum Category {
        PLAYER("gamerule.category.player"),
        MOBS("gamerule.category.mobs"),
        SPAWNING("gamerule.category.spawning"),
        DROPS("gamerule.category.drops"),
        UPDATES("gamerule.category.updates"),
        CHAT("gamerule.category.chat"),
        MISC("gamerule.category.misc");

        private final String descriptionId;

        Category(String descriptionId) { this.descriptionId = descriptionId; }

        public String getDescriptionId() { return descriptionId; }
    }

    /** 바닐라 규칙 열쇠: 이름(예: doDaylightCycle)으로 구별된다. */
    public static final class Key<T extends Value<T>> {
        private static int lastGameRuleIndex = 0;
        public final int gameRuleIndex = lastGameRuleIndex++;
        final String id;
        private final Category category;

        public Key(String id, Category category) {
            this.id = id;
            this.category = category;
        }

        public String getId() { return id; }

        public String getDescriptionId() { return "gamerule." + id; }

        public Category getCategory() { return category; }

        @Override
        public String toString() { return id; }

        @Override
        public boolean equals(Object o) { return this == o || o instanceof Key<?> k && k.id.equals(id); }

        @Override
        public int hashCode() { return id.hashCode(); }
    }

    /** 바닐라 규칙 종류: 명령 인자·기본값 만들기·바뀜 알림. */
    public static class Type<T extends Value<T>> {
        final Supplier<ArgumentType<?>> argument;
        private final Function<Type<T>, T> constructor;
        final BiConsumer<ServerLevel, T> callback;
        private final VisitorCaller<T> visitorCaller;
        final net.minecraft.world.flag.FeatureFlagSet requiredFeatures;

        Type(Supplier<ArgumentType<?>> argument, Function<Type<T>, T> constructor, BiConsumer<ServerLevel, T> callback, VisitorCaller<T> visitorCaller,
             net.minecraft.world.flag.FeatureFlagSet requiredFeatures) {
            this.argument = argument;
            this.constructor = constructor;
            this.callback = callback;
            this.visitorCaller = visitorCaller;
            this.requiredFeatures = requiredFeatures;
        }

        public T createRule() { return constructor.apply(this); }

        /** 바닐라: 이 규칙이 있으려면 켜져 있어야 하는 기능(마인카트 최고 속도 = 마인카트 개선). */
        public net.minecraft.world.flag.FeatureFlagSet requiredFeatures() { return requiredFeatures; }

        public void callVisitor(GameRuleTypeVisitor visitor, Key<T> key) { visitorCaller.call(visitor, key, this); }
    }

    interface VisitorCaller<T extends Value<T>> {
        void call(GameRuleTypeVisitor visitor, Key<T> key, Type<T> type);
    }

    public interface GameRuleTypeVisitor {
        default <T extends Value<T>> void visit(Key<T> key, Type<T> type) { }

        default void visitBoolean(Key<BooleanValue> key, Type<BooleanValue> type) { }

        default void visitInteger(Key<IntegerValue> key, Type<IntegerValue> type) { }
    }

    /** 바닐라 규칙 값. 월드 묶음의 값이면 그 월드의 규칙을 읽고 쓴다. */
    public abstract static class Value<T extends Value<T>> {
        protected final Type<T> type;
        /** 이 값이 사는 월드(따로 떨어진 값이면 null)와 그 규칙 이름. 묶음을 만들 때 한 번 정한다. */
        org.domi.furnace.api.world.World world;
        String id;

        public Value(Type<T> type) { this.type = type; }

        protected abstract void updateFromArgument(CommandContext<CommandSourceStack> context, String name, Key<T> key);

        public void setFromArgument(CommandContext<CommandSourceStack> context, String name, Key<T> key) {
            updateFromArgument(context, name, key);
            onChanged(context.getSource().getLevel());
        }

        /** 월드 값은 쓰는 순간 서버가 효과·알림을 했으므로 할 일이 없다. */
        public void onChanged(ServerLevel level) {
            if (level != null && world == null) type.callback.accept(level, getSelf());
        }

        public abstract void deserialize(String value);

        public abstract String serialize();

        @Override
        public String toString() { return serialize(); }

        public abstract int getCommandResult();

        protected abstract T getSelf();

        protected abstract T copy();

        public abstract void setFrom(T rule, ServerLevel level);

        /** 명령이 바꾸기 전 Paper 이벤트: 바꿀 값(플러그인이 고칠 수 있다), 막혔으면 null. */
        static String askEvent(CommandContext<CommandSourceStack> context, Key<?> key, String value) {
            CommandSourceStack source = context.getSource();
            var event = new io.papermc.paper.event.world.WorldGameRuleChangeEvent(source.getLevel() == null ? null : source.getLevel().getWorld(),
                    source.getBukkitSender(), org.bukkit.GameRule.getByName(key.toString()), value);
            return event.callEvent() ? event.getValue() : null;
        }
    }

    public static class BooleanValue extends Value<BooleanValue> {
        /** 따로 떨어진 값(월드 값이면 안 쓴다). */
        private boolean loose;

        static Type<BooleanValue> create(boolean initial, BiConsumer<ServerLevel, BooleanValue> callback) {
            return new Type<>(BoolArgumentType::bool, type -> new BooleanValue(type, initial), callback, GameRuleTypeVisitor::visitBoolean,
                    net.minecraft.world.flag.FeatureFlagSet.of());
        }

        static Type<BooleanValue> create(boolean initial) { return create(initial, (level, value) -> { }); }

        public BooleanValue(Type<BooleanValue> type, boolean initial) {
            super(type);
            loose = initial;
        }

        private void put(boolean value) {
            if (world != null) world.setGameRule(org.domi.furnace.api.world.GameRule.bool(id), value);
            else loose = value;
        }

        @Override
        protected void updateFromArgument(CommandContext<CommandSourceStack> context, String name, Key<BooleanValue> key) {
            String value = askEvent(context, key, String.valueOf(BoolArgumentType.getBool(context, name)));
            if (value != null) put(Boolean.parseBoolean(value));
        }

        public boolean get() { return world != null ? world.gameRule(org.domi.furnace.api.world.GameRule.bool(id)) : loose; }

        public void set(boolean value, ServerLevel level) {
            put(value);
            onChanged(level);
        }

        @Override
        public String serialize() { return Boolean.toString(get()); }

        @Override
        public void deserialize(String value) { put(Boolean.parseBoolean(value)); }

        @Override
        public int getCommandResult() { return get() ? 1 : 0; }

        @Override
        protected BooleanValue getSelf() { return this; }

        @Override
        protected BooleanValue copy() { return new BooleanValue(type, get()); }

        @Override
        public void setFrom(BooleanValue rule, ServerLevel level) { set(rule.get(), level); }
    }

    public static class IntegerValue extends Value<IntegerValue> {
        /** 따로 떨어진 값(월드 값이면 안 쓴다). */
        private int loose;

        private static Type<IntegerValue> create(int initial, BiConsumer<ServerLevel, IntegerValue> callback) {
            return new Type<>(IntegerArgumentType::integer, type -> new IntegerValue(type, initial), callback, GameRuleTypeVisitor::visitInteger,
                    net.minecraft.world.flag.FeatureFlagSet.of());
        }

        static Type<IntegerValue> create(int initial, int min, int max, net.minecraft.world.flag.FeatureFlagSet requiredFeatures, BiConsumer<ServerLevel, IntegerValue> callback) {
            // Object 를 거친 형 변환: Brigadier 가 없는 서버에서도 이 클래스가 검증되게 한다(변환 명령은 검증 때 형을 읽지 않는다)
            return new Type<>(() -> (ArgumentType<?>) (Object) IntegerArgumentType.integer(min, max), type -> new IntegerValue(type, initial), callback,
                    GameRuleTypeVisitor::visitInteger, requiredFeatures);
        }

        static Type<IntegerValue> create(int initial) { return create(initial, (level, value) -> { }); }

        public IntegerValue(Type<IntegerValue> type, int initial) {
            super(type);
            loose = initial;
        }

        private void put(int value) {
            if (world != null) world.setGameRule(org.domi.furnace.api.world.GameRule.integer(id), value);
            else loose = value;
        }

        @Override
        protected void updateFromArgument(CommandContext<CommandSourceStack> context, String name, Key<IntegerValue> key) {
            String value = askEvent(context, key, String.valueOf(IntegerArgumentType.getInteger(context, name)));
            if (value != null) put(Integer.parseInt(value));
        }

        public int get() { return world != null ? world.gameRule(org.domi.furnace.api.world.GameRule.integer(id)) : loose; }

        public void set(int value, ServerLevel level) {
            put(value);
            onChanged(level);
        }

        @Override
        public String serialize() { return Integer.toString(get()); }

        @Override
        public void deserialize(String value) { put(safeParse(value)); }

        /** 바닐라 tryDeserialize: 규칙의 인자 형식(범위 포함)으로 읽는다. 읽은 값은 뒤에 글자가 남아도 들어가고, 형식이 틀리면 그대로 두고 거짓. */
        public boolean tryDeserialize(String value) {
            try {
                var reader = new com.mojang.brigadier.StringReader(value);
                put((Integer) type.argument.get().parse(reader));
                return !reader.canRead();
            } catch (Exception e) {   // 잡는 형에 Brigadier 예외를 적으면 검증 때 읽힌다 — Brigadier 없는 서버에서 이 클래스가 안 올라간다
                if (e instanceof com.mojang.brigadier.exceptions.CommandSyntaxException) return false;
                throw (RuntimeException) e;
            }
        }

        /** 빈 문자열·숫자 아님이면 0(숫자 아님은 경고 한 줄). */
        private static int safeParse(String value) {
            if (!value.isEmpty()) {
                try {
                    return Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    LOGGER.warn("Failed to parse integer {}", value);
                }
            }
            return 0;
        }

        @Override
        public int getCommandResult() { return get(); }

        @Override
        protected IntegerValue getSelf() { return this; }

        @Override
        protected IntegerValue copy() { return new IntegerValue(type, get()); }

        @Override
        public void setFrom(IntegerValue rule, ServerLevel level) { set(rule.get(), level); }
    }
}
