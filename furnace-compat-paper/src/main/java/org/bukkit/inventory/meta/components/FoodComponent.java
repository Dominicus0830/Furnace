package org.bukkit.inventory.meta.components;

import java.util.List;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

public interface FoodComponent extends ConfigurationSerializable {

    int getNutrition();

    void setNutrition(int nutrition);

    float getSaturation();

    void setSaturation(float saturation);

    boolean canAlwaysEat();

    void setCanAlwaysEat(boolean canAlwaysEat);

    float getEatSeconds();

    void setEatSeconds(float eatSeconds);

    ItemStack getUsingConvertsTo();

    void setUsingConvertsTo(ItemStack item);

    List<FoodEffect> getEffects();

    void setEffects(List<FoodEffect> effects);

    FoodEffect addEffect(PotionEffect effect, float probability);

    public interface FoodEffect extends ConfigurationSerializable {

        PotionEffect getEffect();

        void setEffect(PotionEffect effect);

        float getProbability();

        void setProbability(float probability);
    }
}
