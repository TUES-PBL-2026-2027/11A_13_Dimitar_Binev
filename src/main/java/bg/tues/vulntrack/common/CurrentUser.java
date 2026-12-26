package bg.tues.vulntrack.common;

/** The logged-in user. Lets the business logic check rights without depending on Spring Security. */
public interface CurrentUser {

    Long id();

    Role role();
}
