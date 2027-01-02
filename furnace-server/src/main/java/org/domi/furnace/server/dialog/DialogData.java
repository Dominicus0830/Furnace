// 대화 창 정의(바닐라 server.dialog 코덱)를 NBT 로 읽어 검사하고 바닐라가 다시 적는 꼴로 바꾼다.
// 기본값과 같은 선택 필드는 빠지고, 원소 하나짜리 본문 목록은 원소만 적는다. 틀리면 Invalid.
// 버튼을 눌렀을 때의 명령 틀 채우기는 클라이언트가 하므로 서버는 검사만 한다.
package org.domi.furnace.server.dialog;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ComponentPatch;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.scores.TextTags;

@VanillaPort("net.minecraft.server.dialog.Dialog")
public final class DialogData {

    public static final String REGISTRY = "minecraft:dialog";

    /** 코덱 실패(메시지는 명령 오류에 실린다). */
    public static final class Invalid extends RuntimeException {
        public Invalid(String message) { super(message, null, false, false); }
    }

    private static final Set<String> AFTER_ACTIONS = Set.of("close", "none", "wait_for_response");
    private static final int MAX_DEPTH = 16;   // 대화 창 안의 대화 창(show_dialog·dialog_list) 한도

    private DialogData() {}

    /** 직접 정의(compound)를 읽어 바닐라 꼴로 돌려준다. */
    public static NbtCompound decode(Object tag) { return dialog(tag, 0); }

    // ------------------------------------------------------------------ 대화 창

    private static NbtCompound dialog(Object tag, int depth) {
        if (depth > MAX_DEPTH) throw new Invalid("Dialog nested too deeply");
        NbtCompound in = map(tag);
        NbtCompound out = new NbtCompound();
        String type = id(required(in, "type"));
        out.putString("type", type);
        switch (type) {
            case "minecraft:notice" -> {
                common(in, out);
                Object a = in.tags().get("action");
                if (a != null) {
                    NbtCompound b = button(a, depth);
                    if (!isDefaultNoticeButton(b)) out.put("action", b);
                }
            }
            case "minecraft:confirmation" -> {
                common(in, out);
                out.put("yes", button(required(in, "yes"), depth));
                out.put("no", button(required(in, "no"), depth));
            }
            case "minecraft:multi_action" -> {
                common(in, out);
                NbtList actions = new NbtList((byte) 0);
                for (Object o : nonEmpty(required(in, "actions"))) actions.add(button(o, depth));
                out.put("actions", actions);
                exitAndColumns(in, out, depth);
            }
            case "minecraft:server_links" -> {
                common(in, out);
                exitAndColumns(in, out, depth);
                optInt(in, out, "button_width", 150, 1, 1024);
            }
            case "minecraft:dialog_list" -> {
                common(in, out);
                out.put("dialogs", holderSet(required(in, "dialogs"), depth));
                exitAndColumns(in, out, depth);
                optInt(in, out, "button_width", 150, 1, 1024);
            }
            default -> throw new Invalid("Unknown registry key in ResourceKey[minecraft:root / minecraft:dialog_type]: " + type);
        }
        return out;
    }

    private static void exitAndColumns(NbtCompound in, NbtCompound out, int depth) {
        Object exit = in.tags().get("exit_action");
        if (exit != null) out.put("exit_action", button(exit, depth));
        optInt(in, out, "columns", 2, 1, Integer.MAX_VALUE);
    }

    private static void common(NbtCompound in, NbtCompound out) {
        out.put("title", component(required(in, "title")));
        Object external = in.tags().get("external_title");
        if (external != null) out.put("external_title", component(external));
        optBool(in, out, "can_close_with_escape", true);
        optBool(in, out, "pause", true);
        Object after = in.tags().get("after_action");
        String action = after == null ? "close" : string(after);
        if (!AFTER_ACTIONS.contains(action)) throw new Invalid("Unknown element name:" + action);
        if (!action.equals("close")) out.putString("after_action", action);
        Object pause = in.tags().get("pause");
        if ((pause == null || bool(pause)) && action.equals("none")) {
            throw new Invalid("Dialogs that pause the game must use after_action values that unpause it after user action!");
        }
        Object body = in.tags().get("body");
        if (body != null) {
            List<Object> items = compact(body);
            if (items.size() == 1) {
                out.put("body", body(items.get(0)));
            } else if (!items.isEmpty()) {
                NbtList l = new NbtList((byte) 0);
                for (Object o : items) l.add(body(o));
                out.put("body", l);
            }
        }
        Object inputs = in.tags().get("inputs");
        if (inputs != null) {
            NbtList l = new NbtList((byte) 0);
            for (Object o : list(inputs)) l.add(input(o));
            if (l.size() > 0) out.put("inputs", l);
        }
    }

