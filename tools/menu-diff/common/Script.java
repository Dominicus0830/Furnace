import java.io.*;
import java.util.*;

/** 두 서버에 똑같이 넣는 무작위 클릭열. 씨앗만으로 정해지고 상태는 보지 않는다. */
class Script {
    /** 한쪽 서버의 창 하나. */
    interface Side {
        /** 새 플레이어로 창을 열고 칸 수를 돌려준다. */
        int open(String menu) throws Exception;
        /** 플레이어 인벤토리 번호(0..8 단축, 9..35, 36..39 갑옷, 40 왼손)에 넣는다. */
        void give(int index, String item, int count, String tag) throws Exception;
        /** 창 칸에 곧바로 넣는다(놓을 수 있는지 보지 않는다). */
        void put(int slot, String item, int count, String tag) throws Exception;
        void click(int slot, int button, String type);
        void button(int id);
        void rename(String name);
        void trade(int index);
        void beacon(String primary, String secondary);
        void recipe(String id, boolean all);
        void close();
        /** 칸·커서·이번 단계에 던진 것. */
        String dump();
    }

    static final String[] MENUS = {"inventory", "crafting", "chest", "shulker", "hopper", "dispenser", "furnace", "brewing", "anvil", "grindstone",
        "smithing", "cartography", "stonecutter", "loom", "enchantment", "beacon", "merchant", "donkey"};

    // 이름*최대 겹침*태그
    static final String[] COMMON = {"dirt*64", "cobblestone*64", "ender_pearl*16", "potion*1*{Potion:\"minecraft:water\"}", "diamond_sword*1*{Damage:5}",
        "bundle*1", "bundle*1*{Items:[{id:\"minecraft:dirt\",Count:10b}]}", "bundle*1*{Items:[{id:\"minecraft:ender_pearl\",Count:3b},{id:\"minecraft:dirt\",Count:20b}]}",
        "dirt*64*{display:{Name:'{\"text\":\"a\"}'}}", "iron_helmet*1", "elytra*1", "shulker_box*1*{BlockEntityTag:{Items:[{Slot:0b,id:\"minecraft:dirt\",Count:1b}]}}"};
    static final Map<String, String[]> OWN = Map.ofEntries(
        Map.entry("inventory", new String[] {"oak_log*64", "oak_planks*64", "stick*64", "coal*64", "iron_chestplate*1", "diamond_boots*1*{Enchantments:[{id:\"minecraft:binding_curse\",lvl:1s}]}", "shield*1", "carved_pumpkin*64"}),
        Map.entry("crafting", new String[] {"oak_log*64", "oak_planks*64", "stick*64", "milk_bucket*1", "sugar*64", "egg*16", "wheat*64", "honey_bottle*16", "iron_ingot*64", "bucket*16",
            "written_book*16*{title:\"t\",author:\"a\",pages:['{\"text\":\"x\"}'],generation:0}", "writable_book*1", "firework_star*64", "gunpowder*64", "paper*64", "diamond_sword*1*{Damage:900}", "leather_boots*1", "red_dye*64", "dragon_breath*64", "arrow*64", "lingering_potion*1*{Potion:\"minecraft:swiftness\"}"}),
        Map.entry("furnace", new String[] {"raw_iron*64", "coal*64", "lava_bucket*1", "bucket*16", "sponge*64", "wet_sponge*64", "iron_ingot*64"}),
        Map.entry("brewing", new String[] {"potion*1*{Potion:\"minecraft:awkward\"}", "glass_bottle*64", "blaze_powder*64", "nether_wart*64", "splash_potion*1"}),
        Map.entry("anvil", new String[] {"diamond_sword*1*{Damage:900}", "diamond*64", "enchanted_book*1*{StoredEnchantments:[{id:\"minecraft:sharpness\",lvl:3s}]}", "diamond_sword*1*{Enchantments:[{id:\"minecraft:sharpness\",lvl:3s}],Damage:3}", "iron_ingot*64", "iron_chestplate*1*{Damage:100}", "name_tag*64"}),
        Map.entry("grindstone", new String[] {"diamond_sword*1*{Damage:900}", "enchanted_book*1*{StoredEnchantments:[{id:\"minecraft:sharpness\",lvl:3s}]}", "diamond_sword*1*{Enchantments:[{id:\"minecraft:sharpness\",lvl:3s}],Damage:3}", "iron_helmet*1*{Enchantments:[{id:\"minecraft:unbreaking\",lvl:1s},{id:\"minecraft:vanishing_curse\",lvl:1s}]}"}),
        Map.entry("smithing", new String[] {"netherite_upgrade_smithing_template*64", "diamond_sword*1*{Damage:9}", "netherite_ingot*64", "coast_armor_trim_smithing_template*64", "iron_chestplate*1", "gold_ingot*64", "redstone*64"}),
        Map.entry("cartography", new String[] {"filled_map*64*{map:A}", "filled_map*64*{map:B}", "map*64", "paper*64", "glass_pane*64"}),
        Map.entry("stonecutter", new String[] {"stone*64", "cobblestone*64", "andesite*64", "cut_copper*64"}),
        Map.entry("loom", new String[] {"white_banner*16", "red_banner*16*{BlockEntityTag:{Patterns:[{Pattern:\"bs\",Color:1}]}}", "red_dye*64", "blue_dye*64", "creeper_banner_pattern*1", "globe_banner_pattern*1"}),
        Map.entry("enchantment", new String[] {"lapis_lazuli*64", "diamond_sword*1", "book*64", "iron_helmet*1", "lapis_lazuli*64"}),
        Map.entry("beacon", new String[] {"iron_ingot*64", "diamond*64", "emerald*64"}),
        Map.entry("merchant", new String[] {"emerald*64", "emerald*64", "paper*64", "wheat*64", "diamond_sword*1*{Damage:3}", "emerald*64*{display:{Name:'{\"text\":\"e\"}'}}"}),
        Map.entry("donkey", new String[] {"chest*64", "saddle*1", "saddle*1", "wheat*64"}));
    static final String[] RECIPES = {"crafting_table", "stick", "oak_planks", "cake", "torch", "bucket", "bread", "sugar_from_honey_bottle", "lime_dye"};
    static final String[] EFFECTS = {"speed", "haste", "resistance", "jump_boost", "strength", "regeneration", "luck", null};

