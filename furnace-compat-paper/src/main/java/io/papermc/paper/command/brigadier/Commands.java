package io.papermc.paper.command.brigadier;

import io.papermc.paper.InternalAPIBridge; // api-copy:import
import io.papermc.paper.plugin.bootstrap.BootstrapContext; // api-copy:import
import io.papermc.paper.plugin.bootstrap.PluginBootstrap; // api-copy:import
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager; // api-copy:import
import java.util.function.Predicate; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.Unmodifiable; // api-copy:import
import org.jspecify.annotations.Nullable; // api-copy:import
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.registrar.Registrar;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;

/**
 * Paper API: Brigadier 명령 등록기(LifecycleEvents.COMMANDS 처리기 안에서만 쓴다). 등록한 트리는 서버 명령 트리의 진짜 노드가 되어
 * /execute … run, 리다이렉트, 클라이언트 구문 강조·자동완성이 바닐라 명령과 같게 돈다.
 */
public interface Commands extends Registrar {

    static LiteralArgumentBuilder<CommandSourceStack> literal(final String literal) {
        return LiteralArgumentBuilder.literal(literal);
    }

    static <T> RequiredArgumentBuilder<CommandSourceStack, T> argument(final String name, final ArgumentType<T> argumentType) {
        return RequiredArgumentBuilder.argument(name, argumentType);
    }

    CommandDispatcher<CommandSourceStack> getDispatcher();

    default Set<String> register(final LiteralCommandNode<CommandSourceStack> node) {
        return this.register(node, null, Collections.emptyList());
    }

    default Set<String> register(final LiteralCommandNode<CommandSourceStack> node, final String description) {
        return this.register(node, description, Collections.emptyList());
    }

    default Set<String> register(final LiteralCommandNode<CommandSourceStack> node, final Collection<String> aliases) {
        return this.register(node, null, aliases);
    }

    Set<String> register(LiteralCommandNode<CommandSourceStack> node, String description, Collection<String> aliases);

    Set<String> register(PluginMeta pluginMeta, LiteralCommandNode<CommandSourceStack> node, String description, Collection<String> aliases);

    Set<String> registerWithFlags(PluginMeta pluginMeta, LiteralCommandNode<CommandSourceStack> node, String description, Collection<String> aliases, Set<CommandRegistrationFlag> flags);

    default Set<String> register(final String label, final BasicCommand basicCommand) {
        return this.register(label, null, Collections.emptyList(), basicCommand);
    }

    default Set<String> register(final String label, final String description, final BasicCommand basicCommand) {
        return this.register(label, description, Collections.emptyList(), basicCommand);
    }

    default Set<String> register(final String label, final Collection<String> aliases, final BasicCommand basicCommand) {
        return this.register(label, null, aliases, basicCommand);
    }

    Set<String> register(String label, String description, Collection<String> aliases, BasicCommand basicCommand);

    Set<String> register(PluginMeta pluginMeta, String label, String description, Collection<String> aliases, BasicCommand basicCommand);

    // api-copy:begin m2
    /**
     * Creates a restricted {@link Predicate} that wraps the given predicate.
     * <p>
     * A restricted predicate prevents execution in unattended contexts, such as from
     * chat click events. A warning is shown on the client before executing the command.
     * <p>
     * This is used by vanilla to prevent invocation of sensitive commands (like op) from
     * players without their knowledge.
     *
     * @param predicate the original predicate to wrap
     * @return a new predicate with restricted execution behavior
     */
    static Predicate<CommandSourceStack> restricted(final Predicate<CommandSourceStack> predicate) {
        return InternalAPIBridge.get().restricted(predicate);
    }
    // api-copy:end m2
}
