package io.papermc.paper.text;

import java.io.IOException;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;

/** Paper API: 서버 쪽 컴포넌트 도구 — 모두 {@link org.bukkit.UnsafeValues} 에 맡긴다(Paper 1.21.1 몸통과 같다). */
public final class PaperComponents {

    private PaperComponents() {
        throw new RuntimeException("PaperComponents is not to be instantiated!");
    }

    public static Component resolveWithContext(Component input, CommandSender context, Entity scoreboardSubject) throws IOException {
        return resolveWithContext(input, context, scoreboardSubject, true);
    }

    public static Component resolveWithContext(Component input, CommandSender context, Entity scoreboardSubject, boolean bypassPermissions) throws IOException {
        return Bukkit.getUnsafe().resolveWithContext(input, context, scoreboardSubject, bypassPermissions);
    }

    public static ComponentFlattener flattener() { return Bukkit.getUnsafe().componentFlattener(); }

    @Deprecated(forRemoval = true)
    @SuppressWarnings("removal")
    public static PlainComponentSerializer plainSerializer() { return Bukkit.getUnsafe().plainComponentSerializer(); }

    @Deprecated(forRemoval = true)
    public static PlainTextComponentSerializer plainTextSerializer() { return Bukkit.getUnsafe().plainTextSerializer(); }

    @Deprecated(forRemoval = true)
    public static GsonComponentSerializer gsonSerializer() { return Bukkit.getUnsafe().gsonComponentSerializer(); }

    @Deprecated(forRemoval = true)
    public static GsonComponentSerializer colorDownsamplingGsonSerializer() { return Bukkit.getUnsafe().colorDownsamplingGsonComponentSerializer(); }

    @Deprecated(forRemoval = true)
    public static LegacyComponentSerializer legacySectionSerializer() { return Bukkit.getUnsafe().legacyComponentSerializer(); }
}
