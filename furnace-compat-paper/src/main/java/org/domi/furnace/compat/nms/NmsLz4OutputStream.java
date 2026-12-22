package org.domi.furnace.compat.nms;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** 모아 두었다가 닫을 때 서버의 LZ4 블록 형식으로 한꺼번에 눌러 쓴다(지역 파일 lz4 압축). */
public final class NmsLz4OutputStream extends ByteArrayOutputStream {

    private final OutputStream out;
    private boolean closed;

    public NmsLz4OutputStream(OutputStream out) { this.out = out; }

    @Override
    public void close() throws IOException {
        if (closed) return;
        closed = true;
        try (out) {
            out.write(org.domi.furnace.api.Furnace.server().internals().chunks().lz4Stream(toByteArray(), true));
        }
    }
}
