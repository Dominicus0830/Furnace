package org.domi.furnace.compat.nms;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

/**
 * 몹에 붙지 않은 목표 선택기({@code new GoalSelector(profiler)})의 몸통 — 바닐라 1.21.1 선택기의 차례를 옮긴 것. 플러그인이 직접 tick 을 불러
 * 자기 목표를 돌린다. 바닐라처럼 스레드 안전하지 않다.
 */
public final class NmsLooseGoals {

    private final Set<WrappedGoal> goals = new LinkedHashSet<>();
    private final EnumMap<Goal.Flag, WrappedGoal> locked = new EnumMap<>(Goal.Flag.class);
    private final EnumSet<Goal.Flag> disabled = EnumSet.noneOf(Goal.Flag.class);
    private int rate;
    private int newGoalRate = 3;

    public Set<WrappedGoal> goals() { return goals; }

    public void add(int priority, Goal goal) { goals.add(new WrappedGoal(priority, goal)); }

    public void remove(Goal goal) {
        for (WrappedGoal w : goals) if (w.getGoal() == goal && w.isRunning()) w.stop();
        goals.removeIf(w -> w.getGoal() == goal);
    }

    public void removeAll(Predicate<Goal> filter) { goals.removeIf(w -> filter.test(w.getGoal())); }

    private boolean blocked(WrappedGoal w) {
        for (Goal.Flag f : disabled) if (w.getFlags().hasElement(f)) return true;
        return false;
    }

    private boolean replaceable(WrappedGoal w) {
        for (Goal.Flag f : Goal.Flag.values()) {
            if (!w.getFlags().hasElement(f)) continue;
            WrappedGoal holder = locked.get(f);
            if (holder == null ? w.getPriority() == Integer.MAX_VALUE : !holder.canBeReplacedBy(w)) return false;
        }
        return true;
    }

    public void tick() {
        for (WrappedGoal w : goals) if (w.isRunning() && (blocked(w) || !w.canContinueToUse())) w.stop();
        locked.values().removeIf(w -> !w.isRunning());
        for (WrappedGoal w : goals) {
            if (w.isRunning() || blocked(w) || !replaceable(w) || !w.canUse()) continue;
            for (Goal.Flag f : Goal.Flag.values()) {
                if (!w.getFlags().hasElement(f)) continue;
                WrappedGoal holder = locked.put(f, w);
                if (holder != null) holder.stop();
            }
            w.start();
        }
        tickRunning(true);
    }

    public void tickRunning(boolean all) {
        for (WrappedGoal w : goals) if (w.isRunning() && (all || w.requiresUpdateEveryTick())) w.tick();
    }

    public void control(Goal.Flag flag, boolean enabled) {
        if (enabled) disabled.remove(flag);
        else disabled.add(flag);
    }

    public boolean inactiveTick() { return ++rate % newGoalRate == 0; }

    public void newGoalRate(int value) { newGoalRate = value; }

    public boolean hasTasks() {
        for (WrappedGoal w : goals) if (w.isRunning()) return true;
        return false;
    }
}
