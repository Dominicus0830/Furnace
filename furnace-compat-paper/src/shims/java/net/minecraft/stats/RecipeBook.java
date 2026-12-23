package net.minecraft.stats;

import net.minecraft.resources.ResourceLocation;

/** {@code new RecipeBook()}: 서버와 이어지지 않은 제 레시피 책(바닐라 생성자). 읽기·쓰기 몸통은 Paper 것이 이 칸들로 돈다. */
class RecipeBook {

    private java.util.Set<ResourceLocation> furnaceOwnKnown;
    private java.util.Set<ResourceLocation> furnaceOwnHighlight;
    private RecipeBookSettings furnaceOwnSettings;

    /** 생성기 전용 생성자(바닐라에 없음) — 서버 것을 보는 하위 클래스가 쓴다. */
    protected RecipeBook(org.domi.furnace.compat.nms.ShimCtor tag) { super(); }

    public RecipeBook() {
        super();
        furnaceOwnKnown = new java.util.HashSet<>();
        furnaceOwnHighlight = new java.util.HashSet<>();
        furnaceOwnSettings = new RecipeBookSettings();
    }

    /** 호환 모듈 전용: 제 칸(서버 책 보기면 null). */
    public java.util.Set<ResourceLocation> furnaceOwnKnown() { return furnaceOwnKnown; }

    public java.util.Set<ResourceLocation> furnaceOwnHighlight() { return furnaceOwnHighlight; }

    public RecipeBookSettings furnaceOwnSettings() { return furnaceOwnSettings; }
}
