package org.bukkit.craftbukkit.entity;

/** AI 가 있는 몹(CraftBukkit 계층 칸). */
public abstract class CraftMob extends CraftLivingEntity implements org.bukkit.entity.Mob {

    /** 하위 종류가 부른다. */
    protected CraftMob(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    private org.domi.furnace.api.entity.Mob mob() { return (org.domi.furnace.api.entity.Mob) furnaceHandle(); }

    /**
     * Paper CraftMob#setTarget: setTarget(target, null, false) — 이벤트 없이 바꾼다. 같은 월드에 없는 대상이면 아무 일도 없다.
     * 몹을 가진 스레드가 아니면 그 스레드의 다음 틱에 바꾼다.
     */
    @Override
    public void setTarget(org.bukkit.entity.LivingEntity target) {
        java.util.UUID id;
        if (target == null) id = null;
        else if (target instanceof CraftEntity c) id = c.furnaceHandle().uniqueId();
        else return;
        var mob = mob();
        try {
            var ai = mob.aiNow();
            if (ai.isPresent()) setOn(ai.get(), id);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            mob.editAi(a -> {
                setOn(a, id);
                return null;
            });
        }
    }

    /** 같은 월드에 없는 대상이면 MobAi 가 false 로 끝낸다(Furnace 몹은 같은 월드의 대상만 잡는다). */
    private static void setOn(org.domi.furnace.api.entity.ai.MobAi ai, java.util.UUID id) { ai.setTarget(id, false); }

    /** 지금 공격 대상. 몹을 가진 스레드에서만 읽힌다(아니면 ThreadOwnershipException — 다른 몹 상태 읽기와 같다). */
    @Override
    public CraftLivingEntity getTarget() {
        var id = mob().aiNow().flatMap(org.domi.furnace.api.entity.ai.MobAi::target);
        if (id.isEmpty()) return null;
        return org.bukkit.Bukkit.getEntity(id.get()) instanceof CraftLivingEntity l ? l : null;
    }
}
