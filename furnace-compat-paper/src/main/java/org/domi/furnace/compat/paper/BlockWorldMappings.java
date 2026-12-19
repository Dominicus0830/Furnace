// 블록·월드 쪽 Paper/Bukkit 이벤트 다리(수요순 발사 갈래). 서버가 새로 내는 Furnace 이벤트를 Bukkit 이벤트로 잇는다.
package org.domi.furnace.compat.paper;

import java.util.Objects;
import org.bukkit.block.sign.Side;

final class BlockWorldMappings {

    private BlockWorldMappings() {}

    static void register() {
        // SignChangeEvent: Paper SignBlockEntity.setMessages 뒤 적용 전에 불린다. 취소하면 글 그대로, 바뀐 줄만 반영(Objects.equals 비교).
        EventBridge.reg(org.domi.furnace.api.event.block.SignChangeEvent.class, org.bukkit.event.block.SignChangeEvent.class,
                f -> {
                    var lines = new String[f.lines().size()];
                    for (int i = 0; i < lines.length; i++) lines[i] = Compat.legacy(f.line(i));
                    return new org.bukkit.event.block.SignChangeEvent(Compat.block(f.world(), f.pos()), Compat.player(f.player()), lines,
                            f.front() ? Side.FRONT : Side.BACK);
                },
                (f, b) -> {
                    for (int i = 0; i < b.getLines().length; i++) {
                        if (!Objects.equals(Compat.legacy(f.line(i)), b.getLine(i))) f.line(i, Compat.text(b.getLine(i)));
                    }
                });
    }
}
