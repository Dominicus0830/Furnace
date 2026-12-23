package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;

/** 손잡이의 주인(접속·월드)이 끝날 때 한 번 할 일들. 이미 끝났으면 맡기는 자리에서 바로 한다. 아무 스레드. */
final class GoneTasks {

    private List<Runnable> tasks = new ArrayList<>(1);   // 끝난 뒤에는 null

    void add(Runnable task) {
        synchronized (this) {
            if (tasks != null) {
                tasks.add(task);
                return;
            }
        }
        task.run();
    }

    void run() {
        List<Runnable> all;
        synchronized (this) {
            all = tasks;
            tasks = null;
        }
        if (all == null) return;
        for (Runnable r : all) {
            try {
                r.run();
            } catch (RuntimeException e) {   // 하나가 실패해도 퇴장·내리기는 끝까지 간다
                org.slf4j.LoggerFactory.getLogger("Furnace").error(org.domi.furnace.server.i18n.Lang.t("plugins.gone-task-failed"), e);
            }
        }
    }
}
