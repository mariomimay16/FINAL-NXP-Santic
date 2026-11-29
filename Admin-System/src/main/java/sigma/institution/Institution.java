package sigma.institution;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/** Campus -> Department -> Program hierarchy. Program labels are the full official names. */
public class Institution {
    public record Program(String id, String department, String label) {}

    private final List<String> campuses = new ArrayList<>();
    private final Map<String, Set<String>> campusDepts = new LinkedHashMap<>();
    private final Map<String, String> deptFullName = new LinkedHashMap<>();
    private final Map<String, Program> programs = new LinkedHashMap<>();

    public static Institution loadDefault() {
        Institution in = new Institution();
        InputStream is = Institution.class.getResourceAsStream("/institution.csv");
        if (is == null) throw new IllegalStateException("Missing institution.csv");
        try (BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split("\\|", -1);
                switch (p[0]) {
                    case "C" -> { in.campuses.add(p[1]); in.campusDepts.put(p[1], new LinkedHashSet<>()); }
                    case "CD" -> in.campusDepts.get(p[1]).add(p[2]);
                    case "D" -> in.deptFullName.put(p[1], p[2]);
                    case "P" -> in.programs.put(p[1], new Program(p[1], p[2], p[3]));
                    default -> throw new IllegalStateException("Bad row: " + line);
                }
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return in;
    }
    public List<String> campuses() { return List.copyOf(campuses); }
    public List<String> departmentsOf(String campus) { return List.copyOf(campusDepts.getOrDefault(campus, Set.of())); }
    public List<String> allDepartments() { return List.copyOf(deptFullName.keySet()); }
    public Optional<String> departmentFullName(String dept) { return Optional.ofNullable(deptFullName.get(dept)).filter(s -> !s.isEmpty()); }
    public List<String> campusesWithoutDepartments() { return campuses.stream().filter(c -> campusDepts.get(c).isEmpty()).collect(Collectors.toList()); }
    /** Every selectable program of a department (a program with majors appears once per major). */
    public List<Program> programsOf(String dept) {
        return programs.values().stream().filter(p -> p.department().equals(dept)).collect(Collectors.toList());
    }
    public Optional<Program> program(String id) { return Optional.ofNullable(programs.get(id)); }
    public boolean isValidSelection(String campus, String dept, String programId) {
        Program p = programs.get(programId);
        return p != null && p.department().equals(dept) && departmentsOf(campus).contains(dept);
    }
}
