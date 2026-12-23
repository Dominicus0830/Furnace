package org.domi.furnace.compat.nms;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** 서버가 연 창의 안쪽 메서드(베틀 무늬·부여 목록·칸 바뀜 알림): 값은 서버 창에서 읽고, 이름은 NMS 레지스트리의 Holder 로 바꾼다. */
public final class NmsMenuInner {
    private NmsMenuInner() {}

    private static Object inner(AbstractContainerMenu menu, String what, Object a, Object b) {
        return NmsPluginMenus.port().menuInner(menu.furnacePortPlayer(), menu.furnacePortContainerId(), what, a, b);
    }

    public static void updateListener(AbstractContainerMenu menu, Runnable listener) {
        inner(menu, "updateListener", Objects.requireNonNull(listener, "listener"), null);
    }

    /** 바닐라 목록처럼 못 고치는 목록. */
    public static List<Object> loomPatterns(AbstractContainerMenu menu) {
        return holders("minecraft:banner_pattern", (List<?>) inner(menu, "loomPatterns", null, null));
    }

    public static List<Object> loomPatternsFor(AbstractContainerMenu menu, ItemStack stack) {
        return holders("minecraft:banner_pattern", (List<?>) inner(menu, "loomPatternsFor", stack.furnaceValue(), null));
    }

    /** {@code holder}: NMS {@code Holder<BannerPattern>}. 서버 배너 값은 무늬를 이름으로만 들어 레지스트리에 없는 것은 거절한다. */
    public static void loomResult(AbstractContainerMenu menu, Object holder) {
        Optional<?> key = (Optional<?>) NmsMenuCalls.call(holder, "unwrapKey");
        if (key.isEmpty()) throw new UnsupportedNmsCall("LoomMenu#setupResultSlot", "a banner pattern that is not registered cannot be put on a server window");
        inner(menu, "loomResult", NmsMenuCalls.call(key.get(), "location").toString(), null);
    }

    public static List<Object> enchantments(AbstractContainerMenu menu, ItemStack stack, int slot, int cost) {
        List<?> found = (List<?>) inner(menu, "enchantments", stack.furnaceValue(), new int[] {slot, cost});
        List<Object> out = new ArrayList<>(found.size());
        try {
            var type = Class.forName("net.minecraft.world.item.enchantment.EnchantmentInstance", true, NmsMenuInner.class.getClassLoader());
            var holderType = Class.forName("net.minecraft.core.Holder", true, NmsMenuInner.class.getClassLoader());
            var make = type.getConstructor(holderType, int.class);
            for (Object entry : found) {
                Object[] pair = (Object[]) entry;
                out.add(make.newInstance(holder("minecraft:enchantment", (String) pair[0]), pair[1]));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private static List<Object> holders(String registry, List<?> names) {
        List<Object> out = new ArrayList<>(names.size());
        for (Object name : names) out.add(holder(registry, (String) name));
        return List.copyOf(out);
    }

    private static Object holder(String registry, String name) {
        // 마법 부여는 데이터 팩 레지스트리 표가 아니라 자기 손 레지스트리를 쓴다
        Object values = registry.equals("minecraft:enchantment") ? NmsEnchantments.registry()
                : NmsDataDrivenRegistries.registry(registry).orElseThrow(() -> new IllegalStateException("no registry " + registry));
        Optional<?> found = (Optional<?>) NmsMenuCalls.call(values, "getHolder", net.minecraft.resources.ResourceLocation.class,
                net.minecraft.resources.ResourceLocation.parse(name));
        return found.orElseThrow(() -> new IllegalStateException(name + " is not in " + registry));
    }
}
