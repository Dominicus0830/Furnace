package org.domi.furnace.compat.shimgen.o3;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 전체 껍데기 쪽 — {@link NetworkBitsShellTest} 가 전체 껍데기 로더에 올려 부른다. Paper 몸통만 있는 멤버는 반사로 부른다. */
public final class ShimNetworkBitsProbe {
    private ShimNetworkBitsProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            ShimBlockEntityStateProbe.part(out, "compression", () -> compression(out));
            ShimBlockEntityStateProbe.part(out, "encryption", () -> encryption(out));
            ShimBlockEntityStateProbe.part(out, "language", () -> language(out));
            ShimBlockEntityStateProbe.part(out, "nests", () -> nests(out));
            ShimBlockEntityStateProbe.part(out, "rotation", () -> rotation(out));
            ShimBlockEntityStateProbe.part(out, "packet thread", () -> packetThread(out, server));
        } finally {
            server.close();
        }
        return out;
    }

    /** PacketUtils: 다른 스레드에서 부르면 플레이어의 지역 스레드로 넘기고 던진다. handleCustomPayload 도 같은 길이다. */
    static void packetThread(List<String> out, FurnaceTestServer server) throws Exception {
        var tp = server.join("Payload");
        server.tick(3);
        var player = ((org.bukkit.craftbukkit.entity.CraftPlayer) Bukkit.getPlayer("Payload")).getHandle();
        var listener = player.connection;
        var ran = new java.util.concurrent.CompletableFuture<Boolean>();
        var during = new java.util.concurrent.atomic.AtomicInteger(-1);
        net.minecraft.network.protocol.Packet<net.minecraft.network.PacketListener> packet = new net.minecraft.network.protocol.Packet<net.minecraft.network.PacketListener>() {
            public net.minecraft.network.protocol.PacketType<net.minecraft.network.protocol.Packet<net.minecraft.network.PacketListener>> type() { return null; }

            @Override
            public void handle(net.minecraft.network.PacketListener l) {
                during.set(net.minecraft.network.protocol.PacketUtils.getCurrentPacketProcessors().size());
                var at = tp.player().location();
                ran.complete(org.domi.furnace.api.internal.Internals.get().chunks().ownsChunk(tp.player().world(), at.blockX() >> 4, at.blockZ() >> 4));
            }
        };
        long before = net.minecraft.network.protocol.PacketUtils.getTotalProcessedPackets();
        boolean thrown = false;
        try {
            net.minecraft.network.protocol.PacketUtils.ensureRunningOnSameThread(packet, listener, player.serverLevel());
        } catch (net.minecraft.server.RunningOnDifferentThreadException e) {
            thrown = true;
        }
        check(out, "thrown off thread", true, thrown);
        for (int i = 0; i < 40 && !ran.isDone(); i++) server.tick(1);
        check(out, "ran on the player thread", true, ran.getNow(null));
        check(out, "listed while running", 1, during.get());
        server.tick(1);
        check(out, "list empty after", 0, net.minecraft.network.protocol.PacketUtils.getCurrentPacketProcessors().size());
        check(out, "counted", true, net.minecraft.network.protocol.PacketUtils.getTotalProcessedPackets() > before);

        // handleCustomPayload: 시험 스레드에서 부르면 던지고, 지역 스레드에서 브랜드를 적는다
        Class<?> payloadType = Class.forName("net.minecraft.network.protocol.common.custom.CustomPacketPayload");
        Object brand = Class.forName("net.minecraft.network.protocol.common.custom.BrandPayload").getConstructor(String.class).newInstance("probe-brand");
        Object custom = Class.forName("net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket").getConstructor(payloadType).newInstance(brand);
        var payload = custom;
        server.onRegion(tp.player().location().blockPos(), () -> {
            try {
                call(listener, "handleCustomPayload", payload);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
        for (int i = 0; i < 20 && !"probe-brand".equals(((org.bukkit.entity.Player) Bukkit.getPlayer("Payload")).getClientBrandName()); i++) server.tick(1);
        check(out, "brand set on the player thread", "probe-brand", Bukkit.getPlayer("Payload").getClientBrandName());
    }

    static ByteBuf text(String s) { return Unpooled.copiedBuffer(s, StandardCharsets.UTF_8); }

    /** 바닐라 압축 틀: 문턱보다 짧으면 0 을 붙여 그대로, 길면 풀린 크기와 zlib 자료. */
    static void compression(List<String> out) throws Exception {
        EmbeddedChannel encoder = new EmbeddedChannel((ChannelHandler) Class.forName("net.minecraft.network.CompressionEncoder").getConstructor(int.class).newInstance(64));
        EmbeddedChannel decoder = new EmbeddedChannel((ChannelHandler) Class.forName("net.minecraft.network.CompressionDecoder").getConstructor(int.class, boolean.class).newInstance(64, true));
        for (String s : List.of("short", "a long packet body ".repeat(40))) {
            encoder.writeOutbound(text(s));
            ByteBuf wire = encoder.readOutbound();
            check(out, "packed size of " + s.length(), s.length() < 64, wire.readableBytes() == s.length() + 1);
            decoder.writeInbound(wire);
            ByteBuf back = decoder.readInbound();
            check(out, "round trip of " + s.length(), s, back.toString(StandardCharsets.UTF_8));
            back.release();
        }
        encoder.finishAndReleaseAll();
        decoder.finishAndReleaseAll();
    }

    static void encryption(List<String> out) throws Exception {
        var key = new javax.crypto.spec.SecretKeySpec("0123456789abcdef".getBytes(StandardCharsets.UTF_8), "AES");
        var factory = com.velocitypowered.natives.util.Natives.cipher.get();
        Class<?> cipher = com.velocitypowered.natives.encryption.VelocityCipher.class;
        EmbeddedChannel encoder = new EmbeddedChannel((ChannelHandler) Class.forName("net.minecraft.network.CipherEncoder").getConstructor(cipher).newInstance(factory.forEncryption(key)));
        EmbeddedChannel decoder = new EmbeddedChannel((ChannelHandler) Class.forName("net.minecraft.network.CipherDecoder").getConstructor(cipher).newInstance(factory.forDecryption(key)));
        encoder.writeOutbound(text("secret words"));
        ByteBuf wire = encoder.readOutbound();
        check(out, "encrypted text differs", false, wire.toString(StandardCharsets.UTF_8).equals("secret words"));
        decoder.writeInbound(wire);
        ByteBuf back = decoder.readInbound();
        check(out, "decrypted text", "secret words", back.toString(StandardCharsets.UTF_8));
        back.release();
        encoder.finishAndReleaseAll();
        decoder.finishAndReleaseAll();
    }

    static void language(List<String> out) throws Exception {
        var was = net.minecraft.locale.Language.getInstance();
        check(out, "stone", "Stone", was.getOrDefault("block.minecraft.stone"));
        check(out, "unknown key", "no.such.key", was.getOrDefault("no.such.key"));
        check(out, "number format", "Rejected %s files", was.getOrDefault("gui.fileDropFailure.detail"));
        check(out, "has", true, was.has("block.minecraft.stone"));
        StringBuilder seen = new StringBuilder();
        was.getVisualOrder(Component.literal("a\u00a7cb")).accept((i, style, c) -> {
            seen.appendCodePoint(c);
            return true;
        });
        check(out, "visual order", "ab", seen.toString());
        net.minecraft.locale.Language.inject(new net.minecraft.locale.Language() {
            @Override public String getOrDefault(String key, String fallback) { return key.equals("block.minecraft.stone") ? "Dol" : was.getOrDefault(key, fallback); }
            @Override public boolean has(String key) { return was.has(key); }
            @Override public boolean isDefaultRightToLeft() { return false; }
            @Override public net.minecraft.util.FormattedCharSequence getVisualOrder(net.minecraft.network.chat.FormattedText t) { return was.getVisualOrder(t); }
        });
        try {
            check(out, "text uses the injected language", "Dol", Component.translatable("block.minecraft.stone").getString());
        } finally {
            net.minecraft.locale.Language.inject(was);
        }
        check(out, "text uses the server language", "Stone", Component.translatable("block.minecraft.stone").getString());
    }

    /** 바깥 클래스의 몸통이 안쪽 클래스의 비공개 생성자를 부른다. */
    static void nests(List<String> out) throws Exception {
        var buf = new net.minecraft.network.FriendlyByteBuf(Unpooled.buffer());
        Class<?> action = Class.forName("net.minecraft.network.protocol.game.ServerboundInteractPacket$InteractionAction");
        var make = action.getDeclaredConstructor(InteractionHand.class);
        make.setAccessible(true);
        Object off = make.newInstance(InteractionHand.OFF_HAND);
        call(off, "write", buf);
        check(out, "hand on the wire", 1, buf.readVarInt());
        buf.release();
    }

    /** 바닐라 24 가지 돌림: 블록 방향 상태(FrontAndTop)를 돌리는 데 쓴다. */
    static void rotation(List<String> out) throws Exception {
        Object quarter = call(net.minecraft.world.level.block.Rotation.CLOCKWISE_90, "rotation");
        check(out, "quarter turn", net.minecraft.core.Direction.EAST, call(quarter, "rotate", net.minecraft.core.Direction.NORTH));
        Object half = call(quarter, "compose", quarter);
        check(out, "two quarter turns", call(net.minecraft.world.level.block.Rotation.CLOCKWISE_180, "rotation"), half);
        check(out, "groups", 48, Class.forName("com.mojang.math.OctahedralGroup").getEnumConstants().length);
    }
}
