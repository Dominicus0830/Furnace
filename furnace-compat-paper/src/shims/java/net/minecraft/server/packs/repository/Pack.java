package net.minecraft.server.packs.repository;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackResources;
import net.minecraft.world.flag.FeatureFlagSet;

/**
 * 팩 하나의 정보(Mojang 이름 shim). 이름·메타·고르는 규칙을 들고 읽어 주는 값 객체다. 팩 메타 읽기({@code readMetaAndCreate})와 채팅 링크는 전체 껍데기의 Paper 몸통이 한다.
 */
class Pack {

    private final String id;
    public final ResourcesSupplier resources;
    private final Component title;
    private final Component description;
    private final PackCompatibility compatibility;
    private final FeatureFlagSet requestedFeatures;
    private final Position defaultPosition;
    private final boolean required;
    private final boolean fixedPosition;
    private final PackSource packSource;

    private Pack(String id, boolean required, ResourcesSupplier resources, Component title, Info info, PackCompatibility compatibility, Position defaultPosition,
                 boolean fixedPosition, PackSource packSource) {
        this.id = id;
        this.resources = resources;
        this.title = title;
        this.description = info.description();
        this.compatibility = compatibility;
        this.requestedFeatures = info.requestedFeatures();
        this.required = required;
        this.defaultPosition = defaultPosition;
        this.fixedPosition = fixedPosition;
        this.packSource = packSource;
    }

    /** 호환 모듈 전용: 호환 여부를 서버가 이미 정한 팩. */
    public static Pack furnaceOf(String id, boolean required, ResourcesSupplier resources, Component title, Info info, PackCompatibility compatibility,
                                 Position defaultPosition, boolean fixedPosition, PackSource packSource) {
        return new Pack(id, required, resources, title, info, compatibility, defaultPosition, fixedPosition, packSource);
    }

    public String getId() { return id; }

    public Component getTitle() { return title; }

    public Component getDescription() { return description; }

    public PackCompatibility getCompatibility() { return compatibility; }

    public FeatureFlagSet getRequestedFeatures() { return requestedFeatures; }

    public PackResources open() { return resources.open(id); }

    public boolean isRequired() { return required; }

    public boolean isFixedPosition() { return fixedPosition; }

    public Position getDefaultPosition() { return defaultPosition; }

    public PackSource getPackSource() { return packSource; }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof Pack p && id.equals(p.id); }

    @Override
    public int hashCode() { return id.hashCode(); }

    /** 팩 메타(바닐라 record). */
    public record Info(Component description, int format, FeatureFlagSet requestedFeatures) {}

    /** 목록에서 놓는 자리. insert 는 전체 껍데기에서 온다. */
    public enum Position {
        TOP,
        BOTTOM;

        public Position opposite() { return this == TOP ? BOTTOM : TOP; }
    }

    /** 팩 내용을 여는 공급자. */
    @FunctionalInterface
    public interface ResourcesSupplier {
        PackResources open(String name);
    }
}
