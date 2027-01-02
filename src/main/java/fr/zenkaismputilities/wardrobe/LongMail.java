package fr.zenkaismputilities.wardrobe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Messages of up to 222 bytes between players of the mod, for what does not fit in the few codes of LookLogic: cut in pieces, each one
 * between two rests. It takes none of the values of the small messages: the versions that do not know it hear nothing in it, because no
 * message of theirs is that long.
 */
public final class LongMail {
    private LongMail() {}

    public static final int KINDS = 4;
    private static final int PIECE = 14, PIECES = 16, TAGS = 64;
    /** Kind and tag, place and number of pieces; then the content; then its check. */
    private static final int HEAD = 2, TAIL = 1, SUM = 2;
    public static final int MOST = PIECE * PIECES - SUM;

    private static int sum(byte[] bytes, int length) {
        int sum = 0xFFFF;
        for (int i = 0; i < length; i++) {
            sum ^= (bytes[i] & 255) << 8;
            for (int k = 0; k < 8; k++) sum = (sum & 0x8000) != 0 ? sum << 1 ^ 0x1021 : sum << 1;
            sum &= 0xFFFF;
        }
        return sum;
    }

    /** The codes of each piece, to be said one piece at a time in any order. */
    public static List<int[]> write(int kind, byte[] content) {
        if (kind < 0 || kind >= KINDS || content.length > MOST) throw new IllegalArgumentException(kind + ", " + content.length);
        byte[] whole = Arrays.copyOf(content, content.length + SUM);
        int sum = sum(content, content.length), count = (whole.length + PIECE - 1) / PIECE, tag = (sum ^ sum >> 6) & TAGS - 1;
        whole[content.length] = (byte) (sum >> 8);
        whole[content.length + 1] = (byte) sum;
        for (int tries = 0; tries < TAGS && !clear(kind, tag, count); tries++) tag = tag + 1 & TAGS - 1;
        List<int[]> says = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int from = i * PIECE, length = Math.min(PIECE, whole.length - from);
            byte[] piece = new byte[HEAD + length + TAIL];
            piece[0] = (byte) (kind << 6 | tag);
            piece[1] = (byte) (i << 4 | count - 1);
            System.arraycopy(whole, from, piece, HEAD, length);
            piece[HEAD + length] = (byte) sum(piece, HEAD + length);
            says.add(codes(piece));
        }
        return says;
    }

    /**
     * A piece stopped after its first two bytes is as long as a small message: these two never pass the check of one, nor of those of
     * the emotes (0x5A) and of the value kept for later (0xA5).
     */
    private static boolean clear(int kind, int tag, int count) {
        int check = LimbLogic.check(kind << 6 | tag);
        for (int i = 0; i < count; i++) {
            int second = i << 4 | count - 1;
            if (second == check || second == (check ^ 0x5A) || second == (check ^ 0xA5)) return false;
        }
        return true;
    }

    private static int[] codes(byte[] bytes) {
        int[] codes = new int[bytes.length * 2 + 2];
        codes[0] = codes[codes.length - 1] = LookLogic.REST;
        for (int i = 0; i < bytes.length * 2; i++) {
            int code = LookLogic.DIGITS[(i & 1) == 0 ? (bytes[i / 2] & 255) >> 4 : bytes[i / 2] & 15];
            codes[i + 1] = code == codes[i] ? LookLogic.REPEAT : code;
        }
        return codes;
    }

    /** What one player said. A lost code only loses its piece, which will be said again. */
    public static final class Ear {
        private final int[] digits = new int[(HEAD + PIECE + TAIL) * 2];
        private int at = -1, last = -1;
        private final int[] tags = new int[KINDS];
        private final byte[][][] pieces = new byte[KINDS][][];
        private final byte[][] contents = new byte[KINDS][];

        /** True when a whole content has just arrived: take() gives it. */
        public boolean hear(int code) {
            if (code == last) return false;
            last = code;
            if (code == LookLogic.REST) {
                boolean whole = at >= (HEAD + 1 + TAIL) * 2 && at % 2 == 0 && piece();
                at = 0;
                return whole;
            }
            int digit = code == LookLogic.REPEAT ? at > 0 ? digits[at - 1] : -1 : LookLogic.digit(code);
            if (at < 0 || digit < 0 || at == digits.length) at = -1;
            else digits[at++] = digit;
            return false;
        }

        private boolean piece() {
            byte[] piece = new byte[at / 2];
            for (int i = 0; i < piece.length; i++) piece[i] = (byte) (digits[i * 2] << 4 | digits[i * 2 + 1]);
            int length = piece.length - HEAD - TAIL;
            if (piece[piece.length - 1] != (byte) sum(piece, HEAD + length)) return false;
            int kind = (piece[0] & 255) >> 6, tag = piece[0] & TAGS - 1, place = (piece[1] & 255) >> 4, count = (piece[1] & 15) + 1;
            if (place >= count || place < count - 1 && length != PIECE) return false;
            if (pieces[kind] == null || tags[kind] != tag || pieces[kind].length != count) {
                pieces[kind] = new byte[count][];
                tags[kind] = tag;
            }
            pieces[kind][place] = Arrays.copyOfRange(piece, HEAD, HEAD + length);
            return whole(kind, place);
        }

        private boolean whole(int kind, int place) {
            byte[] all = new byte[0];
            for (byte[] piece : pieces[kind]) {
                if (piece == null) return false;
                int from = all.length;
                all = Arrays.copyOf(all, from + piece.length);
                System.arraycopy(piece, 0, all, from, piece.length);
            }
            int length = all.length - SUM;
            if (length < 0 || sum(all, length) != ((all[length] & 255) << 8 | all[length + 1] & 255)) {
                // A wrong piece passed its check, or two contents have the same tag: only the last one heard is kept.
                for (int i = 0; i < pieces[kind].length; i++) if (i != place) pieces[kind][i] = null;
                return false;
            }
            byte[] content = Arrays.copyOf(all, length);
            if (Arrays.equals(content, contents[kind])) return false;
            contents[kind] = content;
            return true;
        }

        /** True when this piece, as written by write(), has arrived. */
        public boolean has(int[] piece) {
            int[] head = new int[HEAD * 2];
            for (int i = 0; i < head.length; i++) head[i] = piece[i + 1] == LookLogic.REPEAT ? head[i - 1] : LookLogic.digit(piece[i + 1]);
            int kind = head[0] >> 2, tag = (head[0] & 3) << 4 | head[1];
            return pieces[kind] != null && tags[kind] == tag && pieces[kind].length == head[3] + 1 && pieces[kind][head[2]] != null;
        }

        /** Last whole content of this kind, or null. */
        public byte[] content(int kind) {
            return contents[kind];
        }
    }
}
