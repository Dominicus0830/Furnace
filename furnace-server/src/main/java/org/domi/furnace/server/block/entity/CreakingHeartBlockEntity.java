// 바닐라 CreakingHeartBlockEntity: 밤에 크리킹 하나를 불러내 지키고, 맞으면 심장 쪽으로 입자·소리를 보내며 둘레 원목에 송진을 흘린다.
package org.domi.furnace.server.block.entity;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.types.CreakingHeartBlock;
import org.domi.furnace.server.block.types.MultifaceBlock;
import org.domi.furnace.server.bossbar.CustomBossEvents;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Creaking;
import org.domi.furnace.server.entity.EntityType;
import org.domi.furnace.server.entity.Vec3;
import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.entity.spawn.SpawnReason;
import org.domi.furnace.server.entity.spawn.SpawnUtil;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.world.gameevent.GameEvent;

@VanillaPort("net.minecraft.world.level.block.entity.CreakingHeartBlockEntity")
public class CreakingHeartBlockEntity extends BlockEntity {

    private static final int HEART = B.id("creaking_heart");
    private static final String LOGS = "minecraft:pale_oak_logs";
    private static final org.domi.furnace.server.block.Prop WATERLOGGED = B.prop("waterlogged");

    /** 지키는 크리킹(creakingInfo): 만난 뒤에는 엔티티, 불러온 직후·사라진 뒤에는 UUID. 둘 다 null 이면 없음. */
    private Creaking creaking;
    private UUID creakingId;
    private long ticksExisted;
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

