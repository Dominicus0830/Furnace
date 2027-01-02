// /datapack · /reload (바닐라 DataPackCommand · ReloadCommand).
package org.domi.furnace.server.command.builtin;

import org.domi.furnace.server.command.arguments.ComponentArgument;
import org.domi.furnace.server.command.ComponentUtils;
import org.domi.furnace.api.GameVersion;
import com.google.gson.stream.JsonWriter;
import com.google.gson.internal.Streams;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import java.util.regex.Pattern;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.io.BufferedWriter;
import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ForkJoinPool;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.Dynamic2CommandExceptionType;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.SuggestionProvider;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.FeatureFlags;
import org.domi.furnace.server.data.Pack;
import org.domi.furnace.server.data.PackRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.commands.DataPackCommand", "net.minecraft.server.commands.ReloadCommand"})
public final class DataPackCommands {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    private static final DynamicCommandExceptionType ERROR_UNKNOWN_PACK = new DynamicCommandExceptionType(p -> Text.translatable("commands.datapack.unknown", p));
    private static final DynamicCommandExceptionType ERROR_PACK_ALREADY_ENABLED = new DynamicCommandExceptionType(p -> Text.translatable("commands.datapack.enable.failed", p));
    private static final DynamicCommandExceptionType ERROR_PACK_ALREADY_DISABLED = new DynamicCommandExceptionType(p -> Text.translatable("commands.datapack.disable.failed", p));
    private static final DynamicCommandExceptionType ERROR_CANNOT_DISABLE_FEATURE = new DynamicCommandExceptionType(p -> Text.translatable("commands.datapack.disable.failed.feature", p));
    private static final Dynamic2CommandExceptionType ERROR_PACK_FEATURES_NOT_ENABLED =
        new Dynamic2CommandExceptionType((p, f) -> Text.translatable("commands.datapack.enable.failed.no_flags", p, f));

    private static final DynamicCommandExceptionType ERROR_PACK_INVALID_NAME =
        new DynamicCommandExceptionType(id -> Text.translatable("commands.datapack.create.invalid_name", id));
    private static final DynamicCommandExceptionType ERROR_PACK_INVALID_FULL_NAME =
        new DynamicCommandExceptionType(id -> Text.translatable("commands.datapack.create.invalid_full_name", id));
    private static final DynamicCommandExceptionType ERROR_PACK_ALREADY_EXISTS =
        new DynamicCommandExceptionType(id -> Text.translatable("commands.datapack.create.already_exists", id));
    private static final DynamicCommandExceptionType ERROR_PACK_IO_FAILURE =
        new DynamicCommandExceptionType(id -> Text.translatable("commands.datapack.create.io_failure", id));

    private DataPackCommands() {}

    @FunctionalInterface
    private interface Inserter { void apply(List<Pack> list, Pack pack) throws CommandSyntaxException; }

    private static DataPackManager dp(CommandSource s) { return s.getServer().dataPacks(); }

    private static final SuggestionProvider<CommandSource> SELECTED_PACKS = (c, b) -> {
        DataPackManager m = dp(c.getSource());
        return SharedSuggestions.suggest(m == null ? List.of() : m.repository().selectedIds().stream().map(DataPackCommands::escape).toList(), b);
    };

    private static final SuggestionProvider<CommandSource> UNSELECTED_PACKS = (c, b) -> {
        DataPackManager m = dp(c.getSource());
        if (m == null) return SharedSuggestions.suggest(List.<String>of(), b);
        Collection<String> sel = m.repository().selectedIds();
        Set<String> features = m.worldFeatures();
        return SharedSuggestions.suggest(m.repository().available().stream()
            .filter(p -> FeatureFlags.isSubset(p.requestedFeatures(), features)).map(Pack::id)
            .filter(id -> !sel.contains(id)).map(DataPackCommands::escape).toList(), b);
    };

