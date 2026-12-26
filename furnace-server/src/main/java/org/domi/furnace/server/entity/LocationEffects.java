// 위치에 따라 켜지는 마법 부여(EnchantmentHelper.runLocationChangedEffects·stopLocationBasedEffects·tickEffects): 영혼 가속·차가운 걸음.
// 플레이어(PlayerLocationEffects)와 몹(LivingEntity)이 같은 규칙을 쓴다. 칸은 둘 다 feet 뿐이라 발 장비만 본다.
// 데이터: data/minecraft/enchantment/{soul_speed,frost_walker}.json
//  - 영혼 가속 location_changed: ① movement_speed +0.0405F+0.0105F×(L-1) (탈것·비행 아님, 영혼 블록 위이거나 켜진 채 공중) ② movement_efficiency +1.0
//    (영혼 블록 위) ③ 확률 0.04F 로 지면+영혼 블록일 때 장비 내구 1. 수정자는 켜질 때 달리고 꺼질 때 빠진다.
//  - 영혼 가속 tick: 소울 입자와 소리(tick 메서드 주석).
//  - 차가운 걸음 location_changed: 지면에 있으면 발 아래 원판의 물을 frosted_ice 로.
// 도는 때: 블록 칸이 바뀜(LivingEntity.baseTick), 떨어진 뒤 땅에 닿음(LivingEntity.checkFallDamage), 발 장비가 바뀜(collectEquipmentChanges).
// 소유권: 엔티티를 가진 region 스레드에서만 부른다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Shape;
import org.domi.furnace.server.item.ItemTools;

public final class LocationEffects {

    static final String SOUL_SPEED = "minecraft:soul_speed", FROST_WALKER = "minecraft:frost_walker";
    private static final String SOUL_SPEED_ID = "minecraft:enchantment.soul_speed/feet";

    /** 정의의 location_changed 목록 차례(영혼 가속). */
    static final int SPEED = 1, EFFICIENCY = 2, WEAR = 4;
    /** 차가운 걸음의 하나뿐인 효과. */
    static final int FREEZE = 1;

    /** 효과가 읽고 바꾸는 쪽 — 플레이어와 몹이 값을 다른 곳에 둔다. */
    interface Host {
        /** 플레이어 또는 LivingEntity. */
        Targetable self();
        /** 게임 이벤트·블록 이벤트의 원인. */
        Rider rider();
        ItemStack boots();
        boolean isPassenger();
        /** 겉날개나 크리에이티브 비행 중. */
        boolean isFlying();
        boolean onGround();
        /** getBlockPosBelowThatAffectsMyMovement 가 #soul_speed_blocks 인가. */
        boolean onSoulBlock();
        /** 이 효과의 수정자가 달려 있는가 — 켜져 있는지는 이것으로 안다(플러그인이 바닐라 코드로 켜고 꺼도 어긋나지 않게). */
        boolean hasModifier(Attribute attr, String id);
        void addModifier(Attribute attr, AttributeModifier modifier);
        void removeModifier(Attribute attr, String id);
        /** 움직임(getKnownMovement). */
        double[] knownMovement();
        int tickCount();
        org.domi.furnace.server.block.RandomSource random();
        boolean isSilent();
        String soundSource();
    }

    /** 마지막으로 돌렸을 때 닳기·얼리기 조건이 맞았는가. 꺼질 때 하는 일이 없는 효과라 목록에 보이기만 한다. */
    private boolean wear, freeze;

    /** activeLocationDependentEnchantments: 이 마법 부여에서 켜져 있는 효과의 비트(정의의 location_changed 차례대로 1, 2, 4). */
    int active(Host h, String enchantment) {
        return switch (enchantment) {
            case SOUL_SPEED -> (h.hasModifier(Attribute.MOVEMENT_SPEED, SOUL_SPEED_ID) ? SPEED : 0)
                    | (h.hasModifier(Attribute.MOVEMENT_EFFICIENCY, SOUL_SPEED_ID) ? EFFICIENCY : 0) | (wear ? WEAR : 0);
            case FROST_WALKER -> freeze ? FREEZE : 0;
            default -> 0;
        };
    }

