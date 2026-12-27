// 플레이어 틱의 순서와 묶음(바닐라 1.20.1): 효과 → 쓰던 아이템 → 허기 → 체력·경험치 패킷 → 바뀐 엔티티 데이터 한 묶음. 효과 색은 다음 효과 틱에
// 바뀌고, 같은 틱에 제자리로 돌아온 흡수도 다시 보낸다. 행동 패킷은 그 앞에 온 시선으로 돈다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlayerTickPacketOrderTest {

    private final PlayerVitalsTest.TestEnv env = new PlayerVitalsTest.TestEnv();
    private final Player p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());

    @BeforeEach
    void setUp() {
        p.vitals().env(env);
        tick(() -> { });
        env.trackerPackets.clear();
    }

    private void tick(Runnable useItem) {
        p.vitals().tick(PlayerVitalsTest.DRY, PlayerVitals.TickParts.FULL, useItem);
        p.syncLivingFlags();
    }

    /** 보는 사람에게 간 엔티티 데이터 묶음들의 칸 번호(줄 세움). */
    private List<List<Integer>> data() {
        List<List<Integer>> out = new ArrayList<>();
        for (var k : env.trackerPackets) {
            if (k instanceof SetEntityData d) out.add(d.items().stream().map(SetEntityData.Item::index).sorted().toList());
        }
        env.trackerPackets.clear();
        return out;
    }

    private void absorption() { p.vitals().addEffect(new MobEffectInstance(MobEffect.ABSORPTION, 2400, 0)); }

    @Test
    void absorptionGoesNowAndEffectColorOnTheNextTick() {
        p.usingHand = 0;
        tick(() -> { });
        data();
        tick(() -> { p.usingHand = -1; absorption(); });
        assertEquals(List.of(List.of(LivingEntity.DATA_LIVING_FLAGS, SetEntityData.PLAYER_ABSORPTION)), data());
        tick(() -> { });
        assertEquals(List.of(List.of(10)), data(), "효과 색은 다음 효과 틱에");
    }

    @Test
    void reapplyingAbsorptionSendsItAgain() {
        tick(this::absorption);
        tick(() -> { });
        data();
        tick(this::absorption);   // 4 → 0 → 4
        assertEquals(List.of(List.of(SetEntityData.PLAYER_ABSORPTION)), data());
    }

    @Test
    void actionSeesTheLookThatArrivedBeforeIt() {
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.pushCheckedMove(new PlayerMoveValidator.Check(false, true, 0.5, -60, 0.5, 30, -20), true);
        int seq = p.movesPushed();
        p.withPacketLook(30, -20, seq, () -> { assertEquals(30f, p.yaw()); assertEquals(-20f, p.pitch()); });
        assertEquals(-20f, p.pitch(), "검증이 뒤따라 같은 시선을 넣는다");

        // 행동이 줄에서 기다리는 사이 뒤에 온 시선까지 처리됐으면, 행동은 옛 시선으로 돌고 지금 시선은 그대로
        p.pushCheckedMove(new PlayerMoveValidator.Check(false, true, 0.5, -60, 0.5, 90, 10), true);
        while (p.pollMove() != null) { }
        p.applyRotation(90, 10, true);
        p.withPacketLook(30, -20, seq, () -> assertEquals(-20f, p.pitch()));
        assertEquals(90f, p.yaw());
        assertEquals(10f, p.pitch());
    }
}
