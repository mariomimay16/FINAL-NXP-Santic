package sigma;

import sigma.catalog.SubjectCatalog;
import sigma.institution.Institution;
import sigma.model.*;
import sigma.model.Account.Role;
import sigma.security.PasswordHasher;
import sigma.service.*;

import java.nio.file.*;
import java.util.*;

public class AccountTests {
    static int pass, fail;
    static void check(String n, boolean ok) { if (ok) pass++; else { fail++; System.out.println("FAIL: " + n); } }

    static Account teacher(String id, String email) {
        Account t = new Account(Role.TEACHER);
        t.setName("Mario A. Mimay"); t.setLoginId(id); t.setEmail(email); t.setRank("Instructor I");
        t.setCampus("Main Campus"); t.setDepartment("CCMS"); t.setProgramId("CCMS-BSIT");
        return t;
    }
    static Account student(String id, String email, Classification c, int y, int s) {
        Account a = new Account(Role.STUDENT);
        a.setName("Student " + id); a.setLoginId(id); a.setEmail(email); a.setCampus("Main Campus"); a.setDepartment("CCMS");
        a.setProgramId("CCMS-BSIT"); a.setClassification(c); a.setYear(YearLevel.of(y)); a.setSemester(Semester.of(s)); a.setBlock("B");
        return a;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("sigma-test"); Path file = dir.resolve("accounts.tsv");
        SubjectCatalog cat = SubjectCatalog.loadDefault(); Institution inst = Institution.loadDefault();
        AccountService svc = new AccountService(cat, inst, new AccountRepository(file), id -> List.of());

        // teacher create
        Account t = teacher("12323", "mariomimay22@gmail.com");
        t.getTeacherSubjects().put("IT-101", Field.MAJOR); t.getTeacherSubjects().put("GEC1", Field.MINOR);
        check("teacher created", svc.saveTeacher(null, t, "mario1111").ok());
        check("password stored hashed", !new AccountRepository(file).findByLoginId("12323").get().getPasswordHash().contains("mario1111")
                && PasswordHasher.verify("mario1111".toCharArray(), svc.all().get(0).getPasswordHash()));
        // invalid category rejected, nothing saved
        Account bad = teacher("99999", "bad@x.com"); bad.getTeacherSubjects().put("IT-101", Field.MINOR);
        Result rb = svc.saveTeacher(null, bad, "pw");
        check("Minor->IT-101 rejected with message", !rb.ok() && rb.message().contains("belongs to Major Subjects"));
        check("rejected teacher not saved", svc.all().size() == 1);
        Account bad2 = teacher("99998", "bad2@x.com"); bad2.getTeacherSubjects().put("GEC1", Field.MAJOR);
        check("Major->GEC1 rejected", !svc.saveTeacher(null, bad2, "pw").ok());
        // validation
        check("duplicate faculty ID rejected", !svc.saveTeacher(null, teacher("12323", "other@x.com"), "pw").ok());
        check("duplicate email rejected", !svc.saveTeacher(null, teacher("55555", "MARIOMIMAY22@gmail.com"), "pw").ok());
        check("missing password rejected on create", !svc.saveTeacher(null, teacher("55556", "a@b.com"), "").ok());
        check("bad email rejected", !svc.saveTeacher(null, teacher("55557", "not-an-email"), "pw").ok());
        Account wrongDept = teacher("55558", "w@x.com"); wrongDept.setCampus("Labo Campus");
        check("campus/department mismatch rejected", !svc.saveTeacher(null, wrongDept, "pw").ok());
        Account other = teacher("44444", "cas@x.com"); other.setDepartment("CAS"); other.setProgramId("CAS-BIOLOGY");
        check("teacher in non-BSIT program OK with no subjects", svc.saveTeacher(null, other, "pw").ok());
        Account other2 = teacher("44445", "cas2@x.com"); other2.setDepartment("CAS"); other2.setProgramId("CAS-BIOLOGY"); other2.getTeacherSubjects().put("IT-101", Field.MAJOR);
        check("subjects outside CCMS-BSIT rejected", !svc.saveTeacher(null, other2, "pw").ok());
        // edit teacher (no password change through edit)
        Account edit = svc.all().get(0).copy(); edit.setRank("Instructor III"); edit.getTeacherSubjects().put("IT-102", Field.MAJOR);
        check("edit teacher ok", svc.saveTeacher("12323", edit, null).ok());
        check("edit preserved password", PasswordHasher.verify("mario1111".toCharArray(), svc.all().get(0).getPasswordHash()));
        check("edit saved rank + subject", svc.all().get(0).getRank().equals("Instructor III") && svc.all().get(0).getTeacherSubjects().containsKey("IT-102"));
        check("change password mismatch rejected", !svc.changePassword("12323", "a", "b").ok());
        check("change password ok", svc.changePassword("12323", "newpass1", "newpass1").ok() && PasswordHasher.verify("newpass1".toCharArray(), svc.all().get(0).getPasswordHash()));

        // students
        Account reg = student("26-1072", "wayne@x.com", Classification.REGULAR, 1, 1);
        check("regular created", svc.saveStudent(null, reg, "pw", List.of()).ok());
        Account savedReg = svc.search(new AccountService.Filter("26-1072", null, null, null, null, null, null, null, null)).get(0);
        check("regular got 7 automatic subjects", savedReg.getEnrolled().size() == 7 && savedReg.getEnrolled().contains("IT-100"));
        Account regEdit = savedReg.copy(); regEdit.setSemester(Semester.SECOND);
        check("regular edit recalculates", svc.saveStudent("26-1072", regEdit, null, List.of()).ok() && svc.search(new AccountService.Filter("26-1072", null,null,null,null,null,null,null,null)).get(0).getEnrolled().contains("IT-102"));
        check("regular manual subjects rejected", !svc.saveStudent(null, student("26-2000", "r2@x.com", Classification.REGULAR, 1, 1), "pw", List.of("IT-100")).ok());
        Account irr = student("26-1070", "jansen@x.com", Classification.IRREGULAR, 2, 1);
        check("irregular created with chosen subjects", svc.saveStudent(null, irr, "pw", List.of("IT-101", "GEC5", "GEC6", "GEC7")).ok());
        check("irregular enrolled = chosen only", svc.all().stream().filter(a -> a.getLoginId().equals("26-1070")).findFirst().get().getEnrolled().equals(List.of("IT-101", "GEC5", "GEC6", "GEC7")));
        check("irregular future subject rejected", !svc.saveStudent(null, student("26-3000", "i3@x.com", Classification.IRREGULAR, 2, 1), "pw", List.of("IT-109")).ok());
        check("irregular duplicate rejected", !svc.saveStudent(null, student("26-3001", "i4@x.com", Classification.IRREGULAR, 2, 1), "pw", List.of("IT-101", "IT-101")).ok());
        check("student missing block rejected", !svc.saveStudent(null, new Account(Role.STUDENT), "pw", List.of()).ok());
        Account nonBsit = student("26-4000", "n@x.com", Classification.REGULAR, 1, 1); nonBsit.setDepartment("CAS"); nonBsit.setProgramId("CAS-BIOLOGY");
        check("non-BSIT student saved with no subjects", svc.saveStudent(null, nonBsit, "pw", List.of()).ok() && svc.search(new AccountService.Filter("26-4000", null,null,null,null,null,null,null,null)).get(0).getEnrolled().isEmpty());

        // search / filter
        check("search by name", svc.search(new AccountService.Filter("student 26-1070", null, null, null, null, null, null, null, null)).size() == 1);
        check("search by email", svc.search(new AccountService.Filter("mariomimay22", null, null, null, null, null, null, null, null)).size() == 1);
        check("filter role Teacher = 2", svc.search(new AccountService.Filter("", Role.TEACHER, null, null, null, null, null, null, null)).size() == 2);
        check("filter irregular students", svc.search(new AccountService.Filter("", Role.STUDENT, null, null, null, null, null, Classification.IRREGULAR, null)).size() == 1);
        check("filter by assigned subject IT-102", svc.search(new AccountService.Filter("", Role.TEACHER, null, null, null, null, null, null, "IT-102")).size() == 1);
        check("filter by enrolled subject GEC6", svc.search(new AccountService.Filter("", Role.STUDENT, null, null, null, null, null, null, "GEC6")).size() == 1);
        check("filter year level 2nd", svc.search(new AccountService.Filter("", Role.STUDENT, null, null, null, YearLevel.SECOND, null, null, null)).size() == 1);
        check("details text (design format)", AccountService.details(svc.search(new AccountService.Filter("26-1070", null,null,null,null,null,null,null,null)).get(0)).equals("Irregular \u2022 2nd Year \u2022 Block B")
                && AccountService.details(svc.all().get(0)).equals("CCMS Faculty"));

        // persistence across restart
        AccountService svc2 = new AccountService(cat, inst, new AccountRepository(file), id -> List.of());
        check("data persists after restart", svc2.all().size() == svc.all().size() && svc2.all().get(0).getTeacherSubjects().containsKey("IT-102"));
        check("student fields persist", svc2.all().stream().anyMatch(a -> a.getLoginId().equals("26-1070") && a.getYear() == YearLevel.SECOND && a.getBlock().equals("B") && a.getClassification() == Classification.IRREGULAR));
        // delete
        int before = svc2.all().size();
        check("delete removes account only", svc2.delete("12323") && svc2.all().size() == before - 1 && !svc2.delete("12323"));
        check("delete persisted", new AccountRepository(file).findByLoginId("12323").isEmpty());
        System.out.println("passed=" + pass + " failed=" + fail);
        System.exit(fail == 0 ? 0 : 1);
    }
}
