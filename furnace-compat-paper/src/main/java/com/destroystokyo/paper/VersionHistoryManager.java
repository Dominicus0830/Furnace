package com.destroystokyo.paper;

import com.google.common.base.MoreObjects;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;

/**
 * 서버를 마지막으로 켠 판과 그 앞의 판을 서버 폴더의 {@code version_history.json} 에 적어 두는 Paper 서버 클래스.
 *
 * <p>플러그인은 주로 {@link VersionData} 의 유무로 Paper 서버인지 판별한다(ItemEdit 4 등). 판별만 하는 플러그인 때문에 파일을
 * 만들지 않도록, 기록은 {@link #INSTANCE} 를 처음 쓸 때 한다(Paper 는 켤 때마다 한다). 적는 꼴과 오류 문구는 Paper 와 같다.
 */
public enum VersionHistoryManager {
    INSTANCE;

    private final Gson gson = new Gson();
    private final Logger logger = Bukkit.getLogger();
    private VersionData currentData;

    VersionHistoryManager() {
        Path path = Path.of("version_history.json");
        if (Files.exists(path)) {
            if (!Files.isRegularFile(path)) {
                logger.severe(path + (Files.isDirectory(path) ? " is a directory, cannot be used for version history"
                        : " is not a regular file, cannot be used for version history"));
                return;
            }
            try (var reader = Files.newBufferedReader(path)) {
                currentData = gson.fromJson(reader, VersionData.class);
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Failed to read version history file '" + path + "'", e);
                return;
            } catch (JsonSyntaxException e) {
                logger.log(Level.SEVERE, "Invalid json syntax for file '" + path + "'", e);
                return;
            }
        }
        String version = Bukkit.getVersion();
        if (version == null) {
            logger.severe("Failed to retrieve current version");
            return;
        }
        if (currentData == null) currentData = new VersionData();
        else if (version.equals(currentData.getCurrentVersion())) return;
        else currentData.setOldVersion(currentData.getCurrentVersion());
        currentData.setCurrentVersion(version);
        write(path);
    }

    private void write(Path path) {
        try (var writer = Files.newBufferedWriter(path)) {
            gson.toJson(currentData, writer);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Failed to write to version history file", e);
        }
    }

    /** 기록. 파일을 읽지 못했으면 {@code null}. */
    public VersionData getVersionData() {
        return currentData;
    }

    /** 앞의 판(처음 켠 서버면 {@code null})과 지금 판. */
    public static class VersionData {

        private String oldVersion;
        private String currentVersion;

        public String getOldVersion() {
            return oldVersion;
        }

        public void setOldVersion(String oldVersion) {
            this.oldVersion = oldVersion;
        }

        public String getCurrentVersion() {
            return currentVersion;
        }

        public void setCurrentVersion(String currentVersion) {
            this.currentVersion = currentVersion;
        }

        @Override
        public String toString() {
            return MoreObjects.toStringHelper(this).add("oldVersion", oldVersion).add("currentVersion", currentVersion).toString();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            return other != null && getClass() == other.getClass() && other instanceof VersionData that
                    && Objects.equals(oldVersion, that.oldVersion) && Objects.equals(currentVersion, that.currentVersion);
        }

        @Override
        public int hashCode() {
            return Objects.hash(oldVersion, currentVersion);
        }
    }
}
