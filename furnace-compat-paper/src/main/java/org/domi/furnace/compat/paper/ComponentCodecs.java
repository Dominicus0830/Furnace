// 아이템 컴포넌트 minecraft:food·minecraft:tool 의 SNBT ↔ Paper 값 객체(CraftFoodComponent·CraftToolComponent). 값 객체의 공개 API 와 Paper 의 Map 생성자만 쓴다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.components.CraftFoodComponent;
import org.bukkit.craftbukkit.inventory.components.CraftToolComponent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.FoodComponent;
import org.bukkit.inventory.meta.components.ToolComponent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;

public final class ComponentCodecs {

    private ComponentCodecs() {}

    /** 컴포넌트가 없는 메타의 food 기본값(Paper CraftMetaItem#getFood). */
    public static CraftFoodComponent defaultFood() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nutrition", 0);
        m.put("saturation", 0f);
        return new CraftFoodComponent(m);
    }

    /** 컴포넌트가 없는 메타의 tool 기본값(Paper CraftMetaItem#getTool: 규칙 없음, 속도 1, 블록당 내구도 1). */
    public static CraftToolComponent defaultTool() { return new CraftToolComponent(new LinkedHashMap<String, Object>()); }

    // ---- food

    public static CraftFoodComponent foodFrom(String snbt) {
        NbtCompound c = NbtCompound.parse(snbt);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nutrition", c.getInt("nutrition"));
        m.put("saturation", c.getFloat("saturation"));
        m.put("can-always-eat", c.getBoolean("can_always_eat"));
        m.put("eat-seconds", c.contains("eat_seconds") ? c.getFloat("eat_seconds") : 1.6f);
        if (c.contains("using_converts_to")) m.put("using-converts-to", stackOf(c.getCompound("using_converts_to")));
        List<FoodComponent.FoodEffect> effects = new ArrayList<>();
        for (Object o : c.getList("effects").values()) {
            if (!(o instanceof NbtCompound e)) continue;
            PotionEffect p = effectOf(e.getCompound("effect"));
            if (p == null) continue;
            Map<String, Object> em = new LinkedHashMap<>();
            em.put("effect", p);
            em.put("probability", e.contains("probability") ? e.getFloat("probability") : 1f);
            effects.add(new CraftFoodComponent.CraftFoodEffect(em));
        }
        m.put("effects", effects);
        return new CraftFoodComponent(m);
    }

    public static String foodTo(FoodComponent f) {
        NbtCompound c = new NbtCompound();
        c.putInt("nutrition", f.getNutrition());
        c.putFloat("saturation", f.getSaturation());
        if (f.canAlwaysEat()) c.putBoolean("can_always_eat", true);
        if (f.getEatSeconds() != 1.6f) c.putFloat("eat_seconds", f.getEatSeconds());
        ItemStack conv = f.getUsingConvertsTo();
        if (conv != null) c.putCompound("using_converts_to", compoundOf(conv));
        NbtList list = new NbtList();
        for (FoodComponent.FoodEffect e : f.getEffects()) {
            NbtCompound ec = new NbtCompound();
            ec.putCompound("effect", compoundOf(e.getEffect()));
            if (e.getProbability() != 1f) ec.putFloat("probability", e.getProbability());
            list.add(ec);
        }
        if (!list.isEmpty()) c.putList("effects", list);
        return Snbt.write(c);
    }

    // ---- tool

    public static CraftToolComponent toolFrom(String snbt) {
        NbtCompound c = NbtCompound.parse(snbt);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("default-mining-speed", c.contains("default_mining_speed") ? c.getFloat("default_mining_speed") : 1f);
        m.put("damage-per-block", c.contains("damage_per_block") ? c.getInt("damage_per_block") : 1);
        List<ToolComponent.ToolRule> rules = new ArrayList<>();
        for (Object o : c.getList("rules").values()) {
            if (!(o instanceof NbtCompound r)) continue;
            Map<String, Object> rm = new LinkedHashMap<>();
            Object blocks = r.get("blocks");
            if (blocks instanceof NbtList l) {
                List<String> ids = new ArrayList<>();
                for (Object b : l.values()) ids.add(String.valueOf(b));
                rm.put("blocks", ids);
            } else if (blocks instanceof String s) {
                rm.put("blocks", s);
            }
            if (r.contains("speed")) rm.put("speed", r.getFloat("speed"));
            if (r.contains("correct_for_drops")) rm.put("correct-for-drops", r.getBoolean("correct_for_drops"));
            rules.add(new CraftToolComponent.CraftToolRule(rm));
        }
        m.put("rules", rules);
        return new CraftToolComponent(m);
    }

    public static String toolTo(ToolComponent t) {
        NbtCompound c = new NbtCompound();
        NbtList rules = new NbtList();
        for (ToolComponent.ToolRule r : t.getRules()) {
            Map<String, Object> rm = r.serialize();
            NbtCompound rc = new NbtCompound();
            Object blocks = rm.get("blocks");
            if (blocks instanceof String s) {
                rc.putString("blocks", s);
            } else if (blocks instanceof List<?> l) {
                NbtList ids = new NbtList();
                for (Object b : l) ids.add(String.valueOf(b));
                rc.putList("blocks", ids);
            }
            if (r.getSpeed() != null) rc.putFloat("speed", r.getSpeed());
            if (r.isCorrectForDrops() != null) rc.putBoolean("correct_for_drops", r.isCorrectForDrops());
            rules.add(rc);
        }
        c.putList("rules", rules);
        if (t.getDefaultMiningSpeed() != 1f) c.putFloat("default_mining_speed", t.getDefaultMiningSpeed());
        if (t.getDamagePerBlock() != 1) c.putInt("damage_per_block", t.getDamagePerBlock());
        return Snbt.write(c);
    }

    // ---- 공용 값

    private static PotionEffect effectOf(NbtCompound e) {
        PotionEffectType type = PotionEffectType.getByKey(NamespacedKey.fromString(e.getString("id")));
        if (type == null) return null;
        boolean particles = !e.contains("show_particles") || e.getBoolean("show_particles");
        boolean icon = e.contains("show_icon") ? e.getBoolean("show_icon") : particles;
        return new PotionEffect(type, e.contains("duration") ? e.getInt("duration") : 0, e.getByte("amplifier"), e.getBoolean("ambient"), particles, icon);
    }

    private static NbtCompound compoundOf(PotionEffect p) {
        NbtCompound e = new NbtCompound();
        e.putString("id", p.getType().getKey().toString());
        e.putByte("amplifier", (byte) p.getAmplifier());
        e.putInt("duration", p.getDuration());
        e.putBoolean("ambient", p.isAmbient());
        e.putBoolean("show_particles", p.hasParticles());
        e.putBoolean("show_icon", p.hasIcon());
        return e;
    }

    private static NbtCompound compoundOf(ItemStack s) {
        org.domi.furnace.api.item.ItemStack f = CompatItems.toFurnace(s);
        NbtCompound c = new NbtCompound();
        c.putString("id", f.type());
        c.putInt("count", f.amount());
        NbtCompound comps = new NbtCompound();
        for (var e : f.components().entrySet()) comps.put(e.getKey(), Snbt.parse(e.getValue()));
        for (String id : f.removedComponents()) comps.putCompound("!" + id, new NbtCompound());
        if (!comps.isEmpty()) c.putCompound("components", comps);
        return c;
    }

    private static ItemStack stackOf(NbtCompound c) {
        java.util.TreeMap<String, String> comps = new java.util.TreeMap<>();
        java.util.TreeSet<String> removed = new java.util.TreeSet<>();
        for (var e : c.getCompound("components").entries()) {
            if (e.getKey().startsWith("!")) removed.add(e.getKey().substring(1));
            else comps.put(e.getKey(), Snbt.write(e.getValue()));
        }
        int count = c.contains("count") ? c.getInt("count") : 1;
        return CompatItems.copyOf(new org.domi.furnace.api.item.ItemStack(c.getString("id"), count, comps, removed));
    }
}
