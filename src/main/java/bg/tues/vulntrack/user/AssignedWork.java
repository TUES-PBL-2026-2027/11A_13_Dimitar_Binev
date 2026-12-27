package bg.tues.vulntrack.user;

/**
 * Tells whether somebody still has work to finish. The package task implements it, so that user does not
 * depend on task, which already depends on user.
 */
public interface AssignedWork {

    boolean hasUnfinished(Long userId);
}
