package bg.tues.vulntrack.task;

import bg.tues.vulntrack.common.ConflictException;
import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.InvalidInputException;
import bg.tues.vulntrack.common.NotFoundException;
import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.finding.Finding;
import bg.tues.vulntrack.finding.FindingRepository;
import bg.tues.vulntrack.user.AppUser;
import bg.tues.vulntrack.user.UserRepository;
import bg.tues.vulntrack.vulnerability.SeverityLevelRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskServiceImpl implements TaskService {

    private final FindingRepository findingRepository;
    private final SeverityLevelRepository severityLevelRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final CommandHistory commandHistory;
    private final CurrentUser currentUser;
    private final Clock clock;

    public TaskServiceImpl(
            FindingRepository findingRepository, SeverityLevelRepository severityLevelRepository,
            UserRepository userRepository, TaskRepository taskRepository, CommandHistory commandHistory,
            CurrentUser currentUser, Clock clock) {
        this.findingRepository = findingRepository;
        this.severityLevelRepository = severityLevelRepository;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.commandHistory = commandHistory;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /**
     * Locks the engineer, so that they cannot be deactivated before the task is saved. Two requests for one
     * finding can both pass the check, and then the unique index in the database refuses one.
     */
    @Override
    @Transactional
    public TaskResponse create(Long findingId, CreateTaskRequest request) {
        Finding finding = findingRepository.findById(findingId)
                .orElseThrow(() -> new NotFoundException("Finding-ът не съществува."));
        AppUser assignee = userRepository.findByIdForUpdate(request.assigneeId())
                .filter(user -> user.isActive() && user.getRole() == Role.ENGINEER)
                .orElseThrow(() -> new InvalidInputException("Отговорникът трябва да е активен ENGINEER."));
        if (taskRepository.existsByFindingIdAndStatusNotIn(findingId, TaskStatus.FINISHED)) {
            throw alreadyHasTask();
        }
        AppUser creator = findCurrentUser();
        RemediationTask task = new RemediationTask(finding, assignee, creator, dueDate(finding));
        try {
            taskRepository.saveAndFlush(task);
        } catch (DataIntegrityViolationException e) {
            throw alreadyHasTask();
        }
        commandHistory.recordCreation(task, creator);
        return TaskResponse.from(task);
    }

    @Override
    @Transactional
    public TaskResponse changeStatus(Long id, ChangeStatusRequest request) {
        RemediationTask task = taskRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Задачата не съществува."));
        TaskCommand command = request.status() == TaskStatus.RISK_ACCEPTED
                ? new AcceptRiskCommand(task, request.reason())
                : new ChangeStatusCommand(task, request.status(), request.reason());
        commandHistory.execute(command, findCurrentUser());
        return TaskResponse.from(task);
    }

    private static ConflictException alreadyHasTask() {
        return new ConflictException("Finding-ът вече има незатворена задача.");
    }

    private AppUser findCurrentUser() {
        return userRepository.findById(currentUser.id()).orElseThrow();
    }

    private LocalDate dueDate(Finding finding) {
        BigDecimal baseScore = finding.getVulnerability().getCvssVector().getBaseScore();
        int slaDays = severityLevelRepository.findByScore(baseScore).orElseThrow().getSlaDays();
        return LocalDate.now(clock).plusDays(slaDays);
    }
}
