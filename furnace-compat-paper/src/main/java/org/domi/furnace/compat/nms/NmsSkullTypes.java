package org.domi.furnace.compat.nms;

import java.util.AbstractMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.SkullBlock;

/**
 * 바닐라 SkullBlock.Type.TYPES(이름 → 머리 종류, 12-22): SkullBlock.Types 상수 생성자가 채운다. 바닐라에서는 블록 표를 만들 때 이미 차 있으므로,
 * 읽을 때 Types 를 먼저 초기화한다. 넣기는 그 생성자 안에서 부르므로 초기화를 부르지 않는다(잠금 없이 두어 클래스 초기화와 맞물려 멈추지 않는다).
 */
public final class NmsSkullTypes extends AbstractMap<String, SkullBlock.Type> {

    private final Map<String, SkullBlock.Type> map = new ConcurrentHashMap<>();

    private NmsSkullTypes() {}

    public static Map<String, SkullBlock.Type> table() { return new NmsSkullTypes(); }

    private Map<String, SkullBlock.Type> filled() {
        SkullBlock.Types.values();
        return map;
    }

    @Override public SkullBlock.Type put(String name, SkullBlock.Type type) { return map.put(name, type); }
    @Override public SkullBlock.Type get(Object name) { return name == null ? null : filled().get(name); }
    @Override public boolean containsKey(Object name) { return name != null && filled().containsKey(name); }
    @Override public Set<Entry<String, SkullBlock.Type>> entrySet() { return filled().entrySet(); }
}
