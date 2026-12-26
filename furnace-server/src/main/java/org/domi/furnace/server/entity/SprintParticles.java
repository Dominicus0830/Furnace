// 바닐라 Entity.spawnSprintParticle 이 보는 것: 발밑 블록이 그려지는 블록인가(RenderShape 가 INVISIBLE 이 아닌가). 서버에서는 입자를 보내지 않고 난수만 쓴다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Blocks;

final class SprintParticles {
    private SprintParticles() {}

    /** RenderShape.INVISIBLE 인 블록들: 액체·빈칸 종류와, 그리는 방법을 따로 정하지 않은 블록 엔티티 블록(표지판·현수막·머리·포털 등). */
    private static final java.util.Set<String> INVISIBLE = java.util.Set.of("barrier", "light", "structure_void", "water", "lava", "bubble_column",
            "end_portal", "end_gateway", "moving_piston", "decorated_pot");

    static boolean visible(int state) {
        if (B.isAir(state)) return false;
        String n = Blocks.get().nameOfState(state);
        n = n.substring(n.indexOf(':') + 1);
        return !(INVISIBLE.contains(n) || n.endsWith("_sign") || n.endsWith("_banner") || n.endsWith("_skull") || n.endsWith("_head") && !n.equals("piston_head"));
    }
}
