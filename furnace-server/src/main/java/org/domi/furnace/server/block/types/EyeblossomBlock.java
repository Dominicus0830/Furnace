// 바닐라 EyeblossomBlock: 밤에 피고 낮에 닫히는 꽃. 한 송이가 바뀌면 둘레의 같은 꽃도 거리에 따라 늦게 따라 바뀐다. 닿은 벌은 독에 걸린다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.Bee;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;

@VanillaPort("net.minecraft.world.level.block.EyeblossomBlock")
public class EyeblossomBlock extends FlowerBlock {

    private final Type type;

    public EyeblossomBlock(int block) {
        super(block);
        type = Type.of(Blocks.get().params(block).get("open").getAsBoolean());
    }

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) {
        if (tryChangingState(state, level, pos, random)) level.playSound(null, pos, type.transform().longSwitchSound, "blocks", 1.0F, 1.0F);
    }

    @Override
    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
        if (tryChangingState(state, level, pos, random)) level.playSound(null, pos, type.transform().shortSwitchSound, "blocks", 1.0F, 1.0F);
    }

    private boolean tryChangingState(int state, BlockLevel level, Pos pos, RandomSource random) {
        if (!level.dimensionType().natural() || !(level instanceof ChunkLevel cl) || CreakingHeartBlock.isNaturalNight(level) == type.open) return false;
        Type next = type.transform();
        level.setBlock(pos, next.state(), 3);
        level.gameEvent("minecraft:block_change", pos, null, state);
        next.spawnTransformParticle(level, pos, random);
        for (int z = -3; z <= 3; z++) {
            for (int y = -2; y <= 2; y++) {
                for (int x = -3; x <= 3; x++) {
                    Pos p = new Pos(pos.x() + x, pos.y() + y, pos.z() + z);
                    if (level.getBlockState(p) != state) continue;
                    double d = Math.sqrt(x * x + y * y + z * z);
                    level.scheduleTick(p, block, random.nextIntBetweenInclusive((int) (d * 5.0), (int) (d * 10.0)));
                }
            }
        }
        return true;
    }

    @Override
    public void entityInside(int state, BlockLevel level, Pos pos, Entity entity) {
        if (level.difficulty() != 0 && entity instanceof Bee bee && Bee.attractsBees(state) && !bee.hasEffect(MobEffect.POISON)) {
            bee.addEffect(beeInteractionEffect(), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN);
        }
    }

    @Override
    public MobEffectInstance beeInteractionEffect() { return new MobEffectInstance(MobEffect.POISON, 25); }

    public enum Type {
        OPEN(true, "minecraft:block.eyeblossom.open_long", "minecraft:block.eyeblossom.open", 16545810),
        CLOSED(false, "minecraft:block.eyeblossom.close_long", "minecraft:block.eyeblossom.close", 6250335);

        final boolean open;
        final String longSwitchSound, shortSwitchSound;
        private final int particleColor;

        Type(boolean open, String longSwitchSound, String shortSwitchSound, int particleColor) {
            this.open = open;
            this.longSwitchSound = longSwitchSound;
            this.shortSwitchSound = shortSwitchSound;
            this.particleColor = particleColor;
        }

        public static Type of(boolean open) { return open ? OPEN : CLOSED; }

        public Type transform() { return of(!open); }

        int state() { return B.defaultState(open ? "open_eyeblossom" : "closed_eyeblossom"); }

        /** spawnTransformParticle: 꽃 가운데에서 위쪽 아무 데로나 날아가는 자취 하나. */
        void spawnTransformParticle(BlockLevel level, Pos pos, RandomSource random) {
            double cx = pos.x() + 0.5, cy = pos.y() + 0.5, cz = pos.z() + 0.5;
            double d = 0.5 + random.nextDouble();
            double dx = random.nextDouble() - 0.5, dy = random.nextDouble() + 1.0, dz = random.nextDouble() - 0.5;
            level.sendParticles(new ParticleOptions.Trail(cx + dx * d, cy + dy * d, cz + dz * d, particleColor, (int) (20.0 * d)), cx, cy, cz, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }
}