    /** HolderSet: "#태그", id 하나, 또는 목록(모두 id 이거나 모두 직접 정의). */
    private static Object holderSet(Object tag, int depth) {
        if (tag instanceof String s && s.startsWith("#")) return "#" + id(s.substring(1));
        List<Object> items = compact(tag);
        if (items.size() == 1) return holder(items.get(0), depth + 1);
        NbtList l = new NbtList((byte) 0);
        for (Object o : items) {
            if (o instanceof String != items.get(0) instanceof String) throw new Invalid("Mixed type list: " + o);
            l.add(holder(o, depth + 1));
        }
        return l;
    }

    /** Holder: 등록된 id(문자열) 또는 직접 정의(compound). */
    private static Object holder(Object tag, int depth) {
        if (tag instanceof String s) {
            String full = id(s);
            if (RegistrySet.current().indexOf(REGISTRY, full) < 0) {
                throw new Invalid("Failed to get element ResourceKey[minecraft:dialog / " + full + "]");
            }
            return full;
        }
        return dialog(tag, depth);
    }

    // ------------------------------------------------------------------ 버튼·동작

    private static NbtCompound button(Object tag, int depth) {
        NbtCompound in = map(tag);
        NbtCompound out = new NbtCompound();
        out.put("label", component(required(in, "label")));
        Object tooltip = in.tags().get("tooltip");
        if (tooltip != null) out.put("tooltip", component(tooltip));
        optInt(in, out, "width", 150, 1, 1024);
        Object action = in.tags().get("action");
        if (action != null) out.put("action", action(action, depth));
        return out;
    }

    private static boolean isDefaultNoticeButton(NbtCompound b) {
        return b.tags().size() == 1 && b.tags().get("label") instanceof NbtCompound l && l.tags().size() == 1
                && "gui.ok".equals(l.tags().get("translate"));
    }

    private static NbtCompound action(Object tag, int depth) {
        NbtCompound in = map(tag);
        NbtCompound out = new NbtCompound();
        String type = id(required(in, "type"));
        out.putString("type", type);
        switch (type) {
            case "minecraft:open_url" -> out.putString("url", url(string(required(in, "url"))));
            case "minecraft:run_command", "minecraft:suggest_command" -> out.putString("command", chatString(string(required(in, "command"))));
            case "minecraft:change_page" -> out.putInt("page", intIn(required(in, "page"), 1, Integer.MAX_VALUE));
            case "minecraft:copy_to_clipboard" -> out.putString("value", string(required(in, "value")));
            case "minecraft:show_dialog" -> out.put("dialog", holder(required(in, "dialog"), depth + 1));
            case "minecraft:custom" -> {
                out.putString("id", id(required(in, "id")));
                Object payload = in.tags().get("payload");
                if (payload != null) out.put("payload", payload);
            }
            case "minecraft:dynamic/run_command" -> out.putString("template", template(string(required(in, "template"))));
            case "minecraft:dynamic/custom" -> {
                out.putString("id", id(required(in, "id")));
                Object additions = in.tags().get("additions");
                if (additions != null) out.put("additions", map(additions));
            }
            default -> throw new Invalid("Unknown registry key in ResourceKey[minecraft:root / minecraft:dialog_action_type]: " + type);
        }
        return out;
    }

