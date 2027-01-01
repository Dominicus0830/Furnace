// Bukkit 이벤트 ↔ Furnace 이벤트 짝(1차 24종 + 인벤토리 창·사망). 새 짝을 더할 때는 Bukkit 이벤트 클래스를 org.bukkit.event 아래에 두고 여기에 reg 한 줄을 더한다.
// 원칙: Furnace 이벤트가 알리지 않는 값은 지어내지 않는다 — 읽기는 정직한 기본값(예: TeleportCause.UNKNOWN) 또는 UnsupportedFeature,
// 쓰기는 UnsupportedFeature. 처리기가 바꾼 값은 Furnace 이벤트에 되돌려 쓴다(바뀌지 않았으면 손대지 않아 서식이 깎이지 않는다).
package org.domi.furnace.compat.paper;

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.text.Text;

final class Mappings {

    private Mappings() {}

    static void registerAll() {
        registerPlayer();
        registerWorld();
        registerOther();
        registerInventory();
        PaperEventMappings.register();
        PlayerEntityEventMappings.register();
        EntityEventMappings.register();
        PotionMobMappings.register();
        PlayerRaidMappings.register();
        InventoryResultMappings.register();
        registerEntityInteract();
        registerInteractAndBlocks();
        registerLogin();
        WorldChangeMappings.register();
        BlockWorldMappings.register();
        KnockbackMappings.register();
        ProfileMappings.register();
    }

    private static final java.util.Map<Object, String> FORMAT_BASE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static Player p(org.domi.furnace.api.entity.Player f) { return Compat.player(f); }

    private static boolean sameEntity(org.domi.furnace.api.entity.Entity a, org.domi.furnace.api.entity.Entity b) {
        return a == null ? b == null : b != null && a.uniqueId().equals(b.uniqueId());
    }

    /** Bukkit 기본 채팅 서식(Paper ChatProcessor.DEFAULT_LEGACY_FORMAT). */
    static final String DEFAULT_LEGACY_FORMAT = "<%1$s> %2$s";

    /** 옛 서식으로 만든 Furnace 렌더러 → 그 서식(낡은 동기 PlayerChatEvent 가 이어받는다). */
    private static final java.util.Map<org.domi.furnace.api.event.player.ChatRenderer, String> LEGACY_FORMATS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** 옛 서식을 채팅 이벤트 렌더러로(Paper modernRenderer: 기본 서식이면 기본 렌더러). */
    static void applyLegacyFormat(org.domi.furnace.api.event.player.AsyncChatEvent f, String fmt) {
        if (DEFAULT_LEGACY_FORMAT.equals(fmt)) {
            f.renderer(null);
            return;
        }
        org.domi.furnace.api.event.player.ChatRenderer r =
                (source, name, message, viewer) -> Compat.text(String.format(fmt, p(source).getDisplayName(), Compat.legacy(message)));
        LEGACY_FORMATS.put(r, fmt);
        f.renderer(r);
    }

    /** 지금 채팅 이벤트의 옛 서식: 렌더러가 없으면 기본, 옛 서식으로 만든 것이면 그 서식, 다른 렌더러(Furnace·Paper 플러그인)면 null. */
    static String legacyFormat(org.domi.furnace.api.event.player.AsyncChatEvent f) {
        var r = f.renderer();
        return r == null ? DEFAULT_LEGACY_FORMAT : LEGACY_FORMATS.get(r);
    }

    /** 채팅 받는 사람을 Bukkit Player 로 보이는 변경 가능한 뷰(옛 비동기 이벤트와 같은 것). */
    static Set<Player> chatRecipients(org.domi.furnace.api.event.player.AsyncChatEvent f) { return new MappedPlayers(f::recipients); }

    /** 옛 문자열 내용이 바뀌었을 때만 채팅 내용을 바꾼다(그대로면 원래 글 모양 유지 — Paper readLegacyModifications). */
    static void pushChatMessage(org.domi.furnace.api.event.player.AsyncChatEvent f, String legacy) {
        pushText(legacy, f.message(), t -> f.message(t == null ? Text.empty() : t));
    }

    /** 전달 직전: Furnace 의 현재 문구가 Bukkit 이벤트의 것과 다르면 Bukkit 쪽을 맞춘다. */
    private static void pullText(Text current, String bukkitLegacy, Consumer<String> setter) {
        String cur = Compat.legacy(current);
        if (!Objects.equals(cur, bukkitLegacy)) setter.accept(cur);
    }

    private static void pushText(String newLegacy, Text current, Consumer<Text> setter) {
        if (!Objects.equals(newLegacy, Compat.legacy(current))) setter.accept(Compat.text(newLegacy));
    }

