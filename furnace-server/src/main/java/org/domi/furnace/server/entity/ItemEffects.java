// 아이템 사용 효과 몇 가지(바닐라 interactLivingEntity 등): 염소 뿔 악기, 순간이동 자리 찾기, 이름표.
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

    /**
     * getInstrument(stack): instrument 컴포넌트(이름 또는 직접 정의), 없으면 goat_horns 태그의 첫 번째(ponder_goat_horn).
     * 모르는 이름이면 null(FAIL).
     */
    public static Instrument instrumentOf(ItemStack horn) {
        Object c = ItemTools.component(horn, "minecraft:instrument");
        if (c == null) return goatHorn(0);
        if (c instanceof String id) {
            for (int i = 0; i < GOAT_HORNS.length; i++) if (id.equals("minecraft:" + GOAT_HORNS[i] + "_goat_horn")) return goatHorn(i);
            return null;
        }
        if (c instanceof java.util.Map<?, ?> m) {
            Object se = m.get("sound_event");
            String sound = se instanceof String s ? s : se instanceof java.util.Map<?, ?> sm ? String.valueOf(sm.get("sound_id")) : null;
            if (sound == null) return null;
            int dur = m.get("use_duration") instanceof Number n ? (int) Math.floor(n.floatValue() * 20.0F) : 0;   // 초
            float range = m.get("range") instanceof Number n ? n.floatValue() : 0.0F;
            return new Instrument(sound, dur, range);
        }
        return null;
    }

    private static Instrument goatHorn(int i) { return new Instrument("minecraft:item.goat_horn.sound." + i, 140, 256.0F); }

    // ------------------------------------------------------------------ 순간이동 자리(합창 열매 — Consumables 가 쓴다)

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
     * 이름표(custom_name 이 있는 것)를 플레이어가 아닌 생물에게: 살아 있으면 이름을 붙이고(몹은 사라지지 않게), 이름표를 하나 쓴다. 크리에이티브는 복사본을 쓰므로 줄지 않는다.
     * 이름이 없거나 플레이어면 넘긴다(false). 이름이 있으면 죽은 대상이어도 소비된 것으로 본다(true — 서버는 CONSUME).
     */
    public static boolean nameTag(Player p, int hand, ItemStack held, LivingEntity target) {
        if (held.isEmpty() || !ItemTools.itemName(held).equals("minecraft:name_tag")) return false;
        if (!(ItemTools.component(held, "minecraft:custom_name") instanceof String json)) return false;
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
                inv.set(hand == 0 ? inv.heldWindowSlot() : 45, held.withCount(held.count() - 1));
            }
        }
        target.level().gameEvent(GameEvent.ENTITY_INTERACT, new Vec3(target.x(), target.y(), target.z()), GameEventContext.of(p));
        return true;
    }

    /**
     * Mob.checkAndHandleImportantInteractions 의 스폰 알(SpawnEggItem.spawnOffspringFromSpawnEgg): 든 알의 종류(entity_data 의 id, 없으면 알의 기본 종류)가
     * 이 몹과 같으면 같은 종류의 새끼를 이 몹 자리에 낳는다. AgeableMob 은 getBreedOffspring, 그 밖은 같은 종류를 새로 만들어 아기로 바꾼다
     * (아기가 될 수 없는 종류면 아무것도 안 한다). 알의 이름(custom_name)이 새끼 이름이 되고 알이 하나 줄어든다(크리에이티브 제외).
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
        if (ItemTools.component(held, "minecraft:custom_name") instanceof String json) {
            try {
                baby.setCustomName(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json));
            } catch (RuntimeException ignored) {
                // 읽을 수 없는 이름은 컴포넌트 자체가 만들어질 수 없다
            }
        }
        if (!p.vitals().isCreative()) {
            var inv = p.inventory();
            inv.set(hand == 0 ? inv.heldWindowSlot() : 45, held.withCount(held.count() - 1));
        }
        if (target instanceof Fox && baby instanceof Fox bf) bf.addTrustedUuid(p.uuid());   // Fox.onOffspringSpawnedFromEgg: 새끼가 주인을 믿는다
        target.level().gameEvent(GameEvent.ENTITY_INTERACT, new Vec3(target.x(), target.y(), target.z()), GameEventContext.of(p));   // Mob.interact: 소비한 상호작용
        return true;
    }
}
