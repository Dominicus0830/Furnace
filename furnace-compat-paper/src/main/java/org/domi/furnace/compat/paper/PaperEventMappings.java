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
        // Paper PlayerBedEnterEvent: 취소 = useBed==DENY(또는 DEFAULT 인데 결과가 OK 가 아님). Furnace 는 모든 검사를 통과해 잠들기 직전(OK)에만 알린다.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerBedEnterEvent.class, org.bukkit.event.player.PlayerBedEnterEvent.class,
                f -> new org.bukkit.event.player.PlayerBedEnterEvent(p(f.player()), Compat.block(f.bed().world(), f.bed().pos()),
                        org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult.OK),
                (f, b) -> {});
        // Paper PlayerAdvancementDoneEvent: message 는 Component(null 이면 알리지 않음). 되돌려 쓰는 값은 message 하나다.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerAdvancementDoneEvent.class, org.bukkit.event.player.PlayerAdvancementDoneEvent.class,
                f -> {
                    // 과제는 id 로 가리키고 읽을 때 서버 목록에서 찾는다(CraftAdvancement) — 방금 달성한 과제라 목록에 있다
                    return new org.bukkit.event.player.PlayerAdvancementDoneEvent(p(f.player()), new org.bukkit.craftbukkit.advancement.CraftAdvancement(f.advancement()), f.message() == null ? null : AdventureBridge.component(f.message()));
                },
                (f, b) -> f.setMessage(b.message() == null ? null : AdventureBridge.text(b.message())),
                (f, b) -> b.message(f.message() == null ? null : AdventureBridge.component(f.message())));
        // Paper PlayerFishEvent: hook·caught 는 서버 엔티티, 취소·경험치 되돌리기. 낚시 손(hand)은 Furnace 이벤트가 알려 주지 않아 null 이다.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerFishEvent.class, org.bukkit.event.player.PlayerFishEvent.class,
                f -> {
                    if (f.hook() == null || !(Compat.entity(f.hook()) instanceof org.bukkit.entity.FishHook hook)) return null;
                    var caught = f.caught() == null ? null : Compat.entity(f.caught());
                    var b = new org.bukkit.event.player.PlayerFishEvent(p(f.player()), caught, hook, null,
                            org.bukkit.event.player.PlayerFishEvent.State.valueOf(f.state().name()));
                    b.setExpToDrop(f.expToDrop());
                    return b;
                },
                (f, b) -> f.setExpToDrop(b.getExpToDrop()),
                (f, b) -> b.setExpToDrop(f.expToDrop()));
    }

    private static void registerWorld() {
        // Paper PortalCreateEvent(FIRE): blocks 는 채워질 지옥문 블록 상태(축은 칸 배치에서 읽는다). 취소하면 지옥문이 생기지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.world.PortalCreateEvent.class, org.bukkit.event.world.PortalCreateEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    if (world == null || f.blocks().isEmpty()) return null;
                    boolean sameX = f.blocks().stream().allMatch(q -> q.x() == f.blocks().get(0).x());
                    var data = org.domi.furnace.api.world.BlockData.of("minecraft:nether_portal").with("axis", sameX ? "z" : "x");
                    var states = new java.util.ArrayList<org.bukkit.block.BlockState>(f.blocks().size());
                    for (var pos : f.blocks()) states.add(BlockStateSnapshots.of(f.world(), pos, data));
                    return new org.bukkit.event.world.PortalCreateEvent(states, world, null,
                            org.bukkit.event.world.PortalCreateEvent.CreateReason.valueOf(f.reason().name()));
                },
                (f, b) -> {});
    }
}
