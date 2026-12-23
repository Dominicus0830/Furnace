package org.domi.furnace.compat.paper;

import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.EntityType;
import org.domi.furnace.api.internal.StatsInternals;
import org.domi.furnace.compat.CompatInternals;

/**
 * Bukkit 통계 읽기·쓰기(Paper CraftStatistic 자리). 검사 순서·문구는 Paper 와 같다. 늘리기는 "지금 값 + n" 을 정하기로(포화 없음 — Paper 와 같다),
 * 줄여서 0 아래가 되면 정하기 검사에서 IllegalArgumentException. 서버 통계 이름: 사용자 통계 {@code minecraft:<바닐라 이름>},
 * 종류가 있는 통계 {@code minecraft:<종류>:minecraft:<키>}.
 */
public final class BukkitStatistics {

    private BukkitStatistics() {}

    private static StatsInternals bridge() { return CompatInternals.get().stats(); }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    // ------------------------------------------------------------------ 이름

    /** 더 받는 것 없는 통계의 바닐라 사용자 통계 이름(Paper CraftStatistic 대응표 — Bukkit 이름과 다른 것만 적는다). */
    public static String vanillaCustomStat(Statistic statistic) {
        return switch (statistic.name()) {
            case "DROP_COUNT" -> "drop";
            case "PLAY_ONE_MINUTE" -> "play_time";
            case "CAKE_SLICES_EATEN" -> "eat_cake_slice";
            case "CAULDRON_FILLED" -> "fill_cauldron";
            case "CAULDRON_USED" -> "use_cauldron";
            case "ARMOR_CLEANED" -> "clean_armor";
            case "BANNER_CLEANED" -> "clean_banner";
            case "BREWINGSTAND_INTERACTION" -> "interact_with_brewingstand";
            case "BEACON_INTERACTION" -> "interact_with_beacon";
            case "DROPPER_INSPECTED" -> "inspect_dropper";
            case "HOPPER_INSPECTED" -> "inspect_hopper";
            case "DISPENSER_INSPECTED" -> "inspect_dispenser";
            case "NOTEBLOCK_PLAYED" -> "play_noteblock";
            case "NOTEBLOCK_TUNED" -> "tune_noteblock";
            case "FLOWER_POTTED" -> "pot_flower";
            case "TRAPPED_CHEST_TRIGGERED" -> "trigger_trapped_chest";
            case "ENDERCHEST_OPENED" -> "open_enderchest";
            case "ITEM_ENCHANTED" -> "enchant_item";
            case "RECORD_PLAYED" -> "play_record";
            case "FURNACE_INTERACTION" -> "interact_with_furnace";
            case "CRAFTING_TABLE_INTERACTION" -> "interact_with_crafting_table";
            case "CHEST_OPENED" -> "open_chest";
            case "SHULKER_BOX_OPENED" -> "open_shulker_box";
            default -> statistic.getKey().getKey();
        };
    }

    /** 바닐라 통계 이름 → Bukkit 통계(Paper CraftStatistic.getBukkitStatistic). 대응이 없으면 null. 값 하나(material·entity)는 아래 두 메서드로 얻는다. */
    public static Statistic bukkitStatistic(String name) {
        String n = name.startsWith("minecraft:") ? name.substring(10) : name;
        int i = n.indexOf(':');
        if (i < 0) {
            for (Statistic s : Statistic.values()) if (s.getType() == Statistic.Type.UNTYPED && vanillaCustomStat(s).equals(n)) return s;
            return null;
        }
        return switch (n.substring(0, i)) {
            case "mined" -> Statistic.MINE_BLOCK;
            case "crafted" -> Statistic.CRAFT_ITEM;
            case "used" -> Statistic.USE_ITEM;
            case "broken" -> Statistic.BREAK_ITEM;
            case "picked_up" -> Statistic.PICKUP;
            case "dropped" -> Statistic.DROP;
            case "killed" -> Statistic.KILL_ENTITY;
            case "killed_by" -> Statistic.ENTITY_KILLED_BY;
            default -> null;
        };
    }

    /** 이름의 값 부분(예: "minecraft:mined:minecraft:stone" → minecraft:stone)을 키로. 커스텀이면 null. */
    public static org.bukkit.NamespacedKey statisticValueKey(String name) {
        String n = name.startsWith("minecraft:") ? name.substring(10) : name;
        int i = n.indexOf(':');
        return i < 0 ? null : org.bukkit.NamespacedKey.fromString(n.substring(i + 1));
    }

    /** Paper getMaterialStatistic: 짝이 없으면 null. */
    private static String materialStat(Statistic statistic, Material material) {
        String type;
        if (statistic == Statistic.MINE_BLOCK) type = "mined";
        else if (statistic == Statistic.CRAFT_ITEM) type = "crafted";
        else if (statistic == Statistic.USE_ITEM) type = "used";
        else if (statistic == Statistic.BREAK_ITEM) type = "broken";
        else if (statistic == Statistic.PICKUP) type = "picked_up";
        else if (statistic == Statistic.DROP) type = "dropped";
        else return null;
        String name = "minecraft:" + type + ":" + material.getKey();
        return bridge().valid(name) ? name : null;
    }

