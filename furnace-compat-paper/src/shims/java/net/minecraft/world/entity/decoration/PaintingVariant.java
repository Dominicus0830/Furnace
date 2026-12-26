package net.minecraft.world.entity.decoration;

/** 그림 무늬(Mojang 이름 shim, 엔티티 데이터 설계 D4-3): 픽셀 단위 가로·세로. 값은 {@link org.domi.furnace.compat.nms.NmsVariants#paintings()} 의 것이다. */
class PaintingVariant {

    private final int width;
    private final int height;

    public PaintingVariant(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int getWidth() { return width; }

    public int getHeight() { return height; }
}
