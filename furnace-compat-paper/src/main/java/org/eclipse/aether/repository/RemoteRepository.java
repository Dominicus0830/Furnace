package org.eclipse.aether.repository;

import java.util.Objects;

/** Maven Resolver 의 RemoteRepository 중 Paper 로더 플러그인이 쓰는 부분(아이디·종류·주소). */
public final class RemoteRepository {

    private final String id, contentType, url;

    private RemoteRepository(Builder b) {
        this.id = b.id;
        this.contentType = b.type;
        this.url = b.url;
    }

    public String getId() { return id; }

    public String getContentType() { return contentType; }

    public String getUrl() { return url; }

    @Override
    public String toString() { return id + " (" + url + ", " + contentType + ")"; }

    public static final class Builder {
        private final String id, type, url;

        public Builder(String id, String type, String url) {
            this.id = Objects.requireNonNull(id, "id cannot be null");
            this.type = Objects.requireNonNull(type, "type cannot be null");
            this.url = Objects.requireNonNull(url, "url cannot be null");
        }

        public RemoteRepository build() { return new RemoteRepository(this); }
    }
}
