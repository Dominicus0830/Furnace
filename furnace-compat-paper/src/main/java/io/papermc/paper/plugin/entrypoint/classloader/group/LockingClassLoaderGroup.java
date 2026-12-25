package io.papermc.paper.plugin.entrypoint.classloader.group;

import io.papermc.paper.plugin.provider.classloader.ClassLoaderAccess;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/** Paper: 같은 이름의 클래스를 두 스레드가 함께 찾지 않게 이름마다 잠그는 묶음. */
public class LockingClassLoaderGroup implements PluginClassLoaderGroup {

    private static final class ClassLockEntry {
        final ReentrantLock lock = new ReentrantLock();
        int count;
    }

    private final PluginClassLoaderGroup parent;
    private final Map<String, ClassLockEntry> classLoadLock = new HashMap<>();

    public LockingClassLoaderGroup(PluginClassLoaderGroup parent) { this.parent = parent; }

    @Override
    public Class<?> getClassByName(String name, boolean resolve, ConfiguredPluginClassLoader requester) {
        ClassLockEntry entry;
        synchronized (classLoadLock) {
            entry = classLoadLock.computeIfAbsent(name, k -> new ClassLockEntry());
            entry.count++;
        }
        entry.lock.lock();
        try {
            return parent.getClassByName(name, resolve, requester);
        } finally {
            entry.lock.unlock();
            synchronized (classLoadLock) {
                if (--entry.count == 0) classLoadLock.remove(name);
            }
        }
    }

    @Override
    public void remove(ConfiguredPluginClassLoader configuredPluginClassLoader) { parent.remove(configuredPluginClassLoader); }

    @Override
    public void add(ConfiguredPluginClassLoader configuredPluginClassLoader) { parent.add(configuredPluginClassLoader); }

    @Override
    public ClassLoaderAccess getAccess() { return parent.getAccess(); }

    public PluginClassLoaderGroup getParent() { return parent; }

    @Override
    public String toString() { return "LockingClassLoaderGroup{parent=" + parent + "}"; }
}
