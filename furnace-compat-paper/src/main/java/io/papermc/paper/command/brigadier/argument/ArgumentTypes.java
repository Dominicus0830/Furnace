package io.papermc.paper.command.brigadier.argument;

import io.papermc.paper.command.brigadier.argument.predicate.BlockInWorldPredicate; // api-copy:import
import io.papermc.paper.command.brigadier.argument.resolvers.AngleResolver; // api-copy:import
import io.papermc.paper.command.brigadier.argument.resolvers.ColumnBlockPositionResolver; // api-copy:import
import io.papermc.paper.command.brigadier.argument.resolvers.ColumnFinePositionResolver; // api-copy:import
import java.util.Set; // api-copy:import
import net.kyori.adventure.text.format.TextColor; // api-copy:import
import org.bukkit.Axis; // api-copy:import
import io.papermc.paper.command.brigadier.argument.resolvers.RotationResolver; // api-copy:import
import io.papermc.paper.registry.RegistryKey; // api-copy:import
import io.papermc.paper.registry.TypedKey; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import static io.papermc.paper.command.brigadier.argument.VanillaArgumentProvider.provider; // api-copy:import
import com.mojang.brigadier.arguments.ArgumentType;
import io.papermc.paper.command.brigadier.argument.predicate.ItemStackPredicate;
import io.papermc.paper.command.brigadier.argument.range.DoubleRangeProvider;
import io.papermc.paper.command.brigadier.argument.range.IntegerRangeProvider;
import io.papermc.paper.command.brigadier.argument.resolvers.BlockPositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.FinePositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.PlayerProfileListResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.EntitySelectorArgumentResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import io.papermc.paper.entity.LookAnchor;
import java.util.UUID;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;

/**
 * Paper API: 바닐라 명령 인자 형. 플러그인 명령 트리(Commands)에 쓰면 클라이언트에는 바닐라 형으로 보이고, 읽은 값은 Bukkit 값으로 바뀐다.
 */
public final class ArgumentTypes {

    public static ArgumentType<EntitySelectorArgumentResolver> entity() {
        return provider().entity();
    }

    public static ArgumentType<EntitySelectorArgumentResolver> entities() {
        return provider().entities();
    }

    public static ArgumentType<PlayerSelectorArgumentResolver> player() {
        return provider().player();
    }

    public static ArgumentType<PlayerSelectorArgumentResolver> players() {
        return provider().players();
    }

    public static ArgumentType<PlayerProfileListResolver> playerProfiles() {
        return provider().playerProfiles();
    }

    public static ArgumentType<BlockPositionResolver> blockPosition() {
        return provider().blockPosition();
    }

    public static ArgumentType<FinePositionResolver> finePosition() {
        return finePosition(false);
    }

    public static ArgumentType<FinePositionResolver> finePosition(final boolean centerIntegers) {
        return provider().finePosition(centerIntegers);
    }

    public static ArgumentType<BlockState> blockState() {
        return provider().blockState();
    }

    public static ArgumentType<ItemStack> itemStack() {
        return provider().itemStack();
    }

    public static ArgumentType<ItemStackPredicate> itemPredicate() {
        return provider().itemStackPredicate();
    }

    public static ArgumentType<NamedTextColor> namedColor() {
        return provider().namedColor();
    }

    public static ArgumentType<Component> component() {
        return provider().component();
    }

    public static ArgumentType<Style> style() {
        return provider().style();
    }

    public static ArgumentType<SignedMessageResolver> signedMessage() {
        return provider().signedMessage();
    }

    public static ArgumentType<DisplaySlot> scoreboardDisplaySlot() {
        return provider().scoreboardDisplaySlot();
    }

    public static ArgumentType<NamespacedKey> namespacedKey() {
        return provider().namespacedKey();
    }
    // include both key types as we are slowly moving to use adventure's key
    public static ArgumentType<Key> key() {
        return provider().key();
    }

    public static ArgumentType<IntegerRangeProvider> integerRange() {
        return provider().integerRange();
    }

