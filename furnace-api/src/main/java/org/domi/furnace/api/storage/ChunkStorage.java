// 월드 하나(차원 하나)의 청크·엔티티·POI 저장 백엔드. 플러그인이 바꿔 끼우면 바닐라 지역 파일(region/·entities/·poi/ 의 .mca) 대신 이것을 쓴다.
// 서버는 바닐라와 같은 NBT 를 같은 때에 읽고 쓴다 — 바뀌는 것은 바이트를 두는 곳뿐이다.
package org.domi.furnace.api.storage;

import java.io.IOException;

/**
 * 청크 저장 백엔드({@link WorldStorageProvider#open} 이 월드마다 하나 만든다).
 *
 * <p><b>내용</b>: 서버가 넘기고 받는 바이트는 바닐라 지역 파일 안의 청크 하나와 같은, <b>압축하지 않은</b> NBT(이름 빈 compound, 바닐라
 * {@code NbtIo.write} 형식)다. 백엔드는 이 바이트를 해석할 필요 없이 그대로 두었다가 돌려주면 된다. 압축은 백엔드 마음이다.
 *
 * <p><b>스레드</b>: 서버의 IO 스레드들이 부른다(틱 스레드가 아니다). 같은 지역(32×32 청크, 바닐라 .mca 하나)의 호출은 한 줄로 넣은 순서대로 오고,
 * 다른 지역끼리는 동시에 온다. 그래서 구현은 스레드 안전해야 한다. 느린 백엔드는 그 줄의 저장·불러오기를 그만큼 늦춘다(디스크가 느린 것과 같다 —
 * 서버는 기다리고, 데이터를 버리지 않는다).
 *
 * <p><b>실패</b>: {@link #read} 가 던지면 그 청크는 이번에 올라오지 않고(새로 생성하지도, 덮어쓰지도 않는다) 다음 요청 때 다시 읽는다.
 * 읽은 바이트가 깨진 NBT 면 바닐라 지역 파일의 깨진 청크와 같이 다룬다(로그 후 새로 생성). {@link #write} 가 던지면 바닐라 디스크 쓰기 실패와 같이
 * 다시 시도하고, 끝내 실패하면 저장 실패로 센다(청크는 더럽힌 채 남아 다음 저장이 다시 쓴다).
 */
public interface ChunkStorage {

    /** 저장 종류 — 바닐라 RegionFileType 과 같은 세 폴더. */
    enum Kind {
        /** 블록·바이옴·블록 엔티티·예약 틱 등 청크 본체(바닐라 {@code region/}). */
        CHUNK("region"),
        /** 청크의 엔티티 묶음(바닐라 {@code entities/}). */
        ENTITIES("entities"),
        /** 마을 주민 일터·침대·포털 같은 관심 지점(바닐라 {@code poi/}). */
        POI("poi");

        private final String folder;

        Kind(String folder) { this.folder = folder; }

        /** 바닐라 저장 폴더 이름(region·entities·poi). */
        public String folder() { return folder; }
    }

    /** 그 청크의 NBT 바이트(없으면 null). */
    byte[] read(Kind kind, int chunkX, int chunkZ) throws IOException;

    /** 그 청크의 NBT 바이트를 둔다(같은 청크의 앞 값을 바꾼다). nbt 는 서버가 다시 쓰지 않으니 그대로 쥐어도 된다. */
    void write(Kind kind, int chunkX, int chunkZ, byte[] nbt) throws IOException;

    /** 그 청크가 있는가(포털 목적지 찾기·Bukkit isChunkGenerated 등). 기본은 {@link #read} 결과로 판단한다. */
    default boolean contains(Kind kind, int chunkX, int chunkZ) throws IOException { return read(kind, chunkX, chunkZ) != null; }

    /**
     * 그 청크를 지운다(없던 청크면 아무것도 하지 않는다). 서버 스스로는 지우지 않고, 플러그인이 월드 저장 파일의 청크를 직접 지울 때만 불린다.
     * 기본은 지원하지 않는다는 예외 — 부른 플러그인에게 쓰기 실패로 전해지고 저장된 값은 그대로 남는다.
     */
    default void delete(Kind kind, int chunkX, int chunkZ) throws IOException {
        throw new IOException("this chunk storage cannot delete chunks: " + getClass().getName());
    }

    /**
     * 지금까지 받은 쓰기를 오래 남는 곳에 내린다(바닐라 {@code save-all flush}·서버 종료 때). 종류마다 한 번씩, 여러 번 불릴 수 있다.
     * 기본은 아무것도 하지 않는다.
     */
    default void flush() throws IOException {}

    /**
     * 서버 백업의 기준점. 틱을 붙잡고 기준점까지의 저장이 모두 {@link #write} 된 뒤에 한 번 불리므로 <b>짧게</b> 끝낸다(트랜잭션 잡기 따위).
     * 돌려준 것의 {@link StorageSnapshot#writeTo} 는 틱이 다시 돈 뒤 불리고, 그 사이의 write 는 담으면 안 된다.
     * null(기본)이면 이 백엔드의 데이터는 서버 백업에 들어가지 않는다(경고를 남긴다).
     */
    default StorageSnapshot beginBackup() throws IOException { return null; }

    /** 월드를 내리거나 서버가 멈출 때 마지막에 한 번. 그 뒤로는 부르지 않는다. 기본은 아무것도 하지 않는다. */
    default void close() throws IOException {}
}
