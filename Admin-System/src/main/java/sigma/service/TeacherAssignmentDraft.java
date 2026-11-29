package sigma.service;

import sigma.catalog.SubjectCatalog;
import sigma.model.*;

import java.util.*;

/**
 * A teacher's assignment list while being created/edited. A rejected add never disturbs existing valid entries,
 * so the Admin can correct and continue without restarting.
 */
public class TeacherAssignmentDraft {
    private final SubjectCatalog catalog;
    private final String programId;
    private final Map<String, Field> assigned = new LinkedHashMap<>(); // code -> field it was assigned under

    public TeacherAssignmentDraft(SubjectCatalog catalog, String programId) { this.catalog = catalog; this.programId = programId; }

    /** Pure rule check used by the UI filter and by add(). Returns an error message or empty if valid. */
    public static Optional<String> checkCategory(Field selectedField, Subject s) {
        if (s.field() == selectedField) return Optional.empty();
        if (selectedField == Field.MINOR)
            return Optional.of("Invalid Subject Assignment: " + s.code() + " belongs to Major Subjects. Please select a valid Minor Subject (" + SubjectCategory.minorPrefixList() + ").");
        return Optional.of("Invalid Subject Assignment: " + s.code() + " belongs to Minor Subjects. Please select a valid Major Subject (" + SubjectCategory.majorPrefixList() + ").");
    }

    public Result add(Field selectedField, String code) {
        if (!catalog.isProgramSupported(programId))
            return Result.fail("No subjects are available for this program. Subject assignment is limited to CCMS \u2013 BSIT.");
        Optional<Subject> found = catalog.find(code);
        if (found.isEmpty()) return Result.fail("Invalid Subject Assignment: '" + code + "' is not in the subject catalog.");
        Subject s = found.get();
        if (!s.programId().equals(programId)) return Result.fail("Invalid Subject Assignment: " + s.code() + " does not belong to the selected program.");
        Optional<String> err = checkCategory(selectedField, s);
        if (err.isPresent()) return Result.fail(err.get());
        if (assigned.containsKey(s.code())) return Result.fail(s.code() + " is already in the assignment list.");
        assigned.put(s.code(), selectedField);
        return Result.success();
    }
    public boolean remove(String code) { return assigned.remove(catalog.find(code).map(Subject::code).orElse(code)) != null; }
    public List<String> codes(Field f) { return assigned.entrySet().stream().filter(e -> e.getValue() == f).map(Map.Entry::getKey).toList(); }
    public List<String> allCodes() { return List.copyOf(assigned.keySet()); }
    /** Empty-state text required by the spec. */
    public String summary() { return assigned.isEmpty() ? "No Assigned Subjects" : String.join(" \u2022 ", assigned.keySet()); }
}
