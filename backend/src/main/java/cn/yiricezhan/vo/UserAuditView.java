package cn.yiricezhan.vo;

import java.time.LocalDateTime;

public record UserAuditView(String id, String targetUserId, String actorId, String actorName,
        String beforeRole, boolean beforeEnabled, String afterRole, boolean afterEnabled,
        String reason, LocalDateTime occurredAt) {}
