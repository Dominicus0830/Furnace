// 바닐라 DefaultDispenseItemBehavior: 하나를 떼어 앞으로 던진다(속도 6). 실행 → 소리(1000) → 연기(2000, 방향) 순서.
package org.domi.furnace.server.block.dispenser;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.core.dispenser.DefaultDispenseItemBehavior")
public class DefaultDispenseItemBehavior implements DispenseItemBehavior {

    @Override
    public final ItemStack dispense(BlockSource source, ItemStack stack) {
        ItemStack out = execute(source, stack);
        playSound(source);
        playAnimation(source, source.facing());
        return out;
    }

    /** execute: 하나를 떼어 getDispensePosition(0.7)에서 spawnItem. */
    protected ItemStack execute(BlockSource source, ItemStack stack) {
        double[] p = source.dispensePosition(0.7, 0.0, 0.0, 0.0);
        if (!spawnItem(source, stack.withCount(1), 6, source.facing(), p)) return stack;   // 플러그인이 취소했거나 다른 동작으로 넘김: 아이템 그대로
        return stack.withCount(stack.count() - 1);
    }

    /** spawnItem(level, stack, speed, dir, pos): 레벨 난수는 ItemEntity 생성 2 + 속도 1 + triangle 3. */
    public static boolean spawnItem(BlockSource source, ItemStack stack, int speed, int dir, double[] p) {
        var ge = source.level().gameEvents();
        if (!ge.wantsBlockDispense()) return spawnItem(source.level(), stack, speed, dir, p[0], p[1], p[2], null);
        return spawnItem(source.level(), stack, speed, dir, p[0], p[1], p[2], what -> {
            var out = ge.blockDispense(source.level().dimension(), source.pos(), what);
            if (out == null) return null;
            if (out.item().itemId() != stack.itemId()) {   // 종류가 바뀌면 바뀐 아이템의 발사 동작이 대신 돈다(CraftBukkit)
                DispenseItemBehavior other = DispenseBehaviors.get(out.item());
                if (other != DispenseItemBehavior.NOOP && !(other.getClass() == DefaultDispenseItemBehavior.class)) {
                    other.dispense(source, out.item());
                    return null;
                }
            }
            return out;
        });
    }

    protected void playSound(BlockSource source) { defaultSound(source); }

    protected void playAnimation(BlockSource source, int dir) { defaultAnimation(source, dir); }

    private static void defaultSound(BlockSource source) { source.level().levelEvent(null, 1000, source.pos(), 0); }

    private static void defaultAnimation(BlockSource source, int dir) { source.level().levelEvent(null, 2000, source.pos(), dir); }

    /**
     * 바닐라 spawnItem: 높이 보정, ItemEntity 생성(속도 난수 2번), 속도 nextDouble·triangle 3번.
     * gate 가 있으면 개체를 만들고 속도를 정한 뒤 놓기 전에 부른다(CraftBukkit BlockDispenseEvent): 돌려준 값으로 아이템·속도를 바꾸고, null 이면 놓지 않고 false.
     * 난수는 gate 와 상관없이 같은 수를 쓴다.
     */
    private static boolean spawnItem(BlockLevel level, ItemStack stack, int speed, int dir, double x, double y, double z,
                                     java.util.function.UnaryOperator<org.domi.furnace.server.plugin.GameEvents.Dispensed> gate) {
        double yy = y - (Dir.axis(dir) == Dir.AXIS_Y ? 0.125 : 0.15625);
        RandomSource r = level.random();
        if (level instanceof org.domi.furnace.server.block.ChunkLevel cl) {
            var ie = new org.domi.furnace.server.entity.ItemEntity(cl, cl.nextEntityId(), x, yy, z, stack);
            double d = r.nextDouble() * 0.1 + 0.2;
            ie.setDeltaMovement(r.triangle(Dir.DX[dir] * d, 0.0172275 * speed), r.triangle(0.2, 0.0172275 * speed), r.triangle(Dir.DZ[dir] * d, 0.0172275 * speed));
            if (gate != null) {
                var out = gate.apply(new org.domi.furnace.server.plugin.GameEvents.Dispensed(stack, ie.vx(), ie.vy(), ie.vz()));
                if (out == null) return false;
                ie.setItem(out.item());
                ie.setDeltaMovement(out.vx(), out.vy(), out.vz());
            }
            cl.addFreshEntity(ie);
        } else {   // 엔티티를 담지 못하는 레벨: 같은 수의 난수만
            r.nextDouble();
            r.nextDouble();
            double d = r.nextDouble() * 0.1 + 0.2;
            r.triangle(Dir.DX[dir] * d, 0.0172275 * speed);
            r.triangle(0.2, 0.0172275 * speed);
            r.triangle(Dir.DZ[dir] * d, 0.0172275 * speed);
        }
        return true;
    }
}
