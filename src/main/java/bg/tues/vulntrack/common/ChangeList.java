package bg.tues.vulntrack.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Collects what an update changed, as text for the audit log: "роля: ENGINEER → ANALYST; нова парола". */
public class ChangeList {

    private final List<String> changes = new ArrayList<>();

    /** Adds the field only if its value is different. */
    public void compare(String field, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            changes.add(field + ": " + text(before) + " → " + text(after));
        }
    }

    public void add(String change) {
        changes.add(change);
    }

    public boolean isEmpty() {
        return changes.isEmpty();
    }

    private static String text(Object value) {
        return switch (value) {
            case null -> "няма";
            case Boolean yes -> yes ? "да" : "не";
            default -> value.toString();
        };
    }

    @Override
    public String toString() {
        return String.join("; ", changes);
    }
}
