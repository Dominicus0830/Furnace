package org.domi.furnace.compat.paper.fixtures;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** WorldBorder 이벤트 시험 플러그인이 남기는 기록과 동작 방식(""·"cancel"·"change"). */
public final class BorderProbe {

    public static final List<String> LOG = new CopyOnWriteArrayList<>();
    public static volatile String mode = "";
    public static volatile Throwable failure;

    private BorderProbe() {}

    public static void reset() {
        LOG.clear();
        mode = "";
        failure = null;
    }
}
