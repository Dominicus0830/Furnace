package org.bukkit.configuration.file;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.MemoryConfiguration;

/** 파일로 읽고 쓰는 설정. */
public abstract class FileConfiguration extends MemoryConfiguration {

    public FileConfiguration() {}

    public FileConfiguration(Configuration defaults) { super(defaults); }

    public void save(File file) throws IOException {
        if (file == null) throw new IllegalArgumentException("File is null");
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null) Files.createDirectories(parent.toPath());
        Files.writeString(file.toPath(), saveToString(), StandardCharsets.UTF_8);
    }

    public void save(String file) throws IOException { save(new File(file)); }

    public abstract String saveToString();

    public void load(File file) throws FileNotFoundException, IOException, InvalidConfigurationException {
        if (file == null) throw new IllegalArgumentException("File is null");
        if (!file.exists()) throw new FileNotFoundException(file.getPath());
        load(new InputStreamReader(Files.newInputStream(file.toPath()), StandardCharsets.UTF_8));
    }

    public void load(String file) throws FileNotFoundException, IOException, InvalidConfigurationException { load(new File(file)); }

    public void load(Reader reader) throws IOException, InvalidConfigurationException {
        // Paper 처럼 줄 단위로 읽어 \n 으로 잇는다(CRLF 파일의 \r 은 버려진다)
        StringBuilder sb = new StringBuilder();
        try (BufferedReader in = reader instanceof BufferedReader b ? b : new BufferedReader(reader)) {
            String line;
            while ((line = in.readLine()) != null) sb.append(line).append('\n');
        }
        loadFromString(sb.toString());
    }

    /** 문자열(YAML)에서 읽는다 — 이전 내용은 지워진다(기본값은 남는다). */
    public abstract void loadFromString(String contents) throws InvalidConfigurationException;

    @Override
    public abstract FileConfigurationOptions options();

    static Reader utf8(InputStream in) { return new InputStreamReader(in, StandardCharsets.UTF_8); }
}
