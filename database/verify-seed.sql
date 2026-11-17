-- 只读种子一致性检查；所有 violation_count 预期为 0。先选中专用初始化库。
SET time_zone='+08:00';
-- 17 张主要业务/审计表各至少 10 行；助理请求历史是运行时辅助记录，单独校验。
SELECT 'principal_tables_at_least_10' AS check_name,
    (SELECT COUNT(*) FROM (
        SELECT COUNT(*) AS n FROM sys_user
        UNION ALL SELECT COUNT(*) FROM venue
        UNION ALL SELECT COUNT(*) FROM display_slot
        UNION ALL SELECT COUNT(*) FROM artwork
        UNION ALL SELECT COUNT(*) FROM exhibit
        UNION ALL SELECT COUNT(*) FROM exhibition
        UNION ALL SELECT COUNT(*) FROM exhibition_member
        UNION ALL SELECT COUNT(*) FROM loan_order
        UNION ALL SELECT COUNT(*) FROM layout_assignment
        UNION ALL SELECT COUNT(*) FROM resource_reservation
        UNION ALL SELECT COUNT(*) FROM handover_record
        UNION ALL SELECT COUNT(*) FROM processing_record
        UNION ALL SELECT COUNT(*) FROM incident
        UNION ALL SELECT COUNT(*) FROM incident_record
        UNION ALL SELECT COUNT(*) FROM state_change_log
        UNION ALL SELECT COUNT(*) FROM attachment
        UNION ALL SELECT COUNT(*) FROM user_permission_audit
    ) counts WHERE n<10) AS violation_count;
-- 以后新增表而没有明确初始化口径时，检查必须报出，不再静默漏表。
SELECT 'every_schema_table_classified' AS check_name,
    (SELECT COUNT(*) FROM information_schema.TABLES
     WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE'
       AND TABLE_NAME NOT IN ('sys_user','venue','display_slot','artwork','exhibit',
        'exhibition','exhibition_member','loan_order','layout_assignment',
        'resource_reservation','handover_record','processing_record','incident',
        'incident_record','state_change_log','attachment','user_permission_audit',
        'assistant_draft')) AS violation_count;
-- 仅在新空库初始化后运行：不伪造已经发生过的模型调用。
SELECT 'assistant_request_history_starts_empty' AS check_name,
    (SELECT COUNT(*) FROM assistant_draft) AS violation_count;
