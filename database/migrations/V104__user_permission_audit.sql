-- 已有 v1.0.3 数据库升级时执行；空库仅执行 schema.sql 和 seed.sql。
CREATE TABLE user_permission_audit (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    target_user_id BIGINT UNSIGNED NOT NULL,
    actor_id BIGINT UNSIGNED NOT NULL,
    before_role VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    before_enabled TINYINT NOT NULL,
    after_role VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    after_enabled TINYINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    occurred_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_user_audit_target_time (target_user_id, occurred_at, id),
    KEY idx_user_audit_actor_time (actor_id, occurred_at),
    CONSTRAINT fk_user_audit_target FOREIGN KEY (target_user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_user_audit_actor FOREIGN KEY (actor_id) REFERENCES sys_user(id),
    CONSTRAINT ck_user_audit_roles CHECK (before_role IN ('PROVIDER','CURATOR','STAFF','ADMIN') AND after_role IN ('PROVIDER','CURATOR','STAFF','ADMIN')),
    CONSTRAINT ck_user_audit_flags CHECK (before_enabled IN (0,1) AND after_enabled IN (0,1)),
    CONSTRAINT ck_user_audit_change CHECK (before_role <> after_role OR before_enabled <> after_enabled),
    CONSTRAINT ck_user_audit_reason CHECK (CHAR_LENGTH(TRIM(reason)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账号权限调整审计；与权限更新同事务';
