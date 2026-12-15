package com.destroystokyo.paper.brigadier;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import java.util.function.Predicate;

/** Paper 1.21.1 API: Bukkit 명령을 Brigadier 로 감싼 것(옛 API, 지울 예정). */
@Deprecated(forRemoval = true, since = "1.20.6")
public interface BukkitBrigadierCommand<S extends BukkitBrigadierCommandSource> extends Command<S>, Predicate<S>, SuggestionProvider<S> {
}
