package org.bukkit.block;

/** Paper 1.21.1 CommandBlock: 명령 블록의 사본 상태. */
public interface CommandBlock extends TileState, io.papermc.paper.command.CommandBlockHolder {

    /** 켜질 때 실행할 명령. 없으면 빈 문자열. */
    @Override
    String getCommand();

    /** 실행할 명령을 바꾼다. null 은 빈 문자열과 같다. */
    @Override
    void setCommand(String command);

    /** 명령을 실행할 때 쓰는 이름(기본 "@"). */
    @Deprecated
    String getName();

    /** 이름을 바꾼다. null 은 "@" 와 같다. */
    @Deprecated
    void setName(String name);

    net.kyori.adventure.text.Component name();

    void name(net.kyori.adventure.text.Component name);
}
