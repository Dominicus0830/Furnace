// Paper PaperCustomGoal(1.21.1 바이트코드 기준): 플러그인 Paper 목표를 NMS 목표로 감싼다. 선택기에 넣으면 서버 어댑터(NmsPluginGoal)가 부른다.
package com.destroystokyo.paper.entity.ai;

import net.minecraft.world.entity.ai.goal.Goal.Flag;
import org.bukkit.entity.Mob;

public class PaperCustomGoal<T extends Mob> extends net.minecraft.world.entity.ai.goal.Goal {
   private final Goal<T> handle;

   public PaperCustomGoal(Goal<T> handle) {
      this.handle = handle;
      this.setFlags(MobGoalHelper.paperToVanilla(handle.getTypes()));
      if (this.getFlags().size() == 0) {
         this.getFlags().addUnchecked(Flag.UNKNOWN_BEHAVIOR);
      }
   }

   public boolean canUse() {
      return this.handle.shouldActivate();
   }

   public boolean canContinueToUse() {
      return this.handle.shouldStayActive();
   }

   public void start() {
      this.handle.start();
   }

   public void stop() {
      this.handle.stop();
   }

   public void tick() {
      this.handle.tick();
   }

   public Goal<T> getHandle() {
      return this.handle;
   }

   public GoalKey<T> getKey() {
      return this.handle.getKey();
   }
}
