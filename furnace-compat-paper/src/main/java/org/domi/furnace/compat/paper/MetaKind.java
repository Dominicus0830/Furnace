// ItemMeta 의 종류(Paper 1.21.1 SerializableMeta 의 meta-type 한 값에 해당) — 어느 아이템이 어느 종류의 메타를 쓰는지, 그 종류가 맡는 컴포넌트가 무엇인지, 만드는 법.
// 종류별 값은 메타 안에 따로 두지 않고 컴포넌트 사본(CraftMetaItem#work) 위에서 읽고 쓴다 — 그래서 종류를 바꿔 옮기거나 되읽어도 값이 새지 않는다.
package org.domi.furnace.compat.paper;

import java.util.Set;

public enum MetaKind {

    /** 종류별 데이터가 없는 메타(Paper CraftMetaItem). 모든 아이템에 붙일 수 있다. */
    UNSPECIFIC("UNSPECIFIC", Set.of()) {
        @Override
        boolean appliesTo(String itemType) { return true; }
    },

    /** 머리 아이템: 소유자 프로필·음표 소리(Paper SKULL). */
    SKULL("SKULL", Set.of("minecraft:profile", "minecraft:note_block_sound")) {
        @Override
        boolean appliesTo(String itemType) {
            return switch (itemType) {
                case "minecraft:player_head", "minecraft:creeper_head", "minecraft:dragon_head", "minecraft:piglin_head", "minecraft:skeleton_skull",
                        "minecraft:wither_skeleton_skull", "minecraft:zombie_head" -> true;
                default -> false;
            };
        }
    },

    /** 채워진 지도: 번호·배율(map_post_processing)·색(Paper MAP). */
    MAP("MAP", Set.of("minecraft:map_id", "minecraft:map_post_processing", "minecraft:map_color")) {
        @Override
        boolean appliesTo(String itemType) { return itemType.equals("minecraft:filled_map"); }
    },

    /** 현수막 아이템(16색): 무늬 겹(Paper BANNER). */
    BANNER("BANNER", Set.of("minecraft:banner_patterns")) {
        @Override
        boolean appliesTo(String itemType) {
            return itemType.startsWith("minecraft:") && itemType.endsWith("_banner") && BANNER_COLORS.contains(itemType.substring(10, itemType.length() - 7));
        }
    },

    /** 방패: 바탕 색과 무늬 겹(Paper SHIELD). */
    SHIELD("SHIELD", Set.of("minecraft:base_color", "minecraft:banner_patterns")) {
        @Override
        boolean appliesTo(String itemType) { return itemType.equals("minecraft:shield"); }
    },

    /** 금속·거북 방어구(투구·갑옷·바지·신발): 장식(Paper ARMOR). */
    ARMOR("ARMOR", Set.of("minecraft:trim")) {
        @Override
        boolean appliesTo(String itemType) { return METAL_ARMOR.contains(itemType); }
    },

    /** 가죽 말 갑옷: 염색 색(Paper LEATHER_ARMOR — 이 종류의 메타는 가죽 방어구에도 붙는다). */
    LEATHER_ARMOR("LEATHER_ARMOR", Set.of("minecraft:dyed_color")) {
        @Override
        boolean appliesTo(String itemType) { return itemType.equals("minecraft:leather_horse_armor"); }

        @Override
        public boolean accepts(MetaKind itemKind) { return itemKind == LEATHER_ARMOR || itemKind == COLORABLE_ARMOR; }
    },

    /** 물약·투척·잔류 물약·감정 화살: 물약 종류·사용자 효과·색·이름(Paper POTION). */
    POTION("POTION", Set.of("minecraft:potion_contents")) {
        @Override
        boolean appliesTo(String itemType) {
            return switch (itemType) {
                case "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:tipped_arrow" -> true;
                default -> false;
            };
        }
    },

    /** 폭죽 로켓: 비행 시간·효과 목록(Paper FIREWORK). */
    FIREWORK("FIREWORK", Set.of("minecraft:fireworks")) {
        @Override
        boolean appliesTo(String itemType) { return itemType.equals("minecraft:firework_rocket"); }
    },

