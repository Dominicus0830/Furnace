// 공개 API 아이템 저장 꼴(ItemStack#toNbt·toBytes·toJson 과 반대 방향). NBT·바이트는 Paper serializeAsBytes 와 같은 꼴 {id, Count, tag, DataVersion}.
package org.domi.furnace.server.plugin;

import java.util.LinkedHashMap;
import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.datafix.StructureDataFixer;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.ItemStackNbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;

final class ItemSerialization {
    private static final String DATA_VERSION = "DataVersion";

    private ItemSerialization() {}

    static org.domi.furnace.api.nbt.NbtCompound toNbt(org.domi.furnace.api.item.ItemStack stack) {
        return ApiNbt.toApi(saved(stack));
    }

    static org.domi.furnace.api.item.ItemStack fromNbt(org.domi.furnace.api.nbt.NbtCompound tag) {
        if (tag == null) throw new IllegalArgumentException("null cannot be deserialized");
        return parsed(ApiNbt.toServer(tag));
    }

    static byte[] toBytes(org.domi.furnace.api.item.ItemStack stack) {
        var out = new java.io.ByteArrayOutputStream();
        try {
            NbtIo.writeGzip(out, saved(stack), "");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    static org.domi.furnace.api.item.ItemStack fromBytes(byte[] bytes) {
        if (bytes == null || bytes.length == 0) throw new IllegalArgumentException("cannot deserialize nothing");
        try {
            return parsed(NbtIo.readGzip(new java.io.ByteArrayInputStream(bytes)));
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException("not item bytes: " + e.getMessage(), e);
        }
    }

    static Map<String, Object> toJson(org.domi.furnace.api.item.ItemStack stack) {
        ItemStack s = server(stack);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", stack.type());
        m.put("count", s.count());
        if (s.tag().present()) m.put("tag", s.tag().toString());
        m.put(DATA_VERSION, GameVersion.DATA_VERSION);
        return m;
    }

    static org.domi.furnace.api.item.ItemStack fromJson(Map<String, Object> json) {
        if (json == null) throw new IllegalArgumentException("null cannot be deserialized");
        NbtCompound tag = new NbtCompound();
        if (!(json.get("id") instanceof String id)) throw new IllegalArgumentException("id is missing");
        tag.putString("id", id);
        tag.putByte("Count", (byte) (json.get("count") instanceof Number n ? n.intValue() : 1));
        if (json.get("tag") instanceof String snbt) {
            try {
                tag.put("tag", org.domi.furnace.server.item.Snbt.parse(snbt));
            } catch (org.domi.furnace.server.item.CodecException e) {
                throw new IllegalArgumentException(e.getMessage(), e);
            }
        }
        if (json.get(DATA_VERSION) != null) tag.putInt(DATA_VERSION, version(json.get(DATA_VERSION)));
        return parsed(tag);
    }

    private static NbtCompound saved(org.domi.furnace.api.item.ItemStack stack) {
        NbtCompound tag = ItemStackNbt.write(server(stack));
        tag.putInt(DATA_VERSION, GameVersion.DATA_VERSION);
        return tag;
    }

    private static org.domi.furnace.api.item.ItemStack parsed(NbtCompound tag) {
        int version = version(tag.tags().remove(DATA_VERSION));
        if (version < StructureDataFixer.CURRENT_VERSION) tag = StructureDataFixer.fixItem(tag, version);
        ItemStack s = ItemStackNbt.read(tag);
        if (s.isEmpty()) throw new IllegalArgumentException("Could not parse the item");
        return api(s);
    }

    /** DataVersion 이 없으면 지금 판으로 본다. 더 새 판은 Paper 와 같은 문구로 거절. */
    private static int version(Object v) {
        if (v == null) return GameVersion.DATA_VERSION;
        if (!(v instanceof Number n)) throw new IllegalArgumentException("DataVersion is not a number: " + v);
        if (n.intValue() > GameVersion.DATA_VERSION) throw new IllegalArgumentException("Newer version! Server downgrades are not supported!");
        return n.intValue();
    }

    private static ItemStack server(org.domi.furnace.api.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) throw new IllegalArgumentException("Cannot serialize empty ItemStack");
        return ApiConvert.item(stack);
    }

    private static org.domi.furnace.api.item.ItemStack api(ItemStack s) { return ApiConvert.item(s); }
}
