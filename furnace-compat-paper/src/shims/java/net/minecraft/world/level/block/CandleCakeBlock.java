package net.minecraft.world.level.block;

/** 초 꽂은 케이크. Paper 는 생성자가 초→케이크 표를 채운다 — shim 은 블록 이름(초 이름 + {@code _cake})으로 찾는다. */
class CandleCakeBlock {

    public static net.minecraft.world.level.block.state.BlockState byCandle(CandleBlock candle) {
        var name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(candle);
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getValue(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(name.getNamespace(), name.getPath() + "_cake"))
                .defaultBlockState();
    }
}
