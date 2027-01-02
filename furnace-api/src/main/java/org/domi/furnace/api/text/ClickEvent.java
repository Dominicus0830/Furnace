// 클릭 이벤트(바닐라 ClickEvent). 값은 동작마다 이름이 다르지만(url·path·command·page·value·id·dialog) 여기서는 문자열 하나로 들고, 쓸 때 나눈다.
// show_dialog 의 값은 등록된 대화창 이름이거나 대화창 정의(SNBT 묶음)이고, custom 만 payload(SNBT, 없으면 null)를 더 갖는다.
package org.domi.furnace.api.text;

import java.util.Objects;

public record ClickEvent(Action action, String value, String payload) {

    public enum Action {
        OPEN_URL("open_url", "url"), OPEN_FILE("open_file", "path"), RUN_COMMAND("run_command", "command"),
        SUGGEST_COMMAND("suggest_command", "command"), SHOW_DIALOG("show_dialog", "dialog"), CHANGE_PAGE("change_page", "page"),
        COPY_TO_CLIPBOARD("copy_to_clipboard", "value"), CUSTOM("custom", "id");

        private final String key, field;

        Action(String key, String field) {
            this.key = key;
            this.field = field;
        }

        public String key() { return key; }

        /** JSON/NBT 에서 값이 들어가는 칸 이름. */
        public String field() { return field; }

        public static Action byKey(String key) {
            for (Action a : values()) if (a.key.equals(key)) return a;
            return null;
        }
    }

    public ClickEvent {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(value, "value");
    }

    public ClickEvent(Action action, String value) { this(action, value, null); }

    public static ClickEvent openUrl(String url) { return new ClickEvent(Action.OPEN_URL, url); }

    public static ClickEvent openFile(String path) { return new ClickEvent(Action.OPEN_FILE, path); }

    public static ClickEvent runCommand(String command) { return new ClickEvent(Action.RUN_COMMAND, command); }

    public static ClickEvent suggestCommand(String command) { return new ClickEvent(Action.SUGGEST_COMMAND, command); }

    public static ClickEvent changePage(int page) { return new ClickEvent(Action.CHANGE_PAGE, Integer.toString(page)); }

    /** @param dialog 등록된 대화창 이름 또는 대화창 정의(SNBT 묶음) */
    public static ClickEvent showDialog(String dialog) { return new ClickEvent(Action.SHOW_DIALOG, dialog); }

    /** @param payload 서버로 돌아올 값(SNBT, 없으면 null) */
    public static ClickEvent custom(String id, String payload) { return new ClickEvent(Action.CUSTOM, id, payload); }

    public static ClickEvent copyToClipboard(String text) { return new ClickEvent(Action.COPY_TO_CLIPBOARD, text); }
}
