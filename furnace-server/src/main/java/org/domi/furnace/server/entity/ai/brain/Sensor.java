// 바닐라 Sensor: scanRate 틱마다 주변을 훑어 브레인 기억을 채운다. 시작 시점은 몹마다 무작위로 어긋난다(월드 난수와 무관).
package org.domi.furnace.server.entity.ai.brain;

import java.util.Set;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.entity.EntityType;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Targetable;
import org.domi.furnace.server.entity.ai.targeting.TargetingConditions;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.sensing.Sensor")
public abstract class Sensor<E extends Mob> {
    /** 바닐라 Sensor.RANDOM = RandomSource.createThreadSafe() — 몹은 여러 region 스레드에서 만들어진다. */
    private static final org.domi.furnace.server.block.RandomSource RANDOM = org.domi.furnace.server.block.RandomSource.createThreadSafeFor(
            org.domi.furnace.server.block.RandomSeeds.key("Sensor.RANDOM"), org.domi.furnace.server.block.RandomSeeds.Purpose.SENSOR_SCAN);
    private static final int DEFAULT_SCAN_RATE = 20;
    protected static final int TARGETING_RANGE = 16;
    private static final TargetingConditions TARGET_CONDITIONS = TargetingConditions.forNonCombat().range(16.0);
    private static final TargetingConditions TARGET_CONDITIONS_IGNORE_INVISIBILITY_TESTING = TargetingConditions.forNonCombat().range(16.0).ignoreInvisibilityTesting();
    private static final TargetingConditions ATTACK_TARGET_CONDITIONS = TargetingConditions.forCombat().range(16.0);
    private static final TargetingConditions ATTACK_TARGET_CONDITIONS_IGNORE_INVISIBILITY_TESTING = TargetingConditions.forCombat().range(16.0).ignoreInvisibilityTesting();
    private static final TargetingConditions ATTACK_TARGET_CONDITIONS_IGNORE_LINE_OF_SIGHT = TargetingConditions.forCombat().range(16.0).ignoreLineOfSight();
    private static final TargetingConditions ATTACK_TARGET_CONDITIONS_IGNORE_INVISIBILITY_AND_LINE_OF_SIGHT =
            TargetingConditions.forCombat().range(16.0).ignoreLineOfSight().ignoreInvisibilityTesting();

    private final int scanRate;
    private long timeToTick;

    public Sensor(int scanRate) {
        this.scanRate = scanRate;
        this.timeToTick = RANDOM.nextInt(scanRate);
    }

    public Sensor() { this(DEFAULT_SCAN_RATE); }

    public final void tick(ChunkLevel level, E entity) {
        if (--timeToTick <= 0L) {
            timeToTick = interval(entity);
            doTick(level, entity);
        }
    }

    /** 다음에 훑을 때까지의 틱: 센서의 간격 × furnace.yml 의 배율. */
    private int interval(E entity) {
        var game = entity.level().game();
        double percent = game.typed(GameKeys.SENSOR_INTERVAL) ? game.d(GameKeys.SENSOR_INTERVAL, EntityType.registryId(entity.type().name())) : game.d(GameKeys.SENSOR_INTERVAL);
        int rate = scanRate(entity);
        return percent == 100 ? rate : Math.max(1, (int) Math.round(rate * percent / 100));
    }

    protected int scanRate(E entity) { return scanRate; }

    protected abstract void doTick(ChunkLevel level, E entity);

    public abstract Set<MemoryModuleType<?>> requires();

    public static boolean isEntityTargetable(Mob owner, Targetable target) {
        return owner.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, target)
                ? TARGET_CONDITIONS_IGNORE_INVISIBILITY_TESTING.test(owner, target) : TARGET_CONDITIONS.test(owner, target);
    }

    public static boolean isEntityAttackable(Mob owner, Targetable target) {
        return owner.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, target)
                ? ATTACK_TARGET_CONDITIONS_IGNORE_INVISIBILITY_TESTING.test(owner, target) : ATTACK_TARGET_CONDITIONS.test(owner, target);
    }

    public static boolean isEntityAttackableIgnoringLineOfSight(Mob owner, Targetable target) {
        return owner.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, target)
                ? ATTACK_TARGET_CONDITIONS_IGNORE_INVISIBILITY_AND_LINE_OF_SIGHT.test(owner, target) : ATTACK_TARGET_CONDITIONS_IGNORE_LINE_OF_SIGHT.test(owner, target);
    }
}
