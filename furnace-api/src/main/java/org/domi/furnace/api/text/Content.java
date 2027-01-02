// 텍스트 내용 종류(바닐라 ComponentContents): 글자·번역·키 바인딩·점수·선택자·NBT·글 속 그림.
package org.domi.furnace.api.text;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.domi.furnace.api.entity.ProfileProperty;

public sealed interface Content {

    /** 바닐라 PlainTextContents. */
    record Literal(String text) implements Content {
        public Literal { Objects.requireNonNull(text, "text"); }
    }

    /**
     * 바닐라 TranslatableContents. args 원소는 {@link Text} 또는 원시값(String·Number·Boolean)이며, 바닐라처럼 원시값 그대로 직렬화된다.
     *
     * @param fallback 클라이언트가 키를 모를 때 쓸 문장(없으면 null)
     */
    record Translatable(String key, String fallback, List<Object> args) implements Content {
        public Translatable {
            Objects.requireNonNull(key, "key");
            for (Object a : args) {
                if (!(a instanceof Text || a instanceof String || a instanceof Number || a instanceof Boolean)) {
                    throw new IllegalArgumentException("translation arguments must be Text, String, Number or Boolean: " + a);
                }
            }
            args = List.copyOf(args);
        }
    }

    /** 바닐라 KeybindContents(key.jump 등). 클라이언트 키 설정에 따라 보인다. */
    record Keybind(String keybind) implements Content {
        public Keybind { Objects.requireNonNull(keybind, "keybind"); }
    }

    /** 바닐라 ScoreContents. */
    record Score(String name, String objective) implements Content {
        public Score {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(objective, "objective");
        }
    }

    /** 바닐라 SelectorContents(@a 등). separator 없으면 null. */
    record Selector(String pattern, Text separator) implements Content {
        public Selector { Objects.requireNonNull(pattern, "pattern"); }
    }

    /** NBT 출처 — 블록 좌표·엔티티 선택자·저장소 키. */
    sealed interface NbtSource {
        record Block(String pos) implements NbtSource {}

        record Entity(String selector) implements NbtSource {}

        record Storage(String id) implements NbtSource {}
    }

    /** 바닐라 NbtContents. */
    record Nbt(String path, boolean interpret, Text separator, NbtSource source) implements Content {
        public Nbt {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(source, "source");
        }
    }

    /** 바닐라 ObjectContents 의 아이템·블록 그림(AtlasSprite, 1.21.9). 글자가 아니라 아틀라스의 그림 한 장이 놓인다. */
    record Sprite(String atlas, String sprite) implements Content {
        public static final String DEFAULT_ATLAS = "minecraft:blocks";

        public Sprite {
            atlas = atlas == null ? DEFAULT_ATLAS : namespaced(atlas);
            sprite = namespaced(Objects.requireNonNull(sprite, "sprite"));
        }

        /** 평문 표시: "[sprite]" 또는 "[sprite@atlas]"(minecraft: 은 뗀다). */
        public String description() {
            String s = shortName(sprite);
            return atlas.equals(DEFAULT_ATLAS) ? "[" + s + "]" : "[" + s + "@" + shortName(atlas) + "]";
        }

        private static String namespaced(String id) { return id.indexOf(':') < 0 ? "minecraft:" + id : id; }

        private static String shortName(String id) { return id.startsWith("minecraft:") ? id.substring(10) : id; }
    }

    /** 바닐라 ObjectContents 의 플레이어 얼굴(PlayerSprite, 1.21.9). 프로필은 클라이언트가 확인한다. */
    record PlayerHead(Profile player, boolean hat) implements Content {
        public PlayerHead { Objects.requireNonNull(player, "player"); }

        public String description() { return player.name() == null ? "[unknown player head]" : "[" + player.name() + " head]"; }
    }

    /**
     * 바닐라 ResolvableProfile 의 저장 꼴. 없는 칸은 null(properties 는 빈 목록). 이름·UUID 가 둘 다 있거나 속성이 있으면 고정, 하나뿐이면 클라이언트가 찾는다.
     *
     * @param texture 겉모습 덮어쓰기(PlayerSkin.Patch) — cape·elytra·model("slim"/"wide")도 같다
     */
    record Profile(String name, UUID id, List<ProfileProperty> properties, String texture, String cape, String elytra, String model) {
        public Profile {
            properties = properties == null ? List.of() : List.copyOf(properties);
            if (name != null && (name.length() > 16 || !name.chars().allMatch(c -> c > 32 && c < 127))) {
                throw new IllegalArgumentException("Player name contained disallowed characters: '" + name + "'");
            }
        }

        /** 저장 꼴 그대로의 NBT(바닐라 ResolvableProfile.CODEC). */
        public org.domi.furnace.api.nbt.NbtCompound toNbt() { return TextNbt.profileFields(this); }

        public static Profile named(String name) { return new Profile(Objects.requireNonNull(name, "name"), null, null, null, null, null, null); }

        public static Profile of(UUID id) { return new Profile(null, Objects.requireNonNull(id, "id"), null, null, null, null, null); }
    }
}
