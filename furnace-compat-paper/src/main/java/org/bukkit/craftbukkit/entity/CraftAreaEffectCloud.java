package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.AreaEffectCloudState;
import org.domi.furnace.compat.paper.EntityStates;

/** AREA_EFFECT_CLOUD 의 감싸개(Paper CraftAreaEffectCloud 이름·상위). 핸들 값을 그대로 읽고 쓴다. */
public class CraftAreaEffectCloud extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.AreaEffectCloud {

    private static final Class<AreaEffectCloudState> S = AreaEffectCloudState.class;

    public CraftAreaEffectCloud(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    @Override public float getRadius() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::radius, 0F, "AreaEffectCloud#getRadius"); }

    @Override public void setRadius(float value) { EntityStates.write(furnaceHandle(), S, s -> s.setRadius(value), "AreaEffectCloud#setRadius"); }

    @Override public float getRadiusOnUse() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::radiusOnUse, 0F, "AreaEffectCloud#getRadiusOnUse"); }

    @Override public void setRadiusOnUse(float value) { EntityStates.write(furnaceHandle(), S, s -> s.setRadiusOnUse(value), "AreaEffectCloud#setRadiusOnUse"); }

    @Override public float getRadiusPerTick() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::radiusPerTick, 0F, "AreaEffectCloud#getRadiusPerTick"); }

    @Override public void setRadiusPerTick(float value) { EntityStates.write(furnaceHandle(), S, s -> s.setRadiusPerTick(value), "AreaEffectCloud#setRadiusPerTick"); }

    @Override public int getDuration() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::duration, 0, "AreaEffectCloud#getDuration"); }

    @Override public void setDuration(int value) { EntityStates.write(furnaceHandle(), S, s -> s.setDuration(value), "AreaEffectCloud#setDuration"); }

    @Override public int getDurationOnUse() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::durationOnUse, 0, "AreaEffectCloud#getDurationOnUse"); }

    @Override public void setDurationOnUse(int value) { EntityStates.write(furnaceHandle(), S, s -> s.setDurationOnUse(value), "AreaEffectCloud#setDurationOnUse"); }

    @Override public int getWaitTime() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::waitTime, 0, "AreaEffectCloud#getWaitTime"); }

    @Override public void setWaitTime(int value) { EntityStates.write(furnaceHandle(), S, s -> s.setWaitTime(value), "AreaEffectCloud#setWaitTime"); }

    @Override public int getReapplicationDelay() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::reapplicationDelay, 0, "AreaEffectCloud#getReapplicationDelay"); }

    @Override public void setReapplicationDelay(int value) { EntityStates.write(furnaceHandle(), S, s -> s.setReapplicationDelay(value), "AreaEffectCloud#setReapplicationDelay"); }
}
