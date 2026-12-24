// SPDX-License-Identifier: GPL-3.0-only
// Mojang com.mojang.logging.LogUtils 자리(vendor.sh 가 이름을 바꾼다).
package org.domi.furnace.datafix.shim;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LogUtils {
    private LogUtils() {}

    public static Logger getLogger() {
        return LoggerFactory.getLogger(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass());
    }
}
