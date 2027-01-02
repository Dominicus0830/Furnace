// SPDX-License-Identifier: GPL-3.0-only
// net.minecraft.SharedConstants.getCurrentVersion().dataVersion() 자리.
package org.domi.furnace.datafix.shim;

import org.domi.furnace.api.GameVersion;

public final class SharedVersion {
    private SharedVersion() {}

    public static int dataVersion() {
        return GameVersion.DATA_VERSION;
    }
}
