package sigma.model;
/** A student's outcome for a subject. studentNo is a plain key (not tied to the account row) so history outlives account deletion. */
public record AcademicRecord(String studentNo, String subjectCode, CompletionStatus status, String grade) {}
