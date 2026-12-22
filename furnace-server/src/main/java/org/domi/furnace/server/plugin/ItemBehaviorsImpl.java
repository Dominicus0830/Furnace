// 공개 API ItemBehaviors: 키(아이템 종류 또는 사용자 아이템 키) → 건 플러그인과 동작. 처음 걸 때 서버 입구(ItemBehaviorHooks)에 끼우고, 다 떼면 뺀다.
package org.domi.furnace.server.plugin;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.ItemBehaviors;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.ItemBehaviorHooks;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.slf4j.LoggerFactory;

final class ItemBehaviorsImpl implements ItemBehaviors, ItemBehaviorHooks.Handler {
    private record Reg(FurnacePlugin plugin, ItemBehavior behavior) {}

    private final PluginHost host;
    private final Map<String, Reg> regs = new ConcurrentHashMap<>();

    ItemBehaviorsImpl(PluginHost host) { this.host = host; }

    @Override
    public synchronized void register(FurnacePlugin plugin, String key, ItemBehavior behavior) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(behavior, "behavior");
        regs.put(key(key), new Reg(plugin, behavior));
        ItemBehaviorHooks.install(this);
    }

    @Override
    public synchronized boolean unregister(FurnacePlugin plugin, String key) {
        String k = key(key);
        Reg r = regs.get(k);
        if (r == null || r.plugin() != plugin) return false;
        regs.remove(k);
        if (regs.isEmpty()) ItemBehaviorHooks.uninstall(this);
        return true;
    }

    synchronized void removeAll(FurnacePlugin plugin) {
        for (var e : Map.copyOf(regs).entrySet()) if (e.getValue().plugin() == plugin) unregister(plugin, e.getKey());
    }

    private static String key(String key) {
        Objects.requireNonNull(key, "key");
        return key.indexOf(':') < 0 ? "minecraft:" + key : key;
    }

    /** 사용자 아이템 키(custom_data.PublicBukkitValues 의 furnace:custom_item), 없으면 null. API 스택으로 바꾸지 않고 서버 값에서 바로 읽는다. */
    static String customKey(ItemStack s) {
        if (s.patch().isEmpty() || !(s.patch().entries().get(ItemSupportImpl.CUSTOM_DATA) instanceof NbtCompound root)) return null;
        return root.tags().get(ItemSupportImpl.PUBLIC_BUKKIT_VALUES) instanceof NbtCompound v && v.tags().get(CUSTOM_ITEM_KEY) instanceof String k ? k : null;
    }

    /** 사용자 아이템 키 쪽이 먼저, 없으면 아이템 종류. */
    ItemBehavior find(ItemStack s) {
        if (s == null || s.isEmpty() || regs.isEmpty()) return null;
        String custom = customKey(s);
        Reg r = custom == null ? null : regs.get(custom);
        if (r == null) r = regs.get(ItemTools.itemName(s));
        return r == null ? null : r.behavior();
    }

    void failed(ItemBehavior b, String where, Throwable t) {
        String owner = regs.values().stream().filter(r -> r.behavior() == b).map(r -> r.plugin().name()).findFirst().orElse("?");
        LoggerFactory.getLogger(ItemBehaviorsImpl.class).warn(Lang.t("plugin.item-behavior-threw", owner, b.getClass().getName(), where), t);
    }

    // ------------------------------------------------------------------ 서버 입구

    @Override
    public boolean handles(ItemStack stack) { return find(stack) != null; }

    @Override
    public InteractionResult use(BlockLevel level, BlockActor actor, int hand, ItemStack stack, Hit hit) {
        ItemBehavior b = find(stack);
        if (b == null || !(actor instanceof PlayerActor pa)) return InteractionResult.PASS;
        var p = pa.player();
        var items = host.core().world().itemRegistry();
        var ctx = new ItemUseContext(host.player(p), host.worldHandle(p.dimension()), ApiConvert.item(stack, items), hand == BlockActor.MAIN_HAND,
                hit == null ? null : new BlockPos(hit.pos().x(), hit.pos().y(), hit.pos().z()), hit == null ? null : BlockFace.values()[hit.face()]);
        org.domi.furnace.api.item.ItemUseResult r;
        try {
            r = hit == null ? b.use(ctx) : b.useOn(ctx);
        } catch (RuntimeException | LinkageError e) {
            failed(b, hit == null ? "use" : "useOn", e);
            return InteractionResult.PASS;
        }
        if (ctx.replacement() != null) actor.setItemInHand(hand, ApiConvert.item(ctx.replacement(), items));
        return switch (r == null ? org.domi.furnace.api.item.ItemUseResult.PASS : r) {
            case PASS -> InteractionResult.PASS;
            case SUCCESS -> InteractionResult.SUCCESS;
            case CONSUME -> InteractionResult.CONSUME;
            case FAIL -> InteractionResult.FAIL;
        };
    }

    @Override
    public void hurtEnemy(org.domi.furnace.server.entity.Player attacker, org.domi.furnace.server.entity.Targetable target, ItemStack weapon) {
        ItemBehavior b = find(weapon);
        if (b == null) return;
        org.domi.furnace.api.entity.Entity t = target instanceof org.domi.furnace.server.entity.Player tp ? host.player(tp)
                : target instanceof org.domi.furnace.server.entity.Entity e ? EntityHandle.of(host, e) : null;
        if (t == null) return;
        try {
            b.hurtEnemy(host.player(attacker), t, ApiConvert.item(weapon, host.core().world().itemRegistry()));
        } catch (RuntimeException | LinkageError e) {
            failed(b, "hurtEnemy", e);
        }
    }

    @Override
    public void mineBlock(BlockLevel level, BlockActor actor, Pos pos, int state, ItemStack tool) {
        ItemBehavior b = find(tool);
        if (b == null || !(actor instanceof PlayerActor pa)) return;
        var world = host.core().world();
        try {
            b.mineBlock(host.player(pa.player()), host.worldHandle(level.dimension()), new BlockPos(pos.x(), pos.y(), pos.z()),
                    ApiConvert.block(state, world.blockRegistry()), ApiConvert.item(tool, world.itemRegistry()));
        } catch (RuntimeException | LinkageError e) {
            failed(b, "mineBlock", e);
        }
    }

    /** 틱마다 불리니 예외 경고는 동작마다 한 번만. */
    private final java.util.Set<ItemBehavior> tickFailed = ConcurrentHashMap.newKeySet();

    @Override
    public void inventoryTick(org.domi.furnace.server.entity.Player p) {
        var inv = p.inventory();
        if (inv == null) return;
        int selected = inv.selected();
        org.domi.furnace.api.entity.Player api = null;
        for (int i = 0; i < PlayerInventoryHandle.SIZE; i++) {
            ItemStack s = inv.get(PlayerInventory.windowSlot(i));
            ItemBehavior b = find(s);
            if (b == null) continue;
            if (api == null) api = host.player(p);
            try {
                b.inventoryTick(api, ApiConvert.item(s, host.core().world().itemRegistry()), i, i == selected);
            } catch (RuntimeException | LinkageError e) {
                if (tickFailed.add(b)) failed(b, "inventoryTick", e);
            }
        }
    }
}
