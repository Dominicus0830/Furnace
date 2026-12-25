// Paper 값 빌더의 검사(조건을 어기면 Paper 처럼 IllegalArgumentException, 같은 문구).
package org.domi.furnace.compat.paper.datacomponent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.inventory.ItemStack;

final class Checks {

    private Checks() {}

    static void check(boolean ok, String message, Object... args) {
        if (!ok) throw new IllegalArgumentException(String.format(message, args));
    }

    static <T> List<T> copy(List<T> list) { return Collections.unmodifiableList(new ArrayList<>(list)); }

    /** 아이템 목록의 사본(원본과 결과 어느 쪽을 고쳐도 다른 쪽이 안 바뀐다). */
    static List<ItemStack> stacks(List<ItemStack> list) {
        List<ItemStack> out = new ArrayList<>(list.size());
        for (ItemStack s : list) out.add(s.clone());
        return Collections.unmodifiableList(out);
    }

    static ItemStack present(ItemStack stack) {
        check(stack != null, "stack cannot be null");
        check(!stack.isEmpty(), "stack cannot be empty");
        return stack.clone();
    }

    /** 최대 개수를 넘기지 않게 담는다. */
    static <T> void add(List<T> list, T value, int max, String message) {
        check(list.size() + 1 <= max, message, max, list.size() + 1);
        list.add(value);
    }
}
