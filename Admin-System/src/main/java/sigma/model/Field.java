package sigma.model;
public enum Field { MAJOR("Major"), MINOR("Minor");
    public final String label; Field(String l) { label = l; }
    @Override public String toString() { return label; } }
