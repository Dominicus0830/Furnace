package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.PlayerLifecycleProbe.check;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsChatSigning;
import org.domi.furnace.compat.nms.NmsServerFields;
import org.domi.furnace.test.FurnaceTestServer;

/** 떨어진 접속 처리기 — shim 쪽. {@link DetachedListenerShellTest} 가 전체 껍데기 로더에 올려 부른다. */
public final class DetachedListenerProbe {
    private DetachedListenerProbe() {}

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var joined = server.join("Real");
            server.awaitPlayersTicking();
            ServerPlayer real = ((CraftPlayer) Bukkit.getPlayer(joined.uuid())).getHandle();
            ServerGamePacketListenerImpl realListener = real.connection;

            MinecraftServer mc = MinecraftServer.getServer();
            var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Away");
            ServerPlayer away = new ServerPlayer(mc, real.serverLevel(), profile, ClientInformation.createDefault());
            var listener = new ServerGamePacketListenerImpl(mc, new Connection(PacketFlow.SERVERBOUND), away,
                    CommonListenerCookie.createInitial(profile, false));

            listener.tick();
            check(out, "15초 전에는 keep-alive 를 안 보낸다", false, NmsServerFields.keepAlivePending(listener));
            NmsServerFields.keepAliveTime(listener, net.minecraft.Util.getMillis() - 15_000L);
            listener.tick();
            check(out, "15초 뒤 보냄", true, NmsServerFields.keepAlivePending(listener));
            check(out, "지연", 0, NmsServerFields.listenerLatency(listener));

            check(out, "해독기", true, NmsChatSigning.decoder(listener) != null);
            check(out, "본 메시지", true, NmsChatSigning.lastSeen(listener) == NmsChatSigning.lastSeen(listener));
            check(out, "서명 기억", true, NmsChatSigning.signatures(listener) != null);
            check(out, "채팅 사슬", true, NmsChatSigning.chain(listener) != null);
            check(out, "세션", null, NmsChatSigning.session(listener));
            listener.disconnect(net.minecraft.network.chat.Component.literal("bye"));
            check(out, "접속한 플레이어의 처리기는 그대로", true, real.connection == realListener && !NmsServerFields.closed(realListener));
        } finally {
            server.close();
        }
        return out;
    }
}
