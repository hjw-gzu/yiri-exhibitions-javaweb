package cn.yiricezhan.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.util.List;

public final class AssistantViews {
    private AssistantViews() {}

    public record Availability(boolean configured, String model, int dailyLimit) {}

    public record Source(
            @JsonFormat(shape = JsonFormat.Shape.STRING) long loanId,
            @JsonFormat(shape = JsonFormat.Shape.STRING) long artworkId,
            String title,
            String authorName,
            String description,
            String sourceUrl,
            String sourceCredit,
            int artworkVersion,
            String loanStatus,
            boolean installed,
            boolean assigned) {}

    public record Context(StudioViews.Show exhibition, List<Source> sources) {}

    public record Content(String title, String body, String rationale, List<String> sourceIds) {}
}
