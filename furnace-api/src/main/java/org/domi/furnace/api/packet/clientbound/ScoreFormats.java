// 점수판 패킷이 같이 쓰는 방식·자리 번호 → 상수 변환.
package org.domi.furnace.api.packet.clientbound;

final class ScoreFormats {

    private ScoreFormats() {}

    /** 와이어 방식 번호 → 상수. 모르는 번호는 거부. */
    static <E extends Enum<E>> E method(E[] values, int method) {
        if (method < 0 || method >= values.length) throw new IllegalArgumentException("unknown method: " + method);
        return values[method];
    }
}
