package com.destroystokyo.paper;

/** Paper PaperSkinParts: client_information 의 보이는 스킨 부위 비트(1 망토, 2 겉옷, 4 왼소매, 8 오른소매, 16 왼바지, 32 오른바지, 64 모자). */
public class PaperSkinParts implements SkinParts {

    private final int raw;

    public PaperSkinParts(int raw) { this.raw = raw; }

    @Override public boolean hasCapeEnabled() { return (this.raw & 1) == 1; }
    @Override public boolean hasJacketEnabled() { return (this.raw & 2) == 2; }
    @Override public boolean hasLeftSleeveEnabled() { return (this.raw & 4) == 4; }
    @Override public boolean hasRightSleeveEnabled() { return (this.raw & 8) == 8; }
    @Override public boolean hasLeftPantsEnabled() { return (this.raw & 16) == 16; }
    @Override public boolean hasRightPantsEnabled() { return (this.raw & 32) == 32; }
    @Override public boolean hasHatsEnabled() { return (this.raw & 64) == 64; }
    @Override public int getRaw() { return this.raw; }
}
