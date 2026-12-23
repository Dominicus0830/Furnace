package net.minecraft.world.level.block;

/** 바닐라 Mirror(구조물 뒤집기). */
enum Mirror {

    /** 바닐라: 화면에 보이는 이름 {@code mirror.<이름>}. */
    public net.minecraft.network.chat.Component symbol() {
        return net.minecraft.network.chat.Component.translatable("mirror." + name().toLowerCase(java.util.Locale.ROOT));
    }
}
