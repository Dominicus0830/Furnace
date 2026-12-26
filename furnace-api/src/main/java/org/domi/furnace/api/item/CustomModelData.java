// minecraft:custom_model_data. 자원 팩의 아이템 모델이 골라 쓰는 값 넷(수·참거짓·글·색 0xRRGGBB). 번호 하나만 쓰던 옛 꼴은 floats 의 첫 값이다.
package org.domi.furnace.api.item;

import java.util.List;

public record CustomModelData(List<Float> floats, List<Boolean> flags, List<String> strings, List<Integer> colors) {

    public static final CustomModelData EMPTY = new CustomModelData(List.of(), List.of(), List.of(), List.of());

    public CustomModelData {
        floats = List.copyOf(floats);
        flags = List.copyOf(flags);
        strings = List.copyOf(strings);
        colors = List.copyOf(colors);
    }

    /** 옛 텍스처 번호 하나. */
    public static CustomModelData of(int number) { return new CustomModelData(List.of((float) number), List.of(), List.of(), List.of()); }
}
