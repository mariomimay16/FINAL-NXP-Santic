package sigma.service;

import sigma.catalog.SubjectCatalog;
import sigma.institution.Institution;
import sigma.model.*;
import sigma.security.PasswordHasher;

import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

/** All account rules: validation, persistence calls, search/filtering. The UI only calls this class. */
public class AccountService {
    public static final List<String> RANKS = List.of("Instructor I", "Instructor II", "Instructor III");
    public static final List<String> BLOCKS = List.of("A", "B", "C", "D");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final SubjectCatalog catalog; private final Institution institution; private final AccountRepository repo;
    private final EnrollmentService enrollment;
    /** Source of academic (grade) records per student number. No grade screens exist yet, so the default is "no records". */
    private final Function<String, List<AcademicRecord>> records;

    public AccountService(SubjectCatalog c, Institution i, AccountRepository r, Function<String, List<AcademicRecord>> records) {
        catalog = c; institution = i; repo = r; this.records = records; enrollment = new EnrollmentService(c);
    }
    public SubjectCatalog catalog() { return catalog; }
    public Institution institution() { return institution; }
    public EnrollmentService enrollment() { return enrollment; }
    public List<AcademicRecord> recordsFor(String studentNo) { return records.apply(studentNo); }
    public List<Account> all() { return repo.all(); }

    // ---------------- create / update ----------------
    /** Teacher: p carries everything except the password. Pass a non-null password only when creating. */
    public Result saveTeacher(String originalLoginId, Account t, String password) {
        List<String> e = new ArrayList<>();
        common(originalLoginId, t, password, e);
        if (t.getRank().isBlank() || !RANKS.contains(t.getRank())) e.add("Faculty Rank is required.");
        if (!institution.isValidSelection(t.getCampus(), t.getDepartment(), t.getProgramId()))
            e.add("Select a valid Campus \u2192 Department \u2192 Program combination.");
        TeacherAssignmentDraft draft = new TeacherAssignmentDraft(catalog, t.getProgramId());
        for (Map.Entry<String, Field> s : t.getTeacherSubjects().entrySet()) {
            Result r = draft.add(s.getValue(), s.getKey());
            if (!r.ok()) e.addAll(r.errors());
        }
        t.getEnrolled().clear();
        return finish(originalLoginId, t, password, e);
    }

    public Result saveStudent(String originalLoginId, Account s, String password, Collection<String> requestedSubjects) {
        List<String> e = new ArrayList<>();
        common(originalLoginId, s, password, e);
        if (!institution.isValidSelection(s.getCampus(), s.getDepartment(), s.getProgramId()))
            e.add("Select a valid Campus \u2192 Department \u2192 Program combination.");
        if (s.getClassification() == null) e.add("Classification is required.");
        if (s.getYear() == null) e.add("Year Level is required.");
        if (!BLOCKS.contains(s.getBlock())) e.add("Block is required.");
        if (s.getSemester() == null) e.add("Semester is required.");
        if (e.isEmpty()) {
            if (!catalog.isProgramSupported(s.getProgramId())) {
                if (!requestedSubjects.isEmpty()) e.add("No subject catalog is available for this program. Subjects are limited to CCMS \u2013 BSIT.");
                s.getEnrolled().clear();
            } else {
                EnrollmentService.Resolved r = enrollment.resolve(s.getClassification(), s.getProgramId(), s.standing(),
                        recordsFor(s.getLoginId()), requestedSubjects);
                if (!r.result().ok()) e.addAll(r.result().errors());
                else { s.getEnrolled().clear(); r.subjects().forEach(x -> s.getEnrolled().add(x.code())); }
            }
        }
        s.getTeacherSubjects().clear();
        return finish(originalLoginId, s, password, e);
    }

