// 명령 줄의 수정자 상태: as @e 같은 포크 수정자를 지났는가(brigadier 의 forked — 포크면 오류를 삼킨다).
package org.domi.furnace.server.command.exec;

public record ChainModifiers(boolean isForked) {

    public static final ChainModifiers DEFAULT = new ChainModifiers(false);

    public ChainModifiers setForked() { return isForked ? this : new ChainModifiers(true); }
}
