package io.papermc.paper.plugin.bootstrap;

import org.bukkit.plugin.java.JavaPlugin;

/** Paper API: paper-plugin.yml 의 {@code bootstrapper}. 서버가 켜지기 전에 한 번 불리고, 플러그인 인스턴스도 만들 수 있다. */
public interface PluginBootstrap {

    void bootstrap(BootstrapContext context);

    /** 기본: 메인 클래스를 이 부트스트래퍼의 클래스로더에서 찾아 기본 생성자로 만든다(Paper 와 같다). */
    default JavaPlugin createPlugin(PluginProviderContext context) {
        String main = context.getConfiguration().getMainClass();
        try {
            Class<?> type = Class.forName(main, true, getClass().getClassLoader());
            if (!JavaPlugin.class.isAssignableFrom(type)) throw new ClassCastException(main + " does not extend " + JavaPlugin.class.getName());
            java.lang.reflect.Constructor<?> c = type.getDeclaredConstructor();
            c.setAccessible(true);
            return (JavaPlugin) c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Could not create the plugin from main class " + main, e);
        }
    }
}
