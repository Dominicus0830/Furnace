// 서버 콘솔·RCON 에서 친 명령이 이 표지를 단 예외를 던지면 경고 로그만 남기고 보낸 쪽에 아무것도 보내지 않는다(Paper 의 Bukkit 명령 동작).
// 서버가 호환 계층의 클래스를 이름으로 부르지 않고 알아보려는 내부 다리다.
package org.domi.furnace.api.internal;

public interface ConsoleQuietCommandError {
}
