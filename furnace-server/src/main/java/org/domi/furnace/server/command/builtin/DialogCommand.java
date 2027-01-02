// /dialog show|clear.
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.Collection;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.arguments.EntityArgument;
import org.domi.furnace.server.command.arguments.ResourceOrIdArgument;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.dialog.Dialogs;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.ClearDialog;
import org.domi.furnace.server.net.protocol.play.ShowDialog;

@VanillaPort("net.minecraft.server.commands.DialogCommand")
public final class DialogCommand {

    private DialogCommand() {}

    public static void register(CommandDispatcher<CommandSource> d) {
        d.register(literal("dialog").requires(CommandSource.needs(2))
                .then(literal("show").then(argument("targets", EntityArgument.players())
                        .then(argument("dialog", ResourceOrIdArgument.dialog()).executes(c -> {
                            ResourceOrIdArgument.Ref ref = ResourceOrIdArgument.get(c, "dialog");
                            ShowDialog packet = ref.id() != null ? Dialogs.byId(ref.id()) : Dialogs.inlineDecoded(ref.dialog());
                            if (packet == null) throw ResourceOrIdArgument.missing("minecraft:dialog", ref.id());
                            Collection<Player> targets = EntityArgument.getPlayers(c, "targets");
                            for (Player p : targets) p.send(packet);
                            report(c.getSource(), "commands.dialog.show", targets);
                            return targets.size();
                        }))))
                .then(literal("clear").then(argument("targets", EntityArgument.players()).executes(c -> {
                    Collection<Player> targets = EntityArgument.getPlayers(c, "targets");
                    ClearDialog packet = new ClearDialog();
                    for (Player p : targets) p.send(packet);
                    report(c.getSource(), "commands.dialog.clear", targets);
                    return targets.size();
                }))));
    }

    private static void report(CommandSource s, String key, Collection<Player> targets) {
        if (targets.size() == 1) {
            Player only = targets.iterator().next();
            s.sendSuccess(() -> Text.translatable(key + ".single", only.displayName()), true);
        } else {
            s.sendSuccess(() -> Text.translatable(key + ".multiple", targets.size()), true);
        }
    }
}
