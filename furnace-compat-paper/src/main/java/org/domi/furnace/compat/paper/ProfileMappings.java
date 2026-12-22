// 접속 전·프로필·화이트리스트·서버 조회 이벤트 짝(Paper 의 PlayerList, UserWhiteList, PaperGameProfileRepository, PaperMinecraftSessionService, QueryThreadGs4).
// 프로필은 값 복사로 주고받는다: 처리기가 Paper 프로필 객체를 고치면 돌려받을 때 값이 달라진 것을 보고 Furnace 이벤트에 옮긴다.
package org.domi.furnace.compat.paper;

import com.destroystokyo.paper.event.server.GS4QueryEvent;
import com.destroystokyo.paper.profile.CraftPlayerProfile;
import com.destroystokyo.paper.profile.PlayerProfile;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.event.server.ServerQueryEvent;

final class ProfileMappings {

    private static final UUID NIL = new UUID(0L, 0L);

    private ProfileMappings() {}

    /** Paper asBukkitMirror 처럼 빈 UUID·빈 이름은 null 로 보인다. */
    static PlayerProfile bukkit(ProfileData d) {
        PlayerProfile p = new CraftPlayerProfile(d.id().equals(NIL) ? null : d.id(), d.name().isEmpty() ? null : d.name());
        for (ProfileProperty x : d.properties()) p.setProperty(new com.destroystokyo.paper.profile.ProfileProperty(x.name(), x.value(), x.signature()));
        return p;
    }

    /** Paper asAuthlibCopy 처럼 없는 UUID 는 빈 UUID, 없는 이름은 빈 문자열이 된다. */
    static ProfileData data(PlayerProfile p) {
        return new ProfileData(p.getId() == null ? NIL : p.getId(), p.getName() == null ? "" : p.getName(), properties(p.getProperties()));
    }

    private static List<ProfileProperty> properties(java.util.Collection<com.destroystokyo.paper.profile.ProfileProperty> all) {
        return all.stream().map(x -> new ProfileProperty(x.getName(), x.getValue(), x.getSignature())).toList();
    }

    private static java.util.Set<com.destroystokyo.paper.profile.ProfileProperty> bukkitProperties(List<ProfileProperty> all) {
        var out = new java.util.LinkedHashSet<com.destroystokyo.paper.profile.ProfileProperty>();
        for (ProfileProperty x : all) out.add(new com.destroystokyo.paper.profile.ProfileProperty(x.name(), x.value(), x.signature()));
        return out;
    }

    /** 앞 처리기가 바꾼 속성을 이미 만들어 둔 Paper 프로필에 옮긴다. */
    private static void copyProperties(ProfileData from, PlayerProfile to) {
        if (data(to).properties().equals(from.properties())) return;
        to.clearProperties();
        to.setProperties(bukkitProperties(from.properties()));
    }

    private static GS4QueryEvent.QueryResponse response(ServerQueryEvent f) {
        return GS4QueryEvent.QueryResponse.builder().motd(f.motd()).map(f.map()).currentPlayers(f.currentPlayers()).maxPlayers(f.maxPlayers())
                .port(f.port()).hostname(f.hostname()).gameVersion(f.gameVersion()).serverVersion(f.serverVersion())
                .plugins(f.plugins().stream().map(p -> GS4QueryEvent.QueryResponse.PluginInformation.of(p.name(), p.version())).toList())
                .players(f.players()).build();
    }

