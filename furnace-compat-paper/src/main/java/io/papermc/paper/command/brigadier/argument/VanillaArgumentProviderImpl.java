package io.papermc.paper.command.brigadier.argument;

import com.destroystokyo.paper.profile.CraftPlayerProfile;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.google.common.collect.Range;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.argument.predicate.ItemStackPredicate;
import io.papermc.paper.command.brigadier.argument.range.DoubleRangeProvider;
import io.papermc.paper.command.brigadier.argument.range.IntegerRangeProvider;
import io.papermc.paper.command.brigadier.argument.resolvers.BlockPositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.FinePositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.PlayerProfileListResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.EntitySelectorArgumentResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import io.papermc.paper.entity.LookAnchor;
import io.papermc.paper.math.Position;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandParseException;
import org.domi.furnace.api.command.CommandRegistry;
import org.domi.furnace.api.command.VanillaArg;
import org.domi.furnace.compat.command.BrigadierCommands;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatItems;

/**
 * Paper VanillaArgumentProviderImpl 자리: 바닐라 인자 형을 서버 읽개로 읽고(CommandRegistry#parseVanilla), 읽은 값을 Paper 와 같은 Bukkit 값으로 바꾼다.
 * 값 바꾸기는 Paper 처럼 읽는 순간 한다(없는 월드는 읽기 오류).
 */
public class VanillaArgumentProviderImpl implements VanillaArgumentProvider {

    static final VanillaArgumentProviderImpl INSTANCE = new VanillaArgumentProviderImpl();

    @Override
    public ArgumentType<EntitySelectorArgumentResolver> entity() {
        return this.wrap(VanillaArg.ENTITY, 0, result -> (EntitySelectorArgumentResolver) source -> entities(result, source));
    }

    @Override
    public ArgumentType<EntitySelectorArgumentResolver> entities() {
        return this.wrap(VanillaArg.ENTITIES, 0, result -> (EntitySelectorArgumentResolver) source -> entities(result, source));
    }

    @Override
    public ArgumentType<PlayerSelectorArgumentResolver> player() {
        return this.wrap(VanillaArg.PLAYER, 0, result -> (PlayerSelectorArgumentResolver) source -> players(result, source));
    }

    @Override
    public ArgumentType<PlayerSelectorArgumentResolver> players() {
        return this.wrap(VanillaArg.PLAYERS, 0, result -> (PlayerSelectorArgumentResolver) source -> players(result, source));
    }

    private static List<Entity> entities(Object result, CommandSourceStack source) throws CommandSyntaxException {
        List<Entity> out = new ArrayList<>();
        for (org.domi.furnace.api.entity.Entity e : resolve(() -> ((VanillaArg.Selector) result).resolve(BrigadierCommands.selectorView(source)))) out.add(Compat.entity(e));
        return Collections.unmodifiableList(out);
    }

    private static List<Player> players(Object result, CommandSourceStack source) throws CommandSyntaxException {
        List<Player> out = new ArrayList<>();
        for (org.domi.furnace.api.entity.Entity e : resolve(() -> ((VanillaArg.Selector) result).resolve(BrigadierCommands.selectorView(source)))) {
            out.add(Compat.player((org.domi.furnace.api.entity.Player) e));
        }
        return Collections.unmodifiableList(out);
    }

    @Override
    public ArgumentType<PlayerProfileListResolver> playerProfiles() {
        return this.wrap(VanillaArg.GAME_PROFILE, 0, result -> (PlayerProfileListResolver) source -> {
            List<PlayerProfile> out = new ArrayList<>();
            for (var p : resolve(() -> ((VanillaArg.Profiles) result).resolve(BrigadierCommands.selectorView(source)))) out.add(CraftPlayerProfile.asBukkitCopy(p));
            return Collections.unmodifiableCollection(out);
        });
    }

    @Override
    public ArgumentType<BlockPositionResolver> blockPosition() {
        return this.wrap(VanillaArg.BLOCK_POS, 0, result -> (BlockPositionResolver) source -> {
            var p = resolve(() -> ((VanillaArg.BlockCoordinates) result).resolve(BrigadierCommands.view(source)));
            return Position.block(p.x(), p.y(), p.z());
        });
    }

