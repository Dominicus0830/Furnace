package io.papermc.paper.network;

import io.netty.channel.Channel;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.key.Key;
import org.domi.furnace.compat.nms.ServerChannels;

/** Paper: {@link ChannelInitializeListener} 등록부. 하나라도 있으면 그 뒤 새 접속의 패킷 바이트가 가상 채널을 지난다({@link ServerChannels}). */
public final class ChannelInitializeListenerHolder {

    // Paper 는 HashMap — 등록은 주 스레드, 부르기는 네트워크 스레드라 여기서는 동시성 지도를 쓴다
    private static final Map<Key, ChannelInitializeListener> LISTENERS = new ConcurrentHashMap<>();
    private static final Map<Key, ChannelInitializeListener> IMMUTABLE_VIEW = Collections.unmodifiableMap(LISTENERS);

    private ChannelInitializeListenerHolder() {}

    public static boolean hasListener(Key key) { return LISTENERS.containsKey(key); }

    public static void addListener(Key key, ChannelInitializeListener listener) {
        LISTENERS.put(key, listener);
        ServerChannels.install();
    }

    public static ChannelInitializeListener removeListener(Key key) { return LISTENERS.remove(key); }

    public static Map<Key, ChannelInitializeListener> getListeners() { return IMMUTABLE_VIEW; }

    public static void callListeners(Channel channel) {
        for (ChannelInitializeListener listener : LISTENERS.values()) listener.afterInitChannel(channel);
    }
}
