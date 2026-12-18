// Paper PaperVanillaGoal(1.21.1 바이트코드 기준). 이름표만 Furnace 가 서버 목표의 바닐라 클래스 이름으로 만든다(MobGoalHelper#keyOf).
package com.destroystokyo.paper.entity.ai;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import org.bukkit.entity.Mob;

public class PaperVanillaGoal<T extends Mob> implements VanillaGoal<T> {
   private final Goal handle;
   private final GoalKey<T> key;
   private final EnumSet<GoalType> types;

   public PaperVanillaGoal(Goal handle) {
      this.handle = handle;
      this.key = MobGoalHelper.keyOf(handle);
      this.types = MobGoalHelper.vanillaToPaper(handle);
   }

   public Goal getHandle() {
      return this.handle;
   }

   public boolean shouldActivate() {
      return this.handle.canUse();
   }

   public boolean shouldStayActive() {
      return this.handle.canContinueToUse();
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

   public GoalKey<T> getKey() {
      return this.key;
   }

   public EnumSet<GoalType> getTypes() {
      return this.types;
   }
}
