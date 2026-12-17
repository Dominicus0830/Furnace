package org.bukkit.entity.minecart;

/** Paper 1.21.1 CommandMinecart: 명령 블록 수레. */
public interface CommandMinecart extends org.bukkit.entity.Minecart, io.papermc.paper.command.CommandBlockHolder {

    /** 활성화 레일에서 실행할 명령. 없으면 빈 문자열. */
    @Override
    String getCommand();

    /** 실행할 명령을 바꾼다. null 은 빈 문자열과 같다. */
    @Override
    void setCommand(String command);

    /** 명령을 실행할 때 보낸 이로 쓰는 이름을 바꾼다. null 이면 "@". */
    void setName(String name);
}
