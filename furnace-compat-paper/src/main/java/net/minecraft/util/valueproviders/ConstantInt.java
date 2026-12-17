package net.minecraft.util.valueproviders;

/** 바닐라 ConstantInt: 늘 같은 값(난수를 쓰지 않는다). 차원 타입의 몬스터 스폰 빛이 한 값일 때 이 모양이다. */
public class ConstantInt extends IntProvider {

    public static final ConstantInt ZERO = new ConstantInt(0);

    private final int value;

    private ConstantInt(int value) { this.value = value; }

    public static ConstantInt of(int value) { return value == 0 ? ZERO : new ConstantInt(value); }

    public int getValue() { return value; }

    @Override
    public int sample(net.minecraft.util.RandomSource random) { return value; }

    @Override
    public int getMinValue() { return value; }

    @Override
    public int getMaxValue() { return value; }

    @Override
    public String toString() { return Integer.toString(value); }
}
