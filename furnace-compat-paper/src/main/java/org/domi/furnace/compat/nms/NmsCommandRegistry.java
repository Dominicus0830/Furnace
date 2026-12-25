package org.domi.furnace.compat.nms;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.function.Predicate;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;

/**
 * 바닐라 {@code Commands} 생성자·validate 의 몸통(Paper 차례 그대로). 명령 클래스는 전체 껍데기(Paper 몸통)라 이름으로 부른다.
 */
public final class NmsCommandRegistry {

    private NmsCommandRegistry() {}

    /** 이름 끝의 {@code +} 는 빌드 문맥을 받는 register. */
    private static final String[] COMMON = {"AdvancementCommands", "AttributeCommand+", "ExecuteCommand+", "BossBarCommands+", "ClearInventoryCommands+",
            "CloneCommands+", "DamageCommand+", "data.DataCommands", "DataPackCommand", "DebugCommand", "DefaultGameModeCommands", "DifficultyCommand",
            "EffectCommands+", "EmoteCommands", "EnchantCommand+", "ExperienceCommand", "FillCommand+", "FillBiomeCommand+", "ForceLoadCommand",
            "FunctionCommand", "GameModeCommand", "GameRuleCommand+", "GiveCommand+", "HelpCommand", "ItemCommands+", "KickCommand", "KillCommand",
            "ListPlayersCommand", "LocateCommand+", "LootCommand+", "MsgCommand", "ParticleCommand+", "PlaceCommand", "PlaySoundCommand", "RandomCommand",
            "ReloadCommand", "RecipeCommand", "ReturnCommand", "RideCommand", "RotateCommand", "SayCommand", "ScheduleCommand", "ScoreboardCommand+", "SeedCommand",
            "SetBlockCommand+", "SetSpawnCommand", "SetWorldSpawnCommand", "SpectateCommand", "SpreadPlayersCommand", "StopSoundCommand",
            "SummonCommand+", "TagCommand", "TeamCommand+", "TeamMsgCommand", "TeleportCommand", "TellRawCommand+", "TickCommand", "TimeCommand",
            "TitleCommand+", "TriggerCommand", "WeatherCommand", "WorldBorderCommand"};
    private static final String[] DEDICATED = {"BanIpCommands", "BanListCommands", "BanPlayerCommands", "DeOpCommands", "OpCommand", "PardonCommand",
            "PardonIpCommand", "PerfCommand", "SaveAllCommand", "SaveOffCommand", "SaveOnCommand", "SetPlayerIdleTimeoutCommand", "StopCommand",
            "TransferCommand", "WhitelistCommand"};

    public static CommandDispatcher<CommandSourceStack> build(boolean seedNeedsPermission, boolean dedicated, boolean integrated, CommandBuildContext context) {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        for (String name : COMMON) register(dispatcher, name, context, seedNeedsPermission);
        // Paper: 플라이트 레코더가 있는 JVM 에만 /jfr
        if (ModuleLayer.boot().findModule("jdk.jfr").isPresent()) register(dispatcher, "JfrCommand", context, seedNeedsPermission);
        if (dedicated) for (String name : DEDICATED) register(dispatcher, name, context, seedNeedsPermission);
        if (integrated) register(dispatcher, "PublishCommand", context, seedNeedsPermission);
        finish(dispatcher);
        return dispatcher;
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher, String name, CommandBuildContext context, boolean seedFlag) {
        boolean takesContext = name.endsWith("+");
        String simple = takesContext ? name.substring(0, name.length() - 1) : name;
        try {
            Class<?> type = Class.forName("net.minecraft.server.commands." + simple, true, NmsCommandRegistry.class.getClassLoader());
            if (simple.equals("SeedCommand")) {
                type.getMethod("register", CommandDispatcher.class, boolean.class).invoke(null, dispatcher, seedFlag);
            } else if (takesContext) {
                type.getMethod("register", CommandDispatcher.class, CommandBuildContext.class).invoke(null, dispatcher, context);
            } else {
                type.getMethod("register", CommandDispatcher.class).invoke(null, dispatcher);
            }
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error err) throw err;
            throw new IllegalStateException(simple + ".register", e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(simple + ".register", e);
        }
    }

    /** Paper 생성자 뒷부분: 조건 없는 뿌리에 {@code minecraft.command.<이름>} 권한 조건, 넘겨주는 뿌리의 {@code minecraft:} 별칭, 서버 실행. */
    private static void finish(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Brigadier 의 조건 없는 노드는 모두 같은 람다 객체를 든다
        Predicate<CommandSourceStack> unrestricted = LiteralArgumentBuilder.<CommandSourceStack>literal("furnace").getRequirement();
        Field requirement = field(CommandNode.class, "requirement");
        for (CommandNode<CommandSourceStack> node : dispatcher.getRoot().getChildren()) {
            if (node.getRequirement() == unrestricted) {
                Predicate<CommandSourceStack> permitted = stack -> stack.getBukkitSender().hasPermission(org.bukkit.craftbukkit.command.VanillaCommandWrapper.getPermission(node));
                set(requirement, node, permitted);
            }
        }
        for (CommandNode<CommandSourceStack> node : new ArrayList<>(dispatcher.getRoot().getChildren())) {
            CommandNode<CommandSourceStack> target = node.getRedirect();
            if (target != null) {
                dispatcher.register(LiteralArgumentBuilder.<CommandSourceStack>literal("minecraft:" + node.getName())
                        .executes(node.getCommand()).requires(node.getRequirement()).redirect(target.getRedirect() == null ? target : target.getRedirect()));
            }
        }
        var server = net.minecraft.server.MinecraftServer.getServer().getCommands().getDispatcher().getRoot();
        Field command = field(CommandNode.class, "command");
        for (CommandNode<CommandSourceStack> node : dispatcher.getRoot().getChildren()) {
            if (server.getChild(node.getName()) != null) routeToServer(command, node, java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()));
        }
    }

    /** 실행은 입력 줄 그대로 서버 명령 큐로. */
    private static void routeToServer(Field command, CommandNode<CommandSourceStack> node, java.util.Set<Object> seen) {
        if (!seen.add(node)) return;
        if (node.getCommand() != null) {
            Command<CommandSourceStack> line = c -> {
                String input = c.getInput();
                org.domi.furnace.compat.command.BrigadierCommands.performLine(input.startsWith("/") ? input.substring(1) : input, c.getSource());
                return Command.SINGLE_SUCCESS;
            };
            set(command, node, line);
        }
        for (CommandNode<CommandSourceStack> child : node.getChildren()) routeToServer(command, child, seen);
    }

    /** 바닐라 createValidationContext(서버 레지스트리). */
    public static CommandBuildContext validationContext() {
        try {
            Method simple = CommandBuildContext.class.getMethod("simple", net.minecraft.core.HolderLookup.Provider.class, net.minecraft.world.flag.FeatureFlagSet.class);
            return (CommandBuildContext) simple.invoke(null, net.minecraft.server.MinecraftServer.getServer().registryAccess(),
                    net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("CommandBuildContext.simple", e);
        }
    }

    private static Field field(Class<?> type, String name) {
        try {
            Field f = type.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(type.getName() + "." + name, e);
        }
    }

    private static void set(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(field.getName(), e);
        }
    }
}
