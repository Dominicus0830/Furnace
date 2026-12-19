// 발사 동작이 부르는 Bukkit BlockDispenseEvent(Paper 의 동작별 호출): 개체 대신 "한 개 아이템 + 속도" 로 부르고,
// 취소하면 그대로 끝, 아이템이 바뀌고 다른 동작이 있으면 그 동작이 대신 돈다(DISPENSER_REGISTRY 조회, 기본 동작 포함).
package org.domi.furnace.server.block.dispenser;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.plugin.GameEvents;

final class DispenseEvents {

    private DispenseEvents() {}

    /**
     * ret 가 null 이 아니면 호출자는 곧바로 ret 를 돌려준다(취소: 원래 스택, 다른 동작에 넘김: 원래 스택 또는 그 동작의 결과).
     * 아니면 item·속도로 이어 간다. 구독자가 없으면 한 개짜리 원래 아이템과 주어진 속도.
     */
    record Fired(ItemStack ret, ItemStack item, double vx, double vy, double vz) {}

    /** dispenseResult: 다른 동작에 넘길 때 그 동작의 결과를 돌려줄지(투사체) 원래 스택을 돌려줄지(그 밖). */
    static Fired fire(BlockSource s, ItemStack stack, DispenseItemBehavior self, double vx, double vy, double vz, boolean dispenseResult) {
        ItemStack one = stack.withCount(1);
        var ge = s.level().gameEvents();
        if (!ge.wantsBlockDispense()) return new Fired(null, one, vx, vy, vz);
        var out = ge.blockDispense(s.level().dimension(), s.pos(), new GameEvents.Dispensed(one, vx, vy, vz));
        if (out == null) return new Fired(stack, one, vx, vy, vz);
        if (!out.item().equals(one)) {
            DispenseItemBehavior other = DispenseBehaviors.get(out.item());
            if (other != DispenseItemBehavior.NOOP && other != self) {
                ItemStack r = other.dispense(s, out.item());
                return new Fired(dispenseResult ? r : stack, one, vx, vy, vz);
            }
        }
        return new Fired(null, out.item(), out.vx(), out.vy(), out.vz());
    }
}
