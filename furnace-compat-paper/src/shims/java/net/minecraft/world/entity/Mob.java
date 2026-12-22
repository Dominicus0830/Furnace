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

    /** 제어 보기(이동·시선·점프·몸통 — 서버 제어 종류가 바뀌면 다시 만든다, 2026-12-16). */
    private final Object[] furnaceControls = new Object[4];

    /**
     * 호환 모듈 전용: 바닐라 {@code Mob.moveControl}(0)·{@code lookControl}(1)·{@code jumpControl}(2)·{@code bodyRotationControl}(3) 필드 값 — 서버 몹의 그 제어에
     * 묶인 보기({@link org.domi.furnace.compat.nms.NmsLinkedControls}). 같은 종류인 동안 같은 객체. 월드 밖 몹은 UnsupportedNmsCall.
     */
    public Object furnaceControlField(int which) {
        Object c = furnaceControls[which];
        if (c != null && org.domi.furnace.compat.nms.NmsLinkedControls.matches(this, which, c)) return c;
        synchronized (furnaceControls) {
            c = furnaceControls[which];
            if (c == null || !org.domi.furnace.compat.nms.NmsLinkedControls.matches(this, which, c)) furnaceControls[which] = c = org.domi.furnace.compat.nms.NmsLinkedControls.create(this, which);
            return c;
        }
    }

    /** 바닐라 {@code getMoveControl}: 조종하는 탈것이 몹이면 그 몹의 이동 제어, 아니면 이 몹의 것. */
    public net.minecraft.world.entity.ai.control.MoveControl getMoveControl() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Mob#getMoveControl");
        Object v = furnaceNavEdit("Mob#getMoveControl", new org.domi.furnace.api.internal.ChunkInternals.NavEdit.Get("controlledMobVehicle"));
        if (v instanceof java.util.UUID id && level() instanceof net.minecraft.server.level.ServerLevel l && l.getEntity(id) instanceof Mob m) return m.getMoveControl();
        return (net.minecraft.world.entity.ai.control.MoveControl) furnaceControlField(0);
    }

    /** 바닐라 {@code getLookControl}: 이 몹의 시선 제어. */
    public net.minecraft.world.entity.ai.control.LookControl getLookControl() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Mob#getLookControl");
        return (net.minecraft.world.entity.ai.control.LookControl) furnaceControlField(1);
    }

    /** 바닐라 {@code getJumpControl}: 이 몹의 점프 제어. */
    public net.minecraft.world.entity.ai.control.JumpControl getJumpControl() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Mob#getJumpControl");
        return (net.minecraft.world.entity.ai.control.JumpControl) furnaceControlField(2);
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
        // 넣기 전 몹이면 샌드박스에 하고 넣을 때 같은 차례로 재생한다(Paper 와 같이 생성자에서 불러도 된다)
        org.domi.furnace.compat.nms.NmsGoals.onMob(this, "Mob#setNoAi", g -> {
            g.setNoAi(noAi);
            return null;
        }, box -> box.locked("Mob#setNoAi", g -> {
            g.setNoAi(noAi);
            box.record(new org.domi.furnace.api.internal.ChunkInternals.EntityOp.GoalSetNoAi(noAi));
            return null;
        }));
    }

    /**
     * 바닐라·Paper {@code getPathfindingMalus(type)}: 조종하는 탈것이 비용을 물려주는 몹(스트라이더)이면 그 몹의 표, 아니면 이 몹의 표, 표에 없으면 종류 기본값.
     * 서버 몹의 표를 읽는다(월드 밖 몹은 UnsupportedNmsCall).
     */
    public float getPathfindingMalus(net.minecraft.world.level.pathfinder.PathType type) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Mob#getPathfindingMalus");
        return (Float) furnaceMalusEdit("Mob#getPathfindingMalus", type.name(), false, 0F);
    }

    /** 바닐라·Paper {@code setPathfindingMalus(type, malus)}: 이 몹의 표에 넣는다(탈것이 아니라 자기 표). */
    public void setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType type, float malus) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Mob#setPathfindingMalus");
        furnaceMalusEdit("Mob#setPathfindingMalus", type.name(), true, malus);
    }

    /** 감각 보기(한 번 만든다 — 바닐라처럼 같은 객체). */
    private volatile net.minecraft.world.entity.ai.sensing.Sensing furnaceSensing;

    /** 바닐라 {@code getSensing}: 서버 몹의 시야 확인에 묶인 {@code Sensing}(Paper 몸통 생성자, hasLineOfSight 만 서버가 답한다). */
    public net.minecraft.world.entity.ai.sensing.Sensing getSensing() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Mob#getSensing");
        var s = furnaceSensing;
        if (s == null) {
            synchronized (this) {
                s = furnaceSensing;
                if (s == null) furnaceSensing = s = new org.domi.furnace.compat.nms.NmsLinkedSensing(this);
            }
        }
        return s;
    }

    /** 막대 가속 보기(돼지·스트라이더 — 한 번 만든다, 바닐라 {@code steering} 필드처럼 같은 객체). */
    private volatile net.minecraft.world.entity.ItemBasedSteering furnaceSteering;

    /** 호환 모듈 전용(필드 리다이렉트 {@code Pig.steering}·{@code Strider.steering}): 서버 돼지·스트라이더의 막대 가속 상태에 묶인 보기. */
    public net.minecraft.world.entity.ItemBasedSteering furnaceSteeringField() {
        var s = furnaceSteering;
        if (s == null) {
            synchronized (this) {
                s = furnaceSteering;
                if (s == null) furnaceSteering = s = new org.domi.furnace.compat.nms.NmsLinkedSteering(this);
            }
        }
        return s;
    }

    /** 분노 관리 보기(워든만 — 한 번 만든다, 바닐라처럼 같은 객체). */
    private volatile net.minecraft.world.entity.monster.warden.AngerManagement furnaceAnger;

    /** 호환 모듈 전용(필드 리다이렉트 {@code Warden.angerManagement}): 서버 워든 분노 관리에 묶인 보기. */
    public net.minecraft.world.entity.monster.warden.AngerManagement furnaceAngerField() {
        var a = furnaceAnger;
        if (a == null) {
            synchronized (this) {
                a = furnaceAnger;
                if (a == null) furnaceAnger = a = new org.domi.furnace.compat.nms.NmsLinkedAnger(this);
            }
        }
        return a;
    }

    /** 칸 보기(주민·말 — 한 번 만든다, 바닐라처럼 같은 객체). */
    private volatile net.minecraft.world.SimpleContainer furnaceInventory;

    /** 호환 모듈 전용(필드 리다이렉트 {@code inventory}): 서버 몹의 칸에 묶인 보기. 월드 밖이면 detachedSize 칸짜리 제 칸. */
    public net.minecraft.world.SimpleContainer furnaceInventoryField(java.util.function.IntSupplier detachedSize) {
        var c = furnaceInventory;
        if (c == null) {
            synchronized (this) {
                c = furnaceInventory;
                if (c == null) {
                    int size = furnaceHandleOrNull() != null ? furnaceContainerCall("Mob#inventory", inv -> inv.size()) : detachedSize.getAsInt();
                    furnaceInventory = c = new org.domi.furnace.compat.nms.NmsEntityContainer(this, size);
                }
            }
        }
        return c;
    }

    /** 거래 목록 보기(상인 — 한 번 만든다, 바닐라처럼 같은 객체). */
    private volatile org.domi.furnace.compat.nms.NmsLinkedOffers furnaceOffers;

    /** 호환 모듈 전용(필드 리다이렉트 {@code AbstractVillager.offers}): 서버 상인의 거래 목록에 묶인 보기. */
    public org.domi.furnace.compat.nms.NmsLinkedOffers furnaceOffersField() {
        var o = furnaceOffers;
        if (o == null) {
            synchronized (this) {
                o = furnaceOffers;
                if (o == null) furnaceOffers = o = new org.domi.furnace.compat.nms.NmsLinkedOffers(this);
            }
        }
        return o;
    }

    /** 장비 목록 보기(손 2칸·방어구 4칸 — 한 번 만든다, 바닐라처럼 같은 객체). */
    private volatile org.domi.furnace.compat.nms.NmsLinkedEquipment furnaceHandItemsView;
    private volatile org.domi.furnace.compat.nms.NmsLinkedEquipment furnaceArmorItemsView;

    private volatile net.minecraft.world.item.ItemStack furnaceBodyArmorOut = net.minecraft.world.item.ItemStack.EMPTY;

    /** 호환 모듈 전용(필드 리다이렉트 {@code bodyArmorItem}): 월드에 있으면 서버 몹의 body 칸, 밖이면 제 칸. */
    public net.minecraft.world.item.ItemStack furnaceBodyArmorRead() {
        if (furnaceHandleOrNull() == null) return furnaceBodyArmorOut;
        var slot = "body";
        return net.minecraft.world.item.ItemStack.liveContainerSlot((expect, next) -> furnaceEquipmentCall("Mob#bodyArmor", st -> {
            if (!st.equipment(slot).equals(expect)) return false;
            st.setEquipment(slot, next, true);
            return true;
        }), furnaceEquipmentCall("Mob#getBodyArmorItem", st -> st.equipment(slot)));
    }

    /** 호환 모듈 전용: {@code bodyArmorItem} 쓰기 — 소리·이벤트 없이 칸만 바꾼다(필드 쓰기와 같다). */
    public void furnaceBodyArmorWrite(net.minecraft.world.item.ItemStack value) {
        var v = java.util.Objects.requireNonNull(value, "value");
        if (furnaceHandleOrNull() == null) { furnaceBodyArmorOut = v; return; }
        var next = v.furnaceValue();
        furnaceEquipmentCall("Mob#setBodyArmor", st -> { st.setEquipment("body", next, true); return null; });
    }

    /** 호환 모듈 전용(필드 리다이렉트 {@code handItems}·{@code armorItems}): 서버 몹의 장비 칸에 묶인 목록. 월드 밖이면 제 칸. */
    public org.domi.furnace.compat.nms.NmsLinkedEquipment furnaceEquipmentField(boolean hands) {
        var v = hands ? furnaceHandItemsView : furnaceArmorItemsView;
        if (v == null) {
            synchronized (this) {
                v = hands ? furnaceHandItemsView : furnaceArmorItemsView;
                if (v == null) {
                    v = new org.domi.furnace.compat.nms.NmsLinkedEquipment(this, hands);
                    if (hands) furnaceHandItemsView = v; else furnaceArmorItemsView = v;
                }
            }
        }
        return v;
    }

    /** 바닐라 {@code Mob#dropLeash(broadcast, dropItem)}: 매인 끈을 푼다(서버 몹의 같은 메서드 — 이동 제한도 지운다). */
    public void dropLeash(boolean broadcastPacket, boolean dropLeash) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Mob#dropLeash");
        furnaceMobCall("Mob#dropLeash", "dropLeash", 0, broadcastPacket, dropLeash);
    }

    /** 바닐라 {@code customServerAiStep()}: 서버 몹의 같은 가상 메서드 한 번(종류별 AI). 월드 밖은 UnsupportedNmsCall. */
    protected void customServerAiStep() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Mob#customServerAiStep");
        furnaceVirtualCall("customServerAiStep");
    }
}
