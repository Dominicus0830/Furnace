// 클라이언트가 보낸 아이템 안의 글자 수 상한 검사(Paper item-validation 대응). 켜진 상한이 없으면(기본 = 바닐라) 아무것도 하지 않는다.
// 이름·설명·책 쪽·저자의 길이가 상한을 넘으면 CodecException — 디코드 실패와 같이 연결을 끊는다.
// 상자·묶음 같은 안에 든 아이템도 같은 상한으로 검사한다(안에 숨겨 우회하지 못하게).
package org.domi.furnace.server.net;

import org.domi.furnace.server.item.CodecException;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;

final class ItemValidation {

    private static final int MAX_DEPTH = 16;

    private ItemValidation() {}

    static void check(ItemStack s, ConnectionLimits l) {
        if (s == null || s.isEmpty() || !l.itemValidationEnabled()) return;
        item(s.tag().nbt(), l, 0);
    }

    private static void item(NbtCompound tag, ConnectionLimits l, int depth) {
        if (tag == null) return;
        if (tag.tags().get("display") instanceof NbtCompound display) {
            text(display.tags().get("Name"), l.displayNameLength(), "display name");
            text(display.tags().get("LocName"), l.itemNameLength(), "loc name");
            lines(display.tags().get("Lore"), l.loreLineLength(), "lore");
        }
        text(tag.tags().get("author"), l.bookAuthorLength(), "book author");
        lines(tag.tags().get("pages"), l.bookPageLength(), "book page");
        if (tag.tags().get("filtered_pages") instanceof NbtCompound pages) {
            for (Object page : pages.tags().values()) text(page, l.bookPageLength(), "book page");
        }
        nested(tag, l, depth);
    }

    private static void lines(Object v, int max, String what) {
        if (v instanceof NbtList lines) for (Object line : lines.items()) text(line, max, what);
    }

    /** 안에 든 아이템({id, Count, tag})을 찾아 같은 검사를 한다. */
    private static void nested(Object v, ConnectionLimits l, int depth) {
        if (depth > MAX_DEPTH) throw new CodecException("item-validation: the item is nested too deeply");
        if (v instanceof NbtCompound m) {
            for (var e : m.tags().entrySet()) {
                if (e.getKey().equals("tag") && e.getValue() instanceof NbtCompound inner) item(inner, l, depth + 1);
                else nested(e.getValue(), l, depth + 1);
            }
        } else if (v instanceof NbtList list) {
            for (Object child : list.items()) nested(child, l, depth + 1);
        }
    }

    private static void text(Object v, int max, String what) {
        if (max <= 0 || !(v instanceof String s)) return;
        if (s.length() > max) {
            throw new CodecException("item-validation: the length of " + what + " (" + s.length() + ") exceeds the limit " + max);
        }
    }
}
