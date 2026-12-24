// SPDX-License-Identifier: GPL-3.0-only
// net.minecraft.nbt.TagParser 자리: 서버의 SNBT 해석기를 쓴다.
package org.domi.furnace.datafix.shim;

import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

public final class TagParser {
    private TagParser() {}

    public static NbtCompound parseTag(String snbt) throws CommandSyntaxException {
        return org.domi.furnace.server.command.arguments.TagParser.parseTag(snbt);
    }
}