    @Override
    public ArgumentType<FinePositionResolver> finePosition(final boolean centerIntegers) {
        return this.wrap(VanillaArg.VEC3, centerIntegers ? 1 : 0, result -> (FinePositionResolver) source -> {
            var p = resolve(() -> ((VanillaArg.Coordinates) result).resolve(BrigadierCommands.view(source)));
            return Position.fine(p.x(), p.y(), p.z());
        });
    }

    @Override
    public ArgumentType<BlockState> blockState() {
        // Paper: CraftBlockStates.getBlockState(레지스트리, BlockPos.ZERO, 상태, NBT) — 놓이지 않은 상태, 블록 엔티티 NBT 를 실은 것
        return this.wrap(VanillaArg.BLOCK_STATE, 0, result -> {
            VanillaArg.BlockInput in = (VanillaArg.BlockInput) result;
            BlockState state = org.domi.furnace.compat.paper.CompatBlockData.of(in.state()).createBlockState();
            if (in.tag() != null && state instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState be) be.furnaceLoadNbt(in.tag());
            return state;
        });
    }

    @Override
    public ArgumentType<ItemStack> itemStack() {
        return this.wrap(VanillaArg.ITEM_STACK, 0, result -> CompatItems.copyOf((org.domi.furnace.api.item.ItemStack) result));
    }

    @Override
    @SuppressWarnings("unchecked")
    public ArgumentType<ItemStackPredicate> itemStackPredicate() {
        return this.wrap(VanillaArg.ITEM_PREDICATE, 0, result -> {
            var test = (java.util.function.Predicate<org.domi.furnace.api.item.ItemStack>) result;
            return (ItemStackPredicate) itemStack -> test.test(CompatItems.toFurnace(itemStack));
        });
    }

    @Override
    public ArgumentType<io.papermc.paper.command.brigadier.argument.resolvers.ColumnBlockPositionResolver> columnBlockPosition() {
        return this.wrap(VanillaArg.COLUMN_POS, 0, result -> (io.papermc.paper.command.brigadier.argument.resolvers.ColumnBlockPositionResolver) source -> {
            var p = resolve(() -> ((VanillaArg.Coordinates) result).resolve(BrigadierCommands.view(source)));
            int x = (int) Math.floor(p.x()), z = (int) Math.floor(p.z());
            return new io.papermc.paper.command.brigadier.argument.position.ColumnBlockPosition() {
                @Override
                public int blockX() { return x; }

                @Override
                public int blockZ() { return z; }
            };
        });
    }

    @Override
    public ArgumentType<io.papermc.paper.command.brigadier.argument.resolvers.ColumnFinePositionResolver> columnFinePosition(final boolean centerIntegers) {
        return this.wrap(VanillaArg.VEC2, centerIntegers ? 1 : 0, result -> (io.papermc.paper.command.brigadier.argument.resolvers.ColumnFinePositionResolver) source -> {
            var p = resolve(() -> ((VanillaArg.Coordinates) result).resolve(BrigadierCommands.view(source)));
            return new io.papermc.paper.command.brigadier.argument.position.ColumnFinePosition() {
                @Override
                public double x() { return p.x(); }

                @Override
                public double z() { return p.z(); }
            };
        });
    }

    @Override
    public ArgumentType<io.papermc.paper.command.brigadier.argument.predicate.BlockInWorldPredicate> blockInWorldPredicate() {
        return this.wrap(VanillaArg.BLOCK_PREDICATE, 0, result -> (io.papermc.paper.command.brigadier.argument.predicate.BlockInWorldPredicate) (block, loadChunk) -> {
            VanillaArg.BlockCondition condition = (VanillaArg.BlockCondition) result;
            if (loadChunk) block.getChunk().load();
            Boolean matches = condition.test(((org.bukkit.craftbukkit.CraftWorld) block.getWorld()).furnaceHandle(), new org.domi.furnace.api.world.BlockPos(block.getX(), block.getY(), block.getZ()));
            if (matches == null) return io.papermc.paper.command.brigadier.argument.predicate.BlockInWorldPredicate.Result.UNLOADED_CHUNK;
            return matches ? io.papermc.paper.command.brigadier.argument.predicate.BlockInWorldPredicate.Result.TRUE
                    : io.papermc.paper.command.brigadier.argument.predicate.BlockInWorldPredicate.Result.FALSE;
        });
    }

