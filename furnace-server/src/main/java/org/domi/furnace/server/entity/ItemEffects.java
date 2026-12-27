// 아이템 사용 효과 몇 가지(바닐라 Item.finishUsingItem / interactLivingEntity): 합창 열매 순간이동, 이름표.
// 플레이어 쪽만 다룬다(여우가 합창 열매를 먹는 경우는 아직 없다). region 스레드에서만 부른다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.protocol.play.EntityEvent;
import org.domi.furnace.server.world.gameevent.GameEvent;
import org.domi.furnace.server.world.gameevent.GameEventContext;

public final class ItemEffects {
    private ItemEffects() { }

    // ------------------------------------------------------------------ 염소 뿔(GoatHornItem)

    /** Instrument(sound_event, use_duration 틱, range). */
    public record Instrument(String sound, int useDuration, float range) { }

    /** 염소 뿔 악기 8종(Instruments.bootstrap): 소리는 item.goat_horn.sound.N, 사용 140틱, 범위 256. */
    private static final String[] GOAT_HORNS = {"ponder", "sing", "seek", "feel", "admire", "call", "yearn", "dream"};

    /** getInstrument(stack): 태그의 악기(없으면 goat_horns 태그의 첫 번째). 모르는 이름이면 null(FAIL). */
    public static Instrument instrumentOf(ItemStack horn) {
        String id = org.domi.furnace.server.item.Instruments.of(horn);
        for (int i = 0; i < GOAT_HORNS.length; i++) if (("minecraft:" + GOAT_HORNS[i] + "_goat_horn").equals(id)) return goatHorn(i);
        return null;
    }

    private static Instrument goatHorn(int i) { return new Instrument("minecraft:item.goat_horn.sound." + i, 140, 256.0F); }

    // ------------------------------------------------------------------ 합창 열매(ChorusFruitItem.finishUsingItem 의 순간이동 부분)

    /**
     * 합창 열매를 먹은 뒤: 최대 16번 시도한다. 시도마다 플레이어 난수로 x(±8 실수) → y(정수 -8..7, 높이 범위로 고정) → z(±8 실수)를 뽑고,
     * 탈것에서 내린 뒤 randomTeleport(발밑이 단단해질 때까지 내려가 몸이 들어맞는지)를 본다. 성공하면 teleport 게임 이벤트(옛 위치)·소리(떠난 자리와 도착한 자리)로 끝.
     * 끝나면 (성공 여부와 무관하게) 20틱 재사용 대기.
     * 차이: 서버가 플레이어를 옮기는 일은 연결 스레드로 넘어가므로(Player.teleportTo) 몸이 들어맞는지는 후보 위치로 옮긴 상자로 본다(바닐라는 옮겼다 되돌린다).
     */
    public static void chorusFruitTeleport(Player p, ChunkLevel level) {
        var r = p.random();
        double x0 = p.x(), y0 = p.y(), z0 = p.z();
        int min = level.minBuildHeight(), max = min + level.dimensionType().logicalHeight() - 1;
        for (int i = 0; i < 16; i++) {
            double d0 = p.x() + (r.nextDouble() - 0.5) * 16.0;
            double d1 = Math.clamp(p.y() + (double) (r.nextInt(16) - 8), (double) min, (double) max);
            double d2 = p.z() + (r.nextDouble() - 0.5) * 16.0;
            if (p.isPassenger()) org.domi.furnace.server.entity.Entity.stopRidingForced(p, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            Vec3 old = new Vec3(p.x(), p.y(), p.z());
            double[] to = randomTeleportTarget(p, level, d0, d1, d2);
            if (to != null) {
                var at = p.teleportTo(to[0], to[1], to[2], p.yaw(), p.pitch(), "CHORUS_FRUIT");
                if (at == null) break;   // Paper: 이벤트를 취소하면 더 시도하지 않는다
                var ev = new EntityEvent(p.entityId(), (byte) 46);   // 순간이동 입자
                p.send(ev);
                p.vitals().broadcastToTrackers(ev);
                level.gameEvent(GameEvent.TELEPORT, old, GameEventContext.of(p));
                // 떠난 자리에서는 모두에게, 도착한 자리에서는 본인을 뺀 모두에게(user.playSound)
                level.playSound(null, x0, y0, z0, "minecraft:item.chorus_fruit.teleport", "players", 1.0F, 1.0F);
                level.playSound(new org.domi.furnace.server.block.PlayerActor(p), at.x(), at.y(), at.z(), "minecraft:item.chorus_fruit.teleport", "players", 1.0F, 1.0F);
                break;
            }
        }
        p.addCooldown(ItemContext.id("minecraft:item", "chorus_fruit"), 20);
    }

    /** LivingEntity.randomTeleport 의 판정: 가로(nx,nz)에서 발밑이 움직임을 막는 블록일 때까지 내려가 상자가 비었고(엔티티·도착 자리 보더 포함) 액체가 없으면 {x, y, z}, 아니면 null. */
    public static double[] randomTeleportTarget(Player p, ChunkLevel level, double nx, double ny, double nz) {
        Pos pos = new Pos((int) Math.floor(nx), (int) Math.floor(ny), (int) Math.floor(nz));
        if (!level.hasChunkAt(pos)) return null;
        double d3 = ny;
        boolean found = false;
        while (!found && pos.y() > level.minBuildHeight()) {
            Pos below = pos.below();
            if (BlockInfo.get().blocksMotion(level.getBlockState(below))) {
                found = true;
            } else {
                d3--;
                pos = below;
            }
        }
        if (!found) return null;
        AABB box = p.boundingBox().move(nx - p.x(), d3 - p.y(), nz - p.z());
        // 바닐라는 teleportTo 뒤 noCollision(this): 플레이어 self 로, 보더·블록 문맥 발 높이는 도착 자리 기준.
        return level.noCollision(p, nx, d3, nz, box) && !level.containsAnyLiquid(box) ? new double[] {nx, d3, nz} : null;
    }

    // ------------------------------------------------------------------ 이름표(NameTagItem.interactLivingEntity)

    /**
     * 이름표(붙인 이름이 있는 것)를 플레이어가 아닌 생물에게: 살아 있으면 이름을 붙이고(몹은 사라지지 않게), 이름표를 하나 쓴다. 크리에이티브는 복사본을 쓰므로 줄지 않는다.
     * 이름이 없거나 플레이어면 넘긴다(false). 이름이 있으면 죽은 대상이어도 소비된 것으로 본다(true — 서버는 CONSUME).
     */
    public static boolean nameTag(Player p, int hand, ItemStack held, LivingEntity target) {
        if (held.isEmpty() || !ItemTools.itemName(held).equals("minecraft:name_tag")) return false;
        String json = ItemTools.customName(held);
        if (json == null) return false;
        if (target instanceof Mob m0 && m0.getLeashHolder() == p) return false;   // Mob.interact: 내가 맨 끈 풀기가 이름표보다 먼저(끈 맺기 lead 는 이름표가 앞선다)
        if (target instanceof Mob && !target.isAlive()) return false;   // Mob.interact: 죽었으면 PASS
        if (target.isAlive()) {
            org.domi.furnace.api.text.Text name;
            try {
                name = org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json);
            } catch (RuntimeException e) {
                return false;   // 읽을 수 없는 이름은 컴포넌트 자체가 만들어질 수 없다
            }
            var named = target.level().gameEvents().playerNameEntity(p, target, name);   // Paper PlayerNameEntityEvent
            if (named == null) return false;
            named.entity().setCustomName(named.name());
            if (named.persistent() && named.entity() instanceof Mob m) m.setPersistenceRequired();
            if (!p.vitals().isCreative()) {
                var inv = p.inventory();
                inv.update(hand == 0 ? inv.heldWindowSlot() : 45, held, held.withCount(held.count() - 1));
            }
        }
        target.level().gameEvent(GameEvent.ENTITY_INTERACT, new Vec3(target.x(), target.y(), target.z()), GameEventContext.of(p));
        return true;
    }

