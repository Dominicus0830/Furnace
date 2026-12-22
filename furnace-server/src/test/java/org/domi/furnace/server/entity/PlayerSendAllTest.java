// 여러 패킷을 이벤트 루프 작업 하나로 보내기: 하나씩 보낸 것과 같은 차례이고, 하나가 예외를 내도 나머지는 나간다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.MoveEntityRot;
import org.domi.furnace.server.net.protocol.play.SetHeadRotation;
import org.junit.jupiter.api.Test;

class PlayerSendAllTest {

    private static final class Broken implements Packet {
        @Override public int id() { return SetHeadRotation.ID; }

        @Override public void write(ByteBuf buf) { throw new IllegalStateException("깨진 패킷"); }
    }

    /** 나간 패킷마다 {패킷 번호, 엔티티 번호}. */
    private static List<List<Integer>> sent(EmbeddedChannel ch) {
        List<List<Integer>> out = new ArrayList<>();
        ByteBuf b;
        while ((b = ch.readOutbound()) != null) {
            out.add(List.of(Types.readVarInt(b), Types.readVarInt(b)));
            b.release();
        }
        return out;
    }

    @Test
    void sameFramesAsSendingOneByOne() {
        List<Packet> packets = List.of(new MoveEntityRot(7, 10, 0, true), new SetHeadRotation(7, 10), new MoveEntityRot(300, 20, 5, false));
        var one = new EmbeddedChannel();
        var all = new EmbeddedChannel();
        Player a = new Player(1, new UUID(0, 1), "A", one), b = new Player(2, new UUID(0, 2), "B", all);
        for (Packet p : packets) a.send(p);
        b.sendAll(packets);
        one.runPendingTasks();
        all.runPendingTasks();
        var want = sent(one);
        assertEquals(3, want.size());
        assertEquals(want, sent(all));
        b.sendAll(List.of());
        all.runPendingTasks();
        assertEquals(List.of(), sent(all));
    }

    @Test
    void brokenPacketDoesNotStopTheRest() {
        var ch = new EmbeddedChannel();
        Player p = new Player(1, new UUID(0, 1), "A", ch);
        try {
            p.sendAll(List.of(new SetHeadRotation(5, 0), new Broken(), new SetHeadRotation(6, 0)));
            ch.runPendingTasks();
        } catch (IllegalStateException expected) {
            // 시험용 채널은 작업의 예외를 그대로 던진다(실제 이벤트 루프는 기록만 한다)
        }
        ch.flush();
        assertEquals(List.of(List.of(SetHeadRotation.ID, 5), List.of(SetHeadRotation.ID, 6)), sent(ch));
    }
}
