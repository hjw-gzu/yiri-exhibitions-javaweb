package cn.yiricezhan.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class StudioViews {
    private StudioViews() {}

    public record Venue(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            String name,
            String city,
            String address,
            String description,
            int planWidthMm,
            int planHeightMm,
            boolean enabled,
            int version) {}

    public record Slot(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long venueId,
            String code,
            String name,
            int xMm,
            int yMm,
            int maxWidthMm,
            int maxHeightMm,
            String displayMethod,
            boolean enabled,
            int version) {}

    public record Art(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long ownerId,
            String title,
            String authorName,
            String category,
            String description,
            boolean enabled,
            int version,
            String sourceUrl,
            String sourceCredit) {}

    public record Piece(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long artworkId,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long ownerId,
            String code,
            int widthMm,
            int heightMm,
            String displayMethod,
            String conditionStatus,
            String conditionNote,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING)
                    long custodianUserId,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING)
                    Long currentLoanId,
            boolean enabled,
            int version) {}

    public record Show(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long curatorId,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long venueId,
            String title,
            String introduction,
            LocalDate entryDate,
            LocalDate openingDate,
            LocalDate closingDate,
            LocalDate returnDueDate,
            String status,
            int layoutVersion,
            int version) {}

    public record Loan(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long exhibitionId,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long exhibitId,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long providerId,
            String status,
            String suspendedFromStatus,
            boolean installed,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING)
                    Long installedSlotId,
            LocalDate entryDate,
            LocalDate returnDueDate,
            int version) {}

    public record Incident(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long loanId,
            String incidentType,
            String description,
            String status,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) Long assignedTo,
            String resolutionMode,
            String resolutionCondition,
            String resolutionNote,
            int version) {}

    public record ShowDetail(
            @com.fasterxml.jackson.annotation.JsonUnwrapped Show show,
            @JsonSerialize(contentUsing = ToStringSerializer.class) List<Long> staffUserIds,
            List<Views.StaffCandidate> staffMembers,
            String coverUrl,
            String venueName) {}

    public record Entry(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long loanId,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long slotId,
            String labelText) {}

    /** One projection per loan; dimensions describe the physical copy, not the artwork image. */
    public record PlanObject(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long loanId,
            String orderNo,
            String title,
            String code,
            String status,
            String conditionStatus,
            int widthMm,
            int heightMm,
            String displayMethod,
            boolean installed,
            boolean inCustody,
            boolean assigned,
            boolean fitted,
            boolean labeled,
            boolean exhibitBooked,
            boolean slotBooked,
            boolean incidentOpen) {}

    public record PlanHistory(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            String title,
            String slotCode,
            String labelText,
            int planVersion,
            LocalDateTime assignedAt,
            LocalDateTime releasedAt,
            String releaseReason) {}

    public record Layout(
            int layoutVersion,
            List<Entry> items,
            Venue venue,
            List<PlanObject> objects,
            List<PlanHistory> history) {}

    public record Blocker(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) Long loanId,
            String title,
            String reason,
            String target) {}

    public record Readiness(boolean ready, List<String> issues, List<Blocker> blockers) {}

    public record Event(
            String kind,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long recordId,
            String action,
            String note,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long actorId,
            LocalDateTime happenedAt) {}

    public record FileReceipt(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            String originalName,
            String contentType,
            long sizeBytes) {}

    public record HandoverInfo(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            String kind,
            String conditionStatus,
            String note,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) Long confirmedBy,
            LocalDateTime happenedAt,
            String fromName,
            String toName,
            String recordedByName,
            String confirmedByName,
            LocalDateTime confirmedAt) {}

    public record Photo(
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
            String purpose,
            String originalName,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING) Long handoverId,
            @Schema(type = "string") @JsonFormat(shape = JsonFormat.Shape.STRING)
                    Long incidentRecordId) {}

    public record LoanDossier(
            @com.fasterxml.jackson.annotation.JsonUnwrapped Views.Loan loan,
            List<HandoverInfo> handovers,
            List<Incident> incidents,
            List<Photo> photos) {}

    public record SlotAvailability(Slot slot, boolean available) {}

    public record IncidentDetail(
            Incident incident,
            List<Event> history,
            @JsonSerialize(contentUsing = ToStringSerializer.class) List<Long> attachmentIds) {}
}
