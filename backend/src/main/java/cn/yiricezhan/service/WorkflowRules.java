package cn.yiricezhan.service;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.mapper.WorkflowMapper;
import cn.yiricezhan.security.*;
import cn.yiricezhan.vo.StudioViews.*;

import org.slf4j.*;
import org.springframework.stereotype.Component;

import java.time.*;
import java.util.*;

@Component
public class WorkflowRules {
    private static final Logger LOG = LoggerFactory.getLogger(WorkflowRules.class);
    final WorkflowMapper db;
    final Clock clock;

    public WorkflowRules(WorkflowMapper db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    LocalDate today() {
        return LocalDate.now(clock.withZone(ZoneId.of("Asia/Shanghai")));
    }

    static Actor actor() {
        return CurrentUser.require();
    }

    static long user() {
        return actor().id();
    }

    static boolean role(Role role) {
        return actor().role() == role;
    }

    static void roles(Role... allowed) {
        if (!Arrays.asList(allowed).contains(actor().role()))
            throw new BusinessException(403, "FORBIDDEN", "当前角色无权执行此操作");
    }

    static void guard(boolean ok, String note) {
        if (!ok) throw BusinessException.guard(note);
    }

    static void valid(boolean ok, String note) {
        if (!ok) throw new BusinessException(400, "VALIDATION_ERROR", note);
    }

    static void state(String actual, String... allowed) {
        if (!Arrays.asList(allowed).contains(actual))
            throw new BusinessException(409, "STATE_CONFLICT", "当前状态 " + actual + " 不允许此操作");
    }

    static void version(Integer expected, int actual) {
        valid(expected != null, "请提交当前版本号");
        if (expected != actual)
            throw new BusinessException(409, "VERSION_CONFLICT", "记录已经更新，请刷新后再操作");
    }

    static void conflict(String note) {
        throw new BusinessException(409, "RESOURCE_CONFLICT", note);
    }

    static <T> T exists(T value) {
        if (value == null) throw BusinessException.missing();
        return value;
    }

    static long offset(int page, int size) {
        valid(page > 0 && size > 0 && size <= 100, "页码或每页数量无效");
        return (long) (page - 1) * size;
    }

    static String code(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
    }

    boolean curator(Show show) {
        return role(Role.CURATOR) && show.curatorId() == user();
    }

    boolean crew(Show show) {
        return curator(show) || role(Role.STAFF) && db.staff(show.id(), user()) > 0;
    }

    void needCurator(Show show) {
        roles(Role.CURATOR);
        if (!curator(show)) throw BusinessException.missing();
    }

    void needCrew(Show show) {
        roles(Role.CURATOR, Role.STAFF);
        if (!crew(show)) throw BusinessException.missing();
    }

    void owner(Loan loan) {
        roles(Role.PROVIDER);
        if (loan.providerId() != user()) throw BusinessException.missing();
    }

    void canRead(Show show, Loan loan) {
        if (!(role(Role.ADMIN) || crew(show) || role(Role.PROVIDER) && loan.providerId() == user()))
            throw BusinessException.missing();
    }

    record Context(Show show, Loan loan, Piece piece) {}

    // Always lock the exhibition before its loan, then the physical object. InnoDB holds these
    // through commit.
    Context lock(long id) {
        Show show = exists(db.lockShow(exists(db.parentShow(id))));
        Loan loan = exists(db.lockLoan(id));
        canRead(show, loan);
        return new Context(show, loan, exists(db.lockPiece(loan.exhibitId())));
    }

    void audit(String kind, long id, String before, String after, String note) {
        db.log(
                kind,
                "EXHIBITION".equals(kind) ? id : null,
                "LOAN".equals(kind) ? id : null,
                "INCIDENT".equals(kind) ? id : null,
                "EXHIBIT".equals(kind) ? id : null,
                before,
                after,
                user(),
                note);
        long operator = user();
        org.springframework.transaction.support.TransactionSynchronizationManager
                .registerSynchronization(
                        new org.springframework.transaction.support.TransactionSynchronization() {
                            public void afterCommit() {
                                LOG.info(
                                        "state change kind={} id={} from={} to={} actor={}",
                                        kind,
                                        id,
                                        before,
                                        after,
                                        operator);
                            }
                        });
    }

    void change(Loan loan, String target, String suspended, String why) {
        version(1, db.changeLoan(loan.id(), loan.version(), target, suspended));
        audit("LOAN", loan.id(), loan.status(), target, why);
    }

    void process(UUID key, long loan, String action, Long slot, Long from, Long to, String why) {
        db.process(loan, action, user(), slot, from, to, why, key + "|" + action + "|" + loan);
    }

    void reserve(Loan loan, String type, Long slot) {
        try {
            Set<LocalDate> retained =
                    slot == null ? Set.of() : new HashSet<>(db.retainedDays(loan.id(), slot));
            var days =
                    loan.entryDate()
                            .datesUntil(loan.returnDueDate().plusDays(1))
                            .filter(d -> !retained.contains(d))
                            .toList();
            if (!days.isEmpty())
                db.reserveDays(
                        loan.id(),
                        type,
                        slot == null ? loan.exhibitId() : null,
                        slot,
                        days,
                        user());
        } catch (org.springframework.dao.DuplicateKeyException e) {
            conflict("同一资源在所选日期已被占用");
        }
    }

    void releasePlan(long loan, boolean used, String reason) {
        Entry assignment = db.activeEntry(loan);
        if (assignment == null) return;
        boolean physicallyUsed = used || db.usedSlot(loan, assignment.slotId()) > 0;
        db.releaseSlot(loan, assignment.slotId(), physicallyUsed ? today() : null, user(), reason);
        db.unassign(loan, reason);
    }

    void bind(List<Long> ids, String purpose, long loan, Long handover, Long record) {
        if (ids == null) return;
        valid(new HashSet<>(ids).size() == ids.size(), "附件不可重复");
        for (long id : ids)
            bound(db.bind(id, user(), purpose, null, null, loan, handover, record, false));
    }

    static void bound(int rows) {
        if (rows != 1)
            throw new BusinessException(409, "FILE_BINDING_CONFLICT", "附件不存在、已绑定或不属于当前账号");
    }

    static void dates(LocalDate start, LocalDate end) {
        valid(
                start != null
                        && end != null
                        && !end.isBefore(start)
                        && !end.isAfter(start.plusYears(1)),
                "日期区间必须有效，最长一年");
    }
}
