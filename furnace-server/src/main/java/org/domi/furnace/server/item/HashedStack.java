// 클라이언트가 창 클릭에서 알려 주는 아이템(바닐라 HashedStack·HashedPatchMap): 종류·개수와, 컴포넌트는 값 대신 해시만.
// 서버는 자기 아이템의 해시와 견주어 "클라이언트가 아는 값과 같은가"만 판단한다. 아이템을 만들어 내지는 못한다.
package org.domi.furnace.server.item;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.Types;

@VanillaPort({
        "net.minecraft.network.HashedStack",
        "net.minecraft.network.HashedPatchMap"})
public record HashedStack(int itemId, int count, Map<String, Integer> added, Set<String> removed) {

    /** 빈 칸. 어떤 빈 스택과도 같다. */
    public static final HashedStack EMPTY = new HashedStack(0, 0, Map.of(), Set.of());

    private static final int MAX_COMPONENTS = 256;

    public static HashedStack of(ItemStack s) {
        if (s == null || s.isEmpty()) return EMPTY;
        Map<String, Integer> added = new HashMap<>();
        Set<String> removed = new HashSet<>();
        for (var e : s.patch().entries().entrySet()) {
            if (e.getValue() == null) removed.add(e.getKey());
            else added.put(e.getKey(), HashOps.hash(e.getValue()));
        }
        return new HashedStack(s.itemId(), s.count(), added, removed);
    }

    public static HashedStack read(ByteBuf buf) {
        if (!buf.readBoolean()) return EMPTY;
        int itemId = Types.readVarInt(buf);
        if (ItemContext.name("minecraft:item", itemId) == null) throw new CodecException("Unknown item id: " + itemId);
        int count = Types.readVarInt(buf);
        int n = size(buf);
        Map<String, Integer> added = n == 0 ? Map.of() : new HashMap<>();
        for (int i = 0; i < n; i++) {
            String name = DataComponents.byNetworkId(Types.readVarInt(buf)).name();
            added.put(name, buf.readInt());
        }
        n = size(buf);
        Set<String> removed = n == 0 ? Set.of() : new HashSet<>();
        for (int i = 0; i < n; i++) removed.add(DataComponents.byNetworkId(Types.readVarInt(buf)).name());
        return new HashedStack(itemId, count, added, removed);
    }

    private static int size(ByteBuf buf) {
        int n = Types.readVarInt(buf);
        if (n < 0 || n > MAX_COMPONENTS) throw new CodecException(n + " elements exceeded max size of: " + MAX_COMPONENTS);
        return n;
    }

    public void write(ByteBuf buf) {
        buf.writeBoolean(this != EMPTY);
        if (this == EMPTY) return;
        Types.writeVarInt(buf, itemId);
        Types.writeVarInt(buf, count);
        Types.writeVarInt(buf, added.size());
        for (var e : added.entrySet()) {
            Types.writeVarInt(buf, DataComponents.networkId(DataComponents.require(e.getKey())));
            buf.writeInt(e.getValue());
        }
        Types.writeVarInt(buf, removed.size());
        for (String r : removed) Types.writeVarInt(buf, DataComponents.networkId(DataComponents.require(r)));
    }

    /** 이 스택이 클라이언트가 말한 것과 같은가. 값 해시는 종류·개수·컴포넌트 이름이 모두 같을 때만 구한다. */
    public boolean matches(ItemStack s) {
        if (this == EMPTY) return s == null || s.isEmpty();
        if (s == null || s.isEmpty() || count != s.count() || itemId != s.itemId()) return false;
        Map<String, Object> patch = s.patch().entries();
        if (patch.size() != added.size() + removed.size()) return false;
        for (var e : patch.entrySet()) {
            if (e.getValue() == null ? !removed.contains(e.getKey()) : !added.containsKey(e.getKey())) return false;
        }
        for (var e : added.entrySet()) if (HashOps.hash(patch.get(e.getKey())) != e.getValue()) return false;
        return true;
    }
}
