// 바닐라 ServerBossEvent: 보는 사람 목록이 있는 보스바(위더 등). 바뀌면 보이는 때만 그 사람들에게 boss_event 패킷을 보낸다.
// 숨기면(setVisible false) 목록은 그대로 두고 화면에서만 뺀다. 색·모양 번호는 바닐라 BossBarColor·BossBarOverlay 서수, 깃발은 패킷 비트(어둡게 1·음악 2·안개 4).
package org.domi.furnace.server.bossbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.BossEvent;

@org.domi.furnace.server.VanillaPort("net.minecraft.server.level.ServerBossEvent")
public final class ServerBossEvent {

    public static final int FLAG_DARKEN_SCREEN = 1, FLAG_PLAY_MUSIC = 2, FLAG_CREATE_FOG = 4;

    private final UUID id = UUID.randomUUID();
    private Text name;
    private float progress = 1.0F;
    private int color, overlay, flags;
    private boolean visible = true;
    private final Set<Player> players = new LinkedHashSet<>();

    public ServerBossEvent(Text name, int color, int overlay) {
        this.name = name;
        this.color = color;
        this.overlay = overlay;
    }

    public UUID id() { return id; }
    public Text name() { return name; }
    public float progress() { return progress; }
    public int color() { return color; }
    public int overlay() { return overlay; }
    public int flags() { return flags; }
    public boolean isVisible() { return visible; }
    public Set<Player> players() { return Collections.unmodifiableSet(players); }

    private BossEvent addPacket() { return BossEvent.add(id, name, progress, color, overlay, flags); }

    private void broadcast(BossEvent packet) {
        if (visible) for (Player p : players) p.send(packet);
    }

    public void setName(Text name) {
        if (!name.equals(this.name)) {
            this.name = name;
            broadcast(BossEvent.name(id, name));
        }
    }

    public void setProgress(float progress) {
        if (progress != this.progress) {
            this.progress = progress;
            broadcast(BossEvent.progress(id, progress));
        }
    }

    public void setStyle(int color, int overlay) {
        if (color == this.color && overlay == this.overlay) return;
        this.color = color;
        this.overlay = overlay;
        broadcast(BossEvent.style(id, color, overlay));
    }

    /** setDarkenScreen·setPlayBossMusic·setCreateWorldFog 를 한 번에(바뀐 것이 있으면 속성 패킷 하나). */
    public void setFlags(int flags) {
        if (flags == this.flags) return;
        this.flags = flags;
        broadcast(BossEvent.properties(id, flags));
    }

    public void addPlayer(Player p) {
        if (players.add(p) && visible) p.send(addPacket());
    }

    public void removePlayer(Player p) {
        if (players.remove(p) && visible) p.send(BossEvent.remove(id));
    }

    public void removeAllPlayers() {
        for (Player p : new ArrayList<>(players)) removePlayer(p);
    }

    public void setVisible(boolean visible) {
        if (visible == this.visible) return;
        this.visible = visible;
        for (Player p : players) p.send(visible ? addPacket() : BossEvent.remove(id));
    }
}
