// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// Art 의 상수 객체(Paper 처럼 Art 가 인터페이스라 Craft 클래스가 값이다).
package org.bukkit.craftbukkit;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.Art;

public class CraftArt extends io.papermc.paper.util.OldEnumHolderable<Art, net.minecraft.world.entity.decoration.PaintingVariant> implements Art {

    private static final Map<String, Art> BY_NAME = new LinkedHashMap<>();
    private static final Map<NamespacedKey, Art> BY_KEY = new LinkedHashMap<>();

    private final NamespacedKey key;
    private final String name;
    private final int ordinal;
    private net.minecraft.world.entity.decoration.PaintingVariant handle;

    private CraftArt(NamespacedKey key, net.minecraft.world.entity.decoration.PaintingVariant handle) {
        this.key = key;
        this.handle = handle;
        this.name = key.getKey().toUpperCase(Locale.ROOT).replace('.', '_');
        this.ordinal = BY_NAME.size();
    }

    /** 인터페이스 상수를 만드는 자리(선언 순서대로 한 번씩). */
    public static Art create(String path) {
        CraftArt value = new CraftArt(NamespacedKey.minecraft(path), null);
        BY_NAME.put(value.name, value);
        BY_KEY.put(value.key, value);
        return value;
    }

    /** 상수는 인터페이스가 초기화될 때 만들어진다. */
    private static void ensureLoaded() {
        try {
            Class.forName("org.bukkit.Art", true, CraftArt.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    public static Art valueOf(String name) {
        ensureLoaded();
        java.util.Objects.requireNonNull(name, "Name is null");
        Art value = BY_NAME.get(name);
        if (value == null) throw new IllegalArgumentException("No Art found with the name " + name);
        return value;
    }

    public static Art[] values() {
        ensureLoaded();
        return BY_NAME.values().toArray(new Art[0]);
    }

    /** 키로 찾기(없으면 null). */
    public static Art byKey(NamespacedKey key) {
        ensureLoaded();
        return key == null ? null : BY_KEY.get(key);
    }

    /** 가로 블록 수. */
    @Override
    public int getBlockWidth() { return size()[0]; }

    /** 세로 블록 수. */
    @Override
    public int getBlockHeight() { return size()[1]; }

    @Override
    @Deprecated
    public int getId() { return ordinal; }

    /** 이름으로 찾기(대소문자·밑줄 무시, 없으면 null). */
    public static Art byName(String name) {
        String n = name.toLowerCase(Locale.ROOT).replace("_", "");
        for (Art a : values()) if (a.getKey().getKey().replace("_", "").equals(n)) return a;
        return null;
    }

    @Override
    public net.kyori.adventure.key.Key assetId() { return key(); }

    @Override
    public net.kyori.adventure.text.Component title() {
        return net.kyori.adventure.text.Component.translatable("painting.minecraft." + key.getKey() + ".title", net.kyori.adventure.text.format.NamedTextColor.YELLOW);
    }

    /** 작가 칸이 없는 그림(데이터 값)은 null. */
    @Override
    public net.kyori.adventure.text.Component author() {
        return switch (key.getKey()) {
            case "earth", "fire", "water", "wind", "wither" -> null;
            default -> net.kyori.adventure.text.Component.translatable("painting.minecraft." + key.getKey() + ".author", net.kyori.adventure.text.format.NamedTextColor.GRAY);
        };
    }

    /** 가로·세로 블록 수(painting_variant 1.21.4 데이터 값). */
    private int[] size() {
        return switch (key.getKey()) {
            case "alban" -> new int[] {1, 1};
            case "aztec" -> new int[] {1, 1};
            case "aztec2" -> new int[] {1, 1};
            case "backyard" -> new int[] {3, 4};
            case "baroque" -> new int[] {2, 2};
            case "bomb" -> new int[] {1, 1};
            case "bouquet" -> new int[] {3, 3};
            case "burning_skull" -> new int[] {4, 4};
            case "bust" -> new int[] {2, 2};
            case "cavebird" -> new int[] {3, 3};
            case "changing" -> new int[] {4, 2};
            case "cotan" -> new int[] {3, 3};
            case "courbet" -> new int[] {2, 1};
            case "creebet" -> new int[] {2, 1};
            case "dennis" -> new int[] {3, 3};
            case "donkey_kong" -> new int[] {4, 3};
            case "earth" -> new int[] {2, 2};
            case "endboss" -> new int[] {3, 3};
            case "fern" -> new int[] {3, 3};
            case "fighters" -> new int[] {4, 2};
            case "finding" -> new int[] {4, 2};
            case "fire" -> new int[] {2, 2};
            case "graham" -> new int[] {1, 2};
            case "humble" -> new int[] {2, 2};
            case "kebab" -> new int[] {1, 1};
            case "lowmist" -> new int[] {4, 2};
            case "match" -> new int[] {2, 2};
            case "meditative" -> new int[] {1, 1};
            case "orb" -> new int[] {4, 4};
            case "owlemons" -> new int[] {3, 3};
            case "passage" -> new int[] {4, 2};
            case "pigscene" -> new int[] {4, 4};
            case "plant" -> new int[] {1, 1};
            case "pointer" -> new int[] {4, 4};
            case "pond" -> new int[] {3, 4};
            case "pool" -> new int[] {2, 1};
            case "prairie_ride" -> new int[] {1, 2};
            case "sea" -> new int[] {2, 1};
            case "skeleton" -> new int[] {4, 3};
            case "skull_and_roses" -> new int[] {2, 2};
            case "stage" -> new int[] {2, 2};
            case "sunflowers" -> new int[] {3, 3};
            case "sunset" -> new int[] {2, 1};
            case "tides" -> new int[] {3, 3};
            case "unpacked" -> new int[] {4, 4};
            case "void" -> new int[] {2, 2};
            case "wanderer" -> new int[] {1, 2};
            case "wasteland" -> new int[] {1, 1};
            case "water" -> new int[] {2, 2};
            case "wind" -> new int[] {2, 2};
            case "wither" -> new int[] {2, 2};
            default -> throw new IllegalStateException("unknown painting " + key);
        };
    }

    @Override
    public net.minecraft.world.entity.decoration.PaintingVariant getHandle() {
        if (handle == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftArt#getHandle", "not linked to the server registry value yet");
        }
        return handle;
    }

    @Override
    public net.minecraft.core.Holder<net.minecraft.world.entity.decoration.PaintingVariant> getHolder() { return net.minecraft.core.Holder.direct(getHandle()); }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public String name() { return name; }

    @Override
    public int ordinal() { return ordinal; }

    @Override
    public String toString() { return name; }
}