    @Override
    public ArgumentType<io.papermc.paper.command.brigadier.argument.resolvers.AngleResolver> angle() {
        return this.wrap(VanillaArg.ANGLE, 0, result -> (io.papermc.paper.command.brigadier.argument.resolvers.AngleResolver) source ->
                resolve(() -> ((VanillaArg.Angle) result).resolve(BrigadierCommands.view(source))));
    }

    @Override
    public ArgumentType<AxisSet> axes() {
        return this.wrap(VanillaArg.SWIZZLE, 0, result -> {
            java.util.EnumSet<org.bukkit.Axis> set = java.util.EnumSet.noneOf(org.bukkit.Axis.class);
            for (Object name : (java.util.Set<?>) result) set.add(org.bukkit.Axis.valueOf(((String) name).toUpperCase(java.util.Locale.ROOT)));
            return new CraftAxisSet(set);
        });
    }

    private static final class CraftAxisSet extends java.util.AbstractSet<org.bukkit.Axis> implements AxisSet {
        private final java.util.Set<org.bukkit.Axis> axes;

        CraftAxisSet(java.util.Set<org.bukkit.Axis> axes) { this.axes = java.util.Collections.unmodifiableSet(axes); }

        @Override
        public java.util.Iterator<org.bukkit.Axis> iterator() { return axes.iterator(); }

        @Override
        public int size() { return axes.size(); }
    }

    @Override
    public ArgumentType<net.kyori.adventure.text.format.TextColor> hexColor() {
        return this.wrap(VanillaArg.HEX_COLOR, 0, result -> net.kyori.adventure.text.format.TextColor.color((Integer) result));
    }

    @Override
    public ArgumentType<NamedTextColor> namedColor() {
        return this.wrap(VanillaArg.COLOR, 0, result -> Objects.requireNonNull(NamedTextColor.NAMES.value((String) result),
                () -> result + " didn't map to an adventure named color"));
    }

    @Override
    public ArgumentType<Component> component() {
        return this.wrap(VanillaArg.COMPONENT, 0, result -> AdventureBridge.component((org.domi.furnace.api.text.Text) result));
    }

    @Override
    public ArgumentType<Style> style() {
        return this.wrap(VanillaArg.STYLE, 0, result -> AdventureBridge.component(org.domi.furnace.api.text.Text.empty().style((org.domi.furnace.api.text.Style) result)).style());
    }

    @Override
    public ArgumentType<SignedMessageResolver> signedMessage() {
        return this.wrap(VanillaArg.MESSAGE, 0, result -> new SignedMessageResolverImpl((VanillaArg.Message) result));
    }

    @Override
    public ArgumentType<DisplaySlot> scoreboardDisplaySlot() {
        return this.wrap(VanillaArg.SCOREBOARD_SLOT, 0, result -> {
            for (DisplaySlot s : DisplaySlot.values()) if (s.getId().equals(result)) return s;
            throw new IllegalStateException("unknown display slot " + result);
        });
    }

    @Override
    public ArgumentType<NamespacedKey> namespacedKey() {
        return this.wrap(VanillaArg.RESOURCE_LOCATION, 0, result -> NamespacedKey.fromString((String) result));
    }

    @Override
    public ArgumentType<Key> key() {
        return this.wrap(VanillaArg.RESOURCE_LOCATION, 0, result -> NamespacedKey.fromString((String) result));
    }

    @Override
    public ArgumentType<IntegerRangeProvider> integerRange() {
        return this.wrap(VanillaArg.INT_RANGE, 0, result -> {
            Range<Integer> range = convertToRange((VanillaArg.Range) result, Double::intValue);
            return (IntegerRangeProvider) () -> range;
        });
    }

    @Override
    public ArgumentType<DoubleRangeProvider> doubleRange() {
        return this.wrap(VanillaArg.FLOAT_RANGE, 0, result -> {
            Range<Double> range = convertToRange((VanillaArg.Range) result, d -> d);
            return (DoubleRangeProvider) () -> range;
        });
    }

