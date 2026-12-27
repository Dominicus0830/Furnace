// 바닐라 Horse: 털 색 7가지 × 무늬 5가지(변종 정수 하나), 체력·속도·점프가 무작위. 말·당나귀와 번식(말+말=말, 말+당나귀=노새).
// 말 갑옷 4종을 입는다 — 우클릭이나 인벤토리 창의 갑옷 칸(인벤토리 1번). 가슴 칸이 그것을 비추고, 방어 수치는 여기서 임시 수정자로 단다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.horse.Horse")
public class Horse extends AbstractHorse {
    public static final int DATA_ID_TYPE_VARIANT = EntityDataIds.Horse_DATA_ID_TYPE_VARIANT;
    private static final int COLORS = 7, MARKINGS = 5;
    private static final java.util.UUID ARMOR_MODIFIER_UUID = java.util.UUID.fromString("556E1665-8B10-40C8-8F9D-CF9B1667F295");

    public Horse(ChunkLevel level, int id) { super(EntityType.HORSE, level, id); }

    @Override
    protected void randomizeAttributes(org.domi.furnace.server.block.RandomSource r) {
        attributes().get(Attribute.MAX_HEALTH).setBaseValue(a(r::nextInt));
        attributes().get(Attribute.MOVEMENT_SPEED).setBaseValue(c(r::nextDouble));
        attributes().get(Attribute.JUMP_STRENGTH).setBaseValue(b(r::nextDouble));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ID_TYPE_VARIANT, SetEntityData.SERIALIZER_INT, 0);
    }

    private int variant() { return (Integer) entityData.get(DATA_ID_TYPE_VARIANT); }

    private void setVariantRaw(int v) { entityData.set(DATA_ID_TYPE_VARIANT, v); }

    /** Variant.byId·Markings.byId: 목록 밖의 번호는 돌아서 이어진다(저장 값은 그대로 둔다). */
    public int color() { return (variant() & 0xFF) % COLORS; }

    public int markings() { return ((variant() & 0xFF00) >> 8) % MARKINGS; }

    public void setVariantAndMarkings(int color, int marking) { setVariantRaw(color & 0xFF | marking << 8 & 0xFF00); }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", variant());
        if (!inventory[1].isEmpty()) tag.putCompound("ArmorItem", ItemStackNbt.write(inventory[1]));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setVariantRaw(tag.getIntOr0("Variant"));
        if (tag.tags().get("ArmorItem") instanceof NbtCompound c) {
            ItemStack s = ItemStackNbt.read(c);
            if (isArmor(s)) setArmorItem(s);
        }
        updateContainerEquipment();
    }

    /** Horse.updateContainerEquipment: 인벤토리 1번을 가슴 칸에 비추고(떨굼 확률 0) 방어 수치 수정자를 다시 단다. */
    @Override
    protected void updateContainerEquipment() {
        super.updateContainerEquipment();
        ItemStack s = inventory[1];
        setItemSlot(EquipmentSlot.CHEST, s);
        setDropChance(EquipmentSlot.CHEST, 0.0F);
        var armor = attributes().get(Attribute.ARMOR).materialize();
        armor.removeModifier(ARMOR_MODIFIER_UUID);
        int protection = protection(s);
        if (protection != 0) {
            armor.addTransientModifier(new org.domi.furnace.server.attribute.AttributeModifier(ARMOR_MODIFIER_UUID, "Horse armor bonus", protection,
                    org.domi.furnace.server.attribute.AttributeModifier.ADD_VALUE));
        }
    }

    /** HorseArmorItem.getProtection: 말 갑옷이 아니면 0. */
    private static int protection(ItemStack s) {
        if (s.isEmpty()) return 0;
        return switch (org.domi.furnace.server.item.ItemTools.itemName(s)) {
            case "minecraft:leather_horse_armor" -> 3;
            case "minecraft:iron_horse_armor" -> 5;
            case "minecraft:golden_horse_armor" -> 7;
            case "minecraft:diamond_horse_armor" -> 11;
            default -> 0;
        };
    }

    @Override public boolean canWearArmor() { return true; }

    /** isArmor: HorseArmorItem. */
    @Override public boolean isArmor(ItemStack s) { return protection(s) != 0; }

    /** containerChanged: 틱 20 뒤에 다른 말 갑옷으로 바뀌었으면 갑옷 소리. */
    @Override
    protected void containerChanged() {
        ItemStack before = getItemBySlot(EquipmentSlot.CHEST);
        super.containerChanged();
        ItemStack after = getItemBySlot(EquipmentSlot.CHEST);
        if (tickCount > 20 && isArmor(after) && before != after) playSound("entity.horse.armor", 0.5F, 1.0F);
    }

    /** Horse.playGallopSound: 질주 소리에 10분의 1 확률로 숨소리(크기 ×0.6). */
    @Override
    protected void playGallopSound(org.domi.furnace.server.block.BlockSounds.SoundType type) {
        super.playGallopSound(type);
        if (random.nextInt(10) == 0) playSound("minecraft:entity.horse.breathe", type.volume() * 0.6F, type.pitch());
    }

    @Override public String getAmbientSound() { return "entity.horse.ambient"; }

    @Override protected String getDeathSound() { return "entity.horse.death"; }

    @Override protected String getEatingSound() { return "entity.horse.eat"; }

    @Override protected String getHurtSound(Damage source) { return "entity.horse.hurt"; }

    @Override protected String getAngrySound() { return "entity.horse.angry"; }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        boolean sneakingOwner = !isBaby() && isTamed() && p.sneaking();
        if (!isVehicle() && !sneakingOwner && !held.isEmpty()) {
            if (isFood(held)) return fedFood(p, hand, held);
            if (!isTamed()) {
                makeMad();
                return true;
            }
        }
        return super.interact(p, hand, held, region);
    }

    @Override
    public boolean canMate(Animal other) {
        if (other == this) return false;
        return (other instanceof Donkey || other instanceof Horse) && canParent() && ((AbstractHorse) other).canParent();
    }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) {
        if (partner instanceof Donkey) {
            Mule mule = new Mule(level, level.nextEntityId());
            setOffspringAttributes(partner, mule);
            return mule;
        }
        Horse other = (Horse) partner;
        Horse child = new Horse(level, level.nextEntityId());
        int i = random.nextInt(9);
        int color = i < 4 ? color() : i < 8 ? other.color() : random.nextInt(COLORS);
        int j = random.nextInt(5);
        int marking = j < 2 ? markings() : j < 4 ? other.markings() : random.nextInt(MARKINGS);
        child.setVariantAndMarkings(color, marking);
        setOffspringAttributes(partner, child);
        return child;
    }

    public static final class HorseGroupData extends AgeableMob.GroupData {
        public final int variant;

        public HorseGroupData(int variant) {
            super(true);
            this.variant = variant;
        }
    }

    @Override
    public AgeableMob.GroupData finalizeSpawn(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty, AgeableMob.GroupData data) {
        int color;
        if (data instanceof HorseGroupData g) {
            color = g.variant;
        } else {
            color = r.nextInt(COLORS);
            data = new HorseGroupData(color);
        }
        setVariantAndMarkings(color, r.nextInt(MARKINGS));
        return super.finalizeSpawn(r, difficulty, data);
    }
}
