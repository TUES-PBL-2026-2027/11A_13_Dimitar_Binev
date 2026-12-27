package bg.tues.vulntrack.common;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class GlobalExceptionHandlerTest {

    private final FailingController controller = new FailingController();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    static Stream<Arguments> businessErrors() {
        return Stream.of(
                Arguments.of(new InvalidInputException("message"), 400),
                Arguments.of(new ForbiddenException("message"), 403),
                Arguments.of(new NotFoundException("message"), 404),
                Arguments.of(new ConflictException("message"), 409),
                Arguments.of(new InvalidTransitionException("message"), 409));
    }

    @ParameterizedTest
    @MethodSource("businessErrors")
    void businessErrorHasItsStatusAndMessage(VulnTrackException error, int status) throws Exception {
        expectProblem(whenThrown(error), status).andExpect(jsonPath("$.detail").value("message"));
    }

    static Stream<Arguments> technicalErrors() {
        return Stream.of(
                Arguments.of(new OptimisticLockingFailureException("secret"), 409),
                Arguments.of(new PessimisticLockingFailureException("secret"), 409),
                Arguments.of(new DataIntegrityViolationException("secret"), 409),
                Arguments.of(new IllegalStateException("secret"), 500));
    }

    @ParameterizedTest
    @MethodSource("technicalErrors")
    void technicalErrorDoesNotRevealItsMessage(Exception error, int status) throws Exception {
        expectProblem(whenThrown(error), status).andExpect(content().string(not(containsString("secret"))));
    }

    @Test
    void unknownAddressIsNotFound() throws Exception {
        expectProblem(whenThrown(new NoResourceFoundException(HttpMethod.GET, "/missing", "missing")), 404)
                .andExpect(jsonPath("$.detail").value("Няма такъв адрес."));
    }

    @Test
    void invalidFieldsAreListedByName() throws Exception {
        expectProblem(postJson("{\"name\": \" \", \"level\": 9}"), 400)
                .andExpect(jsonPath("$.errors.name").value("name is required"))
                .andExpect(jsonPath("$.errors.level").value("level is at most 5"));
    }

    @Test
    void brokenJsonIsBadRequest() throws Exception {
        expectProblem(postJson("{\"name\": "), 400);
    }

    @Test
    void wrongTypeInJsonIsBadRequest() throws Exception {
        expectProblem(postJson("{\"name\": \"a\", \"level\": \"high\"}"), 400);
    }

    @Test
    void wrongTypeInAddressIsBadRequest() throws Exception {
        expectProblem(mvc.perform(get("/items/abc")), 400);
    }

    @Test
    void wrongMethodKeepsItsStatusAndHeaders() throws Exception {
        expectProblem(mvc.perform(put("/items")), 405)
                .andExpect(header().string("Allow", "POST"))
                .andExpect(jsonPath("$.detail").value("Адресът не поддържа този метод."));
    }

    @Test
    void unsupportedFormatIsExplained() throws Exception {
        expectProblem(mvc.perform(post("/items").contentType(MediaType.TEXT_PLAIN).content("text")), 415)
                .andExpect(jsonPath("$.detail").value("Форматът на данните не се поддържа."));
    }

    private ResultActions whenThrown(Exception error) throws Exception {
        controller.error = error;
        return mvc.perform(get("/items/1"));
    }

    private ResultActions postJson(String json) throws Exception {
        return mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** The format that every error shares. */
    private static ResultActions expectProblem(ResultActions result, int status) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    private record Item(
            @NotBlank(message = "name is required") String name,
            @Max(value = 5, message = "level is at most 5") int level) {
    }

    @RestController
    private static final class FailingController {

        private Exception error;

        @GetMapping("/items/{id}")
        void get(@PathVariable long id) throws Exception {
            throw error;
        }

        @PostMapping("/items")
        void create(@Valid @RequestBody Item item) {
        }
    }
}
