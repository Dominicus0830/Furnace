package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.compat.paper.fixtures.CommandProbe;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ParseResults;
import org.domi.furnace.server.command.brigadier.Suggestion;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paper ArgumentTypes(docs/roadmap/paper-lifecycle-bridge-2026-12-06.md 2단계): 바닐라 인자 형이 서버 읽개로 읽혀 Paper 와 같은 Bukkit 값이 되는지,
 * 출처로 푸는 값(좌표·선택자), 바닐라 오류 문구, 바닐라 자동완성, CustomArgumentType 의 바탕이 바닐라 형일 때.
 */
class PaperArgumentTypesTest {

    private static final String YML = """
            name: Args
            version: '1'
            main: ar.ArPlugin
            api-version: '1.21'
            """;

    private static final String PLUGIN = """
            package ar;
            import com.mojang.brigadier.Command;
            import com.mojang.brigadier.arguments.ArgumentType;
            import com.mojang.brigadier.builder.LiteralArgumentBuilder;
            import com.mojang.brigadier.context.CommandContext;
            import io.papermc.paper.command.brigadier.CommandSourceStack;
            import io.papermc.paper.command.brigadier.Commands;
            import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
            import io.papermc.paper.command.brigadier.argument.SignedMessageResolver;
            import io.papermc.paper.command.brigadier.argument.predicate.ItemStackPredicate;
            import io.papermc.paper.command.brigadier.argument.range.DoubleRangeProvider;
            import io.papermc.paper.command.brigadier.argument.range.IntegerRangeProvider;
            import io.papermc.paper.command.brigadier.argument.resolvers.BlockPositionResolver;
            import io.papermc.paper.command.brigadier.argument.resolvers.FinePositionResolver;
            import io.papermc.paper.command.brigadier.argument.resolvers.selector.EntitySelectorArgumentResolver;
            import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
            import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
            import java.util.*;
            import java.util.function.Function;
            import net.kyori.adventure.text.Component;
            import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
            import org.bukkit.Material;
            import org.bukkit.World;
            import org.bukkit.block.BlockState;
            import org.bukkit.inventory.ItemStack;
            import org.bukkit.plugin.java.JavaPlugin;
            public final class ArPlugin extends JavaPlugin {
                private static <T> LiteralArgumentBuilder<CommandSourceStack> sub(String name, ArgumentType<T> type, Class<T> cls, ThrowingFn<T> show) {
                    return Commands.literal(name).then(Commands.argument("v", type).executes(ctx -> {
                        Object shown;
                        try {
                            shown = show.apply(ctx.getArgument("v", cls), ctx);
                        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
                            throw ex;
                        } catch (Exception ex) {
                            throw new RuntimeException(ex);
                        }
                        ctx.getSource().getSender().sendMessage(name + "=" + shown);
                        return Command.SINGLE_SUCCESS;
                    }));
                }
                interface ThrowingFn<T> { Object apply(T t, CommandContext<CommandSourceStack> ctx) throws Exception; }
                @Override public void onEnable() {
                    getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, e -> {
                        var root = Commands.literal("args")
                            .then(sub("pos", ArgumentTypes.blockPosition(), BlockPositionResolver.class, (r, c) -> {
                                var p = r.resolve(c.getSource());
                                return p.blockX() + "," + p.blockY() + "," + p.blockZ();
                            }))
                            .then(sub("fine", ArgumentTypes.finePosition(), FinePositionResolver.class, (r, c) -> {
                                var p = r.resolve(c.getSource());
                                return p.x() + "," + p.y() + "," + p.z();
                            }))
                            .then(sub("finec", ArgumentTypes.finePosition(true), FinePositionResolver.class, (r, c) -> {
                                var p = r.resolve(c.getSource());
                                return p.x() + "," + p.y() + "," + p.z();
                            }))
                            .then(sub("uuid", ArgumentTypes.uuid(), UUID.class, (v, c) -> v))
                            .then(sub("world", ArgumentTypes.world(), World.class, (v, c) -> v.getName()))
                            .then(sub("gm", ArgumentTypes.gameMode(), org.bukkit.GameMode.class, (v, c) -> v))
                            .then(sub("ir", ArgumentTypes.integerRange(), IntegerRangeProvider.class, (v, c) -> v.range()))
                            .then(sub("dr", ArgumentTypes.doubleRange(), DoubleRangeProvider.class, (v, c) -> v.range()))
                            .then(sub("time", ArgumentTypes.time(), Integer.class, (v, c) -> v))
                            .then(sub("key", ArgumentTypes.namespacedKey(), org.bukkit.NamespacedKey.class, (v, c) -> v))
                            .then(sub("hm", ArgumentTypes.heightMap(), org.bukkit.HeightMap.class, (v, c) -> v))
                            .then(sub("anchor", ArgumentTypes.entityAnchor(), io.papermc.paper.entity.LookAnchor.class, (v, c) -> v))
                            .then(sub("mirror", ArgumentTypes.templateMirror(), org.bukkit.block.structure.Mirror.class, (v, c) -> v))
                            .then(sub("ench", ArgumentTypes.resource(io.papermc.paper.registry.RegistryKey.ENCHANTMENT), org.bukkit.enchantments.Enchantment.class, (v, c) -> v.getKey()))
                            .then(sub("enchkey", (com.mojang.brigadier.arguments.ArgumentType<Object>) (com.mojang.brigadier.arguments.ArgumentType<?>) ArgumentTypes.resourceKey(io.papermc.paper.registry.RegistryKey.ENCHANTMENT), Object.class, (v, c) -> ((io.papermc.paper.registry.TypedKey<?>) v).key()))
                            .then(sub("rot", ArgumentTypes.templateRotation(), org.bukkit.block.structure.StructureRotation.class, (v, c) -> v))
                            .then(sub("slot", ArgumentTypes.scoreboardDisplaySlot(), org.bukkit.scoreboard.DisplaySlot.class, (v, c) -> v.name()))
                            .then(sub("crit", ArgumentTypes.objectiveCriteria(), org.bukkit.scoreboard.Criteria.class, (v, c) -> v.getName()))
                            .then(sub("item", ArgumentTypes.itemStack(), ItemStack.class, (v, c) -> v.getType() + " x" + v.getAmount()))
                            .then(sub("ip", ArgumentTypes.itemPredicate(), ItemStackPredicate.class,
                                (v, c) -> v.test(new ItemStack(Material.DIAMOND)) + "/" + v.test(new ItemStack(Material.DIRT))))
                            .then(sub("block", ArgumentTypes.blockState(), BlockState.class, (v, c) -> v.getBlockData().getAsString()))
                            .then(sub("color", ArgumentTypes.namedColor(), net.kyori.adventure.text.format.NamedTextColor.class, (v, c) -> v))
                            .then(sub("comp", ArgumentTypes.component(), Component.class, (v, c) -> PlainTextComponentSerializer.plainText().serialize(v)))
                            .then(sub("style", ArgumentTypes.style(), net.kyori.adventure.text.format.Style.class,
                                (v, c) -> v.hasDecoration(net.kyori.adventure.text.format.TextDecoration.BOLD)))
                            .then(sub("pl", ArgumentTypes.player(), PlayerSelectorArgumentResolver.class, (v, c) -> v.resolve(c.getSource()).size()))
                            .then(sub("ents", ArgumentTypes.entities(), EntitySelectorArgumentResolver.class, (v, c) -> v.resolve(c.getSource()).size()))
                            .then(sub("say", ArgumentTypes.signedMessage(), SignedMessageResolver.class,
                                (v, c) -> v.content() + "|" + v.resolveSignedMessage("v", c).get().message()))
                            .then(sub("wn", new WorldName(), String.class, (v, c) -> v));
                        e.registrar().register(root.build());
                    });
                }
            }
            """;

