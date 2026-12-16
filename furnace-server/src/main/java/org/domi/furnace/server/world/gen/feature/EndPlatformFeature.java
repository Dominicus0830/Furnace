// end_platform — 바닐라 EndPlatformFeature.createEndPlatform 이식 (5x5 흑요석 발판 + 위 3칸 공기)
package org.domi.furnace.server.world.gen.feature;

import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.EndPlatformFeature")
public final class EndPlatformFeature implements ConfiguredFeature {

    private final int obsidian;
    private final int air;

    public EndPlatformFeature(BlockRegistry registry) {
        this.obsidian = registry.defaultStateId("minecraft:obsidian");
        this.air = registry.defaultStateId("minecraft:air");
    }

    @Override
    public boolean place(FeatureWorldView view, WorldgenRandom random, int x, int y, int z) {
        createEndPlatform(view, x, y, z);
        return true;
    }

    /**
     * dropBlocks=false 경로(월드젠). 이미 같은 블록이면 건드리지 않는다.
     * BlockState.is(Block) 은 블록 종류 비교인데, 흑요석·공기는 속성이 없어 state id 비교가 곧 블록 비교다
     * (air/cave_air/void_air 는 서로 다른 블록이라 id 비교 그대로가 바닐라와 같다).
     */
    /**
     * 살아 있는 레벨 경로(엔드 포털 도착): createEndPlatform(level, center, dropBlocks, entity). 같은 블록이 아닌 칸을 z → x → y 순으로 모으고(흑요석/공기),
     * entity 가 있으면 PortalCreateEvent(END_PLATFORM)를 부른다(취소면 아무것도 안 한다). dropBlocks 면 모인 칸을 모두 먼저 부숴 떨군 뒤(destroyBlock)
     * 한꺼번에 놓는다(플래그 3) — Paper 의 BlockStateListPopulator 순서. entity 가 없으면(월드 생성·엔티티 없는 호출) 이벤트를 부르지 않는다.
     */
    public static void createEndPlatform(org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos center, boolean dropBlocks, Object entity) {
        int obsidian = org.domi.furnace.server.block.B.id("minecraft:obsidian"), air = org.domi.furnace.server.block.B.id("minecraft:air");
        var changes = new java.util.ArrayList<org.domi.furnace.server.plugin.GameEvents.PortalBlock>();
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy < 3; dy++) {
                    var p = new org.domi.furnace.server.block.Pos(center.x() + dx, center.y() + dy, center.z() + dz);
                    int block = dy == -1 ? obsidian : air;
                    if (!org.domi.furnace.server.block.B.is(level.getBlockState(p), block)) {
                        changes.add(new org.domi.furnace.server.plugin.GameEvents.PortalBlock(p, org.domi.furnace.server.block.B.defaultState(block)));
                    }
                }
            }
        }
        if (entity != null && !level.gameEvents().portalCreate(level.dimension(), changes, org.domi.furnace.server.plugin.GameEvents.PORTAL_END_PLATFORM, entity)) return;
        if (dropBlocks) for (var c : changes) level.destroyBlock(c.pos(), true);
        for (var c : changes) level.setBlock(c.pos(), c.state(), 3);
    }

    public void createEndPlatform(FeatureWorldView view, int ox, int oy, int oz) {
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy < 3; dy++) {
                    int wx = ox + dx, wy = oy + dy, wz = oz + dz;
                    int want = dy == -1 ? obsidian : air;
                    if (view.getBlock(wx, wy, wz) != want) view.setBlock(wx, wy, wz, want);
                }
            }
        }
    }
}
