// 발사기 동작 중 엔티티를 건드리는 부분: 장비 입히기(EquipmentDispenseItemBehavior), 안장, 상자 싣기, 털 깎기, 아르마딜로 솔질.
// 앞 칸 상자(new AABB(pos)) 안 엔티티를 바닐라 getEntitiesOfClass 순서로 훑는다 — 플레이어는 엔티티 저장소 밖이라 맨 뒤에.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.Equippable;

public final class DispenserEquip {

    private DispenserEquip() {}

    /** 앞 칸 상자 안의 살아 있는 생물(관전자 제외는 호출 쪽 조건으로). */
    static List<LivingEntity> livingIn(ChunkLevel level, Pos pos) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : level.getEntities(null, box(pos), e -> e instanceof LivingEntity)) out.add((LivingEntity) e);
        return out;
    }

    private static AABB box(Pos pos) { return new AABB(pos.x(), pos.y(), pos.z(), pos.x() + 1.0, pos.y() + 1.0, pos.z() + 1.0); }

    /** 갑옷 대상: 생물 + 플레이어(플레이어는 LivingEntity 가 아니다). */
    static List<Object> wearersIn(ChunkLevel level, Pos pos) {
        List<Object> out = new ArrayList<>(livingIn(level, pos));
        level.forEachPlayerIn(box(pos), out::add);
        return out;
    }

    // ------------------------------------------------------------------ 장비(EquipmentDispenseItemBehavior.dispenseEquipment)

    /** Equippable 의 칸 — 장착 아이템이 아니면 null. */
    public static EquipmentSlot equipableSlot(ItemStack stack) { return Equippable.slotOf(stack); }

    /** canUseSlot: 생물 기본 false, 몹·거치대·플레이어는 몸통 칸만 빼고(거치대는 막힌 칸도 뺀다), 늑대·말·라마는 모두. */
    public static boolean canUseSlot(Object e, EquipmentSlot slot) {
        if (e instanceof Wolf || e instanceof Horse || e instanceof Llama) return true;
        if (e instanceof ArmorStand a && a.isSlotDisabled(slot)) return false;
        if (e instanceof Mob || e instanceof ArmorStand || e instanceof Player) return slot != EquipmentSlot.BODY;
        return false;
    }

    /** getEquipmentSlotForItem: 장착 칸을 쓸 수 있으면 그 칸, 아니면 주 손. */
    static EquipmentSlot slotFor(Object e, ItemStack stack) {
        EquipmentSlot s = equipableSlot(stack);
        return s != null && canUseSlot(e, s) ? s : EquipmentSlot.MAINHAND;
    }

    static ItemStack itemBySlot(Object e, EquipmentSlot slot) {
        return e instanceof Player p ? p.equipment(slot) : ((LivingEntity) e).getItemBySlot(slot);
    }

    /** LivingEntity.canEquipWithDispenser: 살아 있고 관전자가 아니며, 발사기로 입힐 수 있는 장비이고, 그 칸을 쓸 수 있고 입어도 되는 종류이고, 칸이 비었다. */
    static boolean canEquipWithDispenser(Object e, ItemStack stack) {
        boolean alive = e instanceof Player p ? p.isAlive() && !p.isSpectator() : ((LivingEntity) e).isAlive() && !((LivingEntity) e).isSpectator();
        if (!alive) return false;
        Equippable eq = Equippable.of(stack);
        if (eq == null || !eq.dispensable()) return false;
        String type = e instanceof LivingEntity le ? le.type().name() : "minecraft:player";
        return canUseSlot(e, eq.slot()) && eq.canBeEquippedBy(type) && itemBySlot(e, eq.slot()).isEmpty() && canDispenserEquipIntoSlot(e, eq.slot());
    }

    /** canDispenserEquipIntoSlot: 생물 기본 참, 몹은 줍기 가능, 돌고래·여우·판다는 주 손만, 알레이는 거절, 말 무리는 길들었으면 몸통 칸도. */
    private static boolean canDispenserEquipIntoSlot(Object e, EquipmentSlot slot) {
        if (!(e instanceof Mob m)) return true;
        if (e instanceof Allay) return false;
        if (e instanceof Dolphin || e instanceof Fox || e instanceof Panda) return slot == EquipmentSlot.MAINHAND && m.canPickUpLoot();
        return e instanceof AbstractHorse h && slot == EquipmentSlot.BODY && h.isTamed() || m.canPickUpLoot();
    }

    /** setItemSlot + onEquipItem. 플레이어는 인벤토리 칸이라 여기서 직접(빈 칸에 새 장비: 장착 칸이 맞으면 장착 소리, 씨앗은 엔티티 난수). */
    private static void setItemSlot(ChunkLevel level, Object o, EquipmentSlot slot, ItemStack stack) {
        if (o instanceof Player p) {
            var inv = p.inventory();
            int ws = switch (slot) {
                case MAINHAND -> inv.heldWindowSlot();
                case OFFHAND -> 45;
                case HEAD -> 5;
                case CHEST -> 6;
                case LEGS -> 7;
                case FEET -> 8;
                case BODY -> -1;
            };
            if (ws >= 0) inv.set(ws, stack);
            if (p.isSpectator()) return;
            Equippable eq = Equippable.of(stack);
            if (eq != null && eq.slot() == slot) {
                level.playSound(null, p.x(), p.y(), p.z(), eq.equipSound(), "players", 1.0F, 1.0F);
                p.random().nextLong();
            }
            // Player.doesEmitEquipEvent: 방어구 칸만
            if (slot.type() == EquipmentSlot.Type.HUMANOID_ARMOR) equipEvent(level, p.x(), p.y(), p.z(), p, stack);
            return;
        }
        ((LivingEntity) o).setItemSlot(slot, stack);   // 몹·거치대: setItemSlot 안의 onEquipItem 이 소리·게임 이벤트를 낸다
    }

    /** onEquipItem 의 게임 이벤트: 새 것이 장착 아이템이면 EQUIP, 아니면 UNEQUIP(엔티티 위치, 엔티티 출처). */
    public static void equipEvent(ChunkLevel level, double x, double y, double z, Object source, ItemStack now) {
        var ev = equipableSlot(now) != null ? org.domi.furnace.server.world.gameevent.GameEvent.EQUIP : org.domi.furnace.server.world.gameevent.GameEvent.UNEQUIP;
        level.gameEvent(ev, new Vec3(x, y, z), org.domi.furnace.server.world.gameevent.GameEventContext.of(source));
    }

    /**
     * dispenseEquipment: 앞 칸의 입을 수 있는(canEquipWithDispenser) 첫 생물에게 하나를 입힌다. 몹이면 떨굼 확률 2.0·사라지지 않게.
     * 입혔으면 남은 스택, 아니면 null.
     */
    public static ItemStack dispenseEquipment(ChunkLevel level, Pos pos, ItemStack stack) { return dispenseEquipment(level, pos, stack, null, null); }

    /**
     * 갑옷 입히기 이벤트 연결(Paper EquipmentDispenseItemBehavior.dispenseEquipment): gate 는 입을 생물과 한 개 아이템을 받아 처리기가 고친 아이템(취소면 null)을 돌려준다.
     * 취소면 null(호출 쪽이 아이템을 던진다). 아이템이 바뀌면 스택은 줄지 않고, redispatch 가 true 면(바뀐 아이템의 다른 발사 동작이 돌았다) 입히지 않고 끝낸다.
     */
    public static ItemStack dispenseEquipment(ChunkLevel level, Pos pos, ItemStack stack, java.util.function.BiFunction<Object, ItemStack, ItemStack> gate,
                                          java.util.function.Predicate<ItemStack> redispatch) {
        for (Object e : wearersIn(level, pos)) {
            if (!canEquipWithDispenser(e, stack)) continue;
            EquipmentSlot slot = slotFor(e, stack);
            ItemStack one = stack.withCount(1), wear = one;
            boolean shrink = true;
            if (gate != null) {
                wear = gate.apply(e, one);
                if (wear == null) return null;
                if (!wear.equals(one)) {
                    shrink = false;
                    if (redispatch != null && redispatch.test(wear)) return stack;
                }
            }
            setItemSlot(level, e, slot, wear);
            if (e instanceof Mob m) {
                m.setDropChance(slot, 2.0F);
                m.persistenceRequired = true;
            }
            return shrink ? stack.withCount(stack.count() - 1) : stack;
        }
        return null;
    }

    // ------------------------------------------------------------------ 안장·상자

    /** 안장: 살아 있는 Saddleable(말 무리·돼지·스트라이더) 중 안장이 없고 얹을 수 있는 첫째에 하나(소리 분류 blocks). 못 했으면 null. */
    public static ItemStack saddle(ChunkLevel level, Pos pos, ItemStack stack) {
        for (LivingEntity e : livingIn(level, pos)) {
            if (e instanceof AbstractHorse h && !h.isSaddled() && h.isSaddleable()) {
                h.equipSaddle(stack.withCount(1));
                return stack.withCount(stack.count() - 1);
            }
            if (e instanceof Pig p && !p.isSaddled() && p.isAlive() && !p.isBaby()) {
                p.setSaddled(true);
                level.playSound(null, p, "minecraft:entity.pig.saddle", "blocks", 0.5F, 1.0F);
                return stack.withCount(stack.count() - 1);
            }
            if (e instanceof Strider s && !s.isSaddled() && s.isAlive() && !s.isBaby()) {
                s.entityData.set(Strider.DATA_SADDLE_ID, true);
                level.playSound(null, s, "minecraft:entity.strider.saddle", "blocks", 0.5F, 1.0F);
                return stack.withCount(stack.count() - 1);
            }
        }
        return null;
    }

    /** 상자: 살아 있고 상자가 없는 상자 말 무리 중 길들여진 첫째에 싣는다(getSlot(499).set — 소리 없음). 못 했으면 null. */
    public static ItemStack chest(ChunkLevel level, Pos pos, ItemStack stack) {
        for (LivingEntity e : livingIn(level, pos)) {
            if (!(e instanceof AbstractChestedHorse h) || !h.isAlive() || h.hasChest()) continue;
            if (h.isTamed()) {
                h.setChest(true);
                h.createInventory();
                return stack.withCount(stack.count() - 1);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ 가위·솔

    /** 가위: 관전자가 아닌 생물 중 깎을 수 있는 첫째(양·버섯소·눈 골렘·보그드)를 깎는다(소리 분류 blocks). */
    public static boolean shear(ChunkLevel level, Pos dispenser, Pos pos, ItemStack tool) {
        boolean events = level.gameEvents().wantsBlockShear();
        for (LivingEntity e : livingIn(level, pos)) {
            if (e.isSpectator()) continue;
            if (!readyToShear(e)) continue;
            List<ItemStack> drops = null;
            if (events) {
                // Paper: 기본 아이템을 먼저 뽑고 BlockShearEntityEvent 뒤에 깎는다
                drops = level.gameEvents().blockShearEntity(level.dimension(), dispenser, e, tool, defaultDrops(e));
                if (drops == null) continue;
            }
            if (e instanceof Sheep s) s.shear("blocks", drops != null ? drops : s.defaultDrops());
            else if (e instanceof Mooshroom m) m.shear("blocks", drops != null ? drops : m.defaultDrops());
            else if (e instanceof SnowGolem g) g.shear("blocks", drops != null ? drops : g.defaultDrops());
            else if (e instanceof Bogged b) b.shear("blocks", drops != null ? drops : b.defaultDrops());
            level.gameEvent("minecraft:shear", pos, null, -1);
            return true;
        }
        return false;
    }

    private static boolean readyToShear(LivingEntity e) {
        return e instanceof Sheep s && s.readyForShearing() || e instanceof Mooshroom m && m.readyForShearing()
                || e instanceof SnowGolem g && g.readyForShearing() || e instanceof Bogged b && b.readyForShearing();
    }

    private static List<ItemStack> defaultDrops(LivingEntity e) {
        if (e instanceof Sheep s) return s.defaultDrops();
        if (e instanceof Mooshroom m) return m.defaultDrops();
        if (e instanceof SnowGolem g) return g.defaultDrops();
        return ((Bogged) e).defaultDrops();
    }

    /** 솔: 관전자가 아닌 아르마딜로가 있으면 첫째부터 비늘을 턴다. 하나라도 턴 게 있으면 true. 없으면 false, 아르마딜로가 하나도 없으면 null. */
    public static Boolean brush(ChunkLevel level, Pos pos) {
        boolean any = false;
        for (LivingEntity e : livingIn(level, pos)) {
            if (!(e instanceof Armadillo a) || e.isSpectator()) continue;
            any = true;
            if (a.brushOffScute()) return true;
        }
        return any ? Boolean.FALSE : null;
    }
}
