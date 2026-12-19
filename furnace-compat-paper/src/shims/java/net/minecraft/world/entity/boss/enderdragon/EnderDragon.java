package net.minecraft.world.entity.boss.enderdragon;

/**
 * 엔더 드래곤 shim 조각(2026-12-19). {@code getPhaseManager} 는 서버 드래곤의 단계 관리자에 묶인 보기를 한 번 만들어 돌려준다(바닐라처럼 같은 객체).
 * 월드 밖 드래곤은 서버 단계가 없어 보기의 호출이 UnsupportedNmsCall 이다.
 */
class EnderDragon {

    /** 바닐라 {@code openSet}(private final): 길찾기 열린 집합. 생성자 안에서 새 힙을 만든다(Paper 몸통과 같다). */
    private final net.minecraft.world.level.pathfinder.BinaryHeap openSet = new net.minecraft.world.level.pathfinder.BinaryHeap();

    private volatile net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager furnacePhaseManager;

    public net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager getPhaseManager() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "EnderDragon#getPhaseManager");
        var m = furnacePhaseManager;
        if (m == null) {
            synchronized (this) {
                m = furnacePhaseManager;
                if (m == null) furnacePhaseManager = m = net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager.furnaceLinked(this);
            }
        }
        return m;
    }
}
