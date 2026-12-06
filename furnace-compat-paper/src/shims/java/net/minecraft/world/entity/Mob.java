package net.minecraft.world.entity;

/**
 * 몹 shim(몹 목표 설계 M1). 두 선택기는 서버 몹의 선택기를 보는 shim 이다 — 바닐라처럼 공개 필드라 플러그인이 바로 읽는다
 * (필드 자체를 새 선택기로 바꿔 끼우는 것은 서버에 닿지 않는다: 지원 밖).
 */
class Mob {

    @org.domi.furnace.compat.nms.NmsLinkedField
    public net.minecraft.world.entity.ai.goal.GoalSelector goalSelector;
    @org.domi.furnace.compat.nms.NmsLinkedField
    public net.minecraft.world.entity.ai.goal.GoalSelector targetSelector;

    protected Mob(org.domi.furnace.compat.nms.ShimCtor tag) {
        super(tag);
        goalSelector = org.domi.furnace.compat.nms.NmsGoals.selector(this, false);
        targetSelector = org.domi.furnace.compat.nms.NmsGoals.selector(this, true);
    }

    public boolean isNoAi() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Mob#isNoAi");
        return org.domi.furnace.compat.nms.NmsGoals.on(this, "Mob#isNoAi", g -> g.isNoAi());
    }

    /** 길찾기 보기(서버 길찾기 종류가 바뀌면 다시 만든다). */
    private volatile net.minecraft.world.entity.ai.navigation.PathNavigation furnaceNavigation;

    /**
     * 호환 모듈 전용: 바닐라 {@code Mob.navigation} 필드 값 — 서버 몹 길찾기에 잇는 보기({@link org.domi.furnace.compat.nms.NmsLinkedNavigation}).
     * 같은 종류인 동안 같은 객체. 월드 밖 몹은 UnsupportedNmsCall(길찾기는 월드에서만 돈다).
     */
    public net.minecraft.world.entity.ai.navigation.PathNavigation furnaceNavigationField() {
        var n = furnaceNavigation;
        if (n != null && org.domi.furnace.compat.nms.NmsLinkedNavigation.matches(this, n)) return n;
        synchronized (this) {
            n = furnaceNavigation;
            if (n == null || !org.domi.furnace.compat.nms.NmsLinkedNavigation.matches(this, n)) furnaceNavigation = n = org.domi.furnace.compat.nms.NmsLinkedNavigation.create(this);
            return n;
        }
    }

    /** 바닐라 {@code getNavigation}: 조종하는 탈것이 몹이면 그 몹의 길찾기, 아니면 이 몹의 것. */
    public net.minecraft.world.entity.ai.navigation.PathNavigation getNavigation() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Mob#getNavigation");
        Object v = furnaceNavEdit("Mob#getNavigation", new org.domi.furnace.api.internal.ChunkInternals.NavEdit.Get("controlledMobVehicle"));
        if (v instanceof java.util.UUID id && level() instanceof net.minecraft.server.level.ServerLevel l && l.getEntity(id) instanceof Mob m) return m.getNavigation();
        return furnaceNavigationField();
    }

    /** 바닐라 {@code getTarget}: 서버 몹의 공격 대상({@code Mob#target}, 같은 월드에서 UUID 로 찾는다). */
    public LivingEntity getTarget() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Mob#getTarget");
        return furnaceLivingField("Mob#getTarget", "Mob#target");
    }

    /** 바닐라·Paper {@code setTarget(target)}: 서버 몹의 한 인자 꼴(종류별 재정의 — 크리퍼는 염소를 안 받는다), 대상이 바뀌면 EntityTargetEvent. */
    public void setTarget(LivingEntity target) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Mob#setTarget");
        java.util.UUID id = target == null ? null : target.getUUID();
        org.domi.furnace.compat.nms.NmsGoals.on(this, "Mob#setTarget", g -> g.setTarget(id, true, null, true));
    }

    /**
     * Paper {@code setTarget(target, reason, fireEvent)}: fireEvent 가 거짓이면 EntityTargetEvent 를 묻지 않는다. 돌려줌: 바꿨는가(같은 대상·취소면 false).
     * 까닭은 서버 이벤트에 같은 이름으로 실린다(null 은 UNKNOWN).
     */
    public boolean setTarget(LivingEntity target, org.bukkit.event.entity.EntityTargetEvent.TargetReason reason, boolean fireEvent) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Mob#setTarget");
        java.util.UUID id = target == null ? null : target.getUUID();
        return org.domi.furnace.compat.nms.NmsGoals.on(this, "Mob#setTarget", g -> g.setTarget(id, false,
                reason == null ? null : org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason.valueOf(reason.name()), fireEvent));
    }

    public void setNoAi(boolean noAi) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Mob#setNoAi");
        org.domi.furnace.compat.nms.NmsGoals.on(this, "Mob#setNoAi", g -> {
            g.setNoAi(noAi);
            return null;
        });
    }
}