    /** Paper convertToRange: 끝 없음 → all, 두 끝 → closed, 한 끝 → atMost·atLeast. */
    private static <C extends Comparable<C>> Range<C> convertToRange(VanillaArg.Range bounds, Function<Double, C> number) {
        if (bounds.min() == null && bounds.max() == null) return Range.all();
        if (bounds.min() != null && bounds.max() != null) return Range.closed(number.apply(bounds.min()), number.apply(bounds.max()));
        if (bounds.max() != null) return Range.atMost(number.apply(bounds.max()));
        return Range.atLeast(number.apply(bounds.min()));
    }

    @Override
    public ArgumentType<World> world() {
        return this.wrap(VanillaArg.DIMENSION, 0, result -> Compat.world((org.domi.furnace.api.world.World) result));
    }

    @Override
    public ArgumentType<GameMode> gameMode() {
        return this.wrap(VanillaArg.GAME_MODE, 0, result -> Objects.requireNonNull(GameMode.getByValue(((org.domi.furnace.api.entity.GameMode) result).id())));
    }

    @Override
    public ArgumentType<HeightMap> heightMap() {
        return this.wrap(VanillaArg.HEIGHTMAP, 0, result -> HeightMap.valueOf((String) result));
    }

    @Override
    public ArgumentType<UUID> uuid() {
        return this.wrap(VanillaArg.UUID, 0, result -> (UUID) result);
    }

    @Override
    public ArgumentType<Criteria> objectiveCriteria() {
        return this.wrap(VanillaArg.OBJECTIVE_CRITERIA, 0, result -> org.bukkit.craftbukkit.scoreboard.CraftCriteria.getFromBukkit((String) result));
    }

    @Override
    public ArgumentType<LookAnchor> entityAnchor() {
        return this.wrap(VanillaArg.ENTITY_ANCHOR, 0, result -> LookAnchor.valueOf((String) result));
    }

    @Override
    public ArgumentType<Integer> time(final int minTicks) {
        return this.wrap(VanillaArg.TIME, minTicks, result -> (Integer) result);
    }

    @Override
    public ArgumentType<Mirror> templateMirror() {
        return this.wrap(VanillaArg.TEMPLATE_MIRROR, 0, result -> Mirror.valueOf((String) result));
    }

    @Override
    public ArgumentType<StructureRotation> templateRotation() {
        return this.wrap(VanillaArg.TEMPLATE_ROTATION, 0, result -> StructureRotation.valueOf((String) result));
    }

