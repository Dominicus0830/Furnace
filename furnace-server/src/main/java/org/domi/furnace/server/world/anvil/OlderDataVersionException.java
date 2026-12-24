// 올려 읽지 못하는 옛 판 데이터를 열지 않는다(A05-04). 옛 판은 바닐라·Paper 처럼 읽으면서 올리지만(DataUpgrade),
// 1.18 앞 지형(청크·level.dat)은 높이 범위가 달라 바닐라처럼 올리려면 아래쪽을 새로 만드는 생성기가 있어야 한다 — Furnace 에는 없어
// 빈 청크로 보이거나 다시 생성해 덮게 된다. 그래서 읽지도, 새로 생성해 덮지도 않는다.
// 탈출구(-Dfurnace.ignoreOlderWorldDataVersion=true)는 그 손실을 알고 올리지 않은 채 여는 사람용이다.
package org.domi.furnace.server.world.anvil;

import org.domi.furnace.server.i18n.Lang;

public final class OlderDataVersionException extends UnsupportedDataVersionException {

    public static final int CURRENT = AnvilChunkCodec.DATA_VERSION;
    /**
     * 바닐라 1.21.1 DataFixers(azx)의 마지막 스키마가 3945 라서 3945~3954(1.21 계열) 데이터는 바닐라도 변환 없이 읽는다 — 그 이상이면 통과.
     * 3944 이하부터 픽서가 일한다(DataUpgrade).
     */
    public static final int MIN_READABLE = 3945;
    public static final String IGNORE_PROPERTY = "furnace.ignoreOlderWorldDataVersion";

    public OlderDataVersionException(String what, int dataVersion) {
        super(Lang.t("anvil.older-data-version", what, dataVersion, MIN_READABLE, IGNORE_PROPERTY), dataVersion);
    }

    public static boolean ignored() {
        return Boolean.getBoolean(IGNORE_PROPERTY);
    }
}
