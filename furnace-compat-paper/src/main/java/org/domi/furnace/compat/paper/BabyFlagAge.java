package org.domi.furnace.compat.paper;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.MobState;

/**
 * 나이 없이 아기 깃발만 있는 몹(좀비·조글린·피글린)의 Bukkit Ageable 몸통 — Paper CraftZombie·CraftZoglin·CraftPiglinAbstract 그대로:
 * 나이는 아기면 -1, 아니면 0. 나이 고정·번식은 아무 일도 없다.
 */
public final class BabyFlagAge {

    private BabyFlagAge() {}

    public static int age(Entity h) { return baby(h) ? -1 : 0; }

    public static void setAge(Entity h, int age) { setBaby(h, age < 0); }

    public static boolean baby(Entity h) { return EntityStates.read(h, MobState.class, MobState::baby, false, "Ageable#isAdult"); }

    public static void setBaby(Entity h, boolean baby) { EntityStates.write(h, MobState.class, s -> s.setBaby(baby), "Ageable#setBaby"); }
}
