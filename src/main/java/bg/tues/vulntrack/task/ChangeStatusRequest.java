package bg.tues.vulntrack.task;

import bg.tues.vulntrack.common.Texts;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangeStatusRequest(
        @NotNull(message = "Изберете статус.")
        TaskStatus status,

        // Required only for RISK_ACCEPTED, see AcceptRiskCommand.
        @Size(max = 2000, message = "Причината е до 2000 знака.")
        @Pattern(regexp = "[^\\x00]*", message = "Причината съдържа непозволени знаци.")
        String reason) {

    public ChangeStatusRequest {
        reason = Texts.stripToNull(reason);
    }
}
