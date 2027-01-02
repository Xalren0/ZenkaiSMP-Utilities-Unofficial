package fr.zenkaismputilities.emote;

import fr.zenkaismputilities.core.Section;

/** Emotes. */
public final class EmoteSettings extends Section {
    /** The emotes of the other players of the mod are shown. */
    public boolean emoteOthers = true;
    /** An emote launched in first person goes to third person until its end. */
    public boolean emoteView = true;
    /** Pose taken by the character at rest (Stance): the key of an emote, or nothing for the normal one. */
    public String stance = "";

    @Override
    public void sanitize() {
        if (stance == null) stance = "";
    }
}
