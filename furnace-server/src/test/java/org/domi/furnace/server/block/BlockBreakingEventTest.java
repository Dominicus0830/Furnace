// 블록 부수기 시작 이벤트(Bukkit BlockDamageEvent·BlockDamageAbortEvent): 취소하면 시작 안 함, instaBreak 를 켜면 바로 부순다, 그만두면 abort 보고.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockBreakingEventTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    static final class Host implements BlockBreaking.Host {
        Boolean verdict = false;   // null=취소
        final List<Boolean> asked = new ArrayList<>();
        final List<Pos> aborted = new ArrayList<>();
        public void sendBlockUpdate(BlockLevel level, Pos pos) {}
        @Override public Boolean blockDamage(BlockLevel level, Pos pos, boolean insta) { asked.add(insta); return verdict; }
        @Override public void blockDamageAbort(BlockLevel level, Pos pos) { aborted.add(pos); }
    }

    @Test
    void damageEventCanCancelOrForceInstaBreakAndAbortIsReported() {
        var level = new BlockPlacementTest.TestLevel();
        Pos pos = new Pos(0, -61, 0);
        Player p = new Player(7, UUID.randomUUID(), "Breaker", null);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, true);
        p.applyMove(0.5, -60, -1.5, 0, 30, true);
        var actor = new BreakerActor(p, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36);
        var breaking = new BlockBreaking();
        var host = new Host();

        host.verdict = null;   // 취소: 부수기 시작 안 함
        breaking.handleAction(level, actor, host, pos, BlockBreaking.START_DESTROY_BLOCK, 320, true);
        assertEquals(List.of(false), host.asked, "맨손 잔디는 한 번에 못 부순다");
        assertFalse(breaking.isDestroyingBlock());

        host.verdict = false;   // 통과: 부수기 시작
        breaking.handleAction(level, actor, host, pos, BlockBreaking.START_DESTROY_BLOCK, 320, true);
        assertTrue(breaking.isDestroyingBlock());
        breaking.handleAction(level, actor, host, pos, BlockBreaking.ABORT_DESTROY_BLOCK, 320, true);
        assertEquals(List.of(pos), host.aborted);

        host.verdict = true;   // instaBreak 를 켜면 바로 부순다
        breaking.handleAction(level, actor, host, pos, BlockBreaking.START_DESTROY_BLOCK, 320, true);
        assertEquals("minecraft:air", Blocks.get().describe(level.getBlockState(pos)));
    }
}
