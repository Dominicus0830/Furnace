// Paper 이벤트 중 Furnace 이벤트와 이어지는 것을 모은 다리 짝(P-event 묶음). Mappings.registerAll 에서 부른다.
package org.domi.furnace.compat.paper;

import org.bukkit.entity.Player;

final class PaperEventMappings {

    private PaperEventMappings() {}

    private static Player p(org.domi.furnace.api.entity.Player f) { return Compat.player(f); }

    static void register() {
        registerPlayer();
        registerWorld();
    }

    private static void registerPlayer() {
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
