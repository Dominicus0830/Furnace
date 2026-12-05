package io.papermc.paper.util;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Paper 이름 도우미(Paper 1.21.1 {@code ObfHelper} 모양). Paper 의 바닐라 몸통(행동·감지기 생성자의 설정 키 등)이 클래스 이름을 Mojang 이름으로 풀 때 쓴다.
 * 매핑은 {@link MappingEnvironment#hasMappings()} 일 때만 읽는데 Furnace 는 매핑 파일을 싣지 않으므로(Paper 와 같은 판정 식) 늘 없다 —
 * 그때 Paper 몸통 그대로 이름을 바꾸지 않고 돌려준다. 껍데기는 io.papermc 가 범위 밖이라 클래스 초기화 덫이 되므로 손 클래스로 둔다.
 */
public enum ObfHelper {
    INSTANCE;

    private final Map<String, ClassMapping> mappingsByObfName;
    private final Map<String, ClassMapping> mappingsByMojangName;

    ObfHelper() {
        Set<ClassMapping> maps = loadMappingsIfPresent();
        if (maps != null) {
            this.mappingsByObfName = maps.stream().collect(Collectors.toUnmodifiableMap(ClassMapping::obfName, Function.identity()));
            this.mappingsByMojangName = maps.stream().collect(Collectors.toUnmodifiableMap(ClassMapping::mojangName, Function.identity()));
        } else {
            this.mappingsByObfName = null;
            this.mappingsByMojangName = null;
        }
    }

    public Map<String, ClassMapping> mappingsByObfName() { return mappingsByObfName; }

    public Map<String, ClassMapping> mappingsByMojangName() { return mappingsByMojangName; }

    public String reobfClassName(String fullyQualifiedMojangName) {
        if (mappingsByMojangName == null) return fullyQualifiedMojangName;
        ClassMapping m = mappingsByMojangName.get(fullyQualifiedMojangName);
        return m == null ? fullyQualifiedMojangName : m.obfName();
    }

    public String deobfClassName(String fullyQualifiedObfName) {
        if (mappingsByObfName == null) return fullyQualifiedObfName;
        ClassMapping m = mappingsByObfName.get(fullyQualifiedObfName);
        return m == null ? fullyQualifiedObfName : m.mojangName();
    }

    /** Paper: 매핑 파일이 없으면 null. Furnace 는 싣지 않는다({@link MappingEnvironment#hasMappings()} 거짓). */
    private static Set<ClassMapping> loadMappingsIfPresent() {
        if (!MappingEnvironment.hasMappings()) return null;
        throw new IllegalStateException("Furnace does not ship Spigot name mappings, yet MappingEnvironment reports them");
    }

    public static String strippedMethodKey(String methodName, String methodDescriptor) {
        String key = methodKey(methodName, methodDescriptor);
        int i = key.indexOf(')');
        return key.substring(0, i + 1);
    }

    public static String methodKey(String methodName, String methodDescriptor) { return methodName + methodDescriptor; }

    public record ClassMapping(String obfName, String mojangName, Map<String, String> methodsByObf, Map<String, String> fieldsByObf,
                               Map<String, String> strippedMethods) {}
}
