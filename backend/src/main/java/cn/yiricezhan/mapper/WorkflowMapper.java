package cn.yiricezhan.mapper;

import cn.yiricezhan.vo.StudioViews.*;

import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface WorkflowMapper {
    @Select(
            """
            SELECT la.id,a.title,s.code,la.label_text,la.plan_version,la.assigned_at,la.released_at,la.release_reason
            FROM layout_assignment la JOIN display_slot s ON s.id=la.slot_id
            JOIN loan_order l ON l.id=la.loan_id JOIN exhibit x ON x.id=l.exhibit_id JOIN artwork a ON a.id=x.artwork_id
            WHERE la.exhibition_id=#{id} AND la.released_at IS NOT NULL ORDER BY la.released_at DESC,la.id DESC
            """)
    List<PlanHistory> planHistory(long id);

    @Select(
            """
            SELECT l.id,l.order_no,a.title,x.code,l.status,x.condition_status,
                   x.width_mm,x.height_mm,x.display_method,l.is_installed,
                   COALESCE(x.current_loan_id=l.id,0) AS inCustody, la.id IS NOT NULL AS assigned,
                   COALESCE(s.enabled AND s.venue_id=e.venue_id AND s.display_method=x.display_method
                      AND x.width_mm<=s.max_width_mm AND x.height_mm<=s.max_height_mm
                      AND (l.is_installed=0 OR l.installed_slot_id=s.id),0) AS fitted,
                   COALESCE(CHAR_LENGTH(TRIM(la.label_text))>0,0) AS labeled,
                   (SELECT COUNT(*) FROM resource_reservation r WHERE r.loan_id=l.id
                      AND r.active_exhibit_id=l.exhibit_id AND r.reserved_date BETWEEN l.entry_date AND l.return_due_date)=DATEDIFF(l.return_due_date,l.entry_date)+1 AS exhibitBooked,
                   (SELECT COUNT(*) FROM resource_reservation r WHERE r.loan_id=l.id
                      AND r.active_slot_id=s.id AND r.reserved_date BETWEEN l.entry_date AND l.return_due_date)=DATEDIFF(l.return_due_date,l.entry_date)+1 AS slotBooked,
                   EXISTS(SELECT 1 FROM incident i WHERE i.active_loan_id=l.id) AS incidentOpen
            FROM loan_order l JOIN exhibition e ON e.id=l.exhibition_id
            JOIN exhibit x ON x.id=l.exhibit_id JOIN artwork a ON a.id=x.artwork_id
            LEFT JOIN layout_assignment la ON la.active_loan_id=l.id
            LEFT JOIN display_slot s ON s.id=la.slot_id
            WHERE e.id=#{id} AND (l.status NOT IN ('CANCELLED','REJECTED','RETURNED') OR la.id IS NOT NULL)
            ORDER BY l.id
            """)
    List<PlanObject> planObjects(long id);

    @Select(
            "SELECT id,loan_id,slot_id,label_text FROM layout_assignment WHERE"
                    + " active_loan_id=#{loan}")
    Entry activeEntry(long loan);

    @Update(
            "UPDATE resource_reservation SET"
                    + " released_at=NOW(3),released_by=#{actor},release_reason=#{reason} WHERE"
                    + " loan_id=#{loan} AND active_slot_id=#{slot} AND (#{after} IS NULL OR"
                    + " reserved_date>#{after})")
    void releaseSlot(
            @Param("loan") long loan,
            @Param("slot") long slot,
            @Param("after") LocalDate after,
            @Param("actor") long actor,
            @Param("reason") String reason);

    @Select(
            "SELECT reserved_date FROM resource_reservation WHERE loan_id=#{loan} AND"
                    + " active_slot_id=#{slot}")
    List<LocalDate> retainedDays(@Param("loan") long loan, @Param("slot") long slot);

    @Insert(
            """
            <script>INSERT INTO resource_reservation(loan_id,resource_type,exhibit_id,slot_id,reserved_date,created_by) VALUES
            <foreach collection='days' item='day' separator=','>(#{loan},#{type},#{piece},#{slot},#{day},#{actor})</foreach>
            </script>
            """)
    void reserveDays(
            @Param("loan") long loan,
            @Param("type") String type,
            @Param("piece") Long piece,
            @Param("slot") Long slot,
            @Param("days") List<LocalDate> days,
            @Param("actor") long actor);

    @Select(
            "SELECT COUNT(*) FROM exhibition e JOIN venue v ON v.id=e.venue_id WHERE e.id=#{id} AND"
                    + " e.is_public=1 AND e.status='COLLECTING' AND v.enabled=1")
    int publicCall(long id);

    @Select(
            """
            SELECT h.id, h.kind, h.condition_status, h.note, h.confirmed_by, h.happened_at,
                   sender.display_name AS from_name, recipient.display_name AS to_name,
                   recorder.display_name AS recorded_by_name, signer.display_name AS confirmed_by_name,
                   h.confirmed_at
            FROM handover_record h
            JOIN sys_user sender ON sender.id = h.from_user_id
            JOIN sys_user recipient ON recipient.id = h.to_user_id
            JOIN sys_user recorder ON recorder.id = h.recorded_by
            LEFT JOIN sys_user signer ON signer.id = h.confirmed_by
            WHERE h.loan_id = #{id}
            ORDER BY h.id
            """)
    List<HandoverInfo> handovers(long id);

    @Select(
            "SELECT"
                + " id,loan_id,incident_type,description,status,assigned_to,resolution_mode,resolution_condition,resolution_note,version"
                + " FROM incident WHERE loan_id=#{id} ORDER BY id DESC")
    List<Incident> loanIncidents(long id);

    @Select(
            "SELECT id,purpose,original_name,handover_id,incident_record_id FROM attachment WHERE"
                + " loan_id=#{id} AND bound_at IS NOT NULL ORDER BY id")
    List<Photo> loanPhotos(long id);

    @Select(
            "SELECT COUNT(*) FROM loan_order WHERE exhibition_id=#{show} AND received_at IS NOT"
                    + " NULL")
    int receivedCount(long show);

    @Update(
            "UPDATE handover_record SET"
                + " condition_status=#{condition},note=#{note},recorded_by=#{actor},happened_at=NOW(3)"
                + " WHERE id=#{id} AND confirmed_by IS NULL AND condition_status<>#{condition}")
    int amendHandover(
            @Param("id") long id,
            @Param("condition") String condition,
            @Param("note") String note,
            @Param("actor") long actor);

    @Select(
            "SELECT COUNT(*) FROM loan_order WHERE exhibit_id=#{id} AND status NOT IN"
                    + " ('SUBMITTED','REJECTED','CANCELLED','RETURNED')")
    int approvedCount(long id);

    @Select(
            "SELECT COUNT(*) FROM loan_order l JOIN exhibit x ON x.id=l.exhibit_id WHERE"
                    + " l.exhibition_id=#{show} AND ((x.current_loan_id=l.id AND"
                    + " x.custodian_user_id=#{user}) OR EXISTS(SELECT 1 FROM incident i WHERE"
                    + " i.loan_id=l.id AND i.status!='CLOSED' AND i.assigned_to=#{user}))")
    int crewResponsibility(@Param("show") long show, @Param("user") long user);

    @Select(
            "SELECT COUNT(*) FROM processing_record WHERE loan_id=#{loan} AND action='INSTALL' AND"
                    + " slot_id=#{slot}")
    int usedSlot(@Param("loan") long loan, @Param("slot") long slot);

    @Select(
            """
            SELECT id,name,city,address,description,plan_width_mm,plan_height_mm,enabled,version FROM venue WHERE id=#{id} FOR UPDATE
            """)
    Venue lockVenue(@Param("id") long id);

    @Select(
            """
            SELECT id,name,city,address,description,plan_width_mm,plan_height_mm,enabled,version FROM venue WHERE id=#{id}
            """)
    Venue getVenue(@Param("id") long id);

    @Select(
            """
            SELECT id,venue_id,code,name,x_mm,y_mm,max_width_mm,max_height_mm,display_method,enabled,version FROM display_slot WHERE id=#{id} FOR UPDATE
            """)
    Slot lockSlot(@Param("id") long id);

    @Select(
            """
            SELECT id,venue_id,code,name,x_mm,y_mm,max_width_mm,max_height_mm,display_method,enabled,version FROM display_slot WHERE id=#{id}
            """)
    Slot getSlot(@Param("id") long id);

    @Select(
            """
            SELECT id,venue_id,code,name,x_mm,y_mm,max_width_mm,max_height_mm,display_method,enabled,version FROM display_slot WHERE venue_id=#{venue} ORDER BY code
            """)
    List<Slot> slots(@Param("venue") long venue);

    @Select(
            """
            SELECT id,owner_id,title,author_name,category,description,enabled,version,source_url,source_credit FROM artwork WHERE id=#{id} FOR UPDATE
            """)
    Art lockArt(@Param("id") long id);

    @Select(
            """
            SELECT id,owner_id,title,author_name,category,description,enabled,version,source_url,source_credit FROM artwork WHERE id=#{id}
            """)
    Art getArt(@Param("id") long id);

    @Select(
            """
            SELECT id,artwork_id,owner_id,code,width_mm,height_mm,display_method,condition_status,condition_note,custodian_user_id,current_loan_id,enabled,version FROM exhibit WHERE id=#{id} FOR UPDATE
            """)
    Piece lockPiece(@Param("id") long id);

    @Select(
            """
            SELECT id,artwork_id,owner_id,code,width_mm,height_mm,display_method,condition_status,condition_note,custodian_user_id,current_loan_id,enabled,version FROM exhibit WHERE id=#{id}
            """)
    Piece getPiece(@Param("id") long id);

    @Select(
            """
            SELECT id,curator_id,venue_id,title,introduction,entry_date,opening_date,closing_date,return_due_date,status,layout_version,version FROM exhibition WHERE id=#{id} FOR UPDATE
            """)
    Show lockShow(@Param("id") long id);

    @Select(
            """
            SELECT id,curator_id,venue_id,title,introduction,entry_date,opening_date,closing_date,return_due_date,status,layout_version,version FROM exhibition WHERE id=#{id}
            """)
    Show getShow(@Param("id") long id);

    @Select(
            """
            SELECT id,exhibition_id,exhibit_id,provider_id,status,suspended_from_status,is_installed AS installed,installed_slot_id,entry_date,return_due_date,version FROM loan_order WHERE id=#{id} FOR UPDATE
            """)
    Loan lockLoan(@Param("id") long id);

    @Select(
            """
            SELECT id,exhibition_id,exhibit_id,provider_id,status,suspended_from_status,is_installed AS installed,installed_slot_id,entry_date,return_due_date,version FROM loan_order WHERE id=#{id}
            """)
    Loan getLoan(@Param("id") long id);

    @Select(
            """
            SELECT id,exhibition_id,exhibit_id,provider_id,status,suspended_from_status,is_installed AS installed,installed_slot_id,entry_date,return_due_date,version FROM loan_order WHERE exhibition_id=#{show} ORDER BY id
            """)
    List<Loan> loans(@Param("show") long show);

    @Select(
            """
            SELECT id,loan_id,incident_type,description,status,assigned_to,resolution_mode,resolution_condition,resolution_note,version FROM incident WHERE id=#{id} FOR UPDATE
            """)
    Incident lockIncident(@Param("id") long id);

    @Select(
            """
            SELECT id,loan_id,incident_type,description,status,assigned_to,resolution_mode,resolution_condition,resolution_note,version FROM incident WHERE id=#{id}
            """)
    Incident getIncident(@Param("id") long id);

    @Select(
            """
            SELECT LAST_INSERT_ID()
            """)
    long lastId();

    @Select(
            """
            SELECT exhibition_id FROM loan_order WHERE id=#{id}
            """)
    Long parentShow(@Param("id") long id);

    @Select(
            """
            SELECT loan_id FROM incident WHERE id=#{id}
            """)
    Long parentLoan(@Param("id") long id);

    @Select(
            """
            SELECT COUNT(*) FROM exhibition_member WHERE exhibition_id=#{show} AND user_id=#{user} AND enabled=1
            """)
    int staff(@Param("show") long show, @Param("user") long user);

    @Select(
            """
            SELECT role FROM sys_user WHERE id=#{user} AND enabled=1 FOR UPDATE
            """)
    String lockStaff(@Param("user") long user);

    @Select(
            """
            SELECT COUNT(*) FROM loan_order WHERE exhibition_id=#{show} AND provider_id=#{user}
            """)
    int ownsLoan(@Param("show") long show, @Param("user") long user);

    @Select(
            """
            SELECT user_id FROM exhibition_member WHERE exhibition_id=#{show} AND enabled=1 ORDER BY user_id
            """)
    List<Long> members(@Param("show") long show);

    @Update(
            """
            UPDATE exhibition_member SET enabled=0 WHERE exhibition_id=#{show}
            """)
    void disableMembers(@Param("show") long show);

    @Insert(
            """
            INSERT INTO exhibition_member(exhibition_id,user_id,assigned_by) VALUES(#{show},#{user},#{actor}) ON DUPLICATE KEY UPDATE enabled=1,assigned_by=#{actor},assigned_at=NOW(3)
            """)
    void addMember(@Param("show") long show, @Param("user") long user, @Param("actor") long actor);

    @Insert(
            """
            INSERT INTO loan_order(order_no,exhibition_id,exhibit_id,provider_id,entry_date,return_due_date,application_note)
            VALUES(#{code},#{show},#{piece},#{owner},#{start},#{end},#{note})
            """)
    void submit(
            @Param("code") String code,
            @Param("show") long show,
            @Param("piece") long piece,
            @Param("owner") long owner,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end,
            @Param("note") String note);

    @Update(
            """
            UPDATE loan_order SET status=#{target},suspended_from_status=#{suspended},version=version+1,
            received_at=IF(#{target}='RECEIVED',COALESCE(received_at,NOW(3)),received_at),
            returned_at=IF(#{target}='RETURNED',NOW(3),returned_at) WHERE id=#{id} AND version=#{version}
            """)
    int changeLoan(
            @Param("id") long id,
            @Param("version") int version,
            @Param("target") String target,
            @Param("suspended") String suspended);

    @Update(
            """
            UPDATE loan_order SET status='INSTALLED',is_installed=1,installed_slot_id=#{slot},installed_at=NOW(3),version=version+1 WHERE id=#{id} AND version=#{version}
            """)
    int install(@Param("id") long id, @Param("version") int version, @Param("slot") long slot);

    @Update(
            """
            UPDATE loan_order SET status=#{target},is_installed=0,installed_slot_id=NULL,installed_at=NULL,last_removed_at=NOW(3),version=version+1 WHERE id=#{id} AND version=#{version}
            """)
    int remove(@Param("id") long id, @Param("version") int version, @Param("target") String target);

    @Update(
            """
            UPDATE exhibit SET current_loan_id=#{loan},custodian_user_id=#{holder},version=version+1 WHERE id=#{piece}
            """)
    void custody(
            @Param("piece") long piece, @Param("loan") Long loan, @Param("holder") long holder);

    @Update(
            """
            UPDATE exhibit SET condition_status=#{target},condition_note=#{note},version=version+1 WHERE id=#{piece}
            """)
    void condition(
            @Param("piece") long piece, @Param("target") String target, @Param("note") String note);

    @Update(
            """
            UPDATE resource_reservation SET released_at=NOW(3),released_by=#{actor},release_reason=#{reason} WHERE loan_id=#{loan} AND resource_type=#{type} AND released_at IS NULL AND (#{after} IS NULL OR reserved_date>#{after})
            """)
    void release(
            @Param("loan") long loan,
            @Param("type") String type,
            @Param("after") LocalDate after,
            @Param("actor") long actor,
            @Param("reason") String reason);

    @Select(
            """
            SELECT COUNT(*) FROM resource_reservation WHERE loan_id=#{loan} AND resource_type=#{type} AND (#{slot} IS NULL OR slot_id=#{slot}) AND released_at IS NULL AND reserved_date BETWEEN #{start} AND #{end}
            """)
    int reservedDays(
            @Param("loan") long loan,
            @Param("type") String type,
            @Param("slot") Long slot,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Select(
            """
            SELECT id FROM loan_order WHERE active_installed_slot_id=#{slot}
            """)
    Long occupied(@Param("slot") long slot);

    @Select(
            """
            SELECT id,loan_id,slot_id,label_text FROM layout_assignment WHERE exhibition_id=#{show} AND released_at IS NULL ORDER BY slot_id
            """)
    List<Entry> layout(@Param("show") long show);

    @Update(
            """
            UPDATE layout_assignment SET released_at=NOW(3),release_reason=#{reason} WHERE loan_id=#{loan} AND released_at IS NULL
            """)
    void unassign(@Param("loan") long loan, @Param("reason") String reason);

    @Insert(
            """
            INSERT INTO layout_assignment(exhibition_id,loan_id,slot_id,label_text,plan_version,assigned_by) VALUES(#{show},#{loan},#{slot},#{label},#{version},#{actor})
            """)
    void assign(
            @Param("show") long show,
            @Param("loan") long loan,
            @Param("slot") long slot,
            @Param("label") String label,
            @Param("version") int version,
            @Param("actor") long actor);

    @Update(
            """
            UPDATE exhibition SET layout_version=layout_version+1 WHERE id=#{show}
            """)
    void bumpLayout(@Param("show") long show);

    @Update(
            """
            UPDATE exhibition SET version=version+1 WHERE id=#{show}
            """)
    void reviseShow(@Param("show") long show);

    @Update(
            """
            UPDATE exhibition SET status=#{status},is_public=IF(#{status}='CANCELLED',0,IF(#{status}='COLLECTING',1,is_public)),version=version+1 WHERE id=#{show}
            """)
    void transitionShow(@Param("show") long show, @Param("status") String status);

    @Insert(
            """
            INSERT INTO state_change_log(object_type,exhibition_id,loan_id,incident_id,exhibit_id,from_status,to_status,actor_id,remark) VALUES(#{type},#{show},#{loan},#{incident},#{piece},#{previous},#{target},#{actor},#{note})
            """)
    void log(
            @Param("type") String type,
            @Param("show") Long show,
            @Param("loan") Long loan,
            @Param("incident") Long incident,
            @Param("piece") Long piece,
            @Param("previous") String previous,
            @Param("target") String target,
            @Param("actor") long actor,
            @Param("note") String note);

    @Insert(
            """
            INSERT INTO processing_record(loan_id,action,actor_id,slot_id,from_user_id,to_user_id,note,request_id) VALUES(#{loan},#{action},#{actor},#{slot},#{from},#{to},#{note},SHA2(#{key},256))
            """)
    void process(
            @Param("loan") long loan,
            @Param("action") String action,
            @Param("actor") long actor,
            @Param("slot") Long slot,
            @Param("from") Long from,
            @Param("to") Long to,
            @Param("note") String note,
            @Param("key") String key);

    @Insert(
            """
            INSERT INTO handover_record(loan_id,kind,from_user_id,to_user_id,recorded_by,condition_status,note,happened_at) VALUES(#{loan},#{kind},#{from},#{to},#{actor},#{condition},#{note},NOW(3))
            """)
    void handover(
            @Param("loan") long loan,
            @Param("kind") String kind,
            @Param("from") long from,
            @Param("to") long to,
            @Param("actor") long actor,
            @Param("condition") String condition,
            @Param("note") String note);

    @Update(
            """
            UPDATE handover_record SET confirmed_by=#{owner},confirmed_at=NOW(3) WHERE id=#{id} AND loan_id=#{loan} AND kind='RETURN' AND confirmed_by IS NULL AND to_user_id=#{owner} AND condition_status=#{condition}
            """)
    int confirm(
            @Param("id") long id,
            @Param("loan") long loan,
            @Param("owner") long owner,
            @Param("condition") String condition);

    @Select(
            """
            SELECT id FROM handover_record WHERE loan_id=#{loan} AND kind='RETURN' AND confirmed_at IS NULL
            """)
    Long pendingHandover(@Param("loan") long loan);

    @Insert(
            """
            INSERT INTO incident(incident_no,loan_id,incident_type,description,reported_by) VALUES(#{code},#{loan},#{type},#{description},#{actor})
            """)
    void report(
            @Param("code") String code,
            @Param("loan") long loan,
            @Param("type") String type,
            @Param("description") String description,
            @Param("actor") long actor);

    @Insert(
            """
            INSERT INTO incident_record(incident_id,loan_id,action,actor_id,note,request_id) VALUES(#{id},#{loan},#{action},#{actor},#{note},SHA2(#{key},256))
            """)
    void incidentRecord(
            @Param("id") long id,
            @Param("loan") long loan,
            @Param("action") String action,
            @Param("actor") long actor,
            @Param("note") String note,
            @Param("key") String key);

    @Update(
            """
            UPDATE incident SET status=#{status},assigned_to=#{assignee},resolution_mode=#{mode},resolution_condition=#{condition},resolution_note=#{note},reviewed_by=#{reviewer},closed_at=IF(#{status}='CLOSED',NOW(3),NULL),version=version+1 WHERE id=#{id}
            """)
    void reviseIncident(
            @Param("id") long id,
            @Param("status") String status,
            @Param("assignee") Long assignee,
            @Param("mode") String mode,
            @Param("condition") String condition,
            @Param("note") String note,
            @Param("reviewer") Long reviewer);

    @Select(
            """
            SELECT COUNT(*) FROM incident WHERE loan_id=#{loan} AND status<>'CLOSED'
            """)
    int openIncidents(@Param("loan") long loan);

    @Select(
            """
            SELECT COUNT(*) FROM attachment WHERE exhibition_id=#{show} AND purpose='EXHIBITION_COVER' AND public_authorized=1
            """)
    int cover(@Param("show") long show);

    @Insert(
            """
            INSERT INTO attachment(uploaded_by,original_name,storage_key,content_type,size_bytes,sha256) VALUES(#{actor},#{name},#{key},#{mime},#{size},#{hash})
            """)
    void createFile(
            @Param("actor") long actor,
            @Param("name") String name,
            @Param("key") String key,
            @Param("mime") String mime,
            @Param("size") long size,
            @Param("hash") String hash);

    @Update(
            """
            UPDATE attachment SET purpose=#{purpose},artwork_id=#{art},exhibition_id=#{show},loan_id=#{loan},handover_id=#{handover},incident_record_id=#{incidentRecord},public_authorized=#{consent},bound_at=NOW(3) WHERE id=#{file} AND purpose='UNBOUND' AND uploaded_by=#{actor}
            """)
    int bind(
            @Param("file") long file,
            @Param("actor") long actor,
            @Param("purpose") String purpose,
            @Param("art") Long art,
            @Param("show") Long show,
            @Param("loan") Long loan,
            @Param("handover") Long handover,
            @Param("incidentRecord") Long incidentRecord,
            @Param("consent") boolean consent);

    @Update(
            """
            UPDATE attachment SET public_authorized=0 WHERE artwork_id=#{id} AND purpose='ARTWORK_PROMO'
            """)
    void revokeArt(@Param("id") long id);

    @Update(
            """
            UPDATE attachment SET public_authorized=0 WHERE exhibition_id=#{id} AND purpose='EXHIBITION_COVER'
            """)
    void revokeCover(@Param("id") long id);

    @Select(
            """
            SELECT 'INCIDENT' kind,id,action,note,actor_id,created_at FROM incident_record WHERE incident_id=#{id} ORDER BY created_at,id
            """)
    List<Event> incidentEvents(@Param("id") long id);

    @Select(
            """
            SELECT f.id FROM attachment f JOIN incident_record r ON r.id=f.incident_record_id WHERE r.incident_id=#{id} ORDER BY f.id
            """)
    List<Long> incidentFiles(@Param("id") long id);

    @Select(
            """
            SELECT * FROM (SELECT 'STATUS' kind,s.id recordId,s.to_status action,s.remark note,s.actor_id actorId,s.occurred_at happenedAt FROM state_change_log s LEFT JOIN incident i ON i.id=s.incident_id WHERE s.loan_id=#{loan} OR i.loan_id=#{loan}
            UNION ALL SELECT 'PROCESS',id,action,note,actor_id,happened_at FROM processing_record WHERE loan_id=#{loan}
            UNION ALL SELECT 'HANDOVER',id,kind,note,recorded_by,happened_at FROM handover_record WHERE loan_id=#{loan}
            UNION ALL SELECT 'INCIDENT',id,action,note,actor_id,created_at FROM incident_record WHERE loan_id=#{loan}) history ORDER BY happenedAt DESC,kind,recordId DESC LIMIT #{size} OFFSET #{offset}
            """)
    List<Event> timeline(
            @Param("loan") long loan, @Param("offset") long offset, @Param("size") int size);

    @Select(
            """
            SELECT COUNT(*) FROM (SELECT 'STATUS' kind,s.id recordId,s.to_status action,s.remark note,s.actor_id actorId,s.occurred_at happenedAt FROM state_change_log s LEFT JOIN incident i ON i.id=s.incident_id WHERE s.loan_id=#{loan} OR i.loan_id=#{loan}
            UNION ALL SELECT 'PROCESS',id,action,note,actor_id,happened_at FROM processing_record WHERE loan_id=#{loan}
            UNION ALL SELECT 'HANDOVER',id,kind,note,recorded_by,happened_at FROM handover_record WHERE loan_id=#{loan}
            UNION ALL SELECT 'INCIDENT',id,action,note,actor_id,created_at FROM incident_record WHERE loan_id=#{loan}) history
            """)
    int timelineCount(@Param("loan") long loan);
}
