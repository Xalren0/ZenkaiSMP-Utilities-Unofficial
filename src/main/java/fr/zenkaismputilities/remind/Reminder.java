package fr.zenkaismputilities.remind;

/** One reminder, as written in the settings file. */
public final class Reminder {
    public String text = "";
    /** Icon on both sides of the banner; empty: the Senzuwarma. */
    public String icon = "";
    public int minutes = 30;
    public boolean repeat;
    /** When it is shown, in milliseconds of the clock; 0: paused, or already shown. */
    public long next;

    public Reminder() {}

    public Reminder(String text, int minutes, boolean repeat) {
        this.text = text;
        this.minutes = minutes;
        this.repeat = repeat;
    }
}
