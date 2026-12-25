// 바닐라 CreakingHeartBlockEntity(1.21.3): 크리킹 하나를 불러내 지키고, 맞으면 심장 쪽으로 입자·소리를 보낸다. 저장하는 값은 없다.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.types.CreakingHeartBlock;
import org.domi.furnace.server.data.FeatureFlags;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Creaking;
import org.domi.furnace.server.entity.CreakingTransient;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Vec3;
import org.domi.furnace.server.entity.spawn.SpawnReason;
import org.domi.furnace.server.entity.spawn.SpawnUtil;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.world.gameevent.GameEvent;

@VanillaPort("net.minecraft.world.level.block.entity.CreakingHeartBlockEntity")
public class CreakingHeartBlockEntity extends BlockEntity {

    private static final int HEART = B.id("creaking_heart");

    private CreakingTransient creaking;
    private int ticker;
    private int emitter;
    private Vec3 emitterTarget;
    private int outputSignal;

    public CreakingHeartBlockEntity(Pos pos, int state) { super("minecraft:creaking_heart", pos, state); }

    @Override
    public boolean ticking() { return true; }

    @Override
    public boolean isValid(int state) { return B.block(state) == HEART; }

    @Override
    public boolean hasUpdatePacket() { return true; }

    /** serverTick: 블록의 getTicker 가 꺼진(disabled) 상태에는 틱을 주지 않는다. */
    @Override
    public void tick(BlockLevel level) {
        if (!(level instanceof ChunkLevel cl)) return;
        int state = level.getBlockState(pos);
        if (!isValid(state) || CreakingHeartBlock.CREAKING.valueName(state).equals("disabled")) return;

        int signal = computeAnalogOutputSignal();
        if (outputSignal != signal) {
            outputSignal = signal;
            level.updateNeighbourForOutputSignal(pos, HEART);
        }

        if (emitter > 0) {
            if (emitter > 50) {
                emitParticles(cl, 1, true);
                emitParticles(cl, 1, false);
            }
            if (emitter % 10 == 0 && emitterTarget != null) {
                if (creaking != null) emitterTarget = center(creaking.boundingBox());
                Vec3 heart = new Vec3(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5);
                float along = 0.2F + 0.8F * (100 - emitter) / 100.0F;
                Vec3 at = heart.subtract(emitterTarget.x(), emitterTarget.y(), emitterTarget.z()).scale(along).add(emitterTarget);
                Pos soundPos = new Pos((int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z()));
                float volume = emitter / 2.0F / 100.0F + 0.5F;
                level.playSound(null, soundPos, "minecraft:block.creaking_heart.hurt", "blocks", volume, 1.0F);
            }
            emitter--;
        }

        if (ticker-- < 0) {
            ticker = 20;
            if (creaking != null) {
                if (CreakingHeartBlock.canSummonCreaking(level) && !(distanceToCreaking() > 34.0)) {
                    if (creaking.isRemoved()) creaking = null;
                    if (!CreakingHeartBlock.hasRequiredLogs(state, level, pos) && creaking == null) setState(level, state, "disabled");
                } else {
                    removeProtector(null);
                }
            } else if (!CreakingHeartBlock.hasRequiredLogs(state, level, pos)) {
                setState(level, state, "disabled");
            } else {
                String mode = CreakingHeartBlock.CREAKING.valueName(state);
                if (!CreakingHeartBlock.canSummonCreaking(level)) {
                    if (mode.equals("active")) {
                        setState(level, state, "dormant");
                        return;
                    }
                } else if (mode.equals("dormant")) {
                    setState(level, state, "active");
                    return;
                }
                if (mode.equals("active") && level.difficulty() != 0 && level.gameRule("doMobSpawning")
                        && cl.getNearestPlayer(pos.x(), pos.y(), pos.z(), 32.0, false) != null) {
                    creaking = spawnProtector(cl);
                    if (creaking != null) {
                        creaking.makeSound("minecraft:entity.creaking.spawn");
                        level.playSound(null, pos, "minecraft:block.creaking_heart.spawn", "blocks", 1.0F, 1.0F);
                    }
                }
            }
        }
    }

    private void setState(BlockLevel level, int state, String mode) {
        level.setBlock(pos, CreakingHeartBlock.CREAKING.with(state, mode), 3);
    }

    private CreakingTransient spawnProtector(ChunkLevel level) {
        CreakingTransient mob = SpawnUtil.trySpawnMob(level, pos, 5, 16, 8, SpawnUtil.ON_TOP_OF_COLLIDER_NO_LEAVES,
                "minecraft:creaking_transient", "SPAWNER", SpawnReason.SPAWNER, (l, p) -> {
                    if (!FeatureFlags.isEnabled(FeatureFlags.WINTER_DROP)) return null;   // EntityType.create: 꺼진 기능의 엔티티는 만들지 않는다
                    CreakingTransient c = new CreakingTransient(l, l.nextEntityId());
                    SpawnUtil.place(l, c, p);
                    c.makeSound(c.ambientSoundForSpawn());
                    return c;
                });
        if (mob != null) {
            mob.gameEvent(GameEvent.ENTITY_PLACE);
            mob.broadcastEntityEvent((byte) 60);
            mob.bindToCreakingHeart(pos);
        }
        return mob;
    }

    /** creakingHurt: 크리킹이 맞았다 — 심장에서 입자를 뿜고 5초 동안 잇는다. */
    public void creakingHurt(ChunkLevel level) {
        if (creaking == null) return;
        emitParticles(level, 20, false);
        emitter = 100;
        emitterTarget = center(creaking.boundingBox());
    }

    private void emitParticles(ChunkLevel level, int count, boolean toCreaking) {
        if (creaking == null) return;
        int color = toCreaking ? 16545810 : 6250335;
        RandomSource random = level.random();
        for (int i = 0; i < count; i++) {
            AABB box = creaking.boundingBox();
            Vec3 from = new Vec3(box.minX(), box.minY(), box.minZ()).add(
                    random.nextDouble() * box.getXsize(), random.nextDouble() * box.getYsize(), random.nextDouble() * box.getZsize());
            Vec3 target = new Vec3(pos.x(), pos.y(), pos.z()).add(random.nextDouble(), random.nextDouble(), random.nextDouble());
            if (toCreaking) {
                Vec3 swap = from;
                from = target;
                target = swap;
            }
            level.sendParticles(new ParticleOptions.Trail(target.x(), target.y(), target.z(), color), from.x(), from.y(), from.z(), 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    public boolean isProtector(Creaking other) { return creaking == other; }

    public int getAnalogOutputSignal() { return outputSignal; }

    private int computeAnalogOutputSignal() {
        if (creaking == null) return 0;
        double ratio = Math.clamp(distanceToCreaking(), 0.0, 32.0) / 32.0;
        return 15 - (int) Math.floor(ratio * 15.0);
    }

    private double distanceToCreaking() {
        return creaking == null ? 0.0 : Math.sqrt(creaking.distanceToSqr(pos.x() + 0.5, pos.y(), pos.z() + 0.5));
    }

    /** killer: 심장을 부순 플레이어(없으면 null). */
    public void removeProtector(Player killer) {
        if (creaking != null) {
            creaking.tearDown(killer);
            creaking = null;
        }
    }

    private static Vec3 center(AABB box) {
        return new Vec3(box.minX() + 0.5 * box.getXsize(), box.minY() + 0.5 * box.getYsize(), box.minZ() + 0.5 * box.getZsize());
    }
}
