// Paper CraftFoodComponent — minecraft:food 컴포넌트 값(Paper 는 FoodProperties 를 통째로 바꿔 끼우는 값 객체다).
package org.bukkit.craftbukkit.inventory.components;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.inventory.meta.components.FoodComponent;

@SerializableAs("Food")
public final class CraftFoodComponent implements FoodComponent {

    private int nutrition;
    private float saturation;
    private boolean canAlwaysEat;

    public CraftFoodComponent(CraftFoodComponent food) {
        this(food.nutrition, food.saturation, food.canAlwaysEat);
    }

    public CraftFoodComponent(Map<String, Object> map) {
        this(
                (Integer) required(map, "nutrition", Integer.class),
                ((Number) required(map, "saturation", Number.class)).floatValue(),
                map.get("can-always-eat") instanceof Boolean b && b);
    }

    private CraftFoodComponent(int nutrition, float saturation, boolean canAlwaysEat) {
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.canAlwaysEat = canAlwaysEat;
    }

    private static <T> T required(Map<String, Object> map, String key, Class<T> type) {
        Object v = map.get(key);
        if (v == null) throw new NullPointerException(key);
        if (!type.isInstance(v)) throw new IllegalArgumentException(key + "(" + v + ") is not a valid " + type);
        return type.cast(v);
    }

    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("nutrition", getNutrition());
        result.put("saturation", getSaturation());
        result.put("can-always-eat", canAlwaysEat());
        return result;
    }

    @Override
    public int getNutrition() { return nutrition; }

    @Override
    public void setNutrition(int nutrition) {
        if (nutrition < 0) throw new IllegalArgumentException("Nutrition cannot be negative");
        this.nutrition = nutrition;
    }

    @Override
    public float getSaturation() { return saturation; }

    @Override
    public void setSaturation(float saturation) { this.saturation = saturation; }

    @Override
    public boolean canAlwaysEat() { return canAlwaysEat; }

    @Override
    public void setCanAlwaysEat(boolean canAlwaysEat) { this.canAlwaysEat = canAlwaysEat; }

    @Override
    public int hashCode() {
        return Objects.hash(7, nutrition, saturation, canAlwaysEat);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        CraftFoodComponent o = (CraftFoodComponent) obj;
        return nutrition == o.nutrition && saturation == o.saturation && canAlwaysEat == o.canAlwaysEat;
    }

    @Override
    public String toString() {
        return "CraftFoodComponent{nutrition=" + nutrition + ", saturation=" + saturation + ", canAlwaysEat=" + canAlwaysEat + "}";
    }
}
