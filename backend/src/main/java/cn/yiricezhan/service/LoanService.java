package cn.yiricezhan.service;

import static cn.yiricezhan.service.WorkflowRules.*;

import cn.yiricezhan.dto.StudioRequests.*;
import cn.yiricezhan.mapper.WorkflowMapper;
import cn.yiricezhan.security.Role;
import cn.yiricezhan.vo.StudioViews.*;
import cn.yiricezhan.vo.Views.Page;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import java.util.UUID;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class LoanService {
    private final WorkflowRules rules;
    private final WorkflowMapper db;

    public LoanService(WorkflowRules rules, WorkflowMapper db) {
        this.rules = rules;
        this.db = db;
    }

    public Loan submit(UUID key, Submit d) {
        roles(Role.PROVIDER);
        var show = exists(db.lockShow(d.exhibitionId()));
        if (db.publicCall(show.id()) == 0) throw cn.yiricezhan.common.BusinessException.missing();
        state(show.status(), "COLLECTING");
        var piece = exists(db.lockPiece(d.exhibitId()));
        if (piece.ownerId() != user()) throw cn.yiricezhan.common.BusinessException.missing();
        guard(
                piece.enabled()
                        && db.lockArt(piece.artworkId()).enabled()
                        && piece.conditionStatus().equals("NORMAL"),
                "实物或作品不可借展");
        guard(
                show.entryDate().equals(d.entryDate())
                        && show.returnDueDate().equals(d.returnDueDate())
                        && !rules.today().isAfter(show.returnDueDate()),
                "请确认展览约定借期");
        String note = java.util.Objects.toString(d.note(), "");
        db.submit(
                code("LN"), show.id(), piece.id(), user(), d.entryDate(), d.returnDueDate(), note);
        long id = db.lastId();
        String logNote = note.isBlank() ? "作品提供者提交借展申请" : note;
        rules.process(key, id, "SUBMIT", null, null, null, logNote);
        rules.audit("LOAN", id, null, "SUBMITTED", logNote);
        return db.getLoan(id);
    }

    public Loan decide(long id, UUID key, Decision d) {
        var c = rules.lock(id);
        rules.needCurator(c.show());
        version(d.expectedVersion(), c.loan().version());
        state(c.show().status(), "COLLECTING");
        state(c.loan().status(), "SUBMITTED");
        boolean approve = d.decision().equals("APPROVE");
        if (approve) {
            guard(
                    c.piece().enabled()
                            && db.lockArt(c.piece().artworkId()).enabled()
                            && c.piece().conditionStatus().equals("NORMAL")
                            && !rules.today().isAfter(c.loan().returnDueDate()),
                    "实物、作品或借期不可用");
            if (c.piece().currentLoanId() != null
                    && db.getLoan(c.piece().currentLoanId())
                            .returnDueDate()
                            .isBefore(rules.today())) conflict("上一场仍超期保管此实物");
        }
        rules.change(c.loan(), approve ? "APPROVED" : "REJECTED", null, d.reason());
        if (approve) rules.reserve(c.loan(), "EXHIBIT", null);
        rules.process(key, id, d.decision(), null, null, null, d.reason());
        return db.getLoan(id);
    }

    public Loan cancel(long id, UUID key, Action d) {
        var c = rules.lock(id);
        if (role(Role.PROVIDER)) rules.owner(c.loan());
        else {
            rules.needCurator(c.show());
            state(c.loan().status(), "APPROVED");
        }
        version(d.expectedVersion(), c.loan().version());
        cancelBeforeReceipt(c.loan(), key, d.reason());
        return db.getLoan(id);
    }

    void cancelBeforeReceipt(Loan l, UUID key, String why) {
        state(l.status(), "SUBMITTED", "APPROVED");
        rules.change(l, "CANCELLED", null, why);
        db.release(l.id(), "EXHIBIT", null, user(), why);
        rules.releasePlan(l.id(), false, why);
        db.bumpLayout(l.exhibitionId());
        rules.process(key, l.id(), "CANCEL", null, null, null, why);
    }

    public Loan receive(long id, UUID key, Handover d) {
        var c = rules.lock(id);
        rules.needCrew(c.show());
        version(d.expectedVersion(), c.loan().version());
        state(c.loan().status(), "APPROVED");
        state(c.show().status(), "COLLECTING");
        guard(
                !rules.today().isBefore(c.loan().entryDate())
                        && !rules.today().isAfter(c.loan().returnDueDate()),
                "今天不在约定接收区间");
        if (c.piece().currentLoanId() != null) conflict("实物仍由另一场展览保管");
        guard(
                c.piece().conditionStatus().equals("NORMAL")
                        && d.conditionStatus().equals("NORMAL"),
                "发现损伤时请先协调物况，不能正常收件");
        db.handover(
                id,
                "RECEIVE",
                c.loan().providerId(),
                user(),
                user(),
                d.conditionStatus(),
                d.conditionNote());
        rules.bind(d.attachmentIds(), "HANDOVER", id, db.lastId(), null);
        db.custody(c.piece().id(), id, user());
        rules.change(c.loan(), "RECEIVED", null, d.conditionNote());
        rules.process(key, id, "RECEIVE", null, c.loan().providerId(), user(), d.conditionNote());
        return db.getLoan(id);
    }

    public Loan install(long id, UUID key, Action d) {
        var c = rules.lock(id);
        rules.needCrew(c.show());
        version(d.expectedVersion(), c.loan().version());
        state(c.loan().status(), "RECEIVED");
        state(c.show().status(), "COLLECTING");
        Entry item =
                db.layout(c.show().id()).stream()
                        .filter(x -> x.loanId() == id)
                        .findFirst()
                        .orElseThrow(() -> cn.yiricezhan.common.BusinessException.guard("请先分配展位"));
        cn.yiricezhan.vo.StudioViews.Slot slot = exists(db.lockSlot(item.slotId()));
        fit(slot, c.piece(), c.show());
        guard(
                c.piece().conditionStatus().equals("NORMAL")
                        && Long.valueOf(id).equals(c.piece().currentLoanId()),
                "保管或物况不符");
        if (db.occupied(slot.id()) != null) conflict("展位上仍有实物");
        guard(
                !rules.today().isAfter(c.loan().returnDueDate())
                        && db.reservedDays(id, "SLOT", slot.id(), rules.today(), rules.today())
                                == 1,
                "今日没有展位占用");
        version(1, db.install(id, c.loan().version(), slot.id()));
        rules.audit("LOAN", id, "RECEIVED", "INSTALLED", d.reason());
        rules.process(key, id, "INSTALL", slot.id(), null, null, d.reason());
        return db.getLoan(id);
    }

    static void fit(
            cn.yiricezhan.vo.StudioViews.Slot s,
            cn.yiricezhan.vo.StudioViews.Piece p,
            cn.yiricezhan.vo.StudioViews.Show show) {
        guard(
                s.venueId() == show.venueId()
                        && s.enabled()
                        && s.displayMethod().equals(p.displayMethod())
                        && s.maxWidthMm() >= p.widthMm()
                        && s.maxHeightMm() >= p.heightMm(),
                "展位场地、尺寸或展示方式不匹配");
    }

    public Loan remove(long id, UUID key, Removal d) {
        var c = rules.lock(id);
        rules.needCrew(c.show());
        version(d.expectedVersion(), c.loan().version());
        boolean reposition = d.mode().equals("REPOSITION");
        if (reposition) {
            state(c.loan().status(), "INSTALLED");
            state(c.show().status(), "COLLECTING");
        } else state(c.loan().status(), "RETURN_PENDING", "EXCEPTION");
        removeActual(c.loan(), key, reposition ? "RECEIVED" : c.loan().status(), d.reason());
        return db.getLoan(id);
    }

    private void removeActual(Loan l, UUID key, String target, String why) {
        guard(l.installed() && l.installedSlotId() != null, "没有实际安装记录");
        version(1, db.remove(l.id(), l.version(), target));
        rules.process(key, l.id(), "REMOVE", l.installedSlotId(), null, null, why);
        if (!target.equals(l.status())) rules.audit("LOAN", l.id(), l.status(), target, why);
        rules.releasePlan(l.id(), true, why);
        db.bumpLayout(l.exhibitionId());
    }

    public Loan withdraw(long id, UUID key, Withdraw d) {
        var c = rules.lock(id);
        rules.needCurator(c.show());
        version(d.expectedVersion(), c.loan().version());
        state(c.show().status(), "COLLECTING", "READY");
        state(c.loan().status(), "RECEIVED", "INSTALLED");
        if (c.loan().installed()) {
            guard(d.removalNote() != null && !d.removalNote().isBlank(), "请确认实际撤下并填写记录");
            removeActual(c.loan(), key, "RETURN_PENDING", d.removalNote());
        } else {
            rules.change(c.loan(), "RETURN_PENDING", null, d.reason());
            rules.releasePlan(id, false, d.reason());
            db.bumpLayout(c.show().id());
        }
        rules.process(key, id, "WITHDRAW", null, null, null, d.reason());
        return db.getLoan(id);
    }

    public long prepare(long id, UUID key, Handover d) {
        var c = rules.lock(id);
        rules.needCrew(c.show());
        version(d.expectedVersion(), c.loan().version());
        returnable(c);
        guard(d.conditionStatus().equals(c.piece().conditionStatus()), "交接物况与实物不符，请先完成异常处置");
        Long handover = db.pendingHandover(id);
        if (handover == null) {
            db.handover(
                    id,
                    "RETURN",
                    c.piece().custodianUserId(),
                    c.piece().ownerId(),
                    user(),
                    d.conditionStatus(),
                    d.conditionNote());
            handover = db.lastId();
        } else
            guard(
                    db.amendHandover(handover, d.conditionStatus(), d.conditionNote(), user()) == 1,
                    "归还交接已经登记");
        rules.bind(d.attachmentIds(), "HANDOVER", id, handover, null);
        db.changeLoan(id, c.loan().version(), c.loan().status(), null);
        rules.process(
                key,
                id,
                "RETURN_PREPARE",
                null,
                c.piece().custodianUserId(),
                c.piece().ownerId(),
                d.conditionNote());
        return handover;
    }

    private void returnable(Context c) {
        state(c.loan().status(), "RETURN_PENDING");
        guard(
                !c.loan().installed()
                        && db.openIncidents(c.loan().id()) == 0
                        && Long.valueOf(c.loan().id()).equals(c.piece().currentLoanId()),
                "请先撤下实物、处理异常并确认保管关系");
    }

    public Loan confirm(long id, UUID key, Confirm d) {
        var c = rules.lock(id);
        rules.owner(c.loan());
        version(d.expectedVersion(), c.loan().version());
        returnable(c);
        guard(
                db.confirm(d.handoverId(), id, user(), c.piece().conditionStatus()) == 1,
                "归还交接不属于本单、已确认或物况已改变");
        db.custody(c.piece().id(), null, user());
        rules.change(c.loan(), "RETURNED", null, d.remark());
        db.release(id, "EXHIBIT", rules.today(), user(), d.remark());
        rules.releasePlan(id, false, d.remark());
        db.bumpLayout(c.show().id());
        rules.process(
                key, id, "RETURN_CONFIRM", null, c.piece().custodianUserId(), user(), d.remark());
        return db.getLoan(id);
    }

    public Loan transfer(long id, UUID key, Transfer d) {
        var c = rules.lock(id);
        rules.needCrew(c.show());
        version(d.expectedVersion(), c.loan().version());
        guard(
                Long.valueOf(id).equals(c.piece().currentLoanId())
                        && db.pendingHandover(id) == null,
                "当前无法转交保管");
        guard(rules.curator(c.show()) || c.piece().custodianUserId() == user(), "只有保管人或负责策展人可转交");
        long to = d.toUserId();
        guard(
                to != c.piece().custodianUserId()
                        && (to == c.show().curatorId() || db.staff(c.show().id(), to) > 0),
                "目标必须是本展另一位有效成员");
        String role = db.lockStaff(to);
        guard(
                to == c.show().curatorId() ? "CURATOR".equals(role) : "STAFF".equals(role),
                "目标账号不可用");
        db.custody(c.piece().id(), id, to);
        db.changeLoan(id, c.loan().version(), c.loan().status(), c.loan().suspendedFromStatus());
        rules.process(
                key, id, "CUSTODY_TRANSFER", null, c.piece().custodianUserId(), to, d.reason());
        return db.getLoan(id);
    }

    public LoanDossier dossier(cn.yiricezhan.vo.Views.Loan authorized) {
        long id = Long.parseLong(authorized.id());
        return new LoanDossier(
                authorized, db.handovers(id), db.loanIncidents(id), db.loanPhotos(id));
    }

    public Page<Event> timeline(long id, int page, int size) {
        var l = exists(db.getLoan(id));
        rules.canRead(exists(db.getShow(l.exhibitionId())), l);
        long start = offset(page, size);
        return new Page<>(db.timeline(id, start, size), db.timelineCount(id), page, size);
    }
}
