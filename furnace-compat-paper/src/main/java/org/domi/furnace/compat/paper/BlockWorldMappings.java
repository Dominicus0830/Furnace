// 블록·월드 쪽 Paper/Bukkit 이벤트 다리(수요순 발사 갈래). 서버가 새로 내는 Furnace 이벤트를 Bukkit 이벤트로 잇는다.
package org.domi.furnace.compat.paper;

import java.util.Objects;
import org.bukkit.block.sign.Side;

final class BlockWorldMappings {

    private BlockWorldMappings() {}

    static void register() {
        // SignChangeEvent: Paper SignBlockEntity.setMessages 뒤 적용 전에 불린다. 취소하면 글 그대로, 바뀐 줄만 반영(Objects.equals 비교).
        EventBridge.reg(org.domi.furnace.api.event.block.SignChangeEvent.class, org.bukkit.event.block.SignChangeEvent.class,
                f -> {
                    var lines = new String[f.lines().size()];
                    for (int i = 0; i < lines.length; i++) lines[i] = Compat.legacy(f.line(i));
                    return new org.bukkit.event.block.SignChangeEvent(Compat.block(f.world(), f.pos()), Compat.player(f.player()), lines,
                            f.front() ? Side.FRONT : Side.BACK);
                },
                (f, b) -> {
                    for (int i = 0; i < b.getLines().length; i++) {
                        if (!Objects.equals(Compat.legacy(f.line(i)), b.getLine(i))) f.line(i, Compat.text(b.getLine(i)));
                    }
                });
        // StructureGrowEvent(묘목 자연 성장): 놓일 블록 상태 목록을 Bukkit BlockState 로 보이고, 처리기가 빼거나 바꾼 목록을 되돌려 쓴다. 뼛가루 경로는 아직 없다.
        EventBridge.reg(org.domi.furnace.api.event.world.StructureGrowEvent.class, org.bukkit.event.world.StructureGrowEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    if (world == null) return null;
                    var states = new java.util.ArrayList<org.bukkit.block.BlockState>();
                    for (var s : f.blocks()) states.add(new org.bukkit.craftbukkit.block.CraftBlockState(s.world(), s.pos(), CompatBlockData.of(s.data())));
                    return new org.bukkit.event.world.StructureGrowEvent(new org.bukkit.Location(world, f.origin().x(), f.origin().y(), f.origin().z()),
                            org.bukkit.TreeType.valueOf(f.treeType()), f.bonemeal(), f.player() == null ? null : Compat.player(f.player()), states);
                },
                (f, b) -> {
                    var now = new java.util.ArrayList<org.domi.furnace.api.world.BlockSnapshot>();
                    for (var st : b.getBlocks()) {
                        now.add(new org.domi.furnace.api.world.BlockSnapshot(f.world(),
                                new org.domi.furnace.api.world.BlockPos(st.getX(), st.getY(), st.getZ()), ((CompatBlockData) st.getBlockData()).furnace()));
                    }
                    if (!now.equals(f.blocks())) f.setBlocks(now);
                });
    }
}
