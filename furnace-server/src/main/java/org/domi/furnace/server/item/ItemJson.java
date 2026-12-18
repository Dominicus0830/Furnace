// 아이템 스택 ↔ JSON 꼴 값(Paper UnsafeValues#serializeItemAsJson·deserializeItemFromJson = 바닐라 ItemStack.CODEC + JsonOps).
// 정규 값이 이미 JsonOps 인코더 모양이라 NBT 로 남은 자리만 바꾼다: CustomData 류(Paper SERIALIZE_CUSTOM_AS_SNBT)·NBT 술어는 SNBT 문자열,
// 배열·NBT 리스트는 JSON 배열.
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.datafix.StructureDataFixer;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtArray;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.world.item.ItemStack")
public final class ItemJson {
    private ItemJson() {}

    /** 빈 스택이 아닌 스택 → {"id", "count", "components"?} (Map·List·String·Boolean·수만). DataVersion 은 부르는 쪽이 붙인다. */
    public static Map<String, Object> encode(ItemStack s) {
        if (s == null || s.isEmpty()) throw new IllegalArgumentException("Cannot serialize empty ItemStack");
        @SuppressWarnings("unchecked")
        Map<String, Object> m = (Map<String, Object>) toJson(ItemStackCodecs.toCanonical(s));
        return m;
    }

    /**
     * JSON 꼴 → 스택. dataVersion 이 지금보다 옛것이면 NBT 로 바꿔 데이터 픽서를 거친 뒤 읽는다(Paper 는 JSON 그대로 고친다 — 결과 모양은 같다).
     * 읽을 수 없으면 IllegalArgumentException(바닐라 코덱 오류 문구).
     */
    public static ItemStack decode(Map<String, Object> json, int dataVersion) {
        Object in = json;
        if (dataVersion < StructureDataFixer.CURRENT_VERSION) {
            in = StructureDataFixer.fixItem((NbtCompound) Snbt.fromJsonLike(json), dataVersion);
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> canonical = (Map<String, Object>) ItemStackCodecs.ITEM_STACK.normalize(in);
            return ItemStackCodecs.fromCanonical(canonical);
        } catch (CodecException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    private static Object toJson(Object v) {
        if (v instanceof NbtCompound c) return Snbt.write(c);   // CustomData.CODEC(SNBT 모드)·TagParser.LENIENT_CODEC
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (var e : m.entrySet()) out.put((String) e.getKey(), toJson(e.getValue()));
            return out;
        }
        if (v instanceof NbtList l) return listToJson(l.items());
        if (v instanceof NbtArray a) return toJson(a.toArray());
        if (v instanceof List<?> l) return listToJson(l);
        if (v instanceof int[] || v instanceof byte[] || v instanceof long[]) return Val.list(v);
        return v;
    }

    private static List<Object> listToJson(List<?> l) {
        List<Object> out = new ArrayList<>(l.size());
        for (Object x : l) out.add(toJson(x));
        return out;
    }
}
