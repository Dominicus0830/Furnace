// 실행 큐 항목: (프레임, 할 일).
package org.domi.furnace.server.command.exec;


public record CommandQueueEntry(Frame frame, EntryAction action) {
    public void execute(ExecutionContext context) { action.execute(context, frame); }
}
