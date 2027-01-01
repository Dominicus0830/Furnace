package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.domi.furnace.api.entity.ProjectileState;
import org.domi.furnace.compat.paper.EntityStates;

/** FISHING_BOBBER 의 감싸개(Paper CraftFishHook — 서버 낚시찌의 기다림·끌림 범위, 영향 요소, 상태를 ProjectileState 로 읽고 쓴다). */
public class CraftFishHook extends org.bukkit.craftbukkit.entity.CraftProjectile implements FishHook {

    private static final Class<ProjectileState> P = ProjectileState.class;

    public CraftFishHook(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftFishHook(server, entity)}. */
    public CraftFishHook(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.FishingHook entity) { super(server, entity); }

    @Override
    public String toString() { return "CraftFishingHook"; }

    private int ri(java.util.function.Function<ProjectileState, Integer> f, String label) { return EntityStates.read(furnaceHandle(), P, f, 0, label); }

    @Override
    public int getMinWaitTime() { return ri(ProjectileState::hookMinWaitTime, "FishHook#getMinWaitTime"); }

    @Override
    public void setMinWaitTime(int minWaitTime) {
        Preconditions.checkArgument(minWaitTime >= 0 && minWaitTime <= getMaxWaitTime(), "The minimum wait time should be between %s and %s (the maximum wait time)", 0, getMaxWaitTime());
        EntityStates.write(furnaceHandle(), P, s -> s.setHookMinWaitTime(minWaitTime), "FishHook#setMinWaitTime");
    }

    @Override
    public int getMaxWaitTime() { return ri(ProjectileState::hookMaxWaitTime, "FishHook#getMaxWaitTime"); }

    @Override
    public void setMaxWaitTime(int maxWaitTime) {
        Preconditions.checkArgument(maxWaitTime >= 0 && maxWaitTime >= getMinWaitTime(), "The maximum wait time should be between %s and %s (the minimum wait time)", 0, getMinWaitTime());
        EntityStates.write(furnaceHandle(), P, s -> s.setHookMaxWaitTime(maxWaitTime), "FishHook#setMaxWaitTime");
    }

    @Override
    public void setWaitTime(int min, int max) {
        Preconditions.checkArgument(min >= 0 && max >= 0 && min <= max, "The minimum/maximum wait time should be higher than or equal to 0 and the minimum wait time");
        EntityStates.write(furnaceHandle(), P, s -> { s.setHookMinWaitTime(min); s.setHookMaxWaitTime(max); }, "FishHook#setWaitTime");
    }

    @Override
    public int getMinLureTime() { return ri(ProjectileState::hookMinLureTime, "FishHook#getMinLureTime"); }

    @Override
    public void setMinLureTime(int minLureTime) {
        Preconditions.checkArgument(minLureTime >= 0 && minLureTime <= getMaxLureTime(), "The minimum lure time (%s) should be between 0 and %s (the maximum wait time)", minLureTime, getMaxLureTime());
        EntityStates.write(furnaceHandle(), P, s -> s.setHookMinLureTime(minLureTime), "FishHook#setMinLureTime");
    }

    @Override
    public int getMaxLureTime() { return ri(ProjectileState::hookMaxLureTime, "FishHook#getMaxLureTime"); }

    @Override
    public void setMaxLureTime(int maxLureTime) {
        Preconditions.checkArgument(maxLureTime >= 0 && maxLureTime >= getMinLureTime(), "The maximum lure time (%s) should be higher than or equal to 0 and %s (the minimum wait time)", maxLureTime, getMinLureTime());
        EntityStates.write(furnaceHandle(), P, s -> s.setHookMaxLureTime(maxLureTime), "FishHook#setMaxLureTime");
    }

    @Override
    public void setLureTime(int min, int max) {
        Preconditions.checkArgument(min >= 0 && max >= 0 && min <= max, "The minimum/maximum lure time should be higher than or equal to 0 and the minimum wait time.");
        EntityStates.write(furnaceHandle(), P, s -> { s.setHookMinLureTime(min); s.setHookMaxLureTime(max); }, "FishHook#setLureTime");
    }

    @Override
    public float getMinLureAngle() { return EntityStates.read(furnaceHandle(), P, ProjectileState::hookMinLureAngle, 0.0F, "FishHook#getMinLureAngle"); }

    @Override
    public void setMinLureAngle(float minLureAngle) {
        Preconditions.checkArgument(minLureAngle <= getMaxLureAngle(), "The minimum lure angle (%s) should be less than %s (the maximum lure angle)", minLureAngle, getMaxLureAngle());
        EntityStates.write(furnaceHandle(), P, s -> s.setHookMinLureAngle(minLureAngle), "FishHook#setMinLureAngle");
    }

