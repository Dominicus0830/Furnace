// 바닐라 EnchantmentHelper.doPostHurtEffects·doPostDamageEffects 의 서버 로직(가시·살충)과 장비 내구도 깎기(ItemStack.hurtAndBreak).
// 소유권: 때리는 쪽·맞는 쪽을 가진 region 스레드에서만 부른다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.internal.CustomEnchantments;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.protocol.play.EntityEvent;

public final class EnchantEffects {
    private EnchantEffects() {}

    /** 장비 칸 순서(getAllSlots): 주 손, 보조 손, 발, 다리, 가슴, 머리. */
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    /** DamageSource.getWeaponItem: 직접 때린 쪽이 생물(플레이어 포함)이면 주 손 아이템. 아니면 null. */
    public static ItemStack weaponOf(Rider direct) {
        if (direct instanceof Player p) return p.equipment(EquipmentSlot.MAINHAND);
        if (direct instanceof LivingEntity le) return le.getItemBySlot(EquipmentSlot.MAINHAND);
        return null;
    }

    static ItemStack stackIn(Targetable e, EquipmentSlot slot) {
        if (e instanceof Player p) return p.equipment(slot);
        if (e instanceof LivingEntity le) return le.getItemBySlot(slot);
        return ItemStack.EMPTY;
    }

    /** 플레이어 창 칸 번호(5 머리 .. 8 발, 45 왼손, 주 손 = 든 칸). */
    private static int windowSlot(Player p, EquipmentSlot slot) {
        return switch (slot) {
            case MAINHAND -> p.inventory().heldWindowSlot();
            case OFFHAND -> 45;
            case HEAD -> 5;
            case CHEST -> 6;
            case LEGS -> 7;
            case FEET -> 8;
        };
    }

    /** LivingEntity.getEquipmentBreakEvent: 주 손 47, 왼손 48, 머리 49, 가슴 50, 다리 51, 발 52. */
    private static byte breakEvent(EquipmentSlot slot) {
        return (byte) switch (slot) {
            case MAINHAND -> 47;
            case OFFHAND -> 48;
            case HEAD -> 49;
            case CHEST -> 50;
            case LEGS -> 51;
            case FEET -> 52;
        };
    }

    /**
     * ItemStack.hurtAndBreak(amount, owner, onBreak): 내구성 확률로 줄이고(든 쪽 난수) 깎고, 다 닳으면 하나 줄인다.
     * 반환: 새 스택, 부서졌는지는 {@code broke} 로. holder 가 플레이어면 Paper 의 PlayerItemDamageEvent·PlayerItemBreakEvent 를 부른다.
     */
    static ItemStack hurtStack(ChunkLevel level, Object holder, ItemStack stack, int amount, boolean[] broke,
                               org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
        if (!ItemTools.isDamageable(stack)) return stack;
        if (amount > 0) {
            int original = amount;
            if (holder instanceof Targetable t) amount -= org.domi.furnace.server.item.EnchantTools.unbreakingSaves(stack, amount, randomOf(t));
            amount = ItemDamage.fire(level == null ? org.domi.furnace.server.plugin.GameEvents.NONE : level.gameEvents(), holder, stack, amount, original, cause, other);   // Paper PlayerItemDamageEvent
            if (amount <= 0) return stack;
        }
        int newDamage = ItemTools.damage(stack) + amount;
        if (holder instanceof Player p && amount != 0) AdvTriggers.durability(p, stack, newDamage);   // 깎기 전 스택과 새 피해 값(부서져도 정확한 합)
        ItemStack damaged = ItemTools.withDamage(stack, newDamage);
        if (newDamage >= ItemTools.maxDamage(stack)) {
            ItemDamage.broken(level == null ? org.domi.furnace.server.plugin.GameEvents.NONE : level.gameEvents(), holder, damaged);   // Paper PlayerItemBreakEvent
            broke[0] = true;
            return damaged.withCount(damaged.count() - 1);
        }
        return damaged;
    }

    /** API 로 깎는 길: 까닭은 PLUGIN. */
    static ItemStack hurtStack(ChunkLevel level, Object holder, ItemStack stack, int amount, boolean[] broke) {
        return hurtStack(level, holder, stack, amount, broke, org.domi.furnace.api.event.entity.ItemDamageCause.PLUGIN, null);
    }

