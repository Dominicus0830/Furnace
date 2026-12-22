// 공개 API EnchantmentBehaviors: 마법부여 id → 건 플러그인과 효과들. 처음 걸 때 서버 입구(EnchantmentHooks)에 끼우고, 다 떼면 뺀다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import org.domi.furnace.api.entity.EquipmentSlot;
import org.domi.furnace.api.item.EnchantmentBehavior;
import org.domi.furnace.api.item.EnchantmentBehaviors;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.EnchantmentHooks;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.item.EnchantTools;
import org.slf4j.LoggerFactory;

final class EnchantmentBehaviorsImpl implements EnchantmentBehaviors, EnchantmentHooks.Handler {
    private record Reg(FurnacePlugin plugin, EnchantmentBehavior behavior) {}

    private final PluginHost host;
    /** 마법부여 id → 건 차례의 불변 목록. */
    private final Map<String, List<Reg>> regs = new ConcurrentHashMap<>();
    /** 틱마다 불리니 예외 경고는 효과마다 한 번만. */
    private final java.util.Set<EnchantmentBehavior> tickFailed = ConcurrentHashMap.newKeySet();

    EnchantmentBehaviorsImpl(PluginHost host) { this.host = host; }

    @Override
    public synchronized void register(FurnacePlugin plugin, String enchantment, EnchantmentBehavior behavior) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(behavior, "behavior");
        String k = key(enchantment);
        List<Reg> list = new ArrayList<>(regs.getOrDefault(k, List.of()));
        list.add(new Reg(plugin, behavior));
        regs.put(k, List.copyOf(list));
        EnchantmentHooks.install(this);
    }

    @Override
    public synchronized boolean unregister(FurnacePlugin plugin, String enchantment) {
        String k = key(enchantment);
        List<Reg> list = regs.get(k);
        if (list == null) return false;
        List<Reg> kept = list.stream().filter(r -> r.plugin() != plugin).toList();
        if (kept.size() == list.size()) return false;
        if (kept.isEmpty()) regs.remove(k);
        else regs.put(k, kept);
        if (regs.isEmpty()) EnchantmentHooks.uninstall(this);
        return true;
    }

    synchronized void removeAll(FurnacePlugin plugin) {
        for (String k : List.copyOf(regs.keySet())) unregister(plugin, k);
    }

    private static String key(String enchantment) {
        Objects.requireNonNull(enchantment, "enchantment");
        return enchantment.indexOf(':') < 0 ? "minecraft:" + enchantment : enchantment;
    }

    /** 스택의 마법부여 중 효과가 걸린 것마다. */
    private void each(ItemStack s, String where, BiConsumer<EnchantmentBehavior, Integer> call, boolean tick) {
        if (s == null || s.isEmpty() || s.patch().isEmpty()) return;
        for (var en : EnchantTools.levels(s, org.domi.furnace.server.item.EnchantTools.ENCHANTMENTS).entrySet()) {
            List<Reg> list = regs.get(en.getKey());
            if (list == null) continue;
            for (Reg r : list) {
                try {
                    call.accept(r.behavior(), en.getValue());
                } catch (RuntimeException | LinkageError e) {
                    if (!tick || tickFailed.add(r.behavior())) {
                        LoggerFactory.getLogger(EnchantmentBehaviorsImpl.class)
                                .warn(Lang.t("plugin.enchantment-behavior-threw", r.plugin().name(), r.behavior().getClass().getName(), where), e);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ 서버 입구

    @Override
    public void attack(org.domi.furnace.server.entity.Player attacker, org.domi.furnace.server.entity.Targetable target, ItemStack weapon) {
        if (weapon == null || weapon.isEmpty() || weapon.patch().isEmpty()) return;
        org.domi.furnace.api.entity.Entity t = target instanceof org.domi.furnace.server.entity.Player tp ? host.player(tp)
                : target instanceof org.domi.furnace.server.entity.Entity e ? EntityHandle.of(host, e) : null;
        if (t == null) return;
        each(weapon, "onAttack", (b, level) -> b.onAttack(host.player(attacker), t, api(weapon), level), false);
    }

    @Override
    public void mine(BlockLevel level, BlockActor actor, Pos pos, int state, ItemStack tool) {
        if (!(actor instanceof PlayerActor pa)) return;
        each(tool, "onMine", (b, lv) -> b.onMine(host.player(pa.player()), host.worldHandle(level.dimension()), new BlockPos(pos.x(), pos.y(), pos.z()),
                ApiConvert.block(state, host.core().world().blockRegistry()), api(tool), lv), false);
    }

    @Override
    public void tick(org.domi.furnace.server.entity.Player p) {
        var inv = p.inventory();
        if (inv == null) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            int index = switch (slot) {
                case MAIN_HAND -> inv.selected();
                case OFF_HAND -> 40;
                case FEET -> 36;
                case LEGS -> 37;
                case CHEST -> 38;
                case HEAD -> 39;
            };
            ItemStack s = inv.get(PlayerInventory.windowSlot(index));
            each(s, "onTick", (b, level) -> b.onTick(host.player(p), slot, api(s), level), true);
        }
    }

    private org.domi.furnace.api.item.ItemStack api(ItemStack s) { return ApiConvert.item(s, host.core().world().itemRegistry()); }
}
