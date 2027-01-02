package org.domi.furnace.server.gametest;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;

/** 마지막 실행에서 실패한 시험(/test runfailed). */
@VanillaPort("net.minecraft.gametest.framework.FailedTestTracker")
public final class FailedTests {

    private static final Set<String> IDS = new LinkedHashSet<>();

    private FailedTests() {}

    public static synchronized void remember(String id) { IDS.add(id); }

    public static synchronized void forget() { IDS.clear(); }

    public static synchronized List<String> last() { return List.copyOf(IDS); }
}