    /**
     * Mob.checkAndHandleImportantInteractions 의 스폰 알(SpawnEggItem.spawnOffspringFromSpawnEgg): 든 알의 종류(EntityTag 의 id, 없으면 알의 기본 종류)가
     * 이 몹과 같으면 같은 종류의 새끼를 이 몹 자리에 낳는다. AgeableMob 은 getBreedOffspring, 그 밖은 같은 종류를 새로 만들어 아기로 바꾼다
     * (아기가 될 수 없는 종류면 아무것도 안 한다). 알의 이름(display.Name)이 새끼 이름이 되고 알이 하나 줄어든다(크리에이티브 제외).
     * 알이 아니거나 종류가 다르거나 새끼가 안 만들어지면 넘긴다(false). 알 종류 판정과 달리 Fox 는 새끼가 주인을 믿는다.
     */
    public static boolean spawnEggOffspring(Player p, int hand, ItemStack held, Mob target) {
        if (held.isEmpty() || !target.isAlive()) return false;
        String name = ItemTools.itemName(held);
        if (!name.endsWith("_spawn_egg")) return false;
        String eggType = EntityStackConfig.eggType(held, "minecraft:" + name.substring("minecraft:".length(), name.length() - "_spawn_egg".length()));
        if (!eggType.equals(target.typeName())) return false;
        ChunkLevel level = target.level();
        Mob baby;
        if (target instanceof AgeableMob am) {
            AgeableMob child = am.getBreedOffspring(level, am);
            if (child != null) child.setBaby(true);
            baby = child;
        } else {
            Entity created = Entities.create(level, eggType);
            baby = created instanceof Mob m ? m : null;
            if (baby != null) baby.setBabyForConversion(true);
        }
        if (baby == null || !baby.isBaby()) return false;
        baby.moveTo(target.x(), target.y(), target.z(), 0.0F, 0.0F);
        level.addFreshEntityWithPassengers(baby.spawnReason("SPAWNER_EGG"));
        if (ItemTools.customName(held) instanceof String json) {
            try {
                baby.setCustomName(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json));
            } catch (RuntimeException ignored) {
                // 읽을 수 없는 이름은 컴포넌트 자체가 만들어질 수 없다
            }
        }
        if (!p.vitals().isCreative()) {
            var inv = p.inventory();
            inv.update(hand == 0 ? inv.heldWindowSlot() : 45, held, held.withCount(held.count() - 1));
        }
        if (target instanceof Fox && baby instanceof Fox bf) bf.addTrustedUuid(p.uuid());   // Fox.onOffspringSpawnedFromEgg: 새끼가 주인을 믿는다
        target.level().gameEvent(GameEvent.ENTITY_INTERACT, new Vec3(target.x(), target.y(), target.z()), GameEventContext.of(p));   // Mob.interact: 소비한 상호작용
        return true;
    }
}
