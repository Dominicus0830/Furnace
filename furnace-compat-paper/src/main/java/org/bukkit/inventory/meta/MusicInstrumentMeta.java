package org.bukkit.inventory.meta;

import org.bukkit.MusicInstrument;

/** 염소 뿔의 소리. */
public interface MusicInstrumentMeta extends ItemMeta {

    void setInstrument(MusicInstrument instrument);

    MusicInstrument getInstrument();

    @Override
    MusicInstrumentMeta clone();
}
