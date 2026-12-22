package net.minecraft.world.level;

/**
 * 바닐라 게임 규칙 묶음(Mojang 이름 shim, T-203·NMS shim 5c). 값을 베끼지 않고 그 월드의 규칙(/gamerule·Bukkit {@code World#setGameRule} 과
 * 같은 상태)을 본다. 아무 스레드에서 읽고 쓴다. 월드 없이 만든 묶음({@code new GameRules()})은 바닐라처럼 기본값에서 시작하는 따로 떨어진 값이다.
 * <p>바꾸기는 {@code /gamerule} 처럼 즉시 적용·알림이고 그 월드만 바뀐다. 이벤트({@code WorldGameRuleChangeEvent})는 내지 않는다 — Paper 도 이
 * NMS 길에서는 내지 않는다.
 * 규칙 상수 51개는 바닐라 1.21.1 순서·이름 그대로다(서버 jar 에서 기계로 뽑음).
 */
class GameRules {

    static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(GameRules.class);

    private final org.domi.furnace.api.world.World world;
    /** 월드 없는 묶음에서 바꾼 값(규칙 이름 → Boolean·Integer). */
    private final java.util.Map<String, Object> detached = new java.util.concurrent.ConcurrentHashMap<>();

    /** 호환 모듈 전용 — world 는 규칙을 가진 월드(없으면 null). */
    public GameRules(org.domi.furnace.api.world.World world) { this.world = world; }

    public GameRules() { this((org.domi.furnace.api.world.World) null); }

    /** 이 규칙 묶음의 월드(없으면 null). */
    public org.domi.furnace.api.world.World furnaceWorld() { return world; }

    /** 바닐라 GAME_RULE_TYPES: 이름 순 규칙 → 종류. */
    private static final java.util.Map<Key<?>, Type<?>> GAME_RULE_TYPES = new java.util.TreeMap<>(java.util.Comparator.comparing((Key<?> k) -> k.id));

