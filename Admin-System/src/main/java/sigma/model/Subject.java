package sigma.model;

/** A catalog subject. descriptionTruncated is true where the design only shows a cut-off name (we never complete it from outside knowledge). */
public record Subject(String code, String description, String programId, AcademicTerm term,
                      SubjectCategory category, boolean descriptionTruncated) {
    public Field field() { return category.field; }
    public String display() { return code + " \u2022 " + description + (descriptionTruncated ? "\u2026" : ""); }
}
