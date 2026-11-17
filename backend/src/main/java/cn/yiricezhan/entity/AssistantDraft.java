package cn.yiricezhan.entity;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/** 原始输出、用户确认内容分别保留，不能把示例当成模型调用记录。 */
public record AssistantDraft(
        @JsonFormat(shape = JsonFormat.Shape.STRING) long id,
        @JsonFormat(shape = JsonFormat.Shape.STRING) long creatorId,
        @JsonFormat(shape = JsonFormat.Shape.STRING) long exhibitionId,
        String kind,
        String requestKey,
        String instruction,
        String contextJson,
        String contentJson,
        String acceptedJson,
        String status,
        String errorCode,
        String model,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