    @Override
    public float getMaxLureAngle() { return EntityStates.read(furnaceHandle(), P, ProjectileState::hookMaxLureAngle, 360.0F, "FishHook#getMaxLureAngle"); }

    @Override
    public void setMaxLureAngle(float maxLureAngle) {
        Preconditions.checkArgument(maxLureAngle >= getMinLureAngle(), "The minimum lure angle (%s) should be less than %s (the maximum lure angle)", maxLureAngle, getMinLureAngle());
        EntityStates.write(furnaceHandle(), P, s -> s.setHookMaxLureAngle(maxLureAngle), "FishHook#setMaxLureAngle");
    }

    @Override
    public void setLureAngle(float min, float max) {
        Preconditions.checkArgument(min <= max, "The minimum lure (%s) angle should be less than the maximum lure angle (%s)", min, max);
        EntityStates.write(furnaceHandle(), P, s -> { s.setHookMinLureAngle(min); s.setHookMaxLureAngle(max); }, "FishHook#setLureAngle");
    }

    @Override
    public boolean isSkyInfluenced() { return EntityStates.read(furnaceHandle(), P, ProjectileState::hookSkyInfluenced, true, "FishHook#isSkyInfluenced"); }

    @Override
    public void setSkyInfluenced(boolean skyInfluenced) { EntityStates.write(furnaceHandle(), P, s -> s.setHookSkyInfluenced(skyInfluenced), "FishHook#setSkyInfluenced"); }

    @Override
    public boolean isRainInfluenced() { return EntityStates.read(furnaceHandle(), P, ProjectileState::hookRainInfluenced, true, "FishHook#isRainInfluenced"); }

    @Override
    public void setRainInfluenced(boolean rainInfluenced) { EntityStates.write(furnaceHandle(), P, s -> s.setHookRainInfluenced(rainInfluenced), "FishHook#setRainInfluenced"); }

    @Override
    public boolean getApplyLure() { return EntityStates.read(furnaceHandle(), P, ProjectileState::hookApplyLure, true, "FishHook#getApplyLure"); }

    @Override
    public void setApplyLure(boolean applyLure) { EntityStates.write(furnaceHandle(), P, s -> s.setHookApplyLure(applyLure), "FishHook#setApplyLure"); }

    @Override
    public double getBiteChance() { return EntityStates.read(furnaceHandle(), P, ProjectileState::hookBiteChance, 0.002, "FishHook#getBiteChance"); }

    @Override
    public void setBiteChance(double chance) {
        Preconditions.checkArgument(chance >= 0 && chance <= 1, "The bite chance must be between 0 and 1");
        EntityStates.write(furnaceHandle(), P, s -> s.setHookBiteChance(chance), "FishHook#setBiteChance");
    }

    @Override
    public boolean isInOpenWater() { return EntityStates.read(furnaceHandle(), P, ProjectileState::hookInOpenWater, false, "FishHook#isInOpenWater"); }

    @Override
    public Entity getHookedEntity() {
        java.util.UUID id = EntityStates.read(furnaceHandle(), P, ProjectileState::hookHookedEntity, null, "FishHook#getHookedEntity");
        return id == null ? null : Bukkit.getEntity(id);
    }

    @Override
    public void setHookedEntity(Entity entity) {
        java.util.UUID id = entity == null ? null : entity.getUniqueId();
        EntityStates.write(furnaceHandle(), P, s -> s.setHookHookedEntity(id), "FishHook#setHookedEntity");
    }

    @Override
    public boolean pullHookedEntity() { return EntityStates.change(furnaceHandle(), P, ProjectileState::hookPullHookedEntity, false, "FishHook#pullHookedEntity"); }

    @Override
    public HookState getState() { return HookState.values()[ri(ProjectileState::hookState, "FishHook#getState")]; }

    @Override
    public int getWaitTime() { return ri(ProjectileState::hookWaitTime, "FishHook#getWaitTime"); }

    @Override
    public void setWaitTime(int ticks) { EntityStates.write(furnaceHandle(), P, s -> s.setHookWaitTime(ticks), "FishHook#setWaitTime"); }

    @Override
    public int getTimeUntilBite() { return ri(ProjectileState::hookTimeUntilBite, "FishHook#getTimeUntilBite"); }

    @Override
    public void setTimeUntilBite(int ticks) {
        Preconditions.checkArgument(ticks >= 1, "Cannot set time until bite to less than 1 (%s<1)", ticks);
        EntityStates.write(furnaceHandle(), P, s -> s.setHookTimeUntilBite(ticks), "FishHook#setTimeUntilBite");
    }

    @Override
    public void resetFishingState() { EntityStates.write(furnaceHandle(), P, ProjectileState::hookResetFishingState, "FishHook#resetFishingState"); }
}
