// Paper 이벤트 중 Furnace 이벤트와 이어지는 것을 모은 다리 짝(P-event 묶음). Mappings.registerAll 에서 부른다.
package org.domi.furnace.compat.paper;

import org.bukkit.entity.Player;

public final class PaperEventMappings {

    private PaperEventMappings() {}

    private static Player p(org.domi.furnace.api.entity.Player f) { return Compat.player(f); }

    static void register() {
        registerPlayer();
        registerWorld();
        registerServer();
    }

    private static org.bukkit.event.player.PlayerStatisticIncrementEvent statisticIncrement(org.domi.furnace.api.event.player.PlayerStatisticIncrementEvent f) {
        return statisticIncrement(p(f.player()), f.stat(), f.initialValue(), f.newValue());
    }

    /** 통계 이름(서버의 것)으로 만드는 증가 이벤트. Bukkit 에 없는 통계와 Paper 가 이벤트를 내지 않는 통계(이동 거리·시간)면 null. */
    public static org.bukkit.event.player.PlayerStatisticIncrementEvent statisticIncrement(org.bukkit.entity.Player player, String stat, int initialValue, int newValue) {
        var st = BukkitStatistics.bukkitStatistic(stat);
        if (st == null) return null;
        switch (st.name()) {
            case "AVIATE_ONE_CM", "BOAT_ONE_CM", "CLIMB_ONE_CM", "CROUCH_ONE_CM", "FALL_ONE_CM", "FLY_ONE_CM", "HORSE_ONE_CM", "MINECART_ONE_CM",
                 "PIG_ONE_CM", "PLAY_ONE_MINUTE", "SNEAK_TIME", "SPRINT_ONE_CM", "STRIDER_ONE_CM", "SWIM_ONE_CM", "TIME_SINCE_DEATH", "TIME_SINCE_REST",
                 "TOTAL_WORLD_TIME", "WALK_ONE_CM", "WALK_ON_WATER_ONE_CM", "WALK_UNDER_WATER_ONE_CM" -> { return null; }
            default -> { }
        }
        if (st.getType() == org.bukkit.Statistic.Type.UNTYPED) return new org.bukkit.event.player.PlayerStatisticIncrementEvent(player, st, initialValue, newValue);
        var key = BukkitStatistics.statisticValueKey(stat);
        if (key == null) return null;
        if (st.getType() == org.bukkit.Statistic.Type.ENTITY) {
            var et = org.bukkit.Registry.ENTITY_TYPE.get(key);
            return et == null ? null : new org.bukkit.event.player.PlayerStatisticIncrementEvent(player, st, initialValue, newValue, et);
        }
        var m = org.bukkit.Registry.MATERIAL.get(key);
        return m == null ? null : new org.bukkit.event.player.PlayerStatisticIncrementEvent(player, st, initialValue, newValue, m);
    }

    private static org.bukkit.potion.PotionEffectType effectType(String key) {
        var k = key == null ? null : org.bukkit.NamespacedKey.fromString(key);
        return k == null ? null : org.bukkit.potion.PotionEffectType.getByKey(k);
    }

    private static String effectKey(org.bukkit.potion.PotionEffectType t) { return t == null ? null : t.getKey().toString(); }

