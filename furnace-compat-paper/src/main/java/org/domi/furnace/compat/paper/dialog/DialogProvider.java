package org.domi.furnace.compat.paper.dialog;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogInstancesProvider;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import io.papermc.paper.registry.data.dialog.input.BooleanDialogInput;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.NumberRangeDialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.ConfirmationType;
import io.papermc.paper.registry.data.dialog.type.DialogListType;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.data.dialog.type.MultiActionType;
import io.papermc.paper.registry.data.dialog.type.NoticeType;
import io.papermc.paper.registry.data.dialog.type.ServerLinksType;
import io.papermc.paper.registry.set.RegistrySet;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;

/** Paper {@code DialogInstancesProvider}: 만드는 값은 모두 바닐라 코덱의 NBT 를 갖는 record 다. */
public final class DialogProvider implements DialogInstancesProvider {

    // ------------------------------------------------------------------ 틀·버튼

    record Base(Component title, Component externalTitle, boolean canCloseWithEscape, boolean pause, DialogBase.DialogAfterAction afterAction,
                List<DialogBody> body, List<DialogInput> inputs) implements DialogBase {
        /** 대화 창 compound 에 공통 칸을 적는다. */
        void write(NbtCompound out) {
            out.put("title", DialogNbt.text(title));
            if (externalTitle != null) out.put("external_title", DialogNbt.text(externalTitle));
            out.putBoolean("can_close_with_escape", canCloseWithEscape);
            out.putBoolean("pause", pause);
            out.putString("after_action", DialogBase.DialogAfterAction.NAMES.key(afterAction));
            if (!body.isEmpty()) out.put("body", DialogNbt.list(body.stream().map(DialogProvider::nbt).toList()));
            if (!inputs.isEmpty()) out.put("inputs", DialogNbt.list(inputs.stream().map(DialogProvider::nbt).toList()));
        }
    }

    private static final class BaseBuilder implements DialogBase.Builder {
        private final Component title;
        private Component externalTitle;
        private boolean escape = true, pause = true;
        private DialogBase.DialogAfterAction after = DialogBase.DialogAfterAction.CLOSE;
        private List<DialogBody> body = List.of();
        private List<DialogInput> inputs = List.of();

        BaseBuilder(Component title) { this.title = title; }

        @Override public DialogBase.Builder externalTitle(Component v) { externalTitle = v; return this; }
        @Override public DialogBase.Builder canCloseWithEscape(boolean v) { escape = v; return this; }
        @Override public DialogBase.Builder pause(boolean v) { pause = v; return this; }
        @Override public DialogBase.Builder afterAction(DialogBase.DialogAfterAction v) { after = v; return this; }
        @Override public DialogBase.Builder body(List<? extends DialogBody> v) { body = List.copyOf(v); return this; }
        @Override public DialogBase.Builder inputs(List<? extends DialogInput> v) { inputs = List.copyOf(v); return this; }

        @Override
        public DialogBase build() {
            if (pause && after == DialogBase.DialogAfterAction.NONE) {
                throw new IllegalArgumentException("Dialogs that pause the game must use after_action values that unpause it after user action!");
            }
            return new Base(title, externalTitle, escape, pause, after, body, inputs);
        }
    }

    record Button(Component label, Component tooltip, int width, DialogAction action) implements ActionButton {
        NbtCompound nbt() {
            NbtCompound out = new NbtCompound().put("label", DialogNbt.text(label)).putInt("width", width);
            if (tooltip != null) out.put("tooltip", DialogNbt.text(tooltip));
            if (action != null) out.put("action", DialogProvider.nbt(action));
            return out;
        }
    }

    private static final class ButtonBuilder implements ActionButton.Builder {
        private final Component label;
        private Component tooltip;
        private int width = 150;
        private DialogAction action;

        ButtonBuilder(Component label) { this.label = label; }

        @Override public ActionButton.Builder tooltip(Component v) { tooltip = v; return this; }
        @Override public ActionButton.Builder width(int v) { width = range("width", v, 1, 1024); return this; }
        @Override public ActionButton.Builder action(DialogAction v) { action = v; return this; }
        @Override public ActionButton build() { return new Button(label, tooltip, width, action); }
    }

    // ------------------------------------------------------------------ 동작

