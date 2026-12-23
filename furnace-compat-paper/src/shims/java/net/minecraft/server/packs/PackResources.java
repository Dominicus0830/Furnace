package net.minecraft.server.packs;

import java.io.InputStream;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.IoSupplier;

/**
 * 연 팩의 내용(Mojang 이름 shim). 폴더 팩(PathPackResources)은 Paper 몸통이 폴더를 직접 읽고, 서버가 켠 팩은 서버 팩 읽기로 간다
 * ({@code NmsPackRepository.Opened}). 파일 메서드는 Paper 처럼 추상이다(2026-12-23).
 */
interface PackResources {

    PackLocationInfo location();

    default String packId() { return location().id(); }

    default java.util.Optional<net.minecraft.server.packs.repository.KnownPack> knownPackInfo() { return location().knownPackInfo(); }

    IoSupplier<InputStream> getRootResource(String... path);

    IoSupplier<InputStream> getResource(PackType type, ResourceLocation id);

    void listResources(PackType type, String namespace, String path, PackResources.ResourceOutput output);

    java.util.Set<String> getNamespaces(PackType type);

    <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) throws java.io.IOException;

    @Override
    void close();

    interface ResourceOutput extends BiConsumer<ResourceLocation, IoSupplier<InputStream>> {}
}
