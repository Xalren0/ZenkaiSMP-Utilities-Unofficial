package fr.zenkaismputilities.emote;

/** The few formulas written in the animations of DragonMineZ: + - * /, parentheses, sines, clamp, mod and the clock. Angles in degrees. */
final class Molang {
    /** Value at this moment of the animation, in seconds. */
    interface Value {
        double at(double time);
    }

    private final String text;
    private int at;

    private Molang(String text) {
        this.text = text;
    }

    /** A formula that is not understood is worth 0: the pose stays readable. */
    static Value read(String text) {
        try {
            Molang reader = new Molang(text.replaceAll("\\s+", "").toLowerCase(java.util.Locale.ROOT));
            Value value = reader.sum();
            return reader.at == reader.text.length() ? value : time -> 0;
        } catch (IllegalArgumentException | StringIndexOutOfBoundsException e) {
            return time -> 0;
        }
    }

    private boolean take(char wanted) {
        if (at >= text.length() || text.charAt(at) != wanted) return false;
        at++;
        return true;
    }

    private Value sum() {
        Value left = product();
        while (true) {
            Value a = left;
            if (take('+')) {
                Value b = product();
                left = t -> a.at(t) + b.at(t);
            } else if (take('-')) {
                Value b = product();
                left = t -> a.at(t) - b.at(t);
            } else return left;
        }
    }

    private Value product() {
        Value left = one();
        while (true) {
            Value a = left;
            if (take('*')) {
                Value b = one();
                left = t -> a.at(t) * b.at(t);
            } else if (take('/')) {
                Value b = one();
                left = t -> b.at(t) == 0 ? 0 : a.at(t) / b.at(t);
            } else return left;
        }
    }

    private Value one() {
        if (take('-')) {
            Value value = one();
            return t -> -value.at(t);
        }
        if (take('+')) return one();
        if (take('(')) {
            Value value = sum();
            expect(')');
            return value;
        }
        int from = at;
        while (at < text.length() && (Character.isLetterOrDigit(text.charAt(at)) || "._".indexOf(text.charAt(at)) >= 0)) at++;
        String word = text.substring(from, at);
        if (word.isEmpty()) throw new IllegalArgumentException(text);
        if (Character.isDigit(word.charAt(0)) || word.charAt(0) == '.') {
            double number = Double.parseDouble(word);
            return t -> number;
        }
        if (!take('(')) return word.equals("query.anim_time") || word.equals("q.anim_time") ? t -> t : t -> 0;
        Value[] in = new Value[3];
        int count = 0;
        do in[count++] = sum();
        while (count < 3 && take(','));
        expect(')');
        return function(word, in, count);
    }

    private void expect(char wanted) {
        if (!take(wanted)) throw new IllegalArgumentException(text);
    }

    private static Value function(String name, Value[] in, int count) {
        Value a = in[0], b = in[1], c = in[2];
        if (name.equals("math.sin")) return t -> Math.sin(Math.toRadians(a.at(t)));
        if (name.equals("math.cos")) return t -> Math.cos(Math.toRadians(a.at(t)));
        if (name.equals("math.abs")) return t -> Math.abs(a.at(t));
        if (name.equals("math.mod") && count == 2) return t -> b.at(t) == 0 ? 0 : a.at(t) % b.at(t);
        if (name.equals("math.clamp") && count == 3) return t -> Math.max(b.at(t), Math.min(c.at(t), a.at(t)));
        throw new IllegalArgumentException(name);
    }
}
