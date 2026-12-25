// 공개 API BlockHooks: 블록 번호 → 건 순서의 걸개. 등록이 생기면 서버 입구(VanillaBlockHooks)에 끼우고, 다 지우면 뺀다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.api.world.BlockHook;
import org.domi.furnace.api.world.BlockHooks;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.VanillaBlockHooks;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.LoggerFactory;

final class BlockHooksImpl implements BlockHooks, VanillaBlockHooks.Handler {

    private record Reg(FurnacePlugin plugin, int block, String key, BlockHook hook) {}

    private final PluginHost host;
    private final List<Reg> regs = new ArrayList<>();
    /** 블록 번호 → 걸개(없으면 null). 등록이 바뀔 때마다 통째로 갈아 끼운다. */
    private volatile Reg[][] byBlock = new Reg[0][];
    /** 틱·디딤처럼 자주 불리니 예외 경고는 걸개마다 한 번만. */
    private final java.util.Set<BlockHook> failed = ConcurrentHashMap.newKeySet();

    BlockHooksImpl(PluginHost host) { this.host = host; }

    @Override
    public synchronized void register(FurnacePlugin plugin, String blockKey, BlockHook hook) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(hook, "hook");
        int block = block(blockKey);
        if (block < 0) throw new IllegalArgumentException("unknown block: " + blockKey);
        Reg next = new Reg(plugin, block, Blocks.get().name(block), hook);
        for (int i = 0; i < regs.size(); i++) {
            Reg r = regs.get(i);
            if (r.plugin() == plugin && r.block() == block) {
                regs.set(i, next);
                rebuild();
                return;
            }
        }
        regs.add(next);
        rebuild();
    }

    @Override
    public synchronized boolean unregister(FurnacePlugin plugin, String blockKey) {
        int block = block(blockKey);
        boolean any = regs.removeIf(r -> r.plugin() == plugin && r.block() == block);
        if (any) rebuild();
        return any;
    }

    synchronized void removeAll(FurnacePlugin plugin) {
        if (regs.removeIf(r -> r.plugin() == plugin)) rebuild();
    }

    private static int block(String key) {
        Objects.requireNonNull(key, "blockKey");
        return Blocks.get().block(key.indexOf(':') < 0 ? "minecraft:" + key : key);
    }

    private void rebuild() {
        Reg[][] t = new Reg[Blocks.get().blockCount()][];
        for (Reg r : regs) {
            Reg[] old = t[r.block()];
            Reg[] next = old == null ? new Reg[1] : java.util.Arrays.copyOf(old, old.length + 1);
            next[next.length - 1] = r;
            t[r.block()] = next;
        }
        byBlock = t;
        if (regs.isEmpty()) VanillaBlockHooks.uninstall(this);
        else VanillaBlockHooks.install(this);
    }

    // ------------------------------------------------------------------ 서버 입구

    private Reg[] at(int state) {
        Reg[][] t = byBlock;
        int b = Blocks.get().blockOf(state);
        return b < t.length ? t[b] : null;
    }

    @Override
    public boolean has(int state) { return at(state) != null; }

    /** 모두 부른다. 하나라도 true 면 true. */
    private boolean any(int state, Predicate<BlockHook> call) {
        Reg[] rs = at(state);
        if (rs == null) return false;
        boolean handled = false;
        for (Reg r : rs) {
            try {
                handled |= call.test(r.hook());
            } catch (RuntimeException | LinkageError e) {
                threw(r, e);
            }
        }
        return handled;
    }

    private void threw(Reg r, Throwable t) {
        if (failed.add(r.hook())) LoggerFactory.getLogger(BlockHooksImpl.class).warn(Lang.t("plugin.block-hook-threw", r.plugin().name(), r.key()), t);
    }

    private BlockData data(int state) { return ApiConvert.block(state, host.core().world().blockRegistry()); }

    private static BlockPos api(Pos p) { return new BlockPos(p.x(), p.y(), p.z()); }

    @Override
    public boolean randomTick(BlockLevel level, Pos pos, int state) {
        return any(state, h -> h.randomTick(host.worldHandle(level.dimension()), api(pos), data(state)));
    }

    @Override
    public boolean scheduledTick(BlockLevel level, Pos pos, int state) {
        return any(state, h -> h.scheduledTick(host.worldHandle(level.dimension()), api(pos), data(state)));
    }

    @Override
    public boolean neighborChanged(BlockLevel level, Pos pos, int state, Pos from) {
        return any(state, h -> h.neighborChanged(host.worldHandle(level.dimension()), api(pos), data(state), api(from)));
    }

    @Override
    public InteractionResult use(BlockLevel level, Pos pos, int state, BlockActor actor, int hand, ItemStack stack, Hit hit) {
        Reg[] rs = at(state);
        if (rs == null || !(actor instanceof PlayerActor pa) || pa.player() == null) return null;
        var items = host.core().world().itemRegistry();
        var ctx = new ItemUseContext(host.player(pa.player()), host.worldHandle(level.dimension()), ApiConvert.item(stack, items),
                hand == BlockActor.MAIN_HAND, api(pos), BlockFace.values()[hit.face()]);
        for (Reg r : rs) {
            ItemUseResult result;
            try {
                result = r.hook().use(data(state), ctx);
            } catch (RuntimeException | LinkageError e) {
                threw(r, e);
                continue;
            }
            if (result == null || result == ItemUseResult.PASS) continue;
            if (ctx.replacement() != null) actor.setItemInHand(hand, ApiConvert.item(ctx.replacement(), items));
            return switch (result) {
                case SUCCESS -> InteractionResult.SUCCESS_SERVER;   // 클라이언트는 이 결과를 모른다
                case CONSUME -> InteractionResult.CONSUME;
                default -> InteractionResult.FAIL;
            };
        }
        if (ctx.replacement() != null) actor.setItemInHand(hand, ApiConvert.item(ctx.replacement(), items));
        return null;
    }

    @Override
    public boolean stepOn(BlockLevel level, Pos pos, int state, org.domi.furnace.server.entity.Entity entity) {
        return any(state, h -> h.stepOn(EntityHandle.of(host, entity), api(pos), data(state)));
    }

    @Override
    public boolean playerStepOn(BlockLevel level, Pos pos, int state, org.domi.furnace.server.entity.Player player) {
        return any(state, h -> h.stepOn(host.player(player), api(pos), data(state)));
    }
}
