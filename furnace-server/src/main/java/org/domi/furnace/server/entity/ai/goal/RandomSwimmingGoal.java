// 바닐라 RandomSwimmingGoal: 물속을 무작위로 헤엄친다. 목표 칸은 BehaviorUtils.getRandomSwimmablePos 로 고른다.
package org.domi.furnace.server.entity.ai.goal;

import org.domi.furnace.server.entity.PathfinderMob;
import org.domi.furnace.server.entity.ai.behavior.BehaviorUtils;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.goal.RandomSwimmingGoal")
public class RandomSwimmingGoal extends RandomStrollGoal {

    public RandomSwimmingGoal(PathfinderMob mob, double speed, int interval) { super(mob, speed, interval); }

    @Override
    protected double[] getPosition() { return BehaviorUtils.getRandomSwimmablePos(mob, 10, 7); }
}
