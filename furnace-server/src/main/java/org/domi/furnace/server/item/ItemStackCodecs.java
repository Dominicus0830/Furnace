// 아이템 스택 패킷 형식(바닐라 1.20.1 FriendlyByteBuf.writeItem/readItem): 있음(boolean) → 아이템 번호(VarInt) → 개수(byte) → NBT.
package org.domi.furnace.server.item;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.network.FriendlyByteBuf")
public final class ItemStackCodecs {
    private ItemStackCodecs() {}

    public static final String AIR = "minecraft:air";

    public static ItemStack readStack(ByteBuf buf) { return readStack(buf, false); }

    /** 클라이언트가 보낸 아이템 — 태그 깊이 한도가 저장 한도보다 낮다({@link NbtVals#CLIENT_ITEM_DEPTH}). */
    public static ItemStack readFromClient(ByteBuf buf) { return readStack(buf, true); }

    private static ItemStack readStack(ByteBuf buf, boolean fromClient) {
        if (!buf.readBoolean()) return ItemStack.EMPTY;
        int itemId = Types.readVarInt(buf);
        if (ItemContext.name("minecraft:item", itemId) == null) throw new CodecException("Unknown item id: " + itemId);
        int count = buf.readByte();
        ItemTag tag = fromClient ? ItemTag.readFromClient(buf) : ItemTag.read(buf);
        ItemStack s = new ItemStack(itemId, count);
        if (s.isEmpty()) return ItemStack.EMPTY;
        if (!tag.present()) return s;
        NbtCompound c = tag.copy();
        return s.withTag(c);
    }

    public static void writeStack(ByteBuf buf, ItemStack s) {
        if (s == null || s.isEmpty()) {
            buf.writeBoolean(false);
            return;
        }
        buf.writeBoolean(true);
        Types.writeVarInt(buf, s.itemId());
        buf.writeByte(s.count());
        s.tag().write(buf);
    }

    /** 바닐라 getMaxStackSize: 1.20.1 은 아이템 종류만으로 정해진다. */
    public static int maxStackSize(ItemStack s) { return ItemProps.of(s).maxStackSize(); }
}
