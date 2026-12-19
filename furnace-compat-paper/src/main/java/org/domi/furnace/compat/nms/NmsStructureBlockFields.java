package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code =>} 줄, 2026-12-19): Paper StructureBlockEntity 의 공개·비공개 값 필드를 그 칸 서버 구조 블록 엔티티의
 * 같은 값으로 읽고 쓴다. 서버 필드 이름은 {@code structureName→name} 만 다르다. 스레드 규칙은 저장과 같다(NmsBlockEntityFields — 주인 region, 월드 밖은 거절).
 * 쓰기는 바닐라 필드 대입처럼 값만 바꾼다(저장 표시·패킷 없음). 서버 {@code ResourceId} 이름·정수 배열·열거형 이름을 shim 값으로 바꿔 준다.
 */
public final class NmsStructureBlockFields {

    private NmsStructureBlockFields() {}

    private static Object get(StructureBlockEntity self, String field) { return NmsBlockEntityFields.named(self, "StructureBlockEntity#" + field); }

    private static void set(StructureBlockEntity self, String field, Object v) { NmsBlockEntityFields.setNamed(self, "StructureBlockEntity#" + field, v); }

    public static Vec3i structureSize(StructureBlockEntity self) {
        int[] a = (int[]) get(self, "structureSize");
        return new Vec3i(a[0], a[1], a[2]);
    }

    public static void structureSize(StructureBlockEntity self, Vec3i v) { set(self, "structureSize", new int[] {v.getX(), v.getY(), v.getZ()}); }

    public static BlockPos structurePos(StructureBlockEntity self) {
        int[] a = (int[]) get(self, "structurePos");
        return new BlockPos(a[0], a[1], a[2]);
    }

    public static void structurePos(StructureBlockEntity self, BlockPos v) { set(self, "structurePos", new int[] {v.getX(), v.getY(), v.getZ()}); }

    /** 바닐라 private structureName(ResourceLocation, 없으면 null) = 서버 name. */
    public static ResourceLocation structureName(StructureBlockEntity self) {
        String s = (String) get(self, "name");
        return s == null ? null : ResourceLocation.parse(s);
    }

    public static void structureName(StructureBlockEntity self, ResourceLocation v) { set(self, "name", v == null ? null : v.toString()); }

    public static String author(StructureBlockEntity self) { return (String) get(self, "author"); }

    public static void author(StructureBlockEntity self, String v) { set(self, "author", v); }

    public static String metaData(StructureBlockEntity self) { return (String) get(self, "metaData"); }

    public static void metaData(StructureBlockEntity self, String v) { set(self, "metaData", v); }

    public static StructureMode mode(StructureBlockEntity self) { return StructureMode.valueOf((String) get(self, "mode")); }

    public static void mode(StructureBlockEntity self, StructureMode v) { set(self, "mode", v.name()); }

    /** 서버는 회전을 번호(NONE·CLOCKWISE_90·CLOCKWISE_180·COUNTERCLOCKWISE_90 순 — 바닐라 열거 순서)로 든다. */
    public static Rotation rotation(StructureBlockEntity self) { return Rotation.values()[(Integer) get(self, "rotation")]; }

    public static void rotation(StructureBlockEntity self, Rotation v) { set(self, "rotation", v.ordinal()); }
}
