package org.domi.furnace.api.net;

import java.net.URI;
import java.util.List;
import org.domi.furnace.api.text.Text;

/**
 * 서버 링크 목록(바닐라 {@code ServerLinks}) — 클라이언트 일시정지 메뉴의 "서버 링크". 1.21 부터 있다.
 * 1.20.1 클라이언트에는 없으므로 목록은 늘 비어 있고 바꾸면 UnsupportedOperationException 이다.
 */
public interface ServerLinks {

    /** 바닐라 {@code ServerLinks.KnownLinkType} — 선언 순서가 와이어 번호다. */
    enum KnownType {
        REPORT_BUG, COMMUNITY_GUIDELINES, SUPPORT, STATUS, FEEDBACK, COMMUNITY, WEBSITE, FORUMS, NEWS, ANNOUNCEMENTS;

        /** 번역 키(known_server_link.&lt;소문자 이름&gt;). */
        public String translationKey() { return "known_server_link." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** 링크 한 줄. {@code type} 이 있으면 알려진 종류(이름은 번역 키), 없으면 {@code label} 이 이름. */
    record Link(KnownType type, Text label, URI url) {
        public Link {
            if (url == null) throw new IllegalArgumentException("url");
            if (type == null && label == null) throw new IllegalArgumentException("type or label");
        }

        public static Link known(KnownType type, URI url) { return new Link(type, null, url); }

        public static Link custom(Text label, URI url) { return new Link(null, label, url); }

        /** 보이는 이름(알려진 종류면 번역 글). */
        public Text displayName() { return type != null ? Text.translatable(type.translationKey()) : label; }
    }

    /** 지금 목록(고칠 수 없는 사본). */
    List<Link> links();

    /** 목록을 통째로 바꾼다. 그 뒤 접속하는 사람부터 보인다. */
    void set(List<Link> links);
}