    /** 폭죽 별: 효과 하나(Paper FIREWORK_EFFECT). */
    FIREWORK_EFFECT("FIREWORK_EFFECT", Set.of("minecraft:firework_explosion")) {
        @Override
        boolean appliesTo(String itemType) { return itemType.equals("minecraft:firework_star"); }
    },

    /** 책과 깃펜: 쪽(Paper BOOK — 이 메타는 BookMeta 도 구현하지만 제목·저자·세대는 없다). */
    WRITABLE_BOOK("BOOK", Set.of("minecraft:writable_book_content")) {
        @Override
        boolean appliesTo(String itemType) { return itemType.equals("minecraft:writable_book"); }
    },

    /** 서명한 책: 제목·저자·세대·쪽·해석 여부(Paper BOOK_SIGNED). */
    WRITTEN_BOOK("BOOK_SIGNED", Set.of("minecraft:written_book_content")) {
        @Override
        boolean appliesTo(String itemType) { return itemType.equals("minecraft:written_book"); }
    },

    /** 지식 책: 풀리는 조리법 목록(Paper KNOWLEDGE_BOOK). */
    KNOWLEDGE_BOOK("KNOWLEDGE_BOOK", Set.of("minecraft:recipes")) {
        @Override
        boolean appliesTo(String itemType) { return itemType.equals("minecraft:knowledge_book"); }
    },

    /** 가죽 투구·갑옷·바지·신발·늑대 갑옷: 염색 색과 장식(Paper COLORABLE_ARMOR). */
    COLORABLE_ARMOR("COLORABLE_ARMOR", Set.of("minecraft:dyed_color", "minecraft:trim")) {
        @Override
        boolean appliesTo(String itemType) {
            return switch (itemType) {
                case "minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots", "minecraft:wolf_armor" -> true;
                default -> false;
            };
        }
    };

    private static final Set<String> METAL_ARMOR = armorNames();

    private static Set<String> armorNames() {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String m : new String[]{"chainmail", "diamond", "golden", "iron", "netherite"}) {
            for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots"}) out.add("minecraft:" + m + "_" + piece);
        }
        out.add("minecraft:turtle_helmet");
        return Set.copyOf(out);
    }

    private static final Set<String> BANNER_COLORS = Set.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray",
            "cyan", "purple", "blue", "brown", "green", "red", "black");

    private final String serialName;
    private final Set<String> handled;

    MetaKind(String serialName, Set<String> handled) {
        this.serialName = serialName;
        this.handled = handled;
    }

    /** 설정 파일의 {@code meta-type} 값. */
    public String serialName() { return serialName; }

    /** 이 종류가 전용 키로 다루는 컴포넌트(직렬화의 "unhandled" 에 넣지 않는다). */
    public Set<String> handledComponents() { return handled; }

    /** 이 종류가 쓰는 아이템 종류인가(UNSPECIFIC 은 따로 본다). */
    abstract boolean appliesTo(String itemType);

    /** 이 종류의 메타를 itemKind 를 쓰는 아이템에 붙일 수 있는가(Paper: 기본은 같은 종류만, 가죽 말 갑옷 메타는 가죽 방어구에도). */
    public boolean accepts(MetaKind itemKind) { return itemKind == this; }

    /** 아이템 종류(예: minecraft:leather_helmet)가 쓰는 메타 종류. 데이터 팩·플러그인 아이템은 UNSPECIFIC. */
    public static MetaKind of(String itemType) {
        for (MetaKind k : values()) {
            if (k != UNSPECIFIC && k.appliesTo(itemType)) return k;
        }
        return UNSPECIFIC;
    }

    /** 설정 파일의 meta-type 이름 → 종류. 아직 지원하지 않는 종류(BOOK 등)와 모르는 이름은 null. */
    public static MetaKind bySerialName(String name) {
        for (MetaKind k : values()) {
            if (k.serialName.equals(name)) return k;
        }
        return null;
    }
}
