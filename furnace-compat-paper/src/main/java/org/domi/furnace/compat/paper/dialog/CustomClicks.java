package org.domi.furnace.compat.paper.dialog;

import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import org.bukkit.entity.Player;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.CraftConnections;

/** 서버의 누름 알림 → Paper {@code PlayerCustomClickEvent}. */
public final class CustomClicks {
    private CustomClicks() {}

    private static final class Click extends PlayerCustomClickEvent {
        private final String snbt;

        Click(Key id, PlayerCommonConnection connection, String snbt) {
            super(id, connection);
            this.snbt = snbt;
        }

        @Override public BinaryTagHolder getTag() { return snbt == null ? null : BinaryTagHolder.binaryTagHolder(snbt); }

        @Override
        public DialogResponseView getDialogResponseView() {
            return snbt != null && Snbt.parse(snbt) instanceof NbtCompound c ? new ResponseView(c) : null;
        }
    }

    public static PlayerCustomClickEvent event(Player player, String id, String snbt) {
        Key key = Key.key(id);
        if (key.equals(DialogCallbacks.ID) && snbt != null && Snbt.parse(snbt) instanceof NbtCompound c) DialogCallbacks.run(c, player);
        return new Click(key, CraftConnections.game(player), snbt);
    }
}