    private static String url(String s) {
        try {
            URI uri = new URI(s);
            if (uri.getScheme() == null) throw new Invalid("Missing protocol in URI: " + s);
            String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) throw new Invalid("Unsupported protocol in URI: " + s);
            return uri.toString();
        } catch (URISyntaxException e) {
            throw new Invalid(e.getMessage());
        }
    }

    private static String chatString(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == 167 || c < ' ' || c == 127) throw new Invalid("Disallowed chat character: '" + c + "'");
        }
        return s;
    }

    /** 바닐라 StringTemplate.fromString 의 검사: $(이름)이 하나는 있어야 한다. */
    private static String template(String s) {
        int from = 0, at = s.indexOf('$'), variables = 0;
        while (at != -1) {
            if (at != s.length() - 1 && s.charAt(at + 1) == '(') {
                int end = s.indexOf(')', at + 1);
                if (end == -1) throw new Invalid("Failed to parse template " + s + ": Unterminated macro variable");
                String name = s.substring(at + 2, end);
                if (!variableName(name)) throw new Invalid("Failed to parse template " + s + ": Invalid macro variable name '" + name + "'");
                variables++;
                from = end + 1;
                at = s.indexOf('$', from);
            } else {
                at = s.indexOf('$', at + 1);
            }
        }
        if (variables == 0) throw new Invalid("Failed to parse template " + s + ": No variables in macro");
        return s;
    }

    private static boolean variableName(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_') return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ 본문·입력

    private static NbtCompound body(Object tag) {
        NbtCompound in = map(tag);
        NbtCompound out = new NbtCompound();
        String type = id(required(in, "type"));
        out.putString("type", type);
        switch (type) {
            case "minecraft:plain_message" -> message(in, out);
            case "minecraft:item" -> {
                out.put("item", item(required(in, "item")));
                Object description = in.tags().get("description");
                if (description != null) {
                    NbtCompound d = new NbtCompound();
                    if (description instanceof NbtCompound c && c.tags().containsKey("contents")) message(c, d);
                    else d.put("contents", component(description));
                    out.put("description", d);
                }
                optBool(in, out, "show_decorations", true);
                optBool(in, out, "show_tooltip", true);
                optInt(in, out, "width", 16, 1, 256);
                optInt(in, out, "height", 16, 1, 256);
            }
            default -> throw new Invalid("Unknown registry key in ResourceKey[minecraft:root / minecraft:dialog_body_type]: " + type);
        }
        return out;
    }

    private static void message(NbtCompound in, NbtCompound out) {
        out.put("contents", component(required(in, "contents")));
        optInt(in, out, "width", 200, 1, 1024);
    }

    /** 아이템 본문의 아이템(ItemStack.STRICT_CODEC): id 는 등록된 것, 개수는 늘 적고 1..99 를 벗어나면 1, 최대 겹침 수보다 많으면 실패. */
    private static NbtCompound item(Object tag) {
        NbtCompound in = map(tag);
        String id = id(required(in, "id"));
        if (ItemContext.installed() && ItemContext.id("minecraft:item", id) == null) throw new Invalid("Unknown registry key in minecraft:item: " + id);
        if (id.equals("minecraft:air")) throw new Invalid("Item must not be minecraft:air");
        NbtCompound out = new NbtCompound();
        out.putString("id", id);
        Object count = in.tags().get("count");
        int n = count instanceof Number c && c.intValue() >= 1 && c.intValue() <= 99 ? c.intValue() : 1;
        out.putInt("count", n);
        ComponentPatch patch = ComponentPatch.EMPTY;
        Object components = in.tags().get("components");
        if (components != null) {
            try {
                patch = ComponentPatch.fromCodec(components);
            } catch (org.domi.furnace.server.item.CodecException e) {
                throw new Invalid(e.getMessage());
            }
            if (!map(components).tags().isEmpty()) out.put("components", components);
        }
        if (ItemContext.installed()) {
            ItemStack stack = new ItemStack(ItemContext.id("minecraft:item", id), n, patch.normalizedFor(id));
            int max = ItemStackCodecs.maxStackSize(stack);
            if (n > max) throw new Invalid("Item stack with stack size of " + n + " was larger than maximum: " + max);
        }
        return out;
    }

    private static NbtCompound input(Object tag) {
        NbtCompound in = map(tag);
        NbtCompound out = new NbtCompound();
        String key = string(required(in, "key"));
        if (!variableName(key)) throw new Invalid(key + " is not a valid input name");
        out.putString("key", key);
        String type = id(required(in, "type"));
        out.putString("type", type);
        switch (type) {
            case "minecraft:boolean" -> {
                out.put("label", component(required(in, "label")));
                optBool(in, out, "initial", false);
                optString(in, out, "on_true", "true");
                optString(in, out, "on_false", "false");
            }
            case "minecraft:number_range" -> {
                optInt(in, out, "width", 200, 1, 1024);
                out.put("label", component(required(in, "label")));
                optString(in, out, "label_format", "options.generic_value");
                float start = number(required(in, "start")).floatValue(), end = number(required(in, "end")).floatValue();
                out.putFloat("start", start);
                out.putFloat("end", end);
                Object initial = in.tags().get("initial");
                if (initial != null) {
                    double v = number(initial).floatValue(), min = Math.min(start, end), max = Math.max(start, end);
                    if (v < min || v > max) throw new Invalid("Initial value " + v + " is outside of range [" + min + ", " + max + "]");
                    out.putFloat("initial", (float) v);
                }
                Object step = in.tags().get("step");
                if (step != null) {
                    float v = number(step).floatValue();
                    if (!(v > 0.0F)) throw new Invalid("Value must be positive: " + v);
                    out.putFloat("step", v);
                }
            }
            case "minecraft:single_option" -> {
                optInt(in, out, "width", 200, 1, 1024);
                NbtList options = new NbtList((byte) 0);
                int initials = 0;
                for (Object o : nonEmpty(required(in, "options"))) {
                    NbtCompound e = new NbtCompound();
                    if (o instanceof String s) {
                        e.putString("id", s);
                    } else {
                        NbtCompound m = map(o);
                        e.putString("id", string(required(m, "id")));
                        Object display = m.tags().get("display");
                        if (display != null) e.put("display", component(display));
                        optBool(m, e, "initial", false);
                        if (e.tags().containsKey("initial")) initials++;
                    }
                    options.add(e);
                }
                if (initials > 1) throw new Invalid("Multiple initial values");
                out.put("options", options);
                out.put("label", component(required(in, "label")));
                optBool(in, out, "label_visible", true);
            }
            case "minecraft:text" -> {
                optInt(in, out, "width", 200, 1, 1024);
                out.put("label", component(required(in, "label")));
                optBool(in, out, "label_visible", true);
                optString(in, out, "initial", "");
                optInt(in, out, "max_length", 32, 1, Integer.MAX_VALUE);
                Object multiline = in.tags().get("multiline");
                if (multiline != null) {
                    NbtCompound m = map(multiline);
                    NbtCompound o = new NbtCompound();
                    if (m.tags().get("max_lines") != null) o.putInt("max_lines", intIn(m.tags().get("max_lines"), 1, Integer.MAX_VALUE));
                    if (m.tags().get("height") != null) o.putInt("height", intIn(m.tags().get("height"), 1, 512));
                    out.put("multiline", o);
                }
                int max = in.tags().get("max_length") == null ? 32 : number(in.tags().get("max_length")).intValue();
                if (in.tags().get("initial") instanceof String s && s.length() > max) throw new Invalid("Default text length exceeds allowed size");
            }
            default -> throw new Invalid("Unknown registry key in ResourceKey[minecraft:root / minecraft:input_control_type]: " + type);
        }
        return out;
    }

    // ------------------------------------------------------------------ 값 읽기(NbtOps 규칙)

    private static Object component(Object tag) {
        Text text = TextTags.tagToText(tag);
        if (text == null) throw new Invalid("Not a component: " + tag);
        return TextTags.textToTag(text);
    }

    private static NbtCompound map(Object tag) {
        if (tag instanceof NbtCompound c) return c;
        throw new Invalid("Not a map: " + tag);
    }

    private static Object required(NbtCompound c, String key) {
        Object v = c.tags().get(key);
        if (v == null) throw new Invalid("No key " + key + " in MapLike[" + c.tags().keySet() + "]");
        return v;
    }

    private static String string(Object tag) {
        if (tag instanceof String s) return s;
        throw new Invalid("Not a string: " + tag);
    }

    private static String id(Object tag) {
        String s = string(tag);
        ResourceId r = ResourceId.tryParse(s);
        if (r == null) throw new Invalid("Not a valid resource location: " + s);
        return r.toString();
    }

    private static Number number(Object tag) {
        if (tag instanceof Number n) return n;
        throw new Invalid("Not a number: " + tag);
    }

    private static boolean bool(Object tag) { return number(tag).byteValue() != 0; }

    private static int intIn(Object tag, int min, int max) {
        int v = number(tag).intValue();
        if (v < min || v > max) {
            if (min == 1 && max == Integer.MAX_VALUE) throw new Invalid("Value must be positive: " + v);
            throw new Invalid("Value " + v + " outside of range [" + min + ":" + max + "]");
        }
        return v;
    }

    private static List<Object> list(Object tag) {
        if (tag instanceof NbtList l) return l.items();
        throw new Invalid("Not a list: " + tag);
    }

    /** compactListCodec: 목록이 아니면 원소 하나. */
    private static List<Object> compact(Object tag) { return tag instanceof NbtList l ? l.items() : List.of(tag); }

    private static List<Object> nonEmpty(Object tag) {
        List<Object> l = list(tag);
        if (l.isEmpty()) throw new Invalid("List must have contents");
        return l;
    }

    private static void optBool(NbtCompound in, NbtCompound out, String key, boolean def) {
        Object v = in.tags().get(key);
        if (v != null && bool(v) != def) out.putBoolean(key, bool(v));
    }

    private static void optInt(NbtCompound in, NbtCompound out, String key, int def, int min, int max) {
        Object v = in.tags().get(key);
        if (v == null) return;
        int i = intIn(v, min, max);
        if (i != def) out.putInt(key, i);
    }

    private static void optString(NbtCompound in, NbtCompound out, String key, String def) {
        Object v = in.tags().get(key);
        if (v != null && !string(v).equals(def)) out.putString(key, string(v));
    }
}
