package net.minecraft.world;

/** 상호작용 결과(Mojang 이름 shim, T-212). 상수·판정은 바닐라 1.20.1 바이트코드와 같다. */
public enum InteractionResult {
    SUCCESS,
    CONSUME,
    CONSUME_PARTIAL,
    PASS,
    FAIL;

    public boolean consumesAction() { return this == SUCCESS || this == CONSUME || this == CONSUME_PARTIAL; }

    public boolean shouldSwing() { return this == SUCCESS; }

    public boolean shouldAwardStats() { return this == SUCCESS || this == CONSUME; }

    /** 서버(clientSide 거짓)에서는 CONSUME. */
    public static InteractionResult sidedSuccess(boolean clientSide) { return clientSide ? SUCCESS : CONSUME; }
}
