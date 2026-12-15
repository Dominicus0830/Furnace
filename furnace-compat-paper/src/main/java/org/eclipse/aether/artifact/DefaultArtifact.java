package org.eclipse.aether.artifact;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Maven Resolver 의 DefaultArtifact: {@code <groupId>:<artifactId>[:<extension>[:<classifier>]]:<version>} 좌표를 읽는다. */
public class DefaultArtifact implements Artifact {

    private static final Pattern COORDINATE = Pattern.compile("([^: ]+):([^: ]+)(:([^: ]*)(:([^: ]+))?)?:([^: ]+)");

    private final String groupId, artifactId, version, extension, classifier;

    public DefaultArtifact(String coords) {
        Matcher m = COORDINATE.matcher(coords);
        if (!m.matches()) throw new IllegalArgumentException("Bad artifact coordinates " + coords + ", expected format is <groupId>:<artifactId>[:<extension>[:<classifier>]]:<version>");
        this.groupId = m.group(1);
        this.artifactId = m.group(2);
        this.extension = m.group(4) == null || m.group(4).isEmpty() ? "jar" : m.group(4);
        this.classifier = m.group(6) == null ? "" : m.group(6);
        this.version = m.group(7);
    }

    public DefaultArtifact(String groupId, String artifactId, String extension, String version) {
        this(groupId, artifactId, "", extension, version);
    }

    public DefaultArtifact(String groupId, String artifactId, String classifier, String extension, String version) {
        this.groupId = Objects.requireNonNull(groupId);
        this.artifactId = Objects.requireNonNull(artifactId);
        this.classifier = classifier == null ? "" : classifier;
        this.extension = extension == null || extension.isEmpty() ? "jar" : extension;
        this.version = Objects.requireNonNull(version);
    }

    @Override public String getGroupId() { return groupId; }
    @Override public String getArtifactId() { return artifactId; }
    @Override public String getVersion() { return version; }
    @Override public String getExtension() { return extension; }
    @Override public String getClassifier() { return classifier; }

    @Override
    public String toString() {
        return groupId + ':' + artifactId + ':' + extension + (classifier.isEmpty() ? "" : ':' + classifier) + ':' + version;
    }
}
