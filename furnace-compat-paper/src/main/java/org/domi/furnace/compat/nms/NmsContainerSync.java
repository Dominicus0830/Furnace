package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.inventory.Inventory;

/**
 * 껍데기 {@code SimpleContainer} 하위 클래스가 서버 칸에 묶이는 공통 방법(몹 칸 {@link NmsEntityContainer}, 플레이어 엔더 상자 {@link NmsPlayerEnderChest}).
 * 공개 메서드마다 주인 쪽에서 "서버 칸을 읽어 {@code items} 에 채우고 → Paper 몸통 → 달라진 칸을 서버에 쓴다"를 한 덩어리로 돈다.
 * 안쪽 호출은 바깥 덩어리 안이라 다시 동기화하지 않는다. 돌려주는 스택은 칸에 묶여 있어 고치면 칸이 바뀐다({@link ItemStack#liveContainerSlot}).
 */
final class NmsContainerSync {

    /** 서버 칸에 대한 작업 하나를 주인 스레드(또는 어느 스레드든 안전한 곳)에서 돈다. */
    interface Caller {
        <T> T call(String what, Function<Inventory, T> task);
    }

    private final Caller caller;
    private final BooleanSupplier linked;
    private final Supplier<NonNullList<ItemStack>> rawItems;
    private int depth;

    NmsContainerSync(Caller caller, BooleanSupplier linked, Supplier<NonNullList<ItemStack>> rawItems) {
        this.caller = caller;
        this.linked = linked;
        this.rawItems = rawItems;
    }

    private ItemStack live(int slot, org.domi.furnace.api.item.ItemStack now) {
        return ItemStack.liveContainerSlot((expect, next) -> caller.call("Container#slot", inv -> inv.update(slot, cur -> cur.equals(expect) ? next : null).join()), now);
    }

    /** 지금 스레드가 {@link #sync} 덩어리 안인가(부르는 쪽이 같은 잠금으로 줄 세울 때만 뜻이 있다). */
    boolean inside() { return depth > 0; }

    <T> T sync(String what, Supplier<T> body) {
        if (depth > 0 || !linked.getAsBoolean()) return body.get();
        return caller.call(what, inv -> {
            depth++;
            try {
                List<org.domi.furnace.api.item.ItemStack> before = inv.contents().join();
                var mine = rawItems.get();
                int n = Math.min(before.size(), mine.size());
                for (int i = 0; i < n; i++) mine.set(i, live(i, before.get(i)));
                T result = body.get();
                for (int i = 0; i < n; i++) {
                    ItemStack s = mine.get(i);
                    var now = s.furnaceValue();
                    if (!now.equals(before.get(i))) {
                        inv.set(i, now).join();
                        s.furnaceBindLive((expect, next) -> false);   // 아래서 칸 번호로 다시 묶는다
                        mine.set(i, live(i, now));
                    }
                }
                return result;
            } finally {
                depth--;
            }
        });
    }
}