    record Static(ClickEvent value) implements DialogAction.StaticAction {}

    record Template(String template) implements DialogAction.CommandTemplateAction {}

    public record Custom(Key id, BinaryTagHolder additions) implements DialogAction.CustomClickAction {}

    static NbtCompound nbt(DialogAction action) {
        return switch (action) {
            case DialogAction.StaticAction a -> DialogNbt.clickEvent(a.value());
            case DialogAction.CommandTemplateAction a -> new NbtCompound().putString("type", "minecraft:dynamic/run_command").putString("template", a.template());
            case Custom c -> {
                NbtCompound out = new NbtCompound().putString("type", "minecraft:dynamic/custom").putString("id", c.id().asString());
                if (c.additions() != null) out.put("additions", Snbt.parse(c.additions().string()));
                yield out;
            }
            default -> throw new IllegalArgumentException("Unknown dialog action: " + action);
        };
    }

    // ------------------------------------------------------------------ 본문

    record Plain(Component contents, int width) implements PlainMessageDialogBody {
        NbtCompound message() { return new NbtCompound().put("contents", DialogNbt.text(contents)).putInt("width", width); }
    }

    record Item(ItemStack item, PlainMessageDialogBody description, boolean showDecorations, boolean showTooltip, int width, int height)
            implements ItemDialogBody {}

    static NbtCompound nbt(DialogBody body) {
        return switch (body) {
            case Plain p -> p.message().putString("type", "minecraft:plain_message");
            case Item i -> {
                NbtCompound out = new NbtCompound().putString("type", "minecraft:item").put("item", DialogNbt.item(i.item()))
                        .putBoolean("show_decorations", i.showDecorations()).putBoolean("show_tooltip", i.showTooltip())
                        .putInt("width", i.width()).putInt("height", i.height());
                if (i.description() != null) out.put("description", ((Plain) i.description()).message());
                yield out;
            }
            default -> throw new IllegalArgumentException("Unknown dialog body: " + body);
        };
    }

    private static final class ItemBuilder implements ItemDialogBody.Builder {
        private final ItemStack item;
        private PlainMessageDialogBody description;
        private boolean decorations = true, tooltip = true;
        private int width = 16, height = 16;

        ItemBuilder(ItemStack item) { this.item = item.clone(); }

        @Override public ItemDialogBody.Builder description(PlainMessageDialogBody v) { description = v; return this; }
        @Override public ItemDialogBody.Builder showDecorations(boolean v) { decorations = v; return this; }
        @Override public ItemDialogBody.Builder showTooltip(boolean v) { tooltip = v; return this; }
        @Override public ItemDialogBody.Builder width(int v) { width = range("width", v, 1, 256); return this; }
        @Override public ItemDialogBody.Builder height(int v) { height = range("height", v, 1, 256); return this; }
        @Override public ItemDialogBody build() { return new Item(item, description, decorations, tooltip, width, height); }
    }

    // ------------------------------------------------------------------ 입력

    record Bool(String key, Component label, boolean initial, String onTrue, String onFalse) implements BooleanDialogInput {}

    record Range(String key, int width, Component label, String labelFormat, float start, float end, Float initial, Float step)
            implements NumberRangeDialogInput {}

    record Entry(String id, Component display, boolean initial) implements SingleOptionDialogInput.OptionEntry {}

    record Option(String key, int width, List<SingleOptionDialogInput.OptionEntry> entries, Component label, boolean labelVisible)
            implements SingleOptionDialogInput {}

    record Multiline(Integer maxLines, Integer height) implements TextDialogInput.MultilineOptions {}

    record Text(String key, int width, Component label, boolean labelVisible, String initial, int maxLength, TextDialogInput.MultilineOptions multiline)
            implements TextDialogInput {}

