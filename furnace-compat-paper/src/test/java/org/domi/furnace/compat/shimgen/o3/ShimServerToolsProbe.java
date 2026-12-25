package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.ChatDecorator;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 채팅 꾸밈 객체, 창이 기억하는 칸, 태그·등록표를 따로 읽는 도구, 측정 기록·재진입 셈·연결 대기열(2026-12-22) — shim 쪽. {@link ServerToolsShellTest} 가 껍데기
 * 로더에 올려 부른다. 얇은 컴파일 세계에 없는 멤버는 반사로 부른다.
 */
public final class ShimServerToolsProbe {

    private static final List<String> out = new ArrayList<>();

    private ShimServerToolsProbe() {}

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private interface Part { void run() throws Throwable; }

    private static void part(String name, Part p) {
        try {
            p.run();
        } catch (Throwable t) {
            Throwable c = t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null ? t.getCause() : t;
            var trace = new java.io.StringWriter();
            c.printStackTrace(new java.io.PrintWriter(trace));
            out.add(name + ": " + trace);
        }
    }

    /** 이름과 인자 수로 찾는다(상위 클래스까지, 비공개 포함). */
    private static Object call(Class<?> owner, Object self, String name, Object... args) throws Exception {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) continue;
                boolean fits = true;
                for (int i = 0; i < args.length; i++) fits &= args[i] == null || m.getParameterTypes()[i].isPrimitive() || m.getParameterTypes()[i].isInstance(args[i]);
                if (!fits) continue;
                m.setAccessible(true);
                return m.invoke(self, args);
            }
        }
        throw new NoSuchMethodException(owner.getName() + "#" + name);
    }

    public static List<String> run() throws Exception {
        try (var server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            var alice = server.join("Alice");
            server.tick(3);
            CraftPlayer bukkit = (CraftPlayer) Bukkit.getPlayer(alice.uuid());
            ServerPlayer player = bukkit.getHandle();
            part("chat decorator", () -> decorator(player));
            part("remote slots", () -> remoteSlots(server, alice, bukkit, player));
            part("tag loader", ShimServerToolsProbe::tags);
            part("registry loader", ShimServerToolsProbe::registries);
            part("metrics", ShimServerToolsProbe::metrics);
            part("event loop", ShimServerToolsProbe::eventLoop);
            part("connection", () -> connection(player));
            alice.close();
        }
        return out;
    }

    // ---- 채팅 꾸밈

    /** 원래 글이 "bad" 면 막고, 아니면 대문자로 바꾼다. 어느 이벤트였는지 뒤에 붙인다. */
    private static void shout(io.papermc.paper.event.player.AsyncChatDecorateEvent e, String tail) {
        String text = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(e.originalMessage());
        if (text.equals("bad")) e.setCancelled(true);
        else e.result(net.kyori.adventure.text.Component.text(text.toUpperCase(java.util.Locale.ROOT) + tail + (e.player() == null ? "-" : e.player().getName())));
    }

    private static void decorator(ServerPlayer player) throws Exception {
        MinecraftServer mc = MinecraftServer.getServer();
        ChatDecorator d = (ChatDecorator) call(mc.getClass(), mc, "getChatDecorator");
        source = (net.minecraft.commands.CommandSourceStack) call(mc.getClass(), mc, "createCommandSourceStack");   // 명령에서 왔다는 표시일 뿐이다
        check("one decorator", true, d == call(mc.getClass(), mc, "getChatDecorator"));
        check("untouched", "hi", decorate(d, player, "hi", false));
        var owner = (org.bukkit.plugin.Plugin) java.lang.reflect.Proxy.newProxyInstance(ShimServerToolsProbe.class.getClassLoader(), new Class<?>[] {org.bukkit.plugin.Plugin.class},
                (self, m, a) -> m.getName().equals("isEnabled") ? (Object) true : m.getName().equals("getName") ? "Probe" : m.getName().equals("hashCode") ? (Object) 1 : null);
        var shout = new org.bukkit.event.Listener() { };
        var chat = new org.bukkit.plugin.RegisteredListener(shout, (l, e) -> shout((io.papermc.paper.event.player.AsyncChatDecorateEvent) e, " chat "), org.bukkit.event.EventPriority.NORMAL, owner, false);
        var command = new org.bukkit.plugin.RegisteredListener(shout, (l, e) -> shout((io.papermc.paper.event.player.AsyncChatDecorateEvent) e, " command "), org.bukkit.event.EventPriority.NORMAL, owner, false);
        io.papermc.paper.event.player.AsyncChatDecorateEvent.getHandlerList().register(chat);
        io.papermc.paper.event.player.AsyncChatCommandDecorateEvent.getHandlerList().register(command);
        try {
            check("chat decorated", "HI chat Alice", decorate(d, player, "hi", false));
            check("command decorated", "HI command Alice", decorate(d, player, "hi", true));
            check("cancelled keeps the message", "bad", decorate(d, player, "bad", false));
            check("no player", "HI chat -", decorate(d, null, "hi", false));
        } finally {
            io.papermc.paper.event.player.AsyncChatDecorateEvent.getHandlerList().unregister(chat);
            io.papermc.paper.event.player.AsyncChatCommandDecorateEvent.getHandlerList().unregister(command);
        }
    }

    private static net.minecraft.commands.CommandSourceStack source;

    private static String decorate(ChatDecorator d, ServerPlayer player, String text, boolean command) throws Exception {
        CompletableFuture<Component> f = command ? d.decorate(player, source, Component.literal(text)) : d.decorate(player, Component.literal(text));
        return f.get(10, TimeUnit.SECONDS).getString();
    }

    // ---- 창이 기억하는 칸

    private static void remoteSlots(FurnaceTestServer server, org.domi.furnace.test.TestPlayer alice, CraftPlayer bukkit, ServerPlayer player) {
        var loc = bukkit.getLocation();
        BlockPos at = new BlockPos(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        server.onRegion(at, () -> { bukkit.getInventory().setItem(9, new ItemStack(Material.STONE, 3)); return null; });
        server.tick(3);
        alice.sync();
        var menu = org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$inventoryMenu(player);   // 인벤토리 9번 칸 = 창 9번 칸
        long before = slotPackets(alice);
        server.onRegion(at, () -> { menu.broadcastChanges(); return null; });
        alice.sync();
        check("nothing to send", 0L, slotPackets(alice) - before);
        int full = alice.received(PacketTypes.Clientbound.CONTAINER_SET_CONTENT).size();
        server.onRegion(at, () -> { menu.sendAllDataToRemote(); return null; });
        alice.sync();
        check("the whole inventory window is sent", 1, alice.received(PacketTypes.Clientbound.CONTAINER_SET_CONTENT).size() - full);
        // 클라이언트가 다른 것을 안다고 적으면 다음 알리기에 지금 값을 다시 보낸다
        server.onRegion(at, () -> { menu.setRemoteSlot(9, CraftItemStack.asNMSCopy(new ItemStack(Material.DIRT))); menu.broadcastChanges(); return null; });
        alice.sync();
        check("a wrong memory is corrected", 1L, slotPackets(alice) - before);
        // 바꿀 값을 미리 안다고 적으면 바뀌어도 보내지 않는다
        server.onRegion(at, () -> {
            menu.setRemoteSlotNoCopy(9, CraftItemStack.asNMSCopy(new ItemStack(Material.DIAMOND, 2)));
            bukkit.getInventory().setItem(9, new ItemStack(Material.DIAMOND, 2));
            menu.broadcastChanges();
            menu.setRemoteSlotNoCopy(999, net.minecraft.world.item.ItemStack.EMPTY);   // 없는 칸은 조용히
            return null;
        });
        alice.sync();
        check("a known value is not sent", 1L, slotPackets(alice) - before);
    }

    private static long slotPackets(org.domi.furnace.test.TestPlayer p) { return p.received(PacketTypes.Clientbound.CONTAINER_SET_SLOT).size(); }

    // ---- 데이터 팩을 따로 읽기

    private static Object folderManager(Path root) throws Exception {
        var location = new net.minecraft.server.packs.PackLocationInfo("probe", Component.literal("probe"), net.minecraft.server.packs.repository.PackSource.DEFAULT, Optional.empty());
        Object pack = Class.forName("net.minecraft.server.packs.PathPackResources").getConstructor(net.minecraft.server.packs.PackLocationInfo.class, Path.class).newInstance(location, root);
        return Class.forName("net.minecraft.server.packs.resources.MultiPackResourceManager").getConstructor(net.minecraft.server.packs.PackType.class, List.class)
                .newInstance(net.minecraft.server.packs.PackType.SERVER_DATA, List.of(pack));
    }

    private static void write(Path root, String file, String json) throws Exception {
        Path p = root.resolve(file);
        Files.createDirectories(p.getParent());
        Files.writeString(p, json);
    }

    private static void tags() throws Exception {
        Path root = Files.createTempDirectory("furnace-tags");
        write(root, "data/probe/tags/item/gems.json", "{\"values\":[\"minecraft:diamond\",\"minecraft:emerald\"]}");
        write(root, "data/probe/tags/item/shiny.json", "{\"values\":[\"#probe:gems\",\"minecraft:gold_ingot\"]}");
        Class<?> type = Class.forName("net.minecraft.tags.TagLoader");
        Class<?> lookup = Class.forName("net.minecraft.tags.TagLoader$ElementLookup");
        Object find = java.lang.reflect.Proxy.newProxyInstance(lookup.getClassLoader(), new Class<?>[] {lookup}, (self, m, a) -> Optional.of(a[0].toString()));
        Object loader = type.getConstructor(lookup, String.class).newInstance(find, "tags/item");
        Map<?, ?> built = (Map<?, ?>) call(type, loader, "build", call(type, loader, "load", folderManager(root)), null);
        Map<String, TreeSet<String>> seen = new TreeMap<>();
        built.forEach((k, v) -> { TreeSet<String> s = new TreeSet<>(); ((Collection<?>) v).forEach(x -> s.add(x.toString())); seen.put(k.toString(), s); });
        check("tags", "{probe:gems=[minecraft:diamond, minecraft:emerald], probe:shiny=[minecraft:diamond, minecraft:emerald, minecraft:gold_ingot]}", seen.toString());
    }

    /** 플러그인이 만든 등록표에 처리기 없이 넣기: Paper 등록표 이벤트 관리자가 값을 그대로 넣는다. */
    private static void registries() throws Exception {
        net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<String>> key = net.minecraft.resources.ResourceKey.createRegistryKey(ResourceLocation.parse("probe:words"));
        @SuppressWarnings("unchecked") net.minecraft.core.Registry<String> registry = (net.minecraft.core.Registry<String>) Class.forName("net.minecraft.core.MappedRegistry")
                .getConstructor(net.minecraft.resources.ResourceKey.class, com.mojang.serialization.Lifecycle.class).newInstance(key, com.mojang.serialization.Lifecycle.stable());
        var manager = io.papermc.paper.registry.PaperRegistryListenerManager.INSTANCE;
        check("the value comes back", "one", manager.registerWithListeners(registry, "first", "one"));
        check("the holder comes back", "probe:second", manager.registerForHolderWithListeners(registry, ResourceLocation.parse("probe:second"), "two").key().location().toString());
        manager.runFreezeListeners(key, null);
        registry.freeze();
        check("registered", "one two", registry.getValue(ResourceLocation.parse("minecraft:first")) + " " + registry.getValue(ResourceLocation.parse("probe:second")));
    }

    // ---- 서버·연결의 작은 것들

    private static void metrics() throws Exception {
        MinecraftServer mc = MinecraftServer.getServer();
        check("not recording", false, call(mc.getClass(), mc, "isRecordingMetrics"));
        call(mc.getClass(), mc, "stopRecordingMetrics");
        call(mc.getClass(), mc, "finishRecordingMetrics");
        check("still not recording", false, call(mc.getClass(), mc, "isRecordingMetrics"));
    }

    private static void eventLoop() throws Exception {
        MinecraftServer mc = MinecraftServer.getServer();
        Class<?> loop = Class.forName("net.minecraft.util.thread.ReentrantBlockableEventLoop");
        check("idle", false, call(loop, mc, "runningTask"));
        List<Object> inside = new ArrayList<>();
        Runnable task = new net.minecraft.server.TickTask(0, () -> {
            try {
                inside.add(call(loop, mc, "runningTask"));
            } catch (Exception e) {
                inside.add(e);
            }
        });
        call(loop, mc, "doRunTask", task);
        check("inside a task", List.of(true), inside);
        check("idle again", false, call(loop, mc, "runningTask"));
    }

    private static void connection(ServerPlayer player) throws Exception {
        Connection c = player.connection.connection;
        List<Object> ran = new ArrayList<>();
        Consumer<Object> action = ran::add;
        call(Connection.class, c, "runOnceConnected", action);
        check("runs now on a live connection", List.of(c), ran);
        check("nothing queued", true, call(Connection.class, c, "processQueue"));
        call(Connection.class, c, "clearPacketQueue");
    }
}
