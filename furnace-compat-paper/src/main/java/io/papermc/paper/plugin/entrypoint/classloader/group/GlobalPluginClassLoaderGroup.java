package io.papermc.paper.plugin.entrypoint.classloader.group;

import io.papermc.paper.plugin.provider.classloader.ClassLoaderAccess;

/** Paper: 모든 플러그인 로더가 든 묶음. */
public class GlobalPluginClassLoaderGroup extends SimpleListPluginClassLoaderGroup {

    @Override
    public ClassLoaderAccess getAccess() { return loader -> true; }

    @Override
    public String toString() { return "GLOBAL:" + super.toString(); }
}
