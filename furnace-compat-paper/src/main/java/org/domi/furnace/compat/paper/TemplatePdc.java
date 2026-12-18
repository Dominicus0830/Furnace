// 구조물 템플릿(Bukkit Structure)의 영속 데이터 — 템플릿 객체에 든 BukkitValues 를 잠근 채 곧바로 읽고 쓴다(어느 스레드에서나, Paper 와 같다).
package org.domi.furnace.compat.paper;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import org.domi.furnace.api.structure.Template;

public final class TemplatePdc extends LivePdc {

    private final Template template;

    public TemplatePdc(Template template) { this.template = template; }

    @Override
    protected boolean editNow(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        template.persistentData(c -> {
            edit.accept(c);
            return null;
        });
        return true;
    }

    @Override
    protected CompletableFuture<Boolean> editLater(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        return CompletableFuture.completedFuture(editNow(edit));
    }

    @Override
    protected <T> T whenGone(Function<ItemPdc, T> op, boolean write) { throw new IllegalStateException("a structure template is never gone"); }
}
