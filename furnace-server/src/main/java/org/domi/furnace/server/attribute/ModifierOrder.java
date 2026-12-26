// 바닐라 AttributeInstance 는 연산마다 HashSet<AttributeModifier>(해시는 UUID 의 것)에 수정자를 담고, 값 계산은 그 집합의 순회 순서대로 더하고 곱한다.
// 부동소수는 합산 순서에 따라 마지막 비트가 달라지므로, java.util.HashMap 의 칸 배치(16칸에서 시작, 4분의 3을 넘으면 두 배, 줄지 않음)를 재현해 같은 순서로 계산한다.
// 불변 값이다: 넣기·빼기는 새 표를 돌려준다(속성 읽기는 다른 region 스레드에서도 일어난다).
package org.domi.furnace.server.attribute;

import java.util.Arrays;
import java.util.UUID;

final class ModifierOrder {
    private static final int MIN_N = 16;
    static final ModifierOrder EMPTY = new ModifierOrder(new AttributeModifier[0], MIN_N);

    /** 순회 순서로 늘어놓은 수정자(칸 번호 작은 쪽부터, 같은 칸이면 넣은 순서). 고치지 않는다. */
    private final AttributeModifier[] items;
    private final int n;   // 칸 수(2 의 거듭제곱)

    private ModifierOrder(AttributeModifier[] items, int n) {
        this.items = items;
        this.n = n;
    }

    int size() { return items.length; }

    AttributeModifier at(int i) { return items[i]; }

    private static int slot(UUID id, int n) {
        int h = id.hashCode();
        return (h ^ (h >>> 16)) & (n - 1);
    }

    private int indexOf(UUID id) {
        for (int i = 0; i < items.length; i++) if (items[i].id().equals(id)) return i;
        return -1;
    }

    /** HashSet.add: 같은 UUID 가 있으면 옛것이 그대로 남는다. */
    ModifierOrder put(AttributeModifier m) {
        if (indexOf(m.id()) >= 0) return this;
        int s = slot(m.id(), n), at = 0;
        while (at < items.length && slot(items[at].id(), n) <= s) at++;
        AttributeModifier[] next = new AttributeModifier[items.length + 1];
        System.arraycopy(items, 0, next, 0, at);
        next[at] = m;
        System.arraycopy(items, at, next, at + 1, items.length - at);
        if (next.length <= n * 3 / 4) return new ModifierOrder(next, n);
        int n2 = n * 2;
        Arrays.sort(next, (a, b) -> Integer.compare(slot(a.id(), n2), slot(b.id(), n2)));   // 안정 정렬 = HashMap.resize 가 칸을 둘로 나눌 때 순서를 지키는 것
        return new ModifierOrder(next, n2);
    }

    /** HashSet.remove. 칸 수는 줄지 않는다. */
    ModifierOrder remove(UUID id) {
        int at = indexOf(id);
        if (at < 0) return this;
        AttributeModifier[] next = new AttributeModifier[items.length - 1];
        System.arraycopy(items, 0, next, 0, at);
        System.arraycopy(items, at + 1, next, at, next.length - at);
        return new ModifierOrder(next, n);
    }
}