    static NbtCompound nbt(DialogInput input) {
        NbtCompound out = new NbtCompound().putString("key", input.key());
        switch (input) {
            case Bool b -> out.putString("type", "minecraft:boolean").put("label", DialogNbt.text(b.label())).putBoolean("initial", b.initial())
                    .putString("on_true", b.onTrue()).putString("on_false", b.onFalse());
            case Range r -> {
                out.putString("type", "minecraft:number_range").putInt("width", r.width()).put("label", DialogNbt.text(r.label()))
                        .putString("label_format", r.labelFormat()).putFloat("start", r.start()).putFloat("end", r.end());
                if (r.initial() != null) out.putFloat("initial", r.initial());
                if (r.step() != null) out.putFloat("step", r.step());
            }
            case Option o -> {
                out.putString("type", "minecraft:single_option").putInt("width", o.width()).put("label", DialogNbt.text(o.label()))
                        .putBoolean("label_visible", o.labelVisible());
                out.put("options", DialogNbt.list(o.entries().stream().map(e -> {
                    Entry entry = (Entry) e;
                    NbtCompound c = new NbtCompound().putString("id", entry.id()).putBoolean("initial", entry.initial());
                    if (entry.display() != null) c.put("display", DialogNbt.text(entry.display()));
                    return c;
                }).toList()));
            }
            case Text t -> {
                out.putString("type", "minecraft:text").putInt("width", t.width()).put("label", DialogNbt.text(t.label()))
                        .putBoolean("label_visible", t.labelVisible()).putString("initial", t.initial()).putInt("max_length", t.maxLength());
                if (t.multiline() instanceof Multiline m) {
                    NbtCompound c = new NbtCompound();
                    if (m.maxLines() != null) c.putInt("max_lines", m.maxLines());
                    if (m.height() != null) c.putInt("height", m.height());
                    out.put("multiline", c);
                }
            }
            default -> throw new IllegalArgumentException("Unknown dialog input: " + input);
        }
        return out;
    }

    private static final class BoolBuilder implements BooleanDialogInput.Builder {
        private final String key;
        private final Component label;
        private boolean initial;
        private String onTrue = "true", onFalse = "false";

        BoolBuilder(String key, Component label) { this.key = name(key); this.label = label; }

        @Override public BooleanDialogInput.Builder initial(boolean v) { initial = v; return this; }
        @Override public BooleanDialogInput.Builder onTrue(String v) { onTrue = v; return this; }
        @Override public BooleanDialogInput.Builder onFalse(String v) { onFalse = v; return this; }
        @Override public BooleanDialogInput build() { return new Bool(key, label, initial, onTrue, onFalse); }
    }

    private static final class RangeBuilder implements NumberRangeDialogInput.Builder {
        private final String key;
        private final Component label;
        private final float start, end;
        private int width = 200;
        private String format = "options.generic_value";
        private Float initial, step;

        RangeBuilder(String key, Component label, float start, float end) { this.key = name(key); this.label = label; this.start = start; this.end = end; }

        @Override public NumberRangeDialogInput.Builder width(int v) { width = range("width", v, 1, 1024); return this; }
        @Override public NumberRangeDialogInput.Builder labelFormat(String v) { format = v; return this; }
        @Override public NumberRangeDialogInput.Builder initial(Float v) { initial = v; return this; }

        @Override
        public NumberRangeDialogInput.Builder step(Float v) {
            if (v != null && !(v > 0)) throw new IllegalArgumentException("step must be positive: " + v);
            step = v;
            return this;
        }

        @Override
        public NumberRangeDialogInput build() {
            if (initial != null && (initial < Math.min(start, end) || initial > Math.max(start, end))) {
                throw new IllegalArgumentException("Initial value " + initial + " is outside of range");
            }
            return new Range(key, width, label, format, start, end, initial, step);
        }
    }

    private static final class OptionBuilder implements SingleOptionDialogInput.Builder {
        private final String key;
        private final Component label;
        private final List<SingleOptionDialogInput.OptionEntry> entries;
        private int width = 200;
        private boolean visible = true;

        OptionBuilder(String key, Component label, List<SingleOptionDialogInput.OptionEntry> entries) {
            if (entries.isEmpty()) throw new IllegalArgumentException("entries must not be empty");
            if (entries.stream().filter(SingleOptionDialogInput.OptionEntry::initial).count() > 1) throw new IllegalArgumentException("Multiple initial values");
            this.key = name(key);
            this.label = label;
            this.entries = List.copyOf(entries);
        }

        @Override public SingleOptionDialogInput.Builder width(int v) { width = range("width", v, 1, 1024); return this; }
        @Override public SingleOptionDialogInput.Builder labelVisible(boolean v) { visible = v; return this; }
        @Override public SingleOptionDialogInput build() { return new Option(key, width, entries, label, visible); }
    }

