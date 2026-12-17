package io.papermc.paper.commands;

import io.papermc.paper.command.CommandBlockHolder;

/**
 * Paper 서버 쪽 PaperCommandBlockHolder 의 이름(CraftCommandBlock·CraftMinecartCommand 가 단다).
 * Paper 는 NMS BaseCommandBlock 을 돌려주는 getCommandBlockHandle 과 그것을 쓰는 default 몸통을 두지만, Furnace 엔 그 NMS 형이 없어
 * 몸통은 두 Craft 클래스가 Furnace 상태로 직접 채운다.
 */
public interface PaperCommandBlockHolder extends CommandBlockHolder {
}
