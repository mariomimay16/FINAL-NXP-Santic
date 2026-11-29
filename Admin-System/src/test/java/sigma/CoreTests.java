package sigma;

import sigma.catalog.*;
import sigma.institution.Institution;
import sigma.model.*;
import sigma.security.PasswordHasher;
import sigma.service.*;

import java.io.ByteArrayInputStream;
import java.util.*;

public class CoreTests {
    static int pass = 0, fail = 0;
    static void check(String name, boolean ok) { if (ok) pass++; else { fail++; System.out.println("FAIL: " + name); } }
    static AcademicTerm t(int y, int s) { return new AcademicTerm(YearLevel.of(y), Semester.of(s)); }
    static AcademicRecord rec(String code, CompletionStatus st) { return new AcademicRecord("26-0001", code, st, null); }
    static boolean throwsValidation(Runnable r) { try { r.run(); return false; } catch (ValidationException e) { return true; } }
    static List<String> codes(Collection<Subject> l) { return l.stream().map(Subject::code).toList(); }

    public static void main(String[] a) {
        SubjectCatalog cat = SubjectCatalog.loadDefault();
        Institution inst = Institution.loadDefault();
        EnrollmentService svc = new EnrollmentService(cat);

        // ---- catalog transcribed from the design ----
        check("catalog size 51 (7+8+8+8+7+6+6+1 per design)", cat.all().size() == 51);
        check("1Y1S = 7 subjects", cat.forTerm("CCMS-BSIT", t(1,1)).size() == 7);
        check("1Y2S = 8 subjects", cat.forTerm("CCMS-BSIT", t(1,2)).size() == 8);
        check("4Y2S = only IT-128", codes(cat.forTerm("CCMS-BSIT", t(4,2))).equals(List.of("IT-128")));
        check("no prerequisite shipped (none shown in design)", cat.all().stream().allMatch(s -> cat.prerequisitesOf(s.code()).isEmpty()));
        check("truncated names flagged", cat.find("IT-105").get().descriptionTruncated() && !cat.find("IT-106").get().descriptionTruncated());
        check("code lookup tolerant (it101, IT101, GE ELEC 7)", cat.find("it101").isPresent() && cat.find("IT101").isPresent() && cat.find("ge elec 7").isPresent() && cat.find("pathfit 2").isPresent());
        check("ITELECT classified before IT", SubjectCategory.classify("ITELECT 001").get() == SubjectCategory.ITELECT);
        check("every catalog subject has a major/minor field", cat.all().stream().allMatch(s -> s.field() != null));

        // ---- institution ----
        check("6 campuses", inst.campuses().size() == 6);
        check("Main -> CAS,CBPA,COENG,CCMS", inst.departmentsOf("Main Campus").equals(List.of("CAS","CBPA","COENG","CCMS")));
        check("Labo -> CANR only", inst.departmentsOf("Labo Campus").equals(List.of("CANR")));
        check("campus->dept dependency: CCMS not under Labo", !inst.isValidSelection("Labo Campus", "CCMS", "CCMS-BSIT"));
        check("Main/CCMS/BSIT valid", inst.isValidSelection("Main Campus", "CCMS", "CCMS-BSIT"));
        check("BSIT not valid under CAS", !inst.isValidSelection("Main Campus", "CAS", "CCMS-BSIT"));
        check("Abano Campus -> COED", inst.departmentsOf("Abano Campus").equals(List.of("COED")));
        check("every campus now has a department", inst.campusesWithoutDepartments().isEmpty());
        check("Mercedes->CFAST, JosePanganiban->COTT, Entienza->ENTIENZA", inst.departmentsOf("Mercedes Campus").equals(List.of("CFAST"))
                && inst.departmentsOf("Jose Panganiban Campus").equals(List.of("COTT")) && inst.departmentsOf("Entienza Campus").equals(List.of("ENTIENZA")));
        check("COED valid only under Abano", inst.isValidSelection("Abano Campus", "COED", "COED-PE") && !inst.isValidSelection("Main Campus", "COED", "COED-PE"));
        check("department full names", inst.departmentFullName("CCMS").get().equals("College of Computing and Multimedia Studies")
                && inst.departmentFullName("CAS").get().equals("College of Arts and Science")
                && inst.departmentFullName("CFAST").get().equals("College of Fisheries, Aquatic Sciences, & Technology"));
        check("CCMS programs = BSIT + BSIS (full names)", inst.programsOf("CCMS").stream().map(Institution.Program::label).toList()
                .equals(List.of("Bachelor of Science in Information Technology", "Bachelor of Science in Information Systems")));
        check("BSIT id keeps its full name", inst.program("CCMS-BSIT").get().label().equals("Bachelor of Science in Information Technology"));
        check("CAS has 7 programs", inst.programsOf("CAS").size() == 7);
        check("CBPA: 5 programs + 4 BSBA majors = 9", inst.programsOf("CBPA").size() == 9);
        check("BSBA major shown as one full name", inst.program("CBPA-BA-ECON").get().label().equals("Bachelor of Science in Business Administration Major in Business Economics"));
        check("COED: 5 secondary majors + 3 others = 8", inst.programsOf("COED").size() == 8);
        check("Secondary Ed major full name", inst.program("COED-SEC-ENGLISH").get().label().equals("Bachelor of Secondary Education Major in English"));
        check("Agriculture major full name", inst.program("CANR-AGRI-ANIMAL").get().label().equals("Bachelor of Science in Agriculture Major in Animal Science"));
        check("COTT: 4 TVTE + 4 Industrial Tech majors = 8", inst.programsOf("COTT").size() == 8);
        check("TVTE / IndTech major names", inst.program("COTT-TV-FOOD").get().label().equals("Bachelor of Technical-Vocational Teacher Education Major in Food and Service Management")
                && inst.program("COTT-IT-COMP").get().label().equals("Bachelor of Science in Industrial Technology Major in Computer Technology"));
        check("Entienza: 2 secondary majors + elementary + entrepreneurship", inst.programsOf("ENTIENZA").size() == 4);
        check("CFAST fisheries / CANR 5 entries", inst.programsOf("CFAST").size() == 1 && inst.programsOf("CANR").size() == 5);
        check("no program label is truncated or has dots", inst.allDepartments().stream().flatMap(d -> inst.programsOf(d).stream()).noneMatch(p -> p.label().contains("..")));
        check("a program belongs to exactly one department", inst.allDepartments().stream().flatMap(d -> inst.programsOf(d).stream()).map(Institution.Program::id).distinct().count()
                == inst.allDepartments().stream().mapToLong(d -> inst.programsOf(d).size()).sum());

        // ---- teacher validation ----
        TeacherAssignmentDraft d = new TeacherAssignmentDraft(cat, "CCMS-BSIT");
        check("empty state text", d.summary().equals("No Assigned Subjects"));
        check("Major -> IT101 ok", d.add(Field.MAJOR, "IT101").ok());
        check("Major -> ITELECT 001 ok", d.add(Field.MAJOR, "ITELECT 001").ok());
        check("Minor -> GEC1 ok", d.add(Field.MINOR, "GEC1").ok());
        check("Minor -> PATHFit 1 ok", d.add(Field.MINOR, "PATHFit 1").ok());
        Result r1 = d.add(Field.MINOR, "IT101");
        check("Minor -> IT101 rejected", !r1.ok());
        check("message names correct category", r1.message().equals("Invalid Subject Assignment: IT-101 belongs to Major Subjects. Please select a valid Minor Subject (GEC, GE ELEC, PATHFit, or NSTP)."));
        check("Minor -> ITELECT101 rejected", !d.add(Field.MINOR, "ITELECT 001").ok());
        Result r2 = d.add(Field.MAJOR, "GEC1");
        check("Major -> GEC101 rejected w/ Minor explanation", !r2.ok() && r2.message().contains("belongs to Minor Subjects") && r2.message().contains("IT or ITELECT"));
        check("Major -> PATHFit rejected", !d.add(Field.MAJOR, "PATHFit 1").ok());
        check("rejections preserved valid entries", d.allCodes().equals(List.of("IT-101","ITELECT 001","GEC1","PATHFit 1")));
        check("duplicate assignment rejected", !d.add(Field.MAJOR, "IT-101").ok());
        check("remove works", d.remove("GEC1") && !d.allCodes().contains("GEC1"));
        check("other program gets no assignments", !new TeacherAssignmentDraft(cat, "CCMS-BSIS").add(Field.MAJOR, "IT-101").ok());
        check("Major filter shows only IT/ITELECT", cat.forAssignment("CCMS-BSIT", Field.MAJOR, null, null, null).stream().allMatch(s -> s.category()==SubjectCategory.IT || s.category()==SubjectCategory.ITELECT));
        check("Minor filter shows only GEC/GE ELEC/PATHFit/NSTP", cat.forAssignment("CCMS-BSIT", Field.MINOR, null, null, null).stream().noneMatch(s -> s.category()==SubjectCategory.IT || s.category()==SubjectCategory.ITELECT));
        check("Minor + 1st yr + 1st sem + PATHFit filter", codes(cat.forAssignment("CCMS-BSIT", Field.MINOR, YearLevel.FIRST, Semester.FIRST, SubjectCategory.PATHFIT)).equals(List.of("PATHFit 1")));
        check("design example: Furio's 8 subjects are all Major & valid", new TeacherAssignmentDraft(cat,"CCMS-BSIT") != null &&
                List.of("IT-101","IT-102","IT-108","IT-109","IT-115","IT-118","IT-120","IT-124").stream().allMatch(c -> new TeacherAssignmentDraft(cat,"CCMS-BSIT").add(Field.MAJOR, c).ok()));
        check("unknown subject rejected", !new TeacherAssignmentDraft(cat,"CCMS-BSIT").add(Field.MAJOR, "IT-999").ok());

        // ---- catalog mutation rules ----
        check("duplicate subject rejected", throwsValidation(() -> cat.addSubject("it-100", "X", "CCMS-BSIT", t(1,1), false)));
        check("bad code prefix rejected", throwsValidation(() -> cat.addSubject("MATH-101", "X", "CCMS-BSIT", t(1,1), false)));
        check("non-BSIT program rejected", throwsValidation(() -> cat.addSubject("IT-200", "X", "CCMS-BSIS", t(1,1), false)));
        SubjectCatalog scratch = SubjectCatalog.loadDefault();
        scratch.addSubject("IT-200", "New Subject", "CCMS-BSIT", t(2,1), false);
        check("new subject appears in assignment + range lists", scratch.forAssignment("CCMS-BSIT", Field.MAJOR, YearLevel.SECOND, Semester.FIRST, null).stream().anyMatch(s -> s.code().equals("IT-200")));

        // ---- regular students ----
        check("regular BSIT 1Y1S = catalog 1Y1S", codes(svc.regularSubjects("CCMS-BSIT", t(1,1))).equals(codes(cat.forTerm("CCMS-BSIT", t(1,1)))));
        check("regular non-BSIT gets nothing", svc.regularSubjects("CCMS-BSIS", t(1,1)).isEmpty());
        check("regular: manual deviation rejected", !svc.resolve(Classification.REGULAR, "CCMS-BSIT", t(1,1), List.of(), List.of("IT-100")).result().ok());
        check("regular: derived list ignores caller", svc.resolve(Classification.REGULAR, "CCMS-BSIT", t(1,1), List.of(), List.of()).subjects().size() == 7);
        check("regular: changing semester recalculates", codes(svc.resolve(Classification.REGULAR, "CCMS-BSIT", t(1,2), List.of(), List.of()).subjects()).contains("IT-102"));
        check("regular: matching auto-list accepted", svc.resolve(Classification.REGULAR, "CCMS-BSIT", t(1,1), List.of(), codes(cat.forTerm("CCMS-BSIT", t(1,1)))).result().ok());

        // ---- irregular: range ----
        List<SubjectState> r21 = svc.evaluate("CCMS-BSIT", t(2,1), List.of(), List.of());
        Set<AcademicTerm> terms = new TreeSet<>(); r21.forEach(s -> terms.add(s.subject().term()));
        check("2Y1S range = 1Y1S,1Y2S,2Y1S exactly", terms.equals(new TreeSet<>(List.of(t(1,1), t(1,2), t(2,1)))));
        check("2Y2S/3Y/4Y inaccessible at 2Y1S", r21.stream().noneMatch(s -> s.subject().term().index() > t(2,1).index()));
        check("1Y1S standing -> only 1Y1S", svc.evaluate("CCMS-BSIT", t(1,1), List.of(), List.of()).stream().allMatch(s -> s.subject().term().equals(t(1,1))));
        check("4Y2S standing -> whole catalog", svc.evaluate("CCMS-BSIT", t(4,2), List.of(), List.of()).size() == 51);
        check("grouped by term in order", new ArrayList<>(svc.evaluateGrouped("CCMS-BSIT", t(2,1), List.of(), List.of()).keySet()).equals(List.of(t(1,1), t(1,2), t(2,1))));
        check("no prereqs -> all selectable, none auto-enrolled", r21.stream().allMatch(SubjectState::selectable));
        check("non-BSIT irregular sees nothing", svc.evaluate("CCMS-BSIS", t(2,1), List.of(), List.of()).isEmpty());
        check("future semester enrollment rejected", !svc.validateIrregular("CCMS-BSIT", t(2,1), List.of(), List.of("IT-109")).ok());
        check("previous-semester subject allowed", svc.validateIrregular("CCMS-BSIT", t(2,1), List.of(), List.of("IT-102","IT-106")).ok());
        check("duplicate selection rejected", !svc.validateIrregular("CCMS-BSIT", t(2,1), List.of(), List.of("IT-101","it101")).ok());
        check("design example Jansen (2nd yr irregular): IT-101,GEC5,GEC6,GEC7 valid", svc.validateIrregular("CCMS-BSIT", t(2,1), List.of(), List.of("IT-101","GEC5","GEC6","GEC7")).ok());

        // ---- irregular: prerequisites (TEST-ONLY fixture; none are shipped) ----
        SubjectCatalog pc = SubjectCatalog.loadDefault();
        pc.addPrerequisite("IT-102", "IT-101");
        pc.addPrerequisite("IT-103", "IT-101");
        pc.addPrerequisite("IT-120", "IT-115");
        pc.addPrerequisite("IT-120", "IT-102");           // multiple prerequisites
        EnrollmentService ps = new EnrollmentService(pc);
        Map<String, SubjectState.State> st = new HashMap<>();
        ps.evaluate("CCMS-BSIT", t(1,2), List.of(), List.of()).forEach(s -> st.put(s.subject().code(), s.state()));
        check("IT-101 selectable (prereq stays selectable)", st.get("IT-101") == SubjectState.State.SELECTABLE);
        check("IT-102 locked", st.get("IT-102") == SubjectState.State.LOCKED);
        check("IT-103 locked", st.get("IT-103") == SubjectState.State.LOCKED);
        check("IT-104 (no prereq) selectable", st.get("IT-104") == SubjectState.State.SELECTABLE);
        Result lockedTry = ps.validateIrregular("CCMS-BSIT", t(1,2), List.of(), List.of("IT-102"));
        check("locked subject rejected in business logic", !lockedTry.ok() && lockedTry.message().contains("IT-101"));
        check("rejection names the prerequisite", lockedTry.message().contains("Computing Programming 1"));
        // enrolling IT-101 must NOT unlock IT-102
        Map<String, SubjectState.State> st2 = new HashMap<>();
        ps.evaluate("CCMS-BSIT", t(1,2), List.of(), List.of("IT-101")).forEach(s -> st2.put(s.subject().code(), s.state()));
        check("enrolled IT-101 shown ENROLLED", st2.get("IT-101") == SubjectState.State.ENROLLED);
        check("enrolling prerequisite does not unlock dependent", st2.get("IT-102") == SubjectState.State.LOCKED);
        check("selecting IT-101 + IT-102 together rejected", !ps.validateIrregular("CCMS-BSIT", t(1,2), List.of(), List.of("IT-101","IT-102")).ok());
        // records that do not satisfy
        for (CompletionStatus bad : List.of(CompletionStatus.FAILED, CompletionStatus.INCOMPLETE, CompletionStatus.IN_PROGRESS))
            check("record " + bad + " does not unlock", !ps.validateIrregular("CCMS-BSIT", t(1,2), List.of(rec("IT-101", bad)), List.of("IT-102")).ok());
        // passing unlocks
        List<AcademicRecord> passed101 = List.of(rec("IT-101", CompletionStatus.PASSED));
        check("PASSED IT-101 unlocks IT-102 and IT-103", ps.validateIrregular("CCMS-BSIT", t(1,2), passed101, List.of("IT-102","IT-103")).ok());
        Map<String, SubjectState.State> st3 = new HashMap<>();
        ps.evaluate("CCMS-BSIT", t(1,2), passed101, List.of()).forEach(s -> st3.put(s.subject().code(), s.state()));
        check("passed subject shown COMPLETED, dependents SELECTABLE", st3.get("IT-101") == SubjectState.State.COMPLETED && st3.get("IT-102") == SubjectState.State.SELECTABLE);
        check("passed subject cannot be re-enrolled", !ps.validateIrregular("CCMS-BSIT", t(1,2), passed101, List.of("IT-101")).ok());
        // multi-prerequisite
        List<AcademicRecord> onlyOne = List.of(rec("IT-115", CompletionStatus.PASSED));
        check("IT-120 locked with only one of two prereqs", !ps.validateIrregular("CCMS-BSIT", t(3,2), onlyOne, List.of("IT-120")).ok());
        check("IT-120 message lists the missing one only", ps.validateIrregular("CCMS-BSIT", t(3,2), onlyOne, List.of("IT-120")).message().contains("IT-102") && !ps.validateIrregular("CCMS-BSIT", t(3,2), onlyOne, List.of("IT-120")).message().contains("IT-115 ("));
        check("IT-120 unlocked when both passed", ps.validateIrregular("CCMS-BSIT", t(3,2), List.of(rec("IT-115", CompletionStatus.PASSED), rec("IT-102", CompletionStatus.PASSED)), List.of("IT-120")).ok());
        // single entry point
        EnrollmentService.Resolved rv = ps.resolve(Classification.IRREGULAR, "CCMS-BSIT", t(1,2), List.of(), List.of("IT-102"));
        check("resolve() rejects locked subject and returns nothing to save", !rv.result().ok() && rv.subjects().isEmpty());
        check("resolve() accepts eligible mix", ps.resolve(Classification.IRREGULAR, "CCMS-BSIT", t(1,2), List.of(), List.of("IT-101","IT-104","GEC4")).result().ok());
        // revalidation: record later changes; existing enrollment kept and flagged, not deleted
        check("revalidation flags (does not delete) newly invalid enrollment", ps.needingReview("CCMS-BSIT", t(1,2), List.of(), List.of("IT-102")).size() == 1
                && ps.needingReview("CCMS-BSIT", t(1,2), passed101, List.of("IT-102")).isEmpty());
        // prerequisite integrity
        check("cycle rejected", throwsValidation(() -> pc.addPrerequisite("IT-101", "IT-102")));
        check("indirect cycle rejected", throwsValidation(() -> { pc.addPrerequisite("IT-104", "IT-102"); pc.addPrerequisite("IT-101", "IT-104"); }));
        check("self prerequisite rejected", throwsValidation(() -> pc.addPrerequisite("IT-101", "IT-101")));
        check("unknown prerequisite rejected", throwsValidation(() -> pc.addPrerequisite("IT-101", "IT-999")));
        check("shipped catalog unaffected by test fixtures", cat.prerequisitesOf("IT-102").isEmpty());

        // ---- password ----
        String h = PasswordHasher.hash("mario1111".toCharArray());
        check("password verifies", PasswordHasher.verify("mario1111".toCharArray(), h));
        check("wrong password fails", !PasswordHasher.verify("mario1112".toCharArray(), h));
        check("hash is salted (same pw, different hash)", !h.equals(PasswordHasher.hash("mario1111".toCharArray())));
        check("plaintext not stored", !h.contains("mario1111"));
        check("change-password: mismatch rejected", PasswordHasher.validateNewPassword("a", "b").isPresent());
        check("change-password: blank rejected", PasswordHasher.validateNewPassword("  ", "  ").isPresent());
        check("change-password: ok", PasswordHasher.validateNewPassword("x1", "x1").isEmpty());

        System.out.println("passed=" + pass + " failed=" + fail);
        System.exit(fail == 0 ? 0 : 1);
    }
}