    private static final class TextBuilder implements TextDialogInput.Builder {
        private final String key;
        private final Component label;
        private int width = 200, maxLength = 32;
        private boolean visible = true;
        private String initial = "";
        private TextDialogInput.MultilineOptions multiline;

        TextBuilder(String key, Component label) { this.key = name(key); this.label = label; }

        @Override public TextDialogInput.Builder width(int v) { width = range("width", v, 1, 1024); return this; }
        @Override public TextDialogInput.Builder labelVisible(boolean v) { visible = v; return this; }
        @Override public TextDialogInput.Builder initial(String v) { initial = v; return this; }
        @Override public TextDialogInput.Builder maxLength(int v) { maxLength = range("maxLength", v, 1, Integer.MAX_VALUE); return this; }
        @Override public TextDialogInput.Builder multiline(TextDialogInput.MultilineOptions v) { multiline = v; return this; }

        @Override
        public TextDialogInput build() {
            if (initial.length() > maxLength) throw new IllegalArgumentException("Default text length exceeds allowed size");
            return new Text(key, width, label, visible, initial, maxLength, multiline);
        }
    }

    // ------------------------------------------------------------------ 갈래

    record Notice(ActionButton action) implements NoticeType {}

    record Confirmation(ActionButton yesButton, ActionButton noButton) implements ConfirmationType {}

    record Multi(List<ActionButton> actions, ActionButton exitAction, int columns) implements MultiActionType {}

    record Links(ActionButton exitAction, int columns, int buttonWidth) implements ServerLinksType {}

    record Listing(RegistrySet<Dialog> dialogs, ActionButton exitAction, int columns, int buttonWidth) implements DialogListType {}

    /** 갈래와 그 칸을 적는다. */
    static void write(DialogType type, NbtCompound out) {
        switch (type) {
            case NoticeType n -> out.putString("type", "minecraft:notice").put("action", button(n.action()));
            case ConfirmationType c -> out.putString("type", "minecraft:confirmation").put("yes", button(c.yesButton())).put("no", button(c.noButton()));
            case Multi m -> {
                out.putString("type", "minecraft:multi_action").put("actions", DialogNbt.list(m.actions().stream().map(DialogProvider::button).toList()));
                exit(m.exitAction(), m.columns(), out);
            }
            case Links l -> {
                out.putString("type", "minecraft:server_links").putInt("button_width", l.buttonWidth());
                exit(l.exitAction(), l.columns(), out);
            }
            case Listing l -> {
                out.putString("type", "minecraft:dialog_list").putInt("button_width", l.buttonWidth());
                out.put("dialogs", DialogNbt.list(((io.papermc.paper.registry.set.RegistryKeySet<Dialog>) l.dialogs()).values().stream()
                        .map(k -> ((io.papermc.paper.registry.TypedKey<Dialog>) k).key().asString()).toList()));
                exit(l.exitAction(), l.columns(), out);
            }
            default -> throw new IllegalArgumentException("Unknown dialog type: " + type);
        }
    }

    private static void exit(ActionButton exit, int columns, NbtCompound out) {
        if (exit != null) out.put("exit_action", button(exit));
        out.putInt("columns", columns);
    }

    private static NbtCompound button(ActionButton b) { return ((Button) b).nbt(); }

    private static final class MultiBuilder implements MultiActionType.Builder {
        private final List<ActionButton> actions;
        private ActionButton exit;
        private int columns = 2;

        MultiBuilder(List<ActionButton> actions) {
            if (actions.isEmpty()) throw new IllegalArgumentException("actions must not be empty");
            this.actions = List.copyOf(actions);
        }

        @Override public MultiActionType.Builder exitAction(ActionButton v) { exit = v; return this; }
        @Override public MultiActionType.Builder columns(int v) { columns = range("columns", v, 1, Integer.MAX_VALUE); return this; }
        @Override public MultiActionType build() { return new Multi(actions, exit, columns); }
    }

    private static final class ListBuilder implements DialogListType.Builder {
        private final RegistrySet<Dialog> dialogs;
        private ActionButton exit;
        private int columns = 2, width = 150;

        ListBuilder(RegistrySet<Dialog> dialogs) { this.dialogs = dialogs; }

