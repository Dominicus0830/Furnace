package org.domi.furnace.compat.nms;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerResources;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;

/**
 * 필드 리다이렉트 {@code MinecraftServer.resources}(2026-12-20): 지금 켜진 데이터 팩의 자원 관리자와 관리자 묶음.
 * 바닐라처럼 데이터 팩을 다시 읽으면 새 레코드·새 묶음이 되고(서버 자원 관리자가 바뀐 것으로 안다), 그 사이에는 같은 객체다.
 * 레시피·발전 과제는 묶음 안에서도 서버 표를 따라간다(플러그인이 더하고 뺀 것 — {@link NmsRecipeManager}·{@link NmsAdvancementManager}).
 */
public final class NmsServerResources {

    private NmsServerResources() {}

    private record Current(Internals.DataResources view, MinecraftServer.ReloadableResources resources, NmsAdvancementManager advancements) {}

    private static volatile Current current;

    /** {@code MinecraftServer#getAdvancements} 가 주는 것과 같은 발전 과제 표({@code CraftAdvancement#getHandle}). */
    public static NmsAdvancementManager advancements(MinecraftServer self) {
        resources(self);
        return current.advancements();
    }

    /** 리다이렉트 접근자. 서버가 데이터 팩을 읽지 않았으면(데이터 없이 띄운 시험 서버) 자원이 없다. */
    public static MinecraftServer.ReloadableResources resources(MinecraftServer self) {
        Internals.DataResources view = CompatInternals.get().dataResources();
        if (view == null) throw new UnsupportedNmsCall("MinecraftServer.resources", "the server has not loaded any data packs");
        Current c = current;
        if (c != null && c.view() == view) return c.resources();
        synchronized (NmsServerResources.class) {
            c = current;
            if (c != null && c.view() == view) return c.resources();
            var advancements = new NmsAdvancementManager(self.getLootData());
            var managers = new ReloadableServerResources(NmsCommands.commands(), self.getLootData(), new NmsRecipeManager(),
                    advancements, NmsFunctions.library(self));
            current = c = new Current(view, new MinecraftServer.ReloadableResources(new NmsResourceManager(view), managers), advancements);
            return c.resources();
        }
    }
}