    /** serverTick: 블록의 getTicker 는 뿌리 뽑힌(uprooted) 상태에는 틱을 주지 않는다. */
    @Override
    public void tick(BlockLevel level) {
        if (!(level instanceof ChunkLevel cl)) return;
        int state = level.getBlockState(pos);
        if (!isValid(state) || CreakingHeartBlock.isUprooted(state)) return;
        ticksExisted++;

        int signal = computeAnalogOutputSignal(cl);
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
                Creaking protector = protector(cl);
                if (protector != null) emitterTarget = center(protector.boundingBox());
                Vec3 heart = new Vec3(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5);
                float along = 0.2F + 0.8F * (100 - emitter) / 100.0F;
                Vec3 at = heart.subtract(emitterTarget.x(), emitterTarget.y(), emitterTarget.z()).scale(along).add(emitterTarget);
                Pos soundPos = new Pos((int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z()));
                float volume = emitter / 2.0F / 100.0F + 0.5F;
                level.playSound(null, soundPos, "minecraft:block.creaking_heart.hurt", "blocks", volume, 1.0F);
            }
            emitter--;
        }

        if (ticker-- >= 0) return;
        ticker = level.random().nextInt(5) + 20;
        // updateCreakingState: 원목이 없고 크리킹도 없으면 뿌리 뽑힘, 아니면 밤낮에 따라 깨어 있음·잠듦
        boolean rooted = CreakingHeartBlock.hasRequiredLogs(state, level, pos) || creaking != null || creakingId != null;
        int updated = CreakingHeartBlock.STATE.with(state, !rooted ? CreakingHeartBlock.UPROOTED
                : CreakingHeartBlock.isNaturalNight(level) ? CreakingHeartBlock.AWAKE : CreakingHeartBlock.DORMANT);
        if (updated != state) {
            level.setBlock(pos, updated, 3);
            if (CreakingHeartBlock.isUprooted(updated)) return;
        }
        if (creaking == null && creakingId == null) {
            if (CreakingHeartBlock.isAwake(updated) && level.difficulty() != 0 && level.gameRule("doMobSpawning")
                    && cl.getNearestPlayer(pos.x(), pos.y(), pos.z(), 32.0, false) != null) {
                Creaking spawned = spawnProtector(cl);
                if (spawned != null) {
                    creaking = spawned;
                    level.blockEntityChanged(pos);
                    spawned.makeSound("minecraft:entity.creaking.spawn");
                    level.playSound(null, pos, "minecraft:block.creaking_heart.spawn", "blocks", 1.0F, 1.0F);
                }
            }
            return;
        }
        Creaking protector = protector(cl);
        if (protector != null && (!CreakingHeartBlock.isNaturalNight(level) && !protector.isPersistenceRequired() || distanceTo(protector) > 34.0 || protector.playerIsStuckInYou())) {
            removeProtector(null);
        }
    }

    /** getCreakingProtector: 사라졌으면 UUID 로 바꿔 두고 30틱 동안 다시 나타나길 기다린다(청크를 다시 불러온 경우). */
    private Creaking protector(ChunkLevel level) {
        if (creaking != null) {
            if (!creaking.isRemoved()) return creaking;
            creakingId = creaking.uuid();
            creaking = null;
            ticksExisted = 0L;
            level.blockEntityChanged(pos);
        }
        if (creakingId == null) return null;
        if (level.entityByUuid(creakingId) instanceof Creaking found) {
            creaking = found;
            creakingId = null;
            level.blockEntityChanged(pos);
            return found;
        }
        if (ticksExisted >= 30L) clear(level);
        return null;
    }

    private void clear(ChunkLevel level) {
        creaking = null;
        creakingId = null;
        level.blockEntityChanged(pos);
    }

    private Creaking spawnProtector(ChunkLevel level) {
        Creaking mob = SpawnUtil.trySpawnMob(level, pos, 5, 16, 8, SpawnUtil.ON_TOP_OF_COLLIDER_NO_LEAVES,
                "minecraft:creaking", "SPAWNER", SpawnReason.SPAWNER, EntityType.CREAKING, (l, p) -> SpawnUtil.place(l, new Creaking(l, l.nextEntityId()), p));
        if (mob != null) {
            mob.gameEvent(GameEvent.ENTITY_PLACE);
            mob.broadcastEntityEvent((byte) 60);
            mob.setTransient(pos);
        }
        return mob;
    }

    /** creakingHurt: 크리킹이 맞았다 — 심장에서 입자를 뿜고 송진을 두세 번 흘린 뒤 5초 동안 잇는다. */
    public void creakingHurt(ChunkLevel level) {
        Creaking protector = protector(level);
        if (protector == null || emitter > 0) return;
        emitParticles(level, 20, false);
        int spread = CreakingHeartBlock.isAwake(level.getBlockState(pos)) ? level.random().nextIntBetweenInclusive(2, 3) : 0;
        for (int i = 0; i < spread; i++) {
            Pos at = spreadResin(level);
            if (at == null) continue;
            level.playSound(null, at, "minecraft:block.resin.place", "blocks", 1.0F, 1.0F);
            level.gameEvent("minecraft:block_place", at, null, level.getBlockState(at));
        }
        emitter = 100;
        emitterTarget = center(protector.boundingBox());
    }

    /** spreadResin: 심장에서 이어진 창백한 참나무 원목을 두 칸까지 훑어, 빈 옆면 하나에 송진 덩어리를 붙인다. 붙인 자리(없으면 null). */
    private Pos spreadResin(ChunkLevel level) {
        ArrayDeque<Pos> queue = new ArrayDeque<>();
        ArrayDeque<Integer> depth = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        queue.add(pos);
        depth.add(0);
        int visited = 0;
        while (!queue.isEmpty()) {
            Pos p = queue.poll();
            int d = depth.poll();
            if (!seen.add(p.asLong())) continue;
            if (B.isTag(level.getBlockState(p), LOGS)) {
                for (int dir : shuffledDirections(level.random())) {
                    Pos side = p.relative(dir);
                    int state = level.getBlockState(side);
                    if (B.isAir(state)) state = B.defaultState("resin_clump");
                    else if (B.is(state, "minecraft:water") && Fluids.isWaterSource(B.fluid(state))) state = WATERLOGGED.with(B.defaultState("resin_clump"), true);
                    int face = Dir.opposite(dir);
                    if (B.is(state, "minecraft:resin_clump") && !MultifaceBlock.hasFace(state, face)) {
                        level.setBlock(side, MultifaceBlock.withFace(state, face), 3);
                        return side;
                    }
                }
            }
            if (++visited >= 64) return null;
            if (d < 2) {
                for (int dir : shuffledDirections(level.random())) {
                    Pos next = p.relative(dir);
                    if (B.isTag(level.getBlockState(next), LOGS)) {
                        queue.add(next);
                        depth.add(d + 1);
                    }
                }
            }
        }
        return null;
    }

    /** Util.shuffledCopy(Direction.values(), random). */
    private static int[] shuffledDirections(RandomSource random) {
        int[] dirs = {Dir.DOWN, Dir.UP, Dir.NORTH, Dir.SOUTH, Dir.WEST, Dir.EAST};
        for (int i = dirs.length; i > 1; i--) {
            int j = random.nextInt(i), t = dirs[i - 1];
            dirs[i - 1] = dirs[j];
            dirs[j] = t;
        }
        return dirs;
    }

    private void emitParticles(ChunkLevel level, int count, boolean toCreaking) {
        Creaking creaking = protector(level);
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
            level.sendParticles(new ParticleOptions.Trail(target.x(), target.y(), target.z(), color, random.nextInt(40) + 10), true, true, from.x(), from.y(), from.z(), 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    public boolean isProtector(Creaking other) { return protector(other.level()) == other; }

    /** 지키는 크리킹의 UUID(없으면 null). 월드를 뒤지지 않는다. */
    public UUID creakingId() { return creaking != null ? creaking.uuid() : creakingId; }

    /** creakingInfo 필드 쓰기: 만난 크리킹이나 UUID 가운데 하나(둘 다 null 이면 없음). 다른 값은 그대로 둔다. */
    public void creakingInfo(Creaking found, UUID id) {
        creaking = found;
        creakingId = id;
    }

    public int getAnalogOutputSignal() { return outputSignal; }

    private int computeAnalogOutputSignal(ChunkLevel level) {
        Creaking protector = protector(level);
        if (protector == null) return 0;
        double ratio = Math.clamp(distanceTo(protector), 0.0, 32.0) / 32.0;
        return 15 - (int) Math.floor(ratio * 15.0);
    }

    private double distanceTo(Creaking protector) { return Math.sqrt(protector.distanceToSqr(pos.x() + 0.5, pos.y(), pos.z() + 0.5)); }

    /** source: 심장을 부순 피해(없으면 null — 그 자리에서 무너진다). 있으면 처치로 매기고 비틀거리며 죽는다. */
    public void removeProtector(DamageSource source) {
        Creaking protector = creaking != null && !creaking.isRemoved() ? creaking : null;
        if (protector == null) return;
        if (source == null) {
            protector.tearDown();
        } else {
            protector.creakingDeathEffects(source);
            protector.setTearingDown();
            protector.setHealth(0.0F);
        }
        clear(protector.level());
    }

    @Override
    public NbtCompound updateTag() { return saveCustomOnly(); }

    @Override
    public void load(NbtCompound tag) {
        creaking = null;
        creakingId = tag.tags().get("creaking") instanceof int[] a && a.length == 4 ? CustomBossEvents.uuidFromInts(a) : null;
        ticksExisted = 0L;
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        UUID id = creaking != null ? creaking.uuid() : creakingId;
        if (id != null) tag.putIntArray("creaking", CustomBossEvents.uuidToInts(id));
    }

    private static Vec3 center(AABB box) {
        return new Vec3(box.minX() + 0.5 * box.getXsize(), box.minY() + 0.5 * box.getYsize(), box.minZ() + 0.5 * box.getZsize());
    }

    /** 지키던 크리킹을 허문다. */
    @Override
    public void preRemoveSideEffects(BlockLevel level, Pos pos, int oldState) {
        removeProtector(null);
    }
}
