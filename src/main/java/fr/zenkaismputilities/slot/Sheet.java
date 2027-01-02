package fr.zenkaismputilities.slot;

/** What the character creation of DragonMineZ decides, as plain values: this is what is written in the file of the slots. */
public final class Sheet {
    public String race = "human", gender = "male", cls = "warrior", bone = "";
    public int hair, body, eyes, nose, mouth, tattoo;
    public float chest = 1;
    public boolean hairBase = true;
    public String skin = "#F5D5A6", skin2 = "#F5D5A6", skin3 = "#F5D5A6", hairColor = "#000000", eye1 = "#000000", eye2 = "#000000",
            aura = "#FFFFFF";
    /** Hair made in the editor of DragonMineZ, as written by the game; empty for none. */
    public String custom = "";

    public Sheet copy() {
        Sheet made = new Sheet();
        made.race = race;
        made.gender = gender;
        made.cls = cls;
        made.bone = bone;
        made.hair = hair;
        made.body = body;
        made.eyes = eyes;
        made.nose = nose;
        made.mouth = mouth;
        made.tattoo = tattoo;
        made.chest = chest;
        made.hairBase = hairBase;
        made.skin = skin;
        made.skin2 = skin2;
        made.skin3 = skin3;
        made.hairColor = hairColor;
        made.eye1 = eye1;
        made.eye2 = eye2;
        made.aura = aura;
        made.custom = custom;
        return made;
    }
}
