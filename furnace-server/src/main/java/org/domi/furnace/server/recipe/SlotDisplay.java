// 바닐라 recipe.display.SlotDisplay: 조합법 책과 유령 조합법의 칸 하나에 그릴 것. 첫 VarInt 는 slot_display 등록표 번호.
package org.domi.furnace.server.recipe;

import io.netty.buffer.ByteBuf;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.net.io.Types;

@VanillaPort("net.minecraft.world.item.crafting.display.SlotDisplay")
public sealed interface SlotDisplay {

    void write(ByteBuf buf);

    static void writeList(ByteBuf buf, List<SlotDisplay> list) {
        Types.writeVarInt(buf, list.size());
        for (SlotDisplay d : list) d.write(buf);
    }

    record Empty() implements SlotDisplay {
        @Override public void write(ByteBuf buf) { Types.writeVarInt(buf, 0); }
    }

    record AnyFuel() implements SlotDisplay {
        @Override public void write(ByteBuf buf) { Types.writeVarInt(buf, 1); }
    }

    record Item(int itemId) implements SlotDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 2);
            Types.writeVarInt(buf, itemId);
        }
    }

    record Stack(ItemStack stack) implements SlotDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 3);
            ItemStackCodecs.writeStack(buf, stack);
        }
    }

    record Tag(ResourceId tag) implements SlotDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 4);
            Types.writeString(buf, tag.toString());
        }
    }

    /** 대장장이 장식 조합법의 결과 칸: 밑감에 재료를 바꿔 가며 이 무늬로 입혀 보여 준다. */
    record SmithingTrim(SlotDisplay base, SlotDisplay material, ResourceId pattern) implements SlotDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 5);
            base.write(buf);
            material.write(buf);
            org.domi.furnace.server.item.DataComponents.writeTrimPattern(buf, pattern.toString());
        }
    }

    record WithRemainder(SlotDisplay input, SlotDisplay remainder) implements SlotDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 6);
            input.write(buf);
            remainder.write(buf);
        }
    }

    record Composite(List<SlotDisplay> contents) implements SlotDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 7);
            writeList(buf, contents);
        }
    }
}