    static void run(Side side, PrintStream out, String menus, long seed, int cases, int steps) throws Exception {
        for (String menu : menus.equals("all") ? MENUS : menus.split(","))
            for (int c = 0; c < cases; c++) one(side, out, menu, seed + c, steps);
        out.flush();
    }

    static String[] pick(Random r, String[] own) {
        String[] from = own != null && r.nextInt(3) != 0 ? own : COMMON;
        return from[r.nextInt(from.length)].split("\\*", 3);
    }

    static int count(Random r, int max, boolean over) {
        if (over && r.nextInt(3) == 0) return 1 + r.nextInt(127);
        return switch (r.nextInt(4)) { case 0 -> 1; case 1 -> max; default -> 1 + r.nextInt(max); };
    }

    static void one(Side s, PrintStream out, String menu, long seed, int steps) throws Exception {
        Random r = new Random(seed * 31 + menu.hashCode());
        String name = menu + "/" + seed;
        int size = s.open(menu);
        boolean over = r.nextInt(4) == 0;   // 플러그인이 만든 과적 스택이 섞인 판
        String[] own = OWN.get(menu);
        int fill = 3 + r.nextInt(38);
        for (int i = 0; i < fill; i++) {
            String[] it = pick(r, own);
            s.give(r.nextInt(3) == 0 ? r.nextInt(9) : r.nextInt(41), it[0], count(r, Integer.parseInt(it[1]), over), it.length > 2 ? it[2] : null);
        }
        if (over || r.nextBoolean()) for (int i = r.nextInt(8); i > 0; i--) {
            String[] it = pick(r, own);
            int slot = r.nextInt(size);
            int n = count(r, Integer.parseInt(it[1]), over);
            if (slot < ownSlots(menu, size) && !resultSlot(menu, slot)) s.put(slot, it[0], n, it.length > 2 ? it[2] : null);
        }
        out.println(name + " 0 start " + s.dump());
        int top = ownSlots(menu, size);
        for (int k = 1; k <= steps; k++) {
            String op;
            try {
                op = step(s, r, menu, size, top);
            } catch (Throwable t) {   // 바닐라가 예외를 내는 자리(베틀 등)는 그 판을 여기서 끝낸다
                while (t.getCause() != null) t = t.getCause();
                out.println(name + " " + k + " !" + t.getClass().getSimpleName() + "@" + t.getStackTrace()[0].getFileName());
                return;
            }
            out.println(name + " " + k + " " + op + " " + s.dump());
        }
        s.close();
        out.println(name + " " + (steps + 1) + " close " + s.dump());
    }

