package sigma.service;

import sigma.model.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Tab-separated file persistence (JDBC is not available in the build environment; db/schema.sql is the target
 * relational design). Every change is written immediately, via a temp file + atomic move.
 * Grade/academic records are NOT stored here, so deleting an account can never touch them.
 */
public class AccountRepository {
    private final Path file;
    private final List<Account> accounts = new ArrayList<>();

    public AccountRepository(Path file) {
        this.file = file;
        if (Files.exists(file)) load();
    }
    public List<Account> all() { return List.copyOf(accounts); }
    public Optional<Account> findByLoginId(String id) { return accounts.stream().filter(a -> a.getLoginId().equalsIgnoreCase(id)).findFirst(); }
    public Optional<Account> findByEmail(String e) { return accounts.stream().filter(a -> a.getEmail().equalsIgnoreCase(e)).findFirst(); }

    public void add(Account a) { accounts.add(a.copy()); save(); }
    public void replace(String oldLoginId, Account a) {
        for (int i = 0; i < accounts.size(); i++)
            if (accounts.get(i).getLoginId().equalsIgnoreCase(oldLoginId)) { accounts.set(i, a.copy()); save(); return; }
        throw new NoSuchElementException(oldLoginId);
    }
    public boolean delete(String loginId) {
        boolean removed = accounts.removeIf(a -> a.getLoginId().equalsIgnoreCase(loginId));
        if (removed) save();
        return removed;
    }

    // ---- file format ----
    private static String esc(String s) { return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n"); }
    private static String unesc(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) { char n = s.charAt(++i); b.append(n == 't' ? '\t' : n == 'n' ? '\n' : n); } else b.append(c);
        }
        return b.toString();
    }
    private void save() {
        List<String> lines = new ArrayList<>();
        for (Account a : accounts) {
            StringJoiner ts = new StringJoiner(","), en = new StringJoiner(",");
            a.getTeacherSubjects().forEach((c, f) -> ts.add(c + ":" + f.name()));
            a.getEnrolled().forEach(en::add);
            String[] f = {a.getRole().name(), a.getName(), a.getLoginId(), a.getEmail(), a.getPasswordHash(), a.getCampus(), a.getDepartment(),
                    a.getProgramId(), a.getRank(), a.getYear() == null ? "" : "" + a.getYear().number, a.getBlock(),
                    a.getClassification() == null ? "" : a.getClassification().name(), a.getSemester() == null ? "" : "" + a.getSemester().number,
                    ts.toString(), en.toString()};
            StringJoiner row = new StringJoiner("\t"); for (String s : f) row.add(esc(s)); lines.add(row.toString());
        }
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, lines, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) { throw new UncheckedIOException("Could not save accounts: " + e.getMessage(), e); }
    }
    private void load() {
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank()) continue;
                String[] p = line.split("\t", -1);
                for (int i = 0; i < p.length; i++) p[i] = unesc(p[i]);
                Account a = new Account(Account.Role.valueOf(p[0]));
                a.setName(p[1]); a.setLoginId(p[2]); a.setEmail(p[3]); a.setPasswordHash(p[4]); a.setCampus(p[5]);
                a.setDepartment(p[6]); a.setProgramId(p[7]); a.setRank(p[8]);
                if (!p[9].isEmpty()) a.setYear(YearLevel.of(Integer.parseInt(p[9])));
                a.setBlock(p[10]);
                if (!p[11].isEmpty()) a.setClassification(Classification.valueOf(p[11]));
                if (!p[12].isEmpty()) a.setSemester(Semester.of(Integer.parseInt(p[12])));
                if (!p[13].isEmpty()) for (String s : p[13].split(",")) { String[] kv = s.split(":"); a.getTeacherSubjects().put(kv[0], Field.valueOf(kv[1])); }
                if (!p[14].isEmpty()) a.getEnrolled().addAll(Arrays.asList(p[14].split(",")));
                accounts.add(a);
            }
        } catch (IOException e) { throw new UncheckedIOException("Could not read accounts: " + e.getMessage(), e); }
    }
}
