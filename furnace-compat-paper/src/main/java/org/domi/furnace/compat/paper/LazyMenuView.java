// MenuType#create 가 돌려주는 "아직 열리지 않은" 창. Paper 는 create 때 바닐라 창을 만들어 두지만 Furnace 의 바닐라 작업 창(모루·제작대 …)은 열 때 서버가
// 만든다 — 그래서 create 는 이 대리 객체를 주고, open() 이 서버 창을 열면 그 뒤 모든 호출을 열린 진짜 창(getOpenInventory)에 넘긴다.
// 제목은 열 때 서버에 그대로 넘긴다. 열리기 전에는 플레이어·종류·제목·open·close 만 답하고 칸을 만지면 UnsupportedFeature 다(서버에 열리기 전 창이 없다).
// 반환 객체는 MenuType 이 말한 보기 인터페이스(AnvilView …)를 구현하는 java.lang.reflect.Proxy 다.
package org.domi.furnace.compat.paper;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.BiFunction;
import net.kyori.adventure.text.Component;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;

public final class LazyMenuView implements InvocationHandler {

    private final CraftPlayer player;
    private final InventoryType type;
    private final BiFunction<CraftPlayer, Component, InventoryView> opener;
    private final String menu;
    private volatile Component title;
    private volatile InventoryView live;

    private LazyMenuView(CraftPlayer player, InventoryType type, Component title, String menu, BiFunction<CraftPlayer, Component, InventoryView> opener) {
        this.player = player;
        this.type = type;
        this.title = title;
        this.menu = menu;
        this.opener = opener;
    }

    @SuppressWarnings("unchecked")
    public static <V extends InventoryView> V create(Class<V> viewClass, CraftPlayer player, InventoryType type, Component title, String menu,
            BiFunction<CraftPlayer, Component, InventoryView> opener) {
        return (V) Proxy.newProxyInstance(viewClass.getClassLoader(), new Class<?>[] {viewClass}, new LazyMenuView(player, type, title, menu, opener));
    }

    /** 이 보기가 열리지 않은 대리 창이면 연다(CraftPlayer#openInventory(InventoryView) 가 부른다). 아니면 false. */
    public static boolean openIfLazy(InventoryView view) {
        if (view != null && Proxy.isProxyClass(view.getClass()) && Proxy.getInvocationHandler(view) instanceof LazyMenuView h) {
            h.open();
            return true;
        }
        return false;
    }

    private void open() {
        InventoryView opened = opener.apply(player, title);
        if (opened != null) live = opened;   // null: 이벤트가 막았거나 열 수 없다 — 대리 창은 그대로 열리지 않은 채 남는다
    }

    @Override
    public Object invoke(Object proxy, Method m, Object[] args) throws Throwable {
        switch (m.getName()) {
            case "equals" -> { if (m.getParameterCount() == 1) return proxy == args[0]; }
            case "hashCode" -> { if (m.getParameterCount() == 0) return System.identityHashCode(proxy); }
            case "toString" -> { if (m.getParameterCount() == 0) return "MenuView{" + menu + ", " + (live == null ? "not opened" : "opened") + "}"; }
            default -> { }
        }
        InventoryView v = live;
        if (v == null) {
            switch (m.getName()) {
                case "getPlayer": return player;
                case "getType": return type;
                case "getTitle": case "getOriginalTitle": return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(title);
                case "title": return title;
                case "setTitle": title = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize((String) args[0]); return null;
                case "open": open(); return null;
                case "close": return null;
                default:
                    throw new UnsupportedFeature("MenuType#create(" + menu + ")#" + m.getName(),
                            "the " + menu + " window is created by the server when it is opened; call open() (or Player#openInventory(view)) first");
            }
        }
        if (m.getName().equals("open") && m.getParameterCount() == 0) return null;   // 이미 열렸다
        if (!m.getDeclaringClass().isInstance(v)) {
            throw new UnsupportedFeature("InventoryView#" + m.getName() + " (" + menu + ")", "the opened Furnace window does not provide " + m.getDeclaringClass().getSimpleName());
        }
        try {
            return m.invoke(v, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