    private static final String WORLD_NAME = """
            package ar;
            import com.mojang.brigadier.arguments.ArgumentType;
            import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
            import io.papermc.paper.command.brigadier.argument.CustomArgumentType;
            import org.bukkit.World;
            public final class WorldName implements CustomArgumentType.Converted<String, World> {
                @Override public String convert(World w) { return "name:" + w.getName(); }
                @Override public ArgumentType<World> getNativeType() { return ArgumentTypes.world(); }
            }
            """;

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { CommandProbe.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("ar.jar"), YML, Map.of("ar.ArPlugin", PLUGIN, "ar.WorldName", WORLD_NAME));
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    private static List<String> lines(FurnaceTestServer server, String command) {
        return server.execute(command).lines();
    }

    private static List<String> complete(FurnaceTestServer server, String input) {
        var core = server.internals();
        ParseResults<CommandSource> parse = core.commands().getDispatcher().parse(input, CommandSource.console(core));
        List<String> out = new ArrayList<>();
        for (Suggestion s : core.commands().getDispatcher().getCompletionSuggestions(parse).orTimeout(10, TimeUnit.SECONDS).join().getList()) out.add(s.getText());
        return out;
    }

    @Test
    void positionsResolveAgainstTheSource() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(List.of("pos=11,64,-6"), lines(server, "execute positioned 10 64 -5 run args pos ~1 ~ ~-1"));
            assertEquals(List.of("fine=1.0,2.0,3.0"), lines(server, "args fine 1 2 3"), "finePosition() 은 가운데 맞춤 없음(Paper)");
            assertEquals(List.of("finec=1.5,2.0,3.5"), lines(server, "args finec 1 2 3"));
        }
    }

    @Test
    void simpleValuesBecomeBukkitValues() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(List.of("uuid=dd12be42-52a9-4a91-a8a1-11c01849e498"), lines(server, "args uuid dd12be42-52a9-4a91-a8a1-11c01849e498"));
            assertEquals("Invalid UUID", lines(server, "args uuid zz").get(0).split("\n")[0]);
            assertEquals(List.of("gm=CREATIVE"), lines(server, "args gm creative"));
            assertEquals(List.of("ir=[1..5]"), lines(server, "args ir 1..5"));
            assertEquals(List.of("ir=(-∞..3]"), lines(server, "args ir ..3"));
            assertEquals(List.of("dr=[0.5..+∞)"), lines(server, "args dr 0.5.."));
            assertEquals(List.of("time=48000"), lines(server, "args time 2d"));
            assertEquals(List.of("key=minecraft:stone"), lines(server, "args key stone"));
            assertEquals(List.of("hm=WORLD_SURFACE"), lines(server, "args hm world_surface"));
            assertEquals(List.of("anchor=EYES"), lines(server, "args anchor eyes"));
            assertEquals(List.of("mirror=LEFT_RIGHT"), lines(server, "args mirror left_right"));
            assertEquals(List.of("rot=CLOCKWISE_180"), lines(server, "args rot 180"));
            assertEquals(List.of("slot=SIDEBAR_TEAM_RED"), lines(server, "args slot sidebar.team.red"));
            assertEquals(List.of("crit=dummy"), lines(server, "args crit dummy"));
            assertEquals(List.of("color=red"), lines(server, "args color red"));
            assertEquals(List.of("comp=hi"), lines(server, "args comp {\"text\":\"hi\"}"));
            assertEquals(List.of("style=true"), lines(server, "args style {\"bold\":true}"));
        }
    }

    @Test
    void registryArguments() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(List.of("ench=minecraft:sharpness"), lines(server, "args ench sharpness"));
            assertEquals("Can't find element 'minecraft:nope' of type 'minecraft:enchantment'", lines(server, "args ench nope").get(0).split("\n")[0], "없는 값은 읽기 오류");
            assertEquals(List.of("enchkey=minecraft:nope"), lines(server, "args enchkey nope"), "키 인자는 있는지 보지 않는다");
        }
    }

    @Test
    void itemsBlocksAndWorlds() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(List.of("item=DIAMOND x1"), lines(server, "args item diamond"));
            assertEquals(List.of("ip=true/false"), lines(server, "args ip minecraft:diamond"));
            assertEquals(List.of("block=minecraft:oak_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]"),
                    lines(server, "args block oak_stairs[facing=east]"));
            String overworld = server.execute("args world minecraft:overworld").lines().get(0);
            assertTrue(overworld.startsWith("world="), overworld);
            assertEquals("Unknown dimension 'minecraft:nope'", lines(server, "args world minecraft:nope").get(0), "없는 차원은 읽기 오류(Paper)");
            assertEquals(List.of("wn=name:" + overworld.substring("world=".length())), lines(server, "args wn minecraft:overworld"), "바탕이 바닐라 형인 사용자 인자");
        }
    }

    @Test
    void selectorsAndMessages() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals("No player was found", lines(server, "args pl @p").get(0), "resolve 가 던진 오류는 바닐라 문구 그대로");
            assertEquals(List.of("ents=0"), lines(server, "args ents @e[type=minecraft:pig]"));
            List<String> summoned = lines(server, "summon minecraft:pig 0 100 0");
            // region 이 가진 엔티티도 바로 고른다(전역 스레드의 빌림 구간)
            assertEquals(List.of("ents=1"), lines(server, "args ents @e[type=minecraft:pig]"), "summon: " + summoned);
            assertEquals(List.of("ents=0"), lines(server, "args ents @s"), "콘솔은 실행 엔티티 없음");
            assertEquals(List.of("say=hello @e there|hello @e there"), lines(server, "args say hello @e there"));
        }
    }

    @Test
    void vanillaSuggestionsComeFromTheServerArgument() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(List.of("adventure", "creative", "spectator", "survival"), complete(server, "args gm "));
            assertEquals(List.of("left_right"), complete(server, "args mirror l"));
            List<String> worlds = complete(server, "args wn ");
            assertTrue(worlds.contains("minecraft:overworld"), "사용자 인자는 바탕 바닐라 형의 자동완성: " + worlds);
        }
    }
}
