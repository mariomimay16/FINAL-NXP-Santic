package sigma.model;

public enum YearLevel {
    FIRST(1, "First Year"), SECOND(2, "Second Year"), THIRD(3, "Third Year"), FOURTH(4, "Fourth Year");
    public final int number; public final String label;
    YearLevel(int n, String l) { number = n; label = l; }
    public static YearLevel of(int n) {
        for (YearLevel y : values()) if (y.number == n) return y;
        throw new IllegalArgumentException("Unknown year level: " + n);
    }
    @Override public String toString() { return label; }
}
