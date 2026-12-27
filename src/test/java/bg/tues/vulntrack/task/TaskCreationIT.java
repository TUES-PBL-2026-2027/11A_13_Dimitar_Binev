package bg.tues.vulntrack.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bg.tues.vulntrack.common.Role;
import bg.tues.vulntrack.finding.Finding;
import bg.tues.vulntrack.user.AppUserDetails;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Creating tasks through the API as ANALYST. Every test is rolled back. */
@Transactional
class TaskCreationIT extends TaskIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private Clock clock;

    @Test
    void createdTaskIsOpenAndAssigned() throws Exception {
        create(addFinding("9.8"), engineer.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.assetName").value("server"))
                .andExpect(jsonPath("$.cveId").value("CVE-2021-44228"))
                .andExpect(jsonPath("$.assigneeName").value("Елена"))
                .andExpect(jsonPath("$.createdByName").value("Анна"));

        assertThat(taskRepository.findAll()).singleElement()
                .matches(task -> task.isAssignedTo(engineer.getId()));
    }

    @ParameterizedTest
    @CsvSource({"10.0, 7", "9.0, 7", "8.9, 30", "7.0, 30", "6.9, 90", "4.0, 90", "3.9, 180", "0.1, 180", "0.0, 365"})
    void severitySetsTheDueDate(String score, int days) throws Exception {
        create(addFinding(score), engineer.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now(clock).plusDays(days).toString()));
    }

    @Test
    void secondUnfinishedTaskIsConflict() throws Exception {
        Finding finding = addFinding("9.8");
        create(finding, engineer.getId()).andExpect(status().isCreated());

        create(finding, engineer.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Finding-ът вече има незатворена задача."));
    }

    @ParameterizedTest
    @EnumSource(names = {"VERIFIED", "RISK_ACCEPTED"})
    void newTaskIsAllowedAfterAFinishedOne(TaskStatus finished) throws Exception {
        Finding finding = addFinding("9.8");
        create(finding, engineer.getId()).andExpect(status().isCreated());
        taskRepository.findAll().getFirst().revertTo(finished);

        create(finding, engineer.getId()).andExpect(status().isCreated());
    }

    @Test
    void onlyActiveEngineerCanBeAssigned() throws Exception {
        Finding finding = addFinding("9.8");
        create(finding, analyst.getId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Отговорникът трябва да е активен ENGINEER."));
        create(finding, 0L).andExpect(status().isBadRequest());

        engineer.update("Елена", Role.ENGINEER, false);
        create(finding, engineer.getId()).andExpect(status().isBadRequest());
        create(finding, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.assigneeId").value("Изберете отговорник."));
    }

    @Test
    void missingFindingIsNotFound() throws Exception {
        create("/api/v1/findings/0/tasks", engineer.getId()).andExpect(status().isNotFound());
    }

    private ResultActions create(Finding finding, Long assigneeId) throws Exception {
        return create("/api/v1/findings/" + finding.getId() + "/tasks", assigneeId);
    }

    private ResultActions create(String address, Long assigneeId) throws Exception {
        return mvc.perform(post(address).contentType(MediaType.APPLICATION_JSON)
                .content("{\"assigneeId\": " + assigneeId + "}")
                .with(user(new AppUserDetails(analyst, Instant.now()))).with(csrfToken()));
    }
}
