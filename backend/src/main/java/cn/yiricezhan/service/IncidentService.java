package cn.yiricezhan.service;

import static cn.yiricezhan.security.Role.*;
import static cn.yiricezhan.service.WorkflowRules.*;

import cn.yiricezhan.dto.StudioRequests;
import cn.yiricezhan.mapper.*;
import cn.yiricezhan.vo.StudioViews.*;
import cn.yiricezhan.vo.Views.Page;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import java.util.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class IncidentService {
    private final WorkflowRules rules;
    private final WorkflowMapper db;
    private final StudioMapper data;

    public IncidentService(WorkflowRules rules, WorkflowMapper db, StudioMapper data) {
        this.rules = rules;
        this.db = db;
        this.data = data;
    }

    public Page<Incident> list(Long show, String status, String type, int page, int size) {
        cn.yiricezhan.validation.QueryValues.check(status, "status", "OPEN", "PROCESSING", "WAITING_REVIEW", "CLOSED");
        cn.yiricezhan.validation.QueryValues.check(type, "type", "DAMAGE", "MISSING_PART", "OTHER");
        long start = offset(page, size);
        String role = actor().role().name();
        return new Page<>(
                data.incidentList(role, user(), null, show, status, type, start, size),
                data.incidentCount(role, user(), null, show, status, type),
                page,
                size);
    }

    public IncidentDetail detail(long id) {
        var i = exists(db.getIncident(id));
        var loan = exists(db.getLoan(i.loanId()));
        rules.canRead(exists(db.getShow(loan.exhibitionId())), loan);
        return new IncidentDetail(i, db.incidentEvents(id), db.incidentFiles(id));
    }

    private void record(UUID key, Incident i, String action, String note, List<Long> files) {
        db.incidentRecord(
                i.id(), i.loanId(), action, user(), note, key + "|" + action + "|" + i.id());
        rules.bind(files, "INCIDENT", i.loanId(), null, db.lastId());
    }

    public IncidentDetail report(long loan, UUID key, StudioRequests.Report d) {
        var c = rules.lock(loan);
        rules.needCrew(c.show());
        version(d.expectedVersion(), c.loan().version());
        state(c.loan().status(), "RECEIVED", "INSTALLED", "ON_DISPLAY", "RETURN_PENDING");
        guard(db.openIncidents(loan) == 0, "此借展已有未结异常");
        db.report(code("IC"), loan, d.type(), d.description(), user());
        Incident i = db.getIncident(db.lastId());
        record(key, i, "REPORT", d.description(), d.attachmentIds());
        rules.change(c.loan(), "EXCEPTION", c.loan().status(), d.description());
        rules.audit("INCIDENT", i.id(), null, "OPEN", d.description());
        return detail(i.id());
    }

    public IncidentDetail act(long id, UUID key, StudioRequests.Record d) {
        var c = rules.lock(exists(db.parentLoan(id)));
        var i = exists(db.lockIncident(id));
        version(d.expectedVersion(), i.version());
        state(c.loan().status(), "EXCEPTION");
        state(i.status(), "OPEN", "PROCESSING", "WAITING_REVIEW");
        String target = i.status(),
                mode = i.resolutionMode(),
                condition = i.resolutionCondition(),
                proposal = i.resolutionNote(),
                note = d.content();
        Long assigned = i.assignedTo();
        switch (d.action()) {
            case "NOTE" -> {
                if (!role(PROVIDER)) rules.needCrew(c.show());
            }
            case "ASSIGN" -> {
                rules.needCrew(c.show());
                state(i.status(), "OPEN", "PROCESSING");
                valid(d.assignedTo() != null, "请指定处理人");
                assigned = d.assignedTo();
                String account = db.lockStaff(assigned);
                guard(
                        assigned == c.show().curatorId()
                                ? "CURATOR".equals(account)
                                : "STAFF".equals(account) && db.staff(c.show().id(), assigned) > 0,
                        "处理人不是本展有效成员");
                guard(rules.curator(c.show()) || assigned == user(), "现场人员只能认领本人");
                target = "PROCESSING";
            }
            case "SUBMIT_REVIEW" -> {
                rules.needCrew(c.show());
                state(i.status(), "PROCESSING");
                guard(
                        Objects.equals(assigned, user()) || rules.curator(c.show()),
                        "只有处理人或负责策展人可提交");
                valid(d.resolution() != null && d.resultCondition() != null, "请填写处置方式与拟定物况");
                guard(
                        !"RESTORE".equals(d.resolution()) || "NORMAL".equals(d.resultCondition()),
                        "恢复展览须为正常物况");
                target = "WAITING_REVIEW";
                mode = d.resolution();
                condition = d.resultCondition();
                proposal = note;
                note = note + " [" + mode + " / " + condition + "]";
            }
            default -> throw new IllegalArgumentException("Unsupported incident action");
        }
        db.reviseIncident(id, target, assigned, mode, condition, proposal, null);
        record(key, i, d.action(), note, d.attachmentIds());
        if (!i.status().equals(target)) rules.audit("INCIDENT", id, i.status(), target, note);
        return detail(id);
    }

    public IncidentDetail review(long id, UUID key, StudioRequests.Review d) {
        var c = rules.lock(exists(db.parentLoan(id)));
        rules.owner(c.loan());
        var i = exists(db.lockIncident(id));
        version(d.expectedVersion(), i.version());
        version(d.expectedLoanVersion(), c.loan().version());
        state(i.status(), "WAITING_REVIEW");
        state(c.loan().status(), "EXCEPTION");
        String target = d.accepted() ? "CLOSED" : "PROCESSING";
        String action = d.accepted() ? "REVIEW_ACCEPT" : "REVIEW_REJECT";
        if (d.accepted()) {
            if (!c.piece().conditionStatus().equals(i.resolutionCondition())) {
                db.condition(c.piece().id(), i.resolutionCondition(), d.remark());
                rules.audit(
                        "EXHIBIT",
                        c.piece().id(),
                        c.piece().conditionStatus(),
                        i.resolutionCondition(),
                        d.remark());
            }
            String restored = restore(c, i);
            rules.change(c.loan(), restored, null, d.remark());
        }
        db.reviseIncident(
                id,
                target,
                i.assignedTo(),
                i.resolutionMode(),
                i.resolutionCondition(),
                i.resolutionNote(),
                d.accepted() ? user() : null);
        record(key, i, action, d.remark(), List.of());
        rules.audit("INCIDENT", id, i.status(), target, d.remark());
        return detail(id);
    }

    private String restore(WorkflowRules.Context c, Incident i) {
        if (i.resolutionMode().equals("RETURN")
                || Set.of("DISMANTLING", "ENDED").contains(c.show().status()))
            return "RETURN_PENDING";
        String from = c.loan().suspendedFromStatus();
        if (Set.of("INSTALLED", "ON_DISPLAY").contains(from)) {
            if (!c.loan().installed()) return "RETURN_PENDING";
            Slot slot = exists(db.lockSlot(c.loan().installedSlotId()));
            LoanService.fit(slot, c.piece(), c.show());
            guard(
                    db.layout(c.show().id()).stream()
                                    .anyMatch(
                                            a ->
                                                    a.loanId() == c.loan().id()
                                                            && a.slotId() == slot.id())
                            && db.reservedDays(
                                            c.loan().id(),
                                            "SLOT",
                                            slot.id(),
                                            rules.today(),
                                            rules.today())
                                    == 1,
                    "当前展位不满足恢复条件");
        }
        return from;
    }
}
