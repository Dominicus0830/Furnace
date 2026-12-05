// 메시지를 받을 수 있는 대상(플레이어·콘솔·여러 명 묶음). 받을 수 없는 종류는 조용히 무시한다.
package org.domi.furnace.api.audience;

import java.util.Collection;
import org.domi.furnace.api.text.Text;

public interface Audience {

    /** 채팅 창 시스템 메시지(바닐라 system_chat). */
    void sendMessage(Text message);

    /** 액션바(핫바 위). */
    default void sendActionBar(Text message) {}

    default void showTitle(Title title) {}

    /** 제목을 지운다(시간 설정은 유지). */
    default void clearTitle() {}

    /** 제목을 지우고 시간 설정도 기본값으로. */
    default void resetTitle() {}

    /** 그 사람이 있는 자리에서 소리를 들려준다(그 사람에게만). */
    default void playSound(Sound sound) {}

    /** 월드의 한 지점에서 나는 것처럼 들려준다(그 사람에게만 들리며, 멀면 크기에 따라 작게 들린다). */
    default void playSound(Sound sound, double x, double y, double z) {}

    /** 위와 같되 소리 변형을 고르는 씨앗을 정한다(바닐라 sound 패킷의 seed). */
    default void playSound(Sound sound, double x, double y, double z, long seed) { playSound(sound, x, y, z); }

    /** 엔티티에 붙어 따라 움직이는 소리를 그 사람에게만(sound_entity). 다른 월드의 엔티티면 아무 일도 없다. */
    default void playSound(Sound sound, org.domi.furnace.api.entity.Entity emitter, long seed) {}

    /**
     * 그 사람에게만 입자를 보낸다(거리와 관계없이. Paper Player#spawnParticle 과 같다). 퍼짐·속도는 float 로 줄여 싣는다.
     * 모르는 입자 종류면 IllegalArgumentException.
     */
    default void spawnParticle(org.domi.furnace.api.world.ParticleEffect particle, double x, double y, double z, int count,
                               double offsetX, double offsetY, double offsetZ, double speed, boolean force) {}

    /** 소리를 멈춘다. source·key 중 null 인 쪽은 가리지 않는다(둘 다 null 이면 모든 소리). key 가 리소스 id 가 아니면 IllegalArgumentException. */
    default void stopSound(Sound.Source source, String key) {}

    default void stopSound(String key) { stopSound(null, key); }

    default void stopAllSounds() { stopSound(null, null); }

    /** 탭 목록 머리말·꼬리말. */
    default void sendPlayerListHeaderAndFooter(Text header, Text footer) {}

    /** 보스바를 보여 준다(이미 보이면 아무 일도 없다). 보스바를 바꾸면 보는 사람 화면이 따라온다. */
    default void showBossBar(org.domi.furnace.api.bossbar.BossBar bar) {}

    default void hideBossBar(org.domi.furnace.api.bossbar.BossBar bar) {}

    /**
     * 서명된 책 화면을 연다. 주 손 칸을 잠깐 이 책으로 보이고 열기 패킷을 보낸 뒤 원래 칸으로 되돌린다 — 인벤토리는 바뀌지 않는다
     * (Paper Player.openBook(Book) 과 같은 패킷 3개). 쪽 글은 그대로 보낸다(번역은 부르는 쪽 몫). 접속이 없으면 아무 일도 없다.
     */
    default void openBook(String title, String author, java.util.List<Text> pages) {}

    /** 화면 오른쪽 점수판을 보여 준다(이미 다른 사이드바가 보이면 바뀐다). 사이드바를 바꾸면 보는 사람 화면이 따라온다. */
    default void showSidebar(org.domi.furnace.api.scoreboard.Sidebar sidebar) {}

    /** 이 사이드바가 보이는 중이면 숨긴다. */
    default void hideSidebar(org.domi.furnace.api.scoreboard.Sidebar sidebar) {}

    /** 여러 대상을 하나로 묶는다. 같은 메시지는 한 번만 인코딩된다(Text 가 인코딩을 품는다). */
    static Audience audience(Collection<? extends Audience> members) {
        return new Audience() {
            public void sendMessage(Text m) { for (Audience a : members) a.sendMessage(m); }
            public void sendActionBar(Text m) { for (Audience a : members) a.sendActionBar(m); }
            public void showTitle(Title t) { for (Audience a : members) a.showTitle(t); }
            public void clearTitle() { for (Audience a : members) a.clearTitle(); }
            public void resetTitle() { for (Audience a : members) a.resetTitle(); }
            public void showBossBar(org.domi.furnace.api.bossbar.BossBar b) { for (Audience a : members) a.showBossBar(b); }
            public void hideBossBar(org.domi.furnace.api.bossbar.BossBar b) { for (Audience a : members) a.hideBossBar(b); }
            public void openBook(String t, String au, java.util.List<Text> p) { for (Audience a : members) a.openBook(t, au, p); }
            public void showSidebar(org.domi.furnace.api.scoreboard.Sidebar s) { for (Audience a : members) a.showSidebar(s); }
            public void hideSidebar(org.domi.furnace.api.scoreboard.Sidebar s) { for (Audience a : members) a.hideSidebar(s); }
            public void playSound(Sound s) { for (Audience a : members) a.playSound(s); }
            public void playSound(Sound s, double x, double y, double z) { for (Audience a : members) a.playSound(s, x, y, z); }
            public void playSound(Sound s, double x, double y, double z, long seed) { for (Audience a : members) a.playSound(s, x, y, z, seed); }
            public void playSound(Sound s, org.domi.furnace.api.entity.Entity e, long seed) { for (Audience a : members) a.playSound(s, e, seed); }
            public void spawnParticle(org.domi.furnace.api.world.ParticleEffect p, double x, double y, double z, int count,
                                      double ox, double oy, double oz, double speed, boolean force) {
                for (Audience a : members) a.spawnParticle(p, x, y, z, count, ox, oy, oz, speed, force);
            }
            public void stopSound(Sound.Source src, String k) { for (Audience a : members) a.stopSound(src, k); }
            public void sendPlayerListHeaderAndFooter(Text h, Text f) { for (Audience a : members) a.sendPlayerListHeaderAndFooter(h, f); }
        };
    }
}