    public static final Key<BooleanValue> RULE_DOFIRETICK = bool("doFireTick", Category.UPDATES, false);
    public static final Key<BooleanValue> RULE_MOBGRIEFING = bool("mobGriefing", Category.MOBS, false);
    public static final Key<BooleanValue> RULE_KEEPINVENTORY = bool("keepInventory", Category.PLAYER, false);
    public static final Key<BooleanValue> RULE_DOMOBSPAWNING = bool("doMobSpawning", Category.SPAWNING, false);
    public static final Key<BooleanValue> RULE_DOMOBLOOT = bool("doMobLoot", Category.DROPS, false);
    public static final Key<BooleanValue> RULE_PROJECTILESCANBREAKBLOCKS = bool("projectilesCanBreakBlocks", Category.DROPS, false);
    public static final Key<BooleanValue> RULE_DOBLOCKDROPS = bool("doTileDrops", Category.DROPS, false);
    public static final Key<BooleanValue> RULE_DOENTITYDROPS = bool("doEntityDrops", Category.DROPS, false);
    public static final Key<BooleanValue> RULE_COMMANDBLOCKOUTPUT = bool("commandBlockOutput", Category.CHAT, false);
    public static final Key<BooleanValue> RULE_NATURAL_REGENERATION = bool("naturalRegeneration", Category.PLAYER, false);
    public static final Key<BooleanValue> RULE_DAYLIGHT = bool("doDaylightCycle", Category.UPDATES, false);
    public static final Key<BooleanValue> RULE_LOGADMINCOMMANDS = bool("logAdminCommands", Category.CHAT, false);
    public static final Key<BooleanValue> RULE_SHOWDEATHMESSAGES = bool("showDeathMessages", Category.CHAT, false);
    public static final Key<IntegerValue> RULE_RANDOMTICKING = integer("randomTickSpeed", Category.UPDATES, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<BooleanValue> RULE_SENDCOMMANDFEEDBACK = bool("sendCommandFeedback", Category.CHAT, false);
    public static final Key<BooleanValue> RULE_REDUCEDDEBUGINFO = bool("reducedDebugInfo", Category.MISC, true);
    public static final Key<BooleanValue> RULE_SPECTATORSGENERATECHUNKS = bool("spectatorsGenerateChunks", Category.PLAYER, false);
    public static final Key<IntegerValue> RULE_SPAWN_RADIUS = integer("spawnRadius", Category.PLAYER, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<BooleanValue> RULE_DISABLE_ELYTRA_MOVEMENT_CHECK = bool("disableElytraMovementCheck", Category.PLAYER, false);
    public static final Key<IntegerValue> RULE_MAX_ENTITY_CRAMMING = integer("maxEntityCramming", Category.MOBS, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<BooleanValue> RULE_WEATHER_CYCLE = bool("doWeatherCycle", Category.UPDATES, false);
    public static final Key<BooleanValue> RULE_LIMITED_CRAFTING = bool("doLimitedCrafting", Category.PLAYER, true);
    public static final Key<IntegerValue> RULE_MAX_COMMAND_CHAIN_LENGTH = integer("maxCommandChainLength", Category.MISC, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<IntegerValue> RULE_MAX_COMMAND_FORK_COUNT = integer("maxCommandForkCount", Category.MISC, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<IntegerValue> RULE_COMMAND_MODIFICATION_BLOCK_LIMIT = integer("commandModificationBlockLimit", Category.MISC, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<BooleanValue> RULE_ANNOUNCE_ADVANCEMENTS = bool("announceAdvancements", Category.CHAT, false);
    public static final Key<BooleanValue> RULE_DISABLE_RAIDS = bool("disableRaids", Category.MOBS, false);
    public static final Key<BooleanValue> RULE_DOINSOMNIA = bool("doInsomnia", Category.SPAWNING, false);
    public static final Key<BooleanValue> RULE_DO_IMMEDIATE_RESPAWN = bool("doImmediateRespawn", Category.PLAYER, true);
    public static final Key<IntegerValue> RULE_PLAYERS_NETHER_PORTAL_DEFAULT_DELAY = integer("playersNetherPortalDefaultDelay", Category.PLAYER, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<IntegerValue> RULE_PLAYERS_NETHER_PORTAL_CREATIVE_DELAY = integer("playersNetherPortalCreativeDelay", Category.PLAYER, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<BooleanValue> RULE_DROWNING_DAMAGE = bool("drowningDamage", Category.PLAYER, false);
    public static final Key<BooleanValue> RULE_FALL_DAMAGE = bool("fallDamage", Category.PLAYER, false);
    public static final Key<BooleanValue> RULE_FIRE_DAMAGE = bool("fireDamage", Category.PLAYER, false);
    public static final Key<BooleanValue> RULE_FREEZE_DAMAGE = bool("freezeDamage", Category.PLAYER, false);
    public static final Key<BooleanValue> RULE_DO_PATROL_SPAWNING = bool("doPatrolSpawning", Category.SPAWNING, false);
    public static final Key<BooleanValue> RULE_DO_TRADER_SPAWNING = bool("doTraderSpawning", Category.SPAWNING, false);
    public static final Key<BooleanValue> RULE_DO_WARDEN_SPAWNING = bool("doWardenSpawning", Category.SPAWNING, false);
    public static final Key<BooleanValue> RULE_FORGIVE_DEAD_PLAYERS = bool("forgiveDeadPlayers", Category.MOBS, false);
    public static final Key<BooleanValue> RULE_UNIVERSAL_ANGER = bool("universalAnger", Category.MOBS, false);
    public static final Key<IntegerValue> RULE_PLAYERS_SLEEPING_PERCENTAGE = integer("playersSleepingPercentage", Category.PLAYER, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<BooleanValue> RULE_BLOCK_EXPLOSION_DROP_DECAY = bool("blockExplosionDropDecay", Category.DROPS, false);
    public static final Key<BooleanValue> RULE_MOB_EXPLOSION_DROP_DECAY = bool("mobExplosionDropDecay", Category.DROPS, false);
    public static final Key<BooleanValue> RULE_TNT_EXPLOSION_DROP_DECAY = bool("tntExplosionDropDecay", Category.DROPS, false);
    public static final Key<IntegerValue> RULE_SNOW_ACCUMULATION_HEIGHT = integer("snowAccumulationHeight", Category.UPDATES, com.mojang.brigadier.arguments.IntegerArgumentType::integer, false);
    public static final Key<BooleanValue> RULE_WATER_SOURCE_CONVERSION = bool("waterSourceConversion", Category.UPDATES, false);
    public static final Key<BooleanValue> RULE_LAVA_SOURCE_CONVERSION = bool("lavaSourceConversion", Category.UPDATES, false);
    public static final Key<BooleanValue> RULE_GLOBAL_SOUND_EVENTS = bool("globalSoundEvents", Category.MISC, false);
    public static final Key<BooleanValue> RULE_DO_VINES_SPREAD = bool("doVinesSpread", Category.UPDATES, false);
    public static final Key<BooleanValue> RULE_ENDER_PEARLS_VANISH_ON_DEATH = bool("enderPearlsVanishOnDeath", Category.PLAYER, false);
    public static final Key<IntegerValue> RULE_SPAWN_CHUNK_RADIUS = integer("spawnChunkRadius", Category.MISC, () -> com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 32), true);

    /** 규칙 하나. 기본값은 서버의 규칙 표가 안다. notifies: 바닐라에서 값이 바뀌면 접속자에게 알리거나 청크를 다시 잡는 규칙. */
    private static Key<BooleanValue> bool(String id, Category category, boolean notifies) {
        Key<BooleanValue> k = new Key<>(id, category, true);
        GAME_RULE_TYPES.put(k, new Type<BooleanValue>(com.mojang.brigadier.arguments.BoolArgumentType::bool, t -> new BooleanValue(t, byDefault(k.<Boolean>furnace())),
                notifies ? (level, value) -> value.furnaceNotify(level) : (level, value) -> { }, GameRuleTypeVisitor::visitBoolean));
        return k;
    }

    private static Key<IntegerValue> integer(String id, Category category, java.util.function.Supplier<com.mojang.brigadier.arguments.ArgumentType<?>> argument, boolean notifies) {
        Key<IntegerValue> k = new Key<>(id, category, false);
        GAME_RULE_TYPES.put(k, new Type<IntegerValue>(argument, t -> new IntegerValue(t, byDefault(k.<Integer>furnace())),
                notifies ? (level, value) -> value.furnaceNotify(level) : (level, value) -> { }, GameRuleTypeVisitor::visitInteger));
        return k;
    }

    private static <V> V byDefault(org.domi.furnace.api.world.GameRule<V> rule) { return org.domi.furnace.api.Furnace.server().gameRules().defaultValue(rule); }

    /** 바닐라: 기본값에 저장된 값(이름 → 글자)을 덮는다. */
    public GameRules(com.mojang.serialization.DynamicLike<?> tag) {
        this();
        loadFromTag(tag);
    }

    private void loadFromTag(com.mojang.serialization.DynamicLike<?> tag) {
        for (Key<?> k : GAME_RULE_TYPES.keySet()) tag.get(k.id).asString().result().ifPresent(view(k)::deserialize);
    }

    /** 바닐라 createTag: 규칙마다 이름 → 값의 글자(level.dat 의 GameRules 와 같은 꼴). */
    public net.minecraft.nbt.CompoundTag createTag() {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        for (Key<?> k : GAME_RULE_TYPES.keySet()) tag.putString(k.id, view(k).serialize());
        return tag;
    }

    /** 바닐라 copy: 지금 값을 든 월드 없는 묶음. 고쳐도 원래 월드는 그대로다. */
    public GameRules copy() {
        GameRules out = new GameRules();
        for (Key<?> k : GAME_RULE_TYPES.keySet()) out.view(k).deserialize(view(k).serialize());
        return out;
    }

    /** 바닐라 assignFrom: 다른 묶음의 값을 모두 옮긴다. */
    public void assignFrom(GameRules rules, net.minecraft.server.level.ServerLevel level) {
        for (Key<?> k : GAME_RULE_TYPES.keySet()) assignCap(k, rules, level);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void assignCap(Key<?> key, GameRules rules, net.minecraft.server.level.ServerLevel level) { ((Value) view(key)).setFrom(rules.view(key), level); }

    /** 바닐라 visitGameRuleTypes: 이름 순으로 규칙마다 visit, 그다음 종류별 visit. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void visitGameRuleTypes(GameRuleTypeVisitor visitor) {
        GAME_RULE_TYPES.forEach((k, type) -> {
            visitor.visit((Key) k, (Type) type);
            ((Type) type).callVisitor(visitor, k);
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Value<?> view(Key<?> key) { return getRule((Key) key); }

    /** 바닐라 getRule(key): 그 규칙의 값 보기. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends Value<T>> T getRule(Key<T> key) {
        Key raw = key;
        return (T) (key.bool ? new BooleanValue(this, raw) : new IntegerValue(this, raw));
    }

    public boolean getBoolean(Key<BooleanValue> key) { return getRule(key).get(); }

    public int getInt(Key<IntegerValue> key) { return getRule(key).get(); }

    private <V> V read(org.domi.furnace.api.world.GameRule<V> rule) {
        if (world != null) return world.gameRule(rule);
        Object v = detached.get(rule.name());
        return v != null ? rule.type().cast(v) : org.domi.furnace.api.Furnace.server().gameRules().defaultValue(rule);
    }

    private <V> void write(org.domi.furnace.api.world.GameRule<V> rule, V value) {
        if (world != null) world.setGameRule(rule, value);
        else detached.put(rule.name(), value);
    }

    /** 바닐라 규칙 열쇠: 이름(예: doDaylightCycle)으로 구별된다. */
    public static final class Key<T extends Value<T>> {
        private final String id;
        private final Category category;
        final boolean bool;

        private Key(String id, Category category, boolean bool) {
            this.id = id;
            this.category = category;
            this.bool = bool;
        }

        public Category getCategory() { return category; }

        public String getId() { return id; }

        public String getDescriptionId() { return "gamerule." + id; }

        @Override
        public String toString() { return id; }

        @Override
        public boolean equals(Object o) { return this == o || o instanceof Key<?> k && k.id.equals(id); }

        @Override
        public int hashCode() { return id.hashCode(); }

        @SuppressWarnings("unchecked")
        <V> org.domi.furnace.api.world.GameRule<V> furnace() {
            return (org.domi.furnace.api.world.GameRule<V>) (bool ? org.domi.furnace.api.world.GameRule.bool(id) : org.domi.furnace.api.world.GameRule.integer(id));
        }
    }

    /** 규칙의 갈래(설정 화면의 묶음). */
    public enum Category {
        PLAYER("gamerule.category.player"), MOBS("gamerule.category.mobs"), SPAWNING("gamerule.category.spawning"), DROPS("gamerule.category.drops"),
        UPDATES("gamerule.category.updates"), CHAT("gamerule.category.chat"), MISC("gamerule.category.misc");

        private final String descriptionId;

        Category(String descriptionId) { this.descriptionId = descriptionId; }

        public String getDescriptionId() { return descriptionId; }
    }

    /** {@link #visitGameRuleTypes} 가 부르는 방문자. */
    public interface GameRuleTypeVisitor {
        default <T extends Value<T>> void visit(Key<T> key, Type<T> type) { }

        default void visitBoolean(Key<BooleanValue> key, Type<BooleanValue> type) { }

        default void visitInteger(Key<IntegerValue> key, Type<IntegerValue> type) { }
    }

    interface VisitorCaller<T extends Value<T>> {
        void call(GameRuleTypeVisitor visitor, Key<T> key, Type<T> type);
    }

    /** 규칙의 종류: 명령 인자·기본값·바뀐 뒤의 일. */
    public static class Type<T extends Value<T>> {
        final java.util.function.Supplier<com.mojang.brigadier.arguments.ArgumentType<?>> argument;
        private final java.util.function.Function<Type<T>, T> constructor;
        final java.util.function.BiConsumer<net.minecraft.server.level.ServerLevel, T> callback;
        private final VisitorCaller<T> visitorCaller;

        Type(java.util.function.Supplier<com.mojang.brigadier.arguments.ArgumentType<?>> argument, java.util.function.Function<Type<T>, T> constructor,
             java.util.function.BiConsumer<net.minecraft.server.level.ServerLevel, T> callback, VisitorCaller<T> visitorCaller) {
            this.argument = argument;
            this.constructor = constructor;
            this.callback = callback;
            this.visitorCaller = visitorCaller;
        }

        public com.mojang.brigadier.builder.RequiredArgumentBuilder<net.minecraft.commands.CommandSourceStack, ?> createArgument(String name) {
            return com.mojang.brigadier.builder.RequiredArgumentBuilder.argument(name, argument.get());
        }

        public T createRule() { return constructor.apply(this); }

        public void callVisitor(GameRuleTypeVisitor visitor, Key<T> key) { visitorCaller.call(visitor, key, this); }
    }

    /**
     * 바닐라 규칙 값. {@link #getRule} 이 준 것은 그 묶음의 규칙을 가리키는 보기다(같은 월드·같은 열쇠의 보기는 모두 같은 값을 본다). 플러그인이
     * 만들었거나 복사한 것(rules 가 null)은 제 값을 든다.
     */
    public abstract static class Value<T extends Value<T>> {
        final GameRules rules;
        final Key<T> key;
        protected final Type<T> type;

        @SuppressWarnings("unchecked")
        Value(GameRules rules, Key<T> key) {
            this.rules = rules;
            this.key = key;
            this.type = (Type<T>) GAME_RULE_TYPES.get(key);
        }

        public Value(Type<T> type) {
            this.rules = null;
            this.key = null;
            this.type = type;
        }

        protected abstract void updateFromArgument(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context, String name, Key<T> key);

        public void setFromArgument(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context, String name, Key<T> key) {
            updateFromArgument(context, name, key);
            onChanged(context.getSource().getLevel());
        }

        /** 바닐라 onChanged: 규칙이 바뀐 뒤의 일. level 이 null 이면 아무 일도 없다. */
        public void onChanged(net.minecraft.server.level.ServerLevel level) {
            if (level != null) type.callback.accept(level, getSelf());
        }

        /**
         * 알리는 규칙의 뒷일. 월드의 값이면 서버가 쓸 때 이미 알렸다. 어느 월드의 것도 아닌 값이면 바닐라는 접속자에게 월드와 다른 값을 알리게 되니
         * UnsupportedNmsCall 로 알린다.
         */
        void furnaceNotify(net.minecraft.server.level.ServerLevel level) {
            if (rules == null || rules.world == null) {
                throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("GameRules$Value#onChanged", "this value does not belong to a world - pass a null level, or set the rule of the world");
            }
        }

        /** Paper: 바꾸기 전에 WorldGameRuleChangeEvent — 취소면 null, 아니면 이벤트에 남은 값의 글자. */
        static String furnaceAsk(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context, Key<?> key, String value) {
            var source = context.getSource();
            var event = new io.papermc.paper.event.world.WorldGameRuleChangeEvent(source.getLevel().getWorld(), source.getBukkitSender(), org.bukkit.GameRule.getByName(key.toString()), value);
            return event.callEvent() ? event.getValue() : null;
        }

        public abstract void deserialize(String value);

        /** 바닐라 serialize: 지금 값의 글자. */
        public abstract String serialize();

        @Override
        public String toString() { return serialize(); }

        public abstract int getCommandResult();

        protected abstract T getSelf();

        protected abstract T copy();

        public abstract void setFrom(T rule, net.minecraft.server.level.ServerLevel level);
    }

    public static class BooleanValue extends Value<BooleanValue> {
        private boolean value;

        BooleanValue(GameRules rules, Key<BooleanValue> key) { super(rules, key); }

        public BooleanValue(Type<BooleanValue> type, boolean value) {
            super(type);
            this.value = value;
        }

        static Type<BooleanValue> create(boolean value, java.util.function.BiConsumer<net.minecraft.server.level.ServerLevel, BooleanValue> callback) {
            return new Type<>(com.mojang.brigadier.arguments.BoolArgumentType::bool, t -> new BooleanValue(t, value), callback, GameRuleTypeVisitor::visitBoolean);
        }

        static Type<BooleanValue> create(boolean value) { return create(value, (level, v) -> { }); }

        @Override
        protected void updateFromArgument(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context, String name, Key<BooleanValue> key) {
            String v = furnaceAsk(context, key, String.valueOf(com.mojang.brigadier.arguments.BoolArgumentType.getBool(context, name)));
            if (v != null) put(Boolean.parseBoolean(v));
        }

        private void put(boolean v) {
            if (rules == null) value = v;
            else rules.write(key.<Boolean>furnace(), v);
        }

        public boolean get() { return rules == null ? value : rules.read(key.<Boolean>furnace()); }

        /** Paper set(값, 레벨): 바꾸고 규칙의 효과·알림(/gamerule 과 같다). */
        public void set(boolean value, net.minecraft.server.level.ServerLevel level) {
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
        public void setFrom(BooleanValue rule, net.minecraft.server.level.ServerLevel level) { set(rule.get(), level); }
    }

    public static class IntegerValue extends Value<IntegerValue> {
        private int value;

        IntegerValue(GameRules rules, Key<IntegerValue> key) { super(rules, key); }

        public IntegerValue(Type<IntegerValue> type, int value) {
            super(type);
            this.value = value;
        }

        private static Type<IntegerValue> create(int value, java.util.function.BiConsumer<net.minecraft.server.level.ServerLevel, IntegerValue> callback) {
            return new Type<>(com.mojang.brigadier.arguments.IntegerArgumentType::integer, t -> new IntegerValue(t, value), callback, GameRuleTypeVisitor::visitInteger);
        }

        static Type<IntegerValue> create(int value, int min, int max, java.util.function.BiConsumer<net.minecraft.server.level.ServerLevel, IntegerValue> callback) {
            return new Type<>(() -> com.mojang.brigadier.arguments.IntegerArgumentType.integer(min, max), t -> new IntegerValue(t, value), callback, GameRuleTypeVisitor::visitInteger);
        }

        static Type<IntegerValue> create(int value) { return create(value, (level, v) -> { }); }

        @Override
        protected void updateFromArgument(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context, String name, Key<IntegerValue> key) {
            String v = furnaceAsk(context, key, String.valueOf(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, name)));
            if (v != null) put(Integer.parseInt(v));
        }

        private void put(int v) {
            if (rules == null) value = v;
            else rules.write(key.<Integer>furnace(), v);
        }

        public int get() { return rules == null ? value : rules.read(key.<Integer>furnace()); }

        /** Paper set(값, 레벨): 바꾸고 규칙의 효과·알림(/gamerule 과 같다). */
        public void set(int value, net.minecraft.server.level.ServerLevel level) {
            put(value);
            onChanged(level);
        }

        @Override
        public String serialize() { return Integer.toString(get()); }

        @Override
        public void deserialize(String value) { put(safeParse(value)); }

        /** 바닐라 tryDeserialize: 명령 인자로 읽어 범위까지 본다. 못 읽으면 거짓이고 값은 그대로, 뒤에 글자가 남으면 값은 바뀌고 거짓. */
        public boolean tryDeserialize(String value) {
            try {
                var reader = new com.mojang.brigadier.StringReader(value);
                put((Integer) type.argument.get().parse(reader));
                return !reader.canRead();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                return false;
            }
        }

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
        public void setFrom(IntegerValue rule, net.minecraft.server.level.ServerLevel level) { set(rule.get(), level); }
    }
}
