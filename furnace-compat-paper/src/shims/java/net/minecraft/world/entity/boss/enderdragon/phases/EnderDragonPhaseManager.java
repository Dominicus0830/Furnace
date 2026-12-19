package net.minecraft.world.entity.boss.enderdragon.phases;

/**
 * 바닐라 {@code EnderDragon.phaseManager} 의 손 몸통(2026-12-19): 단계는 서버 드래곤이 들고 있고 이 객체는 그 단계에 묶인 보기다.
 * {@link #setPhase} 는 서버 단계를 바꾸고({@code OnDragonPhase set}), {@link #getCurrentPhase}·{@link #getPhase} 는 단계마다 하나인
 * 바닐라 하위 클래스의 묶인 객체({@link org.domi.furnace.compat.nms.NmsLinkedPhaseOps#create}) 를 돌려준다. 월드 밖 드래곤은 서버 단계가 없어 호출이 UnsupportedNmsCall 이다.
 * (Paper 의 EnderDragonChangePhaseEvent 는 서버가 아직 안 쏜다 — Bukkit setPhase 와 같은 빈칸.)
 */
class EnderDragonPhaseManager {

    private final net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon;
    private final DragonPhaseInstance[] phases;

    /** Paper 생성자: 새 관리자는 HOVERING 으로 시작한다. */
    public EnderDragonPhaseManager(net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
        this.dragon = dragon;
        this.phases = new DragonPhaseInstance[EnderDragonPhase.getCount()];
        setPhase(EnderDragonPhase.HOVERING);
    }

    private EnderDragonPhaseManager(net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon, boolean linked) {
        this.dragon = dragon;
        this.phases = new DragonPhaseInstance[EnderDragonPhase.getCount()];
    }

    /** 호환 모듈 전용({@code EnderDragon.getPhaseManager}): 서버 드래곤의 지금 단계를 건드리지 않고 묶인 보기를 만든다. */
    public static EnderDragonPhaseManager furnaceLinked(net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
        return new EnderDragonPhaseManager(dragon, true);
    }

    public void setPhase(EnderDragonPhase phase) {
        dragon.furnaceDragonPhaseEdit("EnderDragonPhaseManager#setPhase", "set", phase.getId());
    }

    public DragonPhaseInstance getCurrentPhase() {
        return getPhase(EnderDragonPhase.getById((Integer) dragon.furnaceDragonPhaseEdit("EnderDragonPhaseManager#getCurrentPhase", "id", 0)));
    }

    public synchronized DragonPhaseInstance getPhase(EnderDragonPhase phase) {
        int id = phase.getId();
        if (phases[id] == null) phases[id] = org.domi.furnace.compat.nms.NmsLinkedPhaseOps.create(dragon, id);
        return phases[id];
    }
}
