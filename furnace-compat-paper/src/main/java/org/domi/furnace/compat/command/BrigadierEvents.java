// Brigadier 타입이 낀 Paper 이벤트(AsyncPlayerSendCommandsEvent·AsyncPlayerSendSuggestionsEvent)의 Furnace ↔ Bukkit 변환 몸통.
// Mappings 가 Brigadier 없이도 링크되도록 이 클래스에 둔다(플러그인이 그 이벤트를 쓸 때만, 곧 Brigadier 묶음이 붙은 뒤에만 불린다).
package org.domi.furnace.compat.command;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent;
import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.IntegerSuggestion;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import org.bukkit.event.Event;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.compat.paper.Compat;

public final class BrigadierEvents {

    private BrigadierEvents() {}

    // ------------------------------------------------------------------ AsyncPlayerSendCommandsEvent

    /** 클라이언트 트리를 플러그인 Brigadier 루트로 비춘 Bukkit 이벤트. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Event commandsCreate(org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent f) {
        var mirror = ClientTreeBridge.toPlugin(f.root());
        var b = new AsyncPlayerSendCommandsEvent(Compat.player(f.player()), mirror.root(), f.hasFiredAsync());
        ClientTreeBridge.remember(b, mirror);
        return b;
    }

    /** 처리기가 고친 루트를 클라이언트 트리에 되돌린다. */
    public static void commandsPush(org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent f, Event b) {
        var mirror = ClientTreeBridge.recall(b);
        if (mirror != null) ClientTreeBridge.apply(mirror, f.root());
    }

    // ------------------------------------------------------------------ AsyncPlayerSendSuggestionsEvent

    public static Event suggestionsCreate(org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent f) {
        return new AsyncPlayerSendSuggestionsEvent(Compat.player(f.player()), toBrigadier(f), f.buffer());
    }

    public static void suggestionsPush(org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent f, Event be) {
        var sg = ((AsyncPlayerSendSuggestionsEvent) be).getSuggestions();
        if (sg == null) return;
        var next = new ArrayList<CommandBuilder.Suggestion>(sg.getList().size());
        for (var x : sg.getList()) {
            next.add(new CommandBuilder.Suggestion(x.getRange().getStart(), x.getRange().getEnd(), x.getText(),
                    x.getTooltip() == null ? null : BrigadierCommands.text(x.getTooltip()), x instanceof IntegerSuggestion));
        }
        if (!next.equals(f.suggestions())) {
            f.suggestions().clear();
            f.suggestions().addAll(next);
        }
        if (sg.getRange().getStart() != f.rangeStart() || sg.getRange().getEnd() != f.rangeEnd()) f.setRange(sg.getRange().getStart(), sg.getRange().getEnd());
    }

    public static void suggestionsPull(org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent f, Event be) {
        ((AsyncPlayerSendSuggestionsEvent) be).setSuggestions(toBrigadier(f));
    }

    /** API 자동완성 묶음 → Brigadier 묶음(전체 범위는 이벤트가 가진 그대로). */
    private static Suggestions toBrigadier(org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent f) {
        var out = new ArrayList<Suggestion>(f.suggestions().size());
        for (var x : f.suggestions()) {
            var r = StringRange.between(x.start(), x.end());
            com.mojang.brigadier.Message tip = x.tooltip() == null ? null
                    : org.domi.furnace.compat.nms.NmsBrigadier.message(net.minecraft.network.chat.Component.fromFurnace(x.tooltip()));
            out.add(x.integer() ? new IntegerSuggestion(r, Integer.parseInt(x.text()), tip) : new Suggestion(r, x.text(), tip));
        }
        return new Suggestions(StringRange.between(f.rangeStart(), f.rangeEnd()), out);
    }
}