    /** 장비 칸의 아이템을 깎는다(owner 가 크리에이티브 플레이어면 그대로). 부서지면 칸을 비우고 부서짐 이벤트. */
    static void damageEquipment(ChunkLevel level, Targetable owner, EquipmentSlot slot, ItemStack stack, int amount) {
        damageEquipment(level, owner, slot, stack, amount, org.domi.furnace.api.event.entity.ItemDamageCause.ENCHANTMENT, null);
    }

    static void damageEquipment(ChunkLevel level, Targetable owner, EquipmentSlot slot, ItemStack stack, int amount,
                                org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
        if (owner instanceof Player p && p.vitals().instabuild()) return;   // hasInfiniteMaterials
        boolean[] broke = {false};
        ItemStack result = hurtStack(level, owner, stack, amount, broke, cause, other);
        if (owner instanceof Player p) {
            int ws = windowSlot(p, slot);
            p.inventory().update(ws, stack, result);
            if (broke[0]) {
                var ev = new EntityEvent(p.id(), breakEvent(slot));
                p.send(ev);
                p.vitals().broadcastToTrackers(ev);
            }
        } else if (owner instanceof LivingEntity le) {
            if (le.getItemBySlot(slot).equals(stack)) le.updateItemSlot(slot, result);   // hurtAndBreak: 제자리(이벤트가 칸을 바꿨으면 그대로)
            if (broke[0]) le.broadcastEntityEvent(breakEvent(slot));
        }
    }

    /** Bukkit LivingEntity#damageItemStack(칸): ItemStack.hurtAndBreak(amount, owner, slot). slot 은 바닐라 칸 이름(mainhand·head …). */
    public static void damageSlotByApi(ChunkLevel level, Targetable owner, String slot, int amount) {
        EquipmentSlot at = EquipmentSlot.valueOf(slot.toUpperCase(java.util.Locale.ROOT));
        ItemStack stack = stackIn(owner, at);
        if (!stack.isEmpty()) damageEquipment(level, owner, at, stack, amount);
    }

    /** Bukkit LivingEntity#damageItemStack(아이템): 칸 없이 깎은 결과를 돌려준다(가정: 칸이 없어 부서짐 연출은 보내지 않는다). */
    public static ItemStack damageStackByApi(ChunkLevel level, Targetable owner, ItemStack stack, int amount) {
        if (stack.isEmpty() || owner instanceof Player p && p.vitals().instabuild()) return stack;
        boolean[] broke = {false};
        return hurtStack(level, owner, stack, amount, broke);
    }

    /**
     * doPostHurtEffects(맞은 쪽, 때린 쪽): 맞은 쪽 장비 칸마다 가시를 굴리고, 때린 쪽이 플레이어면 맞은 쪽 주 손을 한 번 더 본다.
     * 가시 하나마다 가시 붙은 방어구 하나를 고르고, 15% × 단계로 맞으면 1~4(10 단계를 넘으면 단계 - 10) 피해를 되돌려준 뒤 고른 방어구를 2 깎는다. 난수는 맞은 쪽 것.
     */
    public static void doPostHurt(ChunkLevel level, Targetable victim, Targetable attacker) {
        if (level == null || attacker == null || !(victim instanceof LivingEntity || victim instanceof Player)) return;
        for (EquipmentSlot slot : SLOTS) thorns(level, victim, attacker, stackIn(victim, slot));
        if (attacker instanceof Player) thorns(level, victim, attacker, stackIn(victim, EquipmentSlot.MAINHAND));
    }

    private static void thorns(ChunkLevel level, Targetable victim, Targetable attacker, ItemStack carrier) {
        var enchantments = carrier.tag().enchantments();
        for (int i = 0; i < enchantments.size(); i++) {
            if ("minecraft:thorns".equals(enchantments.ids()[i])) {
                if (enchantments.levels()[i] > 0) thorns(level, victim, attacker, enchantments.levels()[i]);
            } else if (!CustomEnchantments.all().isEmpty()) {
                var plugin = CustomEnchantments.get(enchantments.ids()[i]);
                if (plugin != null) level.gameEvents().enchantPostHurt(plugin, enchantments.levels()[i], victim, attacker);
            }
        }
    }

