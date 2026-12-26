// Paper 1.21.4 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.List;
import org.bukkit.Color;

public interface CustomModelData {
    static CustomModelData.Builder customModelData() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.customModelData(); }

    List<Float> floats();
    List<Boolean> flags();
    List<String> strings();
    List<Color> colors();

    interface Builder extends DataComponentBuilder<CustomModelData> {
        CustomModelData.Builder addFloat(float num);
        CustomModelData.Builder addFloats(List<Float> nums);
        CustomModelData.Builder addFlag(boolean flag);
        CustomModelData.Builder addFlags(List<Boolean> flags);
        CustomModelData.Builder addString(String string);
        CustomModelData.Builder addStrings(List<String> strings);
        CustomModelData.Builder addColor(Color color);
        CustomModelData.Builder addColors(List<Color> colors);
    }
}
