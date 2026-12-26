// 실행 큐 항목의 함수 호출 깊이(바닐라 1.20.1 QueuedCommand.depth).
package org.domi.furnace.server.command.exec;

public record Frame(int depth) {}
