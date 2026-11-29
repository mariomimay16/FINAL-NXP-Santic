package sigma.service;

import sigma.catalog.SubjectCatalog;
import sigma.model.Subject;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Keeps subjects created through the Add Subject dialog (same row format as subjects.csv) so they survive restarts. */
public class AddedSubjectsStore {
    private final Path file;
    public AddedSubjectsStore(Path file) { this.file = file; }

    public void loadInto(SubjectCatalog catalog) {
        if (!Files.exists(file)) return;
        try (InputStream in = Files.newInputStream(file)) { catalog.loadSubjects(in); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
    public void append(Subject s) {
        String row = String.join("|", s.code(), s.description(), s.programId(), "" + s.term().year().number,
                "" + s.term().semester().number, s.descriptionTruncated() ? "1" : "0") + "\n";
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.writeString(file, row, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
