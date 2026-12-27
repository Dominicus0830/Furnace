package org.bukkit.plugin;

import com.google.common.base.Preconditions;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

public interface EventExecutor {

    void execute(@NotNull Listener listener, @NotNull Event event) throws EventException;

    /** Paper 가 ASM 으로 만든 실행기 클래스를 담는 곳. 여기서는 클래스를 만들지 않아 비어 있다. */
    java.util.concurrent.ConcurrentMap<Method, Class<? extends EventExecutor>> eventExecutorMap = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Paper 의 EventExecutor#create — 정적 메서드는 정적 핸들, 그 밖은 핸들 호출. Paper 는 공개 메서드에 ASM 으로 만든 클래스를 쓰지만 부르는 결과·글(toString)은 같다.
     */
    @NotNull
    static EventExecutor create(@NotNull Method m, @NotNull Class<? extends Event> eventClass) {
        Preconditions.checkNotNull(m, "Null method");
        Preconditions.checkArgument(m.getParameterCount() != 0, "Incorrect number of arguments %s", m.getParameterCount());
        Preconditions.checkArgument(m.getParameterTypes()[0] == eventClass, "First parameter %s doesn't match event class %s", m.getParameterTypes()[0], eventClass);
        if (m.getReturnType() != Void.TYPE) {
            final org.bukkit.plugin.java.JavaPlugin plugin = org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(m.getDeclaringClass());
            org.bukkit.Bukkit.getLogger().warning("@EventHandler method " + m.getDeclaringClass().getName() + (Modifier.isStatic(m.getModifiers()) ? '.' : '#') + m.getName()
                    + " returns non-void type " + m.getReturnType().getName() + ". This is unsupported behavior and will no longer work in a future version of Paper."
                    + " This should be reported to the developers of " + plugin.getPluginMeta().getDisplayName() + " (" + String.join(",", plugin.getPluginMeta().getAuthors()) + ')');
        }
        if (Modifier.isStatic(m.getModifiers())) {
            return new com.destroystokyo.paper.event.executor.StaticMethodHandleEventExecutor(eventClass, m);
        } else if (Modifier.isPublic(m.getDeclaringClass().getModifiers()) && Modifier.isPublic(m.getModifiers())) {
            EventExecutor handle = new com.destroystokyo.paper.event.executor.MethodHandleEventExecutor(eventClass, m);
            return new EventExecutor() {
                @Override
                public void execute(@NotNull Listener listener, @NotNull Event event) throws EventException {
                    if (!eventClass.isInstance(event)) return;
                    handle.execute(listener, event);
                }

                @Override
                @NotNull
                public String toString() { return "ASMEventExecutor['" + m + "']"; }
            };
        } else {
            return new com.destroystokyo.paper.event.executor.MethodHandleEventExecutor(eventClass, m);
        }
    }
}
