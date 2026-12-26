package org.domi.furnace.compat.nms;

import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.yggdrasil.ProfileNotFoundException;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.compat.CompatInternals;

/**
 * 바닐라 {@code Services.profileRepository}(authlib YggdrasilGameProfileRepository): 이름마다 서비스 서버에 묻고 찾으면 성공, 없으면
 * {@link ProfileNotFoundException} 으로 실패 콜백(authlib 과 같다 — 빈 이름은 건너뛴다). 서버 조회기를 쓰므로 캐시는 거치지 않는다. 부른 스레드를 막는다.
 */
public final class NmsProfileRepository implements GameProfileRepository {

    public static final NmsProfileRepository INSTANCE = new NmsProfileRepository();

    private NmsProfileRepository() {}

    @Override
    public void findProfilesByNames(String[] names, com.mojang.authlib.Agent agent, ProfileLookupCallback callback) {
        java.util.LinkedHashSet<String> wanted = new java.util.LinkedHashSet<>();
        for (String n : names) if (n != null && !n.isEmpty()) wanted.add(n);
        for (String name : wanted) {
            ProfileData p = CompatInternals.get().lookupProfileByName(name);
            if (p != null) callback.onProfileLookupSucceeded(NmsSessionService.profile(p));
            else callback.onProfileLookupFailed(new com.mojang.authlib.GameProfile(null, name), new ProfileNotFoundException("Server did not find the requested profile"));
        }
    }
}
