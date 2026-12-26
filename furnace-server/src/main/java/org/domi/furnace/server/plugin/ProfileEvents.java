// Mojang 프로필 조회 둘레의 이벤트(Paper PaperGameProfileRepository·PaperMinecraftSessionService 와 같은 자리).
//   이름 → UUID: 묻기 전에 PreLookupProfileEvent(UUID 를 정하면 묻지 않는다), 찾은 뒤에 LookupProfileEvent.
//   스킨 채우기(머리): 묻기 전에 PreFillProfileEvent(이름과 textures 가 있으면 묻지 않는다), 받은 뒤에 FillProfileEvent.
// 처리기가 막혀도 region·네트워크 스레드가 서지 않게 접속 이벤트용 실행기에서 부른다. 구독자가 없으면 스레드를 옮기지 않고 바로 묻는다.
package org.domi.furnace.server.plugin;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.event.server.FillProfileEvent;
import org.domi.furnace.api.event.server.LookupProfileEvent;
import org.domi.furnace.api.event.server.PreFillProfileEvent;
import org.domi.furnace.api.event.server.PreLookupProfileEvent;
import org.domi.furnace.server.players.GameProfile;

public final class ProfileEvents {

    private final EventBusImpl bus;
    private final Executor executor;

    public ProfileEvents(EventBusImpl bus, Executor executor) {
        this.bus = bus;
        this.executor = executor;
    }

    public static ProfileData data(GameProfile p) { return PluginHost.profileData(p); }

    public static GameProfile profile(ProfileData d) {
        return new GameProfile(d.id(), d.name(), d.properties().stream().map(x -> new GameProfile.Property(x.name(), x.value(), x.signature())).toList());
    }

    /** 이름으로 찾기. ask 는 실제로 묻는 일이다. */
    public CompletableFuture<Optional<GameProfile>> lookup(String name, Supplier<CompletableFuture<Optional<GameProfile>>> ask) {
        if (!bus.hasSubscribers(PreLookupProfileEvent.class)) return looked(ask.get());
        return CompletableFuture.supplyAsync(() -> bus.call(new PreLookupProfileEvent(name)), executor).thenCompose(ev -> ev.uniqueId() == null
                ? looked(ask.get())
                : CompletableFuture.completedFuture(Optional.of(profile(new ProfileData(ev.uniqueId(), name, ev.properties())))));
    }

    private CompletableFuture<Optional<GameProfile>> looked(CompletableFuture<Optional<GameProfile>> answer) {
        if (!bus.hasSubscribers(LookupProfileEvent.class)) return answer;
        return answer.thenApplyAsync(found -> found.map(p -> profile(bus.call(new LookupProfileEvent(data(p))).profile())), executor);
    }

    /** 머리의 프로필 채우기. ask 는 정해진 프로필로 세션 서버에 묻는 일이다. */
    public CompletableFuture<Optional<GameProfile>> fill(GameProfile known, java.util.function.Function<GameProfile, CompletableFuture<Optional<GameProfile>>> ask) {
        if (!bus.hasSubscribers(PreFillProfileEvent.class)) return filledAlready(known) ? CompletableFuture.completedFuture(Optional.of(known)) : filled(ask.apply(known));
        return CompletableFuture.supplyAsync(() -> profile(bus.call(new PreFillProfileEvent(data(known))).profile()), executor).thenCompose(p ->
                filledAlready(p) ? CompletableFuture.completedFuture(Optional.of(p)) : filled(ask.apply(p)));
    }

    private CompletableFuture<Optional<GameProfile>> filled(CompletableFuture<Optional<GameProfile>> answer) {
        if (!bus.hasSubscribers(FillProfileEvent.class)) return answer;
        return answer.thenApplyAsync(found -> found.map(p -> profile(bus.call(new FillProfileEvent(data(p))).profile())), executor);
    }

    /** 스킨이 없는 프로필이면 세션 서버가 준 속성을 입힌다(이름·UUID 는 그대로). 못 받거나 조회가 꺼진 서버면 그대로다. 부른 스레드를 막는다. */
    public GameProfile withSkin(GameProfile p, boolean lookups, java.util.function.Function<java.util.UUID, CompletableFuture<Optional<GameProfile>>> ask) {
        if (!lookups || hasTextures(p)) return p;
        return ask.apply(p.id()).join().map(found -> new GameProfile(p.id(), p.name(), found.properties())).orElse(p);
    }

    private static boolean filledAlready(GameProfile p) { return !p.name().isBlank() && hasTextures(p); }

    private static boolean hasTextures(GameProfile p) { return p.properties().stream().anyMatch(x -> x.name().equals("textures")); }
}
