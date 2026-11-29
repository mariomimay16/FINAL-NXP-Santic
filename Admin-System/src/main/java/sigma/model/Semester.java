package sigma.model;

public enum Semester {
    FIRST(1, "First Semester"), SECOND(2, "Second Semester");
    public final int number; public final String label;
    Semester(int n, String l) { number = n; label = l; }
    public static Semester of(int n) {
        for (Semester s : values()) if (s.number == n) return s;
        throw new IllegalArgumentException("Unknown semester: " + n);
    }
    @Override public String toString() { return label; }
}
