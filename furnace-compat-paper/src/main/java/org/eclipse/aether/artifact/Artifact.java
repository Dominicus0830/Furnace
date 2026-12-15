package org.eclipse.aether.artifact;

/** Maven Resolver 의 Artifact 중 Paper 로더 플러그인이 쓰는 부분(좌표 읽기). */
public interface Artifact {

    String getGroupId();

    String getArtifactId();

    String getVersion();

    String getExtension();

    String getClassifier();
}