    public static ArgumentType<DoubleRangeProvider> doubleRange() {
        return provider().doubleRange();
    }

    public static ArgumentType<World> world() {
        return provider().world();
    }

    public static ArgumentType<GameMode> gameMode() {
        return provider().gameMode();
    }

    public static ArgumentType<HeightMap> heightMap() {
        return provider().heightMap();
    }

    public static ArgumentType<UUID> uuid() {
        return provider().uuid();
    }

    public static ArgumentType<Criteria> objectiveCriteria() {
        return provider().objectiveCriteria();
    }

    public static ArgumentType<LookAnchor> entityAnchor() {
        return provider().entityAnchor();
    }

    public static ArgumentType<Integer> time() {
        return time(0);
    }

    public static ArgumentType<Integer> time(final int mintime) {
        return provider().time(mintime);
    }

    public static ArgumentType<Mirror> templateMirror() {
        return provider().templateMirror();
    }

    public static ArgumentType<StructureRotation> templateRotation() {
        return provider().templateRotation();
    }

    /** 레지스트리 키 인자(값이 있는지는 보지 않는다). */
    public static <T> ArgumentType<TypedKey<T>> resourceKey(final RegistryKey<T> registryKey) {
        return provider().resourceKey(registryKey);
    }

    /** 레지스트리 값 인자(없는 id 는 읽기 오류). */
    public static <T> ArgumentType<T> resource(final RegistryKey<T> registryKey) {
        return provider().resource(registryKey);
    }

    private static VanillaArgumentProvider provider() {
        return VanillaArgumentProvider.provider();
    }

    private ArgumentTypes() {
    }

    /**
     * A rotation argument.
     *
     * @return rotation argument
     */
    public static ArgumentType<RotationResolver> rotation() {
        return provider().rotation();
    }

    // api-copy:begin m3
    /**
     * A column block position argument.
     * 
     * @return column block position argument
     */
    @ApiStatus.Experimental
    public static ArgumentType<ColumnBlockPositionResolver> columnBlockPosition() {
        return provider().columnBlockPosition();
    }
    // api-copy:end m3

    // api-copy:begin m4
    /**
     * A block predicate argument.
     * 
     * @return block predicate argument
     */
    @ApiStatus.Experimental
    public static ArgumentType<BlockInWorldPredicate> blockInWorldPredicate() {
        return provider().blockInWorldPredicate();
    }
    // api-copy:end m4

    // api-copy:begin m5
    /**
     * A column fine position argument.
     *
     * @return column fine position argument
     * @see #columnFinePosition(boolean) to center whole numbers
     */
    @ApiStatus.Experimental
    public static ArgumentType<ColumnFinePositionResolver> columnFinePosition() {
        return columnFinePosition(false);
    }
    // api-copy:end m5

    // api-copy:begin m6
    /**
     * A column fine position argument.
     *
     * @param centerIntegers if whole numbers should be centered (+0.5)
     * @return column fine position argument
     */
    @ApiStatus.Experimental
    public static ArgumentType<ColumnFinePositionResolver> columnFinePosition(final boolean centerIntegers) {
        return provider().columnFinePosition(centerIntegers);
    }
    // api-copy:end m6

    // api-copy:begin m7
    /**
     * An angle argument.
     *
     * @return angle argument
     */
    @ApiStatus.Experimental
    public static ArgumentType<AngleResolver> angle() {
        return provider().angle();
    }
    // api-copy:end m7

    // api-copy:begin m8
    /**
     * An argument used to resolve a set of axes.
     *
     * @return a set of axes.
     * @see org.bukkit.Axis
     */
    @ApiStatus.Experimental
    public static ArgumentType<AxisSet> axes() {
        return provider().axes();
    }
    // api-copy:end m8

    // api-copy:begin m9
    /**
     * A hex color argument.
     *
     * @return argument
     */
    public static ArgumentType<TextColor> hexColor() {
        return provider().hexColor();
    }
    // api-copy:end m9
}
