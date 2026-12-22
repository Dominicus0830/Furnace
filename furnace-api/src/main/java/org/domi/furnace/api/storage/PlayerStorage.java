// 플레이어 데이터 저장 백엔드. 플러그인이 바꿔 끼우면 주 월드 폴더의 playerdata/·stats/·advancements/ 파일 대신 이것을 쓴다
// (여러 서버가 같은 DB 로 인벤토리·통계·발전 과제를 나누는 쓰임). 서버는 바닐라와 같은 내용을 같은 때에 읽고 쓴다.
package org.domi.furnace.api.storage;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * 플레이어 저장 백엔드({@link PlayerStorageProvider#open} 이 서버마다 하나 만든다).
 *
 * <p><b>내용</b>: {@link Kind#DATA} 는 바닐라 {@code playerdata/<uuid>.dat} 의 NBT 를 <b>압축하지 않은</b> 바이트(이름 빈 compound),
 * {@link Kind#STATS}·{@link Kind#ADVANCEMENTS} 는 바닐라 {@code stats/<uuid>.json}·{@code advancements/<uuid>.json} 파일과 같은 UTF-8 JSON 이다.
 *
 * <p><b>스레드</b>: 서버의 플레이어 저장 스레드·플러그인 비동기 스레드(오프라인 플레이어 읽기) 등 여러 스레드에서 온다. 스레드 안전해야 한다.
 * 한 플레이어의 저장·읽기 순서는 서버가 지킨다(퇴장 저장이 끝난 뒤 재접속 읽기).
 *
 * <p><b>실패</b>: {@link #read} 가 던지면(서버가 몇 번 다시 해 본 뒤) 서버는 빈 데이터로 시작해 덮지 않는다 — 접속은 거절되고,
 * 통계·발전 과제는 이번 접속 동안 저장하지 않는다. {@link #write} 가 던지면 바닐라 파일 쓰기 실패와 같이 로그를 남기고 다음 저장 때 다시 쓴다.
 */
public interface PlayerStorage {

    /** 저장 종류 — 바닐라 주 월드 폴더의 세 폴더. */
    enum Kind {
        /** 위치·인벤토리·엔더 상자 등 플레이어 엔티티(바닐라 {@code playerdata/<uuid>.dat}). */
        DATA,
        /** 통계(바닐라 {@code stats/<uuid>.json}). */
        STATS,
        /** 발전 과제 진행(바닐라 {@code advancements/<uuid>.json}). */
        ADVANCEMENTS
    }

    /** 그 플레이어의 바이트(없으면 null). */
    byte[] read(Kind kind, UUID player) throws IOException;

    /** 그 플레이어의 바이트를 둔다(앞 값을 바꾼다). 서버는 넘긴 배열을 다시 쓰지 않는다. */
    void write(Kind kind, UUID player, byte[] data) throws IOException;

    /** 그 종류로 저장된 플레이어 모두(Bukkit getOfflinePlayers·hasPlayedBefore). 순서는 상관없다. */
    List<UUID> list(Kind kind) throws IOException;

    /** 그 플레이어가 있는가. 기본은 {@link #read} 결과로 판단한다. */
    default boolean contains(Kind kind, UUID player) throws IOException { return read(kind, player) != null; }

    /** 마지막으로 쓴 때(밀리초, 모르면 0 — Bukkit getLastPlayed 의 예비 값). 기본은 0. */
    default long lastModified(Kind kind, UUID player) throws IOException { return 0L; }

    /**
     * 서버 백업의 기준점. 플레이어 저장 스레드에서, 기준점까지의 저장 뒤·그 뒤 저장 앞에 불리고 바로 이어 {@link StorageSnapshot#writeTo} 가 불린다.
     * null(기본)이면 플레이어 데이터는 서버 백업에 들어가지 않는다(경고를 남긴다).
     */
    default StorageSnapshot beginBackup() throws IOException { return null; }

    /** 서버가 멈출 때 마지막에 한 번. 기본은 아무것도 하지 않는다. */
    default void close() throws IOException {}
}
