// 바닐라 FetchProfileCommand(1.21.9): /fetchprofile name <이름> | id <uuid>. 조회는 게임 스레드 밖에서 하고 결과만 global 스레드에서 알린다.
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.arguments.UuidArgument;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.players.GameProfile;

@VanillaPort("net.minecraft.server.commands.FetchProfileCommand")
public final class FetchProfileCommand {
    private FetchProfileCommand() { }

    public static void register(CommandDispatcher<CommandSource> d) {
        d.register(literal("fetchprofile").requires(CommandSource.needs(2))
                .then(literal("name").then(argument("name", Arguments.greedyString())
                        .executes(c -> resolveName(c.getSource(), c.getArgument("name", String.class)))))
                .then(literal("id").then(argument("id", UuidArgument.uuid())
                        .executes(c -> resolveId(c.getSource(), UuidArgument.getUuid(c, "id"))))));
    }

    /** 바닐라 ProfileResolver.Cached: 마지막으로 쓴 뒤 10분, 256개까지. 못 찾은 것도 담는다. */
    private static final class Cache<K> {
        private record Entry(Optional<GameProfile> value, long used) {}

        private static final long TTL = 10L * 60 * 1_000_000_000L;
        private final Map<K, Entry> map = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, Entry> eldest) { return size() > 256; }
        };

        Optional<GameProfile> get(K key, Supplier<Optional<GameProfile>> load) {
            synchronized (map) {
                Entry e = map.get(key);
                if (e != null && System.nanoTime() - e.used() < TTL) {
                    map.put(key, new Entry(e.value(), System.nanoTime()));
                    return e.value();
                }
            }
            Optional<GameProfile> value = load.get();
            synchronized (map) {
                map.put(key, new Entry(value, System.nanoTime()));
            }
            return value;
        }
    }

    // 서버마다 따로 둔다(시험에서 서버가 여럿 뜬다).
    private record Caches(Cache<String> byName, Cache<UUID> byId) {}

    private static final Map<ServerCore, Caches> CACHES = new java.util.WeakHashMap<>();

    private static Caches caches(ServerCore core) {
        synchronized (CACHES) {
            return CACHES.computeIfAbsent(core, c -> new Caches(new Cache<>(), new Cache<>()));
        }
    }

    private static Optional<GameProfile> byId(ServerCore core, UUID id) {
        return caches(core).byId().get(id, () -> core.sessionService().fetchProfile(id).join());
    }

    private static int resolveName(CommandSource source, String name) {
        ServerCore core = source.getServer();
        return resolve(source, Text.text(name), "commands.fetchprofile.name", () -> !GameProfile.isValidPlayerName(name) ? Optional.empty()
                : caches(core).byName().get(name, () -> core.profileCache().get(name).flatMap(p -> byId(core, p.id()))));
    }

    private static int resolveId(CommandSource source, UUID id) {
        ServerCore core = source.getServer();
        return resolve(source, Text.text(id.toString()), "commands.fetchprofile.id", () -> byId(core, id));
    }

    private static int resolve(CommandSource source, Text asked, String key, Supplier<Optional<GameProfile>> lookup) {
        Thread.ofVirtual().name("furnace-fetchprofile").start(() -> {
            Optional<GameProfile> found;
            try {
                found = lookup.get();
            } catch (RuntimeException e) {
                found = Optional.empty();
            }
            Optional<GameProfile> result = found;
            source.getServer().scheduler().global().execute(() -> result.ifPresentOrElse(
                    p -> report(source, p, key + ".success", asked),
                    () -> source.sendFailure(Text.translatable(key + ".failure", asked))));
        });
        return 1;
    }

    static void report(CommandSource source, GameProfile profile, String key, Text asked) {
        List<ProfileProperty> properties = new ArrayList<>();
        for (GameProfile.Property p : profile.properties()) properties.add(new ProfileProperty(p.name(), p.value(), p.signature()));
        Content.Profile resolved = new Content.Profile(profile.name(), profile.id(), properties, null, null, null, null);
        NbtCompound nbt = resolved.toNbt();
        String snbt = Snbt.write(nbt);
        String component = Snbt.write(new NbtCompound().put("player", nbt));
        Text sprite = Text.playerHead(resolved, true).color(TextColor.parse("white"));
        source.sendSuccess(() -> {
            List<Text> entries = List.of(
                    entry(Text.translatable("commands.fetchprofile.copy_component"), new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, snbt, null)),
                    entry(Text.translatable("commands.fetchprofile.give_item"),
                            new ClickEvent(ClickEvent.Action.RUN_COMMAND, "give @s minecraft:player_head[profile=" + snbt + "]", null)),
                    entry(Text.translatable("commands.fetchprofile.summon_mannequin"),
                            new ClickEvent(ClickEvent.Action.RUN_COMMAND, "summon minecraft:mannequin ~ ~ ~ {profile:" + snbt + "}", null)),
                    entry(Text.translatable("commands.fetchprofile.copy_text", sprite),
                            new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, component, null)));
            Text list = Text.empty();
            for (int i = 0; i < entries.size(); i++) {
                if (i > 0) list = list.append(Text.space());
                list = list.append(entries.get(i));
            }
            return Text.translatable(key, asked, list);
        }, false);
    }

    /** 바닐라 ComponentUtils.wrapInSquareBrackets(글에 초록색과 누름 동작). */
    private static Text entry(Text label, ClickEvent click) {
        Text inner = label.color(TextColor.parse("green"));
        return Text.translatable("chat.square_brackets", inner.style(inner.style().clickEvent(click)));
    }
}