        @Override public DialogListType.Builder exitAction(ActionButton v) { exit = v; return this; }
        @Override public DialogListType.Builder columns(int v) { columns = range("columns", v, 1, Integer.MAX_VALUE); return this; }
        @Override public DialogListType.Builder buttonWidth(int v) { width = range("buttonWidth", v, 1, 1024); return this; }

        @Override
        public DialogListType build() {
            if (!(dialogs instanceof io.papermc.paper.registry.set.RegistryKeySet<?>)) {
                throw new UnsupportedOperationException("Inlined dialogs in a dialog list are not supported yet");
            }
            return new Listing(dialogs, exit, columns, width);
        }
    }

    // ------------------------------------------------------------------ 공급자

    @Override public DialogBase.Builder dialogBaseBuilder(Component title) { return new BaseBuilder(title); }
    @Override public ActionButton.Builder actionButtonBuilder(Component label) { return new ButtonBuilder(label); }
    @Override public DialogAction.CustomClickAction register(DialogActionCallback callback, ClickCallback.Options options) {
        return new Custom(DialogCallbacks.ID, DialogCallbacks.register(callback, options));
    }
    @Override public DialogAction.StaticAction staticAction(ClickEvent value) { return new Static(value); }
    @Override public DialogAction.CommandTemplateAction commandTemplate(String template) { return new Template(template); }
    @Override public DialogAction.CustomClickAction customClick(Key id, BinaryTagHolder additions) { return new Custom(id, additions); }
    @Override public ItemDialogBody.Builder itemDialogBodyBuilder(ItemStack itemStack) { return new ItemBuilder(itemStack); }
    @Override public PlainMessageDialogBody plainMessageDialogBody(Component component) { return new Plain(component, 200); }
    @Override public PlainMessageDialogBody plainMessageDialogBody(Component component, int width) { return new Plain(component, range("width", width, 1, 1024)); }
    @Override public BooleanDialogInput.Builder booleanBuilder(String key, Component label) { return new BoolBuilder(key, label); }
    @Override public NumberRangeDialogInput.Builder numberRangeBuilder(String key, Component label, float start, float end) {
        return new RangeBuilder(key, label, start, end);
    }
    @Override public SingleOptionDialogInput.Builder singleOptionBuilder(String key, Component label, List<SingleOptionDialogInput.OptionEntry> entries) {
        return new OptionBuilder(key, label, entries);
    }
    @Override public SingleOptionDialogInput.OptionEntry singleOptionEntry(String id, Component display, boolean initial) { return new Entry(id, display, initial); }
    @Override public TextDialogInput.Builder textBuilder(String key, Component label) { return new TextBuilder(key, label); }
    @Override public TextDialogInput.MultilineOptions multilineOptions(Integer maxLines, Integer height) {
        if (maxLines != null) range("maxLines", maxLines, 1, Integer.MAX_VALUE);
        if (height != null) range("height", height, 1, 512);
        return new Multiline(maxLines, height);
    }
    @Override public ConfirmationType confirmation(ActionButton yesButton, ActionButton noButton) { return new Confirmation(yesButton, noButton); }
    @Override public DialogListType.Builder dialogList(RegistrySet<Dialog> dialogs) { return new ListBuilder(dialogs); }
    @Override public MultiActionType.Builder multiAction(List<ActionButton> actions) { return new MultiBuilder(actions); }
    @Override public NoticeType notice() { return new Notice(new Button(Component.translatable("gui.ok"), null, 150, null)); }
    @Override public NoticeType notice(ActionButton action) { return new Notice(action); }
    @Override public ServerLinksType serverLinks(ActionButton exitAction, int columns, int buttonWidth) {
        return new Links(exitAction, range("columns", columns, 1, Integer.MAX_VALUE), range("buttonWidth", buttonWidth, 1, 1024));
    }

    private static int range(String what, int v, int min, int max) {
        if (v < min || v > max) throw new IllegalArgumentException(what + " must be between " + min + " and " + max + ": " + v);
        return v;
    }

    private static String name(String key) {
        if (!key.chars().allMatch(c -> Character.isLetterOrDigit(c) || c == '_')) throw new IllegalArgumentException(key + " is not a valid input name");
        return key;
    }
}
