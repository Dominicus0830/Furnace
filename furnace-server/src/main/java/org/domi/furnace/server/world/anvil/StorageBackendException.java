// 플러그인 저장 백엔드가 읽기에 실패했다. 디스크의 깨진 청크와 달리 "새로 생성"으로 넘기지 않는다 — 백엔드가 잠깐 멈춘 것일 수 있어
// 새로 만들어 덮으면 백엔드의 진짜 데이터를 잃는다. 그 청크는 이번에 올라오지 않고 다음 요청 때 다시 읽는다.
package org.domi.furnace.server.world.anvil;

public final class StorageBackendException extends RuntimeException {

    public StorageBackendException(String message, Throwable cause) {
        super(message, cause);
    }
}