    public static void registerDataPack(CommandDispatcher<CommandSource> d) {
        d.register(literal("datapack").requires(CommandSource.needs(2))
            .then(literal("enable")
                .then(argument("name", Arguments.string()).suggests(UNSELECTED_PACKS)
                    .executes(c -> enable(c.getSource(), getPack(c, "name", true), (l, p) -> Pack.insert(l, p, false)))
                    .then(literal("after").then(argument("existing", Arguments.string()).suggests(SELECTED_PACKS)
                        .executes(c -> enable(c.getSource(), getPack(c, "name", true),
                            (l, p) -> l.add(l.indexOf(getPack(c, "existing", false)) + 1, p)))))
                    .then(literal("before").then(argument("existing", Arguments.string()).suggests(SELECTED_PACKS)
                        .executes(c -> enable(c.getSource(), getPack(c, "name", true),
                            (l, p) -> l.add(l.indexOf(getPack(c, "existing", false)), p)))))
                    .then(literal("last").executes(c -> enable(c.getSource(), getPack(c, "name", true), List::add)))
                    .then(literal("first").executes(c -> enable(c.getSource(), getPack(c, "name", true), (l, p) -> l.add(0, p))))))
            .then(literal("disable")
                .then(argument("name", Arguments.string()).suggests(SELECTED_PACKS)
                    .executes(c -> disable(c.getSource(), getPack(c, "name", false)))))
            .then(literal("list").executes(c -> listPacks(c.getSource()))
                .then(literal("available").executes(c -> listAvailablePacks(c.getSource())))
                .then(literal("enabled").executes(c -> listEnabledPacks(c.getSource()))))
            .then(literal("create").requires(CommandSource.needs(4))
                .then(argument("id", Arguments.string())
                    .then(argument("description", ComponentArgument.textComponent())
                        .executes(c -> {
                            String id = c.getArgument("id", String.class);
                            return ComponentUtils.withResolved(c, "description", text -> createPack(c.getSource(), id, text));
                        })))));
    }

    private static final Pattern STRICT_PATH_SEGMENT = Pattern.compile("[-._a-z0-9]+");
    private static final Pattern RESERVED_WINDOWS_NAMES =
        Pattern.compile(".*\\.|(?:COM|CLOCK\\$|CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\..*)?", Pattern.CASE_INSENSITIVE);

    /** 바닐라 createPack: <월드>/datapacks/<id>/{data/, pack.mcmeta}. */
    private static int createPack(CommandSource s, String id, Text description) throws CommandSyntaxException {
        DataPackManager m = dp(s);
        Path root = m == null ? null : m.repository().worldPacksDir();
        if (!STRICT_PATH_SEGMENT.matcher(id).matches() || id.equals(".") || id.equals("..")) throw ERROR_PACK_INVALID_NAME.create(id);
        if (RESERVED_WINDOWS_NAMES.matcher(id).matches()) throw ERROR_PACK_INVALID_FULL_NAME.create(id);
        if (root == null) throw ERROR_PACK_IO_FAILURE.create(id);
        Path pack = root.resolve(id);
        if (Files.exists(pack)) throw ERROR_PACK_ALREADY_EXISTS.create(id);
        JsonObject section = new JsonObject();
        section.add("description", JsonParser.parseString(description.toJson()));
        section.addProperty("pack_format", GameVersion.PACK_FORMAT_DATA);
        JsonObject meta = new JsonObject();
        meta.add("pack", section);
        try {
            Files.createDirectories(root);
            Files.createDirectory(pack);
            Files.createDirectory(pack.resolve("data"));
            try (BufferedWriter out = Files.newBufferedWriter(pack.resolve("pack.mcmeta"), StandardCharsets.UTF_8);
                    JsonWriter json = new JsonWriter(out)) {
                json.setSerializeNulls(false);
                json.setIndent("  ");
                Streams.write(meta, json);
            }
        } catch (IOException e) {
            log.warn("Failed to create pack at {}", root.toAbsolutePath(), e);
            throw ERROR_PACK_IO_FAILURE.create(id);
        }
        s.sendSuccess(() -> Text.translatable("commands.datapack.create.success", id), true);
        return 1;
    }

    public static void registerReload(CommandDispatcher<CommandSource> d) {
        d.register(literal("reload").requires(CommandSource.needs(2)).executes(c -> {
            CommandSource s = c.getSource();
            DataPackManager m = dp(s);
            s.sendSuccess(() -> Text.translatable("commands.reload.success"), true);
            if (m != null) reloadPacks(m.discoverNewPacks(m.repository().selectedIds()), s);
            return 0;
        }));
    }

    /** 바닐라 ReloadCommand.reloadPacks. */
    static void reloadPacks(Collection<String> ids, CommandSource s) {
        DataPackManager m = dp(s);
        if (m == null) return;
        m.reload(ids, ForkJoinPool.commonPool(), org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause.COMMAND).exceptionally(e -> {
            log.warn("Failed to execute reload", e);
            s.sendFailure(Text.translatable("commands.reload.failure"));
            return null;
        });
    }

