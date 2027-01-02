// 바닐라 UserBanList (banned-players.json). 키는 UUID 문자열.
package org.domi.furnace.server.players;

import com.google.gson.JsonObject;
import java.nio.file.Path;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.players.UserBanList")
public final class UserBanList extends StoredUserList<GameProfile, UserBanListEntry> {

    public UserBanList(Path file) { super(file); }

    @Override
    protected boolean unchanged(UserBanListEntry old, UserBanListEntry now) {
        return java.util.Objects.equals(old.getSource(), now.getSource()) && java.util.Objects.equals(old.getExpires(), now.getExpires())
                && java.util.Objects.equals(old.getReason(), now.getReason()) && java.util.Objects.equals(old.getUser(), now.getUser());
    }

    @Override
    protected StoredUserEntry<GameProfile> createEntry(JsonObject json) { return new UserBanListEntry(json); }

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
