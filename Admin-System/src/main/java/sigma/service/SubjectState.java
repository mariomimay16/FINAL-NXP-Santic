package sigma.service;

import sigma.model.Subject;
import java.util.List;

public record SubjectState(Subject subject, State state, List<Subject> unmetPrerequisites, String message) {
    public enum State {
        /** In range, prerequisites satisfied (or none), not yet enrolled: checkbox enabled. */
        SELECTABLE,
        /** In range but a prerequisite is not PASSED: grey + disabled, cannot be enrolled. */
        LOCKED,
        /** Currently chosen/saved as enrolled and still valid. */
        ENROLLED,
        /** Saved as enrolled but prerequisites are no longer satisfied: kept (never silently deleted) and flagged. */
        ENROLLED_NEEDS_REVIEW,
        /** Already PASSED according to academic records. */
        COMPLETED
    }
    public boolean selectable() { return state == State.SELECTABLE; }
}
