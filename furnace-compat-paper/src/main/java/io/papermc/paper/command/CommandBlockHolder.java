package io.papermc.paper.command;

import net.kyori.adventure.text.Component;

/** Paper 1.21.1 CommandBlockHolder(More-CommandBlock-API): 명령 블록·명령 블록 수레가 같이 갖는 멤버. */
public interface CommandBlockHolder {

    /** 실행할 명령. 없으면 빈 문자열(null 이 아니다). */
    String getCommand();

    /** 실행할 명령을 바꾼다. null 은 빈 문자열과 같다. */
    void setCommand(String command);

    /** 마지막 출력. */
    Component lastOutput();

    /** 마지막 출력을 바꾼다. */
    void lastOutput(Component lastOutput);

    /** 성공 횟수(비교기 출력). */
    int getSuccessCount();

    void setSuccessCount(int successCount);
}