    static void register() {
        EventBridge.reg(org.domi.furnace.api.event.server.WhitelistToggleEvent.class, com.destroystokyo.paper.event.server.WhitelistToggleEvent.class,
                f -> new com.destroystokyo.paper.event.server.WhitelistToggleEvent(f.isEnabled()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.server.WhitelistStateUpdateEvent.class, io.papermc.paper.event.server.WhitelistStateUpdateEvent.class,
                f -> new io.papermc.paper.event.server.WhitelistStateUpdateEvent(bukkit(f.profile()),
                        io.papermc.paper.event.server.WhitelistStateUpdateEvent.WhitelistStatus.valueOf(f.status().name())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.server.ProfileWhitelistVerifyEvent.class, com.destroystokyo.paper.event.profile.ProfileWhitelistVerifyEvent.class,
                f -> new com.destroystokyo.paper.event.profile.ProfileWhitelistVerifyEvent(bukkit(f.profile()), f.isWhitelistEnabled(), f.isWhitelisted(), f.isOp(),
                        f.kickMessage() == null ? null : AdventureBridge.component(f.kickMessage())),
                (f, b) -> {
                    f.setWhitelisted(b.isWhitelisted());
                    var before = f.kickMessage() == null ? null : AdventureBridge.component(f.kickMessage());
                    if (!Objects.equals(b.kickMessage(), before)) f.kickMessage(b.kickMessage() == null ? null : AdventureBridge.text(b.kickMessage()));
                },
                (f, b) -> {
                    b.setWhitelisted(f.isWhitelisted());
                    b.kickMessage(f.kickMessage() == null ? null : AdventureBridge.component(f.kickMessage()));
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerPreLoginEvent.class, org.bukkit.event.player.PlayerPreLoginEvent.class,
                f -> {
                    var b = new org.bukkit.event.player.PlayerPreLoginEvent(f.name(), f.address(), f.uniqueId());
                    preLoginResult(f, b);
                    return b;
                },
                (f, b) -> {
                    var r = org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.Result.valueOf(b.getResult().name());
                    if (r != f.result() || !Objects.equals(b.kickMessage(), AdventureBridge.component(f.kickMessage()))) f.disallow(r, AdventureBridge.textOrEmpty(b.kickMessage()));
                },
                ProfileMappings::preLoginResult);
        EventBridge.reg(org.domi.furnace.api.event.server.PreLookupProfileEvent.class, com.destroystokyo.paper.event.profile.PreLookupProfileEvent.class,
                f -> new com.destroystokyo.paper.event.profile.PreLookupProfileEvent(f.name()),
                (f, b) -> {
                    f.uniqueId(b.getUUID());
                    f.properties(properties(b.getProfileProperties()));
                },
                (f, b) -> {
                    b.setUUID(f.uniqueId());
                    if (!properties(b.getProfileProperties()).equals(f.properties())) b.setProfileProperties(bukkitProperties(f.properties()));
                });
        EventBridge.reg(org.domi.furnace.api.event.server.LookupProfileEvent.class, com.destroystokyo.paper.event.profile.LookupProfileEvent.class,
                f -> new com.destroystokyo.paper.event.profile.LookupProfileEvent(bukkit(f.profile())),
                (f, b) -> f.properties(data(b.getPlayerProfile()).properties()), (f, b) -> copyProperties(f.profile(), b.getPlayerProfile()));
        EventBridge.reg(org.domi.furnace.api.event.server.PreFillProfileEvent.class, com.destroystokyo.paper.event.profile.PreFillProfileEvent.class,
                f -> new com.destroystokyo.paper.event.profile.PreFillProfileEvent(bukkit(f.profile())),
                (f, b) -> f.profile(data(b.getPlayerProfile())),
                (f, b) -> {
                    PlayerProfile now = bukkit(f.profile());
                    b.getPlayerProfile().setId(now.getId());
                    b.getPlayerProfile().setName(now.getName());
                    copyProperties(f.profile(), b.getPlayerProfile());
                });
        EventBridge.reg(org.domi.furnace.api.event.server.FillProfileEvent.class, com.destroystokyo.paper.event.profile.FillProfileEvent.class,
                f -> new com.destroystokyo.paper.event.profile.FillProfileEvent(bukkit(f.profile())),
                (f, b) -> f.properties(data(b.getPlayerProfile()).properties()), (f, b) -> copyProperties(f.profile(), b.getPlayerProfile()));
        EventBridge.reg(ServerQueryEvent.class, GS4QueryEvent.class,
                f -> new GS4QueryEvent(f.type() == ServerQueryEvent.Type.FULL ? GS4QueryEvent.QueryType.FULL : GS4QueryEvent.QueryType.BASIC, f.address(), response(f)),
                (f, b) -> {
                    var r = b.getResponse();
                    f.motd(r.getMotd());
                    f.map(r.getMap());
                    f.currentPlayers(r.getCurrentPlayers());
                    f.maxPlayers(r.getMaxPlayers());
                    f.port(r.getPort());
                    f.hostname(r.getHostname());
                    f.gameVersion(r.getGameVersion());
                    f.serverVersion(r.getServerVersion());
                    f.plugins(r.getPlugins().stream().map(p -> new ServerQueryEvent.PluginInfo(p.getName(), p.getVersion())).toList());
                    f.players(List.copyOf(r.getPlayers()));
                },
                (f, b) -> b.setResponse(response(f)));
    }

    private static void preLoginResult(org.domi.furnace.api.event.player.PlayerPreLoginEvent f, org.bukkit.event.player.PlayerPreLoginEvent b) {
        var r = org.bukkit.event.player.PlayerPreLoginEvent.Result.valueOf(f.result().name());
        if (r == org.bukkit.event.player.PlayerPreLoginEvent.Result.ALLOWED && b.getResult() == r) return;
        b.disallow(r, AdventureBridge.component(f.kickMessage()));
    }
}
