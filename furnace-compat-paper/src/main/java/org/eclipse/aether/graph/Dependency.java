package org.eclipse.aether.graph;

import java.util.Objects;
import org.eclipse.aether.artifact.Artifact;

/** Maven Resolver 의 Dependency 중 Paper 로더 플러그인이 쓰는 부분(좌표 + 범위). */
public final class Dependency {

    private final Artifact artifact;
    private final String scope;
    private final Boolean optional;

    public Dependency(Artifact artifact, String scope) {
        this(artifact, scope, null);
    }

    public Dependency(Artifact artifact, String scope, Boolean optional) {
        this.artifact = Objects.requireNonNull(artifact, "artifact cannot be null");
        this.scope = scope == null ? "" : scope;
        this.optional = optional;
    }

    public Artifact getArtifact() { return artifact; }

    public String getScope() { return scope; }

    public boolean isOptional() { return Boolean.TRUE.equals(optional); }

    @Override
    public String toString() { return artifact + " (" + scope + (isOptional() ? "?" : "") + ")"; }
}
