package io.papermc.paper.util;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.jar.Manifest;

/**
 * Paper 매핑 환경(Paper 1.21.1 {@code MappingEnvironment} 몸통 그대로). 플러그인·Paper 코드는 이것으로 "서버가 Mojang 이름인가"({@link #reobf()} 거짓)와
 * 서버 jar 에 Spigot 이름 매핑({@code META-INF/mappings/reobf.tiny})이 들어 있는지 본다. Furnace 는 Mojang 이름 런타임이라 {@code reobf()} 가 거짓이고,
 * 매핑 파일·매니페스트 해시를 싣지 않아 {@link #hasMappings()} 가 거짓이다(Paper 와 같은 판정 식이 그렇게 낸다).
 */
public final class MappingEnvironment {
    public static final boolean DISABLE_PLUGIN_REMAPPING = Boolean.getBoolean("paper.disablePluginRemapping");
    public static final String LEGACY_CB_VERSION = org.domi.furnace.api.GameVersion.CRAFT_PACKAGE_SUFFIX;
    private static final String MAPPINGS_HASH = readMappingsHash();
    private static final boolean REOBF = checkReobf();

    private MappingEnvironment() {}

    public static boolean reobf() { return REOBF; }

    public static boolean hasMappings() { return MAPPINGS_HASH != null; }

    public static InputStream mappingsStream() { return Objects.requireNonNull(mappingsStreamIfPresent(), "Missing mappings!"); }

    public static InputStream mappingsStreamIfPresent() {
        return MappingEnvironment.class.getClassLoader().getResourceAsStream("META-INF/mappings/reobf.tiny");
    }

    public static String mappingsHash() { return Objects.requireNonNull(MAPPINGS_HASH, "MAPPINGS_HASH"); }

    private static String readMappingsHash() {
        Manifest manifest = manifest(MappingEnvironment.class);
        if (manifest != null) {
            Object hash = manifest.getMainAttributes().getValue("Included-Mappings-Hash");
            if (hash != null) return hash.toString();
        }
        InputStream stream = mappingsStreamIfPresent();
        if (stream == null) return null;
        return sha256(stream);
    }

    private static boolean checkReobf() {
        Class<?> clazz = net.minecraft.world.entity.MobCategory.class;
        if (clazz.getSimpleName().equals("MobCategory")) return false;
        if (clazz.getSimpleName().equals("EnumCreatureType")) return true;
        throw new IllegalStateException();
    }

    /** Paper API {@code JarManifests.manifest}: 그 클래스가 든 jar(또는 폴더)의 매니페스트. 없으면 null. */
    private static Manifest manifest(Class<?> clazz) {
        String classPath = "/" + clazz.getName().replace(".", "/") + ".class";
        URL resource = clazz.getResource(classPath);
        if (resource == null) return null;
        String path = resource.toString().replace("\\", "/");
        String root = path.substring(0, path.length() - classPath.length());
        try (InputStream in = new URL(root + "/META-INF/MANIFEST.MF").openStream()) {
            return new Manifest(in);
        } catch (IOException e) {
            return null;
        }
    }

    /** Paper {@code Hashing.sha256(InputStream)}: SHA-256 16진수 대문자. */
    private static String sha256(InputStream stream) {
        try (InputStream in = stream) {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes())).toUpperCase(Locale.ROOT);
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new RuntimeException("Failed to take hash of InputStream", e);
        }
    }
}
