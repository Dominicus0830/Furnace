package net.minecraft.world.level.block.state.properties;

import java.util.List;
import java.util.Optional;

/** 참/거짓 속성(Mojang 이름 shim, N0). 값 순서 [true, false] 는 바닐라 1.21.3 과 같다. */
class BooleanProperty {

    private final List<Boolean> values = List.of(true, false);

    private BooleanProperty(String name) { super(name, Boolean.class); }

    public static BooleanProperty create(String name) { return new BooleanProperty(name); }

    @Override
    public List<Boolean> getPossibleValues() { return values; }

    @Override
    public Optional<Boolean> getValue(String name) {
        return "true".equals(name) || "false".equals(name) ? Optional.of(Boolean.valueOf(name)) : Optional.empty();
    }

    @Override
    public String getName(Boolean value) { return value.toString(); }

    @Override
    public int getInternalIndex(Boolean value) { return value.booleanValue() ? 0 : 1; }
}
