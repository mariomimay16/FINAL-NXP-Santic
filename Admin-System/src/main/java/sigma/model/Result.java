package sigma.model;

import java.util.List;

public record Result(boolean ok, List<String> errors) {
    public static Result success() { return new Result(true, List.of()); }
    public static Result fail(String... msgs) { return new Result(false, List.of(msgs)); }
    public static Result fail(List<String> msgs) { return new Result(msgs.isEmpty(), List.copyOf(msgs)); }
    public String message() { return String.join("\n", errors); }
}
