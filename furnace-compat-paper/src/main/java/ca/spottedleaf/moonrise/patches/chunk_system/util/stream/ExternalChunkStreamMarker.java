package ca.spottedleaf.moonrise.patches.chunk_system.util.stream;

import java.io.DataInputStream;

/**
 * 따로 저장된 큰 청크(.mcc)를 읽는 스트림이라는 표시(Paper Moonrise). Paper 는 JDK 의 {@code FilterInputStream.in} 을 리플렉션으로 꺼내 한 겹을 벗기지만,
 * java.base 가 열려 있지 않은 보통 기동에서는 그 필드를 못 열어 받은 스트림을 그대로 쓴다 — 여기서는 늘 그 길이다(읽히는 내용은 같다).
 */
public class ExternalChunkStreamMarker extends DataInputStream {

    public ExternalChunkStreamMarker(DataInputStream in) { super(in); }
}
