// 옛 판 데이터를 올리다 실패했다(변환기 오류, 변환기가 없음, 올린 결과를 읽지 못함). 그 파일은 열지 않는다 —
// 원본을 덮어쓰지 않고 그 자리를 새로 생성하지 않는다(UnsupportedDataVersionException 을 받는 자리들이 그렇게 다룬다).
package org.domi.furnace.server.world.anvil;

import org.domi.furnace.server.i18n.Lang;

public final class DataUpgradeException extends UnsupportedDataVersionException {

    public DataUpgradeException(String what, int dataVersion, Throwable cause) {
        super(Lang.t("datafix.failed", what, dataVersion, cause == null ? "-" : cause.toString()), dataVersion);
        if (cause != null) initCause(cause);
    }
}
