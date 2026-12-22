// Paper ServerExceptionEvent 를 부르는 자리 모음: 이벤트 처리기·명령·자동완성·스케줄러 작업이 던진 오류. 서버 안쪽 오류는 ServerInternalErrorEvent 다리가 부른다.
package org.domi.furnace.compat.paper;

import com.destroystokyo.paper.event.server.ServerExceptionEvent;
import com.destroystokyo.paper.exception.ServerCommandException;
import com.destroystokyo.paper.exception.ServerEventException;
import com.destroystokyo.paper.exception.ServerException;
import com.destroystokyo.paper.exception.ServerSchedulerException;
import com.destroystokyo.paper.exception.ServerTabCompleteException;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.Event;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.scheduler.BukkitTask;

public final class ServerExceptions {

    private ServerExceptions() {}

    /** 이벤트 처리기가 던졌다. 오류 이벤트의 처리기가 던진 것은 다시 부르지 않는다(Paper 와 같다). */
    public static void event(RegisteredListener listener, Event event, String message, Throwable error) {
        if (event instanceof ServerExceptionEvent || !heard()) return;
        fire(new ServerEventException(message, error, listener.getPlugin(), listener.getListener(), event));
    }

    /** args 는 이름까지 든 낱말 전부(Paper 와 같다). */
    public static void command(Command command, CommandSender sender, String[] args, Throwable error) {
        if (heard()) fire(new ServerCommandException(error, command, sender, args));
    }

    public static void tabComplete(Command command, CommandSender sender, String[] args, String message, Throwable error) {
        if (heard()) fire(new ServerTabCompleteException(message, error, command, sender, args));
    }

    /** message 는 주 스레드 작업만(Paper 의 비동기 쪽은 오류만 싣는다). Bukkit 플러그인의 작업이 아니면 부르지 않는다. */
    public static void task(BukkitTask task, String message, Throwable error) {
        if (!heard() || task.getOwner() == null) return;
        fire(message == null ? new ServerSchedulerException(error, task) : new ServerSchedulerException(message, error, task));
    }

    private static boolean heard() { return ServerExceptionEvent.getHandlerList().getRegisteredListeners().length > 0; }

    private static void fire(ServerException exception) { Bukkit.getPluginManager().callEvent(new ServerExceptionEvent(exception)); }
}
