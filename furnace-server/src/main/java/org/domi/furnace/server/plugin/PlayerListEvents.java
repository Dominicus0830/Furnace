// 화이트리스트 이벤트(Paper PlayerList·UserWhiteList 와 같은 자리). 서버의 목록 클래스는 플러그인 층을 모르므로 PlayerLists.Listener 로 잇는다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.event.server.ProfileWhitelistVerifyEvent;
import org.domi.furnace.api.event.server.WhitelistStateUpdateEvent;
import org.domi.furnace.api.event.server.WhitelistToggleEvent;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.players.PlayerLists;

public final class PlayerListEvents implements PlayerLists.Listener {

    private final EventBusImpl bus;

    public PlayerListEvents(EventBusImpl bus) { this.bus = bus; }

    @Override
    public void whitelistToggled(boolean enabled) {
        if (bus.hasSubscribers(WhitelistToggleEvent.class)) bus.call(new WhitelistToggleEvent(enabled));
    }

    @Override
    public boolean whitelistChanging(GameProfile profile, boolean added) {
        if (!bus.hasSubscribers(WhitelistStateUpdateEvent.class)) return true;
        return !bus.call(new WhitelistStateUpdateEvent(PluginHost.profileData(profile),
                added ? WhitelistStateUpdateEvent.Status.ADDED : WhitelistStateUpdateEvent.Status.REMOVED)).isCancelled();
    }

    @Override
    public Text whitelistChecked(GameProfile profile, boolean enabled, boolean whitelisted, boolean op, Text message) {
        if (!bus.hasSubscribers(ProfileWhitelistVerifyEvent.class)) return whitelisted ? null : message;
        var ev = bus.call(new ProfileWhitelistVerifyEvent(PluginHost.profileData(profile), enabled, whitelisted, op, message));
        if (ev.isWhitelisted()) return null;
        return ev.kickMessage() == null ? message : ev.kickMessage();
    }
}
