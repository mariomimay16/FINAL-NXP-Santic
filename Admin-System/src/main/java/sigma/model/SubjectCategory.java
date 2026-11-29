package sigma.model;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Code classification from the master prompt (section 5.2). Display forms follow the design (IT-100, GEC1, GE ELEC 7, PATHFit 1, NSTP 1, ITELECT 001). */
public enum SubjectCategory {
    IT("IT", Field.MAJOR), ITELECT("ITELECT", Field.MAJOR),
    GEC("GEC", Field.MINOR), GE_ELEC("GE ELEC", Field.MINOR), PATHFIT("PATHFit", Field.MINOR), NSTP("NSTP", Field.MINOR);

    public final String prefix; public final Field field;
    SubjectCategory(String p, Field f) { prefix = p; field = f; }

    private static final Pattern CODE = Pattern.compile("^\\s*(ITELECT|IT|GEC|GE\\s*ELEC|PATHFIT|NSTP)\\s*-?\\s*(\\d+)\\s*$", Pattern.CASE_INSENSITIVE);

    public static Optional<SubjectCategory> classify(String code) {
        Matcher m = code == null ? null : CODE.matcher(code);
        if (m == null || !m.matches()) return Optional.empty();
        return Optional.of(fromPrefix(m.group(1)));
    }
    /** Canonical code, e.g. "it101" -> "IT-101", "ge elec 7" -> "GE ELEC 7". Digits are kept exactly as typed. */
    public static Optional<String> canonicalize(String code) {
        Matcher m = code == null ? null : CODE.matcher(code);
        if (m == null || !m.matches()) return Optional.empty();
        SubjectCategory c = fromPrefix(m.group(1));
        String digits = m.group(2);
        return Optional.of(switch (c) { case IT -> "IT-" + digits; case GEC -> "GEC" + digits; default -> c.prefix + " " + digits; });
    }
    private static SubjectCategory fromPrefix(String raw) {
        String p = raw.replaceAll("\\s+", "").toUpperCase();
        return switch (p) { case "IT" -> IT; case "ITELECT" -> ITELECT; case "GEC" -> GEC; case "GEELEC" -> GE_ELEC;
            case "PATHFIT" -> PATHFIT; default -> NSTP; };
    }
    public static String minorPrefixList() { return "GEC, GE ELEC, PATHFit, or NSTP"; }
    public static String majorPrefixList() { return "IT or ITELECT"; }
}
