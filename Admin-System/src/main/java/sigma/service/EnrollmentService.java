package sigma.service;

import sigma.catalog.SubjectCatalog;
import sigma.model.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Business rules for student enrollment. The UI must call these; it must not re-implement them.
 *  - REGULAR: subjects are derived from program + year + semester and cannot be hand-picked.
 *  - IRREGULAR: subjects are hand-picked from First Year-First Semester up to the current standing,
 *    and only if every prerequisite has a PASSED academic record. Enrolling in a prerequisite never unlocks its dependents.
 */
public class EnrollmentService {
    private final SubjectCatalog catalog;
    public EnrollmentService(SubjectCatalog catalog) { this.catalog = catalog; }

    // ---------------- REGULAR ----------------
    /** Empty list if the catalog has nothing for that combination (never invented). */
    public List<Subject> regularSubjects(String programId, AcademicTerm term) {
        return catalog.isProgramSupported(programId) ? catalog.forTerm(programId, term) : List.of();
    }

    // ---------------- IRREGULAR ----------------
    /** Locked/selectable/enrolled/completed view of the whole allowed range, ordered by year and semester. */
    public List<SubjectState> evaluate(String programId, AcademicTerm standing, Collection<AcademicRecord> records, Collection<String> enrolledCodes) {
        if (!catalog.isProgramSupported(programId)) return List.of();
        Set<String> passed = passedCodes(records);
        Set<String> enrolled = canonical(enrolledCodes);
        List<SubjectState> out = new ArrayList<>();
        for (Subject s : catalog.upTo(programId, standing)) {
            List<Subject> unmet = catalog.prerequisitesOf(s.code()).stream().filter(p -> !passed.contains(p.code())).toList();
            if (enrolled.contains(s.code())) {
                out.add(unmet.isEmpty() ? new SubjectState(s, SubjectState.State.ENROLLED, List.of(), "Enrolled")
                        : new SubjectState(s, SubjectState.State.ENROLLED_NEEDS_REVIEW, unmet, lockMessage(s, unmet)));
            } else if (passed.contains(s.code())) {
                out.add(new SubjectState(s, SubjectState.State.COMPLETED, List.of(), "Completed"));
            } else if (!unmet.isEmpty()) {
                out.add(new SubjectState(s, SubjectState.State.LOCKED, unmet, lockMessage(s, unmet)));
            } else {
                out.add(new SubjectState(s, SubjectState.State.SELECTABLE, List.of(), "Available"));
            }
        }
        return out;
    }

    /** Same view grouped by term (insertion order = academic sequence). */
    public Map<AcademicTerm, List<SubjectState>> evaluateGrouped(String programId, AcademicTerm standing, Collection<AcademicRecord> records, Collection<String> enrolled) {
        return evaluate(programId, standing, records, enrolled).stream()
                .collect(Collectors.groupingBy(st -> st.subject().term(), TreeMap::new, Collectors.toList()));
    }

    /** Authoritative validation. Never relies on UI state. */
    public Result validateIrregular(String programId, AcademicTerm standing, Collection<AcademicRecord> records, Collection<String> requestedCodes) {
        List<String> errors = new ArrayList<>();
        if (!catalog.isProgramSupported(programId))
            return Result.fail("No subject catalog is available for this program. Subjects are limited to CCMS \u2013 BSIT.");
        Set<String> passed = passedCodes(records), seen = new HashSet<>();
        for (String raw : requestedCodes) {
            Optional<Subject> f = catalog.find(raw);
            if (f.isEmpty()) { errors.add("Unknown subject: " + raw); continue; }
            Subject s = f.get();
            if (!seen.add(s.code())) { errors.add("Duplicate enrollment rejected: " + s.code() + " was selected more than once."); continue; }
            if (!s.programId().equals(programId)) { errors.add(s.code() + " does not belong to the student's program."); continue; }
            if (!s.term().isWithin(standing)) {
                errors.add(s.code() + " (" + s.term() + ") is beyond the student's current standing (" + standing + ").");
                continue;
            }
            if (passed.contains(s.code())) { errors.add(s.code() + " has already been completed and cannot be enrolled again."); continue; }
            List<Subject> unmet = catalog.prerequisitesOf(s.code()).stream().filter(p -> !passed.contains(p.code())).toList();
            if (!unmet.isEmpty()) errors.add(lockMessage(s, unmet));
        }
        return Result.fail(errors);
    }

    // ---------------- single entry point used when saving / editing ----------------
    /** Returns the validated subject list to persist, or the errors. Regular lists are derived, never taken from the caller. */
    public Resolved resolve(Classification c, String programId, AcademicTerm term, Collection<AcademicRecord> records, Collection<String> requested) {
        if (c == Classification.REGULAR) {
            List<Subject> auto = regularSubjects(programId, term);
            if (!requested.isEmpty() && !canonical(requested).equals(auto.stream().map(Subject::code).collect(Collectors.toSet())))
                return new Resolved(Result.fail("Regular students cannot have subjects added or removed manually. Their subjects are assigned automatically from program, year level and semester."), List.of());
            return new Resolved(Result.success(), auto);
        }
        Result r = validateIrregular(programId, term, records, requested);
        List<Subject> chosen = r.ok() ? requested.stream().map(x -> catalog.find(x).orElseThrow()).toList() : List.of();
        return new Resolved(r, chosen);
    }
    public record Resolved(Result result, List<Subject> subjects) {}

    // ---------------- re-validation after records/enrollment change ----------------
    /** Existing enrollments that are no longer valid. Nothing is deleted; the caller decides how to surface them. */
    public List<SubjectState> needingReview(String programId, AcademicTerm standing, Collection<AcademicRecord> records, Collection<String> enrolled) {
        return evaluate(programId, standing, records, enrolled).stream().filter(s -> s.state() == SubjectState.State.ENROLLED_NEEDS_REVIEW).toList();
    }

    // ---------------- helpers ----------------
    private Set<String> passedCodes(Collection<AcademicRecord> records) {
        return records.stream().filter(r -> r.status() == CompletionStatus.PASSED)
                .map(r -> catalog.find(r.subjectCode()).map(Subject::code).orElse(r.subjectCode())).collect(Collectors.toSet());
    }
    private Set<String> canonical(Collection<String> codes) {
        return codes.stream().map(c -> catalog.find(c).map(Subject::code).orElse(c)).collect(Collectors.toCollection(LinkedHashSet::new));
    }
    private static String lockMessage(Subject s, List<Subject> unmet) {
        String need = unmet.stream().map(p -> p.code() + " (" + p.description() + ")").collect(Collectors.joining(", "));
        return s.code() + " is locked: complete prerequisite " + need + " first. Enrolling in or retaking it does not count until it is passed.";
    }
}
