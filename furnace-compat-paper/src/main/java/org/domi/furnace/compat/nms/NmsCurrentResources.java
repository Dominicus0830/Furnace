package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 부를 때마다 지금 켜진 데이터 팩의 자원 관리자로 가는 손잡이. 바닐라는 데이터 팩을 다시 읽으면 {@code onResourceManagerReload} 로 새 관리자를 넣어 주지만,
 * 서버 하나에 하나인 객체(구조물 템플릿 관리자)는 다시 읽기를 따로 받지 않으므로 이것을 쥔다.
 */
public final class NmsCurrentResources implements ResourceManager {

    private static ResourceManager now() { return NmsServerResources.resources(MinecraftServer.getServer()).resourceManager(); }

    @Override public Optional<Resource> getResource(ResourceLocation id) { return now().getResource(id); }

    @Override public Set<String> getNamespaces() { return now().getNamespaces(); }

    @Override public List<Resource> getResourceStack(ResourceLocation id) { return now().getResourceStack(id); }

    @Override public Map<ResourceLocation, Resource> listResources(String path, Predicate<ResourceLocation> filter) { return now().listResources(path, filter); }

    @Override public Map<ResourceLocation, List<Resource>> listResourceStacks(String path, Predicate<ResourceLocation> filter) { return now().listResourceStacks(path, filter); }

    @Override public Stream<PackResources> listPacks() { return now().listPacks(); }
}
