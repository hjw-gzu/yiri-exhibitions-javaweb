package cn.yiricezhan.vo;

import java.time.*;
import java.util.List;

public final class Views {
    private Views() {}

    public record User(
            String id,
            String username,
            String displayName,
            String role,
            boolean enabled,
            int version) {}

    public record StaffCandidate(String id, String displayName) {}

    public record Login(String accessToken, String tokenType, Instant expiresAt, User user) {}

    public record Health(String status) {}

    public record Page<T>(List<T> records, long total, int page, int pageSize) {}

    public record PublicArtwork(
            String id,
            String title,
            String authorName,
            String category,
            String promoUrl,
            int widthMm,
            int heightMm,
            String sourceUrl,
            String sourceCredit) {}

    public record PublicExhibition(
            String id,
            String code,
            String title,
            String introduction,
            String venueName,
            String city,
            String address,
            LocalDate openingDate,
            LocalDate closingDate,
            String status,
            String coverUrl,
            long artworkCount,
            List<PublicArtwork> artworks) {}

    public record Exhibition(
            String id,
            String code,
            String title,
            String venueName,
            LocalDate entryDate,
            LocalDate openingDate,
            LocalDate closingDate,
            LocalDate returnDueDate,
            String status,
            int version,
            int layoutVersion,
            String coverUrl) {}

    public record Loan(
            String id,
            String orderNo,
            String exhibitionId,
            String exhibitionTitle,
            String exhibitId,
            String exhibitCode,
            String artworkTitle,
            String providerName,
            String status,
            String conditionStatus,
            boolean isInstalled,
            LocalDate entryDate,
            LocalDate returnDueDate,
            int version,
            String applicationNote,
            String custodianName,
            String slotName) {}

    public record StateCount(String status, long count) {}

    public record StateStats(long total, List<StateCount> states) {}

    public record Operations(
            long total, long received, long returned, long overdue, long openIncidents) {}

    public record File(
            String id,
            String originalName,
            String mediaType,
            long size,
            String purpose,
            String bindingState) {}
}
