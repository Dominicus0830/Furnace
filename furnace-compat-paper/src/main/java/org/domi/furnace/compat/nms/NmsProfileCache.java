package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.players.NameAndId;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.compat.CompatInternals;

/**
 * {@code Services.nameToIdCache} 의 서버 보기(2026-12-18, 1.21.9 에서 이름·UUID 만 다루는 {@code CachedUserNameToIdResolver} 로 바뀜):
 * 그 껍데기(Paper 몸통)의 하위 클래스로 공개 메서드를 덮어 서버 사용자 캐시(usercache.json)를 읽고 쓴다 — 캐시를 두 벌 두지 않는다.
 * 서버 캐시는 아무 스레드에서 써도 된다.
 * <ul>
 * <li>{@code get(이름)}: 캐시, 없으면 오프라인 모드에서 받은 이름 그대로의 오프라인 UUID(Paper). 그래도 없고 Mojang 에 물을 수 있으면
 *     (Paper {@code isProxyOnlineMode} = {@code profileLookups}) 이름으로 물어 기다린다.</li>
 * </ul>
 * 부모 생성자는 Paper 몸통이 파일을 제 표로 읽기만 한다(그 표는 쓰지 않는다).
 */
public final class NmsProfileCache extends net.minecraft.server.players.CachedUserNameToIdResolver {

    public NmsProfileCache(java.io.File file) { super(null, file); }

    private static Optional<NameAndId> nameAndId(Optional<ProfileData> p) { return p.map(d -> new NameAndId(d.id(), d.name())); }

    @Override
    public void add(NameAndId who) { CompatInternals.get().profileCacheAdd(new ProfileData(who.id(), who.name(), List.of())); }

    @Override
    public NameAndId getIfCached(String name) { return nameAndId(CompatInternals.get().profileCacheTouch(name)).orElse(null); }

    @Override
    public Optional<NameAndId> get(String name) {
        var server = Furnace.server();
        Optional<ProfileData> found = CompatInternals.get().profileCacheGet(name);
        if (found.isEmpty() && server.profileLookups()) found = server.fetchProfileByName(name).join();   // Paper lookupGameProfile: 막고 묻는다
        return nameAndId(found);
    }

    @Override
    public Optional<NameAndId> get(UUID id) { return nameAndId(Furnace.server().profileById(id)); }

    /** 모르는 이름을 오프라인 UUID 로 채울지는 서버의 온라인 모드가 정한다(바닐라도 기동 때 온라인 모드로 한 번 부른다). */
    @Override
    public void resolveOfflineUsers(boolean resolve) {}

    @Override
    public void save(boolean async) { CompatInternals.get().profileCacheSave(); }
}