    private static int enable(CommandSource s, Pack pack, Inserter inserter) throws CommandSyntaxException {
        DataPackManager m = dp(s);
        List<Pack> list = new ArrayList<>(m.repository().selected());
        inserter.apply(list, pack);
        s.sendSuccess(() -> Text.translatable("commands.datapack.modify.enable", pack.chatLink(true)), true);
        reloadPacks(list.stream().map(Pack::id).toList(), s);
        return list.size();
    }

    private static int disable(CommandSource s, Pack pack) {
        DataPackManager m = dp(s);
        List<Pack> list = new ArrayList<>(m.repository().selected());
        list.remove(pack);
        s.sendSuccess(() -> Text.translatable("commands.datapack.modify.disable", pack.chatLink(true)), true);
        reloadPacks(list.stream().map(Pack::id).toList(), s);
        return list.size();
    }

    private static int listPacks(CommandSource s) { return listEnabledPacks(s) + listAvailablePacks(s); }

    private static int listAvailablePacks(CommandSource s) {
        DataPackManager m = dp(s);
        if (m == null) return 0;
        PackRepository repo = m.repository();
        repo.reload();
        List<Pack> selected = repo.selected();
        Set<String> features = m.worldFeatures();
        List<Pack> avail = repo.available().stream()
            .filter(p -> !selected.contains(p) && FeatureFlags.isSubset(p.requestedFeatures(), features)).toList();
        if (avail.isEmpty()) {
            s.sendSuccess(() -> Text.translatable("commands.datapack.list.available.none"), false);
        } else {
            s.sendSuccess(() -> Text.translatable("commands.datapack.list.available.success", avail.size(),
                formatList(avail.stream().map(p -> p.chatLink(false)).toList())), false);
        }
        return avail.size();
    }

    private static int listEnabledPacks(CommandSource s) {
        DataPackManager m = dp(s);
        if (m == null) return 0;
        PackRepository repo = m.repository();
        repo.reload();
        List<Pack> selected = repo.selected();
        if (selected.isEmpty()) {
            s.sendSuccess(() -> Text.translatable("commands.datapack.list.enabled.none"), false);
        } else {
            s.sendSuccess(() -> Text.translatable("commands.datapack.list.enabled.success", selected.size(),
                formatList(selected.stream().map(p -> p.chatLink(true)).toList())), false);
        }
        return selected.size();
    }

    /** 바닐라 ComponentUtils.formatList — 회색 ", " 로 잇는다. */
    static Text formatList(List<Text> items) {
        if (items.isEmpty()) return Text.empty();
        if (items.size() == 1) return items.get(0);
        Text sep = Text.text(", ").color(NamedTextColor.GRAY);
        Text out = Text.empty();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) out = out.append(sep);
            out = out.append(items.get(i));
        }
        return out;
    }

    private static Pack getPack(CommandContext<CommandSource> c, String arg, boolean enabling) throws CommandSyntaxException {
        String name = c.getArgument(arg, String.class);
        DataPackManager m = dp(c.getSource());
        Pack pack = m == null ? null : m.repository().pack(name);
        if (pack == null) throw ERROR_UNKNOWN_PACK.create(name);
        boolean selected = m.repository().selected().contains(pack);
        if (enabling && selected) throw ERROR_PACK_ALREADY_ENABLED.create(name);
        if (!enabling && !selected) throw ERROR_PACK_ALREADY_DISABLED.create(name);
        Set<String> world = m.worldFeatures();
        Set<String> req = pack.requestedFeatures();
        if (!enabling && !req.isEmpty() && pack.source() == Pack.Source.FEATURE) throw ERROR_CANNOT_DISABLE_FEATURE.create(name);
        if (!FeatureFlags.isSubset(req, world)) throw ERROR_PACK_FEATURES_NOT_ENABLED.create(name, FeatureFlags.printMissing(world, req));
        return pack;
    }

    private static String escape(String id) {
        for (int i = 0; i < id.length(); i++) {
            char ch = id.charAt(i);
            if (!(ch >= '0' && ch <= '9' || ch >= 'A' && ch <= 'Z' || ch >= 'a' && ch <= 'z' || ch == '_' || ch == '-' || ch == '.' || ch == '+')) {
                return "\"" + id.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
            }
        }
        return id;
    }
}
