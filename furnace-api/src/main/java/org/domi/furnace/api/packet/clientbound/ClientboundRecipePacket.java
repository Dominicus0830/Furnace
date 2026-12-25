// 1.21.1 의 레시피 책 갱신(recipe). 1.21.3 에는 이 패킷이 없어 PacketService.isSupported 가 false 이고, 책 갱신은
// RECIPE_BOOK_ADD·RECIPE_BOOK_REMOVE·RECIPE_BOOK_SETTINGS 로 보낸다. 알려진 레시피를 INIT(처음 통째로)·ADD·REMOVE 하고 책 설정(제작·화로 등 칸별 열림·거름)을 보낸다.
package org.domi.furnace.api.packet.clientbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundRecipePacket(State state, BookSettings settings, List<String> recipes, Optional<List<String>> toHighlight)
        implements ClientboundPacket, FieldBacked {

    /** 와이어 번호 = 서수. toHighlight 는 INIT 일 때만 있어야 한다(코덱이 거절). */
    public enum State { INIT, ADD, REMOVE }

    /** 칸(제작·화로·용광로·훈연기)마다 책이 열려 있는지와 거름이 켜졌는지. */
    public record BookSettings(boolean craftingOpen, boolean craftingFiltering, boolean furnaceOpen, boolean furnaceFiltering,
                               boolean blastFurnaceOpen, boolean blastFurnaceFiltering, boolean smokerOpen, boolean smokerFiltering) {
        PacketStruct fields() {
            return PacketStruct.of().with("crafting_open", craftingOpen).with("crafting_filtering", craftingFiltering)
                    .with("furnace_open", furnaceOpen).with("furnace_filtering", furnaceFiltering)
                    .with("blast_furnace_open", blastFurnaceOpen).with("blast_furnace_filtering", blastFurnaceFiltering)
                    .with("smoker_open", smokerOpen).with("smoker_filtering", smokerFiltering);
        }

        static BookSettings of(PacketStruct s) {
            return new BookSettings((Boolean) s.get("crafting_open"), (Boolean) s.get("crafting_filtering"), (Boolean) s.get("furnace_open"),
                    (Boolean) s.get("furnace_filtering"), (Boolean) s.get("blast_furnace_open"), (Boolean) s.get("blast_furnace_filtering"),
                    (Boolean) s.get("smoker_open"), (Boolean) s.get("smoker_filtering"));
        }
    }

    public ClientboundRecipePacket {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(settings, "settings");
        recipes = List.copyOf(recipes);
        toHighlight = Objects.requireNonNull(toHighlight, "toHighlight").map(List::copyOf);
    }

    @Override
    public PacketType<ClientboundRecipePacket> type() { return PacketTypes.Clientbound.RECIPE; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("state", state.name()).with("book_settings", settings.fields()).with("recipes", recipes).with("to_highlight", toHighlight);
    }

    @SuppressWarnings("unchecked")
    public static ClientboundRecipePacket of(PacketStruct f) {
        return new ClientboundRecipePacket(State.valueOf((String) f.get("state")), BookSettings.of((PacketStruct) f.get("book_settings")),
                (List<String>) f.get("recipes"), (Optional<List<String>>) f.get("to_highlight"));
    }
}
