package cn.yiricezhan.mapper;

import cn.yiricezhan.dto.StudioRequests;
import cn.yiricezhan.vo.StudioViews.*;

import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface StudioMapper {
    @Delete("""
            DELETE FROM artwork
            WHERE id = #{id} AND owner_id = #{owner} AND version = #{version}
              AND NOT EXISTS (SELECT 1 FROM exhibit WHERE artwork_id = #{id})
              AND NOT EXISTS (SELECT 1 FROM attachment WHERE artwork_id = #{id})
            """)
    int deleteUnusedArt(@Param("id") long id, @Param("owner") long owner, @Param("version") int version);

    @Select("""
        SELECT MIN(f.id) FROM attachment f
        JOIN exhibition e ON e.id=f.exhibition_id JOIN venue v ON v.id=e.venue_id
        WHERE e.id=#{id} AND f.purpose='EXHIBITION_COVER'
        AND f.public_authorized=1 AND f.bound_at IS NOT NULL
        AND e.is_public=1 AND e.status NOT IN ('DRAFT','CANCELLED') AND v.enabled=1
        """)
    Long publicCover(long id);

    @Select("SELECT v.name FROM venue v JOIN exhibition e ON e.venue_id=v.id WHERE e.id=#{id}")
    String showVenue(long id);

    @Select("""
        SELECT CAST(u.id AS CHAR) AS id, u.display_name AS displayName
        FROM exhibition_member m JOIN sys_user u ON u.id=m.user_id
        WHERE m.exhibition_id=#{id} AND m.enabled=1 AND u.enabled=1 AND u.role='STAFF'
        ORDER BY u.id
        """)
    List<cn.yiricezhan.vo.Views.StaffCandidate> namedMembers(long id);
    @Select(
            """
            SELECT a.id,a.owner_id,a.title,a.author_name,a.category,a.description,a.enabled,a.version,a.source_url,a.source_credit FROM artwork a WHERE (#{role}='ADMIN' OR a.owner_id=#{user} AND #{role}='PROVIDER' OR EXISTS(SELECT 1 FROM exhibit x JOIN loan_order l ON l.exhibit_id=x.id JOIN exhibition e ON e.id=l.exhibition_id WHERE x.artwork_id=a.id AND (#{role}='ADMIN' OR (#{role}='CURATOR' AND e.curator_id=#{user}) OR (#{role}='STAFF' AND EXISTS(SELECT 1 FROM exhibition_member m WHERE m.exhibition_id=e.id AND m.user_id=#{user} AND m.enabled=1)) OR (#{role}='PROVIDER' AND l.provider_id=#{user})))) AND (#{word} IS NULL OR a.title LIKE CONCAT('%',#{word},'%')) AND (#{enabled} IS NULL OR a.enabled=#{enabled}) AND (#{id} IS NULL OR a.id=#{id}) ORDER BY a.id DESC LIMIT #{size} OFFSET #{offset}
            """)
    List<Art> artList(
            @Param("role") String role,
            @Param("user") long user,
            @Param("id") Long id,
            @Param("word") String word,
            @Param("enabled") Boolean enabled,
            @Param("offset") long offset,
            @Param("size") int size);

    @Select(
            """
            SELECT COUNT(*) FROM artwork a WHERE (#{role}='ADMIN' OR a.owner_id=#{user} AND #{role}='PROVIDER' OR EXISTS(SELECT 1 FROM exhibit x JOIN loan_order l ON l.exhibit_id=x.id JOIN exhibition e ON e.id=l.exhibition_id WHERE x.artwork_id=a.id AND (#{role}='ADMIN' OR (#{role}='CURATOR' AND e.curator_id=#{user}) OR (#{role}='STAFF' AND EXISTS(SELECT 1 FROM exhibition_member m WHERE m.exhibition_id=e.id AND m.user_id=#{user} AND m.enabled=1)) OR (#{role}='PROVIDER' AND l.provider_id=#{user})))) AND (#{word} IS NULL OR a.title LIKE CONCAT('%',#{word},'%')) AND (#{enabled} IS NULL OR a.enabled=#{enabled}) AND (#{id} IS NULL OR a.id=#{id})
            """)
    long artCount(
            @Param("role") String role,
            @Param("user") long user,
            @Param("id") Long id,
            @Param("word") String word,
            @Param("enabled") Boolean enabled);

    @Select(
            """
            SELECT x.id,x.artwork_id,x.owner_id,x.code,x.width_mm,x.height_mm,x.display_method,x.condition_status,x.condition_note,x.custodian_user_id,x.current_loan_id,x.enabled,x.version FROM exhibit x WHERE (#{role}='ADMIN' OR x.owner_id=#{user} AND #{role}='PROVIDER' OR EXISTS(SELECT 1 FROM loan_order l JOIN exhibition e ON e.id=l.exhibition_id WHERE l.exhibit_id=x.id AND (#{role}='ADMIN' OR (#{role}='CURATOR' AND e.curator_id=#{user}) OR (#{role}='STAFF' AND EXISTS(SELECT 1 FROM exhibition_member m WHERE m.exhibition_id=e.id AND m.user_id=#{user} AND m.enabled=1)) OR (#{role}='PROVIDER' AND l.provider_id=#{user})))) AND (#{art} IS NULL OR x.artwork_id=#{art}) AND (#{condition} IS NULL OR x.condition_status=#{condition}) AND (#{start} IS NULL OR (x.enabled=1 AND x.condition_status='NORMAL' AND x.current_loan_id IS NULL AND NOT EXISTS(SELECT 1 FROM resource_reservation r WHERE r.exhibit_id=x.id AND r.released_at IS NULL AND r.reserved_date BETWEEN #{start} AND #{end}))) AND (#{id} IS NULL OR x.id=#{id}) ORDER BY x.id DESC LIMIT #{size} OFFSET #{offset}
            """)
    List<Piece> pieceList(
            @Param("role") String role,
            @Param("user") long user,
            @Param("id") Long id,
            @Param("art") Long art,
            @Param("condition") String condition,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end,
            @Param("offset") long offset,
            @Param("size") int size);

    @Select(
            """
            SELECT COUNT(*) FROM exhibit x WHERE (#{role}='ADMIN' OR x.owner_id=#{user} AND #{role}='PROVIDER' OR EXISTS(SELECT 1 FROM loan_order l JOIN exhibition e ON e.id=l.exhibition_id WHERE l.exhibit_id=x.id AND (#{role}='ADMIN' OR (#{role}='CURATOR' AND e.curator_id=#{user}) OR (#{role}='STAFF' AND EXISTS(SELECT 1 FROM exhibition_member m WHERE m.exhibition_id=e.id AND m.user_id=#{user} AND m.enabled=1)) OR (#{role}='PROVIDER' AND l.provider_id=#{user})))) AND (#{art} IS NULL OR x.artwork_id=#{art}) AND (#{condition} IS NULL OR x.condition_status=#{condition}) AND (#{start} IS NULL OR (x.enabled=1 AND x.condition_status='NORMAL' AND x.current_loan_id IS NULL AND NOT EXISTS(SELECT 1 FROM resource_reservation r WHERE r.exhibit_id=x.id AND r.released_at IS NULL AND r.reserved_date BETWEEN #{start} AND #{end}))) AND (#{id} IS NULL OR x.id=#{id})
            """)
    long pieceCount(
            @Param("role") String role,
            @Param("user") long user,
            @Param("id") Long id,
            @Param("art") Long art,
            @Param("condition") String condition,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Select(
            """
            SELECT v.id,v.name,v.city,v.address,v.description,v.plan_width_mm,v.plan_height_mm,v.enabled,v.version FROM venue v WHERE (#{role}='ADMIN' OR #{role}='CURATOR' AND v.enabled=1 OR #{role}='STAFF' AND EXISTS(SELECT 1 FROM exhibition e JOIN exhibition_member m ON m.exhibition_id=e.id WHERE e.venue_id=v.id AND m.user_id=#{user} AND m.enabled=1)) AND (#{word} IS NULL OR v.name LIKE CONCAT('%',#{word},'%')) AND (#{enabled} IS NULL OR v.enabled=#{enabled}) AND (#{id} IS NULL OR v.id=#{id}) ORDER BY v.id DESC LIMIT #{size} OFFSET #{offset}
            """)
    List<Venue> venueList(
            @Param("role") String role,
            @Param("user") long user,
            @Param("id") Long id,
            @Param("word") String word,
            @Param("enabled") Boolean enabled,
            @Param("offset") long offset,
            @Param("size") int size);

    @Select(
            """
            SELECT COUNT(*) FROM venue v WHERE (#{role}='ADMIN' OR #{role}='CURATOR' AND v.enabled=1 OR #{role}='STAFF' AND EXISTS(SELECT 1 FROM exhibition e JOIN exhibition_member m ON m.exhibition_id=e.id WHERE e.venue_id=v.id AND m.user_id=#{user} AND m.enabled=1)) AND (#{word} IS NULL OR v.name LIKE CONCAT('%',#{word},'%')) AND (#{enabled} IS NULL OR v.enabled=#{enabled}) AND (#{id} IS NULL OR v.id=#{id})
            """)
    long venueCount(
            @Param("role") String role,
            @Param("user") long user,
            @Param("id") Long id,
            @Param("word") String word,
            @Param("enabled") Boolean enabled);

    @Select(
            """
            SELECT i.id,i.loan_id,i.incident_type,i.description,i.status,i.assigned_to,i.resolution_mode,i.resolution_condition,i.resolution_note,i.version FROM incident i JOIN loan_order l ON l.id=i.loan_id JOIN exhibition e ON e.id=l.exhibition_id WHERE (#{role}='ADMIN' OR (#{role}='CURATOR' AND e.curator_id=#{user}) OR (#{role}='STAFF' AND EXISTS(SELECT 1 FROM exhibition_member m WHERE m.exhibition_id=e.id AND m.user_id=#{user} AND m.enabled=1)) OR (#{role}='PROVIDER' AND l.provider_id=#{user})) AND (#{show} IS NULL OR e.id=#{show}) AND (#{status} IS NULL OR i.status=#{status}) AND (#{type} IS NULL OR i.incident_type=#{type}) AND (#{id} IS NULL OR i.id=#{id}) ORDER BY i.id DESC LIMIT #{size} OFFSET #{offset}
            """)
    List<Incident> incidentList(
            @Param("role") String role,
            @Param("user") long user,
            @Param("id") Long id,
            @Param("show") Long show,
            @Param("status") String status,
            @Param("type") String type,
            @Param("offset") long offset,
            @Param("size") int size);

    @Select(
            """
            SELECT COUNT(*) FROM incident i JOIN loan_order l ON l.id=i.loan_id JOIN exhibition e ON e.id=l.exhibition_id WHERE (#{role}='ADMIN' OR (#{role}='CURATOR' AND e.curator_id=#{user}) OR (#{role}='STAFF' AND EXISTS(SELECT 1 FROM exhibition_member m WHERE m.exhibition_id=e.id AND m.user_id=#{user} AND m.enabled=1)) OR (#{role}='PROVIDER' AND l.provider_id=#{user})) AND (#{show} IS NULL OR e.id=#{show}) AND (#{status} IS NULL OR i.status=#{status}) AND (#{type} IS NULL OR i.incident_type=#{type}) AND (#{id} IS NULL OR i.id=#{id})
            """)
    long incidentCount(
            @Param("role") String role,
            @Param("user") long user,
            @Param("id") Long id,
            @Param("show") Long show,
            @Param("status") String status,
            @Param("type") String type);

    @Insert(
            """
            INSERT INTO venue(name,city,address,description,plan_width_mm,plan_height_mm,enabled) VALUES(#{d.name},#{d.city},#{d.address},COALESCE(#{d.description},''),#{d.planWidthMm},#{d.planHeightMm},COALESCE(#{d.enabled},1))
            """)
    void createVenue(@Param("d") StudioRequests.Venue d);

    @Update(
            """
            UPDATE venue SET name=#{d.name},
            city=#{d.city},
            address=#{d.address},
            description=COALESCE(#{d.description},''),
            plan_width_mm=#{d.planWidthMm},
            plan_height_mm=#{d.planHeightMm},
            enabled=COALESCE(#{d.enabled},enabled),version=version+1 WHERE id=#{id} AND version=#{d.expectedVersion}
            """)
    int updateVenue(@Param("id") long id, @Param("d") StudioRequests.Venue d);

    @Insert(
            """
            INSERT INTO display_slot(venue_id,code,name,x_mm,y_mm,max_width_mm,max_height_mm,display_method,enabled) VALUES(#{parent},#{d.code},#{d.name},#{d.xMm},#{d.yMm},#{d.maxWidthMm},#{d.maxHeightMm},#{d.displayMethod},COALESCE(#{d.enabled},1))
            """)
    void createSlot(@Param("d") StudioRequests.Slot d, @Param("parent") long parent);

    @Update(
            """
            UPDATE display_slot SET code=#{d.code},
            name=#{d.name},
            x_mm=#{d.xMm},
            y_mm=#{d.yMm},
            max_width_mm=#{d.maxWidthMm},
            max_height_mm=#{d.maxHeightMm},
            display_method=#{d.displayMethod},
            enabled=COALESCE(#{d.enabled},enabled),version=version+1 WHERE id=#{id} AND version=#{d.expectedVersion}
            """)
    int updateSlot(@Param("id") long id, @Param("d") StudioRequests.Slot d);

    @Insert(
            """
            INSERT INTO artwork(owner_id,title,author_name,category,description,enabled,source_url,source_credit) VALUES(#{parent},#{d.title},#{d.authorName},#{d.category},COALESCE(#{d.description},''),COALESCE(#{d.enabled},1),COALESCE(#{d.sourceUrl},''),COALESCE(#{d.sourceCredit},''))
            """)
    void createArt(@Param("d") StudioRequests.Art d, @Param("parent") long parent);

    @Update(
            """
            UPDATE artwork SET title=#{d.title},
            source_url=COALESCE(#{d.sourceUrl},source_url),source_credit=COALESCE(#{d.sourceCredit},source_credit),
            author_name=#{d.authorName},
            category=#{d.category},
            description=COALESCE(#{d.description},''),
            enabled=COALESCE(#{d.enabled},enabled),version=version+1 WHERE id=#{id} AND version=#{d.expectedVersion}
            """)
    int updateArt(@Param("id") long id, @Param("d") StudioRequests.Art d);

    @Insert(
            """
            INSERT INTO exhibit(owner_id,custodian_user_id,artwork_id,code,width_mm,height_mm,display_method,condition_note,enabled) VALUES(#{parent},#{parent},#{d.artworkId},#{d.code},#{d.widthMm},#{d.heightMm},#{d.displayMethod},COALESCE(#{d.conditionNote},''),COALESCE(#{d.enabled},1))
            """)
    void createPiece(@Param("d") StudioRequests.Piece d, @Param("parent") long parent);

    @Update(
            """
            UPDATE exhibit SET artwork_id=#{d.artworkId},
            code=#{d.code},
            width_mm=#{d.widthMm},
            height_mm=#{d.heightMm},
            display_method=#{d.displayMethod},
            condition_note=COALESCE(#{d.conditionNote},''),
            enabled=COALESCE(#{d.enabled},enabled),version=version+1 WHERE id=#{id} AND version=#{d.expectedVersion}
            """)
    int updatePiece(@Param("id") long id, @Param("d") StudioRequests.Piece d);

    @Insert(
            """
            INSERT INTO exhibition(curator_id,code,title,venue_id,entry_date,opening_date,closing_date,return_due_date,introduction) VALUES(#{parent},#{code},#{d.title},#{d.venueId},#{d.entryDate},#{d.openingDate},#{d.closingDate},#{d.returnDueDate},COALESCE(#{d.introduction},''))
            """)
    void createShow(
            @Param("d") StudioRequests.Show d,
            @Param("parent") long parent,
            @Param("code") String code);

    @Update(
            """
            UPDATE exhibition SET title=#{d.title},
            venue_id=#{d.venueId},
            entry_date=#{d.entryDate},
            opening_date=#{d.openingDate},
            closing_date=#{d.closingDate},
            return_due_date=#{d.returnDueDate},
            introduction=COALESCE(#{d.introduction},''),version=version+1 WHERE id=#{id} AND version=#{d.expectedVersion}
            """)
    int updateShow(@Param("id") long id, @Param("d") StudioRequests.Show d);

    @Select(
            """
            SELECT COUNT(*) FROM loan_order WHERE exhibit_id=#{id} AND status NOT IN ('CANCELLED','REJECTED','RETURNED')
            """)
    int activePiece(@Param("id") long id);

    @Select(
            """
            SELECT COUNT(*) FROM loan_order WHERE exhibit_id=#{id}
            """)
    int usedPiece(@Param("id") long id);

    @Select(
            """
            SELECT COUNT(*) FROM loan_order l JOIN exhibit x ON x.id=l.exhibit_id WHERE x.artwork_id=#{id} AND l.status NOT IN ('CANCELLED','REJECTED','RETURNED')
            """)
    int activeArt(@Param("id") long id);

    @Select(
            """
            SELECT COUNT(*) FROM exhibition WHERE venue_id=#{id} AND status NOT IN ('ENDED','CANCELLED')
            """)
    int usedVenue(@Param("id") long id);

    @Select(
            """
            SELECT COUNT(*) FROM display_slot WHERE venue_id=#{venue} AND (x_mm>#{width} OR y_mm>#{height})
            """)
    int outlyingSlots(
            @Param("venue") long venue, @Param("width") int width, @Param("height") int height);

    @Select(
            """
            SELECT (SELECT COUNT(*) FROM resource_reservation WHERE slot_id=#{id} AND released_at IS NULL AND reserved_date>=#{today})+(SELECT COUNT(*) FROM layout_assignment WHERE active_slot_id=#{id})
            """)
    int busySlot(@Param("id") long id, @Param("today") LocalDate today);

    @Select(
            """
            SELECT DISTINCT s.id FROM display_slot s WHERE s.venue_id=#{venue} AND (s.enabled=0 OR EXISTS(SELECT 1 FROM resource_reservation r JOIN loan_order l ON l.id=r.loan_id WHERE r.active_slot_id=s.id AND r.reserved_date BETWEEN #{start} AND #{end} AND (#{show} IS NULL OR l.exhibition_id<>#{show})) OR EXISTS(SELECT 1 FROM loan_order l WHERE l.active_installed_slot_id=s.id AND (#{show} IS NULL OR l.exhibition_id<>#{show})))
            """)
    List<Long> unavailableSlots(
            @Param("venue") long venue,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end,
            @Param("show") Long show);
}
