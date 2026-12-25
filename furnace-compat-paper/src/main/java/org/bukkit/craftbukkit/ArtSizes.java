// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// painting_variant 1.21.3 의 크기(가로·세로 블록 수).
package org.bukkit.craftbukkit;

final class ArtSizes {

    private ArtSizes() {}

    static int[] of(String key) {
        return switch (key) {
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
            default -> throw new IllegalArgumentException("unknown painting " + key);
        };
    }
}
