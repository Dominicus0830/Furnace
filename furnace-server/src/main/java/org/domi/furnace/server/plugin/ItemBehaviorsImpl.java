// 공개 API ItemBehaviors: 키(아이템 종류 또는 사용자 아이템 키) → 건 플러그인과 동작. 처음 걸 때 서버 입구(ItemBehaviorHooks)에 끼우고, 다 떼면 뺀다.
package org.domi.furnace.server.plugin;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.ItemBehaviors;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUsingContext;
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
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.item.ItemTools;
import org.slf4j.LoggerFactory;

final class ItemBehaviorsImpl implements ItemBehaviors, ItemBehaviorHooks.Handler {
    /** 등록 하나. live 는 떼거나 다른 등록이 밀어내면 거짓 — 그 뒤로는 하던 오래 쓰기에서도 이 동작을 부르지 않는다. */
    static final class Reg {
        final FurnacePlugin plugin;
        final ItemBehavior behavior;
        /** inventoryTick 을 고쳐 쓴 동작만 매 틱 부른다(안 고친 것까지 스택을 API 값으로 바꾸지 않게). */
        final boolean ticks;
        volatile boolean live = true;

        Reg(FurnacePlugin plugin, ItemBehavior behavior) {
            this.plugin = plugin;
            this.behavior = behavior;
            this.ticks = overridesTick(behavior);
        }
    }

    private static boolean overridesTick(ItemBehavior b) {
        try {
            return b.getClass().getMethod("inventoryTick", org.domi.furnace.api.entity.Player.class, org.domi.furnace.api.item.ItemStack.class, int.class, boolean.class)
                    .getDeclaringClass() != ItemBehavior.class;
        } catch (NoSuchMethodException | LinkageError e) {
            return true;
        }
    }

    private final PluginHost host;
    private final Map<String, Reg> regs = new ConcurrentHashMap<>();

    ItemBehaviorsImpl(PluginHost host) { this.host = host; }

