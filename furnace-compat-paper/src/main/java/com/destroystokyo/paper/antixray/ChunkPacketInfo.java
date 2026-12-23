package com.destroystokyo.paper.antixray;

import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.Palette;

/**
 * 청크 패킷 본문의 구역별 자리표(Paper 모양, 2026-12-23). 광물 숨기기 플러그인이 여기서 비트 수·팔레트·자료 배열이 시작하는 버퍼 자리를 읽어 바이트를
 * 고친다. 값은 {@code ClientboundLevelChunkPacketData.extractChunkData} 가 쓰면서 채운다. Furnace 가 스스로 보내는 청크 패킷은 이 길을 타지 않는다.
 */
public class ChunkPacketInfo<T> {

    private final ClientboundLevelChunkWithLightPacket chunkPacket;
    private final LevelChunk chunk;
    private final int[] bits;
    private final Object[] palettes;
    private final int[] indexes;
    private final Object[][] presetValues;
    private byte[] buffer;

    public ChunkPacketInfo(ClientboundLevelChunkWithLightPacket chunkPacket, LevelChunk chunk) {
        this.chunkPacket = chunkPacket;
        this.chunk = chunk;
        int sections = chunk.getSectionsCount();
        this.bits = new int[sections];
        this.palettes = new Object[sections];
        this.indexes = new int[sections];
        this.presetValues = new Object[sections][];
    }

    public ClientboundLevelChunkWithLightPacket getChunkPacket() { return chunkPacket; }

    public LevelChunk getChunk() { return chunk; }

    public byte[] getBuffer() { return buffer; }

    public void setBuffer(byte[] buffer) { this.buffer = buffer; }

    public int getBits(int section) { return bits[section]; }

    public void setBits(int section, int value) { bits[section] = value; }

    @SuppressWarnings("unchecked")
    public Palette<T> getPalette(int section) { return (Palette<T>) palettes[section]; }

    public void setPalette(int section, Palette<T> palette) { palettes[section] = palette; }

    public int getIndex(int section) { return indexes[section]; }

    public void setIndex(int section, int index) { indexes[section] = index; }

    @SuppressWarnings("unchecked")
    public T[] getPresetValues(int section) { return (T[]) presetValues[section]; }

    public void setPresetValues(int section, T[] values) { presetValues[section] = values; }

    /** Paper: 비트 수가 0(값 하나)인 구역은 고칠 자료가 없다. */
    public boolean isWritten(int section) { return bits[section] != 0; }
}
