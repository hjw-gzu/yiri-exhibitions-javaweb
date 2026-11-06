package cn.yiricezhan.service;

import static cn.yiricezhan.security.Role.ADMIN;
import static cn.yiricezhan.service.WorkflowRules.*;

import cn.yiricezhan.dto.StudioRequests;
import cn.yiricezhan.mapper.WorkflowMapper;
import cn.yiricezhan.vo.StudioViews.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import java.util.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ExhibitionService {
    private final WorkflowMapper db;
    private final WorkflowRules rules;
    private final LoanService loans;

    public ExhibitionService(WorkflowMapper db, WorkflowRules rules, LoanService loans) {
        this.db = db;
        this.rules = rules;
        this.loans = loans;
    }

    private Show readable(long id) {
        Show e = exists(db.getShow(id));
        if (!role(ADMIN)) rules.needCrew(e);
        return e;
    }

    public Readiness readiness(long id) {
        return inspect(readable(id));
    }

    private Readiness inspect(Show e) {
        List<Blocker> gaps = new ArrayList<>();
        var objects = db.planObjects(e.id());
        for (var item : objects) {
            if (Set.of("RETURNED", "REJECTED", "CANCELLED").contains(item.status())) continue;
            String reason =
                    switch (item.status()) {
                        case "SUBMITTED" -> "借展待审批";
                        case "APPROVED" -> "尚未办理入场交接";
                        case "RETURN_PENDING" -> "提前退展的实物尚未归还";
                        case "ON_DISPLAY" -> "已有展品处于展出状态，请核对展览阶段";
                        case "EXCEPTION" -> "异常尚待复核";
                        default -> null;
                    };
            if (reason != null) gaps.add(new Blocker(item.loanId(), item.title(), reason, "LOAN"));
            if (!Set.of("APPROVED", "RECEIVED", "INSTALLED").contains(item.status())) continue;
            if (!item.assigned())
                gaps.add(new Blocker(item.loanId(), item.title(), "尚未分配展位", "PLAN"));
            else {
                if (!item.labeled())
                    gaps.add(new Blocker(item.loanId(), item.title(), "展签为空", "PLAN"));
                if (!item.fitted() || !item.slotBooked())
                    gaps.add(new Blocker(item.loanId(), item.title(), "展位规格或档期需要核对", "PLAN"));
            }
            if (!item.exhibitBooked()
                    || !item.conditionStatus().equals("NORMAL")
                    || item.incidentOpen())
                gaps.add(new Blocker(item.loanId(), item.title(), "实物档期、物况或异常需要核对", "LOAN"));
            if (!item.status().equals("INSTALLED") || !item.installed() || !item.inCustody())
                gaps.add(new Blocker(item.loanId(), item.title(), "尚未完成接收与实际安装", "LOAN"));
        }
        if (objects.stream().noneMatch(x -> x.status().equals("INSTALLED")))
            gaps.add(new Blocker(null, e.title(), "至少需要一件已安装展品", "PLAN"));
        return new Readiness(
                gaps.isEmpty(),
                gaps.stream().map(b -> b.title() + " · " + b.reason()).toList(),
                gaps);
    }

    public Layout layout(long id) {
        var e = readable(id);
        return new Layout(
                e.layoutVersion(),
                db.layout(id),
                exists(db.getVenue(e.venueId())),
                db.planObjects(id),
                db.planHistory(id));
    }

    public Layout save(long id, StudioRequests.Layout d) {
        Show e = exists(db.lockShow(id));
        rules.needCurator(e);
        version(d.expectedLayoutVersion(), e.layoutVersion());
        state(e.status(), "COLLECTING");
        Map<Long, StudioRequests.Assignment> proposed = new TreeMap<>();
        Set<Long> slots = new TreeSet<>();
        for (var a : d.items()) {
            valid(proposed.put(a.loanId(), a) == null && slots.add(a.slotId()), "同一实物或展位不能重复分配");
        }
        Map<Long, Entry> previous = new HashMap<>();
        for (Entry old : db.layout(id)) previous.put(old.loanId(), old);
        Map<Long, Loan> candidates = new HashMap<>();
        for (Loan l : db.loans(id)) candidates.put(l.id(), l);
        // Lock destination slots in increasing ID order even across different exhibitions.
        Map<Long, Slot> locked = new HashMap<>();
        for (long slot : slots) locked.put(slot, exists(db.lockSlot(slot)));
        for (var a : proposed.values()) {
            Loan l = exists(candidates.get(a.loanId()));
            if (l.installed() || !Set.of("APPROVED", "RECEIVED").contains(l.status())) {
                var old = previous.get(l.id());
                guard(
                        old != null
                                && old.slotId() == a.slotId()
                                && old.labelText().equals(Objects.toString(a.labelText(), "")),
                        "已安装或挂起的实物须保留原有展位和展签");
                continue;
            }
            var slot = locked.get(a.slotId());
            LoanService.fit(slot, exists(db.getPiece(l.exhibitId())), e);
            Long occupying = db.occupied(slot.id());
            if (occupying != null && occupying != l.id()) conflict("展位上已有实际安装的实物");
        }
        Set<Long> keep = new HashSet<>();
        for (Entry old : previous.values()) {
            var l = exists(candidates.get(old.loanId()));
            var next = proposed.get(old.loanId());
            if (next != null
                    && next.slotId() == old.slotId()
                    && Objects.toString(next.labelText(), "").equals(old.labelText())) {
                keep.add(l.id());
                continue;
            }
            guard(
                    !l.installed() && Set.of("APPROVED", "RECEIVED").contains(l.status()),
                    "已安装或挂起的实物须保留原有分配");
            rules.releasePlan(l.id(), db.usedSlot(l.id(), old.slotId()) > 0, "策展方案调整");
        }
        for (var a : proposed.values()) {
            if (keep.contains(a.loanId())) continue;
            rules.reserve(candidates.get(a.loanId()), "SLOT", a.slotId());
            db.assign(
                    id,
                    a.loanId(),
                    a.slotId(),
                    Objects.toString(a.labelText(), ""),
                    e.layoutVersion() + 1,
                    user());
        }
        db.bumpLayout(id);
        return layout(id);
    }

    public Show transition(long id, UUID key, StudioRequests.Transition d) {
        Show e = exists(db.lockShow(id));
        rules.needCurator(e);
        version(d.expectedVersion(), e.version());
        List<Loan> rows = db.loans(id);
        String target =
                switch (d.action()) {
                    case "PUBLISH" -> {
                        state(e.status(), "DRAFT");
                        guard(
                                db.cover(id) > 0 && db.lockVenue(e.venueId()).enabled(),
                                "请上传公开封面并选择启用场地");
                        yield "COLLECTING";
                    }
                    case "MARK_READY", "START" -> {
                        boolean opening = d.action().equals("START");
                        state(e.status(), opening ? "READY" : "COLLECTING");
                        var check = inspect(e);
                        guard(check.ready(), String.join("；", check.issues()));
                        if (opening) {
                            guard(
                                    !rules.today().isBefore(e.openingDate())
                                            && !rules.today().isAfter(e.closingDate()),
                                    "今天不在开展日期内");
                            for (var l : rows)
                                if (l.status().equals("INSTALLED"))
                                    rules.change(l, "ON_DISPLAY", null, d.reason());
                        }
                        yield opening ? "ON_DISPLAY" : "READY";
                    }
                    case "REOPEN" -> {
                        state(e.status(), "READY");
                        yield "COLLECTING";
                    }
                    case "CANCEL" -> {
                        state(e.status(), "DRAFT", "COLLECTING");
                        guard(db.receivedCount(id) == 0, "已有实际接收，须走撤展流程");
                        for (var l : rows)
                            if (Set.of("SUBMITTED", "APPROVED").contains(l.status()))
                                loans.cancelBeforeReceipt(l, key, d.reason());
                        yield "CANCELLED";
                    }
                    case "START_DISMANTLING" -> {
                        state(e.status(), "ON_DISPLAY", "COLLECTING", "READY");
                        guard(db.receivedCount(id) > 0, "尚未收件，请使用取消展览");
                        for (var l : rows)
                            switch (l.status()) {
                                case "SUBMITTED", "APPROVED" ->
                                        loans.cancelBeforeReceipt(l, key, d.reason());
                                case "RECEIVED", "INSTALLED", "ON_DISPLAY" ->
                                        rules.change(l, "RETURN_PENDING", null, d.reason());
                                default -> {}
                            }
                        yield "DISMANTLING";
                    }
                    case "END" -> {
                        state(e.status(), "DISMANTLING");
                        guard(rows.stream().noneMatch(Loan::installed), "尚有未撤下实物");
                        yield "ENDED";
                    }
                    default ->
                            throw new cn.yiricezhan.common.BusinessException(
                                    400, "VALIDATION_ERROR", "未知展览操作");
                };
        db.transitionShow(id, target);
        rules.audit("EXHIBITION", id, e.status(), target, d.reason());
        return db.getShow(id);
    }
}
