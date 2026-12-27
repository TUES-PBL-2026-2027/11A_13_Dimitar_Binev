package bg.tues.vulntrack.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** The page that a client asks for, in the order that the application chooses. */
public final class Pages {

    private Pages() {
    }

    /** The client's own order is ignored: sorting by any field would reveal fields that are not shown. */
    public static Pageable sorted(Pageable requested, Sort sort) {
        // The database counts the skipped rows with an int.
        if (requested.getOffset() > Integer.MAX_VALUE) {
            throw new InvalidInputException("Номерът на страницата е твърде голям.");
        }
        return PageRequest.of(requested.getPageNumber(), requested.getPageSize(), sort);
    }
}
