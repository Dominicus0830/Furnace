package net.minecraft.world.level.levelgen.structure.templatesystem;

import com.mojang.datafixers.DataFixer;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.nms.NmsCurrentResources;
import org.domi.furnace.compat.nms.NmsTemplateRepository;

/**
 * 구조물 템플릿 관리자(Mojang 이름 shim, T-211 2단계) — {@code ServerLevel#getStructureManager()}·{@code MinecraftServer#getStructureManager()}. 바닐라처럼 서버에
 * 하나다. 찾기·만들기·저장·지우기는 Paper 몸통이고, 서버 것의 {@code structureRepository} 는 서버 저장소(구조물 블록·/place template·구조물 생성이 읽는 것)의
 * 보기다({@link NmsTemplateRepository}). 플러그인이 새로 만든 관리자는 Paper 생성자 그대로 따로 산다.
 */
public class StructureTemplateManager {

    private static volatile StructureTemplateManager current;

    public final Map<ResourceLocation, Optional<StructureTemplate>> structureRepository;
    private final DataFixer fixerUpper;
    private ResourceManager resourceManager;
    private final Path generatedDir;
    private final List<Source> sources;
    private final HolderGetter<Block> blockLookup;

    /** 서버 것이면 그 서버, 플러그인이 만든 것이면 null. */
    private final Furnace server;

    /** Paper: 이름 → 템플릿, 이름 목록 한 벌. */
    record Source(Function<ResourceLocation, Optional<StructureTemplate>> loader, Supplier<Stream<ResourceLocation>> lister) {}

    private StructureTemplateManager(Furnace server) {
        this.server = server;
        this.blockLookup = RegistryAccess.SERVER.registryOrThrow(Registries.BLOCK).asLookup();
        // 바닐라: 첫 월드 폴더의 것(차원이 함께 쓴다)
        var store = CompatInternals.get().templateStore(server.worlds().get(0));
        var repository = new NmsTemplateRepository(store, blockLookup);
        this.structureRepository = repository;
        this.fixerUpper = null;   // Paper 도 쥐기만 하고 읽지 않는다
        this.resourceManager = new NmsCurrentResources();
        this.generatedDir = store.generatedFolder();
        this.sources = List.of(new Source(repository::read, repository::list));
    }

    /** 호환 모듈 전용: 지금 서버의 관리자(서버마다 하나). */
    public static StructureTemplateManager of() {
        var s = Furnace.server();
        StructureTemplateManager m = current;
        if (m != null && m.server == s) return m;
        synchronized (StructureTemplateManager.class) {
            m = current;
            if (m == null || m.server != s) current = m = new StructureTemplateManager(s);
            return m;
        }
    }

    /** 호환 모듈 전용: 지금 서버의 관리자인가. */
    public boolean furnaceCurrent() { return server != null && server == Furnace.server(); }

    /** 바닐라 readStructure: DataVersion 을 보고 지금 판으로 올려 읽는다. 올리기는 서버의 구조물 데이터 픽서가 한다(구조물 파일을 읽을 때와 같다). */
    public StructureTemplate readStructure(CompoundTag tag) {
        StructureTemplate t = new StructureTemplate();
        t.load(blockLookup, CompoundTag.fromFurnace(Furnace.server().structures().readTemplate(tag.furnace()).toNbt()));
        return t;
    }
}