    private void common(String original, Account a, String password, List<String> e) {
        if (a.getName().isBlank()) e.add("Full Name is required.");
        if (a.getLoginId().isBlank()) e.add(a.getRole() == Account.Role.TEACHER ? "Faculty ID is required." : "Student ID is required.");
        if (!EMAIL.matcher(a.getEmail()).matches()) e.add("A valid Email Address is required.");
        if (original == null && (password == null || password.isBlank())) e.add("An initial password is required.");
        repo.findByLoginId(a.getLoginId()).ifPresent(x -> { if (original == null || !x.getLoginId().equalsIgnoreCase(original)) e.add("ID " + a.getLoginId() + " is already in use."); });
        repo.findByEmail(a.getEmail()).ifPresent(x -> { if (original == null || !x.getLoginId().equalsIgnoreCase(original)) e.add("Email " + a.getEmail() + " is already in use."); });
    }
    private Result finish(String original, Account a, String password, List<String> e) {
        if (!e.isEmpty()) return Result.fail(e);
        if (original == null) { a.setPasswordHash(PasswordHasher.hash(password.toCharArray())); repo.add(a); }
        else {
            Account old = repo.findByLoginId(original).orElseThrow();
            a.setPasswordHash(old.getPasswordHash());      // password is never edited here
            repo.replace(original, a);
        }
        return Result.success();
    }

    // ---------------- password / delete ----------------
    public Result changePassword(String loginId, String pw, String confirm) {
        Optional<String> err = PasswordHasher.validateNewPassword(pw, confirm);
        if (err.isPresent()) return Result.fail(err.get());
        Account a = repo.findByLoginId(loginId).orElse(null);
        if (a == null) return Result.fail("Account not found.");
        Account u = a.copy(); u.setPasswordHash(PasswordHasher.hash(pw.toCharArray()));
        repo.replace(loginId, u);
        return Result.success();
    }
    /** Removes the account only. Academic records are held separately and are never touched. */
    public boolean delete(String loginId) { return repo.delete(loginId); }

    // ---------------- search / filter ----------------
    public record Filter(String text, Account.Role role, String campus, String department, String programId,
                         YearLevel year, String block, Classification classification, String subjectCode) {
        public static Filter none() { return new Filter("", null, null, null, null, null, null, null, null); }
    }
    public List<Account> search(Filter f) {
        String q = f.text() == null ? "" : f.text().trim().toLowerCase();
        List<Account> out = new ArrayList<>();
        for (Account a : repo.all()) {
            if (a.getRole() == Account.Role.ADMIN) continue;
            if (!q.isEmpty() && !(a.getName().toLowerCase().contains(q) || a.getLoginId().toLowerCase().contains(q) || a.getEmail().toLowerCase().contains(q))) continue;
            if (f.role() != null && a.getRole() != f.role()) continue;
            if (f.campus() != null && !f.campus().equals(a.getCampus())) continue;
            if (f.department() != null && !f.department().equals(a.getDepartment())) continue;
            if (f.programId() != null && !f.programId().equals(a.getProgramId())) continue;
            if (f.year() != null && a.getYear() != f.year()) continue;
            if (f.block() != null && !f.block().equals(a.getBlock())) continue;
            if (f.classification() != null && a.getClassification() != f.classification()) continue;
            if (f.subjectCode() != null) {
                boolean has = a.getRole() == Account.Role.TEACHER ? a.getTeacherSubjects().containsKey(f.subjectCode()) : a.getEnrolled().contains(f.subjectCode());
                if (!has) continue;
            }
            out.add(a);
        }
        return out;
    }
    /** "CCMS Faculty" / "Irregular \u2022 2nd Year \u2022 Block B" as in the design's Details column. */
    public static String details(Account a) {
        if (a.getRole() == Account.Role.TEACHER) return a.getDepartment() + " Faculty";
        String y = a.getYear() == null ? "" : (a.getYear().number == 1 ? "1st" : a.getYear().number == 2 ? "2nd" : a.getYear().number == 3 ? "3rd" : "4th") + " Year";
        String c = a.getClassification() == null ? "" : a.getClassification().name().charAt(0) + a.getClassification().name().substring(1).toLowerCase();
        return c + " \u2022 " + y + " \u2022 Block " + a.getBlock();
    }
}
