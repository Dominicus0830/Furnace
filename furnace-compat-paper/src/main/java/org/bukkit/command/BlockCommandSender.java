package org.bukkit.command;

import org.bukkit.block.Block;

/**
 * 명령 블록이 보낸 명령의 발신자. 서버가 명령 블록 명령을 플러그인 명령으로 건네는 길은 아직 일반 발신자를 쓴다 —
 * 이 형은 NMS {@code getCommandBlock().getBukkitSender(wrapper)}({@code CraftBlockCommandSender}) 로만 얻는다.
 */
public interface BlockCommandSender extends CommandSender {

    Block getBlock();
}
