package io.papermc.paper.command.brigadier.argument;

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
 * resource·resourceKey(레지스트리 값)는 Paper 레지스트리 API(RegistryKey)와 함께 들어온다.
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
}
