package net.minecraft.world.item.enchantment;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.ItemStack;

/**
 * 마법 부여 종류(Mojang 이름 shim). 1.20.1 의 마법 부여는 데이터가 아니라 코드라, 종류마다 이 클래스를 잇는 바닐라 하위 클래스가 값을 정한다. 하위
 * 클래스와 {@code Enchantments} 는 껍데기의 Paper 몸통이고, 번호와 이름은 {@link org.domi.furnace.compat.nms.NmsEnchantments} 가 서버 목록과 맞춘다.
 */
@org.domi.furnace.compat.nms.NmsInheritable   // 플러그인이 새 마법 부여를 만든다(magnetic) — 등록하지 않으면 서버는 부르지 않는다(Paper 와 같다)
public abstract class Enchantment {

    public final EquipmentSlot[] slots;
    private final Rarity rarity;
    public final EnchantmentCategory category;
    protected String descriptionId;

    protected Enchantment(Rarity rarity, EnchantmentCategory category, EquipmentSlot[] slots) {
        this.rarity = rarity;
        this.category = category;
        this.slots = slots;
    }

    public static Enchantment byId(int id) { return BuiltInRegistries.ENCHANTMENT.byId(id); }

    public Map<EquipmentSlot, ItemStack> getSlotItems(LivingEntity entity) {
        Map<EquipmentSlot, ItemStack> out = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : slots) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty()) out.put(slot, stack);
        }
        return out;
    }

    public Rarity getRarity() { return rarity; }

    public int getMinLevel() { return 1; }

    public int getMaxLevel() { return 1; }

    public int getMinCost(int level) { return 1 + level * 10; }

    public int getMaxCost(int level) { return getMinCost(level) + 5; }

    public int getDamageProtection(int level, DamageSource source) { return 0; }

    public float getDamageBonus(int level, MobType type) { return 0.0F; }

    public final boolean isCompatibleWith(Enchantment other) { return checkCompatibility(other) && other.checkCompatibility(this); }

    protected boolean checkCompatibility(Enchantment other) { return this != other; }

    /** 바닐라 Util.makeDescriptionId("enchantment", 레지스트리 이름). */
    protected String getOrCreateDescriptionId() {
        if (descriptionId == null) {
            ResourceLocation k = BuiltInRegistries.ENCHANTMENT.getKey(this);
            descriptionId = k == null ? "enchantment.unregistered_sadface" : "enchantment." + k.getNamespace() + "." + k.getPath().replace('/', '.');
        }
        return descriptionId;
    }

    public String getDescriptionId() { return getOrCreateDescriptionId(); }

    /** 이름과 단계(최대 단계가 1 인 것의 1 단계는 이름만). 저주는 빨강, 나머지는 회색. */
    public Component getFullname(int level) {
        MutableComponent name = Component.translatable(getDescriptionId()).withStyle(isCurse() ? ChatFormatting.RED : ChatFormatting.GRAY);
        if (level != 1 || getMaxLevel() != 1) name.append(CommonComponents.SPACE).append(Component.translatable("enchantment.level." + level));
        return name;
    }

    public boolean canEnchant(ItemStack stack) { return org.domi.furnace.compat.nms.NmsEnchantments.canEnchant(category, stack.getItem()); }

    public void doPostAttack(LivingEntity user, net.minecraft.world.entity.Entity target, int level) {}

    public void doPostHurt(LivingEntity user, net.minecraft.world.entity.Entity attacker, int level) {}

    public boolean isTreasureOnly() { return false; }

    public boolean isCurse() { return false; }

    public boolean isTradeable() { return true; }

    public boolean isDiscoverable() { return true; }

    /** 희귀도(가중치). */
    public enum Rarity {
        COMMON(10),
        UNCOMMON(5),
        RARE(2),
        VERY_RARE(1);

        private final int weight;

        Rarity(int weight) { this.weight = weight; }

        public int getWeight() { return weight; }
    }
}
