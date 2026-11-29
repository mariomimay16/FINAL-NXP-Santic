package sigma;

import sigma.catalog.SubjectCatalog;
import sigma.model.*;
import sigma.service.*;
import java.util.*;

public class Demo {
    static AcademicTerm t(int y, int s) { return new AcademicTerm(YearLevel.of(y), Semester.of(s)); }
    public static void main(String[] a) {
        SubjectCatalog cat = SubjectCatalog.loadDefault();
        EnrollmentService svc = new EnrollmentService(cat);

        System.out.println("=== 1. TEACHER: assigning subjects (Major / Minor validation) ===");
        TeacherAssignmentDraft d = new TeacherAssignmentDraft(cat, "CCMS-BSIT");
        System.out.println("Start: " + d.summary());
        String[][] tries = {{"MAJOR","IT-101"},{"MAJOR","ITELECT 001"},{"MINOR","GEC1"},{"MINOR","IT-101"},{"MAJOR","GEC1"},{"MINOR","PATHFit 1"}};
        for (String[] x : tries) {
            Result r = d.add(Field.valueOf(x[0]), x[1]);
            System.out.println(x[0] + " -> " + x[1] + " : " + (r.ok() ? "ACCEPTED" : "REJECTED\n     " + r.message()));
        }
        System.out.println("List kept: " + d.summary());

        System.out.println("\n=== 2. REGULAR student: BSIT, First Year, First Semester ===");
        cat.forTerm("CCMS-BSIT", t(1,1)).forEach(s -> System.out.println("  [auto] " + s.display()));
        Result manual = svc.resolve(Classification.REGULAR, "CCMS-BSIT", t(1,1), List.of(), List.of("IT-100")).result();
        System.out.println("Try manual edit -> " + manual.message());

        System.out.println("\n=== 3. IRREGULAR student: BSIT, Second Year, First Semester ===");
        svc.evaluateGrouped("CCMS-BSIT", t(2,1), List.of(), List.of()).forEach((term, list) -> {
            System.out.println("  " + term + "  (" + list.size() + " subjects)");
        });
        System.out.println("  Second Year - Second Semester and later: NOT retrieved");
        System.out.println("Try IT-109 (2nd yr 2nd sem) -> " + svc.validateIrregular("CCMS-BSIT", t(2,1), List.of(), List.of("IT-109")).message());

        System.out.println("\n=== 4. LOCKING (demo-only prerequisites: IT-101 -> IT-102, IT-103) ===");
        SubjectCatalog pc = SubjectCatalog.loadDefault();
        pc.addPrerequisite("IT-102", "IT-101"); pc.addPrerequisite("IT-103", "IT-101");
        EnrollmentService ps = new EnrollmentService(pc);
        for (String label : List.of("No grades yet", "IT-101 FAILED", "IT-101 PASSED")) {
            List<AcademicRecord> recs = label.equals("No grades yet") ? List.of()
                : List.of(new AcademicRecord("26-0001", "IT-101", label.endsWith("PASSED") ? CompletionStatus.PASSED : CompletionStatus.FAILED, null));
            System.out.println("-- " + label);
            ps.evaluate("CCMS-BSIT", t(1,2), recs, List.of("IT-101")).stream()
              .filter(s -> List.of("IT-101","IT-102","IT-103","IT-104").contains(s.subject().code()))
              .forEach(s -> System.out.printf("   %-8s %-18s %s%n", s.subject().code(), s.state(), s.state()==SubjectState.State.LOCKED ? s.message() : ""));
        }
    }
}
