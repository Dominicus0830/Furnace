// 바닐라 LivingEntity#activeLocationDependentEnchantments: 위치에 따라 켜진 마법 부여 효과(영혼 가속·차가운 걸음).
// 켜고 끄는 일은 서버가 한다. 이 맵은 엔티티 객체가 드는 진짜 맵이고, 부를 때마다 서버가 켜 둔 효과로 맞춘다. 서버는 속성 효과가 켜져 있는지를
// 달려 있는 수정자로 알기 때문에, 플러그인이 Paper 몸통(EnchantmentHelper.runLocationChangedEffects 등)으로 켜거나 꺼도 어긋나지 않는다.
// 서버가 모르는 마법 부여(플러그인이 직접 돌린 것)의 칸은 건드리지 않는다.
package org.domi.furnace.compat.nms;

import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.ConditionalEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.effects.EnchantmentLocationBasedEffect;

public final class NmsLocationEnchantments {
    private NmsLocationEnchantments() {}

    /** 서버가 켜고 끄는 것(서버 LocationEffects). */
    private static final List<String> SERVER_RUN = List.of("minecraft:soul_speed", "minecraft:frost_walker");

    /** 칸마다 하나인 맵 자리. */
    @SuppressWarnings("unchecked")
    public static Map<Enchantment, Set<EnchantmentLocationBasedEffect>>[] slots() { return new Map[EquipmentSlot.values().length]; }

    /** map(엔티티가 그 칸에 든 맵, 처음이면 null)을 서버 상태로 맞춰 돌려준다. */
    public static Map<Enchantment, Set<EnchantmentLocationBasedEffect>> refresh(LivingEntity self, EquipmentSlot slot, Map<Enchantment, Set<EnchantmentLocationBasedEffect>> map) {
        if (map == null) map = new IdentityHashMap<>(2);
        if (slot != EquipmentSlot.FEET) return map;   // 서버가 돌리는 둘은 신발에만 붙는다
        String active = (String) NmsEntityFields.named(self, "LivingEntity#activeLocationEffects");
        if (map.isEmpty() && active.isEmpty()) return map;
        for (String id : SERVER_RUN) {
            int bits = bits(active, id);
            Enchantment e = NmsEnchantments.holder(id).value();
            Set<EnchantmentLocationBasedEffect> set = map.get(e);
            if (bits == 0 && set == null) continue;
            if (set == null) map.put(e, set = new LinkedHashSet<>());
            int i = 0;
            List<?> effects = e.effects().get(Types.LOCATION_CHANGED);
            for (Object c : effects == null ? List.of() : effects) {
                var effect = (EnchantmentLocationBasedEffect) ((ConditionalEffect<?>) c).effect();
                if ((bits & 1 << i++) != 0) set.add(effect);
                else set.remove(effect);
            }
            if (set.isEmpty()) map.remove(e);
        }
        return map;
    }

    private static int bits(String active, String id) {
        for (String s : active.split(",")) if (s.startsWith(id + " ")) return Integer.parseInt(s.substring(id.length() + 1));
        return 0;
    }

    /** {@code EnchantmentEffectComponents.LOCATION_CHANGED}: 인터페이스 정적 필드라 이름을 못 쓴다({@link NmsEnchantments#effectsCodec} 와 같다). */
    private static final class Types {
        static final DataComponentType<List<?>> LOCATION_CHANGED = find();

        @SuppressWarnings("unchecked")
        private static DataComponentType<List<?>> find() {
            try {
                return (DataComponentType<List<?>>) Class.forName("net.minecraft.world.item.enchantment.EnchantmentEffectComponents", true,
                        NmsLocationEnchantments.class.getClassLoader()).getField("LOCATION_CHANGED").get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("enchantment effect components are not in the shell jar", e);
            }
        }
    }
}
