// Paper CraftFoodComponent — minecraft:food 컴포넌트 값(Paper 는 FoodProperties 를 통째로 바꿔 끼우는 값 객체다).
package org.bukkit.craftbukkit.inventory.components;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.FoodComponent;
import org.bukkit.potion.PotionEffect;

@SerializableAs("Food")
public final class CraftFoodComponent implements FoodComponent {

    private int nutrition;
    private float saturation;
    private boolean canAlwaysEat;
    private float eatSeconds;
    private ItemStack usingConvertsTo;
    private List<FoodEffect> effects;

    public CraftFoodComponent(CraftFoodComponent food) {
        this(food.nutrition, food.saturation, food.canAlwaysEat, food.eatSeconds, food.usingConvertsTo == null ? null : food.usingConvertsTo.clone(), food.effects);
    }

    public CraftFoodComponent(Map<String, Object> map) {
        this(
                (Integer) required(map, "nutrition", Integer.class),
                ((Number) required(map, "saturation", Number.class)).floatValue(),
                map.get("can-always-eat") instanceof Boolean b && b,
                map.get("eat-seconds") instanceof Number n ? n.floatValue() : 1.6f,
                map.get("using-converts-to") instanceof ItemStack s ? s : null,
                effectsOf(map.get("effects")));
    }

    private CraftFoodComponent(int nutrition, float saturation, boolean canAlwaysEat, float eatSeconds, ItemStack usingConvertsTo, List<? extends FoodEffect> effects) {
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.canAlwaysEat = canAlwaysEat;
        this.eatSeconds = eatSeconds;
        this.usingConvertsTo = usingConvertsTo;
        List<FoodEffect> copy = new ArrayList<>();
        for (FoodEffect e : effects) copy.add(new CraftFoodEffect(e));
        this.effects = copy;
    }

    private static <T> T required(Map<String, Object> map, String key, Class<T> type) {
        Object v = map.get(key);
        if (v == null) throw new NullPointerException(key);
        if (!type.isInstance(v)) throw new IllegalArgumentException(key + "(" + v + ") is not a valid " + type);
        return type.cast(v);
    }

    private static List<FoodEffect> effectsOf(Object o) {
        List<FoodEffect> out = new ArrayList<>();
        if (o == null) return out;
        if (!(o instanceof Iterable<?> it)) throw new IllegalArgumentException("effects(" + o + ") is not a valid " + Iterable.class);
        for (Object e : it) {
            if (!(e instanceof FoodEffect fe)) throw new IllegalArgumentException("Object (" + (e == null ? null : e.getClass()) + ") in effect list is not valid");
            out.add(fe);
        }
        return out;
    }

    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("nutrition", getNutrition());
        result.put("saturation", getSaturation());
        result.put("can-always-eat", canAlwaysEat());
        result.put("eat-seconds", getEatSeconds());
        ItemStack convert = getUsingConvertsTo();
        if (convert != null) result.put("using-converts-to", convert);
        result.put("effects", getEffects());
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
    public float getEatSeconds() { return eatSeconds; }

    @Override
    public void setEatSeconds(float eatSeconds) {
        if (!(eatSeconds > 0)) throw new IllegalArgumentException("Eat seconds must be positive");
        this.eatSeconds = eatSeconds;
    }

    @Override
    public ItemStack getUsingConvertsTo() { return usingConvertsTo == null ? null : usingConvertsTo.clone(); }

    @Override
    public void setUsingConvertsTo(ItemStack item) {
        if (item != null && item.isEmpty()) throw new IllegalArgumentException("Item cannot be empty");
        this.usingConvertsTo = item == null ? null : item.clone();
    }

    /** Paper 는 목록을 매번 새로 감싸 돌려준다 — 고치려면 setEffects 로 되돌려 줘야 한다. */
    @Override
    public List<FoodEffect> getEffects() {
        List<FoodEffect> out = new ArrayList<>();
        for (FoodEffect e : effects) out.add(new CraftFoodEffect(e));
        return out;
    }

    @Override
    public void setEffects(List<FoodEffect> effects) {
        List<FoodEffect> copy = new ArrayList<>();
        for (FoodEffect e : effects) copy.add(new CraftFoodEffect(e));
        this.effects = copy;
    }

    @Override
    public FoodEffect addEffect(PotionEffect effect, float probability) {
        if (!(probability >= 0 && probability <= 1)) throw new IllegalArgumentException("Probability cannot be outside range [0,1]");
        CraftFoodEffect added = new CraftFoodEffect(effect, probability);
        effects.add(added);
        return new CraftFoodEffect(added);
    }

    @Override
    public int hashCode() {
        return Objects.hash(7, nutrition, saturation, canAlwaysEat, eatSeconds, usingConvertsTo, effects);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        CraftFoodComponent o = (CraftFoodComponent) obj;
        return nutrition == o.nutrition && saturation == o.saturation && canAlwaysEat == o.canAlwaysEat && eatSeconds == o.eatSeconds
                && Objects.equals(usingConvertsTo, o.usingConvertsTo) && effects.equals(o.effects);
    }

    @Override
    public String toString() {
        return "CraftFoodComponent{nutrition=" + nutrition + ", saturation=" + saturation + ", canAlwaysEat=" + canAlwaysEat + ", eatSeconds=" + eatSeconds
                + ", usingConvertsTo=" + usingConvertsTo + ", effects=" + effects + "}";
    }

    @SerializableAs("FoodEffect")
    public static class CraftFoodEffect implements FoodEffect {

        private PotionEffect effect;
        private float probability;

        public CraftFoodEffect(FoodEffect other) {
            this(other.getEffect(), other.getProbability());
        }

        public CraftFoodEffect(Map<String, Object> map) {
            this(required(map, "effect", PotionEffect.class), map.get("probability") instanceof Number n ? n.floatValue() : 1f);
        }

        CraftFoodEffect(PotionEffect effect, float probability) {
            this.effect = effect;
            this.probability = probability;
        }

        @Override
        public Map<String, Object> serialize() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("effect", getEffect());
            result.put("probability", getProbability());
            return result;
        }

        @Override
        public PotionEffect getEffect() { return effect; }

        @Override
        public void setEffect(PotionEffect effect) { this.effect = effect; }

        @Override
        public float getProbability() { return probability; }

        @Override
        public void setProbability(float probability) {
            if (!(probability >= 0 && probability <= 1)) throw new IllegalArgumentException("Probability cannot be outside range [0,1]");
            this.probability = probability;
        }

        @Override
        public int hashCode() { return Objects.hash(5, effect, probability); }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null || getClass() != obj.getClass()) return false;
            CraftFoodEffect o = (CraftFoodEffect) obj;
            return Objects.equals(effect, o.effect) && probability == o.probability;
        }

        @Override
        public String toString() { return "CraftFoodEffect{effect=" + effect + ", probability=" + probability + "}"; }
    }
}
