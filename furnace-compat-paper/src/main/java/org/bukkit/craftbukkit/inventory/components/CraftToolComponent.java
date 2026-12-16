// Paper CraftToolComponent — minecraft:tool 컴포넌트 값.
package org.bukkit.craftbukkit.inventory.components;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.inventory.meta.components.ToolComponent;

@SerializableAs("Tool")
public final class CraftToolComponent implements ToolComponent {

    private float defaultMiningSpeed;
    private int damagePerBlock;
    private List<ToolRule> rules;

    public CraftToolComponent(CraftToolComponent tool) {
        this.defaultMiningSpeed = tool.defaultMiningSpeed;
        this.damagePerBlock = tool.damagePerBlock;
        this.rules = copyRules(tool.rules);
    }

    public CraftToolComponent(Map<String, Object> map) {
        this.defaultMiningSpeed = map.get("default-mining-speed") instanceof Number n ? n.floatValue() : 1f;
        this.damagePerBlock = map.get("damage-per-block") instanceof Number n ? n.intValue() : 1;
        List<ToolRule> list = new ArrayList<>();
        Object o = map.get("rules");
        if (o != null) {
            if (!(o instanceof Iterable<?> it)) throw new IllegalArgumentException("rules(" + o + ") is not a valid " + Iterable.class);
            for (Object r : it) {
                if (!(r instanceof ToolRule tr)) throw new IllegalArgumentException("Object (" + (r == null ? null : r.getClass()) + ") in rule list is not valid");
                list.add(tr);
            }
        }
        this.rules = copyRules(list);
    }

