package cn.yiricezhan.service;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.mapper.CatalogMapper;
import cn.yiricezhan.security.*;
import cn.yiricezhan.vo.Views;

import org.springframework.stereotype.Service;

import java.sql.Date;
import java.time.*;
import java.util.*;

@Service
public class CatalogService {
    private final CatalogMapper mapper;
    private final Clock clock;

    public CatalogService(CatalogMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    public boolean healthy() {
        try {
            return Integer.valueOf(1).equals(mapper.ping());
        } catch (RuntimeException e) {
            return false;
        }
    }

    public Views.Page<Views.PublicExhibition> publicList(
            int page, int size, String keyword, LocalDate from, LocalDate to) {
        var q = query(page, size, keyword, from, to);
        return new Views.Page<>(
                mapper.publicExhibitions(q).stream().map(r -> publicView(r, List.of())).toList(),
                mapper.countPublicExhibitions(q),
                page,
                size);
    }

    /** 展名、城市、场地和已授权图录共用公开可见性规则。 */
    public List<Views.PublicExhibition> searchPublic(String keyword) {
        return mapper.searchPublic(Map.of("keyword", keyword)).stream()
                .map(r -> publicView(r, List.of()))
                .toList();
    }

    public Views.PublicExhibition publicDetail(long id) {
        var q = new HashMap<String, Object>();
        q.put("id", id);
        var row = mapper.publicExhibition(q);
        if (row == null) throw BusinessException.missing();
        var works =
                mapper.publicArtworks(q).stream()
                        .map(
                                r ->
                                        new Views.PublicArtwork(
                                                s(r, "id"),
                                                s(r, "title"),
                                                s(r, "authorName"),
                                                s(r, "category"),
                                                media(r, "imageId"),
                                                (int) n(r, "widthMm"),
                                                (int) n(r, "heightMm"),
                                                s(r, "sourceUrl"),
                                                s(r, "sourceCredit")))
                        .toList();
        return publicView(row, works);
    }

    public Views.Page<Views.Exhibition> exhibitions(
            int page, int size, String keyword, String status, LocalDate from, LocalDate to) {
        validEnum(
                status,
                Set.of(
                        "DRAFT",
                        "COLLECTING",
                        "READY",
                        "ON_DISPLAY",
                        "DISMANTLING",
                        "ENDED",
                        "CANCELLED"));
        var q = query(page, size, keyword, from, to);
        scope(q);
        q.put("status", status);
        return new Views.Page<>(
                mapper.exhibitions(q).stream()
                        .map(
                                r ->
                                        new Views.Exhibition(
                                                s(r, "id"),
                                                s(r, "code"),
                                                s(r, "title"),
                                                s(r, "venueName"),
                                                d(r, "entryDate"),
                                                d(r, "openingDate"),
                                                d(r, "closingDate"),
                                                d(r, "returnDueDate"),
                                                s(r, "status"),
                                                (int) n(r, "version"),
                                                (int) n(r, "layoutVersion"),
                                                media(r, "coverId")))
                        .toList(),
                mapper.countExhibitions(q),
                page,
                size);
    }

    public Views.Page<Views.Loan> loans(
            int page,
            int size,
            String keyword,
            String status,
            Long exhibitionId,
            LocalDate from,
            LocalDate to,
            Boolean overdue) {
        validEnum(status, new HashSet<>(LOAN_STATES));
        var q = query(page, size, keyword, from, to);
        scope(q);
        q.put("status", status);
        q.put("exhibitionId", exhibitionId);
        q.put("overdue", overdue);
        return new Views.Page<>(
                mapper.loans(q).stream().map(this::loanView).toList(),
                mapper.countLoans(q),
                page,
                size);
    }

    public Views.Loan loan(long id) {
        var q = query(1, 1, null, null, null);
        scope(q);
        q.put("id", id);
        var r = mapper.loan(q);
        if (r == null) throw BusinessException.missing();
        return loanView(r);
    }

    public Views.StateStats states(Long exhibitionId, LocalDate from, LocalDate to) {
        var q = query(1, 1, null, from, to);
        scope(q);
        q.put("exhibitionId", exhibitionId);
        var rows = mapper.loanStates(q);
        Map<String, Long> counts = new HashMap<>();
        rows.forEach(r -> counts.put(s(r, "status"), n(r, "count")));
        return new Views.StateStats(
                counts.values().stream().mapToLong(Long::longValue).sum(),
                LOAN_STATES.stream()
                        .map(s -> new Views.StateCount(s, counts.getOrDefault(s, 0L)))
                        .toList());
    }

    public Views.Operations operations(Long exhibitionId, LocalDate from, LocalDate to) {
        var q = query(1, 1, null, from, to);
        scope(q);
        q.put("exhibitionId", exhibitionId);
        var r = mapper.operations(q);
        return new Views.Operations(
                n(r, "total"),
                n(r, "received"),
                n(r, "returned"),
                n(r, "overdue"),
                n(r, "openIncidents"));
    }

    private Map<String, Object> query(
            int page, int size, String keyword, LocalDate from, LocalDate to) {
        if (page < 1
                || size < 1
                || size > 100
                || (long) (page - 1) * size > Integer.MAX_VALUE
                || (from != null && to != null && from.isAfter(to)))
            throw new BusinessException(400, "VALIDATION_ERROR", "分页或日期范围不合法");
        var q = new HashMap<String, Object>();
        q.put("keyword", keyword);
        q.put("from", from);
        q.put("to", to);
        q.put("offset", (page - 1) * size);
        q.put("size", size);
        q.put("today", LocalDate.now(clock.withZone(ZoneId.of("Asia/Shanghai"))));
        return q;
    }

    private void scope(Map<String, Object> q) {
        Actor a = CurrentUser.require();
        q.put("userId", a.id());
        q.put("role", a.role().name());
    }

    private void validEnum(String value, Set<String> allowed) {
        if (value != null && !allowed.contains(value))
            throw new BusinessException(400, "VALIDATION_ERROR", "状态参数不合法");
    }

    private Views.PublicExhibition publicView(
            Map<String, Object> r, List<Views.PublicArtwork> works) {
        return new Views.PublicExhibition(
                s(r, "id"),
                s(r, "code"),
                s(r, "title"),
                s(r, "introduction"),
                s(r, "venueName"),
                s(r, "city"),
                s(r, "address"),
                d(r, "openingDate"),
                d(r, "closingDate"),
                s(r, "status"),
                media(r, "coverId"),
                n(r, "artworkCount"),
                works);
    }

    private Views.Loan loanView(Map<String, Object> r) {
        return new Views.Loan(
                s(r, "id"),
                s(r, "orderNo"),
                s(r, "exhibitionId"),
                s(r, "exhibitionTitle"),
                s(r, "exhibitId"),
                s(r, "exhibitCode"),
                s(r, "artworkTitle"),
                s(r, "providerName"),
                s(r, "status"),
                s(r, "conditionStatus"),
                n(r, "isInstalled") == 1,
                d(r, "entryDate"),
                d(r, "returnDueDate"),
                (int) n(r, "version"),
                s(r, "applicationNote"),
                s(r, "custodianName"),
                s(r, "slotName"));
    }

    public static String s(Map<String, Object> r, String k) {
        Object v = r.get(k);
        return v == null ? null : v.toString();
    }

    public static long n(Map<String, Object> r, String k) {
        Object v = r.get(k);
        if (v instanceof Boolean value) return value ? 1 : 0;
        return v == null ? 0 : ((Number) v).longValue();
    }

    private static LocalDate d(Map<String, Object> r, String k) {
        Object v = r.get(k);
        if (v == null) return null;
        if (v instanceof LocalDate day) return day;
        if (v instanceof Date day) return day.toLocalDate();
        return LocalDate.parse(v.toString().substring(0, 10));
    }

    private static String media(Map<String, Object> r, String k) {
        String id = s(r, k);
        return id == null ? null : "/api/public/media/" + id;
    }

    private static final List<String> LOAN_STATES =
            List.of(
                    "SUBMITTED",
                    "APPROVED",
                    "REJECTED",
                    "CANCELLED",
                    "RECEIVED",
                    "INSTALLED",
                    "ON_DISPLAY",
                    "RETURN_PENDING",
                    "RETURNED",
                    "EXCEPTION");
}
