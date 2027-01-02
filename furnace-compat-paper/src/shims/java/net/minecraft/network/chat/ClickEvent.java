package net.minecraft.network.chat;

import java.net.URI;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;

/**
 * 글을 눌렀을 때 하는 일(Mojang 이름 shim, 불변). 1.21.5 부터 동작마다 제 값을 가진 레코드다. 값은 Furnace 클릭 이벤트({@link org.domi.furnace.api.text.ClickEvent})로
 * 옮겨 가며, {@link Style#withClickEvent} 가 그 길이다. CODEC 상수는 여기 없다(Paper 몸통 몫).
 */
interface ClickEvent {

    Action action();

    /** 바닐라 순서·이름·"서버가 보내도 되는가". */
    public enum Action implements net.minecraft.util.StringRepresentable {
        OPEN_URL("open_url", true),
        OPEN_FILE("open_file", false),
        RUN_COMMAND("run_command", true),
        SUGGEST_COMMAND("suggest_command", true),
        SHOW_DIALOG("show_dialog", true),
        CHANGE_PAGE("change_page", true),
        COPY_TO_CLIPBOARD("copy_to_clipboard", true),
        CUSTOM("custom", true);

        private final boolean allowFromServer;
        private final String name;

        Action(String name, boolean allowFromServer) {
            this.name = name;
            this.allowFromServer = allowFromServer;
        }

        public boolean isAllowedFromServer() { return allowFromServer; }

        public String getSerializedName() { return name; }
    }

    public record OpenUrl(URI uri) implements ClickEvent {
        public Action action() { return Action.OPEN_URL; }
    }

    public record OpenFile(String path) implements ClickEvent {
        public OpenFile(java.io.File file) { this(file.toString()); }

        public OpenFile(java.nio.file.Path path) { this(path.toFile()); }

        public java.io.File file() { return new java.io.File(path); }

        public Action action() { return Action.OPEN_FILE; }
    }

    public record RunCommand(String command) implements ClickEvent {
        public Action action() { return Action.RUN_COMMAND; }
    }

    public record SuggestCommand(String command) implements ClickEvent {
        public Action action() { return Action.SUGGEST_COMMAND; }
    }

    public record ShowDialog(Holder<net.minecraft.server.dialog.Dialog> dialog) implements ClickEvent {
        public Action action() { return Action.SHOW_DIALOG; }
    }

    public record ChangePage(int page) implements ClickEvent {
        public Action action() { return Action.CHANGE_PAGE; }
    }

    public record CopyToClipboard(String value) implements ClickEvent {
        public Action action() { return Action.COPY_TO_CLIPBOARD; }
    }

    public record Custom(ResourceLocation id, java.util.Optional<net.minecraft.nbt.Tag> payload) implements ClickEvent {
        public Action action() { return Action.CUSTOM; }
    }
}
