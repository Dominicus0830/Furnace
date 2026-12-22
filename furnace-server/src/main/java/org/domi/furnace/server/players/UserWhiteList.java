// 바닐라 UserWhiteList (whitelist.json). 키는 UUID 문자열.
package org.domi.furnace.server.players;

import com.google.gson.JsonObject;
import java.nio.file.Path;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.players.UserWhiteList")
public final class UserWhiteList extends StoredUserList<GameProfile, UserWhiteListEntry> {

    /** 바꾸기 직전에 묻는 곳(프로필, 넣는가). 거짓이면 바꾸지 않는다. */
    private volatile java.util.function.BiPredicate<GameProfile, Boolean> changing = (p, added) -> true;

    public UserWhiteList(Path file) { super(file); }

    void changing(java.util.function.BiPredicate<GameProfile, Boolean> ask) { this.changing = ask; }

    // Paper UserWhiteList.add·remove: WhitelistStateUpdateEvent 가 취소되면 목록이 그대로다. 처리기를 목록 잠금 밖에서 부른다.

    @Override
    public void add(UserWhiteListEntry entry) {
        if (changing.test(entry.getUser(), true)) super.add(entry);
    }

    @Override
    public void remove(GameProfile profile) {
        if (changing.test(profile, false)) super.remove(profile);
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
