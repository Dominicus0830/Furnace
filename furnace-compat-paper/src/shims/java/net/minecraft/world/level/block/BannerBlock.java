package net.minecraft.world.level.block;

/** 깃발 블록. Paper 는 생성자가 색→블록 표를 채운다 — shim 은 블록을 만들지 않아 이름으로 찾는다. */
class BannerBlock {

    public static Block byColor(net.minecraft.world.item.DyeColor color) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                net.minecraft.resources.ResourceLocation.withDefaultNamespace(color.getName() + "_banner"));
    }
}