    /** Paper getEntityStatistic: 이름 없는 종류(UNKNOWN)·짝 없는 통계는 null. */
    private static String entityStat(Statistic statistic, EntityType entityType) {
        check(entityType != null, "EntityType cannot be null");
        if (entityType.getName() == null) return null;
        String type;
        if (statistic == Statistic.KILL_ENTITY) type = "killed";
        else if (statistic == Statistic.ENTITY_KILLED_BY) type = "killed_by";
        else return null;
        String name = "minecraft:" + type + ":" + entityType.getKey();
        return bridge().valid(name) ? name : null;
    }

    // ------------------------------------------------------------------ 사용자 통계

    public static int get(UUID player, Statistic statistic) {
        check(statistic != null, "Statistic cannot be null");
        check(statistic.getType() == Statistic.Type.UNTYPED, "Must supply additional parameter for this statistic");
        return bridge().get(player, "minecraft:" + vanillaCustomStat(statistic));
    }

    public static void set(UUID player, Statistic statistic, int newValue) {
        check(statistic != null, "Statistic cannot be null");
        check(statistic.getType() == Statistic.Type.UNTYPED, "Must supply additional parameter for this statistic");
        check(newValue >= 0, "Value must be greater than or equal to 0");
        bridge().set(player, "minecraft:" + vanillaCustomStat(statistic), newValue);
    }

    public static void increment(UUID player, Statistic statistic, int amount) {
        check(amount > 0, "Amount must be greater than 0");
        set(player, statistic, get(player, statistic) + amount);
    }

    public static void decrement(UUID player, Statistic statistic, int amount) {
        check(amount > 0, "Amount must be greater than 0");
        set(player, statistic, get(player, statistic) - amount);
    }

    // ------------------------------------------------------------------ 블록·아이템 통계

    public static int get(UUID player, Statistic statistic, Material material) {
        check(statistic != null, "Statistic cannot be null");
        check(material != null, "Material cannot be null");
        check(statistic.getType() == Statistic.Type.BLOCK || statistic.getType() == Statistic.Type.ITEM, "This statistic does not take a Material parameter");
        String name = materialStat(statistic, material);
        check(name != null, "The supplied Material " + material + " does not have a corresponding statistic");
        return bridge().get(player, name);
    }

    public static void set(UUID player, Statistic statistic, Material material, int newValue) {
        check(statistic != null, "Statistic cannot be null");
        check(material != null, "Material cannot be null");
        check(newValue >= 0, "Value must be greater than or equal to 0");
        check(statistic.getType() == Statistic.Type.BLOCK || statistic.getType() == Statistic.Type.ITEM, "This statistic does not take a Material parameter");
        String name = materialStat(statistic, material);
        check(name != null, "The supplied Material " + material + " does not have a corresponding statistic");
        bridge().set(player, name, newValue);
    }

    public static void increment(UUID player, Statistic statistic, Material material, int amount) {
        check(amount > 0, "Amount must be greater than 0");
        set(player, statistic, material, get(player, statistic, material) + amount);
    }

    public static void decrement(UUID player, Statistic statistic, Material material, int amount) {
        check(amount > 0, "Amount must be greater than 0");
        set(player, statistic, material, get(player, statistic, material) - amount);
    }

    // ------------------------------------------------------------------ 엔티티 통계

    public static int get(UUID player, Statistic statistic, EntityType entityType) {
        check(statistic != null, "Statistic cannot be null");
        check(entityType != null, "EntityType cannot be null");
        check(statistic.getType() == Statistic.Type.ENTITY, "This statistic does not take an EntityType parameter");
        String name = entityStat(statistic, entityType);
        check(name != null, "The supplied EntityType " + entityType + " does not have a corresponding statistic");
        return bridge().get(player, name);
    }

    public static void set(UUID player, Statistic statistic, EntityType entityType, int newValue) {
        check(statistic != null, "Statistic cannot be null");
        check(entityType != null, "EntityType cannot be null");
        check(newValue >= 0, "Value must be greater than or equal to 0");
        check(statistic.getType() == Statistic.Type.ENTITY, "This statistic does not take an EntityType parameter");
        String name = entityStat(statistic, entityType);
        check(name != null, "The supplied EntityType " + entityType + " does not have a corresponding statistic");
        bridge().set(player, name, newValue);
    }

    public static void increment(UUID player, Statistic statistic, EntityType entityType, int amount) {
        check(amount > 0, "Amount must be greater than 0");
        set(player, statistic, entityType, get(player, statistic, entityType) + amount);
    }

    public static void decrement(UUID player, Statistic statistic, EntityType entityType, int amount) {
        check(amount > 0, "Amount must be greater than 0");
        set(player, statistic, entityType, get(player, statistic, entityType) - amount);
    }
}
