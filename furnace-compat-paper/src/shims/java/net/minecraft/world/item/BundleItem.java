package net.minecraft.world.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** 꾸러미(1.21.3): 열린 모습 모델 이름은 아이템 이름에서 나온다(바닐라 등록 17종 모두 {@code <이름>_open_front/back}). */
class BundleItem {

    public ResourceLocation openFrontModel() { return furnaceModel("_open_front"); }

    public ResourceLocation openBackModel() { return furnaceModel("_open_back"); }

    private ResourceLocation furnaceModel(String suffix) { return ResourceLocation.withDefaultNamespace(BuiltInRegistries.ITEM.getKey((Item) (Object) this).getPath() + suffix); }
}
