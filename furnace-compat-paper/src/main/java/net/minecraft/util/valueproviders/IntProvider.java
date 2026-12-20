package net.minecraft.util.valueproviders;

/** 바닐라 정수 공급자(Mojang 이름 shim, NMS shim 5c): 난수로 정수 하나를 고른다. {@link UniformInt}·{@link ConstantInt} 가 있다. */
public abstract class IntProvider {

    public IntProvider() {}

    /** 생성기 전용 — 전체 껍데기 하위 클래스(BiasedToBottomInt 등)의 컴파일용 틀이 부른다. */
    protected IntProvider(org.domi.furnace.compat.nms.ShimCtor tag) {}

    public abstract int sample(net.minecraft.util.RandomSource random);

    public abstract int getMinValue();

    public abstract int getMaxValue();
}