    private static void registerPlayer() {
        // Paper PlayerPickupExperienceEvent: 취소하면 구슬이 남는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerPickupExperienceEvent.class, com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent.class,
                f -> Compat.entity(f.orb()) instanceof org.bukkit.entity.ExperienceOrb o ? new com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent(p(f.player()), o) : null,
                (f, b) -> {});
        // Paper PlayerBedFailEnterEvent: 취소·폭발 여부·메시지(Adventure)를 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerBedFailEnterEvent.class, io.papermc.paper.event.player.PlayerBedFailEnterEvent.class,
                f -> new io.papermc.paper.event.player.PlayerBedFailEnterEvent(p(f.player()),
                        io.papermc.paper.event.player.PlayerBedFailEnterEvent.FailReason.valueOf(f.reason().name()), Compat.block(f.world(), f.bed()),
                        f.willExplode(), f.message() == null ? null : AdventureBridge.component(f.message())),
                (f, b) -> {
                    if (b.getWillExplode() != f.willExplode()) f.willExplode(b.getWillExplode());
                    f.message(b.getMessage() == null ? null : AdventureBridge.text(b.getMessage()));
                },
                (f, b) -> { if (f.willExplode() != b.getWillExplode()) b.setWillExplode(f.willExplode()); });
        // Bukkit PlayerLinksSendEvent: 이 접속자에게 보낼 링크 사본을 플러그인이 바꾸고, 바뀐 목록을 돌려받는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerLinksSendEvent.class, org.bukkit.event.player.PlayerLinksSendEvent.class,
                f -> new org.bukkit.event.player.PlayerLinksSendEvent(CraftConnections.configuration(p(f.player())), org.bukkit.craftbukkit.CraftServerLinks.detachedOf(f.links())),
                (f, b) -> f.links(((org.bukkit.craftbukkit.CraftServerLinks) b.getLinks()).furnaceLinks()));
        // Paper PlayerLaunchProjectileEvent: 월드에 넣기 전 발사체(스폰 이벤트와 같은 핸들), 취소·아이템 소모 여부
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerLaunchProjectileEvent.class, com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent.class,
                f -> Compat.entity(f.projectile()) instanceof org.bukkit.entity.Projectile pr
                        ? new com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent(p(f.player()), CompatItems.copyOf(f.item()), pr) : null,
                (f, b) -> f.consumeItem(b.shouldConsume()),
                (f, b) -> b.setShouldConsume(f.consumeItem()));
        // Paper PlayerShearEntityEvent: 깎기 직전, 손 · 취소 (깎기 전리품 목록은 Paper 기본 목록을 비운 채 넘긴다 — 아직 서버가 안 읽는다)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerShearEntityEvent.class, org.bukkit.event.player.PlayerShearEntityEvent.class,
                f -> new org.bukkit.event.player.PlayerShearEntityEvent(p(f.player()), Compat.entity(f.entity()), CompatItems.copyOf(f.item()),
                        f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND,
                        new java.util.ArrayList<>()),
                (f, b) -> { });
        // Paper PlayerElytraBoostEvent: 월드에 넣기 전 폭죽, 손, 취소·아이템 소모 여부
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerElytraBoostEvent.class, com.destroystokyo.paper.event.player.PlayerElytraBoostEvent.class,
                f -> Compat.entity(f.firework()) instanceof org.bukkit.entity.Firework fw
                        ? new com.destroystokyo.paper.event.player.PlayerElytraBoostEvent(p(f.player()), CompatItems.copyOf(f.item()), fw,
                                f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND) : null,
                (f, b) -> f.consumeItem(b.shouldConsume()),
                (f, b) -> b.setShouldConsume(f.consumeItem()));
        // Paper PlayerArmSwingEvent: Bukkit PlayerAnimationEvent 의 하위 — 부모 목록에 묶인다. 취소하면 휘두르기를 보내지 않는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerArmSwingEvent.class, io.papermc.paper.event.player.PlayerArmSwingEvent.class,
                f -> new io.papermc.paper.event.player.PlayerArmSwingEvent(p(f.player()),
                        f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND),
                (f, b) -> {});
        // Bukkit PlayerStatisticIncrementEvent: 이동·시간 통계(Paper 가 거르는 20개)와 대응 없는 통계는 부르지 않는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerStatisticIncrementEvent.class, org.bukkit.event.player.PlayerStatisticIncrementEvent.class,
                f -> statisticIncrement(f), (f, b) -> {});
        // Paper PlayerChangeBeaconEffectEvent: 취소, 효과 둘(없으면 null), 지불 소모 여부를 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerChangeBeaconEffectEvent.class, io.papermc.paper.event.player.PlayerChangeBeaconEffectEvent.class,
                f -> new io.papermc.paper.event.player.PlayerChangeBeaconEffectEvent(p(f.player()), effectType(f.primary()), effectType(f.secondary()), Compat.block(f.world(), f.beacon())),
                (f, b) -> {
                    f.primary(effectKey(b.getPrimary()));
                    f.secondary(effectKey(b.getSecondary()));
                    f.consumeItem(b.willConsumeItem());
                });
        // Paper GenericGameEvent: 취소와 바꾼 알림 반경을 돌려준다. 게임 이벤트가 레지스트리에 없으면 건너뛴다
        EventBridge.reg(org.domi.furnace.api.event.world.GenericGameEvent.class, org.bukkit.event.world.GenericGameEvent.class,
                f -> {
                    var key = org.bukkit.NamespacedKey.fromString(f.event());
                    var ge = key == null ? null : org.bukkit.GameEvent.getByKey(key);
                    if (ge == null) return null;
                    return new org.bukkit.event.world.GenericGameEvent(ge, Compat.location(f.location()), f.entity() == null ? null : Compat.entity(f.entity()), f.radius(), false);
                },
                (f, b) -> { if (b.getRadius() != f.radius()) f.radius(b.getRadius()); },
                (f, b) -> { if (f.radius() != b.getRadius()) b.setRadius(f.radius()); });
        // Paper PlayerPostRespawnEvent: 리스폰을 마친 뒤 알림(취소 없음)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerPostRespawnEvent.class, com.destroystokyo.paper.event.player.PlayerPostRespawnEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerPostRespawnEvent(p(f.player()), Compat.location(f.respawnedLocation()), f.isBedSpawn(), f.isAnchorSpawn(), f.isMissingRespawnBlock(),
                        org.bukkit.event.player.PlayerRespawnEvent.RespawnReason.valueOf(f.reason().name())), (f, b) -> {});
        // Paper PlayerDeepSleepEvent: 취소하면 이번 잠은 깊이 잠들지 않는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerDeepSleepEvent.class, io.papermc.paper.event.player.PlayerDeepSleepEvent.class,
                f -> new io.papermc.paper.event.player.PlayerDeepSleepEvent(p(f.player())), (f, b) -> {});
        // Paper PlayerAttackEntityCooldownResetEvent(LivingEntity.actuallyHurt): 취소하면 공격 쿨다운을 초기화하지 않는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerAttackEntityCooldownResetEvent.class,
                com.destroystokyo.paper.event.player.PlayerAttackEntityCooldownResetEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerAttackEntityCooldownResetEvent(p(f.player()), Compat.entity(f.attackedEntity()), f.cooledAttackStrength()),
                (f, b) -> {});
        // Paper PlayerBedEnterEvent: 검사 결과(result)와 useBed 가 오간다. 취소 규칙(DENY 이거나 DEFAULT 인데 OK 가 아님)은 두 이벤트가 같다.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerBedEnterEvent.class, org.bukkit.event.player.PlayerBedEnterEvent.class,
                f -> new org.bukkit.event.player.PlayerBedEnterEvent(p(f.player()), Compat.block(f.bed().world(), f.bed().pos()),
                        org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult.valueOf(f.result().name())),
                (f, b) -> {
                    var now = org.domi.furnace.api.event.player.PlayerBedEnterEvent.UseBed.valueOf(b.useBed().name());
                    if (now != f.useBed()) f.setUseBed(now);
                },
                (f, b) -> b.setUseBed(org.bukkit.event.Event.Result.valueOf(f.useBed().name())));
        // Paper PlayerAdvancementDoneEvent: message 는 Component(null 이면 알리지 않음). 되돌려 쓰는 값은 message 하나다.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerAdvancementDoneEvent.class, org.bukkit.event.player.PlayerAdvancementDoneEvent.class,
                f -> {
                    // 과제는 id 로 가리키고 읽을 때 서버 목록에서 찾는다(CraftAdvancement) — 방금 달성한 과제라 목록에 있다
                    return new org.bukkit.event.player.PlayerAdvancementDoneEvent(p(f.player()), new org.bukkit.craftbukkit.advancement.CraftAdvancement(f.advancement()), f.message() == null ? null : AdventureBridge.component(f.message()));
                },
                (f, b) -> f.setMessage(b.message() == null ? null : AdventureBridge.text(b.message())),
                (f, b) -> b.message(f.message() == null ? null : AdventureBridge.component(f.message())));
        // Paper PlayerFishEvent: hook·caught 는 서버 엔티티, 취소·경험치 되돌리기, 낚시 손(hand).
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerFishEvent.class, org.bukkit.event.player.PlayerFishEvent.class,
                f -> {
                    if (f.hook() == null || !(Compat.entity(f.hook()) instanceof org.bukkit.entity.FishHook hook)) return null;
                    var caught = f.caught() == null ? null : Compat.entity(f.caught());
                    // 손: Paper 처럼 FISHING·CAUGHT_*·IN_GROUND·REEL_IN 에서만 있고 입질 쪽 세 상태는 null
                    var hand = f.hand() == null ? null : f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND
                            ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND;
                    var b = new org.bukkit.event.player.PlayerFishEvent(p(f.player()), caught, hook, hand,
                            org.bukkit.event.player.PlayerFishEvent.State.valueOf(f.state().name()));
                    b.setExpToDrop(f.expToDrop());
                    return b;
                },
                (f, b) -> f.setExpToDrop(b.getExpToDrop()),
                (f, b) -> b.setExpToDrop(f.expToDrop()));
    }

    /** 상태 조회를 보낸 쪽(Paper StatusClient): 주소·핸드셰이크 프로토콜·접속 주소. */
    private record PingClient(java.net.InetSocketAddress address, int protocol, java.net.InetSocketAddress virtualHost) implements com.destroystokyo.paper.network.StatusClient {
        @Override public java.net.InetSocketAddress getAddress() { return address; }
        @Override public int getProtocolVersion() { return protocol; }
        @Override public java.net.InetSocketAddress getVirtualHost() { return virtualHost; }
    }

    private static java.util.List<org.domi.furnace.api.event.server.ServerListPingEvent.Sample> pingSample(com.destroystokyo.paper.event.server.PaperServerListPingEvent b) {
        var out = new java.util.ArrayList<org.domi.furnace.api.event.server.ServerListPingEvent.Sample>();
        for (var i : b.getListedPlayers()) out.add(new org.domi.furnace.api.event.server.ServerListPingEvent.Sample(i.name(), i.id()));
        return out;
    }

    private static void registerServer() {
        // Paper UnknownCommandEvent: 문법 오류 문구(null 이면 보내지 않음)를 처리기가 바꿀 수 있다
        EventBridge.reg(org.domi.furnace.api.event.server.UnknownCommandEvent.class, org.bukkit.event.command.UnknownCommandEvent.class,
                f -> new org.bukkit.event.command.UnknownCommandEvent(Compat.sender(f.sender()), f.commandLine(),
                        f.message() == null ? null : AdventureBridge.component(f.message())),
                (f, b) -> f.message(b.message() == null ? null : AdventureBridge.text(b.message())),
                (f, b) -> {});
        // Paper ServerTickStartEvent·ServerTickEndEvent (전역 스레드, 값 되돌리기 없음)
        EventBridge.reg(org.domi.furnace.api.event.server.ServerTickStartEvent.class, com.destroystokyo.paper.event.server.ServerTickStartEvent.class,
                f -> new com.destroystokyo.paper.event.server.ServerTickStartEvent(f.tickNumber()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.server.ServerTickEndEvent.class, com.destroystokyo.paper.event.server.ServerTickEndEvent.class,
                f -> new com.destroystokyo.paper.event.server.ServerTickEndEvent(f.tickNumber(), f.tickDurationMillis(), f.timeRemainingNanos()), (f, b) -> {});
        // Paper PlayerHandshakeEvent: 처리기가 failed 로 두면 failMessage 로 끊는다. (Paper 의 취소=처리기가 포워딩을 맡음 — 아직 서버에 적용하지 않는다, user-todo 참고)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerHandshakeEvent.class, com.destroystokyo.paper.event.player.PlayerHandshakeEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerHandshakeEvent(f.originalHandshake() == null ? "" : f.originalHandshake(),
                        f.socketHostname() == null ? "127.0.0.1" : f.socketHostname(), false),
                (f, b) -> { if (b.isFailed()) f.kickMessage(AdventureBridge.text(b.failMessage())); },
                (f, b) -> {},
                com.destroystokyo.paper.event.player.PlayerHandshakeEvent::isFailed, (b, c) -> b.setFailed(c));
        // Spigot PlayerSpawnLocationEvent: 접속 첫 위치(없는 차원이면 서버가 무시한다)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerSpawnLocationEvent.class, org.spigotmc.event.player.PlayerSpawnLocationEvent.class,
                f -> new org.spigotmc.event.player.PlayerSpawnLocationEvent(p(f.player()), Compat.location(f.spawnLocation())),
                (f, b) -> { var now = Compat.location(b.getSpawnLocation()); if (!now.equals(f.spawnLocation())) f.spawnLocation(now); },
                (f, b) -> { var cur = Compat.location(f.spawnLocation()); if (!cur.equals(b.getSpawnLocation())) b.setSpawnLocation(cur); });
        // Paper PaperServerListPingEvent(= Bukkit ServerListPingEvent 처리기도 받는다): 네트워크 스레드에서, 취소하면 응답 없이 연결을 닫는다.
        EventBridge.reg(org.domi.furnace.api.event.server.ServerListPingEvent.class, org.bukkit.event.server.ServerListPingEvent.class,
                f -> {
                    var addr = f.address() == null ? java.net.InetAddress.getLoopbackAddress() : f.address();
                    var vhost = f.hostname() == null ? null : java.net.InetSocketAddress.createUnresolved(f.hostname(), f.hostPort());
                    var b = new com.destroystokyo.paper.event.server.PaperServerListPingEvent(new PingClient(new java.net.InetSocketAddress(addr, 0), f.clientProtocol(), vhost),
                            AdventureBridge.component(f.motd()), f.numPlayers(), f.maxPlayers(), f.versionName(), f.protocol(), null);
                    b.setHidePlayers(f.hidePlayers());
                    for (var e : f.sample()) b.getListedPlayers().add(new com.destroystokyo.paper.event.server.PaperServerListPingEvent.ListedPlayerInfo(e.name(), e.id()));
                    return b;
                },
                (f, bb) -> {
                    var b = (com.destroystokyo.paper.event.server.PaperServerListPingEvent) bb;
                    if (!AdventureBridge.text(b.motd()).toJson().equals(f.motd().toJson())) f.setMotd(AdventureBridge.text(b.motd()));
                    if (!b.shouldHidePlayers() && b.getNumPlayers() != f.numPlayers()) f.setNumPlayers(b.getNumPlayers());
                    if (!b.shouldHidePlayers() && b.getMaxPlayers() != f.maxPlayers()) f.setMaxPlayers(b.getMaxPlayers());
                    if (b.shouldHidePlayers() != f.hidePlayers()) f.setHidePlayers(b.shouldHidePlayers());
                    if (!b.getVersion().equals(f.versionName())) f.setVersionName(b.getVersion());
                    if (b.getProtocolVersion() != f.protocol()) f.setProtocol(b.getProtocolVersion());
                    var now = pingSample(b);
                    if (!now.equals(f.sample())) { f.sample().clear(); f.sample().addAll(now); }
                    if (b.isCancelled() != f.isCancelled()) f.setCancelled(b.isCancelled());
                },
                (f, bb) -> {
                    var b = (com.destroystokyo.paper.event.server.PaperServerListPingEvent) bb;
                    // 앞선 Furnace 처리기가 바꾼 값을 먼저 보인다(바뀐 것만 — push 가 낡은 값을 되쓰지 않게)
                    if (!AdventureBridge.text(b.motd()).toJson().equals(f.motd().toJson())) b.motd(AdventureBridge.component(f.motd()));
                    if (b.shouldHidePlayers() != f.hidePlayers()) b.setHidePlayers(f.hidePlayers());
                    if (!f.hidePlayers() && b.getNumPlayers() != f.numPlayers()) b.setNumPlayers(f.numPlayers());
                    if (!f.hidePlayers() && b.getMaxPlayers() != f.maxPlayers()) b.setMaxPlayers(f.maxPlayers());
                    if (!b.getVersion().equals(f.versionName())) b.setVersion(f.versionName());
                    if (b.getProtocolVersion() != f.protocol()) b.setProtocolVersion(f.protocol());
                    if (!pingSample(b).equals(f.sample())) {
                        b.getListedPlayers().clear();
                        for (var e : f.sample()) b.getListedPlayers().add(new com.destroystokyo.paper.event.server.PaperServerListPingEvent.ListedPlayerInfo(e.name(), e.id()));
                    }
                    if (b.isCancelled() != f.isCancelled()) b.setCancelled(f.isCancelled());
                });
    }

    private static void registerWorld() {
        // Paper WeatherChangeEvent·ThunderChangeEvent·TimeSkipEvent: 값이 같으면 부르지 않고(서버가 거른다), 취소하면 바뀌지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.world.WeatherChangeEvent.class, org.bukkit.event.weather.WeatherChangeEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    return world == null ? null : new org.bukkit.event.weather.WeatherChangeEvent(world, f.to(),
                            org.bukkit.event.weather.WeatherChangeEvent.Cause.valueOf(f.cause().name()));
                },
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.world.ThunderChangeEvent.class, org.bukkit.event.weather.ThunderChangeEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    return world == null ? null : new org.bukkit.event.weather.ThunderChangeEvent(world, f.to(),
                            org.bukkit.event.weather.ThunderChangeEvent.Cause.valueOf(f.cause().name()));
                },
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.world.TimeSkipEvent.class, org.bukkit.event.world.TimeSkipEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    return world == null ? null : new org.bukkit.event.world.TimeSkipEvent(world,
                            org.bukkit.event.world.TimeSkipEvent.SkipReason.valueOf(f.reason().name()), f.skipAmount());
                },
                (f, b) -> f.setSkipAmount(b.getSkipAmount()),
                (f, b) -> b.setSkipAmount(f.skipAmount()));
        // Paper LightningStrikeEvent: 번개가 월드에 들어가기 전. 취소하면 번개가 생기지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.entity.LightningStrikeEvent.class, org.bukkit.event.weather.LightningStrikeEvent.class,
                f -> {
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.LightningStrike bolt)) return null;
                    return new org.bukkit.event.weather.LightningStrikeEvent(bolt.getWorld(), bolt,
                            org.bukkit.event.weather.LightningStrikeEvent.Cause.valueOf(f.cause().name()));
                },
                (f, b) -> {});
        // Paper PortalCreateEvent: blocks 는 만들어질 블록 상태(바뀔 순서·새 값), entity 는 원인 엔티티(없으면 null). 취소하면 만들지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.world.PortalCreateEvent.class, org.bukkit.event.world.PortalCreateEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    if (world == null) return null;
                    var states = new java.util.ArrayList<org.bukkit.block.BlockState>(f.blocks().size());
                    for (var b : f.blocks()) states.add(BlockStateSnapshots.of(b.world(), b.pos(), b.data()));
                    return new org.bukkit.event.world.PortalCreateEvent(states, world, f.entity() == null ? null : Compat.entity(f.entity()),
                            org.bukkit.event.world.PortalCreateEvent.CreateReason.valueOf(f.reason().name()));
                },
                (f, b) -> {});
    }
}
