package net.minecraft.world.entity.ai.goal;

/**
 * 바닐라 목표 생성자(몹 목표 설계 M2b): 그 자리에서 생성자 몹의 주인 스레드에 서버 목표를 만든다 — {@code NmsGoals#vanilla}. 아이템 판정은
 * {@code NmsGoals#items}(Ingredient 는 아이템 종류 집합, 그 밖의 판정은 주인 스레드에서 스택 사본으로).
 */
class TemptGoal {

    protected TemptGoal(org.domi.furnace.compat.nms.ShimCtor tag) { super(tag); }

    public TemptGoal(net.minecraft.world.entity.PathfinderMob mob, double speed, java.util.function.Predicate<net.minecraft.world.item.ItemStack> items, boolean canScare) {
        super(org.domi.furnace.compat.nms.NmsGoals.vanilla(mob, "TemptGoal", speed, org.domi.furnace.compat.nms.NmsGoals.items(items), canScare));
    }

    public TemptGoal(net.minecraft.world.entity.PathfinderMob mob, double speed, java.util.function.Predicate<net.minecraft.world.item.ItemStack> items, boolean canScare, double stopDistance) {
        this(checkedStopDistance(mob, stopDistance), speed, items, canScare);
    }

    TemptGoal(net.minecraft.world.entity.Mob mob, double speed, java.util.function.Predicate<net.minecraft.world.item.ItemStack> items, boolean canScare, double stopDistance) {
        this(checkedStopDistance(mob, stopDistance), speed, items, canScare);
    }

    /** 서버 목표는 바닐라 기본 멈춤 거리(2.5)의 PathfinderMob 만 만든다. */
    private static net.minecraft.world.entity.PathfinderMob checkedStopDistance(net.minecraft.world.entity.Mob mob, double stopDistance) {
        if (mob instanceof net.minecraft.world.entity.PathfinderMob walker && stopDistance == 2.5) return walker;
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("TemptGoal#<init>", "only a PathfinderMob with the default stop distance 2.5 is supported");
    }
}
