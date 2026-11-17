package cn.yiricezhan.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public final class StudioRequests {
    private StudioRequests() {}

    public record Venue(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 60) String city,
            @NotBlank @Size(max = 255) String address,
            @Size(max = 2000) String description,
            @NotNull @Positive Integer planWidthMm,
            @NotNull @Positive Integer planHeightMm,
            Boolean enabled,
            @PositiveOrZero Integer expectedVersion) {}

    public record Slot(
            @NotBlank @Size(max = 40) String code,
            @NotBlank @Size(max = 80) String name,
            @NotNull @PositiveOrZero Integer xMm,
            @NotNull @PositiveOrZero Integer yMm,
            @NotNull @Positive Integer maxWidthMm,
            @NotNull @Positive Integer maxHeightMm,
            @NotNull @Pattern(regexp = "WALL|EASEL") String displayMethod,
            Boolean enabled,
            @PositiveOrZero Integer expectedVersion) {}

    public record Art(
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 100) String authorName,
            @NotNull @Pattern(regexp = "ILLUSTRATION|PHOTOGRAPHY|PAINTING") String category,
            @Size(max = 3000) String description,
            @Size(max = 500) @Pattern(regexp = "^(?:https://[^\\s<>]+)?$") String sourceUrl,
            @Size(max = 500) String sourceCredit,
            @Positive Long promoAttachmentId,
            Boolean publicConsent,
            Boolean enabled,
            @PositiveOrZero Integer expectedVersion) {}

    public record Piece(
            @NotNull @Positive Long artworkId,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,48}") String code,
            @NotNull @Positive Integer widthMm,
            @NotNull @Positive Integer heightMm,
            @NotNull @Pattern(regexp = "WALL|EASEL") String displayMethod,
            @Size(max = 1000) String conditionNote,
            Boolean enabled,
            @PositiveOrZero Integer expectedVersion) {}

    public record Condition(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Pattern(regexp = "NORMAL|MAINTENANCE|RETIRED") String targetCondition,
            @NotBlank @Size(max = 1000) String reason) {}

    public record Show(
            @NotBlank @Size(max = 160) String title,
            @NotNull @Positive Long venueId,
            @NotNull LocalDate entryDate,
            @NotNull LocalDate openingDate,
            @NotNull LocalDate closingDate,
            @NotNull LocalDate returnDueDate,
            @Size(max = 4000) String introduction,
            @Positive Long coverAttachmentId,
            @PositiveOrZero Integer expectedVersion) {}

    public record Members(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Size(max = 100) List<@NotNull @Positive Long> staffUserIds) {}

    public record Assignment(
            @NotNull @Positive Long loanId,
            @NotNull @Positive Long slotId,
            @Size(max = 1000) String labelText) {}

    public record Layout(
            @NotNull @PositiveOrZero Integer expectedLayoutVersion,
            @NotNull @Size(max = 200) List<@NotNull @Valid Assignment> items) {}

    public record Submit(
            @NotNull @Positive Long exhibitionId,
            @NotNull @Positive Long exhibitId,
            @NotNull LocalDate entryDate,
            @NotNull LocalDate returnDueDate,
            @Size(max = 1000) String note) {}

    public record Transition(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotBlank String action,
            @NotBlank @Size(max = 500) String reason) {}

    public record Decision(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Pattern(regexp = "APPROVE|REJECT") String decision,
            @NotBlank @Size(max = 500) String reason) {}

    public record Action(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotBlank @Size(max = 500) String reason) {}

    public record Removal(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Pattern(regexp = "REPOSITION|TEARDOWN") String mode,
            @NotBlank @Size(max = 500) String reason) {}

    public record Withdraw(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotBlank @Size(max = 500) String reason,
            @Size(max = 500) String removalNote) {}

    public record Handover(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Pattern(regexp = "NORMAL|MAINTENANCE|RETIRED") String conditionStatus,
            @NotBlank @Size(max = 1000) String conditionNote,
            @Size(max = 8) List<@Positive @NotNull Long> attachmentIds) {}

    public record Confirm(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Positive Long handoverId,
            @NotBlank @Size(max = 500) String remark) {}

    public record Transfer(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Positive Long toUserId,
            @NotBlank @Size(max = 500) String reason) {}

    public record Report(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Pattern(regexp = "DAMAGE|MISSING_PART|OTHER") String type,
            @NotBlank @Size(max = 2000) String description,
            @Size(max = 8) List<@NotNull @Positive Long> attachmentIds) {}

    public record Record(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @Pattern(regexp = "NOTE|ASSIGN|SUBMIT_REVIEW") String action,
            @NotBlank @Size(max = 1500) String content,
            @Positive Long assignedTo,
            @Pattern(regexp = "RESTORE|RETURN") String resolution,
            @Pattern(regexp = "NORMAL|MAINTENANCE|RETIRED") String resultCondition,
            @Size(max = 8) List<@NotNull @Positive Long> attachmentIds) {}

    public record Review(
            @NotNull @PositiveOrZero Integer expectedVersion,
            @NotNull @PositiveOrZero Integer expectedLoanVersion,
            @NotNull Boolean accepted,
            @NotBlank @Size(max = 500) String remark) {}
}
