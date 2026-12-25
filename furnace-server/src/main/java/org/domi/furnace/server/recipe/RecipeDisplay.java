// 바닐라 recipe.display.RecipeDisplay: 조합법 하나를 클라이언트에 보여 줄 모양. 첫 VarInt 는 recipe_display 등록표 번호.
package org.domi.furnace.server.recipe;

import io.netty.buffer.ByteBuf;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;

@VanillaPort("net.minecraft.world.item.crafting.display.RecipeDisplay")
public sealed interface RecipeDisplay {

    void write(ByteBuf buf);

    record Shapeless(List<SlotDisplay> ingredients, SlotDisplay result, SlotDisplay station) implements RecipeDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 0);
            SlotDisplay.writeList(buf, ingredients);
            result.write(buf);
            station.write(buf);
        }
    }

    record Shaped(int width, int height, List<SlotDisplay> ingredients, SlotDisplay result, SlotDisplay station) implements RecipeDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 1);
            Types.writeVarInt(buf, width);
            Types.writeVarInt(buf, height);
            SlotDisplay.writeList(buf, ingredients);
            result.write(buf);
            station.write(buf);
        }
    }

    record Furnace(SlotDisplay ingredient, SlotDisplay fuel, SlotDisplay result, SlotDisplay station, int duration,
                   float experience) implements RecipeDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 2);
            ingredient.write(buf);
            fuel.write(buf);
            result.write(buf);
            station.write(buf);
            Types.writeVarInt(buf, duration);
            buf.writeFloat(experience);
        }
    }

    record Stonecutter(SlotDisplay input, SlotDisplay result, SlotDisplay station) implements RecipeDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 3);
            input.write(buf);
            result.write(buf);
            station.write(buf);
        }
    }

    record Smithing(SlotDisplay template, SlotDisplay base, SlotDisplay addition, SlotDisplay result, SlotDisplay station) implements RecipeDisplay {
        @Override public void write(ByteBuf buf) {
            Types.writeVarInt(buf, 4);
            template.write(buf);
            base.write(buf);
            addition.write(buf);
            result.write(buf);
            station.write(buf);
        }
    }
}
