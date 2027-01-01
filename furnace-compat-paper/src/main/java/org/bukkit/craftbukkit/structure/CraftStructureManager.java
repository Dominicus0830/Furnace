package org.bukkit.craftbukkit.structure;

import com.google.common.base.Preconditions;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.structure.Structure;
import org.bukkit.structure.StructureManager;
import org.domi.furnace.api.structure.Structures;
import org.domi.furnace.api.structure.Template;
import org.domi.furnace.compat.paper.Compat;

/**
 * Paper CraftStructureManager — 서버의 구조물 템플릿 저장소(바닐라 StructureTemplateManager, 첫 월드 폴더의 것)를 그대로 쓴다.
 * Paper 생성자는 NMS 저장소·레지스트리를 받지만 Furnace 는 서버 API(Structures)로 닿으므로 패키지 전용 생성자를 CraftServer 가 만든다.
 */
public class CraftStructureManager implements StructureManager {

    CraftStructureManager() {}

    /** Paper 생성자. Furnace 의 저장소는 서버마다 하나라 지금 서버의 관리자만 받는다. */
    public CraftStructureManager(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager structureManager, net.minecraft.core.RegistryAccess registry) {
        com.google.common.base.Preconditions.checkArgument(structureManager.furnaceCurrent(), "not the current server's structure manager");
    }

    private static Structures st() { return Compat.furnace().structures(); }

    /** Paper: 서버(첫 월드)의 저장소. */
    static org.domi.furnace.api.world.World world() { return org.bukkit.craftbukkit.CraftServer.INSTANCE.furnaceMainWorld().furnaceHandle(); }

    private static Structure wrap(Optional<Template> t) { return t.<Structure>map(CraftStructure::new).orElse(null); }

    @Override
    public Map<NamespacedKey, Structure> getStructures() {
        Map<NamespacedKey, Structure> cachedStructures = new HashMap<>();
        st().registeredTemplates(world()).forEach((id, t) -> cachedStructures.put(NamespacedKey.fromString(id), new CraftStructure(t)));
        return Collections.unmodifiableMap(cachedStructures);
    }

    @Override
    public Structure getStructure(NamespacedKey structureKey) {
        Preconditions.checkArgument(structureKey != null, "NamespacedKey structureKey cannot be null");
        return wrap(st().registeredTemplate(world(), structureKey.toString()));
    }

    @Override
    public Structure loadStructure(NamespacedKey structureKey, boolean register) {
        String key = createAndValidateMinecraftStructureKey(structureKey);
        return wrap(st().loadTemplate(world(), key, register));
    }

    @Override
    public Structure loadStructure(NamespacedKey structureKey) { return this.loadStructure(structureKey, true); }

    @Override
    public void saveStructure(NamespacedKey structureKey) {
        String key = createAndValidateMinecraftStructureKey(structureKey);
        st().saveTemplate(world(), key);
    }

    @Override
    public void saveStructure(NamespacedKey structureKey, Structure structure) throws IOException {
        Preconditions.checkArgument(structureKey != null, "NamespacedKey structure cannot be null");
        Preconditions.checkArgument(structure != null, "Structure cannot be null");
        File structureFile = this.getStructureFile(structureKey);
        Files.createDirectories(structureFile.toPath().getParent());
        this.saveStructure(structureFile, structure);
    }

    @Override
    public Structure registerStructure(NamespacedKey structureKey, Structure structure) {
        Preconditions.checkArgument(structureKey != null, "NamespacedKey structureKey cannot be null");
        Preconditions.checkArgument(structure != null, "Structure cannot be null");
        String key = createAndValidateMinecraftStructureKey(structureKey);
        return wrap(st().registerTemplate(world(), key, ((CraftStructure) structure).template()));
    }

    @Override
    public Structure unregisterStructure(NamespacedKey structureKey) {
        Preconditions.checkArgument(structureKey != null, "NamespacedKey structureKey cannot be null");
        String key = createAndValidateMinecraftStructureKey(structureKey);
        return wrap(st().unregisterTemplate(world(), key));
    }

    @Override
    public void deleteStructure(NamespacedKey structureKey) throws IOException { this.deleteStructure(structureKey, true); }

    @Override
    public void deleteStructure(NamespacedKey structureKey, boolean unregister) throws IOException {
        String key = structureKey.toString();
        if (unregister) st().unregisterTemplate(world(), key);
        Files.deleteIfExists(st().templateFile(world(), key));
    }

    @Override
    public File getStructureFile(NamespacedKey structureKey) {
        String key = createAndValidateMinecraftStructureKey(structureKey);
        return st().templateFile(world(), key).toFile();
    }

    @Override
    public Structure loadStructure(File file) throws IOException {
        Preconditions.checkArgument(file != null, "File cannot be null");
        FileInputStream fileinputstream = new FileInputStream(file);
        return this.loadStructure(fileinputstream);
    }

    @Override
    public Structure loadStructure(InputStream inputStream) throws IOException {
        Preconditions.checkArgument(inputStream != null, "inputStream cannot be null");
        // 바닐라 readStructure(InputStream): 크기 한도 없는 gzip NBT → readStructure(tag)
        var tag = net.minecraft.nbt.NbtIo.readCompressed(inputStream, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        return new CraftStructure(st().readTemplate(tag.furnace()));
    }

    @Override
    public void saveStructure(File file, Structure structure) throws IOException {
        Preconditions.checkArgument(file != null, "file cannot be null");
        Preconditions.checkArgument(structure != null, "structure cannot be null");
        FileOutputStream fileoutputstream = new FileOutputStream(file);
        this.saveStructure(fileoutputstream, structure);
    }

    @Override
    public void saveStructure(OutputStream outputStream, Structure structure) throws IOException {
        Preconditions.checkArgument(outputStream != null, "outputStream cannot be null");
        Preconditions.checkArgument(structure != null, "structure cannot be null");
        var nbttagcompound = net.minecraft.nbt.CompoundTag.fromFurnace(((CraftStructure) structure).template().toNbt());
        net.minecraft.nbt.NbtIo.writeCompressed(nbttagcompound, outputStream);
    }

    @Override
    public Structure createStructure() { return new CraftStructure(st().newTemplate()); }

    private static String createAndValidateMinecraftStructureKey(NamespacedKey structureKey) {
        Preconditions.checkArgument(structureKey != null, "NamespacedKey structureKey cannot be null");
        Preconditions.checkArgument(!structureKey.getKey().contains("//"), "Resource key for Structures can not contain \"//\"");
        return structureKey.toString();
    }

    @Override
    public Structure copy(Structure structure) {
        Preconditions.checkArgument(structure != null, "Structure cannot be null");
        return new CraftStructure(st().readTemplate(((CraftStructure) structure).template().toNbt()));
    }
}