    private static void registerPlayer() {
        // 두 Bukkit 하위 이벤트가 PlayerChannelEvent 의 처리기 목록을 나눠 쓰므로 짝도 하나다. Bukkit 이 받지 않는 이름(MAX_CHANNEL_SIZE 초과)은 건너뛴다.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerChannelEvent.class, org.bukkit.event.player.PlayerChannelEvent.class,
                f -> {
                    String name = CompatMessenger.bukkitName(f.channel());
                    if (name == null) return null;
                    return f.action() == org.domi.furnace.api.event.player.PlayerChannelEvent.Action.REGISTER
                            ? new org.bukkit.event.player.PlayerRegisterChannelEvent(p(f.player()), name)
                            : new org.bukkit.event.player.PlayerUnregisterChannelEvent(p(f.player()), name);
                },
                (f, b) -> {});
        // Paper handleResourcePackResponse: 응답마다(중간 상태 포함). 상태 이름은 바닐라 Action 과 같다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerResourcePackStatusEvent.class, org.bukkit.event.player.PlayerResourcePackStatusEvent.class,
                f -> new org.bukkit.event.player.PlayerResourcePackStatusEvent(p(f.player()), f.id(),
                        org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.valueOf(f.status().name())),
                (f, b) -> {});
        // Paper ServerPlayer.updateOptions: 언어가 바뀌면 새 값을 적용하기 전에
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerLocaleChangeEvent.class, org.bukkit.event.player.PlayerLocaleChangeEvent.class,
                f -> new org.bukkit.event.player.PlayerLocaleChangeEvent(p(f.player()), f.locale()),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerJoinEvent.class, org.bukkit.event.player.PlayerJoinEvent.class,
                f -> new org.bukkit.event.player.PlayerJoinEvent(p(f.player()), Compat.legacy(f.joinMessage())),
                (f, b) -> pushText(b.getJoinMessage(), f.joinMessage(), t -> f.joinMessage(t)),
                (f, b) -> pullText(f.joinMessage(), b.getJoinMessage(), b::setJoinMessage));
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerQuitEvent.class, org.bukkit.event.player.PlayerQuitEvent.class,
                f -> new org.bukkit.event.player.PlayerQuitEvent(p(f.player()), Compat.legacy(f.quitMessage()), quitReason(f.reason())),
                (f, b) -> pushText(b.getQuitMessage(), f.quitMessage(), t -> f.quitMessage(t)),
                (f, b) -> pullText(f.quitMessage(), b.getQuitMessage(), b::setQuitMessage));
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerKickEvent.class, org.bukkit.event.player.PlayerKickEvent.class,
                f -> new org.bukkit.event.player.PlayerKickEvent(p(f.player()), Compat.legacy(f.reason()), defaultLeaveMessage(f.player()),
                        org.bukkit.event.player.PlayerKickEvent.Cause.valueOf(f.cause().name())),
                (f, b) -> {
                    pushText(b.getReason(), f.reason(), t -> f.setReason(t == null ? Text.empty() : t));
                    // Paper 1.21.1: Fix-kick-event-leave-message-not-being-sent — 바뀐 퇴장 문구는 이어지는 PlayerQuitEvent 의 처음 메시지가 된다(null·빈 문자열 = 알림 없음)
                    String lm = b.getLeaveMessage();
                    if (!Objects.equals(lm, defaultLeaveMessage(f.player()))) f.leaveMessage(lm == null || lm.isEmpty() ? null : Compat.text(lm));
                },
                (f, b) -> pullText(f.reason(), b.getReason(), b::setReason));
        EventBridge.reg(org.domi.furnace.api.event.player.AsyncChatEvent.class, org.bukkit.event.player.AsyncPlayerChatEvent.class,
                // Paper 1.21.1: Adventure 패치 ChatProcessor — 받는 사람 집합은 바꿀 수 있고(viewersFromLegacy) 서식의 %1$s 는 Player#getDisplayName()
                f -> new org.bukkit.event.player.AsyncPlayerChatEvent(f.isAsync(), p(f.player()), Compat.legacy(f.message()), new MappedPlayers(f::recipients)),
                (f, b) -> {
                    pushText(b.getMessage(), f.message(), t -> f.message(t == null ? Text.empty() : t));
                    String fmt = b.getFormat();
                    if (!Objects.equals(fmt, FORMAT_BASE.get(b))) applyLegacyFormat(f, fmt);
                }, (f, b) -> {
                    pullText(f.message(), b.getMessage(), b::setMessage);
                    FORMAT_BASE.put(b, b.getFormat());   // 이 전달에서 서식이 바뀌었는지는 이 값과 견준다(다른 처리기가 정한 renderer 를 낡은 서식으로 덮지 않게)
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerMoveEvent.class, org.bukkit.event.player.PlayerMoveEvent.class,
                f -> new org.bukkit.event.player.PlayerMoveEvent(p(f.player()), Compat.location(f.from()), Compat.location(f.to())), (f, b) -> {
                    var to = b.getTo() == null ? null : Compat.location(b.getTo());
                    if (!java.util.Objects.equals(to, f.to())) f.to(to);
                }, (f, b) -> {
                    var cur = Compat.location(f.to());
                    if (!java.util.Objects.equals(cur, b.getTo() == null ? null : Compat.location(b.getTo()))) b.setTo(cur);
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerJumpEvent.class, com.destroystokyo.paper.event.player.PlayerJumpEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerJumpEvent(p(f.player()), Compat.location(f.from()), Compat.location(f.to())),
                (f, b) -> {   // 처리기가 setFrom 으로 바꾼 자리는 취소 때 되돌아갈 곳, setTo 는 값만 저장
                    f.from(Compat.location(b.getFrom()));
                    f.to(Compat.location(b.getTo()));
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerVelocityEvent.class, org.bukkit.event.player.PlayerVelocityEvent.class,
                f -> new org.bukkit.event.player.PlayerVelocityEvent(p(f.player()), new org.bukkit.util.Vector(f.vx(), f.vy(), f.vz())),
                (f, b) -> {
                    var v = b.getVelocity();
                    if (v.getX() != f.vx() || v.getY() != f.vy() || v.getZ() != f.vz()) f.setVelocity(v.getX(), v.getY(), v.getZ());
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerTeleportEvent.class, org.bukkit.event.player.PlayerTeleportEvent.class,
                f -> new org.bukkit.event.player.PlayerTeleportEvent(p(f.player()), Compat.location(f.from()), Compat.location(f.to()), teleportCause(f.cause()), relativeFlagSet(f.relativeFlags())), (f, b) -> {
                    var to = b.getTo() == null ? null : Compat.location(b.getTo());
                    if (!java.util.Objects.equals(to, f.to())) f.to(to);
                }, (f, b) -> {
                    var cur = Compat.location(f.to());
                    if (!java.util.Objects.equals(cur, b.getTo() == null ? null : Compat.location(b.getTo()))) b.setTo(cur);
                });
        // 엔드 관문으로 건너는 플레이어: Paper PlayerTeleportEndGatewayEvent(PlayerTeleportEvent 의 처리기 목록을 같이 쓴다). 취소와 setTo(같은 월드의 좌표·방향, null 은 취소)를 돌려받는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerTeleportEndGatewayEvent.class, com.destroystokyo.paper.event.player.PlayerTeleportEndGatewayEvent.class,
                f -> {
                    var gateway = endGateway(f.from().world(), f.gateway());
                    return gateway == null ? null : new com.destroystokyo.paper.event.player.PlayerTeleportEndGatewayEvent(p(f.player()),
                            Compat.location(f.from()), Compat.location(f.to()), gateway);
                }, (f, b) -> {
                    var to = b.getTo() == null ? null : Compat.location(b.getTo());
                    if (!java.util.Objects.equals(to, f.to())) f.to(to);
                }, (f, b) -> {
                    var cur = Compat.location(f.to());
                    if (!java.util.Objects.equals(cur, b.getTo() == null ? null : Compat.location(b.getTo()))) b.setTo(cur);
                });
        // Paper CraftEntity#teleport: 플레이어가 아닌 엔티티의 텔레포트. 처리기가 to 를 바꾸거나 비우면 Furnace 로 돌려준다(null 은 취소와 같다)
        // 엔드 관문으로 건너는 엔티티는 Paper EntityTeleportEndGatewayEvent(EntityTeleportEvent 의 처리기 목록을 같이 쓴다)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityTeleportEvent.class, org.bukkit.event.entity.EntityTeleportEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    if (e == null) return null;
                    var gateway = f.gateway() == null ? null : endGateway(f.from().world(), f.gateway());
                    return gateway != null
                            ? new com.destroystokyo.paper.event.entity.EntityTeleportEndGatewayEvent(e, Compat.location(f.from()), Compat.location(f.to()), gateway)
                            : new org.bukkit.event.entity.EntityTeleportEvent(e, Compat.location(f.from()), Compat.location(f.to()));
                },
                (f, b) -> {
                    var to = b.getTo() == null ? null : Compat.location(b.getTo());
                    if (!java.util.Objects.equals(to, f.to())) f.to(to);
                }, (f, b) -> {
                    var cur = Compat.location(f.to());
                    if (!java.util.Objects.equals(cur, b.getTo() == null ? null : Compat.location(b.getTo()))) b.setTo(cur);
                });
        // Paper Mob#setTarget(target, reason, fireEvent) 의 EntityTargetLivingEntityEvent: 취소·바꾼 대상(살아 있는 것·null)을 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityTargetEvent.class, org.bukkit.event.entity.EntityTargetEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    if (e == null) return null;
                    var t = f.target() == null ? null : Compat.entity(f.target());
                    return new org.bukkit.event.entity.EntityTargetLivingEntityEvent(e, t instanceof org.bukkit.entity.LivingEntity l ? l : null,
                            org.bukkit.event.entity.EntityTargetEvent.TargetReason.valueOf(f.reason().name()));
                },
                (f, b) -> {
                    var now = b.getTarget() instanceof org.bukkit.craftbukkit.entity.CraftEntity c ? c.furnaceHandle() : null;
                    if (!sameEntity(now, f.target())) f.target(now);
                }, (f, b) -> {
                    if (!sameEntity(b.getTarget() instanceof org.bukkit.craftbukkit.entity.CraftEntity c ? c.furnaceHandle() : null, f.target())) {
                        b.setTarget(f.target() == null ? null : Compat.entity(f.target()));
                    }
                });
        // Paper LivingEntity.heal 의 EntityRegainHealthEvent: 취소와 바꾼 양을 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityRegainHealthEvent.class, org.bukkit.event.entity.EntityRegainHealthEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.EntityRegainHealthEvent(e, f.amount(),
                            f.reason() == null ? null : org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason.valueOf(f.reason().name()), f.fastRegen());
                },
                (f, b) -> { if (Double.compare(b.getAmount(), f.amount()) != 0) f.amount(b.getAmount()); },
                (f, b) -> { if (Double.compare(b.getAmount(), f.amount()) != 0) b.setAmount(f.amount()); });
        // Paper 크리퍼·TNT·불덩이·위더·엔드 수정의 ExplosionPrimeEvent: 취소와 바꾼 세기·불을 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.ExplosionPrimeEvent.class, org.bukkit.event.entity.ExplosionPrimeEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.ExplosionPrimeEvent(e, f.radius(), f.fire());
                },
                (f, b) -> {
                    if (Float.compare(b.getRadius(), f.radius()) != 0) f.radius(b.getRadius());
                    if (b.getFire() != f.fire()) f.fire(b.getFire());
                }, (f, b) -> {
                    if (Float.compare(b.getRadius(), f.radius()) != 0) b.setRadius(f.radius());
                    if (b.getFire() != f.fire()) b.setFire(f.fire());
                });
        // Paper Creeper#thunderHit·CraftCreeper#setPowered 의 CreeperPowerEvent: 취소만 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.CreeperPowerEvent.class, org.bukkit.event.entity.CreeperPowerEvent.class,
                f -> {
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.Creeper c)) return null;
                    var cause = org.bukkit.event.entity.CreeperPowerEvent.PowerCause.valueOf(f.cause().name());
                    return f.lightning() != null && Compat.entity(f.lightning()) instanceof org.bukkit.entity.LightningStrike bolt
                            ? new org.bukkit.event.entity.CreeperPowerEvent(c, bolt, cause) : new org.bukkit.event.entity.CreeperPowerEvent(c, cause);
                }, (f, b) -> {});
        // Paper Creeper#setIgnited 의 CreeperIgniteEvent: 취소와 바꾼 점화 값을 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.CreeperIgniteEvent.class, com.destroystokyo.paper.event.entity.CreeperIgniteEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Creeper c ? new com.destroystokyo.paper.event.entity.CreeperIgniteEvent(c, f.ignited()) : null,
                (f, b) -> { if (b.isIgnited() != f.ignited()) f.ignited(b.isIgnited()); },
                (f, b) -> { if (f.ignited() != b.isIgnited()) b.setIgnited(f.ignited()); });
        // Paper ZombifiedPiglin#startPersistentAngerTimer 의 PigZombieAngerEvent: 취소와 바꾼 화남 시간을 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.PigZombieAngerEvent.class, org.bukkit.event.entity.PigZombieAngerEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.PigZombie z
                        ? new org.bukkit.event.entity.PigZombieAngerEvent(z, f.target() == null ? null : Compat.entity(f.target()), f.newAnger()) : null,
                (f, b) -> { if (b.getNewAnger() != f.newAnger()) f.newAnger(b.getNewAnger()); },
                (f, b) -> { if (f.newAnger() != b.getNewAnger()) b.setNewAnger(f.newAnger()); });
        // Paper EnderDragonPhaseManager#setPhase 의 EnderDragonChangePhaseEvent(취소·새 단계 바꾸기)
        EventBridge.reg(org.domi.furnace.api.event.entity.EnderDragonChangePhaseEvent.class, org.bukkit.event.entity.EnderDragonChangePhaseEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.EnderDragon d
                        ? new org.bukkit.event.entity.EnderDragonChangePhaseEvent(d, org.bukkit.entity.EnderDragon.Phase.values()[f.currentPhase()], org.bukkit.entity.EnderDragon.Phase.values()[f.newPhase()]) : null,
                (f, b) -> { if (b.getNewPhase().ordinal() != f.newPhase()) f.newPhase(b.getNewPhase().ordinal()); },
                (f, b) -> { if (f.newPhase() != b.getNewPhase().ordinal()) b.setNewPhase(org.bukkit.entity.EnderDragon.Phase.values()[f.newPhase()]); });
        // Paper Entity#setPose 의 EntityPoseChangeEvent(취소 없음)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPoseChangeEvent.class, org.bukkit.event.entity.EntityPoseChangeEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.EntityPoseChangeEvent(e, org.bukkit.entity.Pose.values()[f.pose().id()]);
                }, (f, b) -> {});
        // Paper TamableAnimal#setInSittingPose·Fox#setSitting 의 EntityToggleSitEvent: 취소만 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityToggleSitEvent.class, io.papermc.paper.event.entity.EntityToggleSitEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new io.papermc.paper.event.entity.EntityToggleSitEvent(e, f.sitting());
                }, (f, b) -> {});
        // Paper LivingEntity 효과 변경(CraftEventFactory.callEntityPotionEffectChangeEvent)의 EntityPotionEffectEvent: 취소와 덮기(override)를 되돌려 쓴다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.class, org.bukkit.event.entity.EntityPotionEffectEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le
                        ? new org.bukkit.event.entity.EntityPotionEffectEvent(le,
                                f.oldEffect() == null ? null : org.bukkit.craftbukkit.entity.CraftLivingEntity.toBukkit(f.oldEffect()),
                                f.newEffect() == null ? null : org.bukkit.craftbukkit.entity.CraftLivingEntity.toBukkit(f.newEffect()),
                                org.bukkit.event.entity.EntityPotionEffectEvent.Cause.valueOf(f.cause().name()),
                                org.bukkit.event.entity.EntityPotionEffectEvent.Action.valueOf(f.action().name()), f.override())
                        : null,
                (f, b) -> { if (b.isOverride() != f.override()) f.override(b.isOverride()); },
                (f, b) -> { if (f.override() != b.isOverride()) b.setOverride(f.override()); });
        // Paper Entity#setRemoved(이유, 원인) 의 EntityRemoveEvent: 알림만(취소 없음)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityRemoveEvent.class, org.bukkit.event.entity.EntityRemoveEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.EntityRemoveEvent(e, org.bukkit.event.entity.EntityRemoveEvent.Cause.valueOf(f.cause().name()));
                }, (f, b) -> {});
        // Paper Entity#changeDimension 의 EntityPortalExitEvent: 도착 위치·도착 속도(after)를 되돌려 쓴다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPortalExitEvent.class, org.bukkit.event.entity.EntityPortalExitEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.EntityPortalExitEvent(e, Compat.location(f.from()),
                            f.to() == null ? null : Compat.location(f.to()), vector(f.before()), vector(f.after()));
                },
                (f, b) -> {
                    var to = b.getTo() == null ? null : Compat.location(b.getTo());
                    if (!java.util.Objects.equals(to, f.to())) f.to(to);
                    var after = b.getAfter();
                    if (!after.equals(vector(f.after()))) f.after(new org.domi.furnace.api.math.Vector3d(after.getX(), after.getY(), after.getZ()));
                }, (f, b) -> {
                    var cur = f.to();
                    if (!java.util.Objects.equals(cur, b.getTo() == null ? null : Compat.location(b.getTo()))) b.setTo(cur == null ? null : Compat.location(cur));
                    var after = vector(f.after());
                    if (!after.equals(b.getAfter())) b.setAfter(after);
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerRespawnEvent.class, org.bukkit.event.player.PlayerRespawnEvent.class,
                f -> {
                    var flags = com.google.common.collect.ImmutableSet.<org.bukkit.event.player.PlayerRespawnEvent.RespawnFlag>builder();
                    if (f.reason() == org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason.END_PORTAL) {
                        flags.add(org.bukkit.event.player.PlayerRespawnEvent.RespawnFlag.END_PORTAL);
                    }
                    return new org.bukkit.event.player.PlayerRespawnEvent(p(f.player()), Compat.location(f.respawnLocation()), f.isBedSpawn(), f.isAnchorSpawn(), f.isMissingRespawnBlock(),
                            org.bukkit.event.player.PlayerRespawnEvent.RespawnReason.valueOf(f.reason().name()), flags);
                },
                (f, b) -> {
                    var loc = Compat.location(b.getRespawnLocation());
                    if (!loc.equals(f.respawnLocation())) f.respawnLocation(loc);
                }, (f, b) -> {
                    var cur = Compat.location(f.respawnLocation());
                    if (cur != null && !Compat.location(b.getRespawnLocation()).equals(f.respawnLocation())) b.setRespawnLocation(cur);
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerChangedWorldEvent.class, org.bukkit.event.player.PlayerChangedWorldEvent.class,
                f -> {
                    var from = Compat.world(f.from());
                    return from == null ? null : new org.bukkit.event.player.PlayerChangedWorldEvent(p(f.player()), from);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerShowEntityEvent.class, org.bukkit.event.player.PlayerShowEntityEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.player.PlayerShowEntityEvent(p(f.player()), e);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerHideEntityEvent.class, org.bukkit.event.player.PlayerHideEntityEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.player.PlayerHideEntityEvent(p(f.player()), e);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.class, org.bukkit.event.player.PlayerGameModeChangeEvent.class,
                f -> org.domi.furnace.compat.nms.NmsGameModes.event(p(f.player()), GameMode.valueOf(f.newGameMode().name()),
                        org.bukkit.event.player.PlayerGameModeChangeEvent.Cause.valueOf(f.cause().name()), AdventureBridge.component(f.cancelMessage())),
                (f, b) -> {
                    var message = AdventureBridge.text(b.cancelMessage());
                    if (!Objects.equals(message, f.cancelMessage())) f.setCancelMessage(message);
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerToggleSneakEvent.class, org.bukkit.event.player.PlayerToggleSneakEvent.class,
                f -> new org.bukkit.event.player.PlayerToggleSneakEvent(p(f.player()), f.isSneaking()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerInputEvent.class, org.bukkit.event.player.PlayerInputEvent.class,
                f -> new org.bukkit.event.player.PlayerInputEvent(p(f.player()), new org.bukkit.craftbukkit.CraftInput(f.keys())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerToggleSprintEvent.class, org.bukkit.event.player.PlayerToggleSprintEvent.class,
                f -> new org.bukkit.event.player.PlayerToggleSprintEvent(p(f.player()), f.isSprinting()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerToggleFlightEvent.class, org.bukkit.event.player.PlayerToggleFlightEvent.class,
                f -> new org.bukkit.event.player.PlayerToggleFlightEvent(p(f.player()), f.isFlying()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerCommandPreprocessEvent.class, org.bukkit.event.player.PlayerCommandPreprocessEvent.class,
                f -> f instanceof org.domi.furnace.api.event.player.PlayerSignCommandPreprocessEvent sign   // 표지판 클릭 명령 — Paper 처럼 같은 처리기에 하위 이벤트로 온다
                        ? new io.papermc.paper.event.player.PlayerSignCommandPreprocessEvent(p(f.player()), f.message(),
                                new java.util.HashSet<>(org.bukkit.Bukkit.getOnlinePlayers()),
                                Compat.block(sign.world(), sign.pos()).getState() instanceof org.bukkit.block.Sign s ? s : null,
                                sign.front() ? org.bukkit.block.sign.Side.FRONT : org.bukkit.block.sign.Side.BACK)
                        : new org.bukkit.event.player.PlayerCommandPreprocessEvent(p(f.player()), f.message()),
                (f, b) -> {
                    if (!b.getMessage().equals(f.message())) f.message(b.getMessage());
                }, (f, b) -> {
                    if (!b.getMessage().equals(f.message())) b.setMessage(f.message());
                });
        // 리스폰 지점 바뀜(Paper ServerPlayer.setRespawnPosition): Bukkit PlayerSpawnChangeEvent 가 다 돈 뒤 Paper PlayerSetSpawnEvent — 서버가 두 이벤트를 차례로 낸다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerSpawnChangeEvent.class, org.bukkit.event.player.PlayerSpawnChangeEvent.class,
                f -> new org.bukkit.event.player.PlayerSpawnChangeEvent(p(f.player()), Compat.location(f.newSpawn()), f.isForced(),
                        org.bukkit.event.player.PlayerSpawnChangeEvent.Cause.valueOf(f.cause().name())),
                (f, b) -> {
                    var l = spawnLocation(b.getNewSpawn(), f.newSpawn());
                    if (!java.util.Objects.equals(l, f.newSpawn())) f.setNewSpawn(l);
                    if (b.isForced() != f.isForced()) f.setForced(b.isForced());
                }, (f, b) -> {
                    if (!java.util.Objects.equals(spawnLocation(b.getNewSpawn(), f.newSpawn()), f.newSpawn())) b.setNewSpawn(Compat.location(f.newSpawn()));
                    if (b.isForced() != f.isForced()) b.setForced(f.isForced());
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerSetSpawnEvent.class, com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerSetSpawnEvent(p(f.player()),
                        com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.Cause.valueOf(f.cause().name()), Compat.location(f.location()), f.isForced(),
                        f.notifyPlayer(), f.notification() == null ? null : AdventureBridge.component(f.notification())),
                (f, b) -> {
                    var l = spawnLocation(b.getLocation(), f.location());
                    if (!java.util.Objects.equals(l, f.location())) f.setLocation(l);
                    if (b.isForced() != f.isForced()) f.setForced(b.isForced());
                    if (b.willNotifyPlayer() != f.notifyPlayer()) f.setNotifyPlayer(b.willNotifyPlayer());
                    var n = b.getNotification() == null ? null : AdventureBridge.text(b.getNotification());
                    if (!java.util.Objects.equals(n, f.notification())) f.setNotification(n);
                }, (f, b) -> {
                    if (!java.util.Objects.equals(spawnLocation(b.getLocation(), f.location()), f.location())) b.setLocation(Compat.location(f.location()));
                    if (b.isForced() != f.isForced()) b.setForced(f.isForced());
                    if (b.willNotifyPlayer() != f.notifyPlayer()) b.setNotifyPlayer(f.notifyPlayer());
                    var n = b.getNotification() == null ? null : AdventureBridge.text(b.getNotification());
                    if (!java.util.Objects.equals(n, f.notification())) b.setNotification(f.notification() == null ? null : AdventureBridge.component(f.notification()));
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerLevelChangeEvent.class, org.bukkit.event.player.PlayerLevelChangeEvent.class,
                f -> new org.bukkit.event.player.PlayerLevelChangeEvent(p(f.player()), f.oldLevel(), f.newLevel()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerStartSpectatingEntityEvent.class, com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent(p(f.player()), Compat.entity(f.current()), Compat.entity(f.target())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerStopSpectatingEntityEvent.class, com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent(p(f.player()), Compat.entity(f.target())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent.class, org.bukkit.event.player.PlayerExpCooldownChangeEvent.class,
                f -> new org.bukkit.event.player.PlayerExpCooldownChangeEvent(p(f.player()), f.newCooldown(), org.bukkit.event.player.PlayerExpCooldownChangeEvent.ChangeReason.valueOf(f.reason().name())),
                (f, b) -> {
                    if (b.getNewCooldown() != f.newCooldown()) f.setNewCooldown(b.getNewCooldown());
                }, (f, b) -> {
                    if (b.getNewCooldown() != f.newCooldown()) b.setNewCooldown(f.newCooldown());
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerItemMendEvent.class, org.bukkit.event.player.PlayerItemMendEvent.class,
                f -> new org.bukkit.event.player.PlayerItemMendEvent(p(f.player()), CompatItems.copyOf(f.item()),
                        org.bukkit.inventory.EquipmentSlot.values()[f.slot().ordinal()],
                        (org.bukkit.entity.ExperienceOrb) Compat.entity(f.orb()), f.repairAmount(), f.consumedExperience()),
                (f, b) -> {
                    var e = (org.bukkit.event.player.PlayerItemMendEvent) b;
                    if (e.getRepairAmount() != f.repairAmount()) f.setRepairAmount(e.getRepairAmount());
                }, (f, b) -> {
                    var e = (org.bukkit.event.player.PlayerItemMendEvent) b;
                    if (e.getRepairAmount() != f.repairAmount()) e.setRepairAmount(f.repairAmount());
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerEditBookEvent.class, org.bukkit.event.player.PlayerEditBookEvent.class,
                f -> {
                    var factory = org.bukkit.Bukkit.getItemFactory();
                    var previous = (org.bukkit.inventory.meta.BookMeta) factory.getItemMeta(org.bukkit.Material.WRITABLE_BOOK);
                    previous.setPages(f.previousPages());
                    org.bukkit.inventory.meta.BookMeta now;
                    if (f.isSigning()) {
                        now = (org.bukkit.inventory.meta.BookMeta) factory.getItemMeta(org.bukkit.Material.WRITTEN_BOOK);
                        now.setTitle(f.title());
                        now.setAuthor(f.player().name());
                        var texts = new java.util.ArrayList<net.kyori.adventure.text.Component>();
                        for (String page : f.pages()) texts.add(net.kyori.adventure.text.Component.text(page));
                        now.pages(texts);
                    } else {
                        now = (org.bukkit.inventory.meta.BookMeta) factory.getItemMeta(org.bukkit.Material.WRITABLE_BOOK);
                        now.setPages(f.pages());
                    }
                    int slot = f.slot() >= 0 && f.slot() <= 8 ? f.slot() : -1;
                    return new org.bukkit.event.player.PlayerEditBookEvent(p(f.player()), slot, previous, now, f.isSigning());
                },
                (f, b) -> {
                    var e = (org.bukkit.event.player.PlayerEditBookEvent) b;
                    var meta = e.getNewBookMeta();
                    if (e.isSigning()) {
                        f.setTitle(meta.hasTitle() ? meta.getTitle() : "");
                        f.setAuthor(meta.hasAuthor() ? meta.getAuthor() : null);
                        var texts = new java.util.ArrayList<org.domi.furnace.api.text.Text>();
                        for (var page : meta.pages()) texts.add(AdventureBridge.text(page));
                        f.setPageTexts(texts);
                        f.setPages(meta.hasPages() ? meta.getPages() : java.util.List.of());
                    } else {
                        f.setTitle(null);
                        f.setPageTexts(null);
                        f.setPages(meta.hasPages() ? meta.getPages() : java.util.List.of());
                    }
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerExpChangeEvent.class, org.bukkit.event.player.PlayerExpChangeEvent.class,
                f -> new org.bukkit.event.player.PlayerExpChangeEvent(p(f.player()), f.amount()),
                (f, b) -> {
                    if (b.getAmount() != f.amount()) f.setAmount(b.getAmount());
                }, (f, b) -> {
                    if (b.getAmount() != f.amount()) b.setAmount(f.amount());
                });
    }

    /** 리스폰 지점 Bukkit 위치 → Furnace 위치. 월드가 없으면 Paper 처럼 원래 차원에 그 좌표. null 이면 null. */
    private static org.domi.furnace.api.world.Location spawnLocation(org.bukkit.Location b, org.domi.furnace.api.world.Location before) {
        if (b == null) return null;
        if (b.getWorld() != null) return Compat.location(b);
        String dim = before != null ? before.world() : "minecraft:overworld";
        return new org.domi.furnace.api.world.Location(dim, b.getX(), b.getY(), b.getZ(), b.getYaw(), b.getPitch());
    }

    private static void registerWorld() {
        EventBridge.reg(org.domi.furnace.api.event.block.BlockBreakEvent.class, org.bukkit.event.block.BlockBreakEvent.class,
                f -> {
                    if (f.player() == null) return null;
                    var b = new org.bukkit.event.block.BlockBreakEvent(Compat.block(f.world(), f.pos()), p(f.player()));
                    b.setDropItems(f.dropItems());
                    b.setExpToDrop(f.expToDrop());
                    return b;
                }, (f, b) -> {
                    f.setDropItems(b.isDropItems());
                    f.setExpToDrop(b.getExpToDrop());
                });
        // Paper handleBlockDropItemEvent: 부순 블록의 드롭이 정해진 뒤 월드에 넣기 전. 목록에서 빼면 떨어지지 않고, 취소하면 아무것도 안 떨어진다.
        EventBridge.reg(org.domi.furnace.api.event.block.BlockDropItemEvent.class, org.bukkit.event.block.BlockDropItemEvent.class,
                f -> {
                    var items = new java.util.ArrayList<org.bukkit.entity.Item>(f.items().size());
                    for (var h : f.items()) if (Compat.entity(h) instanceof org.bukkit.entity.Item item) items.add(item);
                    return new org.bukkit.event.block.BlockDropItemEvent(Compat.block(f.world(), f.pos()),
                            new org.bukkit.craftbukkit.block.CraftBlockState(f.world(), f.pos(), CompatBlockData.of(f.oldData())), p(f.player()), items);
                },
                (f, b) -> {
                    var keep = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(b.getItems().size());
                    for (var it : b.getItems()) if (it instanceof org.bukkit.craftbukkit.entity.CraftEntity ce) keep.add(ce.furnaceHandle());
                    f.items().clear();
                    f.items().addAll(keep);
                });
        // Paper LootTable.fillInventory 의 LootGenerateEvent: 표를 굴린 뒤 칸에 나누기 전. 취소하면 채우지 않고, setLoot 로 바꾼 목록이 칸에 나뉜다.
        EventBridge.reg(org.domi.furnace.api.event.world.LootGenerateEvent.class, org.bukkit.event.world.LootGenerateEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    if (world == null) return null;
                    var entity = f.entity() == null ? null : Compat.entity(f.entity());
                    org.bukkit.inventory.InventoryHolder holder = null;
                    if (f.holderToken() instanceof java.util.function.Supplier<?> sup) {
                        holder = (org.bukkit.inventory.InventoryHolder) sup.get();
                    } else if (f.containerBlock() != null) {
                        holder = Compat.block(f.world(), f.containerBlock()).getState() instanceof org.bukkit.inventory.InventoryHolder ih ? ih : null;
                    } else if (f.containerEntity() != null) {
                        holder = Compat.entity(f.containerEntity()) instanceof org.bukkit.inventory.InventoryHolder ih ? ih : null;
                    }
                    // 바닐라 CraftLootTable.convertContext(NMS): 위치는 origin, 없으면 this_entity 위치
                    org.bukkit.Location where = f.origin() != null ? new org.bukkit.Location(world, f.origin()[0], f.origin()[1], f.origin()[2])
                            : entity != null ? entity.getLocation() : null;
                    if (where == null) return null;
                    var ctx = new org.bukkit.loot.LootContext.Builder(where);
                    if (f.killer() != null && Compat.entity(f.killer()) instanceof org.bukkit.entity.HumanEntity he) ctx.killer(he);
                    if (f.lootedEntity() != null) ctx.lootedEntity(Compat.entity(f.lootedEntity()));
                    ctx.luck(f.luck());
                    var table = org.bukkit.craftbukkit.CraftLootTable.ofKey(org.bukkit.craftbukkit.util.CraftNamespacedKey.fromString(f.lootTable()));
                    var items = new java.util.ArrayList<org.bukkit.inventory.ItemStack>(f.loot().size());
                    for (var it : f.loot()) items.add(it.isEmpty() ? new org.bukkit.inventory.ItemStack(org.bukkit.Material.AIR) : CompatItems.copyOf(it));
                    return new org.bukkit.event.world.LootGenerateEvent(world, entity, holder, table, ctx.build(), items, f.plugin());
                },
                (f, b) -> {   // Bukkit 처리기가 바꾼 전리품을 Furnace 이벤트로(Paper 는 빈 칸·null 도 빈 스택으로 둔다)
                    f.loot().clear();
                    for (var it : b.getLoot()) f.loot().add(it == null ? org.domi.furnace.api.item.ItemStack.EMPTY : CompatItems.toFurnace(it));
                });
        // Paper PaperLootableInventoryData.shouldReplenish: 다시 채우기 직전, 털 수 없으면 취소된 채로. 용기는 블록 상태(Paper getState(false))·엔티티.
        EventBridge.reg(org.domi.furnace.api.event.world.LootableReplenishEvent.class, com.destroystokyo.paper.loottable.LootableInventoryReplenishEvent.class,
                f -> {
                    if (f.player() == null) return null;
                    com.destroystokyo.paper.loottable.LootableInventory inv = null;
                    if (f.containerBlock() != null) {
                        inv = Compat.block(f.world(), f.containerBlock()).getState() instanceof com.destroystokyo.paper.loottable.LootableInventory li ? li : null;
                    } else if (f.containerEntity() != null) {
                        inv = Compat.entity(f.containerEntity()) instanceof com.destroystokyo.paper.loottable.LootableInventory li ? li : null;
                    }
                    if (inv == null) return null;
                    var ev = new com.destroystokyo.paper.loottable.LootableInventoryReplenishEvent(p(f.player()), inv);
                    ev.setCancelled(f.isCancelled());
                    return ev;
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.world.WorldLoadEvent.class, org.bukkit.event.world.WorldLoadEvent.class,
                f -> {
                    // 플러그인 onLoad·STARTUP 단계에 올라온 추가 월드는 Bukkit 에 아직 안 보인다 — 드러낼 때 한 번 보낸다(Compat.revealWorldsAfterStartup)
                    if (!Compat.worldVisible(f.world())) return null;
                    var w = Compat.world(f.world());
                    return w == null ? null : new org.bukkit.event.world.WorldLoadEvent(w);
                }, (f, b) -> {});
        // Paper initWorld: 추가 월드가 목록에 들어간 뒤 WorldLoadEvent 바로 앞(서버 시작의 기본 월드 몫은 Compat.revealWorldsAfterStartup)
        EventBridge.reg(org.domi.furnace.api.event.world.WorldInitEvent.class, org.bukkit.event.world.WorldInitEvent.class,
                f -> {
                    if (!Compat.worldVisible(f.world())) return null;
                    var w = Compat.world(f.world());
                    return w == null ? null : new org.bukkit.event.world.WorldInitEvent(w);
                }, (f, b) -> org.domi.furnace.compat.nms.NmsGeneratorSwap.afterWorldInit(b.getWorld()));   // 생성 문맥을 바꿔 끼웠으면 서버 생성에 잇는다
        EventBridge.reg(org.domi.furnace.api.event.world.WorldUnloadEvent.class, org.bukkit.event.world.WorldUnloadEvent.class,
                f -> {
                    var w = Compat.world(f.world());
                    return w == null ? null : new org.bukkit.event.world.WorldUnloadEvent(w);
                }, (f, b) -> {});
        // Paper WorldGameRuleChangeEvent(/gamerule): 바닐라 규칙만 Bukkit 에 보인다(플러그인 규칙 "ns:이름"은 GameRule 상수가 없어 보내지 않는다).
        EventBridge.reg(org.domi.furnace.api.event.world.GameRuleChangeEvent.class, io.papermc.paper.event.world.WorldGameRuleChangeEvent.class,
                f -> {
                    var rule = org.bukkit.GameRule.getByName(f.rule());
                    var w = rule == null ? null : Compat.world(f.world());
                    return w == null ? null : new io.papermc.paper.event.world.WorldGameRuleChangeEvent(w, Compat.sender(f.sender()), rule, f.value());
                },
                (f, b) -> {
                    if (!Objects.equals(b.getValue(), f.value())) f.value(b.getValue());
                }, (f, b) -> {
                    if (!Objects.equals(b.getValue(), f.value())) b.setValue(f.value());
                });
        // Paper WorldBorder*Event: 서버 경계 설정자에서 불린다(바꾸기 직전·보간이 끝날 때). 새 중심·새 크기·시간은 처리기가 고친 값을 서버가 쓴다.
        EventBridge.reg(org.domi.furnace.api.event.world.WorldBorderCenterChangeEvent.class, io.papermc.paper.event.world.border.WorldBorderCenterChangeEvent.class,
                f -> {
                    var w = Compat.world(f.world());
                    return w == null ? null : new io.papermc.paper.event.world.border.WorldBorderCenterChangeEvent(w, w.getWorldBorder(),
                            new org.bukkit.Location(w, f.oldX(), 0, f.oldZ()), new org.bukkit.Location(w, f.newX(), 0, f.newZ()));
                },
                (f, b) -> f.newCenter(b.getNewCenter().getX(), b.getNewCenter().getZ()));
        EventBridge.reg(org.domi.furnace.api.event.world.WorldBorderBoundsChangeEvent.class, io.papermc.paper.event.world.border.WorldBorderBoundsChangeEvent.class,
                f -> {
                    var w = Compat.world(f.world());
                    return w == null ? null : new io.papermc.paper.event.world.border.WorldBorderBoundsChangeEvent(w, w.getWorldBorder(),
                            f.started() ? io.papermc.paper.event.world.border.WorldBorderBoundsChangeEvent.Type.STARTED_MOVE
                                    : io.papermc.paper.event.world.border.WorldBorderBoundsChangeEvent.Type.INSTANT_MOVE, f.oldSize(), f.newSize(), f.duration());
                },
                (f, b) -> {
                    f.newSize(b.getNewSize());
                    f.duration(b.getDuration());
                });
        EventBridge.reg(org.domi.furnace.api.event.world.WorldBorderBoundsChangeFinishEvent.class, io.papermc.paper.event.world.border.WorldBorderBoundsChangeFinishEvent.class,
                f -> {
                    var w = Compat.world(f.world());
                    return w == null ? null : new io.papermc.paper.event.world.border.WorldBorderBoundsChangeFinishEvent(w, w.getWorldBorder(), f.oldSize(), f.newSize(), f.duration());
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.world.ChunkLoadEvent.class, org.bukkit.event.world.ChunkLoadEvent.class,
                f -> new org.bukkit.event.world.ChunkLoadEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ()), f.newChunk()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.world.ChunkUnloadEvent.class, org.bukkit.event.world.ChunkUnloadEvent.class,
                f -> new org.bukkit.event.world.ChunkUnloadEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ()), f.saveChunk()),
                (f, b) -> f.saveChunk(b.isSaveChunk()));
    }

    private static void registerOther() {
        EventBridge.reg(org.domi.furnace.api.event.server.PluginEnableEvent.class, org.bukkit.event.server.PluginEnableEvent.class,
                f -> {
                    Plugin pl = bukkitPlugin(f.plugin());
                    return pl == null ? null : new org.bukkit.event.server.PluginEnableEvent(pl);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.server.PluginDisableEvent.class, org.bukkit.event.server.PluginDisableEvent.class,
                f -> {
                    Plugin pl = bukkitPlugin(f.plugin());
                    return pl == null ? null : new org.bukkit.event.server.PluginDisableEvent(pl);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.server.ServerCommandEvent.class, org.bukkit.event.server.ServerCommandEvent.class,
                f -> new org.bukkit.event.server.ServerCommandEvent(Compat.sender(f.sender()), f.command()),
                (f, b) -> {
                    if (!Objects.equals(b.getCommand(), f.command())) f.command(b.getCommand());
                }, (f, b) -> {
                    if (!Objects.equals(b.getCommand(), f.command())) b.setCommand(f.command());
                });
        EventBridge.reg(org.domi.furnace.api.event.server.ServerLoadEvent.class, org.bukkit.event.server.ServerLoadEvent.class,
                f -> new org.bukkit.event.server.ServerLoadEvent(f.reload()
                        ? org.bukkit.event.server.ServerLoadEvent.LoadType.RELOAD : org.bukkit.event.server.ServerLoadEvent.LoadType.STARTUP), (f, b) -> {});
        // Paper MinecraftServer.reloadResources 끝(새 데이터·명령 트리 적용 뒤): 데이터 팩 다시 읽기 까닭(명령/플러그인)
        EventBridge.reg(org.domi.furnace.api.event.server.DataPacksReloadedEvent.class, io.papermc.paper.event.server.ServerResourcesReloadedEvent.class,
                f -> new io.papermc.paper.event.server.ServerResourcesReloadedEvent(
                        io.papermc.paper.event.server.ServerResourcesReloadedEvent.Cause.valueOf(f.cause().name())), (f, b) -> {});
        // 지도 데이터가 처음 올라올 때(Paper ServerLevel#getMapData·setMapData) — 플러그인이 그리기 도구를 붙이는 자리
        EventBridge.reg(org.domi.furnace.api.event.server.MapInitializeEvent.class, org.bukkit.event.server.MapInitializeEvent.class,
                f -> new org.bukkit.event.server.MapInitializeEvent(org.bukkit.Bukkit.getMap(f.mapId())), (f, b) -> {});
        // Paper 1.21.1: Commands.sendCommands — 이벤트에는 쓸 수 있는 최상위 이름의 사본(LinkedHashSet)이 가고, 처리기가 뺀 이름이 트리에서 빠진다(더한 이름은 무시).
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerCommandSendEvent.class, org.bukkit.event.player.PlayerCommandSendEvent.class,
                f -> new org.bukkit.event.player.PlayerCommandSendEvent(p(f.player()), new java.util.LinkedHashSet<>(f.commands())),
                (f, b) -> f.commands().retainAll(b.getCommands()),
                (f, b) -> b.getCommands().retainAll(f.commands()));
        // Paper AsyncPlayerSendCommandsEvent·AsyncPlayerSendSuggestionsEvent: Brigadier 타입을 쓰는 몸통은 BrigadierEvents 에 두어 이 클래스가 Brigadier 없이도 링크되게 한다.
        regBrigadier(org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent.class, com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent.class,
                org.domi.furnace.compat.command.BrigadierEvents::commandsCreate, org.domi.furnace.compat.command.BrigadierEvents::commandsPush, (f, b) -> {});
        regBrigadier(org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent.class, com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent.class,
                org.domi.furnace.compat.command.BrigadierEvents::suggestionsCreate, org.domi.furnace.compat.command.BrigadierEvents::suggestionsPush,
                org.domi.furnace.compat.command.BrigadierEvents::suggestionsPull);
        // Paper AsyncTabCompleteEvent: 후보(문자열·설명 글)·handled 표시를 두 이벤트가 맞춘다.
        EventBridge.reg(org.domi.furnace.api.event.server.AsyncTabCompleteEvent.class, com.destroystokyo.paper.event.server.AsyncTabCompleteEvent.class,
                f -> new com.destroystokyo.paper.event.server.AsyncTabCompleteEvent(Compat.sender(f.sender()), f.buffer(), f.isCommand(), null),
                (f, b) -> {
                    var next = new java.util.ArrayList<org.domi.furnace.api.event.server.AsyncTabCompleteEvent.Completion>(b.completions().size());
                    for (var c : b.completions()) {
                        next.add(new org.domi.furnace.api.event.server.AsyncTabCompleteEvent.Completion(c.suggestion(), c.tooltip() == null ? null : AdventureBridge.text(c.tooltip())));
                    }
                    if (!next.equals(f.completions())) {
                        f.completions().clear();
                        f.completions().addAll(next);
                    }
                    if (f.handledFlag() != b.handledFlag()) f.setHandled(b.handledFlag());
                }, (f, b) -> {
                    var next = new java.util.ArrayList<com.destroystokyo.paper.event.server.AsyncTabCompleteEvent.Completion>(f.completions().size());
                    for (var c : f.completions()) {
                        next.add(com.destroystokyo.paper.event.server.AsyncTabCompleteEvent.Completion.completion(c.suggestion(),
                                c.tooltip() == null ? null : AdventureBridge.component(c.tooltip())));
                    }
                    if (!next.equals(b.completions())) b.completions(next);
                    if (f.handledFlag() != b.handledFlag()) b.setHandled(f.handledFlag());
                });
    }

    /** Brigadier 타입이 낀 이벤트 짝 등록: Bukkit 이벤트는 Event 로만 다룬다(타입 소거) — 클래스 링크가 Brigadier 에 안 묶인다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <F extends org.domi.furnace.api.event.Event> void regBrigadier(Class<F> furnace, Class<? extends org.bukkit.event.Event> bukkit,
            java.util.function.Function<F, org.bukkit.event.Event> create, java.util.function.BiConsumer<F, org.bukkit.event.Event> push,
            java.util.function.BiConsumer<F, org.bukkit.event.Event> pull) {
        EventBridge.reg(furnace, (Class) bukkit, (java.util.function.Function) create, (java.util.function.BiConsumer) push, (java.util.function.BiConsumer) pull);
    }

    /**
     * 위쪽·아래쪽 인벤토리에 그 아이템과 같은 종류가 있는가 — CraftBukkit 이 두 인벤토리의 contains(Material) 로 보는 것. contains 는
     * getStorageContents 만 보므로 플레이어 인벤토리 창(minecraft:player)에서는 제작 칸(0..4)·갑옷(5..8)·왼손(45)을 빼고 주 36칸(9..44)만 본다.
     */
    private static boolean sameTypeIn(org.domi.furnace.api.inventory.InventorySnapshot snap, org.domi.furnace.api.item.ItemStack item) {
        var c = snap.contents();
        boolean playerWindow = snap.type().equals("minecraft:player");
        int from = playerWindow ? 9 : 0, to = playerWindow ? Math.min(45, c.size()) : c.size();
        for (int i = from; i < to; i++) if (!c.get(i).isEmpty() && c.get(i).type().equals(item.type())) return true;
        return false;
    }

    private static void registerInventory() {
        // 클릭: 끌어 나누기(quick_craft)는 InventoryDragEvent 로. 제작 결과 칸 꺼내기(Furnace CraftItemEvent)는 Bukkit CraftItemEvent 인데, Bukkit 에서
        // CraftItemEvent 는 자기 처리기 목록이 없어 InventoryClickEvent 목록으로 간다 — InventoryClickEvent 처리기도 받는다(Paper 와 같다).
        // 레시피를 모르면(Furnace recipe()==null) Paper 처럼 보통 InventoryClickEvent 다.
        EventBridge.reg(org.domi.furnace.api.event.inventory.InventoryClickEvent.class, org.bukkit.event.inventory.InventoryClickEvent.class,
                f -> {
                    if (CompatInventories.isDrag(f.clickType())) return null;
                    EventInventories.CompatRecipe recipe = f instanceof org.domi.furnace.api.event.inventory.CraftItemEvent ce
                            ? EventInventories.CompatRecipe.of(ce.recipe(), ce.result()) : null;
                    boolean smith = f instanceof org.domi.furnace.api.event.inventory.SmithItemEvent;
                    org.bukkit.inventory.InventoryView view = CompatInventories.eventView(f.player(), () -> CompatInventories.view(f.player(), f.inventory(), f.menu(), f.cursor(),
                            recipe == null ? CompatInventories.Extras.NONE : new CompatInventories.Extras(recipe, false, null, null, null)));
                    if (f instanceof org.domi.furnace.api.event.inventory.InventoryCreativeEvent cr) {
                        var type = cr.slot() < 0 ? org.bukkit.event.inventory.InventoryType.SlotType.OUTSIDE   // Paper 의 칸 종류 나눔
                                : cr.slot() >= 36 ? org.bukkit.event.inventory.InventoryType.SlotType.QUICKBAR
                                : cr.slot() >= 5 && cr.slot() < 9 ? org.bukkit.event.inventory.InventoryType.SlotType.ARMOR
                                : org.bukkit.event.inventory.InventoryType.SlotType.CONTAINER;
                        return new org.bukkit.event.inventory.InventoryCreativeEvent(view, type, cr.slot() < 0 ? -999 : cr.slot(), CompatItems.copyOf(cr.item()));
                    }
                    int raw = f.slot();
                    var ct = CompatInventories.click(f.clickType(), raw, f.button());
                    org.domi.furnace.api.item.ItemStack hotbar = org.domi.furnace.api.item.ItemStack.EMPTY;
                    if (f.clickType().equals("swap")) {
                        int hr = CompatInventories.hotbarRaw(f.inventory().type(), f.inventory().size(), f.button());
                        hotbar = hr >= 0 ? f.inventory().get(hr) : CompatItems.toFurnace(view.getBottomInventory().getItem(40));
                    }
                    boolean creative = f.player().gameMode() == org.domi.furnace.api.entity.GameMode.CREATIVE;
                    var action = recipe != null || smith
                            ? CompatInventories.resultAction(f.clickType(), raw, f.button(), f.current(), f.cursor(), hotbar, creative)
                            : CompatInventories.action(f.clickType(), raw, f.button(), raw >= 0 ? f.current() : org.domi.furnace.api.item.ItemStack.EMPTY,
                                    f.cursor(), hotbar, creative, f.clickType().equals("pickup_all") && sameTypeIn(f.inventory(), f.cursor()));
                    var st = raw < 0 || raw >= view.countSlots() ? org.bukkit.event.inventory.InventoryType.SlotType.OUTSIDE : view.getSlotType(raw);
                    if (recipe != null) {
                        return ct == org.bukkit.event.inventory.ClickType.NUMBER_KEY
                                ? new org.bukkit.event.inventory.CraftItemEvent(recipe, view, st, raw, ct, action, f.button())
                                : new org.bukkit.event.inventory.CraftItemEvent(recipe, view, st, raw, ct, action);
                    }
                    if (smith) {
                        return ct == org.bukkit.event.inventory.ClickType.NUMBER_KEY
                                ? new org.bukkit.event.inventory.SmithItemEvent(view, st, raw, ct, action, f.button())
                                : new org.bukkit.event.inventory.SmithItemEvent(view, st, raw, ct, action);
                    }
                    return ct == org.bukkit.event.inventory.ClickType.NUMBER_KEY || ct == org.bukkit.event.inventory.ClickType.SWAP_OFFHAND
                            ? new org.bukkit.event.inventory.InventoryClickEvent(view, st, raw, ct, action, f.button())
                            : new org.bukkit.event.inventory.InventoryClickEvent(view, st, raw, ct, action);
                }, (f, b) -> {
                    if (f instanceof org.domi.furnace.api.event.inventory.InventoryCreativeEvent cr && b instanceof org.bukkit.event.inventory.InventoryCreativeEvent made) {
                        var now = made.getCursor() == null ? org.domi.furnace.api.item.ItemStack.EMPTY : CompatItems.toFurnace(made.getCursor());
                        if (!Objects.equals(now, cr.item())) cr.setItem(now);
                        if (made.getResult() == org.bukkit.event.Event.Result.ALLOW) cr.allow();
                    }
                });
        EventBridge.reg(org.domi.furnace.api.event.inventory.InventoryClickEvent.class, org.bukkit.event.inventory.InventoryDragEvent.class,
                f -> {
                    if (!CompatInventories.isDrag(f.clickType())) return null;
                    boolean creative = f.player().gameMode() == org.domi.furnace.api.entity.GameMode.CREATIVE;
                    var r = CompatInventories.dragStep(f.player().uniqueId(), f.slot(), f.button(), f.inventory(), f.cursor(), creative);
                    if (r == null) return null;
                    org.bukkit.inventory.InventoryView view = CompatInventories.eventView(f.player(), () -> CompatInventories.view(f.player(), f.inventory(), f.menu(), r.oldCursor()));
                    java.util.Map<Integer, org.bukkit.inventory.ItemStack> placed = new java.util.LinkedHashMap<>();
                    for (var e : r.placed().entrySet()) placed.put(e.getKey(), CompatItems.copyOf(e.getValue()));
                    return new org.bukkit.event.inventory.InventoryDragEvent(view, r.newCursor().isEmpty() ? null : CompatItems.copyOf(r.newCursor()),
                            CompatItems.copyOf(r.oldCursor()), r.kind() == 1, placed);
                }, (f, b) -> {
                    if (b.furnaceCursorChanged()) f.cursorAfter(b.getCursor() == null ? org.domi.furnace.api.item.ItemStack.EMPTY : CompatItems.toFurnace(b.getCursor()));
                });
        EventBridge.reg(org.domi.furnace.api.event.inventory.InventoryOpenEvent.class, org.bukkit.event.inventory.InventoryOpenEvent.class,
                f -> new org.bukkit.event.inventory.InventoryOpenEvent(CompatInventories.eventView(f.player(), () -> CompatInventories.view(f.player(), f.inventory(), f.menu(),
                        org.domi.furnace.api.item.ItemStack.EMPTY, CompatInventories.Extras.opening(f.openingTop())))),
                (f, b) -> f.titleOverride(b.titleOverride() == null ? null : AdventureBridge.text(b.titleOverride())));   // Paper 제목 덮개
        EventBridge.reg(org.domi.furnace.api.event.inventory.TradeSelectEvent.class, org.bukkit.event.inventory.TradeSelectEvent.class,
                f -> new org.bukkit.event.inventory.TradeSelectEvent((org.bukkit.inventory.view.MerchantView) CompatInventories.view(f.player(), f.inventory(), null,
                        org.domi.furnace.api.item.ItemStack.EMPTY), f.index()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.inventory.InventoryCloseEvent.class, org.bukkit.event.inventory.InventoryCloseEvent.class,
                f -> new org.bukkit.event.inventory.InventoryCloseEvent(CompatInventories.eventView(f.player(), () -> CompatInventories.view(f.player(), f.inventory(), f.menu(), null)),
                        org.bukkit.event.inventory.InventoryCloseEvent.Reason.valueOf(f.reason().name())), (f, b) -> {});

        // 사망: 플레이어는 Furnace PlayerDeathEvent(메시지·유지 여부·드롭·경험치를 되돌려 쓴다), 몹은 Furnace EntityDeathEvent. Bukkit 은 둘 다 EntityDeathEvent 목록이다.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerDeathEvent.class, org.bukkit.event.entity.EntityDeathEvent.class,
                f -> {
                    var b = new org.bukkit.event.entity.PlayerDeathEvent(p(f.player()), DamageModifiers.source(f.killingDamage()), bukkitDrops(f.drops()), f.droppedExp(),
                            Compat.legacy(f.deathMessage()));
                    b.setKeepInventory(f.keepInventory());
                    b.setKeepLevel(f.keepLevel());
                    b.setNewExp(f.newExp());
                    b.setNewLevel(f.newLevel());
                    b.setNewTotalExp(f.newTotalExp());
                    b.getItemsToKeep().addAll(bukkitDrops(f.itemsToKeep()));
                    b.setShouldDropExperience(f.shouldDropExperience());
                    b.initReviveHealth(f.reviveHealth());
                    deathSound(f.deathSound(), b);
                    return b;
                },
                (f, b) -> {
                    var pd = (org.bukkit.event.entity.PlayerDeathEvent) b;
                    if (!Objects.equals(pd.getDeathMessage(), Compat.legacy(f.deathMessage()))) f.deathMessage(Compat.text(pd.getDeathMessage()));
                    if (pd.getKeepInventory() != f.keepInventory()) f.keepInventory(pd.getKeepInventory());
                    if (pd.getKeepLevel() != f.keepLevel()) f.keepLevel(pd.getKeepLevel());
                    var now = furnaceDrops(pd.getDrops());
                    if (!now.equals(f.drops())) {
                        f.drops().clear();
                        f.drops().addAll(now);
                    }
                    if (pd.getDroppedExp() != f.droppedExp()) f.droppedExp(pd.getDroppedExp());
                    if (pd.getNewExp() != f.newExp()) f.newExp(pd.getNewExp());
                    if (pd.getNewLevel() != f.newLevel()) f.newLevel(pd.getNewLevel());
                    if (pd.getNewTotalExp() != f.newTotalExp()) f.newTotalExp(pd.getNewTotalExp());
                    var keep = furnaceDrops(pd.getItemsToKeep());
                    if (!keep.equals(f.itemsToKeep())) {
                        f.itemsToKeep().clear();
                        f.itemsToKeep().addAll(keep);
                    }
                    if (pd.shouldDropExperience() != f.shouldDropExperience()) f.shouldDropExperience(pd.shouldDropExperience());
                    if ((float) pd.getReviveHealth() != f.reviveHealth()) f.reviveHealth((float) pd.getReviveHealth());
                    f.deathSound(deathSoundBack(f.deathSound(), pd));
                }, (f, b) -> {
                    var pd = (org.bukkit.event.entity.PlayerDeathEvent) b;
                    String cur = Compat.legacy(f.deathMessage());
                    if (!Objects.equals(cur, pd.getDeathMessage())) pd.setDeathMessage(cur);
                    if (pd.getKeepInventory() != f.keepInventory()) pd.setKeepInventory(f.keepInventory());
                    if (pd.getKeepLevel() != f.keepLevel()) pd.setKeepLevel(f.keepLevel());
                    if (!furnaceDrops(pd.getDrops()).equals(f.drops())) {   // 앞선 Furnace 처리기가 목록을 바꿨다 — 같은 목록으로 맞춘다
                        pd.getDrops().clear();
                        pd.getDrops().addAll(bukkitDrops(f.drops()));
                    }
                    if (pd.getDroppedExp() != f.droppedExp()) pd.setDroppedExp(f.droppedExp());
                    if (pd.getNewExp() != f.newExp()) pd.setNewExp(f.newExp());
                    if (pd.getNewLevel() != f.newLevel()) pd.setNewLevel(f.newLevel());
                    if (pd.getNewTotalExp() != f.newTotalExp()) pd.setNewTotalExp(f.newTotalExp());
                    if (!furnaceDrops(pd.getItemsToKeep()).equals(f.itemsToKeep())) {
                        pd.getItemsToKeep().clear();
                        pd.getItemsToKeep().addAll(bukkitDrops(f.itemsToKeep()));
                    }
                    if (pd.shouldDropExperience() != f.shouldDropExperience()) pd.setShouldDropExperience(f.shouldDropExperience());
                    if ((float) pd.getReviveHealth() != f.reviveHealth()) pd.initReviveHealth(f.reviveHealth());
                    deathSound(f.deathSound(), pd);
                });
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityDeathEvent.class, org.bukkit.event.entity.EntityDeathEvent.class,
                f -> {
                    if (f.entity() instanceof org.domi.furnace.api.entity.Player) return null;   // 플레이어는 위 짝
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le)) return null;
                    var b = new org.bukkit.event.entity.EntityDeathEvent(le, DamageModifiers.source(f.killingDamage()), bukkitDrops(f.drops()), f.droppedExp());
                    b.initReviveHealth(f.reviveHealth());
                    deathSound(f.deathSound(), b);
                    return b;
                },
                (f, b) -> {   // Bukkit 처리기가 바꾼 드롭·경험치·되살릴 체력을 Furnace 이벤트로(취소는 다리가 옮긴다)
                    var now = furnaceDrops(b.getDrops());
                    if (!now.equals(f.drops())) {
                        f.drops().clear();
                        f.drops().addAll(now);
                    }
                    if (b.getDroppedExp() != f.droppedExp()) f.droppedExp(b.getDroppedExp());
                    if ((float) b.getReviveHealth() != f.reviveHealth()) f.reviveHealth((float) b.getReviveHealth());
                    f.deathSound(deathSoundBack(f.deathSound(), b));
                }, (f, b) -> {   // 앞선 Furnace 처리기가 바꾼 값을 Bukkit 이벤트에 맞춘다
                    if (!furnaceDrops(b.getDrops()).equals(f.drops())) {
                        b.getDrops().clear();
                        b.getDrops().addAll(bukkitDrops(f.drops()));
                    }
                    if (b.getDroppedExp() != f.droppedExp()) b.setDroppedExp(f.droppedExp());
                    if ((float) b.getReviveHealth() != f.reviveHealth()) b.initReviveHealth(f.reviveHealth());
                    deathSound(f.deathSound(), b);
                });
    }

    /** Furnace 사망 소리 → Bukkit 사망 이벤트의 칸. */
    private static void deathSound(org.domi.furnace.api.event.entity.DeathSound f, org.bukkit.event.entity.EntityDeathEvent b) {
        b.setShouldPlayDeathSound(f.play());
        b.setDeathSound(f.sound() == null ? null : org.bukkit.Sound.byKey(org.bukkit.NamespacedKey.fromString(f.sound())));
        b.setDeathSoundCategory(org.bukkit.SoundCategory.valueOf(f.category().toUpperCase(java.util.Locale.ROOT)));
        b.setDeathSoundVolume(f.volume());
        b.setDeathSoundPitch(f.pitch());
    }

    /** Bukkit 처리기가 바꾼 사망 소리 → Furnace 값(Paper 처럼 소리나 갈래가 null 이면 나지 않는다). was 의 이름은 Bukkit 이 모르는 소리면 그대로 둔다. */
    private static org.domi.furnace.api.event.entity.DeathSound deathSoundBack(org.domi.furnace.api.event.entity.DeathSound was, org.bukkit.event.entity.EntityDeathEvent b) {
        var sound = b.getDeathSound();
        var known = was.sound() == null ? null : org.bukkit.Sound.byKey(org.bukkit.NamespacedKey.fromString(was.sound()));
        String name = sound == known ? was.sound() : sound == null ? null : sound.getKey().toString();
        var category = b.getDeathSoundCategory();
        return new org.domi.furnace.api.event.entity.DeathSound(b.shouldPlayDeathSound() && category != null, name,
                category == null ? was.category() : category.name().toLowerCase(java.util.Locale.ROOT), b.getDeathSoundVolume(), b.getDeathSoundPitch());
    }

    /** Furnace 드롭 목록 → Bukkit 이 바꿀 수 있는 새 목록(Paper 의 getDrops 처럼 넣고 빼고 개수를 바꿀 수 있고, 이벤트 뒤 변환해 되돌려 쓴다). */
    private static java.util.List<org.bukkit.inventory.ItemStack> bukkitDrops(java.util.List<org.domi.furnace.api.item.ItemStack> drops) {
        var out = new java.util.ArrayList<org.bukkit.inventory.ItemStack>(drops.size());
        for (var d : drops) out.add(CompatItems.copyOf(d));
        return out;
    }

    /** Bukkit 드롭 목록 → Furnace 값(null·공기·개수 0 이하는 빠진다 — Paper 도 그런 칸은 던지지 않는다). */
    private static java.util.List<org.domi.furnace.api.item.ItemStack> furnaceDrops(java.util.List<org.bukkit.inventory.ItemStack> drops) {
        var out = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>(drops.size());
        for (var d : drops) {
            var f = CompatItems.toFurnace(d);
            if (!f.isEmpty()) out.add(f);
        }
        return out;
    }

    private static Plugin bukkitPlugin(org.domi.furnace.api.plugin.FurnacePlugin p) {
        return p instanceof BukkitPluginAdapter a ? a.javaPlugin() : null;   // Furnace 고유 플러그인의 켜짐·꺼짐은 Bukkit 에 알리지 않는다
    }

    /**
     * Paper CraftEventFactory.handleEntityDamageEvent 의 갈래 그대로: Furnace 피해 이벤트 → Bukkit EntityDamageEvent / ByEntityEvent / ByBlockEvent.
     * damager 는 Paper getCustomEventDamager(customEventDamager, 없으면 직접 엔티티)이다 — 원인 엔티티만 있고 직접 엔티티가 없으면 때린 쪽이 없다.
     */
    static org.bukkit.event.entity.EntityDamageEvent damageEvent(org.domi.furnace.api.event.entity.EntityDamageEvent f, org.bukkit.entity.Entity target,
                                                                 org.bukkit.damage.DamageSource ds, DamageModifiers mods) {
        String k = f.cause() == null ? "" : f.cause().substring(f.cause().indexOf(':') + 1);
        var furnaceDamager = f.customDamager() != null ? f.customDamager() : f.directEntity();
        org.bukkit.entity.Entity damager = furnaceDamager == null ? null : Compat.entity(furnaceDamager);
        if (f.isExplosion()) {
            if (damager == null) return byBlock(f, target, DamageCause.BLOCK_EXPLOSION, ds, mods);
            DamageCause c = damager instanceof org.bukkit.entity.TNTPrimed ? DamageCause.BLOCK_EXPLOSION : DamageCause.ENTITY_EXPLOSION;
            return new org.bukkit.event.entity.EntityDamageByEntityEvent(damager, target, c, ds, mods.values, mods.functions, f.isCritical());
        }
        if (damager != null) {
            DamageCause c = f.isSweep() ? DamageCause.ENTITY_SWEEP_ATTACK : DamageCause.ENTITY_ATTACK;
            if (damager instanceof org.bukkit.entity.Projectile) {
                c = damager instanceof org.bukkit.entity.ThrownPotion ? DamageCause.MAGIC : DamageCause.PROJECTILE;
            } else {
                switch (k) {
                    case "thorns" -> c = DamageCause.THORNS;
                    case "sonic_boom" -> c = DamageCause.SONIC_BOOM;
                    case "falling_stalactite", "falling_block", "anvil" -> c = DamageCause.FALLING_BLOCK;
                    case "lightning_bolt" -> c = DamageCause.LIGHTNING;
                    case "fall" -> c = DamageCause.FALL;
                    case "dragon_breath" -> c = DamageCause.DRAGON_BREATH;
                    case "magic" -> c = DamageCause.MAGIC;
                    default -> { }
                }
            }
            return new org.bukkit.event.entity.EntityDamageByEntityEvent(damager, target, c, ds, mods.values, mods.functions, f.isCritical());
        }
        if (k.equals("out_of_world")) return byBlock(f, target, DamageCause.VOID, ds, mods);
        if (k.equals("lava")) return byBlock(f, target, DamageCause.LAVA, ds, mods);
        if (f.damagerBlock() == null) {
            DamageCause c;
            if (k.equals("in_fire")) c = DamageCause.FIRE;
            else if (k.equals("starve")) c = DamageCause.STARVATION;
            else if (k.equals("wither")) c = DamageCause.WITHER;
            else if (k.equals("in_wall")) c = DamageCause.SUFFOCATION;
            else if (k.equals("drown")) c = DamageCause.DROWNING;
            else if (k.equals("on_fire")) c = DamageCause.FIRE_TICK;
            else if (f.isMelting()) c = DamageCause.MELTING;
            else if (f.isPoison()) c = DamageCause.POISON;
            else if (k.equals("magic")) c = DamageCause.MAGIC;
            else if (k.equals("fall")) c = DamageCause.FALL;
            else if (k.equals("fly_into_wall")) c = DamageCause.FLY_INTO_WALL;
            else if (k.equals("cramming")) c = DamageCause.CRAMMING;
            else if (k.equals("dry_out")) c = DamageCause.DRYOUT;
            else if (k.equals("freeze")) c = DamageCause.FREEZE;
            else if (k.equals("generic_kill")) c = DamageCause.KILL;
            else if (k.equals("outside_border")) c = DamageCause.WORLD_BORDER;
            else c = DamageCause.CUSTOM;
            return new org.bukkit.event.entity.EntityDamageEvent(target, c, ds, mods.values, mods.functions);
        }
        DamageCause c = switch (k) {
            case "cactus", "sweet_berry_bush", "stalagmite", "falling_stalactite", "anvil" -> DamageCause.CONTACT;
            case "hot_floor" -> DamageCause.HOT_FLOOR;
            case "magic" -> DamageCause.MAGIC;
            case "in_fire" -> DamageCause.FIRE;
            case "campfire" -> DamageCause.CAMPFIRE;
            default -> throw new IllegalStateException(String.format("Unhandled damage of %s by %s from %s", target, f.damagerBlock(), f.cause()));
        };
        return byBlock(f, target, c, ds, mods);
    }

    /** EntityDamageByBlockEvent: 블록(있으면)과 사라진 블록의 상태 스냅샷(침대·정박기 폭발, 있으면). Paper 처럼 둘 다 없어도 만든다(허공·용암·블록 폭발). */
    private static org.bukkit.event.entity.EntityDamageByBlockEvent byBlock(org.domi.furnace.api.event.entity.EntityDamageEvent f, org.bukkit.entity.Entity target,
                                                                           DamageCause cause, org.bukkit.damage.DamageSource ds, DamageModifiers mods) {
        var block = f.damagerBlock() == null ? null : Compat.block(f.damagerWorld(), f.damagerBlock());
        var state = f.damagerState() == null ? null : BlockStateSnapshots.of(f.damagerWorld(), f.damagerStatePos(), f.damagerState());
        return new org.bukkit.event.entity.EntityDamageByBlockEvent(block, state, target, cause, ds, mods.values, mods.functions);
    }

    /** PlayerKickEvent#getLeaveMessage 의 기본값("§e이름 left the game"). */
    /** Paper QuitReason 에는 서버 종료가 없다(종료 때는 DISCONNECTED). */
    private static org.bukkit.event.player.PlayerQuitEvent.QuitReason quitReason(org.domi.furnace.api.net.QuitReason r) {
        return switch (r) {
            case KICKED -> org.bukkit.event.player.PlayerQuitEvent.QuitReason.KICKED;
            case TIMED_OUT -> org.bukkit.event.player.PlayerQuitEvent.QuitReason.TIMED_OUT;
            case ERRONEOUS_STATE -> org.bukkit.event.player.PlayerQuitEvent.QuitReason.ERRONEOUS_STATE;
            case DISCONNECTED, SERVER_SHUTDOWN -> org.bukkit.event.player.PlayerQuitEvent.QuitReason.DISCONNECTED;
        };
    }

    private static String defaultLeaveMessage(org.domi.furnace.api.entity.Player player) { return "§e" + player.name() + " left the game"; }

    /**
     * 채팅 받는 사람 — Furnace 이벤트의 받는 사람 집합(UUID 로 구분)을 Bukkit Player 로 보이는 변경 가능한 뷰. 처음 만질 때 Furnace 쪽 집합을 만든다.
     * 빼면 그 사람은 채팅을 받지 않고, 더하면 받는다(접속 중인 Player 만).
     */
    private static final class MappedPlayers extends AbstractSet<Player> {
        private final java.util.function.Supplier<Set<org.domi.furnace.api.entity.Player>> source;

        MappedPlayers(java.util.function.Supplier<Set<org.domi.furnace.api.entity.Player>> source) { this.source = source; }

        @Override
        public Iterator<Player> iterator() {
            Iterator<org.domi.furnace.api.entity.Player> it = source.get().iterator();
            return new Iterator<>() {
                @Override
                public boolean hasNext() { return it.hasNext(); }

                @Override
                public Player next() { return Compat.player(it.next()); }

                @Override
                public void remove() { it.remove(); }
            };
        }

        @Override
        public int size() { return source.get().size(); }

        @Override
        public boolean contains(Object o) { return o instanceof org.bukkit.craftbukkit.entity.CraftPlayer c && source.get().contains(c.furnaceHandle()); }

        @Override
        public boolean add(Player p) { return source.get().add(handle(p)); }

        @Override
        public boolean remove(Object o) { return o instanceof org.bukkit.craftbukkit.entity.CraftPlayer c && source.get().remove(c.furnaceHandle()); }

        @Override
        public void clear() { source.get().clear(); }

        private static org.domi.furnace.api.entity.Player handle(Player p) {
            Objects.requireNonNull(p, "player");
            if (p instanceof org.bukkit.craftbukkit.entity.CraftPlayer c) return c.furnaceHandle();
            throw new IllegalArgumentException("Player implementation unknown to Furnace: " + p.getClass().getName());
        }
    }

    // ------------------------------------------------------------------ 엔티티 피해·상호작용(홀로그램 묶음)

    private static void registerEntityInteract() {
        // EntityDamageByEntityEvent 는 EntityDamageEvent 의 처리기 목록을 나눠 쓴다(Bukkit) — 짝도 하나이고, 때린 엔티티가 있으면 하위 이벤트를 만든다.
        // 이벤트 종류·DamageCause·damager 는 Paper CraftEventFactory.handleEntityDamageEvent 갈래 그대로(damageEvent).
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityDamageEvent.class, org.bukkit.event.entity.EntityDamageEvent.class,
                // 단계 값(DamageModifier)은 서버가 Paper 식으로 정해 이벤트에 실은 값, 식은 서버 단계 식(DamageModifiers).
                f -> {
                    var target = Compat.entity(f.entity());
                    var mods = f.hasModifiers() ? DamageModifiers.living(f.preview(), f.modifiers()) : DamageModifiers.base(f.damage());
                    return damageEvent(f, target, DamageModifiers.source(f), mods);
                },
                (f, b) -> {
                    // 단계 값은 Bukkit 이벤트가 이미 Paper 규칙으로 옮긴 그대로 넘긴다(서버는 그 합으로 피해를 끝낸다)
                    if (f.hasModifiers()) f.setModifiers(b.furnaceModifiers());
                    else if ((float) b.getDamage() != f.damage()) f.setDamage((float) b.getDamage());
                }, (f, b) -> {
                    if (f.hasModifiers()) b.furnaceSetModifiers(f.modifiers());
                    else if ((float) b.getDamage() != f.damage()) b.setDamage(f.damage());
                });
        // EntityCombustByBlockEvent·ByEntityEvent 는 EntityCombustEvent 의 처리기 목록을 나눠 쓴다 — 블록 쪽이면 ByBlock(칸을 모르면 블록 null),
        // 불붙인 엔티티가 있으면 ByEntity, 아니면 EntityCombustEvent(Paper 가 부르는 자리 그대로)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityCombustEvent.class, org.bukkit.event.entity.EntityCombustEvent.class,
                f -> {
                    var target = Compat.entity(f.entity());
                    if (f.byBlock()) {
                        var block = f.combusterBlock() == null ? null : Compat.block(f.combusterWorld(), f.combusterBlock());
                        return new org.bukkit.event.entity.EntityCombustByBlockEvent(block, target, f.duration());
                    }
                    if (f.combuster() != null) return new org.bukkit.event.entity.EntityCombustByEntityEvent(Compat.entity(f.combuster()), target, f.duration());
                    return new org.bukkit.event.entity.EntityCombustEvent(target, f.duration());
                },
                (f, b) -> { if (b.getDuration() != f.duration()) f.setDuration(b.getDuration()); },
                (f, b) -> { if (b.getDuration() != f.duration()) b.setDuration(f.duration()); });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerInteractEntityEvent.class, org.bukkit.event.player.PlayerInteractEntityEvent.class,
                f -> new org.bukkit.event.player.PlayerInteractEntityEvent(p(f.player()), Compat.entity(f.target()),
                        f.isMainHand() ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND),
                (f, b) -> {});
    }

    // ------------------------------------------------------------------ 블록 클릭·단축 칸·블록 갱신·화로 (FAWE 묶음)

    /** Entity.TP_RELATIVE_VELOCITY_* 비트 → Paper Relative 집합. 자리·시선 축은 이 판의 Paper 이벤트에 나오지 않는다(CraftPlayer.deltaRelativeToAPI 가 null). */
    static java.util.Set<io.papermc.paper.entity.TeleportFlag.Relative> relativeFlagSet(int bits) {
        var set = java.util.EnumSet.noneOf(io.papermc.paper.entity.TeleportFlag.Relative.class);
        if ((bits & org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_X) != 0) set.add(io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_X);
        if ((bits & org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_Y) != 0) set.add(io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Y);
        if ((bits & org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_Z) != 0) set.add(io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Z);
        if ((bits & org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_ROTATION) != 0) set.add(io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_ROTATION);
        return set;
    }

    static org.bukkit.event.player.PlayerTeleportEvent.TeleportCause teleportCause(String name) {
        try {
            return org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.valueOf(name);
        } catch (IllegalArgumentException | NullPointerException e) {
            return org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.UNKNOWN;
        }
    }

    static org.bukkit.block.BlockFace face(String f) {
        return f == null ? null : org.bukkit.block.BlockFace.valueOf(f.toUpperCase(java.util.Locale.ROOT));
    }

    /**
     * PlayerInteractEvent 의 두 결과(블록 쓰기·아이템 쓰기)를 Furnace 의 취소 하나로 합친다. CraftBukkit 이 결과를 쓰는 방식을 따른다:
     * 공기 클릭은 블록이 없어 아이템 쓰기만 본다(블록 쓰기는 처음부터 DENY 다), 왼쪽 블록 클릭은 블록 쓰기 DENY 거나 창조 모드가 아닌데
     * 아이템 쓰기 DENY 면 막는다(캐기 시작), PHYSICAL 은 블록 쓰기만 본다,
     * 오른쪽 블록 클릭은 둘 중 하나라도 DENY 면 막는다 — Furnace 는 "블록만 막고 아이템은 쓰기"를 나눠 하지 못해 더 막는 쪽을 골랐다(보호 플러그인이 새지 않게).
     */
    static boolean interactCancelled(org.bukkit.event.player.PlayerInteractEvent b) {
        var deny = org.bukkit.event.Event.Result.DENY;
        return switch (b.getAction()) {
            case LEFT_CLICK_AIR, RIGHT_CLICK_AIR -> b.useItemInHand() == deny;
            // CraftBukkit 은 PHYSICAL(밭 밟기·발판)에서 isCancelled() = 블록 쓰기 DENY 만 본다
            case PHYSICAL -> b.useInteractedBlock() == deny;
            // CraftBukkit 캐기 시작: 블록 DENY 면 멈춤 → 창조 모드는 즉시 부숨 → 아이템 DENY 면 멈춤
            case LEFT_CLICK_BLOCK -> b.useInteractedBlock() == deny
                    || (b.useItemInHand() == deny && (b.getPlayer() == null || b.getPlayer().getGameMode() != org.bukkit.GameMode.CREATIVE));
            case RIGHT_CLICK_BLOCK -> b.useInteractedBlock() == deny || b.useItemInHand() == deny;
        };
    }

    /** Furnace 쪽 취소를 Bukkit 이벤트에 보인다. 풀 때는 DENY 였던 결과만 DEFAULT 로(공기 클릭의 블록 쓰기 DENY 는 그대로 둔다 — Bukkit 원래 상태). */
    static void showInteractCancelled(org.bukkit.event.player.PlayerInteractEvent b, boolean cancelled) {
        var deny = org.bukkit.event.Event.Result.DENY;
        if (cancelled) {
            b.setUseItemInHand(deny);
            if (b.hasBlock()) b.setUseInteractedBlock(deny);
            return;
        }
        if (b.useItemInHand() == deny) b.setUseItemInHand(org.bukkit.event.Event.Result.DEFAULT);
        if (b.hasBlock() && b.useInteractedBlock() == deny) b.setUseInteractedBlock(org.bukkit.event.Event.Result.DEFAULT);
    }

    private static void lockCheckToFurnace(org.domi.furnace.api.event.block.BlockLockCheckEvent f, io.papermc.paper.event.block.BlockLockCheckEvent b) {
        var r = org.domi.furnace.api.event.block.BlockLockCheckEvent.Result.valueOf(b.getResult().name());
        if (r != f.result()) f.setResult(r);
        if (b.isUsingCustomKeyItemStack()) {
            var key = CompatItems.toFurnace(b.getKeyItem());
            if (!f.isUsingCustomKeyItem() || !Objects.equals(key, f.keyItem())) f.setKeyItem(key);
        } else if (f.isUsingCustomKeyItem()) {
            f.resetKeyItem();
        }
        var message = AdventureBridge.text(b.getLockedMessage());
        if (!Objects.equals(message, f.lockedMessage())) f.setLockedMessage(message);
        var sound = b.getLockedSound() == null ? null : AdventureBridge.sound(b.getLockedSound());
        if (!Objects.equals(sound, f.lockedSound())) f.setLockedSound(sound);
    }

    private static void lockCheckToBukkit(org.domi.furnace.api.event.block.BlockLockCheckEvent f, io.papermc.paper.event.block.BlockLockCheckEvent b) {
        var r = org.bukkit.event.Event.Result.valueOf(f.result().name());
        if (r != b.getResult()) b.setResult(r);
        if (f.isUsingCustomKeyItem()) {
            if (!b.isUsingCustomKeyItemStack() || !Objects.equals(f.keyItem(), CompatItems.toFurnace(b.getKeyItem()))) b.setKeyItem(CompatItems.copyOf(f.keyItem()));
        } else if (b.isUsingCustomKeyItemStack()) {
            b.resetKeyItem();
        }
        if (!Objects.equals(f.lockedMessage(), AdventureBridge.text(b.getLockedMessage()))) b.setLockedMessage(AdventureBridge.component(f.lockedMessage()));
        if (!Objects.equals(f.lockedSound(), b.getLockedSound() == null ? null : AdventureBridge.sound(b.getLockedSound()))) b.setLockedSound(AdventureBridge.sound(f.lockedSound()));
    }

    /** Paper 는 상호작용 이벤트에 손에 든 아이템의 살아 있는 보기를 넘긴다(플러그인이 {@code getItem()} 을 고치면 손의 아이템이 바뀐다). */
    private static org.bukkit.inventory.ItemStack handItem(org.bukkit.entity.Player player, boolean main, org.domi.furnace.api.item.ItemStack used) {
        var held = main ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand();
        return held != null && !held.getType().isAir() && used.equals(CompatItems.toFurnace(held)) ? held : CompatItems.copyOf(used);
    }

    private static void registerInteractAndBlocks() {
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerInteractEvent.class, org.bukkit.event.player.PlayerInteractEvent.class,
                f -> {
                    var action = org.bukkit.event.block.Action.valueOf(f.action().name());
                    var item = f.item() == null || f.item().isEmpty() ? null : handItem(p(f.player()), f.isMainHand(), f.item());   // CraftBukkit: 빈 손이면 null
                    var clicked = f.clickedBlock();
                    org.bukkit.block.Block block = clicked == null ? null : Compat.block(clicked.world(), clicked.pos());
                    boolean physical = f.action() == org.domi.furnace.api.event.player.PlayerInteractEvent.Action.PHYSICAL;
                    var bf = physical ? org.bukkit.block.BlockFace.SELF   // Paper PHYSICAL: 방향 null → SELF
                            : clicked == null ? org.bukkit.block.BlockFace.SOUTH : face(f.blockFace());   // CraftBukkit: 공기 클릭의 면은 SOUTH
                    var hand = physical ? null : f.isMainHand() ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND;
                    return new org.bukkit.event.player.PlayerInteractEvent(p(f.player()), action, item, block, bf, hand);
                },
                (f, b) -> {}, (f, b) -> {}, Mappings::interactCancelled, Mappings::showInteractCancelled);
        // CraftBukkit EntityPlaceEvent: 거치대·보트·광산 수레·엔드 수정. 취소하면 놓지 않고 아이템도 그대로
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPlaceEvent.class, org.bukkit.event.entity.EntityPlaceEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.EntityPlaceEvent(e, p(f.player()), Compat.block(f.entity().location().world(), f.block()),
                            face(f.blockFace()), f.isMainHand() ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND);
                },
                (f, b) -> f.setCancelled(b.isCancelled()));
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerItemHeldEvent.class, org.bukkit.event.player.PlayerItemHeldEvent.class,
                f -> new org.bukkit.event.player.PlayerItemHeldEvent(p(f.player()), f.previousSlot(), f.newSlot()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockPhysicsEvent.class, org.bukkit.event.block.BlockPhysicsEvent.class,
                f -> new org.bukkit.event.block.BlockPhysicsEvent(Compat.block(f.world(), f.pos()),
                        org.domi.furnace.api.event.LazyValue.of(f, e -> CompatBlockData.of(e.block())),
                        Compat.block(f.world(), f.sourcePos())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockFromToEvent.class, org.bukkit.event.block.BlockFromToEvent.class,
                // CraftBukkit 흐름처럼 (출발 칸, 방향) — 도착 칸은 출발 칸의 그 방향 이웃이다. 방향이 없으면 (출발, 도착) 꼴(면 SELF)
                f -> f.face() == null
                        ? new org.bukkit.event.block.BlockFromToEvent(Compat.block(f.world(), f.pos()), Compat.block(f.world(), f.toPos()))
                        : new org.bukkit.event.block.BlockFromToEvent(Compat.block(f.world(), f.pos()), face(f.face())),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockBurnEvent.class, org.bukkit.event.block.BlockBurnEvent.class,
                f -> new org.bukkit.event.block.BlockBurnEvent(Compat.block(f.world(), f.pos()),
                        f.ignitingPos() == null ? null : Compat.block(f.world(), f.ignitingPos())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockIgniteEvent.class, org.bukkit.event.block.BlockIgniteEvent.class,
                f -> new org.bukkit.event.block.BlockIgniteEvent(Compat.block(f.world(), f.pos()),
                        org.bukkit.event.block.BlockIgniteEvent.IgniteCause.valueOf(f.cause().name()),
                        f.ignitingEntity() == null ? null : f.player() != null ? p(f.player()) : Compat.entity(f.ignitingEntity()),
                        f.ignitingPos() == null ? null : Compat.block(f.world(), f.ignitingPos())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockRedstoneEvent.class, org.bukkit.event.block.BlockRedstoneEvent.class,
                f -> new org.bukkit.event.block.BlockRedstoneEvent(Compat.block(f.world(), f.pos()), f.oldCurrent(), f.newCurrent()),
                (f, b) -> {
                    if (b.getNewCurrent() != f.newCurrent()) f.setNewCurrent(b.getNewCurrent());
                }, (f, b) -> {
                    if (b.getNewCurrent() != f.newCurrent()) b.setNewCurrent(f.newCurrent());
                });
        // Paper BlockLockCheckEvent: 결과(ALLOW·DEFAULT·DENY)·따로 정한 열쇠·막힐 때의 글과 소리를 주고받는다
        EventBridge.reg(org.domi.furnace.api.event.block.BlockLockCheckEvent.class, io.papermc.paper.event.block.BlockLockCheckEvent.class,
                f -> {
                    var b = new io.papermc.paper.event.block.BlockLockCheckEvent(Compat.block(f.world(), f.pos()), p(f.player()), CompatItems.copyOf(f.heldItem()),
                            AdventureBridge.component(f.lockedMessage()), AdventureBridge.sound(f.lockedSound()));
                    lockCheckToBukkit(f, b);
                    return b;
                },
                Mappings::lockCheckToFurnace, Mappings::lockCheckToBukkit);
        EventBridge.reg(org.domi.furnace.api.event.block.LeavesDecayEvent.class, org.bukkit.event.block.LeavesDecayEvent.class,
                f -> new org.bukkit.event.block.LeavesDecayEvent(Compat.block(f.world(), f.pos())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.inventory.FurnaceBurnEvent.class, org.bukkit.event.inventory.FurnaceBurnEvent.class,
                f -> new org.bukkit.event.inventory.FurnaceBurnEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.fuel()), f.burnTime()),
                (f, b) -> {
                    if (b.getBurnTime() != f.burnTime()) f.setBurnTime(b.getBurnTime());
                    // 서버의 burning 은 "연료를 쓸지" — Paper 의 willConsumeFuel 이 false 여도 연료를 남긴다
                    boolean consume = b.isBurning() && b.willConsumeFuel();
                    if (consume != f.isBurning()) f.setBurning(consume);
                }, (f, b) -> {
                    if (b.getBurnTime() != f.burnTime()) b.setBurnTime(f.burnTime());
                    if ((b.isBurning() && b.willConsumeFuel()) != f.isBurning()) {
                        b.setBurning(f.isBurning());
                        if (f.isBurning()) b.setConsumeFuel(true);
                    }
                });
        // FurnaceExtractEvent 는 자기 처리기 목록이 없어 BlockExpEvent 목록으로 간다
        EventBridge.reg(org.domi.furnace.api.event.inventory.FurnaceExtractEvent.class, org.bukkit.event.block.BlockExpEvent.class,
                f -> new org.bukkit.event.inventory.FurnaceExtractEvent(Compat.player(f.player()), Compat.block(f.world(), f.pos()),
                        CompatItems.copyOf(f.item()).getType(), f.amount(), f.experience()),
                (f, b) -> {
                    if (b.getExpToDrop() != f.experience()) f.setExperience(b.getExpToDrop());
                }, (f, b) -> {
                    if (b.getExpToDrop() != f.experience()) b.setExpToDrop(f.experience());
                });
        // 화로 제련은 Bukkit 에서 BlockCookEvent 처리기 목록으로 간다(FurnaceSmeltEvent 는 하위 클래스). 모닥불·훈연기의 BlockCookEvent 는 아직 없다
        EventBridge.reg(org.domi.furnace.api.event.inventory.FurnaceSmeltEvent.class, org.bukkit.event.block.BlockCookEvent.class,
                f -> new org.bukkit.event.inventory.FurnaceSmeltEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.source()), CompatItems.copyOf(f.result())),
                (f, b) -> {
                    var r = b.getResult() == null ? org.domi.furnace.api.item.ItemStack.EMPTY : CompatItems.toFurnace(b.getResult());
                    if (!Objects.equals(r, f.result())) f.setResult(r);
                }, (f, b) -> {
                    var r = b.getResult() == null ? org.domi.furnace.api.item.ItemStack.EMPTY : CompatItems.toFurnace(b.getResult());
                    if (!Objects.equals(r, f.result())) b.setResult(CompatItems.copyOf(f.result()));
                });
    }

    // ------------------------------------------------------------------ 접속·RCON (LuckPerms 등 권한 플러그인이 쓰는 이벤트)

    /** "호스트:포트" — CraftBukkit 이 핸드셰이크에서 남기는 Connection.hostname 과 같은 모양. */
    private static String hostname(org.domi.furnace.api.net.PlayerConnection c) {
        return c == null ? "" : c.hostname() + ":" + c.hostPort();
    }

    private static java.net.InetAddress address(org.domi.furnace.api.net.PlayerConnection c) {
        return c == null || c.address() == null ? null : c.address().getAddress();
    }

    private static void registerLogin() {
        // Paper PlayerConnectionCloseEvent: 인증을 마친 연결이 닫힘(연결 스레드)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerConnectionCloseEvent.class, com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent(f.uniqueId(), f.name(), f.address(), true), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.class, org.bukkit.event.player.AsyncPlayerPreLoginEvent.class,
                f -> new org.bukkit.event.player.AsyncPlayerPreLoginEvent(f.name(), f.address(), f.address(), f.uniqueId(),
                        f.connection() != null && f.connection().isTransferred(), ProfileMappings.bukkit(f.profile()), hostname(f.connection())),
                (f, b) -> {
                    f.profile(ProfileMappings.data(b.getPlayerProfile()));   // Paper: 처리기가 정한 프로필로 접속을 이어 간다
                    var r = org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.Result.valueOf(b.getLoginResult().name());
                    if (r == org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED) {
                        if (f.result() != r) f.allow();
                    } else if (r != f.result() || !Objects.equals(b.getKickMessage(), Compat.legacy(f.kickMessage()))) {
                        f.disallow(r, Compat.text(b.getKickMessage() == null ? "" : b.getKickMessage()));
                    }
                },
                (f, b) -> {
                    if (!ProfileMappings.data(b.getPlayerProfile()).equals(f.profile())) b.setPlayerProfile(ProfileMappings.bukkit(f.profile()));
                    var r = org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.valueOf(f.result().name());
                    // 둘 다 허용이면 손대지 않는다 — 허용 상태에서 앞 처리기가 미리 넣은 사유(setKickMessage)를 지우지 않게
                    if (r == org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED && b.getLoginResult() == r) return;
                    String m = Compat.legacy(f.kickMessage());
                    if (b.getLoginResult() != r || !Objects.equals(b.getKickMessage(), m)) b.disallow(r, m);
                });
        // Paper canPlayerLogin: 접속 검사 뒤, 플레이어 객체가 처음 생긴 로그인 단계에서. 처음 값은 검사 결과라 만석·화이트리스트·밴을 플러그인이 풀 수 있다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerAdmitEvent.class, org.bukkit.event.player.PlayerLoginEvent.class,
                f -> {
                    var a = address(f.connection());
                    var b = new org.bukkit.event.player.PlayerLoginEvent(p(f.player()), hostname(f.connection()), a, a);
                    loginResult(f, b);
                    return b;
                },
                (f, b) -> {
                    if (b.getResult() == org.bukkit.event.player.PlayerLoginEvent.Result.ALLOWED) {
                        if (!f.isAllowed()) f.allow();
                        return;
                    }
                    var r = org.domi.furnace.api.event.player.PlayerLoginEvent.Result.valueOf(b.getResult().name());
                    if (r != f.result() || !Objects.equals(b.kickMessage(), AdventureBridge.component(f.kickMessage()))) f.disallow(r, AdventureBridge.textOrEmpty(b.kickMessage()));
                },
                Mappings::loginResult);
        EventBridge.reg(org.domi.furnace.api.event.server.RemoteServerCommandEvent.class, org.bukkit.event.server.RemoteServerCommandEvent.class,
                f -> new org.bukkit.event.server.RemoteServerCommandEvent(Compat.sender(f.sender()), f.command()),
                (f, b) -> {
                    if (!Objects.equals(b.getCommand(), f.command())) f.command(b.getCommand());
                }, (f, b) -> {
                    if (!Objects.equals(b.getCommand(), f.command())) b.setCommand(f.command());
                });
    }

    /** 이벤트용 관문 블록 상태(그 칸이 관문이 아니게 됐으면 null — 보통 EntityTeleportEvent 로). 엔티티의 region 스레드에서. */
    private static org.bukkit.block.EndGateway endGateway(String world, org.domi.furnace.api.world.BlockPos pos) {
        try {
            return Compat.block(world, pos).getState() instanceof org.bukkit.block.EndGateway g ? g : null;
        } catch (RuntimeException notReadable) {
            return null;
        }
    }

    private static org.bukkit.util.Vector vector(org.domi.furnace.api.math.Vector3d v) {
        return v == null ? new org.bukkit.util.Vector(0, 0, 0) : new org.bukkit.util.Vector(v.x(), v.y(), v.z());
    }

    private static void loginResult(org.domi.furnace.api.event.player.PlayerAdmitEvent f, org.bukkit.event.player.PlayerLoginEvent b) {
        var r = org.bukkit.event.player.PlayerLoginEvent.Result.valueOf(f.result().name());
        if (r == org.bukkit.event.player.PlayerLoginEvent.Result.ALLOWED) {
            if (b.getResult() != r) b.allow();
        } else if (b.getResult() != r || !Objects.equals(b.kickMessage(), AdventureBridge.component(f.kickMessage()))) {
            b.disallow(r, AdventureBridge.component(f.kickMessage()));
        }
    }
}