    /** 켜진 효과가 있는 마법 부여와 그 비트("minecraft:soul_speed 3") — 호환 계층의 activeLocationDependentEnchantments. */
    java.util.List<String> describe(Host h) {
        var out = new java.util.ArrayList<String>(2);
        for (String e : new String[]{SOUL_SPEED, FROST_WALKER}) {
            int bits = active(h, e);
            if (bits != 0) out.add(e + " " + bits);
        }
        return out;
    }

    void clear() {
        wear = false;
        freeze = false;
    }

    /** runLocationChangedEffects(level, entity): 지금 발 장비의 효과를 켜고 끈다. */
    void run(ChunkLevel level, Host h) {
        ItemStack boots = h.boots();
        if (boots.isEmpty()) return;
        int l = ItemTools.enchantmentLevel(boots, SOUL_SPEED);
        if (l > 0) soulSpeed(level, h, boots, l);
        l = ItemTools.enchantmentLevel(boots, FROST_WALKER);
        if (l > 0) {
            freeze = h.onGround();
            if (freeze) freeze(level, h, l);
        }
    }

    /** stopLocationBasedEffects(stack, entity, feet): 그 아이템이 켠 효과를 끈다. */
    void stop(Host h, ItemStack boots) {
        if (ItemTools.enchantmentLevel(boots, SOUL_SPEED) > 0) {
            toggle(h, false, Attribute.MOVEMENT_SPEED, 0.0F);
            toggle(h, false, Attribute.MOVEMENT_EFFICIENCY, 0.0F);
            wear = false;
        }
        if (ItemTools.enchantmentLevel(boots, FROST_WALKER) > 0) freeze = false;
    }

    /**
     * collectEquipmentChanges 에서 발 장비가 바뀜. 바닐라는 아이템의 속성 수정자(방어력·방어 강도 …)마다 한 번씩 끄고 돌린다 —
     * 다이아몬드 부츠면 두 번이고, 수정자가 하나도 없는 부츠면 끄지도 돌리지도 않는다.
     */
    void bootsChanged(ChunkLevel level, Host h, ItemStack last, ItemStack now) {
        if (modifierCount(last) > 0) stop(h, last);
        for (int i = modifierCount(now); i > 0; i--) run(level, h);
    }

    private static int modifierCount(ItemStack boots) {
        if (boots.isEmpty()) return 0;
        int[] n = {0};
        for (var e : ItemTools.attributeEntries(boots)) if (ItemTools.slotGroupMatches(e.slot(), EquipmentSlot.FEET.slotName())) n[0]++;
        EnchantAttributes.forEachModifier(boots, EquipmentSlot.FEET, (a, m) -> n[0]++);
        return n[0];
    }

    private void soulSpeed(ChunkLevel level, Host h, ItemStack boots, int l) {
        boolean onSoul = h.onSoulBlock(), flying = h.isFlying(), ground = h.onGround();
        boolean speed = !h.isPassenger() && !flying && (onSoul || !ground && h.hasModifier(Attribute.MOVEMENT_SPEED, SOUL_SPEED_ID));
        toggle(h, speed, Attribute.MOVEMENT_SPEED, EnchantAttributes.linear(0.0405F, 0.0105F, l));
        toggle(h, onSoul, Attribute.MOVEMENT_EFFICIENCY, 1.0F);
        // all_of[random_chance 0.04F, 지면, 영혼 블록] — 난수(레벨)는 첫 항이라 늘 굴린다
        wear = level.random().nextFloat() < 0.04F && ground && onSoul;
        if (wear) EnchantEffects.damageEquipment(level, h.self(), EquipmentSlot.FEET, boots, 1);
    }

    /** 켤 때만 단다 — 켜진 채 레벨이 바뀌어도 바닐라처럼 처음 양 그대로다. */
    private static void toggle(Host h, boolean on, Attribute attr, float amount) {
        if (on == h.hasModifier(attr, SOUL_SPEED_ID)) return;
        if (on) h.addModifier(attr, new AttributeModifier(SOUL_SPEED_ID, amount, AttributeModifier.ADD_VALUE));
        else h.removeModifier(attr, SOUL_SPEED_ID);
    }

