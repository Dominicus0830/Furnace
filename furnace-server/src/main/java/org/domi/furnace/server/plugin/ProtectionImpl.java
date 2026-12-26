// Furnace.protection(): 서버 규칙을 본 뒤 같은 동작의 이벤트를 시험용(Event#markSimulated)으로 내서 답한다. 월드는 아무것도 바꾸지 않는다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.event.block.BlockBreakEvent;
import org.domi.furnace.api.event.block.BlockPlaceEvent;
import org.domi.furnace.api.event.entity.EntityDamageEvent;
import org.domi.furnace.api.event.hanging.HangingBreakEvent;
import org.domi.furnace.api.event.vehicle.VehicleDamageEvent;
import org.domi.furnace.api.protection.Protection;
import org.domi.furnace.api.protection.ProtectionResult;
import org.domi.furnace.api.protection.ProtectionResult.Rule;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.block.BlockBreaking;
import org.domi.furnace.server.block.BlockPlacement;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.Region;

final class ProtectionImpl implements Protection {

    private final PluginHost host;

    ProtectionImpl(PluginHost host) { this.host = host; }

    private static org.domi.furnace.server.entity.Player serverPlayer(Player player) {
        if (player instanceof PlayerHandle h) return h.handle();
        throw new IllegalArgumentException("not an online player of this server: " + player);
    }

    private static ProtectionResult deny(Rule rule) { return new ProtectionResult(rule, null); }

    /** 시험용 이벤트를 내고 답으로 바꾼다. */
    private <E extends Event & Cancellable> ProtectionResult ask(E event) {
        event.markSimulated();
        host.eventsImpl().call(event);
        return event.isCancelled() ? new ProtectionResult(Rule.PLUGIN, event.cancelledBy()) : ProtectionResult.ALLOWED;
    }

    /** 그 칸의 region(이 스레드 소유여야 한다)의 레벨. */
    private ChunkLevel level(String world, BlockPos pos) {
        WorldHandle w = host.worldHandle(world);
        if (w == null) throw new IllegalArgumentException("no such world: " + world);
        Region r = w.loadedOwnedRegion(pos, "Protection");
        if (r == null || r.level() == null) throw new IllegalStateException("the chunk at " + pos + " in " + world + " is not loaded");
        return r.level();
    }

    /** 스폰 보호·월드 보더(부수기·놓기 공통). 막히지 않으면 null. */
    private ProtectionResult area(org.domi.furnace.server.entity.Player p, String world, BlockPos pos, ChunkLevel level) {
        if (pos.y() < level.minBuildHeight() || pos.y() >= level.maxBuildHeight()) return deny(Rule.BUILD_HEIGHT);
        if (host.core().isUnderSpawnProtection(world, pos.x(), pos.z(), p)) return deny(Rule.SPAWN_PROTECTION);
        if (!host.core().mayInteract(p, pos.x(), pos.z())) return deny(Rule.WORLD_BORDER);
        return null;
    }

    private static boolean gameMaster(org.domi.furnace.server.entity.Player p) {
        var inv = p.inventoryHost();
        return p.vitals().instabuild() && inv != null && inv.permissionLevel() >= 2;
    }

    private static org.domi.furnace.server.entity.ItemStack held(org.domi.furnace.server.entity.Player p) {
        return p.inventory().get(p.inventory().heldWindowSlot());
    }

    @Override
    public ProtectionResult canBreak(Player player, String world, BlockPos pos) {
        var p = serverPlayer(player);
        ChunkLevel level = level(world, pos);
        ProtectionResult area = area(p, world, pos, level);
        if (area != null) return area;
        Pos at = new Pos(pos.x(), pos.y(), pos.z());
        int state = level.getBlockState(at);
        if (p.gameMode() == GameMode.SPECTATOR) return deny(Rule.GAME_MODE);
        if (!p.vitals().mayBuild() && !org.domi.furnace.server.block.AdventurePredicate.test(held(p), org.domi.furnace.server.block.AdventurePredicate.CAN_DESTROY, level, at)) return deny(Rule.GAME_MODE);
        if (BlockBreaking.isGameMasterBlock(state) && !gameMaster(p)) return deny(Rule.GAME_MODE);
        String type = ApiConvert.block(state, host.core().world().blockRegistry()).type();
        return ask(new BlockBreakEvent(world, pos, type, player));
    }

