package org.domi.furnace.compat.nms;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.Level;

/**
 * 필드 리다이렉트 {@code CraftingMenu.access}: 플러그인이 만든 창은 생성자가 넣은 값, 서버가 연 창의 보기는 그 창이 매인 블록(제작대) 자리로 만든 값이다
 * (자리가 없으면 Paper {@code ContainerLevelAccess.NULL}). 바닐라처럼 창 객체마다 늘 같은 객체를 준다.
 */
public final class NmsMenuAccess {

    private NmsMenuAccess() {}

    private static final Map<CraftingMenu, ContainerLevelAccess> ACCESS = Collections.synchronizedMap(new WeakHashMap<>());

    public static ContainerLevelAccess access(CraftingMenu menu) {
        ContainerLevelAccess known = ACCESS.get(menu);
        if (known != null || !menu.furnaceServerView()) return known;
        return ACCESS.computeIfAbsent(menu, NmsMenuAccess::ofWindow);
    }

    public static void access(CraftingMenu menu, ContainerLevelAccess value) { ACCESS.put(menu, value); }

    private static ContainerLevelAccess ofWindow(CraftingMenu menu) {
        var view = (org.bukkit.inventory.InventoryView) menu.furnaceServerBukkitView(org.bukkit.inventory.InventoryView.class);
        org.domi.furnace.api.world.BlockPos at = menu.furnacePortPlayer().openContainerPos();
        try {
            if (at == null) return (ContainerLevelAccess) ContainerLevelAccess.class.getField("NULL").get(null);
            Level level = ((org.bukkit.craftbukkit.CraftWorld) view.getPlayer().getWorld()).getHandle();
            return (ContainerLevelAccess) ContainerLevelAccess.class.getMethod("create", Level.class, BlockPos.class)
                    .invoke(null, level, new BlockPos(at.x(), at.y(), at.z()));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ContainerLevelAccess", e);
        }
    }
}
