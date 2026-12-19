package net.minecraft.world.entity.boss.enderdragon.phases;

/**
 * 바닐라 EnderDragonPhase 의 손 몸통(Paper 1.21.1 바이트코드 그대로): 단계 표 {@code phases} 는 빈 배열에서 시작해 create() 가 하나씩 늘리고,
 * 상수 11개는 바닐라 선언 순서(id 0~10)로 만든다. 단계 객체(DragonPhaseInstance)는 {@link #createInstance} 가 단계 클래스의 (EnderDragon) 생성자로 만든다.
 */
class EnderDragonPhase {

    private static EnderDragonPhase[] phases = new EnderDragonPhase[0];

    public static final EnderDragonPhase HOLDING_PATTERN = create(DragonHoldingPatternPhase.class, "HoldingPattern");
    public static final EnderDragonPhase STRAFE_PLAYER = create(DragonStrafePlayerPhase.class, "StrafePlayer");
    public static final EnderDragonPhase LANDING_APPROACH = create(DragonLandingApproachPhase.class, "LandingApproach");
    public static final EnderDragonPhase LANDING = create(DragonLandingPhase.class, "Landing");
    public static final EnderDragonPhase TAKEOFF = create(DragonTakeoffPhase.class, "Takeoff");
    public static final EnderDragonPhase SITTING_FLAMING = create(DragonSittingFlamingPhase.class, "SittingFlaming");
    public static final EnderDragonPhase SITTING_SCANNING = create(DragonSittingScanningPhase.class, "SittingScanning");
    public static final EnderDragonPhase SITTING_ATTACKING = create(DragonSittingAttackingPhase.class, "SittingAttacking");
    public static final EnderDragonPhase CHARGING_PLAYER = create(DragonChargePlayerPhase.class, "ChargingPlayer");
    public static final EnderDragonPhase DYING = create(DragonDeathPhase.class, "Dying");
    public static final EnderDragonPhase HOVERING = create(DragonHoverPhase.class, "Hover");

    private final Class instanceClass;
    private final int id;
    private final String name;

    private EnderDragonPhase(int id, Class instanceClass, String name) {
        this.id = id;
        this.instanceClass = instanceClass;
        this.name = name;
    }

    public DragonPhaseInstance createInstance(net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
        try {
            return (DragonPhaseInstance) getConstructor().newInstance(dragon);
        } catch (Exception e) {
            throw new Error(e);
        }
    }

    protected java.lang.reflect.Constructor getConstructor() throws NoSuchMethodException {
        return instanceClass.getConstructor(net.minecraft.world.entity.boss.enderdragon.EnderDragon.class);
    }

    public int getId() { return id; }

    @Override
    public String toString() { return name + " (#" + id + ")"; }

    public static EnderDragonPhase getById(int id) {
        return id >= 0 && id < phases.length ? phases[id] : HOLDING_PATTERN;
    }

    public static int getCount() { return phases.length; }

    private static EnderDragonPhase create(Class cls, String name) {
        EnderDragonPhase phase = new EnderDragonPhase(phases.length, cls, name);
        phases = java.util.Arrays.copyOf(phases, phases.length + 1);
        phases[phase.getId()] = phase;
        return phase;
    }
}
