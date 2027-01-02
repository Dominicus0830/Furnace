package net.minecraft;

import net.minecraft.world.level.storage.DataVersion;

/**
 * 게임 판 정보(Mojang 이름 shim, N2b-6). {@link SharedConstants#getCurrentVersion()} 이 준다. FAWE 어댑터가 데이터 판으로 지원 판을 고른다. 1.21.6 부터 메서드 이름이 레코드 꼴이다.
 * {@code packVersion(PackType)} 은 바닐라 version.json 의 pack_version을 준다.
 */
public interface WorldVersion {

    DataVersion dataVersion();

    String id();

    String name();

    int protocolVersion();

    java.util.Date buildTime();

    boolean stable();

    /** 바닐라: 그 종류 팩의 형식 번호(version.json). */
    int packVersion(net.minecraft.server.packs.PackType type);
}
