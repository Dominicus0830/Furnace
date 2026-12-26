// 바닐라 EndGatewayBlock: 엔드 관문. 닿기에는 반응하지 않고, 블록 엔티티의 틱이 칸에 걸친 것을 같은 레벨의 출구로 보낸다.
// Furnace 는 출구 쪽 청크가 다른 region 스레드 소유이고 아직 없을 수 있어 청크를 비동기로 올린 뒤 그 region 스레드에서 도착 칸을 찾는다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.i18n.Lang;
import java.util.function.BiConsumer;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.EndGatewayBlockEntity;

@VanillaPort("net.minecraft.world.level.block.EndGatewayBlock")
public class EndGatewayBlock extends BaseEntityBlock {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(EndGatewayBlock.class);
    /** 출구를 만들 때 walk 가 멈춘 청크 둘레로 올릴 반경(블록): 섬(±7)·가장 높은 블록(±16)·관문(±1)이 다 들어간다. */
    private static final int BUILD_RADIUS = 32;

    public EndGatewayBlock(int block) { super(block); }

    @Override
    public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(Pos pos, int state) { return new EndGatewayBlockEntity(pos, state); }

    /** canBeReplaced(state, fluid): 언제나 거짓. */
    @Override
    public boolean canBeReplaced(int state, int fluidType) { return false; }

    /**
     * 도착 칸을 정한다: 출구(없으면 만들고 관문에 기록)를 정한 뒤 출구 둘레 청크를 올려 그 region 스레드에서 찾아 arrive(레벨, 칸)를 부른다.
     * 정하지 못하면 arrive(null, null)(어느 스레드든). 관문이 있는 region 스레드에서 부른다.
     */
    public static void findArrival(ChunkLevel level, Pos pos, BiConsumer<ChunkLevel, Pos> arrive) {
        LevelServices.DimensionTravel travel = level.dimensionTravel();
        if (travel == null || !(level.getBlockEntity(pos) instanceof EndGatewayBlockEntity g)) {
            arrive.accept(null, null);
            return;
        }
        boolean exact = g.exactTeleport();
        g.withExit(level, exit -> {
            if (exit == null) {
                arrive.accept(null, null);
                return;
            }
            boolean ex = g.exitPortal() != null ? g.exactTeleport() : exact;
            travel.withLoadedChunks(exit.x(), exit.z(), ex ? 0 : 5, lvl -> {
                Pos at = null;
                if (lvl != null) {
                    try {
                        at = ex ? exit : EndGatewayBlockEntity.findExitPosition(lvl, exit);
                    } catch (RuntimeException e) {
                        log.error(Lang.t("gateway.arrival-failed", exit), e);
                    }
                }
                arrive.accept(at == null ? null : lvl, at);
            });
        }, () -> makeExit(travel, pos, g));
    }

    /** 출구 만들기(findOrCreateValidTeleportPos → 10 위에 관문): 청크를 하나씩 올리며 walk 를 진행하고, 끝나면 원천 칸 region 에 돌려준다. */
    private static void makeExit(LevelServices.DimensionTravel travel, Pos gateway, EndGatewayBlockEntity waiting) {
        EndGatewayBlockEntity.ExitWalk walk = new EndGatewayBlockEntity.ExitWalk(gateway);
        walkStep(travel, gateway, walk, exit -> travel.runAtSource(gateway.x(), gateway.z(), src -> {
            EndGatewayBlockEntity self = src != null && src.getBlockEntity(gateway) instanceof EndGatewayBlockEntity g ? g : null;
            waiting.finishExit(src, self, exit);
        }));
    }

    private static void walkStep(LevelServices.DimensionTravel travel, Pos gateway, EndGatewayBlockEntity.ExitWalk walk,
                                 java.util.function.Consumer<Pos> done) {
        int cx = walk.chunkX(), cz = walk.chunkZ();
        travel.withLoadedChunks(cx << 4, cz << 4, 0, lvl -> {
            if (lvl == null) {
                done.accept(null);
                return;
            }
            boolean finished;
            try {
                finished = walk.feed(EndGatewayBlockEntity.isChunkEmpty(lvl, cx, cz));
            } catch (RuntimeException e) {
                log.error(Lang.t("gateway.exit-chunk-failed", gateway), e);
                done.accept(null);
                return;
            }
            if (!finished) {
                walkStep(travel, gateway, walk, done);
                return;
            }
            int fx = walk.chunkX(), fz = walk.chunkZ();
            travel.withLoadedChunks((fx << 4) + 8, (fz << 4) + 8, BUILD_RADIUS, lvl2 -> {
                if (lvl2 == null) {
                    done.accept(null);
                    return;
                }
                Pos exit;
                try {
                    exit = EndGatewayBlockEntity.buildExit(lvl2, walk, gateway);
                } catch (RuntimeException e) {
                    log.error(Lang.t("gateway.exit-create-failed", gateway), e);
                    exit = null;
                }
                done.accept(exit);
            });
        });
    }
}
