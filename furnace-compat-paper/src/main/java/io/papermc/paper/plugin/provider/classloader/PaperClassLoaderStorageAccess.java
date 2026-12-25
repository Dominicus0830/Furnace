package io.papermc.paper.plugin.provider.classloader;

/** Paper 는 Adventure Services 로 찾는다 — 구현이 하나뿐이라 바로 만든다. */
class PaperClassLoaderStorageAccess {

    static final PaperClassLoaderStorage INSTANCE = new io.papermc.paper.plugin.entrypoint.classloader.group.PaperPluginClassLoaderStorage();
}
