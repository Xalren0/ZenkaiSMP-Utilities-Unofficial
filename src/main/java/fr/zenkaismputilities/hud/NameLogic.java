package fr.zenkaismputilities.hud;

/** Which letters of a line above a player stay displayed. Without Minecraft. */
final class NameLogic {
    private NameLogic() {}

    /**
     * line: the server line, rank and clan included; name: the player's name. The rest of the line is their tag. Returns the kept bounds
     * {start, end, start, end}, empty when nothing is left.
     */
    static int[] keep(String line, String name, boolean hideName, boolean hideTag) {
        int at = name.isEmpty() ? -1 : line.indexOf(name), end = at + name.length();
        // Line with the rank alone: no name in it.
        if (at < 0) return hideTag ? new int[]{0, 0, 0, 0} : new int[]{0, line.length(), 0, 0};
        if (hideName && hideTag) return new int[]{0, 0, 0, 0};
        if (hideTag) return new int[]{at, end, 0, 0};
        if (hideName) return new int[]{0, at, end, line.length()};
        return new int[]{0, line.length(), 0, 0};
    }
}
