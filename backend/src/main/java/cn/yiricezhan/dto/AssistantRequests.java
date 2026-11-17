package cn.yiricezhan.dto;

import jakarta.validation.constraints.*;

import java.util.List;
import java.util.UUID;

public final class AssistantRequests {
    private AssistantRequests() {}

    public record Generate(
            @NotNull UUID requestKey,
            @NotNull @Positive Long exhibitionId,
            @NotBlank @Pattern(regexp = "PLAN|LABEL") String kind,
            @NotNull @Size(min = 1, max = 12) List<@NotNull @Positive Long> loanIds,
            @NotBlank @Size(max = 1000) String instruction) {}

    public record Accept(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @PositiveOrZero Integer expectedLayoutVersion,
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 4000) String body) {}
}
