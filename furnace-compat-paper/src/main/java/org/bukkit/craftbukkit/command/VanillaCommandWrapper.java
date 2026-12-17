package org.bukkit.craftbukkit.command;

import com.mojang.brigadier.tree.CommandNode;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.command.defaults.BukkitCommand;

/**
 * Paper {@code VanillaCommandWrapper}: 바닐라 명령 노드를 Bukkit 명령으로 비춘 것. 권한 이름 규칙({@link #getPermission})은 Paper 와 같고(NMS 몸통이 부른다),
 * 실행·자동완성은 Furnace 가 바닐라 명령 트리를 따로 돌리므로 이 감싸개로는 하지 않는다(Paper 의 Commands#performPrefixedCommand 대신 — 불러 주면 예외로 알린다).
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

    @Override
    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        throw new UnsupportedOperationException("VanillaCommandWrapper#execute is not supported: Furnace runs vanilla commands through its own command tree");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args, Location location) throws IllegalArgumentException {
        throw new UnsupportedOperationException("VanillaCommandWrapper#tabComplete is not supported: Furnace completes vanilla commands through its own command tree");
    }

    public static CommandSourceStack getListener(CommandSender sender) {
        throw new UnsupportedOperationException("Cannot make " + sender + " a vanilla command listener");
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
