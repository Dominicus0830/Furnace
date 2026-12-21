package org.bukkit.block.data.type;

import org.bukkit.Instrument;
import org.bukkit.Note;
import org.bukkit.block.data.Powerable;

/** 음표 블록. */
public interface NoteBlock extends Powerable {
    default Instrument getInstrument() {
        String v = ((org.domi.furnace.compat.paper.CompatBlockData) this).rawProp("instrument");
        return switch (v) {
            case "harp" -> Instrument.PIANO;
            case "basedrum" -> Instrument.BASS_DRUM;
            case "snare" -> Instrument.SNARE_DRUM;
            case "hat" -> Instrument.STICKS;
            case "bass" -> Instrument.BASS_GUITAR;
            default -> Instrument.valueOf(v.toUpperCase(java.util.Locale.ROOT));
        };
    }
    default void setInstrument(Instrument instrument) {
        java.util.Objects.requireNonNull(instrument, "instrument");
        String v = switch (instrument) {
            case PIANO -> "harp";
            case BASS_DRUM -> "basedrum";
            case SNARE_DRUM -> "snare";
            case STICKS -> "hat";
            case BASS_GUITAR -> "bass";
            default -> instrument.name().toLowerCase(java.util.Locale.ROOT);
        };
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setRawProp("instrument", v);
    }
    default Note getNote() { return new Note(((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("note")); }
    default void setNote(Note note) {
        java.util.Objects.requireNonNull(note, "note");
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("note", note.getId());
    }
}
