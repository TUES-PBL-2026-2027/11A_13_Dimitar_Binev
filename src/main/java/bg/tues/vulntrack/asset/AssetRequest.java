package bg.tues.vulntrack.asset;

import bg.tues.vulntrack.common.Texts;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** The whole asset, both when it is created and when it is changed. */
public record AssetRequest(
        @NotBlank(message = "Въведете име.")
        @Size(max = 100, message = "Името е до 100 знака.")
        @Pattern(regexp = "\\P{Cntrl}*", message = "Името съдържа непозволени знаци.")
        String name,

        @NotNull(message = "Изберете тип.")
        AssetType type,

        @IpAddress(message = "IP адресът не е валиден.")
        String ipAddress,

        @Size(max = 253, message = "Hostname е до 253 знака.")
        @Pattern(regexp = "[A-Za-z0-9._-]*", message = "Hostname съдържа само латински букви, цифри, точка, _ и -.")
        String hostname,

        @NotNull(message = "Изберете собственик.")
        Long ownerId,

        @NotNull(message = "Изберете критичност.")
        @Min(value = 1, message = "Критичността е от 1 до 5.")
        @Max(value = 5, message = "Критичността е от 1 до 5.")
        Integer criticality,

        @NotNull(message = "Посочете дали активът е достъпен от интернет.")
        Boolean internetFacing,

        // Only for a change: the value from the last reading, see AssetService.update.
        Instant updatedAt) {

    public AssetRequest {
        name = Texts.strip(name);
        ipAddress = Texts.stripToNull(ipAddress);
        hostname = Texts.stripToNull(hostname);
    }
}
