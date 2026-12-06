package io.papermc.paper.command.brigadier;

import java.util.Collection;
import java.util.Collections;
import org.bukkit.command.CommandSender;

/** Paper API: 이름 하나 + 남은 인자 줄로 받는 간단한 명령(paper-api 1.21.1 와 같다). */
@FunctionalInterface
public interface BasicCommand {

    void execute(CommandSourceStack commandSourceStack, String[] args);

    default Collection<String> suggest(final CommandSourceStack commandSourceStack, final String[] args) {
        return Collections.emptyList();
    }

    default boolean canUse(final CommandSender sender) {
        final String permission = this.permission();
        return permission == null || sender.hasPermission(permission);
    }

    default String permission() {
        return null;
    }
}
