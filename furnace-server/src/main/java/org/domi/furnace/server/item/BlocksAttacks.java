// 바닐라 BlocksAttacks 컴포넌트(1.21.5+): 어떤 아이템이든 이 값이 있으면 들고 막는다. 얼마나 막고 얼마나 닳는지도 여기서 정한다.
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.damage.DamageType;

@VanillaPort("net.minecraft.world.item.component.BlocksAttacks")
public record BlocksAttacks(float blockDelaySeconds, float disableCooldownScale, List<Reduction> reductions,
        float damageThreshold, float damageBase, float damageFactor, String bypassedBy, String blockSound, String disabledSound) {

    /** damage_reductions 한 줄. types 는 저장 모양 그대로(태그·이름·목록), null 이면 모든 피해. */
    public record Reduction(float horizontalBlockingAngle, Object types, float base, float factor) {
        float resolve(String damageType, float damage, double angle) {
            if (angle > (float) (Math.PI / 180.0) * horizontalBlockingAngle) return 0.0F;
            if (types != null && !ItemTools.holderSetContains("minecraft:damage_type", types, damageType)) return 0.0F;
            return clamp(base + factor * damage, damage);
        }
    }

    /** 스택의 minecraft:blocks_attacks. 없으면 null. */
    public static BlocksAttacks of(ItemStack stack) {
        if (!(ItemTools.component(stack, "minecraft:blocks_attacks") instanceof Map<?, ?> m)) return null;
        List<Reduction> list = new ArrayList<>();
        Object reductions = m.get("damage_reductions");
        if (reductions == null) list.add(new Reduction(90.0F, null, 0.0F, 1.0F));
        else for (Object o : (List<?>) reductions) {
            Map<?, ?> r = (Map<?, ?>) o;
            list.add(new Reduction(num(r, "horizontal_blocking_angle", 90.0F), r.get("type"), num(r, "base", 0.0F), num(r, "factor", 0.0F)));
        }
        Map<?, ?> d = m.get("item_damage") instanceof Map<?, ?> x ? x : Map.of();
        Object bypass = m.get("bypassed_by");
        return new BlocksAttacks(num(m, "block_delay_seconds", 0.0F), num(m, "disable_cooldown_scale", 1.0F), list,
                num(d, "threshold", 1.0F), num(d, "base", 0.0F), num(d, "factor", 1.0F),
                bypass == null ? null : bypass.toString().substring(1), sound(m, "block_sound"), sound(m, "disabled_sound"));
    }

    public int blockDelayTicks() { return Math.round(blockDelaySeconds * 20.0F); }

    public boolean bypasses(String damageType) { return bypassedBy != null && DamageType.keyHasTag(damageType, bypassedBy); }

    /** resolveBlockedDamage: 줄마다 더한 값을 0~damage 로 자른다. angle 은 보는 방향과 원인 방향의 수평 각(라디안). */
    public float resolveBlockedDamage(String damageType, float damage, double angle) {
        float sum = 0.0F;
        for (Reduction r : reductions) sum += r.resolve(damageType, damage, angle);
        return clamp(sum, damage);
    }

    /** ItemDamageFunction.apply: 막은 양이 threshold 보다 작으면 닳지 않는다. */
    public int itemDamage(float blocked) {
        return blocked < damageThreshold ? 0 : (int) Math.floor(damageBase + damageFactor * blocked);
    }

    /** 못 쓰게 되는 틱(공격한 무기의 disable_blocking_for_seconds × disable_cooldown_scale). */
    public int disableTicks(float seconds) {
        float s = seconds * disableCooldownScale;
        return s > 0.0F ? Math.round(s * 20.0F) : 0;
    }

    private static float clamp(float v, float max) { return v < 0.0F ? 0.0F : Math.min(v, max); }

    private static float num(Map<?, ?> m, String key, float fallback) { return m.get(key) instanceof Number n ? n.floatValue() : fallback; }

    private static String sound(Map<?, ?> m, String key) {
        Object v = m.get(key);
        if (v instanceof Map<?, ?> direct) v = direct.get("sound_id");
        return v == null ? null : v.toString();
    }
}
