// Paper API 1.21.4 CustomModelDataComponent — minecraft:custom_model_data 컴포넌트 값.
package org.bukkit.inventory.meta.components;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.configuration.serialization.ConfigurationSerializable;

public interface CustomModelDataComponent extends ConfigurationSerializable {

    List<Float> getFloats();

    void setFloats(List<Float> floats);

    List<Boolean> getFlags();

    void setFlags(List<Boolean> flags);

    List<String> getStrings();

    void setStrings(List<String> strings);

    List<Color> getColors();

    void setColors(List<Color> colors);
}
