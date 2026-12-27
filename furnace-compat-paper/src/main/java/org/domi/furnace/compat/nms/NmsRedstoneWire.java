package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.util.RedstoneWireTurbo;
import net.minecraft.world.level.block.RedStoneWireBlock;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * 레드스톤 가루 블록의 계산용 필드. Paper 는 이웃 신호를 읽는 동안 가루끼리의 신호를 끄는 깃발과 갱신 도우미를 블록 객체에 두지만, 블록 객체는 모든 구역이
 * 나눠 쓰므로 여기서는 스레드마다 따로 둔다(한 스레드 안에서 보이는 결과는 같다).
 */
public final class NmsRedstoneWire {

    private static final ThreadLocal<Boolean> MUTED = new ThreadLocal<>();
    private static final ThreadLocal<Map<RedStoneWireBlock, RedstoneWireTurbo>> TURBOS = ThreadLocal.withInitial(IdentityHashMap::new);

    private NmsRedstoneWire() {}

    public static boolean shouldSignal(RedStoneWireBlock wire) { return MUTED.get() == null; }

    public static void shouldSignal(RedStoneWireBlock wire, boolean signal) {
        if (signal) MUTED.remove();
        else MUTED.set(Boolean.TRUE);
    }

    public static RedstoneWireTurbo turbo(RedStoneWireBlock wire) { return TURBOS.get().computeIfAbsent(wire, RedstoneWireTurbo::new); }
}
