package net.minecraft.nbt;

import java.io.BufferedOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * 바닐라 이진 NBT 읽기·쓰기(Mojang 이름). 동작은 Paper 1.20.1(바이트코드 대조)과 같다: 뿌리는 이름 있는 묶음이어야 하고
 * ("Root tag must be a named compound tag"), 끝 태그 뿌리는 0 한 바이트, 압축은 gzip, Paper 처럼 네트워크 버퍼 스트림에서 읽으면 읽은 바이트도 한도에 센다.
 * 방문자({@code parse})는 껍데기 멤버다.
 */
public class NbtIo {

    public NbtIo() {}

    public static CompoundTag readCompressed(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            return readCompressed(in);
        }
    }

    public static CompoundTag readCompressed(InputStream stream) throws IOException {
        try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(stream)))) {
            return read(in, NbtAccounter.UNLIMITED);
        }
    }

    public static void writeCompressed(CompoundTag nbt, File file) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) {
            writeCompressed(nbt, out);
        }
    }

    public static void writeCompressed(CompoundTag nbt, OutputStream stream) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(stream)))) {
            write(nbt, out);
        }
    }

    public static void write(CompoundTag nbt, File file) throws IOException {
        try (FileOutputStream stream = new FileOutputStream(file); DataOutputStream out = new DataOutputStream(stream)) {
            write(nbt, out);
        }
    }

    /** 바닐라 {@code read(File)}: 파일이 없으면 null, 압축 없이 읽는다(한도 없음). */
    public static CompoundTag read(File file) throws IOException {
        if (!file.exists()) return null;
        try (FileInputStream stream = new FileInputStream(file); DataInputStream in = new DataInputStream(stream)) {
            return read(in, NbtAccounter.UNLIMITED);
        }
    }

    public static CompoundTag read(DataInput input) throws IOException { return read(input, NbtAccounter.UNLIMITED); }

    public static CompoundTag read(DataInput input, NbtAccounter accounter) throws IOException {
        if (input instanceof io.netty.buffer.ByteBufInputStream in) input = new DataInputStream(new org.spigotmc.LimitStream(in, accounter));
        Tag tag = readUnnamedTag(input, 0, accounter);
        if (tag instanceof CompoundTag c) return c;
        throw new IOException("Root tag must be a named compound tag");
    }

    public static void write(CompoundTag nbt, DataOutput output) throws IOException { writeUnnamedTag(nbt, output); }

    public static void writeUnnamedTag(Tag nbt, DataOutput output) throws IOException {
        output.writeByte(nbt.getId());
        if (nbt.getId() != Tag.TAG_END) {
            output.writeUTF("");
            nbt.write(output);
        }
    }

    private static Tag readUnnamedTag(DataInput input, int depth, NbtAccounter accounter) throws IOException {
        byte id = input.readByte();
        if (id == Tag.TAG_END) return EndTag.INSTANCE;
        input.skipBytes(input.readUnsignedShort());   // 뿌리 이름(바닐라 StringTag.skipString)
        try {
            return TagTypes.getType(id).load(input, depth, accounter);
        } catch (IOException e) {
            throw NbtBinary.reported(e, null, id);
        }
    }
}
