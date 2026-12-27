package org.domi.furnace.compat.nms;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.domi.furnace.api.internal.CustomEnchantment;
import org.domi.furnace.api.internal.CustomEnchantments;
import org.domi.furnace.api.internal.EntityOverrides;
import org.domi.furnace.api.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 플러그인이 NMS 레지스트리에 넣은 마법 부여를 서버에 알린다. 서버는 바닐라처럼 플러그인 객체의 메서드를 물어 정한다. 플러그인 메서드가 던지면
 * 그 마법 부여만 고르지 않고 한 번 경고한다(부여대·전리품 전체가 멈추지 않게).
 */
final class NmsCustomEnchantments implements CustomEnchantment {

    private static final Logger LOG = LoggerFactory.getLogger(NmsCustomEnchantments.class);

    private final String id;
    private final Enchantment value;
    private volatile boolean warned;

    private NmsCustomEnchantments(String id, Enchantment value) {
        this.id = id;
        this.value = value;
    }

    static void publish(ResourceLocation id, Enchantment value) { CustomEnchantments.add(new NmsCustomEnchantments(id.toString(), value)); }

    private <T> T ask(java.util.function.Supplier<T> call, T otherwise) {
        try {
            return call.get();
        } catch (RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                LOG.warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.plugin-enchantment-threw", id), e);
            }
            return otherwise;
        }
    }

    private static ItemStack stack(String item) { return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(item))); }

    @Override public String id() { return id; }

    @Override public int rarity() { return ask(() -> value.getRarity().ordinal(), 0); }

    @Override public int minLevel() { return ask(value::getMinLevel, 1); }

    @Override public int maxLevel() { return ask(value::getMaxLevel, 1); }

    @Override public int minCost(int level) { return ask(() -> value.getMinCost(level), Integer.MAX_VALUE); }

    @Override public int maxCost(int level) { return ask(() -> value.getMaxCost(level), Integer.MIN_VALUE); }

    @Override public boolean treasure() { return ask(value::isTreasureOnly, false); }

    @Override public boolean curse() { return ask(value::isCurse, false); }

    @Override public boolean tradeable() { return ask(value::isTradeable, false); }

    @Override public boolean discoverable() { return ask(value::isDiscoverable, false); }

    @Override public boolean canEnchant(String item) { return ask(() -> value.canEnchant(stack(item)), false); }

    @Override
    public boolean isPrimaryItem(String item) {
        return ask(() -> NmsEnchantments.canEnchant(value.category, BuiltInRegistries.ITEM.get(new ResourceLocation(item))), false);
    }

    @Override
    public boolean compatibleWith(String other) {
        return ask(() -> {
            Enchantment o = NmsEnchantments.find(other);
            return o != null && value.isCompatibleWith(o);
        }, false);
    }

    // ---- 전투 효과: 바닐라 자리에서 플러그인 객체의 같은 메서드를 부른다. 던지면(다른 구역 엔티티를 고치려 한 것 포함) 한 번 경고하고 그 효과만 빠진다.

    @Override
    public float damageBonus(int level, int mobType) {
        return ask(() -> value.getDamageBonus(level, MobTypes.ALL[mobType]), 0.0F);
    }

    @Override
    public int damageProtection(int level, EntityOverrides.Hurt source) {
        return ask(() -> value.getDamageProtection(level, NmsEntityOverrides.sourceOf(source)), 0);
    }

    @Override
    public void postAttack(org.domi.furnace.api.entity.Entity user, org.domi.furnace.api.entity.Entity target, int level) {
        ask(() -> {
            value.doPostAttack((LivingEntity) NmsEntityOverrides.nms(user), NmsEntityOverrides.nms(target), level);
            return null;
        }, null);
    }

    @Override
    public void postHurt(org.domi.furnace.api.entity.Entity user, org.domi.furnace.api.entity.Entity attacker, int level) {
        ask(() -> {
            value.doPostHurt((LivingEntity) NmsEntityOverrides.nms(user), NmsEntityOverrides.nms(attacker), level);
            return null;
        }, null);
    }

    /** 서버 MobType 순서(0 없음 …)의 바닐라 값. 껍데기 MobType 은 컴파일 때 상수가 없어 실행 때 읽는다. */
    private static final class MobTypes {
        static final MobType[] ALL = {of("UNDEFINED"), of("UNDEAD"), of("ARTHROPOD"), of("ILLAGER"), of("WATER")};

        private static MobType of(String name) {
            try {
                return (MobType) MobType.class.getField(name).get(null);
            } catch (ReflectiveOperationException e) {
                throw new LinkageError("net.minecraft.world.entity.MobType." + name, e);
            }
        }
    }

    @Override
    public Text fullName(int level) {
        return ask(() -> net.minecraft.network.chat.Component.furnace(value.getFullname(level)), Text.text(id));
    }
}
