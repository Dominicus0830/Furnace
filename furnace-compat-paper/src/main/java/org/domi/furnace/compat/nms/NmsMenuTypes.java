package org.domi.furnace.compat.nms;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import org.domi.furnace.api.Furnace;

/**
 * 창 종류 레지스트리 shim(내장 {@code minecraft:menu}). 번호 순서는 서버 내장 레지스트리 목록이고 값은 이름마다 하나인 {@link MenuType#furnaceOf}.
 * 값은 처음 읽을 때 채운다.
 */
public final class NmsMenuTypes {

    private NmsMenuTypes() {}

    private static final NmsMappedRegistry<MenuType<?>> REGISTRY = new NmsMappedRegistry<>(Registries.MENU);

    static {
        REGISTRY.fillOnFirstRead(reg -> {
            var ids = Furnace.server().gameRegistries().builtIn("minecraft:menu");
            if (ids.isEmpty()) throw new IllegalStateException("the server did not provide the menu type registry list");
            for (String id : ids) reg.add(ResourceLocation.parse(id), MenuType.furnaceOf(id));
        });
    }

    public static Registry<MenuType<?>> registry() { return REGISTRY; }
}
