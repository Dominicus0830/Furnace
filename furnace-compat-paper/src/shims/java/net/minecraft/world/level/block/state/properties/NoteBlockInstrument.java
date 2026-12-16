package net.minecraft.world.level.block.state.properties;

/** 블록 상태 속성 값(Mojang 이름 shim, N0). 상수 이름·순서·직렬화 이름은 바닐라 1.21.1 바이트코드의 정적 초기화와 같다. toString 은 바닐라처럼 덮어쓰지 않는다(상수 이름). */
enum NoteBlockInstrument {

    private final String name;

    NoteBlockInstrument(String name) { this.name = name; }

    @Override
    public String getSerializedName() { return name; }

    /** 바닐라 getSoundEvent: 악기마다 고정된 소리(바닐라 1.21.1 정적 초기화 인자와 같다). */
    public net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> getSoundEvent() {
        return switch (this) {
            case HARP -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HARP;
            case BASEDRUM -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASEDRUM;
            case SNARE -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_SNARE;
            case HAT -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT;
            case BASS -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS;
            case FLUTE -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_FLUTE;
            case BELL -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL;
            case GUITAR -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_GUITAR;
            case CHIME -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME;
            case XYLOPHONE -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_XYLOPHONE;
            case IRON_XYLOPHONE -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE;
            case COW_BELL -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_COW_BELL;
            case DIDGERIDOO -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_DIDGERIDOO;
            case BIT -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT;
            case BANJO -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BANJO;
            case PLING -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING;
            case ZOMBIE -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_IMITATE_ZOMBIE;
            case SKELETON -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_IMITATE_SKELETON;
            case CREEPER -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_IMITATE_CREEPER;
            case DRAGON -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_IMITATE_ENDER_DRAGON;
            case WITHER_SKELETON -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_IMITATE_WITHER_SKELETON;
            case PIGLIN -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_IMITATE_PIGLIN;
            case CUSTOM_HEAD -> net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK;
        };
    }

    /** 바닐라 hasCustomSound: 종류가 CUSTOM(커스텀 머리)일 때. */
    public boolean hasCustomSound() { return this == CUSTOM_HEAD; }

    /** 바닐라 isTunable: 종류가 BASE_BLOCK(HARP~PLING)일 때. */
    public boolean isTunable() { return ordinal() <= PLING.ordinal(); }

    /** 바닐라 worksAboveNoteBlock: 종류가 BASE_BLOCK 이 아닐 때(몹 머리·커스텀 머리). */
    public boolean worksAboveNoteBlock() { return ordinal() > PLING.ordinal(); }
}
