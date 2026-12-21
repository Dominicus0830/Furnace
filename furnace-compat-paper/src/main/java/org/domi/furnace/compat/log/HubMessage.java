package org.domi.furnace.compat.log;

import org.apache.logging.log4j.message.Message;

/** 서버 로그(logback) 한 줄을 log4j 메시지로 — 필터·어펜더는 글자를, 서버 출력 어펜더는 원래 이벤트를 본다. */
final class HubMessage implements Message {
    private static final long serialVersionUID = 1L;

    private final String text;
    final transient Object event;

    HubMessage(String text, Object event) {
        this.text = text == null ? "" : text;
        this.event = event;
    }

    @Override
    public String getFormattedMessage() { return text; }

    @Override
    @SuppressWarnings("deprecation")
    public String getFormat() { return text; }

    @Override
    public Object[] getParameters() { return null; }

    @Override
    public Throwable getThrowable() { return null; }

    @Override
    public String toString() { return text; }
}
