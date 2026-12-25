// 바닐라 SweetBerryBushBlock: 나이 0~3. 다 자라면(2 이상) 따서 열매를 떨구고 나이 1로. 뼛가루로 자란다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.level.block.SweetBerryBushBlock")
public class SweetBerryBushBlock extends BushBlock implements BonemealableBlock {

    private static final Prop AGE = B.prop("age");

    public SweetBerryBushBlock(int block) { super(block); }

    @Override
    public boolean isRandomlyTicking(int state) { return AGE.intValue(state) < 3; }

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) {
        int age = AGE.intValue(state);
        if (age < 3 && random.nextFloat() < (100 / (100.0f * 5)) && level.getRawBrightness(pos.above(), 0) >= 9) {
            int s = AGE.withInt(state, age + 1);
            if (!B.grow(level, pos, s, 2)) return;
            level.gameEvent("minecraft:block_change", pos, null, s);
        }
    }

    /**
     * entityInside: 여우·벌이 아닌 생물은 (0.8, 0.75, 0.8) 로 끼이고, 자란(나이 1 이상) 덤불에서 옆으로 움직였으면
     * (xOld·zOld 와 0.003 이상 차이, 플레이어가 조종하는 탈것은 클라이언트가 알린 움직임) 달콤한 열매 덤불 피해 1.
     */
    @Override
    public void entityInside(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Entity entity) {
        if (!(entity instanceof org.domi.furnace.server.entity.LivingEntity) || entity instanceof org.domi.furnace.server.entity.Fox
                || entity instanceof org.domi.furnace.server.entity.Bee) return;
        entity.makeStuckInBlock(STUCK_XZ, STUCK_Y, STUCK_XZ);
        if (AGE.intValue(state) == 0) return;
        double dx = entity.xOld - entity.x(), dz = entity.zOld - entity.z();
        if (entity.getControllingPassenger() instanceof org.domi.furnace.server.entity.Player rider) {   // isControlledByClient → getKnownMovement
            double[] known = entity.isAlive() ? rider.knownMovement() : new double[] {entity.vx(), 0.0, entity.vz()};
            dx = known[0];
            dz = known[2];
        }
        if (hurtsMoving(dx, dz)) {
            org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.block(pos), () -> entity.hurt(org.domi.furnace.server.entity.Entity.Damage.SWEET_BERRY_BUSH, 1.0F));   // Paper directBlock
        }
    }

    public static final double STUCK_XZ = 0.8F, STUCK_Y = 0.75;

    /** 플레이어 쪽(Region): 나이 1 이상이고 이번 이동의 가로 변위가 0.003 이상이면 피해. 끼임은 클라이언트가 계산한다. */
    public static boolean hurtsPlayer(int state, double dx, double dz) { return AGE.intValue(state) > 0 && (dx != 0.0 || dz != 0.0) && hurtsMoving(dx, dz); }

    private static boolean hurtsMoving(double dx, double dz) { return Math.abs(dx) >= 0.003F || Math.abs(dz) >= 0.003F; }

    @Override
    public InteractionResult useItemOn(ItemStack stack, int state, BlockLevel level, Pos pos, BlockActor player, int hand, Hit hit) {
        boolean full = AGE.intValue(state) == 3;
        return !full && B.holds(stack, "minecraft:bone_meal")
                ? InteractionResult.PASS : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(int state, BlockLevel level, Pos pos, BlockActor player, Hit hit) {
        int age = AGE.intValue(state);
        if (age > 1) {
            int n = 1 + level.random().nextInt(2);
            var drops = B.harvest(level, player, pos, B.stack("minecraft:sweet_berries", n + (age == 3 ? 1 : 0)));
            if (drops == null) return InteractionResult.SUCCESS;   // CraftBukkit: 이벤트를 막으면 따지 않고 SUCCESS
            for (ItemStack drop : drops) level.popResource(pos, drop);
            level.playSound(null, pos, "minecraft:block.sweet_berry_bush.pick_berries", "blocks", 1.0F, 0.8F + level.random().nextFloat() * 0.4F);
            int s = AGE.withInt(state, 1);
            level.setBlock(pos, s, 2);
            level.gameEvent("minecraft:block_change", pos, player, s);
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state) { return AGE.intValue(state) < 3; }

    @Override
    public boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state) { return true; }

    @Override
    public void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state) {
        B.grow(level, pos, AGE.withInt(state, Math.min(3, AGE.intValue(state) + 1)), 2);
    }
}