    private static List<ToolRule> copyRules(List<ToolRule> in) {
        List<ToolRule> out = new ArrayList<>();
        for (ToolRule r : in) out.add(new CraftToolRule(r));
        return out;
    }

    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("default-mining-speed", getDefaultMiningSpeed());
        result.put("damage-per-block", getDamagePerBlock());
        result.put("rules", getRules());
        return result;
    }

    @Override
    public float getDefaultMiningSpeed() { return defaultMiningSpeed; }

    @Override
    public void setDefaultMiningSpeed(float speed) { this.defaultMiningSpeed = speed; }

    @Override
    public int getDamagePerBlock() { return damagePerBlock; }

    @Override
    public void setDamagePerBlock(int damage) {
        if (damage < 0) throw new IllegalArgumentException(String.format("damage must be >= 0, was %d", damage));
        this.damagePerBlock = damage;
    }

    @Override
    public List<ToolRule> getRules() { return copyRules(rules); }

    @Override
    public void setRules(List<ToolRule> rules) {
        Objects.requireNonNull(rules, "rules must not be null");
        this.rules = copyRules(rules);
    }

    @Override
    public ToolRule addRule(Material block, Float speed, Boolean correctForDrops) {
        Objects.requireNonNull(block, "block must not be null");
        if (!block.isBlock()) throw new IllegalArgumentException(String.format("block must be a block type, given %s", block.getKey()));
        return add(new CraftToolRule(List.of(block), null, speed, correctForDrops));
    }

    @Override
    public ToolRule addRule(Collection<Material> blocks, Float speed, Boolean correctForDrops) {
        Objects.requireNonNull(blocks, "blocks must not be null");
        for (Material m : blocks) {
            if (!m.isBlock()) throw new IllegalArgumentException(String.format("blocks contains non-block type: %s", m.getKey()));
        }
        return add(new CraftToolRule(new ArrayList<>(blocks), null, speed, correctForDrops));
    }

    @Override
    public ToolRule addRule(Tag<Material> tag, Float speed, Boolean correctForDrops) {
        return add(new CraftToolRule(null, blockTagKey(tag), speed, correctForDrops));
    }

    private ToolRule add(CraftToolRule rule) {
        if (rule.getSpeed() != null && !(rule.getSpeed() > 0)) throw new IllegalArgumentException("speed must be positive");
        rules.add(rule);
        return new CraftToolRule(rule);
    }

    @Override
    public boolean removeRule(ToolRule rule) {
        Objects.requireNonNull(rule, "rule must not be null");
        return rules.remove(new CraftToolRule(rule));
    }

    /** 블록 태그만 받는다(Paper 는 CraftBlockTag 가 아니면 거절). */
    static NamespacedKey blockTagKey(Tag<Material> tag) {
        if (tag == null || Bukkit.getTag(Tag.REGISTRY_BLOCKS, tag.getKey(), Material.class) == null) throw new IllegalArgumentException("tag must be a block tag");
        return tag.getKey();
    }

    @Override
    public int hashCode() { return Objects.hash(defaultMiningSpeed, damagePerBlock, rules); }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        CraftToolComponent o = (CraftToolComponent) obj;
        return defaultMiningSpeed == o.defaultMiningSpeed && damagePerBlock == o.damagePerBlock && rules.equals(o.rules);
    }

    @Override
    public String toString() {
        return "CraftToolComponent{defaultMiningSpeed=" + defaultMiningSpeed + ", damagePerBlock=" + damagePerBlock + ", rules=" + rules + "}";
    }

    @SerializableAs("ToolRule")
    public static class CraftToolRule implements ToolRule {

        /** 직접 고른 블록(태그면 null). */
        private Collection<Material> blocks;
        /** 태그로 고른 경우 그 키(직접이면 null). */
        private NamespacedKey tag;
        private Float speed;
        private Boolean correctForDrops;

        public CraftToolRule(ToolRule other) {
            if (other instanceof CraftToolRule c) {
                this.blocks = c.blocks == null ? null : new ArrayList<>(c.blocks);
                this.tag = c.tag;
            } else {
                this.blocks = new ArrayList<>(other.getBlocks());
            }
            this.speed = other.getSpeed();
            this.correctForDrops = other.isCorrectForDrops();
        }

        public CraftToolRule(Map<String, Object> map) {
            this.speed = map.get("speed") instanceof Number n ? n.floatValue() : null;
            this.correctForDrops = map.get("correct-for-drops") instanceof Boolean b ? b : null;
            Object o = map.get("blocks");
            if (o instanceof String s && s.startsWith("#")) {
                this.tag = NamespacedKey.fromString(s.substring(1));
            } else {
                List<Material> list = new ArrayList<>();
                if (o instanceof String s) o = List.of(s);
                if (o instanceof Iterable<?> it) {
                    for (Object e : it) {
                        Material m = e instanceof Material mm ? mm : Material.matchMaterial(String.valueOf(e));
                        if (m != null) list.add(m);
                    }
                }
                this.blocks = list;
            }
        }

        CraftToolRule(Collection<Material> blocks, NamespacedKey tag, Float speed, Boolean correctForDrops) {
            this.blocks = blocks;
            this.tag = tag;
            this.speed = speed;
            this.correctForDrops = correctForDrops;
        }

        @Override
        public Map<String, Object> serialize() {
            Map<String, Object> result = new LinkedHashMap<>();
            if (tag != null) {
                result.put("blocks", "#" + tag);
            } else {
                List<String> keys = new ArrayList<>();
                for (Material m : blocks) keys.add(m.getKey().toString());
                result.put("blocks", keys);
            }
            if (speed != null) result.put("speed", speed);
            if (correctForDrops != null) result.put("correct-for-drops", correctForDrops);
            return result;
        }

        @Override
        public Collection<Material> getBlocks() {
            if (tag == null) return new LinkedHashSet<>(blocks);
            Tag<Material> t = Bukkit.getTag(Tag.REGISTRY_BLOCKS, tag, Material.class);
            return t == null ? new LinkedHashSet<>() : new LinkedHashSet<>(t.getValues());
        }

        @Override
        public void setBlocks(Material block) {
            Objects.requireNonNull(block, "block must not be null");
            if (!block.isBlock()) throw new IllegalArgumentException(String.format("block must be a block type, given %s", block.getKey()));
            this.blocks = new ArrayList<>(List.of(block));
            this.tag = null;
        }

        @Override
        public void setBlocks(Collection<Material> blocks) {
            Objects.requireNonNull(blocks, "blocks must not be null");
            for (Material m : blocks) {
                if (!m.isBlock()) throw new IllegalArgumentException(String.format("blocks contains non-block type: %s", m.getKey()));
            }
            this.blocks = new ArrayList<>(blocks);
            this.tag = null;
        }

        @Override
        public void setBlocks(Tag<Material> tag) {
            this.tag = blockTagKey(tag);
            this.blocks = null;
        }

        @Override
        public Float getSpeed() { return speed; }

        @Override
        public void setSpeed(Float speed) {
            if (speed != null && !(speed > 0)) throw new IllegalArgumentException("speed must be positive");
            this.speed = speed;
        }

        @Override
        public Boolean isCorrectForDrops() { return correctForDrops; }

        @Override
        public void setCorrectForDrops(Boolean correct) { this.correctForDrops = correct; }

        @Override
        public int hashCode() { return Objects.hash(blocks == null ? null : new LinkedHashSet<>(blocks), tag, speed, correctForDrops); }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null || getClass() != obj.getClass()) return false;
            CraftToolRule o = (CraftToolRule) obj;
            return Objects.equals(tag, o.tag) && Objects.equals(speed, o.speed) && Objects.equals(correctForDrops, o.correctForDrops)
                    && Objects.equals(blocks == null ? null : new LinkedHashSet<>(blocks), o.blocks == null ? null : new LinkedHashSet<>(o.blocks));
        }

        @Override
        public String toString() { return "CraftToolRule{blocks=" + (tag != null ? "#" + tag : blocks) + ", speed=" + speed + ", correctForDrops=" + correctForDrops + "}"; }
    }
}
