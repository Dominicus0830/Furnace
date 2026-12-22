package com.velocitypowered.natives.compression;

import com.google.common.base.Preconditions;
import com.velocitypowered.natives.util.BufferPreference;
import io.netty.buffer.ByteBuf;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** JDK zlib 로 압축하고 푼다. */
public class JavaVelocityCompressor implements VelocityCompressor {

    public static final VelocityCompressorFactory FACTORY = JavaVelocityCompressor::new;

    private static final int GROW = 8192;

    private final Deflater deflater;
    private final Inflater inflater = new Inflater();
    private boolean disposed;

    private JavaVelocityCompressor(int level) { this.deflater = new Deflater(level); }

    @Override
    public void inflate(ByteBuf source, ByteBuf destination, int uncompressedSize) throws DataFormatException {
        check(source, destination);
        try {
            int start = source.readerIndex();
            inflater.setInput(source.nioBuffer());
            while (!inflater.finished() && inflater.getBytesWritten() < uncompressedSize) {
                if (!destination.isWritable()) destination.ensureWritable(GROW);
                int at = destination.writerIndex();
                destination.writerIndex(at + inflater.inflate(destination.nioBuffer(at, destination.writableBytes())));
            }
            if (!inflater.finished()) throw new DataFormatException("Received a deflate stream that was too large, wanted " + uncompressedSize);
            source.readerIndex(start + inflater.getTotalIn());
        } finally {
            inflater.reset();
        }
    }

    @Override
    public void deflate(ByteBuf source, ByteBuf destination) throws DataFormatException {
        check(source, destination);
        try {
            int start = source.readerIndex();
            deflater.setInput(source.nioBuffer());
            deflater.finish();
            while (!deflater.finished()) {
                if (!destination.isWritable()) destination.ensureWritable(GROW);
                int at = destination.writerIndex();
                destination.writerIndex(at + deflater.deflate(destination.nioBuffer(at, destination.writableBytes())));
            }
            source.readerIndex(start + deflater.getTotalIn());
        } finally {
            deflater.reset();
        }
    }

    private void check(ByteBuf source, ByteBuf destination) {
        Preconditions.checkState(!disposed, "Object already disposed");
        Preconditions.checkArgument(source.nioBufferCount() == 1, "source has multiple backing buffers");
        Preconditions.checkArgument(destination.nioBufferCount() == 1, "destination has multiple backing buffers");
    }

    @Override
    public void close() {
        disposed = true;
        deflater.end();
        inflater.end();
    }

    @Override
    public BufferPreference preferredBufferType() { return BufferPreference.DIRECT_PREFERRED; }
}