    static int ownSlots(String menu, int size) { return menu.equals("inventory") ? 9 : size - 36; }

    static boolean resultSlot(String menu, int slot) {
        return switch (menu) {
            case "inventory", "crafting" -> slot == 0;
            case "furnace", "anvil", "grindstone", "cartography", "merchant" -> slot == 2;
            case "smithing", "loom" -> slot == 3;
            case "stonecutter" -> slot == 1;
            default -> false;
        };
    }

    static int slot(Random r, int size, int top) {
        int k = r.nextInt(20);
        if (k == 0) return -999;
        if (k < 10) return r.nextInt(top);
        if (k < 13) return size - 1 - r.nextInt(9);
        return r.nextInt(size);
    }

    static String step(Side s, Random r, String menu, int size, int top) {
        int k = r.nextInt(100);
        if (k < 12) switch (menu) {
            case "stonecutter", "loom", "enchantment": {
                int id = r.nextInt(menu.equals("enchantment") ? 3 : 45);
                s.button(id);
                return "button:" + id;
            }
            case "anvil": {
                String n = new String[] {"", "b", "이름", "Diamond Sword"}[r.nextInt(4)];
                s.rename(n);
                return "rename:" + n.replace(' ', '_');
            }
            case "merchant": {
                int id = r.nextInt(6);
                s.trade(id);
                return "trade:" + id;
            }
            case "beacon": {
                String a = EFFECTS[r.nextInt(EFFECTS.length)], b = EFFECTS[r.nextInt(EFFECTS.length)];
                s.beacon(a, b);
                return "beacon:" + a + "," + b;
            }
            case "inventory", "crafting", "furnace": {
                String id = menu.equals("furnace") ? "iron_ingot_from_smelting_raw_iron" : RECIPES[r.nextInt(RECIPES.length)];
                boolean all = r.nextBoolean();
                s.recipe("minecraft:" + id, all);
                return "recipe:" + id + "," + all;
            }
            default:
        }
        if (k < 40) return click(s, slot(r, size, top), r.nextInt(2), "PICKUP");
        if (k < 55) return click(s, slot(r, size, top), r.nextInt(2), "QUICK_MOVE");
        if (k < 72) {
            int b = r.nextInt(10);
            if (b == 9) b = 40;
            // 자기 칸 위에서 자기 번호를 누르는 경우도 섞는다
            int slot = r.nextInt(5) == 0 && b < 9 && !menu.equals("inventory") ? size - 9 + b : Math.max(0, slot(r, size, top));
            return click(s, slot, b, "SWAP");
        }
        if (k < 77) return click(s, slot(r, size, top), r.nextInt(2), "THROW");
        if (k < 85) return click(s, slot(r, size, top), r.nextInt(2), "PICKUP_ALL");
        if (k < 87) return click(s, slot(r, size, top), 2, "CLONE");
        StringBuilder b = new StringBuilder();
        int type = r.nextInt(20) == 0 ? 2 : r.nextInt(2);
        if (r.nextInt(20) != 0) b.append(click(s, -999, type << 2, "QUICK_CRAFT")).append('+');
        for (int i = r.nextInt(6); i >= 0; i--) b.append(click(s, Math.max(0, slot(r, size, top)), type << 2 | 1, "QUICK_CRAFT")).append('+');
        if (r.nextInt(20) == 0) type ^= 1;
        return b.append(click(s, -999, type << 2 | 2, "QUICK_CRAFT")).toString();
    }

    static String click(Side s, int slot, int button, String type) {
        s.click(slot, button, type);
        return type + ":" + slot + "," + button;
    }
}
