package sigma.catalog;

import sigma.model.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The single shared source of subject information for Teacher and Student management.
 * Only programs in {@code allowedPrograms} (CCMS-BSIT by default) may own subjects.
 * Prerequisites reference subject records by canonical code and are stored as a DAG (cycles are rejected).
 */
public class SubjectCatalog {
    public static final String BSIT = "CCMS-BSIT";

    private final Set<String> allowedPrograms;
    private final Map<String, Subject> subjects = new LinkedHashMap<>();
    private final Map<String, Set<String>> prereqs = new HashMap<>(); // subject -> its prerequisites

    public SubjectCatalog(Set<String> allowedPrograms) { this.allowedPrograms = Set.copyOf(allowedPrograms); }
    public SubjectCatalog() { this(Set.of(BSIT)); }

    public boolean isProgramSupported(String programId) { return allowedPrograms.contains(programId); }

    // ---- loading -------------------------------------------------------------------------------
    public static SubjectCatalog loadDefault() {
        SubjectCatalog c = new SubjectCatalog();
        c.loadSubjects(open("/subjects.csv"));
        c.loadPrerequisites(open("/prerequisites.csv"));
        return c;
    }
    private static InputStream open(String res) {
        InputStream in = SubjectCatalog.class.getResourceAsStream(res);
        if (in == null) throw new IllegalStateException("Missing resource " + res);
        return in;
    }
    public void loadSubjects(InputStream in) {
        for (String[] p : rows(in, 6)) {
            addSubject(p[0], p[1], p[2], new AcademicTerm(YearLevel.of(Integer.parseInt(p[3])), Semester.of(Integer.parseInt(p[4]))), p[5].equals("1"));
        }
    }
    public void loadPrerequisites(InputStream in) {
        for (String[] p : rows(in, 2)) addPrerequisite(p[0], p[1]);
    }
    static List<String[]> rows(InputStream in, int cols) {
        List<String[]> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split("\\|", -1);
                if (p.length < cols) throw new IllegalStateException("Bad row: " + line);
                out.add(p);
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return out;
    }

    // ---- mutation (validated) --------------------------------------------------------------------
    public Subject addSubject(String code, String description, String programId, AcademicTerm term, boolean truncated) {
        String canon = SubjectCategory.canonicalize(code).orElseThrow(() -> new ValidationException(
                "Invalid subject code '" + code + "'. Allowed codes: IT, ITELECT, GEC, GE ELEC, PATHFit, NSTP followed by a number."));
        SubjectCategory cat = SubjectCategory.classify(canon).orElseThrow();
        if (description == null || description.isBlank()) throw new ValidationException("Subject description is required.");
        if (term == null) throw new ValidationException("Year level and semester are required.");
        if (!allowedPrograms.contains(programId))
            throw new ValidationException("No subject catalog is available for program '" + programId + "'. Subjects are limited to CCMS \u2013 BSIT.");
        if (subjects.containsKey(canon)) throw new ValidationException("Duplicate subject: " + canon + " already exists.");
        Subject s = new Subject(canon, description.trim(), programId, term, cat, truncated);
        subjects.put(canon, s);
        return s;
    }

    public void addPrerequisite(String subjectCode, String prerequisiteCode) {
        Subject s = require(subjectCode), p = require(prerequisiteCode);
        if (s.code().equals(p.code())) throw new ValidationException("A subject cannot be its own prerequisite (" + s.code() + ").");
        if (!s.programId().equals(p.programId())) throw new ValidationException("Prerequisite " + p.code() + " belongs to a different program than " + s.code() + ".");
        if (reaches(p.code(), s.code()))
            throw new ValidationException("Circular prerequisite rejected: " + p.code() + " already depends (directly or indirectly) on " + s.code() + ".");
        prereqs.computeIfAbsent(s.code(), k -> new LinkedHashSet<>()).add(p.code());
    }
    public void removePrerequisite(String subjectCode, String prerequisiteCode) {
        Set<String> set = prereqs.get(norm(subjectCode));
        if (set != null) set.remove(norm(prerequisiteCode));
    }
    /** true if 'from' depends on 'target' through prerequisite links. */
    private boolean reaches(String from, String target) {
        Deque<String> stack = new ArrayDeque<>(List.of(from)); Set<String> seen = new HashSet<>();
        while (!stack.isEmpty()) {
            String c = stack.pop();
            if (c.equals(target)) return true;
            if (seen.add(c)) stack.addAll(prereqs.getOrDefault(c, Set.of()));
        }
        return false;
    }

    // ---- queries ---------------------------------------------------------------------------------
    private static String norm(String code) { return SubjectCategory.canonicalize(code).orElse(code == null ? "" : code.trim()); }
    private Subject require(String code) {
        Subject s = subjects.get(norm(code));
        if (s == null) throw new ValidationException("Unknown subject: " + code);
        return s;
    }
    public Optional<Subject> find(String code) { return Optional.ofNullable(subjects.get(norm(code))); }
    public List<Subject> all() { return List.copyOf(subjects.values()); }
    public List<Subject> prerequisitesOf(String code) {
        return prereqs.getOrDefault(norm(code), Set.of()).stream().map(subjects::get).collect(Collectors.toList());
    }
    public List<Subject> forTerm(String programId, AcademicTerm term) {
        return subjects.values().stream().filter(s -> s.programId().equals(programId) && s.term().equals(term)).collect(Collectors.toList());
    }
    /** First Year-First Semester through {@code standing}, nothing later. */
    public List<Subject> upTo(String programId, AcademicTerm standing) {
        return subjects.values().stream().filter(s -> s.programId().equals(programId) && s.term().isWithin(standing))
                .sorted(Comparator.comparing(Subject::term)).collect(Collectors.toList());
    }
    /** Dynamic teacher-assignment filtering. Any filter may be null = All. */
    public List<Subject> forAssignment(String programId, Field field, YearLevel y, Semester sem, SubjectCategory cat) {
        return subjects.values().stream().filter(s -> s.programId().equals(programId) && s.field() == field
                && (y == null || s.term().year() == y) && (sem == null || s.term().semester() == sem)
                && (cat == null || s.category() == cat)).collect(Collectors.toList());
    }
}
