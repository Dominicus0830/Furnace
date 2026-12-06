// Paper PaperLifecycleEventManager 자리: 주인 하나의 처리기 등록 창구. 플러그인은 onEnable 이 끝나면 더 걸 수 없다(Paper JavaPlugin 과 같다).
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import io.papermc.paper.plugin.lifecycle.event.handler.configuration.LifecycleEventHandlerConfiguration;
import java.util.function.BooleanSupplier;
import org.bukkit.plugin.java.JavaPlugin;

public final class PluginLifecycleManager<O extends LifecycleEventOwner> implements LifecycleEventManager<O> {

    private final O owner;
    private final BooleanSupplier registrationCheck;

    public PluginLifecycleManager(O owner, BooleanSupplier registrationCheck) {
        this.owner = owner;
        this.registrationCheck = registrationCheck;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void registerEventHandler(LifecycleEventHandlerConfiguration<? super O> handlerConfiguration) {
        if (!registrationCheck.getAsBoolean()) throw new IllegalStateException("Cannot register lifecycle event handlers");
        ((LifecycleTypes.Config<O, ?>) handlerConfiguration).registerFrom(owner);
    }

    /** onEnable 이 끝나기 전까지만 등록을 받는 관리자(Paper JavaPlugin.allowsLifecycleRegistration 과 같다 — 한 번 닫히면 다시 켜도 닫힌 채). */
    public static PluginLifecycleManager<org.bukkit.plugin.Plugin> forPlugin(JavaPlugin plugin) {
        boolean[] open = {true};
        PluginLifecycleManager<org.bukkit.plugin.Plugin> m = new PluginLifecycleManager<>(plugin, () -> open[0]);
        m.closer = () -> open[0] = false;
        return m;
    }

    private Runnable closer;

    /** 플러그인 onEnable 이 끝났다(예외로 끝나도) — 더는 등록을 받지 않는다. */
    public static void onEnableReturned(JavaPlugin plugin) {
        if (plugin.getLifecycleManager() instanceof PluginLifecycleManager<?> m && m.closer != null) m.closer.run();
    }
}
