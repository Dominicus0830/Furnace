// 서버가 저장하는 이름 붙은 보스바(바닐라 /bossbar 가 만드는 것, CustomBossEvents). 일회용 BossBar 와 달리 키로 찾고 서버를 다시 켜도 남는다.
// 키는 "네임스페이스:이름" 소문자. 아무 스레드에서 불러도 된다(내부에서 잠근다). 바꾸면 보고 있는 접속자에게 곧바로 패킷을 보낸다.
package org.domi.furnace.api.bossbar;

import java.util.Collection;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.text.Text;

public interface ServerBossBars {

    /**
     * 새 보스바를 만든다(처음엔 보이고 보는 사람이 없다, 색 흰색·모양 연속·진행도 0). 같은 키가 이미 있으면 바닐라 CustomBossEvents.create 처럼
     * 그 자리를 덮어쓴다(앞의 것은 보던 사람에게서 지우지 않고 맵에서만 빠진다). 잘못된 키는 IllegalArgumentException.
     */
    Entry create(String key, Text name);

    /** 키의 보스바, 없으면 null. */
    Entry get(String key);

    /** 지금 있는 보스바(만든 순서). */
    Collection<Entry> all();

    /** 보스바를 지운다(보던 사람에게서도 지운다). 있었으면 true. */
    boolean remove(String key);

    /**
     * 바닐라 CustomBossEvents.remove: 맵에서만 뺀다 — 보던 사람에게는 남고, 이미 받은 {@link Entry} 로는 계속 바꿀 수 있다. 있었으면 true.
     */
    boolean forget(String key);

    /** 바닐라 CustomBossEvents.save: 키마다 Name(JSON)·Visible·Value·Max·Color·Overlay·DarkenScreen·PlayBossMusic·CreateWorldFog·Players. */
    org.domi.furnace.api.nbt.NbtCompound save();

    /** 바닐라 CustomBossEvents.load: 저장 형식의 보스바를 만들어 같은 키를 덮어쓴다(다른 키는 그대로). */
    void load(org.domi.furnace.api.nbt.NbtCompound tag);

    /** 바닐라 onPlayerConnect: 대상 목록에 이 플레이어가 있는 보스바를 보여 준다. */
    void onPlayerConnect(Player player);

    /** 바닐라 onPlayerDisconnect: 보여 주던 보스바를 거둔다(대상 목록에는 남는다). */
    void onPlayerDisconnect(Player player);

    /** 서버 보스바 하나. */
    interface Entry {
        String key();

        Text name();

        void name(Text name);

        BossBar.Color color();

        void color(BossBar.Color color);

        BossBar.Overlay overlay();

        void overlay(BossBar.Overlay overlay);

        boolean hasFlag(BossBar.Flag flag);

        void setFlag(BossBar.Flag flag, boolean on);

        /** 0..1(바닐라 BossEvent.getProgress). */
        float progress();

        /** 진행도를 직접 정한다(저장되는 value·max 는 그대로, 바닐라 BossEvent.setProgress). */
        void progress(float progress);

        boolean visible();

        void visible(boolean visible);

        /** 지금 접속해 있는 대상. */
        Collection<Player> players();

        void addPlayer(Player player);

        void removePlayer(Player player);

        /** 모든 대상(오프라인 포함)을 뺀다. */
        void removeAll();

        /** 클라이언트가 이 보스바를 구분하는 UUID(보스바 패킷의 id). */
        java.util.UUID uuid();

        /** /bossbar set value 의 값. */
        int value();

        /** 값을 정하고 진행도를 값/최대(0..1 로 자름)로 맞춘다. */
        void value(int value);

        /** /bossbar set max 의 최대(기본 100). */
        int max();

        /** 최대를 정하고 진행도를 값/최대(0..1 로 자름)로 맞춘다. */
        void max(int max);

        /** 저장되는 모든 대상(오프라인 포함)의 UUID. */
        java.util.Set<java.util.UUID> playerIds();

        /** 바닐라 onPlayerDisconnect: 이 사람에게 보여 주던 것만 거둔다(대상 목록에는 남아 다시 접속하면 보인다). */
        void hide(Player player);

        /** 오프라인 대상을 목록에만 넣는다(접속하면 보인다). */
        void addOfflinePlayer(java.util.UUID id);

        /** 바닐라 setPlayers: 목록에 없는 대상은 빼고 새 대상은 넣는다. 바뀐 것이 있으면 true. */
        boolean setPlayers(Collection<Player> players);

        /** 바닐라 getDisplayName: "[이름]" 에 보스바 색·호버(키)·삽입(키). */
        Text displayName();
    }
}
