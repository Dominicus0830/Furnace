package net.minecraft.stats;

/** {@code new RecipeBook()}: 서버와 이어지지 않은 제 레시피 책(바닐라 생성자). 1.21.3 부터 창 설정(열림·거르기)만 든다 — 아는 레시피는 {@link ServerRecipeBook}. */
class RecipeBook {

    private RecipeBookSettings furnaceOwnSettings;

    /** 생성기 전용 생성자(바닐라에 없음) — 서버 것을 보는 하위 클래스가 쓴다. */
    protected RecipeBook(org.domi.furnace.compat.nms.ShimCtor tag) { super(); }

    public RecipeBook() {
        super();
        furnaceOwnSettings = new RecipeBookSettings();
    }

    /** 호환 모듈 전용: 제 칸(서버 책 보기면 null). */
    public RecipeBookSettings furnaceOwnSettings() { return furnaceOwnSettings; }
}
