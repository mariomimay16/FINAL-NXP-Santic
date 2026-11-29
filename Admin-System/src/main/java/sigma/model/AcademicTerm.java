package sigma.model;

import java.util.ArrayList;
import java.util.List;

/** One year-level/semester slot. The eight terms form the fixed academic sequence from the master prompt. */
public record AcademicTerm(YearLevel year, Semester semester) implements Comparable<AcademicTerm> {
    public static final List<AcademicTerm> SEQUENCE = buildSequence();

    private static List<AcademicTerm> buildSequence() {
        List<AcademicTerm> l = new ArrayList<>();
        for (YearLevel y : YearLevel.values()) for (Semester s : Semester.values()) l.add(new AcademicTerm(y, s));
        return List.copyOf(l);
    }
    public int index() { return (year.number - 1) * 2 + (semester.number - 1); }
    /** First Year-First Semester up to and including this term, chronologically. */
    public List<AcademicTerm> rangeUpToInclusive() { return SEQUENCE.subList(0, index() + 1); }
    public boolean isWithin(AcademicTerm currentStanding) { return index() <= currentStanding.index(); }
    @Override public int compareTo(AcademicTerm o) { return Integer.compare(index(), o.index()); }
    @Override public String toString() { return year.label + " - " + semester.label; }
}
