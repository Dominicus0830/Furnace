package net.minecraft.world.level.saveddata.maps;

import java.util.AbstractList;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.player.Player;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.paper.Compat;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData.HoldingPlayer;

/**
 * 지도를 든 사람 목록의 보기(Furnace 전용). 읽을 때마다 서버 목록의 사본을 뜨고, 같은 사람은 들고 있는 동안 같은 {@link HoldingPlayer} 객체다.
 * 서버에 없는 지도(번호 없음)는 비어 있다. 아무 스레드.
 */
final class NmsMapCarriers {

    private final MapItemSavedData data;
    private Map<Player, HoldingPlayer> known = Map.of();

    NmsMapCarriers(MapItemSavedData data) { this.data = data; }

    /** 지금 든 사람들(서버 순서). */
    private synchronized Map<Player, HoldingPlayer> now() {
        int id = data.furnaceId();
        var out = new LinkedHashMap<Player, HoldingPlayer>();
        if (id >= 0) {
            for (var p : NmsChunks.bridge().mapCarriers(id)) {
                Player player = ((CraftPlayer) Compat.player(p)).getHandle();
                HoldingPlayer old = known.get(player);
                out.put(player, old != null ? old : data.new HoldingPlayer(player));
            }
        }
        known = out;
        return Collections.unmodifiableMap(out);
    }

    HoldingPlayer of(Player player) { return now().get(player); }

    Map<Player, HoldingPlayer> map() {
        return new AbstractMap<>() {
            @Override public Set<Entry<Player, HoldingPlayer>> entrySet() { return now().entrySet(); }

            @Override public HoldingPlayer get(Object key) { return now().get(key); }

            @Override public boolean containsKey(Object key) { return now().containsKey(key); }
        };
    }

    List<HoldingPlayer> list() {
        return new AbstractList<>() {
            @Override public HoldingPlayer get(int index) { return new ArrayList<>(now().values()).get(index); }

            @Override public int size() { return now().size(); }

            @Override public Iterator<HoldingPlayer> iterator() { return now().values().iterator(); }
        };
    }
}
