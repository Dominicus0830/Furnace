// 바닐라 InteractionResult.
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.InteractionResult")
public enum InteractionResult {
    SUCCESS, CONSUME, CONSUME_PARTIAL, PASS, FAIL;

    public boolean consumesAction() { return this == SUCCESS || this == CONSUME || this == CONSUME_PARTIAL; }

    public boolean shouldSwing() { return this == SUCCESS; }

    public boolean shouldAwardStats() { return this == SUCCESS || this == CONSUME; }

    /** 서버에서는 CONSUME. */
    public static InteractionResult sidedSuccess(boolean clientSide) { return clientSide ? SUCCESS : CONSUME; }
}