    private static void thorns(ChunkLevel level, Targetable victim, Targetable attacker, int lvl) {
        var random = randomOf(victim);
        EquipmentSlot[] worn = new EquipmentSlot[ARMOR.length];
        int n = 0;
        for (EquipmentSlot slot : ARMOR) if (ItemTools.enchantmentLevel(stackIn(victim, slot), "minecraft:thorns") > 0) worn[n++] = slot;
        EquipmentSlot chosen = n == 0 ? null : worn[random.nextInt(n)];
        if (!(random.nextFloat() < 0.15F * lvl)) return;
        hurtByThorns(attacker, victim, lvl > 10 ? lvl - 10 : 1 + random.nextInt(4));
        if (chosen != null) {
            damageEquipment(level, victim, chosen, stackIn(victim, chosen), 2, org.domi.furnace.api.event.entity.ItemDamageCause.ENCHANTMENT, attacker);
        }
    }

    /**
     * doPostDamageEffects(때린 쪽, 맞은 쪽): 때린 쪽이 든 것·입은 것의 살충마다 절지동물에게 느림 IV 를 20 + (0 ~ 10×단계-1) 틱 건다.
     * 때린 쪽이 플레이어면 주 손을 한 번 더 본다. 난수는 때린 쪽 것.
     */
    public static void doPostDamage(ChunkLevel level, Targetable attacker, Targetable victim) {
        if (!(attacker instanceof LivingEntity || attacker instanceof Player)) return;
        for (EquipmentSlot slot : SLOTS) bane(level, attacker, victim, stackIn(attacker, slot));
        if (attacker instanceof Player) bane(level, attacker, victim, stackIn(attacker, EquipmentSlot.MAINHAND));
    }

    private static void bane(ChunkLevel level, Targetable attacker, Targetable victim, ItemStack weapon) {
        LivingEntity le = victim instanceof LivingEntity living && living.getMobType() == MobType.ARTHROPOD ? living : null;
        boolean plugins = level != null && !CustomEnchantments.all().isEmpty();
        if (le == null && !plugins) return;
        var enchantments = weapon.tag().enchantments();
        for (int i = 0; i < enchantments.size(); i++) {
            if (!"minecraft:bane_of_arthropods".equals(enchantments.ids()[i])) {
                var plugin = plugins ? CustomEnchantments.get(enchantments.ids()[i]) : null;
                if (plugin != null) level.gameEvents().enchantPostAttack(plugin, enchantments.levels()[i], attacker, victim);
                continue;
            }
            if (le == null || enchantments.levels()[i] <= 0) continue;
            int ticks = 20 + randomOf(attacker).nextInt(10 * enchantments.levels()[i]);
            le.addEffect(new org.domi.furnace.server.effect.MobEffectInstance(org.domi.furnace.server.effect.MobEffect.SLOWNESS, ticks, 3),
                    org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ATTACK);
        }
    }

    /**
     * 플러그인 마법 부여의 getDamageProtection 합. armor 는 머리·가슴·다리·발 순으로 받고 바닐라 getArmorSlots 순(발부터)으로 묻는다.
     * bypasses_effects·bypasses_enchantments 는 부르는 쪽이 이미 거른다(바닐라와 같은 자리).
     */
    static int pluginProtection(org.domi.furnace.server.plugin.GameEvents events, String damageType, Rider causing, Rider direct, ItemStack... armor) {
        int sum = 0;
        for (int s = armor.length - 1; s >= 0; s--) {
            if (armor[s] == null || armor[s].isEmpty()) continue;
            var enchantments = armor[s].tag().enchantments();
            for (int i = 0; i < enchantments.size(); i++) {
                var plugin = CustomEnchantments.get(enchantments.ids()[i]);
                if (plugin != null) sum += events.enchantProtection(plugin, enchantments.levels()[i], damageType, causing, direct);
            }
        }
        return sum;
    }

    private static org.domi.furnace.server.block.RandomSource randomOf(Targetable t) {
        if (t instanceof Entity e) return e.random();
        return ((Player) t).random();
    }

    /** attacker.hurt(DamageSource(thorns, victim), amount). 원인·직접 엔티티가 모두 가시 주인. */
    private static void hurtByThorns(Targetable attacker, Targetable victim, float amount) {
        Rider owner = victim instanceof Rider r ? r : null;
        if (attacker instanceof Player p) {
            p.vitals().hurt(DamageSource.by(DamageType.byKey("thorns"), owner), amount);
        } else if (attacker instanceof LivingEntity le) {
            le.hurtByVia(Entity.Damage.of(DamageType.byKey("thorns")), amount, victim, victim instanceof Entity ve ? ve : null);
        }
    }
}
