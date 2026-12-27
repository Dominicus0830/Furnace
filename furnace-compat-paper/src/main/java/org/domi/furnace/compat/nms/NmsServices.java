package org.domi.furnace.compat.nms;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;

/**
 * {@code MinecraftServer.services} 묶음을 만든다: {@link NmsSessionService}·{@link NmsServicesKeySet}·{@link NmsProfileRepository}·
 * {@code getProfileCache()}. Paper 설정 칸은 null 이다(Paper 는 서버 기동 때 설정을 읽는 데만 쓰고, Furnace 설정은
 * {@code GlobalConfiguration}·{@code WorldConfiguration} 이 따로 든다).
 *
 * <p>세 구현이 authlib 인터페이스를 구현하므로 authlib 이 실린 뒤에만 올라간다. authlib 은 그것을 참조하는 플러그인이 있을 때 서버가 싣는다 —
 * 이 묶음의 접근자(getSessionService 등)는 authlib 형식을 돌려주므로 부르는 플러그인이 있으면 실려 있다. 없으면 까닭을 밝히고 거절한다.
 */
final class NmsServices {

    private NmsServices() {}

    static com.mojang.authlib.minecraft.MinecraftSessionService session() { return NmsSessionService.INSTANCE; }

    static Services create(MinecraftServer self) {
        if (!Profiles.available()) {
            throw new IllegalStateException("MinecraftServer.services needs Mojang authlib, which is loaded only for plugins that reference it");
        }
        return new Services(NmsSessionService.INSTANCE, NmsServicesKeySet.INSTANCE, NmsProfileRepository.INSTANCE, self.getProfileCache(), null);
    }
}
