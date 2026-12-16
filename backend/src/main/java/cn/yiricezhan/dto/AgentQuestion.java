package cn.yiricezhan.dto;

import jakarta.validation.constraints.*;

import java.util.List;

/** 只传所选分支的最近提问，不接收角色、工具、用户编号或模型消息。 */
public record AgentQuestion(
        @NotBlank @Size(max = 500) String question,
        @Size(max = 4) List<@NotBlank @Size(max = 500) String> trail,
        @Positive Long exhibitionId,
        @Positive Long loanId,
        @Size(max = 10) List<@NotBlank @Size(max = 140) String> visibleTitles,
        boolean localOnly) {}
