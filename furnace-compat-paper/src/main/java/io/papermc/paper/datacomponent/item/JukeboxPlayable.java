// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface JukeboxPlayable extends io.papermc.paper.datacomponent.item.ShownInTooltip<JukeboxPlayable> {
    static io.papermc.paper.datacomponent.item.JukeboxPlayable.Builder jukeboxPlayable(org.bukkit.JukeboxSong jukeboxSong) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.jukeboxPlayable(jukeboxSong); }
    org.bukkit.JukeboxSong jukeboxSong();

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.JukeboxPlayable> {
        io.papermc.paper.datacomponent.item.JukeboxPlayable.Builder jukeboxSong(org.bukkit.JukeboxSong jukeboxSong);
    }
}
