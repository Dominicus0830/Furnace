package net.minecraft.core;

/** 클라이언트 그림 자원(Mojang 이름 shim, 1.21.9 부터 인터페이스): {@link ResourceTexture} 는 리소스 팩의 그림. */
interface ClientAsset {

    /** id 만 주면 바닐라처럼 {@code textures/<경로>.png}. */
    public record ResourceTexture(net.minecraft.resources.ResourceLocation id, net.minecraft.resources.ResourceLocation texturePath) implements Texture {
        public ResourceTexture(net.minecraft.resources.ResourceLocation id) { this(id, id.withPath("textures/" + id.getPath() + ".png")); }
    }
}
