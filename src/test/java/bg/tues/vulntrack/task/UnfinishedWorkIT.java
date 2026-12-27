package bg.tues.vulntrack.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import bg.tues.vulntrack.common.ConflictException;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.user.UpdateUserRequest;
import bg.tues.vulntrack.user.UserResponse;
import bg.tues.vulntrack.user.UserService;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/** An ENGINEER with unfinished tasks stays an active ENGINEER. Rolled back after each test. */
@Transactional
class UnfinishedWorkIT extends TaskIntegrationTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserService userService;

    private RemediationTask task;

    @BeforeEach
    void addTask() {
        logIn(userRepository.findByEmail(ADMIN_EMAIL).orElseThrow());
        Long id = taskService.create(addFinding("9.8").getId(), new CreateTaskRequest(engineer.getId())).id();
        task = taskRepository.findById(id).orElseThrow();
    }

    static Stream<UpdateUserRequest> removals() {
        return Stream.of(
                new UpdateUserRequest(null, null, false, null),
                new UpdateUserRequest(null, Role.ANALYST, null, null),
                new UpdateUserRequest(null, Role.ADMIN, null, null));
    }

    @ParameterizedTest
    @MethodSource("removals")
    void engineerWithUnfinishedTaskCannotBeRemoved(UpdateUserRequest removal) {
        assertThatExceptionOfType(ConflictException.class).isThrownBy(() -> update(removal))
                .withMessageContaining("незавършени задачи");

        assertThat(engineer.isActive()).isTrue();
        assertThat(engineer.getRole()).isEqualTo(Role.ENGINEER);
    }

    @ParameterizedTest
    @EnumSource(names = {"OPEN", "IN_PROGRESS", "FIXED", "REOPENED"})
    void everyUnfinishedStatusCounts(TaskStatus status) {
        task.revertTo(status);

        assertThatExceptionOfType(ConflictException.class).isThrownBy(() ->
                update(new UpdateUserRequest(null, null, false, null)));
    }

    @ParameterizedTest
    @EnumSource(names = {"VERIFIED", "RISK_ACCEPTED"})
    void finishedTasksDoNotCount(TaskStatus status) {
        task.revertTo(status);

        assertThat(update(new UpdateUserRequest(null, null, false, null)).active()).isFalse();
    }

    @Test
    void nameAndPasswordCanStillBeChanged() {
        assertThat(update(new UpdateUserRequest("Елена Нова", Role.ENGINEER, true, "password-2")).fullName())
                .isEqualTo("Елена Нова");
    }

    private UserResponse update(UpdateUserRequest request) {
        return userService.update(engineer.getId(), request);
    }
}
