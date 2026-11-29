package sigma.model;

import java.util.*;

/** One account row (teacher or student). Password is only ever stored as a PBKDF2 hash. */
public class Account {
    public enum Role { ADMIN, TEACHER, STUDENT }

    private Role role;
    private String name = "", loginId = "", email = "", passwordHash = "";
    private String campus = "", department = "", programId = "", rank = "", block = "";
    private YearLevel year; private Semester semester; private Classification classification;
    private final LinkedHashMap<String, Field> teacherSubjects = new LinkedHashMap<>(); // code -> Major/Minor
    private final List<String> enrolled = new ArrayList<>();

    public Account(Role role) { this.role = role; }

    public Role getRole() { return role; }
    public String getName() { return name; }                 public void setName(String v) { name = v; }
    public String getLoginId() { return loginId; }           public void setLoginId(String v) { loginId = v; }
    public String getEmail() { return email; }               public void setEmail(String v) { email = v; }
    public String getPasswordHash() { return passwordHash; } public void setPasswordHash(String v) { passwordHash = v; }
    public String getCampus() { return campus; }             public void setCampus(String v) { campus = v; }
    public String getDepartment() { return department; }     public void setDepartment(String v) { department = v; }
    public String getProgramId() { return programId; }       public void setProgramId(String v) { programId = v; }
    public String getRank() { return rank; }                 public void setRank(String v) { rank = v; }
    public String getBlock() { return block; }               public void setBlock(String v) { block = v; }
    public YearLevel getYear() { return year; }              public void setYear(YearLevel v) { year = v; }
    public Semester getSemester() { return semester; }       public void setSemester(Semester v) { semester = v; }
    public Classification getClassification() { return classification; } public void setClassification(Classification v) { classification = v; }
    public Map<String, Field> getTeacherSubjects() { return teacherSubjects; }
    public List<String> getEnrolled() { return enrolled; }

    public AcademicTerm standing() { return (year == null || semester == null) ? null : new AcademicTerm(year, semester); }

    public Account copy() {
        Account a = new Account(role);
        a.name = name; a.loginId = loginId; a.email = email; a.passwordHash = passwordHash; a.campus = campus;
        a.department = department; a.programId = programId; a.rank = rank; a.block = block; a.year = year;
        a.semester = semester; a.classification = classification;
        a.teacherSubjects.putAll(teacherSubjects); a.enrolled.addAll(enrolled);
        return a;
    }
}