    @Override
    public ProtectionResult canPlace(Player player, String world, BlockPos pos, BlockData block, BlockPos against) {
        var p = serverPlayer(player);
        ChunkLevel level = level(world, pos);
        ProtectionResult area = area(p, world, pos, level);
        if (area != null) return area;
        if (p.gameMode() == GameMode.SPECTATOR) return deny(Rule.GAME_MODE);
        var stack = held(p);
        if (!p.vitals().mayBuild() && !org.domi.furnace.server.block.AdventurePredicate.test(stack, org.domi.furnace.server.block.AdventurePredicate.CAN_PLACE_ON, level, new Pos(against.x(), against.y(), against.z()))) {
            return deny(Rule.GAME_MODE);
        }
        BlockData replaced = ApiConvert.block(level.getBlockState(new Pos(pos.x(), pos.y(), pos.z())), host.core().world().blockRegistry());
        return ask(new BlockPlaceEvent(world, pos, block, replaced, against, player, ApiConvert.item(stack, host.core().world().itemRegistry()), true));
    }

    @Override
    public ProtectionResult canAttack(Player player, Entity target) {
        var p = serverPlayer(player);
        if (p.gameMode() == GameMode.SPECTATOR) return deny(Rule.GAME_MODE);
        if (target instanceof PlayerHandle th) return canAttackPlayer(player, p, th);
        if (!(target instanceof EntityHandle eh)) throw new IllegalArgumentException("not an entity of this server: " + target);
        var e = eh.serverEntity();
        if (e == null) return deny(Rule.INVULNERABLE);   // 사라진 개체
        if (!eh.isOwnedByCurrentThread()) {
            throw new ThreadOwnershipException("Protection.canAttack must be called on the region thread that owns the " + eh.type());
        }
        if (e.isRemoved() || !e.isAttackable() || e.isInvulnerable() && !p.vitals().instabuild()) return deny(Rule.INVULNERABLE);
        if (e instanceof org.domi.furnace.server.entity.HangingEntity && !(e instanceof org.domi.furnace.server.entity.ItemFrame f && !f.getItem().isEmpty())) {
            return ask(new HangingBreakEvent(eh, HangingBreakEvent.Cause.ENTITY, player));
        }
        if (e instanceof org.domi.furnace.server.entity.Boat || e instanceof org.domi.furnace.server.entity.AbstractMinecart) {
            return ask(new VehicleDamageEvent(eh, player, 1f));
        }
        return ask(attack(eh, p, player));
    }

    private ProtectionResult canAttackPlayer(Player player, org.domi.furnace.server.entity.Player p, PlayerHandle target) {
        var t = target.handle();
        Region r = t.ownerRegion;
        if (r != null && !r.isOwnerThread()) {
            throw new ThreadOwnershipException("Protection.canAttack must be called on the region thread that owns " + t.name());
        }
        if (t == p || t.gameMode() == GameMode.SPECTATOR || t.gameMode() == GameMode.CREATIVE || !t.isAlive()) return deny(Rule.INVULNERABLE);
        var w = host.core().world(t.dimension());
        boolean pvp = (w == null ? host.core().world() : w).toggles().pvp(host.core().settings().get().pvp);
        if (!pvp) return deny(Rule.PVP);
        if (!t.canHarmPlayer(p, true)) return deny(Rule.TEAM);
        return ask(attack(target, p, player));
    }

    private static EntityDamageEvent attack(Entity target, org.domi.furnace.server.entity.Player p, Player player) {
        return new EntityDamageEvent(target, "minecraft:player_attack", 1f, Causes.damage(p, p), player, player);
    }
}
