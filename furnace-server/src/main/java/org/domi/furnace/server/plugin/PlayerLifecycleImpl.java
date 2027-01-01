// 되살리기·내보내기 다리 구현 — 일은 그 플레이어의 접속(ConnectionHandler)이 한다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.player.PlayerLoginEvent;
import org.domi.furnace.api.event.player.PlayerRespawnEvent;
import org.domi.furnace.api.internal.PlayerLifecycle;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.entity.Entity;

final class PlayerLifecycleImpl implements PlayerLifecycle {

    private final PluginHost host;

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(PlayerLifecycleImpl.class);

    PlayerLifecycleImpl(PluginHost host) { this.host = host; }

    private static org.domi.furnace.server.entity.Player.InventoryHost connection(Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a player of this server: " + player);
        return ph.handle().isDisconnected() ? null : ph.handle().inventoryHost();
    }

    @Override
    public void forgetVisibility(Player viewer, java.util.UUID target) { host.entityViewsImpl().forget(viewer, target); }

    @Override
    public LoginRefusal loginRefusal(java.util.UUID uniqueId, String name, java.net.SocketAddress address) {
        var core = host.core();
        var lists = core.lists();
        if (lists == null) return null;
        int online = 0;
        for (var p : core.world().onlineArray()) if (!p.isDisconnected() && !p.uuid().equals(uniqueId)) online++;
        var r = lists.loginRefusal(address, new org.domi.furnace.server.players.GameProfile(uniqueId, name), online, core.maxPlayers());
        if (r == null) return null;
        var result = switch (r.kind()) {
            case BANNED -> PlayerLoginEvent.Result.KICK_BANNED;
            case WHITELIST -> PlayerLoginEvent.Result.KICK_WHITELIST;
            case FULL -> PlayerLoginEvent.Result.KICK_FULL;
        };
        return new LoginRefusal(result, r.message());
    }

    @Override
    public boolean isEntering(Player player) { return player instanceof PlayerHandle ph && ph.handle().entering(); }

    @Override
    public boolean respawn(Player player, boolean keepAll, String removal, PlayerRespawnEvent.RespawnReason reason, Location at) {
        var c = connection(player);
        if (c == null) return false;
        var to = at == null ? null : host.core().world(at.world());
        if (at != null && to == null) throw new IllegalArgumentException("unknown world " + at.world());
        return c.respawn(keepAll, Entity.RemovalReason.valueOf(removal), reason, to, at);
    }

    @Override
    public void reset(Player player) {
        connection(player);   // 이 서버의 플레이어인가
        var p = ((PlayerHandle) player).handle();
        p.runOnOwner(p::resetForPlugin);
    }

    @Override
    public java.util.concurrent.CompletableFuture<Void> place(Player player) {
        if (!(player instanceof PlayerHandle ph) || !(ph.handle() instanceof org.domi.furnace.server.entity.DrivenPlayer driven) || !driven.isDetached()) {
            throw new IllegalArgumentException("not a detached player made by detachedPlayer: " + player);
        }
        return host.core().placeDriven(driven);
    }

