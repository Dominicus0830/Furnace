package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 서버 목표 → 바닐라 클래스 이름 그대로(Paper 목표 이름표용). */
class GoalClassesExactNameTest {

    @Test
    void renamedClassesExist() throws Exception {
        for (String n : GoalClasses.renamedClasses()) {
            Class<?> c = Class.forName(n);
            assertTrue(org.domi.furnace.server.entity.ai.Goal.class.isAssignableFrom(c), n);
        }
        Class<?> melee = Class.forName("org.domi.furnace.server.entity.AbstractSkeleton$1");
        assertTrue(melee.isAnonymousClass());
        assertEquals(org.domi.furnace.server.entity.ai.goal.MeleeAttackGoal.class, melee.getSuperclass(), "AbstractSkeleton$1 은 바닐라처럼 근접 공격");
    }

    @Test
    void names() throws Exception {
        assertEquals("MeleeAttackGoal", GoalClasses.exactName(org.domi.furnace.server.entity.ai.goal.MeleeAttackGoal.class));
        assertEquals("NearestAttackableTargetGoal", GoalClasses.exactName(org.domi.furnace.server.entity.ai.goal.NearestAttackableTargetGoal.class));
        assertEquals("LookAtPlayerGoal", GoalClasses.exactName(org.domi.furnace.server.entity.ai.goal.LookAtMobGoal.class));
        assertEquals("Cat$CatRelaxOnOwnerGoal", GoalClasses.exactName(Class.forName("org.domi.furnace.server.entity.Cat$CatRelaxOnOwnerGoal")));
        assertEquals("AbstractSkeleton$1", GoalClasses.exactName(Class.forName("org.domi.furnace.server.entity.AbstractSkeleton$1")));
        assertEquals("PolarBear$PolarBearPanicGoal", GoalClasses.exactName(Class.forName("org.domi.furnace.server.entity.PolarBear$PolarBearPanicGoal")));
        assertEquals("EnderMan$EndermanTakeBlockGoal", GoalClasses.exactName(Class.forName("org.domi.furnace.server.entity.Enderman$EndermanTakeBlockGoal")));
        assertEquals("Fox$FoxEatBerriesGoal", GoalClasses.exactName(Class.forName("org.domi.furnace.server.entity.Fox$EatBerriesGoal")));
    }
}
