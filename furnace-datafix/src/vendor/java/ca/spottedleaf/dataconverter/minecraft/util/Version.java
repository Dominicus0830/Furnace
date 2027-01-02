package ca.spottedleaf.dataconverter.minecraft.util;

import org.domi.furnace.datafix.shim.SharedVersion;

public final class Version {

    public static int getCurrentVersion() {
        return SharedVersion.dataVersion();
    }

    private Version() {}
}
