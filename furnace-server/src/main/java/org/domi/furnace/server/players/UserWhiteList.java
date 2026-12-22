// 바닐라 UserWhiteList (whitelist.json). 키는 UUID 문자열.
package org.domi.furnace.server.players;

import com.google.gson.JsonObject;
import java.nio.file.Path;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.players.UserWhiteList")
public final class UserWhiteList extends StoredUserList<GameProfile, UserWhiteListEntry> {

    public UserWhiteList(Path file) { super(file); }

    /** 넣고(true) 빼기(false) 직전의 문: 거짓이면 그대로 둔다(Paper WhitelistStateUpdateEvent). */
    private volatile java.util.function.BiPredicate<GameProfile, Boolean> gate;

    public void gate(java.util.function.BiPredicate<GameProfile, Boolean> gate) { this.gate = gate; }

    @Override
    public void add(UserWhiteListEntry entry) {
        var g = gate;
        if (g == null || g.test(entry.getUser(), true)) super.add(entry);
    }

    @Override
    public void remove(GameProfile profile) {
        var g = gate;
        if (g == null || g.test(profile, false)) super.remove(profile);
    }

    @Override
    protected StoredUserEntry<GameProfile> createEntry(JsonObject json) { return new UserWhiteListEntry(json); }

    public boolean isListed(GameProfile profile) { return contains(profile); }

    @Override
    protected String getKeyForUser(GameProfile profile) { return profile.id().toString(); }

    /** 목록의 이름들(바닐라 getUserList 재정의). */
    @Override
    public String[] getUserList() {
        return getEntries().stream().map(StoredUserEntry::getUser).filter(java.util.Objects::nonNull)
                .map(GameProfile::name).toArray(String[]::new);
    }
}
