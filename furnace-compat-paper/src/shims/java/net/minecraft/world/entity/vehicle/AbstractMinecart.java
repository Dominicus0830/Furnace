package net.minecraft.world.entity.vehicle;

/** 수레의 움직임 부품(1.21.2 부터 {@code behavior} 칸): 수레마다 같은 객체 하나. 값은 모두 수레에서 읽고 쓰므로 서버 수레와 어긋나지 않는다. */
class AbstractMinecart {

    private volatile MinecartBehavior furnaceBehavior;

    /** 호환 모듈 전용: 서버 수레와 같은 움직임(minecart_improvements 를 켰으면 새 움직임 — 바닐라 생성자의 고르기). */
    public MinecartBehavior furnaceBehavior() {
        var b = furnaceBehavior;
        if (b == null) {
            synchronized (this) {
                b = furnaceBehavior;
                if (b == null) {
                    boolean improved = net.minecraft.world.level.Level.furnaceEnabledFeatures().contains(net.minecraft.world.flag.FeatureFlags.MINECART_IMPROVEMENTS);
                    furnaceBehavior = b = improved ? new NewMinecartBehavior(this) : new OldMinecartBehavior(this);
                }
            }
        }
        return b;
    }
}