    /** replace_disk: 반경 r = (int) clamp(linear(3,+1),0,16), 높이 1, 오프셋 (0,-1,0). x 가 안쪽, z 가 바깥 순서(BlockPos.betweenClosed). */
    private static void freeze(ChunkLevel level, Host h, int l) {
        var self = h.self();
        int r = (int) Math.clamp(EnchantAttributes.linear(3.0F, 1.0F, l), 0.0F, 16.0F);
        int ox = (int) Math.floor(self.x()), oy = (int) Math.floor(self.y()) - 1, oz = (int) Math.floor(self.z());
        int frosted = B.defaultState("minecraft:frosted_ice");
        for (int z = oz - r; z <= oz + r; z++) {
            for (int x = ox - r; x <= ox + r; x++) {
                Pos pos = new Pos(x, oy, z);
                double dx = pos.x() + 0.5 - self.x(), dz = pos.z() + 0.5 - self.z();   // distToCenterSqr(x, y+0.5, z): y 항은 0
                if (!(dx * dx + dz * dz < (double) (r * r))) continue;
                if (!B.isTag(level.getBlockState(pos.above()), "minecraft:air")) continue;
                if (!B.is(level.getBlockState(pos), "minecraft:water")) continue;
                if (!Fluids.isWaterSource(level.getFluidState(pos))) continue;
                if (!level.isUnobstructed(Shape.BLOCK.move(x, oy, z))) continue;
                if (B.formBy(level, pos, frosted, h.rider())) {
                    level.scheduleTick(pos, B.block(frosted), h.random().nextInt(61) + 60);   // FrostWalkerEnchantment: 60~120틱 뒤 녹기 시작
                    level.gameEventFrom("minecraft:block_place", pos, h.rider(), frosted);
                }
            }
        }
    }

    /** (double) 1.0E-5F 의 제곱 — movement.horizontal_speed 의 min(항상 제곱으로 비교한다). */
    private static final double MIN_HORIZONTAL_SPEED_SQR = (double) 1.0E-5F * (double) 1.0E-5F;

    /**
     * EnchantmentHelper.tickEffects: 발 장비에 영혼 가속이 있으면 매 틱 평가한다.
     * 공통 조건: 비행 아님·지면·움직임의 수평 속도(×20) ≥ 1.0E-5·발밑이 #soul_speed_blocks·tickCount % 5 == 0.
     *  ① spawn_particles minecraft:soul — 위치 x,z = 엔티티 + (nextDouble-0.5)×너비(엔티티 난수, x 먼저 z 나중), y = 엔티티 + 0.1,
     *     count 0(속도 입자): 속도 x,z = 움직임 × -0.2, y = 0.1, 속도 상수 1.0. 레벨 전체(32 칸 안)에 보낸다.
     *  ② play_sound particle.soul_escape — 먼저 레벨 난수 nextFloat < 0.35(조건이 모든 틱 굴려진다), 소리 크기 0.6, 높이 = 엔티티 난수 nextFloat×0.4+0.6.
     */
    static void tick(ChunkLevel level, Host h) {
        ItemStack boots = h.boots();
        if (boots.isEmpty() || ItemTools.enchantmentLevel(boots, SOUL_SPEED) <= 0) return;
        boolean chance = level.random().nextFloat() < 0.35F;   // all_of 의 첫 항이라 나머지가 거짓이어도 굴린다
        if (h.tickCount() % 5 != 0 || !h.onGround() || h.isFlying()) return;
        double[] mv = h.knownMovement();
        double sx = mv[0] * 20.0, sz = mv[2] * 20.0;
        if (!(sx * sx + sz * sz >= MIN_HORIZONTAL_SPEED_SQR) || !h.onSoulBlock()) return;
        var self = h.self();
        var rnd = h.random();
        double w = self.bbWidth();
        double px = self.x() + (rnd.nextDouble() - 0.5) * w;
        double pz = self.z() + (rnd.nextDouble() - 0.5) * w;
        level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple("minecraft:soul"), px, self.y() + (double) 0.1F, pz,
                0, mv[0] * (double) -0.2F, (double) 0.1F, mv[2] * (double) -0.2F, 1.0);
        if (chance && !h.isSilent()) {
            float pitch = rnd.nextFloat() * (1.0F - 0.6F) + 0.6F;
            level.playSound(null, self.x(), self.y(), self.z(), "minecraft:particle.soul_escape", h.soundSource(), 0.6F, pitch);
        }
    }
}