    @Override
    public synchronized void register(FurnacePlugin plugin, String key, ItemBehavior behavior) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(behavior, "behavior");
        Reg old = regs.put(key(key), new Reg(plugin, behavior));
        if (old != null) old.live = false;
        sync();
    }

    /** 부를 동작(사용자 아이템 종류 포함)이 있으면 서버 입구에 끼우고, 없으면 뺀다. */
    synchronized void sync() {
        if (regs.isEmpty() && host.customItems().isEmpty()) ItemBehaviorHooks.uninstall(this);
        else ItemBehaviorHooks.install(this);
    }

    @Override
    public synchronized boolean unregister(FurnacePlugin plugin, String key) {
        String k = key(key);
        Reg r = regs.get(k);
        if (r == null || r.plugin != plugin) return false;
        regs.remove(k);
        r.live = false;
        sync();
        return true;
    }

    synchronized void removeAll(FurnacePlugin plugin) {
        for (var e : Map.copyOf(regs).entrySet()) if (e.getValue().plugin == plugin) unregister(plugin, e.getKey());
    }

    private static String key(String key) {
        Objects.requireNonNull(key, "key");
        return key.indexOf(':') < 0 ? "minecraft:" + key : key;
    }

    /** 사용자 아이템 키, 없으면 null. */
    static String customKey(ItemStack s) { return org.domi.furnace.server.item.CustomItemLookup.keyOf(s); }

    /** 사용자 아이템 키로 직접 건 동작 → 사용자 아이템 종류(CustomItems)의 동작 → 아이템 종류로 건 동작. */
    ItemBehavior find(ItemStack s) {
        Reg r = findReg(s);
        return r == null ? null : r.behavior;
    }

    private Reg findReg(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        String custom = customKey(s);
        Reg r = custom == null ? null : regs.get(custom);
        if (r == null && custom != null) r = host.customItems().behavior(custom);
        return r != null ? r : regs.get(ItemTools.itemName(s));
    }

    private static void failed(Reg r, String where, Throwable t) {
        LoggerFactory.getLogger(ItemBehaviorsImpl.class).warn(Lang.t("plugin.item-behavior-threw", r.plugin.name(), r.behavior.getClass().getName(), where), t);
    }

    // ------------------------------------------------------------------ 서버 입구

    @Override
    public boolean handles(ItemStack stack) { return findReg(stack) != null; }

    @Override
    public InteractionResult use(BlockLevel level, BlockActor actor, int hand, ItemStack stack, Hit hit) {
        return hit == null ? click(actor, hand, stack, null, "use", ItemBehavior::use) : click(actor, hand, stack, hit, "useOn", ItemBehavior::useOn);
    }

    @Override
    public InteractionResult useOnEntity(BlockLevel level, BlockActor actor, int hand, ItemStack stack, Rider target) {
        org.domi.furnace.api.entity.Entity t = target instanceof org.domi.furnace.server.entity.Player tp ? host.player(tp)
                : EntityHandle.of(host, (org.domi.furnace.server.entity.Entity) target);
        return click(actor, hand, stack, null, "useOnEntity", (b, ctx) -> b.useOnEntity(ctx, t));
    }

    /** 오른쪽 클릭 하나: 처리기 → 바꾼 스택을 손에 → 오래 쓰기 시작 → 결과. */
    private InteractionResult click(BlockActor actor, int hand, ItemStack stack, Hit hit, String where,
                                    BiFunction<ItemBehavior, ItemUseContext, org.domi.furnace.api.item.ItemUseResult> body) {
        Reg reg = findReg(stack);
        if (reg == null || !(actor instanceof PlayerActor pa)) return InteractionResult.PASS;
        var p = pa.player();
        var items = host.core().world().itemRegistry();
        var ctx = new ItemUseContext(host.player(p), host.worldHandle(p.dimension()), ApiConvert.item(stack, items), hand == BlockActor.MAIN_HAND,
                hit == null ? null : new BlockPos(hit.pos().x(), hit.pos().y(), hit.pos().z()), hit == null ? null : BlockFace.values()[hit.face()]);
        org.domi.furnace.api.item.ItemUseResult r;
        try {
            r = body.apply(reg.behavior, ctx);
        } catch (RuntimeException | LinkageError e) {
            failed(reg, where, e);
            return InteractionResult.PASS;
        }
        if (ctx.replacement() != null) actor.setItemInHand(hand, ApiConvert.item(ctx.replacement(), items));
        if (r == null) r = org.domi.furnace.api.item.ItemUseResult.PASS;
        if (ctx.usingTicks() > 0) {
            ItemStack now = actor.itemInHand(hand);
            if (p.usingHand < 0 && findReg(now) == reg) {
                p.startUsingItem(hand, ctx.usingTicks());
                p.itemHold = new HoldImpl(reg, ctx.usingTicks(), now);
            }
            if (r == org.domi.furnace.api.item.ItemUseResult.PASS) r = org.domi.furnace.api.item.ItemUseResult.CONSUME;
        }
        return switch (r) {
            case PASS -> InteractionResult.PASS;
            case SUCCESS -> InteractionResult.SUCCESS_SERVER;   // 클라이언트는 이 결과를 모른다
            case CONSUME -> InteractionResult.CONSUME;
            case FAIL -> InteractionResult.FAIL;
        };
    }

    /** 오래 쓰기 하나. 바닐라 updatingUsingItem 처럼 손의 아이템이 같은 동작의 것인 동안만 이어진다(개수·내구도는 바뀌어도 된다). */
    private final class HoldImpl implements ItemBehaviorHooks.Hold {
        private final Reg reg;
        private final int duration;
        private ItemStack last;

        HoldImpl(Reg reg, int duration, ItemStack stack) {
            this.reg = reg;
            this.duration = duration;
            this.last = stack;
        }

        @Override public int duration() { return duration; }

        @Override
        public void tick(org.domi.furnace.server.entity.Player p, ItemStack now) {
            if (broken(p, now)) return;
            var ctx = call(p, p.usingHand, now, p.usingTicks, "useTick", ItemBehavior::useTick);
            if (p.itemHold != this) return;   // 처리기가 다른 길로 끝냈다
            if (ctx.stopped()) {
                p.itemHold = null;
                p.stopUsingItem();
                return;
            }
            if (--p.usingTicks > 0) return;
            end(p, "finishUsing", ItemBehavior::finishUsing);   // completeUsingItem: finishUsingItem → stopUsingItem
        }

        @Override
        public void release(org.domi.furnace.server.entity.Player p, ItemStack now) {
            if (!broken(p, now)) end(p, "releaseUsing", ItemBehavior::releaseUsing);
        }

        /** 이어 갈 수 없으면 끊고 참. */
        private boolean broken(org.domi.furnace.server.entity.Player p, ItemStack now) {
            if (reg.live && findReg(now) == reg && !p.vitals().isDeadOrDying()) return false;
            p.stopUsingItem();
            return true;
        }

        private void end(org.domi.furnace.server.entity.Player p, String where, BiConsumer<ItemBehavior, ItemUsingContext> body) {
            int hand = p.usingHand, remaining = p.usingTicks;
            p.itemHold = null;   // 끊긴 것이 아니다
            call(p, hand, p.inventory().get(windowSlot(p, hand)), remaining, where, body);
            p.stopUsingItem();
        }

        @Override
        public void cancelled(org.domi.furnace.server.entity.Player p, int hand, int remaining) {
            if (reg.live) call(p, hand, last, remaining, "cancelUsing", ItemBehavior::cancelUsing);
        }

        private ItemUsingContext call(org.domi.furnace.server.entity.Player p, int hand, ItemStack stack, int remaining, String where,
                                      BiConsumer<ItemBehavior, ItemUsingContext> body) {
            var items = host.core().world().itemRegistry();
            var ctx = new ItemUsingContext(host.player(p), host.worldHandle(p.dimension()), ApiConvert.item(stack, items), hand == BlockActor.MAIN_HAND,
                    duration - remaining, remaining);
            try {
                body.accept(reg.behavior, ctx);
            } catch (RuntimeException | LinkageError e) {
                if (!where.equals("useTick") || tickFailed.add(reg.behavior)) failed(reg, where, e);
                return ctx;
            }
            last = stack;
            if (ctx.replacement() != null && !where.equals("cancelUsing")) {
                ItemStack next = ApiConvert.item(ctx.replacement(), items);
                if (p.inventory().replace(windowSlot(p, hand), stack, next)) last = next;   // 그사이 칸이 바뀌었으면 버린다
            }
            return ctx;
        }

        private static int windowSlot(org.domi.furnace.server.entity.Player p, int hand) { return hand == BlockActor.MAIN_HAND ? p.inventory().heldWindowSlot() : 45; }
    }

    @Override
    public void hurtEnemy(org.domi.furnace.server.entity.Player attacker, org.domi.furnace.server.entity.Targetable target, ItemStack weapon) {
        Reg reg = findReg(weapon);
        if (reg == null) return;
        org.domi.furnace.api.entity.Entity t = target instanceof org.domi.furnace.server.entity.Player tp ? host.player(tp)
                : target instanceof org.domi.furnace.server.entity.Entity e ? EntityHandle.of(host, e) : null;
        if (t == null) return;
        try {
            reg.behavior.hurtEnemy(host.player(attacker), t, ApiConvert.item(weapon, host.core().world().itemRegistry()));
        } catch (RuntimeException | LinkageError e) {
            failed(reg, "hurtEnemy", e);
        }
    }

    @Override
    public void mineBlock(BlockLevel level, BlockActor actor, Pos pos, int state, ItemStack tool) {
        Reg reg = findReg(tool);
        if (reg == null || !(actor instanceof PlayerActor pa)) return;
        var world = host.core().world();
        try {
            reg.behavior.mineBlock(host.player(pa.player()), host.worldHandle(level.dimension()), new BlockPos(pos.x(), pos.y(), pos.z()),
                    ApiConvert.block(state, world.blockRegistry()), ApiConvert.item(tool, world.itemRegistry()));
        } catch (RuntimeException | LinkageError e) {
            failed(reg, "mineBlock", e);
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
            Reg reg = findReg(s);
            if (reg == null || !reg.ticks) continue;
            if (api == null) api = host.player(p);
            try {
                reg.behavior.inventoryTick(api, ApiConvert.item(s, host.core().world().itemRegistry()), i, i == selected);
            } catch (RuntimeException | LinkageError e) {
                if (tickFailed.add(reg.behavior)) failed(reg, "inventoryTick", e);
            }
        }
    }
}
