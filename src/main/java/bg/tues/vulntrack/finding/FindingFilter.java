package bg.tues.vulntrack.finding;

import bg.tues.vulntrack.vulnerability.Severity;

/** Which findings to list. A missing value does not limit the list. */
public record FindingFilter(Severity severity, FindingStatus status) {
}
