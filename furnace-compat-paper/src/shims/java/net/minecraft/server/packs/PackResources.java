package net.minecraft.server.packs;

/**
 * 연 팩의 내용(Mojang 이름 shim). 폴더 팩(PathPackResources)은 Paper 몸통이 폴더를 직접 읽고, 서버가 켠 팩은 이름·자리만 답한다(내용은 서버가 읽는다 —
 * {@code NmsPackRepository.Opened}).
 */
interface PackResources {

    PackLocationInfo location();

    default String packId() { return location().id(); }

    default java.util.Optional<net.minecraft.server.packs.repository.KnownPack> knownPackInfo() { return location().knownPackInfo(); }

    @Override
    void close();
}