    // 레지스트리 id 제안은 클라이언트가 동기화받은 레지스트리로 스스로 한다(minecraft:resource·resource_key)
    @Override
    public <T> ArgumentType<io.papermc.paper.registry.TypedKey<T>> resourceKey(io.papermc.paper.registry.RegistryKey<T> registryKey) {
        return new NativeWrapperArgumentType<>(registryType(VanillaArg.RESOURCE_KEY, registryKey),
                result -> io.papermc.paper.registry.TypedKey.create(registryKey, Key.key((String) result)));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T> ArgumentType<T> resource(io.papermc.paper.registry.RegistryKey<T> registryKey) {
        return new NativeWrapperArgumentType<>(registryType(VanillaArg.RESOURCE, registryKey), result -> {
            org.bukkit.Registry<?> registry = io.papermc.paper.registry.RegistryAccess.registryAccess().getRegistry((io.papermc.paper.registry.RegistryKey) registryKey);
            Object value = registry.get(NamespacedKey.fromString((String) result));
            if (value == null) throw new UnknownResource((String) result, registryKey.key().asString());
            return (T) value;
        });
    }

    private static CommandBuilder.ArgType.Vanilla registryType(VanillaArg kind, io.papermc.paper.registry.RegistryKey<?> registryKey) {
        return new CommandBuilder.ArgType.Vanilla(kind, 0, registryKey.key().asString());
    }

    /** 레지스트리에 없는 id. 읽개가 읽은 자리의 바닐라 오류(argument.resource.not_found)로 바꾼다. */
    private static final class UnknownResource extends RuntimeException {
        private final String id;
        private final String registry;

        UnknownResource(String id, String registry) {
            super(null, null, false, false);
            this.id = id;
            this.registry = registry;
        }
    }

    private <P> ArgumentType<P> wrap(VanillaArg kind, int option, ResultConverter<P> converter) {
        return new NativeWrapperArgumentType<>(new CommandBuilder.ArgType.Vanilla(kind, option), converter);
    }

    private static CommandRegistry registry() { return org.domi.furnace.api.Furnace.server().commands(); }

    /** 서버 오류(문구만) → Brigadier 오류. */
    private static <T> T resolve(java.util.function.Supplier<T> call) throws CommandSyntaxException {
        try {
            return call.get();
        } catch (CommandParseException e) {
            throw BrigadierCommands.syntaxError(e);
        }
    }

    @FunctionalInterface
    interface ResultConverter<R> {

        R convert(Object type) throws CommandSyntaxException;
    }

    /** Paper NativeWrapperArgumentType: 바닐라 형 하나 + 값 바꾸기. 클라이언트·자동완성·예시는 바닐라 형 그대로. */
    public static final class NativeWrapperArgumentType<P> implements ArgumentType<P> {

        private final CommandBuilder.ArgType.Vanilla nativeType;
        private final ResultConverter<P> converter;

        private NativeWrapperArgumentType(final CommandBuilder.ArgType.Vanilla nativeType, final ResultConverter<P> converter) {
            this.nativeType = nativeType;
            this.converter = converter;
        }

        /** 서버에 보일 바닐라 형(Paper nativeNmsArgumentType 자리). */
        public CommandBuilder.ArgType.Vanilla furnaceType() {
            return this.nativeType;
        }

        @Override
        public P parse(final StringReader reader) throws CommandSyntaxException {
            CommandBuilder.ArgReader r = new CommandBuilder.ArgReader() {
                public String input() { return reader.getString(); }
                public int cursor() { return reader.getCursor(); }
                public void cursor(int cursor) { reader.setCursor(cursor); }
            };
            Object raw;
            try {
                raw = registry().parseVanilla(this.nativeType, r);
            } catch (CommandParseException e) {
                throw BrigadierCommands.syntaxError(e);
            }
            try {
                return this.converter.convert(raw);
            } catch (UnknownResource u) {
                throw new com.mojang.brigadier.exceptions.DynamicCommandExceptionType(ignored -> io.papermc.paper.command.brigadier.MessageComponentSerializer.message()
                        .serialize(Component.translatable("argument.resource.not_found", Component.text(u.id), Component.text(u.registry))))
                        .createWithContext(reader, u.id);
            }
        }

        @Override
        public <S> CompletableFuture<Suggestions> listSuggestions(final CommandContext<S> context, final SuggestionsBuilder builder) {
            var view = context.getSource() instanceof CommandSourceStack s ? BrigadierCommands.view(s) : null;
            return registry().suggestVanilla(this.nativeType, view, builder.getInput(), builder.getStart())
                    .thenApply(list -> BrigadierCommands.suggestions(builder.getInput(), list));
        }

        @Override
        public Collection<String> getExamples() {
            return registry().vanillaExamples(this.nativeType);
        }
    }

    /** Paper SignedMessageResolverImpl. */
    record SignedMessageResolverImpl(VanillaArg.Message message) implements SignedMessageResolver {

        @Override
        public String content() {
            return this.message.text();
        }

        @Override
        public CompletableFuture<SignedMessage> resolveSignedMessage(final String argumentName, final CommandContext<CommandSourceStack> context) {
            final VanillaArg.Message response = context.getArgument(argumentName, SignedMessageResolverImpl.class).message;
            return org.domi.furnace.compat.CompatInternals.get().chat().commandMessage(BrigadierCommands.view(context.getSource()), argumentName, response)
                    .thenApply(org.domi.furnace.compat.paper.PaperChat::adventureView);
        }
    }

    @Override
    public ArgumentType<io.papermc.paper.command.brigadier.argument.resolvers.RotationResolver> rotation() {
        return this.wrap(VanillaArg.ROTATION, 0, result -> (io.papermc.paper.command.brigadier.argument.resolvers.RotationResolver) source -> {
            var p = resolve(() -> ((VanillaArg.Coordinates) result).resolve(BrigadierCommands.view(source)));
            return io.papermc.paper.math.Rotation.rotation((float) p.y(), (float) p.x());
        });
    }
}