SELECT 'user_roles_and_enabled' AS check_name, (SELECT COUNT(*) FROM sys_user WHERE (username='disabled_provider' AND enabled<>0) OR (username<>'disabled_provider' AND enabled<>1)) AS violation_count;
SELECT 'curator_and_staff_roles' AS check_name, (SELECT (SELECT COUNT(*) FROM exhibition e JOIN sys_user u ON u.id=e.curator_id WHERE u.role<>'CURATOR')+(SELECT COUNT(*) FROM exhibition_member m JOIN sys_user u ON u.id=m.user_id WHERE u.role<>'STAFF')) AS violation_count;
SELECT 'artwork_exhibit_loan_owners' AS check_name, (SELECT COUNT(*) FROM loan_order l JOIN exhibit e ON e.id=l.exhibit_id JOIN artwork a ON a.id=e.artwork_id JOIN sys_user u ON u.id=l.provider_id WHERE l.provider_id<>e.owner_id OR e.owner_id<>a.owner_id OR u.role<>'PROVIDER') AS violation_count;
SELECT 'loan_dates_equal_exhibition' AS check_name, (SELECT COUNT(*) FROM loan_order l JOIN exhibition e ON e.id=l.exhibition_id WHERE l.entry_date<>e.entry_date OR l.return_due_date<>e.return_due_date) AS violation_count;
SELECT 'custody_matches_received_and_returned' AS check_name, (SELECT COUNT(*) FROM exhibit e JOIN loan_order l ON l.exhibit_id=e.id LEFT JOIN exhibition_member m ON m.exhibition_id=l.exhibition_id AND m.user_id=e.custodian_user_id AND m.enabled=1 WHERE (l.received_at IS NOT NULL AND l.returned_at IS NULL AND (NOT(e.current_loan_id<=>l.id) OR m.id IS NULL)) OR ((l.received_at IS NULL OR l.returned_at IS NOT NULL) AND (e.current_loan_id IS NOT NULL OR e.custodian_user_id<>e.owner_id))) AS violation_count;
SELECT 'installed_slots_have_live_plan' AS check_name, (SELECT COUNT(*) FROM loan_order l LEFT JOIN layout_assignment a ON a.loan_id=l.id AND a.slot_id=l.installed_slot_id AND a.released_at IS NULL WHERE l.is_installed=1 AND a.id IS NULL) AS violation_count;
SELECT 'installation_latest_fact_matches_snapshot' AS check_name, (WITH ranked AS (SELECT p.*,ROW_NUMBER() OVER(PARTITION BY loan_id ORDER BY happened_at DESC,id DESC) rn FROM processing_record p WHERE action IN ('INSTALL','REMOVE')) SELECT COUNT(*) FROM loan_order l LEFT JOIN ranked p ON p.loan_id=l.id AND p.rn=1 WHERE (l.is_installed=1 AND (p.id IS NULL OR p.action<>'INSTALL' OR p.slot_id<>l.installed_slot_id)) OR (l.is_installed=0 AND p.action='INSTALL') OR (l.last_removed_at IS NOT NULL AND NOT EXISTS(SELECT 1 FROM processing_record x WHERE x.loan_id=l.id AND x.action='REMOVE' AND x.happened_at=l.last_removed_at))) AS violation_count;
SELECT 'ended_exhibition_has_no_installed_item' AS check_name, (SELECT COUNT(*) FROM loan_order l JOIN exhibition e ON e.id=l.exhibition_id WHERE e.status='ENDED' AND l.is_installed<>0) AS violation_count;
SELECT 'ready_exhibition_items_ready' AS check_name, (SELECT COUNT(*) FROM loan_order l JOIN exhibition e ON e.id=l.exhibition_id WHERE e.status='READY' AND l.status NOT IN ('INSTALLED','REJECTED','CANCELLED','RETURNED')) AS violation_count;
SELECT 'layout_venue_and_size_fit' AS check_name, (SELECT COUNT(*) FROM layout_assignment a JOIN loan_order l ON l.id=a.loan_id JOIN exhibition x ON x.id=a.exhibition_id JOIN display_slot s ON s.id=a.slot_id JOIN exhibit e ON e.id=l.exhibit_id WHERE l.exhibition_id<>x.id OR s.venue_id<>x.venue_id OR e.width_mm>s.max_width_mm OR e.height_mm>s.max_height_mm OR e.display_method<>s.display_method OR a.plan_version>x.layout_version) AS violation_count;
SELECT 'slot_positions_within_venue' AS check_name, (SELECT COUNT(*) FROM display_slot s JOIN venue v ON v.id=s.venue_id WHERE s.x_mm+s.max_width_mm>v.plan_width_mm OR s.y_mm+s.max_height_mm>v.plan_height_mm) AS violation_count;
SELECT 'unreceived_final_has_no_active_resources' AS check_name, (SELECT COUNT(*) FROM resource_reservation r JOIN loan_order l ON l.id=r.loan_id WHERE l.status IN ('SUBMITTED','REJECTED','CANCELLED') AND r.released_at IS NULL) AS violation_count;
SELECT 'reservation_date_and_resource_match' AS check_name, (SELECT COUNT(*) FROM resource_reservation r JOIN loan_order l ON l.id=r.loan_id WHERE r.reserved_date<l.entry_date OR r.reserved_date>l.return_due_date OR (r.resource_type='EXHIBIT' AND r.exhibit_id<>l.exhibit_id) OR (r.resource_type='SLOT' AND NOT EXISTS(SELECT 1 FROM layout_assignment a WHERE a.loan_id=l.id AND a.slot_id=r.slot_id))) AS violation_count;
SELECT 'reservation_full_initial_history' AS check_name, (SELECT COUNT(*) FROM layout_assignment a JOIN loan_order l ON l.id=a.loan_id WHERE (SELECT COUNT(*) FROM resource_reservation r WHERE r.loan_id=l.id AND r.resource_type='EXHIBIT')<>DATEDIFF(l.return_due_date,l.entry_date)+1 OR (SELECT COUNT(*) FROM resource_reservation r WHERE r.loan_id=l.id AND r.resource_type='SLOT')<>DATEDIFF(l.return_due_date,l.entry_date)+1) AS violation_count;
SELECT 'future_reservations_released_on_return_or_removal' AS check_name, (SELECT COUNT(*) FROM resource_reservation r JOIN loan_order l ON l.id=r.loan_id WHERE r.released_at IS NULL AND ((r.resource_type='EXHIBIT' AND l.returned_at IS NOT NULL AND r.reserved_date>DATE(l.returned_at)) OR (r.resource_type='SLOT' AND l.last_removed_at IS NOT NULL AND r.reserved_date>DATE(l.last_removed_at)))) AS violation_count;
SELECT 'release_preserves_used_calendar_history' AS check_name, (SELECT COUNT(*) FROM resource_reservation r JOIN loan_order l ON l.id=r.loan_id WHERE r.released_at IS NOT NULL AND l.status<>'CANCELLED' AND ((r.resource_type='EXHIBIT' AND r.reserved_date<=DATE(l.returned_at)) OR (r.resource_type='SLOT' AND r.reserved_date<=DATE(l.last_removed_at)))) AS violation_count;
SELECT 'release_dates_after_created' AS check_name, (SELECT COUNT(*) FROM resource_reservation WHERE released_at<created_at) AS violation_count;
SELECT 'receive_handover_matches_custody_fact' AS check_name, (SELECT COUNT(*) FROM loan_order l LEFT JOIN handover_record h ON h.loan_id=l.id AND h.kind='RECEIVE' WHERE (l.received_at IS NOT NULL AND (h.id IS NULL OR h.from_user_id<>l.provider_id OR h.happened_at<>l.received_at OR h.confirmed_by<>h.to_user_id OR h.condition_status<>'NORMAL')) OR (l.received_at IS NULL AND h.id IS NOT NULL)) AS violation_count;
SELECT 'return_owner_confirmation_matches_status' AS check_name, (SELECT COUNT(*) FROM loan_order l LEFT JOIN handover_record h ON h.loan_id=l.id AND h.kind='RETURN' WHERE (l.status='RETURNED' AND (h.id IS NULL OR NOT(h.confirmed_by<=>l.provider_id) OR NOT(h.confirmed_at<=>l.returned_at))) OR (l.status<>'RETURNED' AND h.confirmed_by IS NOT NULL) OR (h.id IS NOT NULL AND h.to_user_id<>l.provider_id)) AS violation_count;
SELECT 'open_incident_matches_exception_loan' AS check_name, (SELECT COUNT(*) FROM loan_order l LEFT JOIN incident i ON i.loan_id=l.id AND i.status<>'CLOSED' WHERE (l.status='EXCEPTION' AND i.id IS NULL) OR (l.status<>'EXCEPTION' AND i.id IS NOT NULL)) AS violation_count;
SELECT 'incident_assignee_is_member' AS check_name, (SELECT COUNT(*) FROM incident i JOIN loan_order l ON l.id=i.loan_id LEFT JOIN exhibition_member m ON m.exhibition_id=l.exhibition_id AND m.user_id=i.assigned_to AND m.enabled=1 WHERE i.assigned_to IS NOT NULL AND m.id IS NULL) AS violation_count;
SELECT 'closed_incident_review_is_owner' AS check_name, (SELECT COUNT(*) FROM incident i JOIN loan_order l ON l.id=i.loan_id WHERE i.status='CLOSED' AND (i.reviewed_by<>l.provider_id OR NOT EXISTS(SELECT 1 FROM incident_record r WHERE r.incident_id=i.id AND r.action='REVIEW_ACCEPT' AND r.actor_id=l.provider_id))) AS violation_count;
SELECT 'proposal_kept_separate_from_condition' AS check_name, (SELECT COUNT(*) FROM incident i JOIN loan_order l ON l.id=i.loan_id JOIN exhibit e ON e.id=l.exhibit_id WHERE (i.status<>'CLOSED' AND e.condition_status<>'MAINTENANCE') OR (i.status='CLOSED' AND e.condition_status<>i.resolution_condition)) AS violation_count;
SELECT 'incident_proposal_structured_record_matches' AS check_name, (SELECT COUNT(*) FROM incident i LEFT JOIN incident_record r ON r.incident_id=i.id AND r.action='SUBMIT_REVIEW' WHERE i.status IN ('WAITING_REVIEW','CLOSED') AND (r.id IS NULL OR JSON_UNQUOTE(JSON_EXTRACT(r.note,'$.resolution'))<>i.resolution_mode OR JSON_UNQUOTE(JSON_EXTRACT(r.note,'$.resultCondition'))<>i.resolution_condition)) AS violation_count;
SELECT 'incident_evidence_is_private' AS check_name, (SELECT COUNT(*) FROM attachment WHERE purpose IN ('HANDOVER','INCIDENT','LOAN_NOTE','UNBOUND') AND public_authorized<>0) AS violation_count;
SELECT 'every_handover_and_incident_has_evidence' AS check_name, (SELECT (SELECT COUNT(*) FROM handover_record h WHERE NOT EXISTS(SELECT 1 FROM attachment a WHERE a.handover_id=h.id AND a.purpose='HANDOVER'))+(SELECT COUNT(*) FROM incident i WHERE NOT EXISTS(SELECT 1 FROM incident_record r JOIN attachment a ON a.incident_record_id=r.id WHERE r.incident_id=i.id AND a.purpose='INCIDENT'))) AS violation_count;
SELECT 'state_log_chain_connected' AS check_name, (WITH ordered AS (SELECT s.*,ROW_NUMBER() OVER(PARTITION BY object_type,COALESCE(exhibition_id,loan_id,incident_id,exhibit_id) ORDER BY occurred_at,id) rn,LAG(to_status) OVER(PARTITION BY object_type,COALESCE(exhibition_id,loan_id,incident_id,exhibit_id) ORDER BY occurred_at,id) previous_status FROM state_change_log s) SELECT COUNT(*) FROM ordered WHERE (rn=1 AND from_status IS NOT NULL) OR (rn>1 AND NOT(from_status<=>previous_status))) AS violation_count;
SELECT 'state_log_final_matches_current' AS check_name, (WITH final_log AS (SELECT s.*,ROW_NUMBER() OVER(PARTITION BY object_type,COALESCE(exhibition_id,loan_id,incident_id,exhibit_id) ORDER BY occurred_at DESC,id DESC) rn FROM state_change_log s) SELECT COUNT(*) FROM final_log f LEFT JOIN loan_order l ON l.id=f.loan_id LEFT JOIN exhibition x ON x.id=f.exhibition_id LEFT JOIN incident i ON i.id=f.incident_id LEFT JOIN exhibit e ON e.id=f.exhibit_id WHERE f.rn=1 AND NOT(f.to_status<=>CASE f.object_type WHEN 'LOAN' THEN l.status WHEN 'EXHIBITION' THEN x.status WHEN 'INCIDENT' THEN i.status ELSE e.condition_status END)) AS violation_count;
SELECT 'all_stateful_objects_have_logs' AS check_name, (SELECT (SELECT COUNT(*) FROM loan_order l WHERE NOT EXISTS(SELECT 1 FROM state_change_log s WHERE s.loan_id=l.id))+(SELECT COUNT(*) FROM exhibition x WHERE NOT EXISTS(SELECT 1 FROM state_change_log s WHERE s.exhibition_id=x.id))+(SELECT COUNT(*) FROM incident i WHERE NOT EXISTS(SELECT 1 FROM state_change_log s WHERE s.incident_id=i.id))+(SELECT COUNT(*) FROM exhibit e WHERE NOT EXISTS(SELECT 1 FROM state_change_log s WHERE s.exhibit_id=e.id))) AS violation_count;
SELECT 'version_matches_status_changes' AS check_name, (SELECT (SELECT COUNT(*) FROM loan_order l WHERE l.version<>(SELECT COUNT(*)-1 FROM state_change_log s WHERE s.loan_id=l.id))+(SELECT COUNT(*) FROM exhibition e WHERE e.version<>(SELECT COUNT(*)-1 FROM state_change_log s WHERE s.exhibition_id=e.id))+(SELECT COUNT(*) FROM incident i WHERE i.version<>(SELECT COUNT(*)-1 FROM state_change_log s WHERE s.incident_id=i.id))) AS violation_count;
SELECT 'event_times_not_in_future' AS check_name, (SELECT (SELECT COUNT(*) FROM state_change_log WHERE occurred_at>NOW(3))+(SELECT COUNT(*) FROM processing_record WHERE happened_at>NOW(3))+(SELECT COUNT(*) FROM handover_record WHERE happened_at>NOW(3))) AS violation_count;