    @Override
    public void drive(Player player, Runnable tick, Hooks hooks) {
        if (!(player instanceof PlayerHandle ph) || !(ph.handle() instanceof org.domi.furnace.server.entity.DrivenPlayer driven)) {
            throw new IllegalArgumentException("not a player made by detachedPlayer: " + player);
        }
        driven.body(tick);
        var hurt = hooks.hurt();
        var knockback = hooks.knockback();
        var die = hooks.die();
        var pushable = hooks.pushable();
        if (hurt != null) driven.hurtHook(hurtHook(driven, hurt));
        if (die != null) {
            driven.dieHook(source -> {
                String key = source.type().key().indexOf(':') < 0 ? "minecraft:" + source.type().key() : source.type().key();
                try {
                    die.die(new org.domi.furnace.api.internal.EntityOverrides.Hurt(key, 0.0F, apiOf(source.causing()), apiOf(source.direct()), null, source));
                } catch (RuntimeException | LinkageError | AssertionError | StackOverflowError e) {   // 플러그인 코드
                    LOG.warn(org.domi.furnace.server.i18n.Lang.t("entity.driven-override-failed", driven.name(), "die"), e);
                }
            });
        }
        var invulnerable = hooks.invulnerableTo();
        if (invulnerable != null) {
            driven.invulnerableHook(source -> {
                String key = source.type().key().indexOf(':') < 0 ? "minecraft:" + source.type().key() : source.type().key();
                return answer(driven, "isInvulnerableTo", () -> invulnerable.test(new org.domi.furnace.api.internal.EntityOverrides.Hurt(
                        key, 0.0F, apiOf(source.causing()), apiOf(source.direct()), null, source)));
            });
        }
        var enemy = hooks.seenAsEnemy();
        var anyone = hooks.seenByAnyone();
        driven.seenHooks(enemy == null ? null : () -> answer(driven, "canBeSeenAsEnemy", enemy),
                anyone == null ? null : () -> answer(driven, "canBeSeenByAnyone", anyone));
        if (pushable != null) driven.pushableHook(() -> answer(driven, "isPushable", pushable));
        if (knockback != null) {
            driven.knockbackHook((strength, dx, dz, attacker, cause) -> {
                try {
                    knockback.knockback(strength, dx, dz, apiOf(attacker), cause);
                } catch (RuntimeException | LinkageError | AssertionError | StackOverflowError e) {   // 플러그인 코드
                    LOG.warn(org.domi.furnace.server.i18n.Lang.t("entity.driven-override-failed", driven.name(), "knockback"), e);
                }
            });
        }
    }

    @Override
    public boolean switchToConfig(Player player, Runnable inConfiguration) {
        var c = connection(player);
        return c != null && c.switchToConfig(inConfiguration);
    }

    @Override
    public boolean isHeld(java.util.UUID uuid) { return host.core().heldConnections().containsKey(uuid); }

    @Override
    public boolean returnToWorld(java.util.UUID uuid) {
        Runnable back = host.core().heldConnections().remove(uuid);
        if (back == null) return false;
        back.run();
        return true;
    }

    @Override
    public Text leave(Player player, Text message, Text why, boolean broadcast) {
        var c = connection(player);
        return c == null ? null : c.leave(message, why, broadcast);
    }

    private org.domi.furnace.server.entity.DrivenPlayer.HurtHook hurtHook(org.domi.furnace.server.entity.DrivenPlayer player,
                                                                           org.domi.furnace.api.internal.EntityOverrides overrides) {
        return (type, amount, causing, direct, position, replay) -> {
            String key = type.key().indexOf(':') < 0 ? "minecraft:" + type.key() : type.key();
            try {
                return overrides.hurt(new org.domi.furnace.api.internal.EntityOverrides.Hurt(key, amount, apiOf(causing), apiOf(direct),
                        position == null ? null : position.clone(), replay));
            } catch (RuntimeException | LinkageError | AssertionError | StackOverflowError e) {   // 플러그인 코드 — 피해를 주던 region 틱은 계속
                LOG.warn(org.domi.furnace.server.i18n.Lang.t("entity.driven-hurt-failed", player.name()), e);
                return false;
            }
        };
    }

    /** 플러그인 판정 재정의 한 번. 던지면 콘솔에 남기고 거짓. */
    private static boolean answer(org.domi.furnace.server.entity.DrivenPlayer player, String method, java.util.function.BooleanSupplier override) {
        try {
            return override.getAsBoolean();
        } catch (RuntimeException | LinkageError | AssertionError | StackOverflowError e) {
            LOG.warn(org.domi.furnace.server.i18n.Lang.t("entity.driven-override-failed", player.name(), method), e);
            return false;
        }
    }

    private org.domi.furnace.api.entity.Entity apiOf(Object who) {
        return who instanceof org.domi.furnace.server.entity.Player p ? host.player(p)
                : who instanceof org.domi.furnace.server.entity.Entity e ? EntityHandle.of(host, e) : null;
    }
}
