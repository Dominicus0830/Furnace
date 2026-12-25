// 그림 변종(minecraft:painting_variant) 정의. 버전 중립이다. 크기는 블록 단위 1~16, assetId 는 클라 리소스 팩의 그림 텍스처
// (예: "myplugin:sunset" 은 textures/painting/sunset.png 를 가리킨다). 그림을 놓을 때 무작위로 나오려면 minecraft:placeable 태그에 넣는다.
// title·author 는 아이템 설명에 나오는 제목·작가다(1.21.2 부터). 없으면 null.
package org.domi.furnace.api.registry;

import org.domi.furnace.api.text.Text;

public record PaintingVariant(int width, int height, String assetId, Text title, Text author) {

    /** 제목·작가 없는 그림. */
    public PaintingVariant(int width, int height, String assetId) { this(width, height, assetId, null, null); }

    public PaintingVariant {
        if (width < 1 || width > 16 || height < 1 || height > 16) throw new IllegalArgumentException("the size must be 1~16: " + width + "x" + height);
        java.util.Objects.requireNonNull(assetId, "assetId");
    }

    /** 제목과 작가가 없는 그림. */
    public PaintingVariant(int width, int height, String assetId) { this(width, height, assetId, null, null); }
}
