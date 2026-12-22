package org.domi.furnace.compat.nms;

import java.util.AbstractList;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code items =>} 줄, 2026-12-19): 용기 블록 엔티티의 바닐라 {@code items}(NonNullList) 필드. 칸 목록의 보기이고
 * 읽고 쓰기가 그 칸의 서버 용기로 간다({@link NmsBlockContainer} — 스레드 규칙·살아 있는 스택·전리품 표 풀기 모두 그쪽). 블록 엔티티마다 늘 같은 목록을 준다(바닐라는
 * 생성자에서 한 번 만든다). 크기는 고정(바닐라 {@code NonNullList.withSize}), {@code set} 은 바닐라 목록 set 처럼 한도 없이 그 객체를 칸에 둔다.
 * 필드 대입(setItems)은 {@link NmsBlockEntityItems#assign} 이 넣은 목록의 내용을 서버 칸에 옮겨 담는다(2026-12-22).
 */
public final class NmsBlockItems {

    private NmsBlockItems() {}

    private static final Map<BlockEntity, NonNullList<ItemStack>> VIEWS = Collections.synchronizedMap(new WeakHashMap<>());

    public static NonNullList<ItemStack> items(BlockEntity self) { return VIEWS.computeIfAbsent(self, View::new); }

    public static void items(BlockEntity self, NonNullList<ItemStack> list) { NmsBlockEntityItems.assign(self, list); }

    private static final class Slots extends AbstractList<ItemStack> {
        private final BlockEntity be;

        Slots(BlockEntity be) { this.be = be; }

        @Override
        public ItemStack get(int index) { return NmsBlockContainer.getItem(be, index); }

        @Override
        public ItemStack set(int index, ItemStack value) {
            ItemStack old = NmsBlockContainer.getItem(be, index);
            NmsBlockContainer.put(be, index, value, "NonNullList#set");
            return old;
        }

        @Override
        public int size() { return NmsBlockContainer.size(be); }
    }

    private static final class View extends NonNullList<ItemStack> {
        View(BlockEntity be) { super(new Slots(be), ItemStack.EMPTY); }
    }
}
