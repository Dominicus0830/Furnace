// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface FoodProperties extends io.papermc.paper.datacomponent.BuildableDataComponent<FoodProperties, FoodProperties.Builder> {
    static io.papermc.paper.datacomponent.item.FoodProperties.Builder food() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.food(); }
    int nutrition();
    float saturation();
    boolean canAlwaysEat();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.FoodProperties> {
        io.papermc.paper.datacomponent.item.FoodProperties.Builder canAlwaysEat(boolean flag);
        io.papermc.paper.datacomponent.item.FoodProperties.Builder saturation(float amount);
        io.papermc.paper.datacomponent.item.FoodProperties.Builder nutrition(int value);
    }
}
