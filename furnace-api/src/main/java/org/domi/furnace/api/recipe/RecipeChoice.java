// 레시피 재료 하나가 받아들이는 아이템으로, 아이템 키 목록 또는 아이템 태그다. 개수·컴포넌트는 보지 않는다(바닐라 1.21.1 Ingredient 와 같다).
package org.domi.furnace.api.recipe;

import java.util.List;
import java.util.Objects;

public sealed interface RecipeChoice {

    /** 목록 안의 아이템 중 하나. */
    record Items(List<String> items) implements RecipeChoice {
        public Items {
            Objects.requireNonNull(items, "items");
            if (items.isEmpty()) throw new IllegalArgumentException("the ingredient item list is empty");
            items = items.stream().map(RecipeChoice::normalize).toList();
        }
    }

    /** 아이템 태그(minecraft:planks, #는 붙이지 않는다). */
    record Tag(String tag) implements RecipeChoice {
        public Tag {
            Objects.requireNonNull(tag, "tag");
            tag = normalize(tag.startsWith("#") ? tag.substring(1) : tag);
        }
    }

    /**
     * 여러 갈래 중 하나(아이템과 태그를 섞은 재료). 비어 있으면 "아무것도 없음"이다. 대장장이 작업대의 비워 둘 수 있는 칸에만 쓴다.
     */
    record Any(List<RecipeChoice> choices) implements RecipeChoice {
        public Any {
            Objects.requireNonNull(choices, "choices");
            choices = List.copyOf(choices);
        }
    }

    /**
     * 아이템 종류와 컴포넌트가 모두 같은 스택 중 하나(개수는 보지 않는다). Bukkit ExactChoice 에 해당한다.
     * 클라이언트 레시피 북에는 같은 종류의 아이템으로 보인다.
     */
    record Exact(List<org.domi.furnace.api.item.ItemStack> stacks) implements RecipeChoice {
        public Exact {
            Objects.requireNonNull(stacks, "stacks");
            if (stacks.isEmpty()) throw new IllegalArgumentException("the ingredient item list is empty");
            stacks = List.copyOf(stacks);
            for (var s : stacks) if (s.isEmpty()) throw new IllegalArgumentException("an exact choice cannot hold an empty stack");
        }
    }

    /**
     * base 에 든 아이템 중 test 가 참인 것만(Furnace 전용). 예: 내구도와 상관없이 표시(영속 데이터)만 보는 재료. test 는 제작·화로가 도는 region
     * 스레드 어디서든 불리므로 상태를 바꾸지 않는 함수여야 한다(던지면 거짓). 레시피 북의 표시와 자동 채우기는 base 로 판단한다.
     * Matching 은 {@link Any} 안에 넣을 수 없다.
     */
    record Matching(RecipeChoice base, java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> test) implements RecipeChoice {
        public Matching {
            Objects.requireNonNull(base, "base");
            Objects.requireNonNull(test, "test");
            if (base instanceof Matching) throw new IllegalArgumentException("a matching choice cannot wrap another matching choice");
        }
    }

    static RecipeChoice matching(RecipeChoice base, java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> test) {
        return new Matching(base, test);
    }

    /** 비어 있는 재료(그 칸에는 아무것도 놓지 않는다). 대장장이 작업대 칸에만 쓴다. */
    RecipeChoice NONE = new Any(List.of());

    static RecipeChoice item(String... items) { return new Items(List.of(items)); }

    static RecipeChoice tag(String tag) { return new Tag(tag); }

    private static String normalize(String id) {
        Objects.requireNonNull(id, "id");
        return id.indexOf(':') < 0 ? "minecraft:" + id : id;
    }
}
