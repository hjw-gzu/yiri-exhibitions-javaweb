package cn.yiricezhan.entity;

import java.time.LocalDateTime;

/** Immutable persistence row; only permission facts are recorded, never credentials. */
public record UserPermissionAudit(long id, long targetUserId, long actorId,
        String beforeRole, boolean beforeEnabled, String afterRole, boolean afterEnabled,
        String reason, LocalDateTime occurredAt) {}
