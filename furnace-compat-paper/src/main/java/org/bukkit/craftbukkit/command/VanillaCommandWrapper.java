package org.bukkit.craftbukkit.command;

import com.mojang.brigadier.tree.CommandNode;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.command.defaults.BukkitCommand;

/**
 * Paper {@code VanillaCommandWrapper}: 바닐라 명령 노드를 Bukkit 명령으로 비춘 것. 권한 이름 규칙({@link #getPermission})은 Paper 와 같고(NMS 몸통이 부른다),
 * 실행·자동완성도 Paper 처럼 서버 명령 관리자({@code MinecraftServer#getCommands} — 서버 명령 트리)로 한다.
 */
public class VanillaCommandWrapper extends BukkitCommand {

    public final CommandNode<CommandSourceStack> vanillaCommand;

    public VanillaCommandWrapper(String name, String description, String usageMessage, List<String> aliases, CommandNode<CommandSourceStack> vanillaCommand) {
        super(name, description, usageMessage, aliases);
        this.vanillaCommand = vanillaCommand;
    }

    public VanillaCommandWrapper(net.minecraft.commands.Commands dispatcher, CommandNode<CommandSourceStack> vanillaCommand) {
        super(vanillaCommand.getName(), "A Mojang provided command.", vanillaCommand.getUsageText(), List.of());
        this.vanillaCommand = vanillaCommand;
        this.setPermission(getPermission(vanillaCommand));
    }

    net.minecraft.commands.Commands commands() { return net.minecraft.server.MinecraftServer.getServer().getCommands(); }

    /** Paper: 권한이 있으면 이 명령 이름으로 다시 쓴 줄을 서버 명령 큐로(타이밍 이름은 친 이름). 늘 true. */
    @Override
    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        if (!testPermission(sender)) return true;
        CommandSourceStack listener = getListener(sender);
        commands().performPrefixedCommand(listener, toDispatcher(args, getName()), toDispatcher(args, commandLabel));
        return true;
    }

    /** Paper: 이 명령 이름으로 다시 쓴 줄의 자동완성 글(이미 끝난 후보만 — Paper 도 기다리지 않는다). */
    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args, Location location) throws IllegalArgumentException {
        com.google.common.base.Preconditions.checkArgument(sender != null, "Sender cannot be null");
        com.google.common.base.Preconditions.checkArgument(args != null, "Arguments cannot be null");
        com.google.common.base.Preconditions.checkArgument(alias != null, "Alias cannot be null");
        CommandSourceStack listener = getListener(sender);
        com.mojang.brigadier.ParseResults<CommandSourceStack> parsed = commands().getDispatcher().parse(toDispatcher(args, getName()), listener);
        List<String> results = new java.util.ArrayList<>();
        commands().getDispatcher().getCompletionSuggestions(parsed).thenAccept(s -> s.getList().forEach(x -> results.add(x.getText())));
        return results;
    }

    /** Paper getListener: 보낸 쪽의 명령 출처(모든 보낸이를 감싼다 — 엔티티·블록·콘솔·원격 콘솔). */
    public static CommandSourceStack getListener(CommandSender sender) {
        return CommandSourceStack.furnaceOf(sender);
    }

    /** Paper toDispatcher: 이름 + (" " + 인자들). */
    private String toDispatcher(String[] args, String name) {
        return name + (args.length > 0 ? " " + String.join(" ", args) : "");
    }

    /** Paper: 넘겨받은(redirect) 끝 노드의 이름으로 {@code minecraft.command.<이름>}(기본 네임스페이스는 뗀다). */
    public static String getPermission(CommandNode<CommandSourceStack> vanillaCommand) {
        while (vanillaCommand.getRedirect() != null) {
            vanillaCommand = vanillaCommand.getRedirect();
        }
        return "minecraft.command." + stripDefaultNamespace(vanillaCommand.getName());
    }

    private static String stripDefaultNamespace(String name) {
        final String prefix = "minecraft:";
        return name.startsWith(prefix) ? name.substring(prefix.length()) : name;
    }

    @Override
    public boolean canBeOverriden() {
        return true;
    }

    @Override
    public boolean isRegistered() {
        return true;
    }
}
