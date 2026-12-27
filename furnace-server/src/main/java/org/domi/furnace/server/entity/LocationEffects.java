// 바닐라 LivingEntity 의 영혼 가속(removeSoulSpeed·tryAddSoulSpeed·spawnSoulSpeedParticle)과 FrostWalkerEnchantment.onEntityMoved.
// 플레이어(PlayerLocationEffects)와 몹(LivingEntity)이 같은 규칙을 쓴다.
// 도는 때: 블록 칸이 바뀜(changedBlock), 떨어진 뒤 땅에 닿음(landed — 영혼 가속만), 매 틱(tick — 소리).
// 소유권: 엔티티를 가진 region 스레드에서만 부른다.
package org.domi.furnace.server.entity;

import java.util.UUID;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.Shape;

public final class LocationEffects {
    private LocationEffects() {}

    /** 이동 속도에 붙는 영혼 가속 수정자(SPEED_MODIFIER_SOUL_SPEED_UUID). */
    public static final UUID SOUL_SPEED_ID = UUID.fromString("87f46a96-686f-4796-b035-22e16ee9e038");

    /** 규칙이 읽고 바꾸는 쪽 — 플레이어와 몹이 값을 다른 곳에 둔다. */
    interface Host {
        /** 플레이어 또는 LivingEntity. */
        Targetable self();
        /** 블록 이벤트의 원인. */
        Rider rider();
        /** shouldRemoveSoulSpeed 의 비행 갈래: 활공 중인가(플레이어는 날고 있어도 참). */
        boolean fliesOffSoulBlock();
        boolean onGround();
        /** onSoulSpeedBlock: 움직임에 영향을 주는 아래 칸이 #soul_speed_blocks 인가(플레이어는 날고 있으면 거짓). */
        boolean onSoulBlock();
        /** getBlockStateOnLegacy(0.2 아래 칸)가 공기인가. */
        boolean standsOnAir();
        /** 이동 속도 속성의 수정자(transient). */
        boolean hasSpeedModifier(UUID id);
        void addSpeedModifier(AttributeModifier modifier);
        void removeSpeedModifier(UUID id);
        double vx();
        double vz();
        int tickCount();
        RandomSource random();
        void playSound(String sound, float volume, float pitch);
    }

    private static int soulSpeed(Host h) { return Enchants.level("minecraft:soul_speed", h.self()); }

    /** getBlockSpeedFactor 의 영혼 가속 갈래. */
    static boolean ignoresSoulBlockSlowdown(Host h) { return soulSpeed(h) > 0 && h.onSoulBlock(); }

    /** onChangedBlock: 차가운 걸음 → 공기 위가 아니거나 날고 있으면 영혼 가속을 떼고 → 다시 단다. */
    static void changedBlock(ChunkLevel level, Host h) {
        int l = Enchants.level("minecraft:frost_walker", h.self());
        if (l > 0) freeze(level, h, l);
        if (!h.standsOnAir() || h.fliesOffSoulBlock()) removeSoulSpeed(h);
        tryAddSoulSpeed(level, h);
    }

    /** checkFallDamage 머리: 떨어진 뒤 땅에 닿으면 영혼 가속을 다시 맞춘다. */
    static void landed(ChunkLevel level, Host h) {
        removeSoulSpeed(h);
        tryAddSoulSpeed(level, h);
    }

    private static void removeSoulSpeed(Host h) {
        if (h.hasSpeedModifier(SOUL_SPEED_ID)) h.removeSpeedModifier(SOUL_SPEED_ID);
    }

    private static void tryAddSoulSpeed(ChunkLevel level, Host h) {
        if (h.standsOnAir()) return;
        int l = soulSpeed(h);
        if (l <= 0 || !h.onSoulBlock()) return;
        h.addSpeedModifier(new AttributeModifier(SOUL_SPEED_ID, "Soul speed boost", 0.03F * (1.0F + l * 0.35F), AttributeModifier.ADD_VALUE));
        if (h.random().nextFloat() < 0.04F) {
            EnchantEffects.damageEquipment(level, h.self(), EquipmentSlot.FEET, EnchantEffects.stackIn(h.self(), EquipmentSlot.FEET), 1);
        }
    }

    /** onEntityMoved: 땅에 있으면 반경 min(16, 2 + 단계) 안, 한 칸 아래의 물을 살얼음으로. x 가 안쪽, z 가 바깥 순서(BlockPos.betweenClosed). */
    private static void freeze(ChunkLevel level, Host h, int l) {
        if (!h.onGround()) return;
        var self = h.self();
        int r = Math.min(16, 2 + l);
        int ox = (int) Math.floor(self.x()), oy = (int) Math.floor(self.y()) - 1, oz = (int) Math.floor(self.z());
        int frosted = B.defaultState("minecraft:frosted_ice"), water = B.defaultState("minecraft:water");
        for (int z = oz - r; z <= oz + r; z++) {
            for (int x = ox - r; x <= ox + r; x++) {
                double dx = x + 0.5 - self.x(), dy = oy + 0.5 - self.y(), dz = z + 0.5 - self.z();
                if (!(dx * dx + dy * dy + dz * dz < (double) (r * r))) continue;
                Pos pos = new Pos(x, oy, z);
                if (!B.isAir(level.getBlockState(pos.above()))) continue;
                if (level.getBlockState(pos) != water) continue;
                if (!B.canSurvive(frosted, level, pos) || !level.isUnobstructed(Shape.BLOCK.move(x, oy, z))) continue;
                if (B.formBy(level, pos, frosted, h.rider())) level.scheduleTick(pos, B.block(frosted), 60 + h.random().nextInt(61));   // Mth.nextInt(60, 120)
            }
        }
    }

    /**
     * baseTick 의 canSpawnSoulSpeedParticle → spawnSoulSpeedParticle: 5틱마다 가로로 움직이는 중이고 영혼 블록 위면. 입자는 서버에서 보이지 않아(클라이언트가
     * 스스로 뿌린다) 난수만 쓰고, 소리를 낸다 — 크기 난수가 작으면 0 이지만 그래도 낸다.
     */
    static void tick(Host h) {
        if (h.tickCount() % 5 != 0 || h.vx() == 0.0 || h.vz() == 0.0) return;
        if (soulSpeed(h) <= 0 || !h.onSoulBlock()) return;
        var rnd = h.random();
        rnd.nextDouble();
        rnd.nextDouble();
        float volume = rnd.nextFloat() * 0.4F + rnd.nextFloat() > 0.9F ? 0.6F : 0.0F;
        h.playSound("minecraft:particle.soul_escape", volume, 0.6F + rnd.nextFloat() * 0.4F);
    }
}
