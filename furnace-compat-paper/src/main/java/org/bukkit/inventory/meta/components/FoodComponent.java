package org.bukkit.inventory.meta.components;

import org.bukkit.configuration.serialization.ConfigurationSerializable;

/** 1.21.3: 먹는 시간·효과·남는 아이템은 consumable 컴포넌트로 옮겨 갔다. */
public interface FoodComponent extends ConfigurationSerializable {

    int getNutrition();

    void setNutrition(int nutrition);

    float getSaturation();

    void setSaturation(float saturation);

    boolean canAlwaysEat();

    void setCanAlwaysEat(boolean canAlwaysEat);
}
