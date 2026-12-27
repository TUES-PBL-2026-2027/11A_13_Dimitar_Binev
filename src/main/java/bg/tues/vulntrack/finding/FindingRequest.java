package bg.tues.vulntrack.finding;

import jakarta.validation.constraints.NotNull;

/** The asset is in the address of the request. */
public record FindingRequest(@NotNull(message = "Изберете уязвимост.") Long vulnerabilityId) {
}
