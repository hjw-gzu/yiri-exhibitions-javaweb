package cn.yiricezhan.service;

import static cn.yiricezhan.security.Role.*;
import static cn.yiricezhan.service.WorkflowRules.*;

import cn.yiricezhan.dto.StudioRequests;
import cn.yiricezhan.mapper.*;
import cn.yiricezhan.vo.StudioViews.*;
import cn.yiricezhan.vo.Views.Page;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import java.time.LocalDate;
import java.util.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class StudioService {
    private final StudioMapper data;
    private final WorkflowMapper db;
    private final WorkflowRules rules;

    public StudioService(StudioMapper data, WorkflowMapper db, WorkflowRules rules) {
        this.data = data;
        this.db = db;
        this.rules = rules;
    }

    private String roleName() {
        return actor().role().name();
    }

    public Page<Art> arts(Long id, String keyword, Boolean enabled, int page, int size) {
        long start = offset(page, size);
        return new Page<>(
                data.artList(roleName(), user(), id, keyword, enabled, start, size),
                data.artCount(roleName(), user(), id, keyword, enabled),
                page,
                size);
    }

    public Art art(long id) {
        return arts(id, null, null, 1, 1).records().stream()
                .findFirst()
                .orElseThrow(cn.yiricezhan.common.BusinessException::missing);
    }

    public Art saveArt(Long id, StudioRequests.Art d) {
        if (id == null) {
            roles(PROVIDER);
            data.createArt(d, user());
            id = db.lastId();
        } else {
            roles(PROVIDER, ADMIN);
            Art old = exists(db.lockArt(id));
            if (!role(ADMIN) && old.ownerId() != user())
                throw cn.yiricezhan.common.BusinessException.missing();
            if (role(ADMIN))
                guard(
                        old.title().equals(d.title())
                                && old.authorName().equals(d.authorName())
                                && old.category().equals(d.category())
                                && (d.sourceUrl() == null || old.sourceUrl().equals(d.sourceUrl()))
                                && (d.sourceCredit() == null || old.sourceCredit().equals(d.sourceCredit()))
                                && old.description().equals(Objects.toString(d.description(), ""))
                                && d.promoAttachmentId() == null
                                && !Boolean.TRUE.equals(d.publicConsent())
                                && (!Boolean.TRUE.equals(d.enabled()) || old.enabled()),
                        "管理员仅可停用或撤销公开");
            version(d.expectedVersion(), old.version());
            if (Boolean.FALSE.equals(d.enabled())) guard(data.activeArt(id) == 0, "此作品仍有有效借展");
            version(1, data.updateArt(id, d));
        }
        if (d.promoAttachmentId() != null || Boolean.FALSE.equals(d.publicConsent()))
            db.revokeArt(id);
        if (d.promoAttachmentId() != null)
            bound(
                    db.bind(
                            d.promoAttachmentId(),
                            user(),
                            "ARTWORK_PROMO",
                            id,
                            null,
                            null,
                            null,
                            null,
                            Boolean.TRUE.equals(d.publicConsent())));
        return db.getArt(id);
    }

    /** 与登记实物共用作品行锁。历史资料有引用时只允许停用，禁止级联删除。 */
    public void deleteArt(long id, int expectedVersion) {
        roles(PROVIDER);
        Art current = exists(db.lockArt(id));
        if (current.ownerId() != user()) throw cn.yiricezhan.common.BusinessException.missing();
        version(expectedVersion, current.version());
        guard(data.deleteUnusedArt(id, user(), expectedVersion) == 1,
                "作品已关联实物或图片，不能删除。可在编辑中取消启用。");
    }

    public Page<Piece> pieces(
            Long id, Long art, String condition, LocalDate from, LocalDate to, int page, int size) {
        cn.yiricezhan.validation.QueryValues.check(condition, "conditionStatus", "NORMAL", "MAINTENANCE", "RETIRED");
        if (from != null || to != null) dates(from, to);
        long start = offset(page, size);
        return new Page<>(
                data.pieceList(roleName(), user(), id, art, condition, from, to, start, size),
                data.pieceCount(roleName(), user(), id, art, condition, from, to),
                page,
                size);
    }

    public Piece piece(long id) {
        return pieces(id, null, null, null, null, 1, 1).records().stream()
                .findFirst()
                .orElseThrow(cn.yiricezhan.common.BusinessException::missing);
    }

    public Piece savePiece(Long id, StudioRequests.Piece d) {
        if (id == null) {
            roles(PROVIDER);
            Art a = exists(db.lockArt(d.artworkId()));
            if (a.ownerId() != user()) throw cn.yiricezhan.common.BusinessException.missing();
            guard(a.enabled(), "作品已停用");
            data.createPiece(d, user());
            id = db.lastId();
        } else {
            roles(PROVIDER, ADMIN);
            Piece old = exists(db.lockPiece(id));
            if (!role(ADMIN) && old.ownerId() != user())
                throw cn.yiricezhan.common.BusinessException.missing();
            version(d.expectedVersion(), old.version());
            guard(old.artworkId() == d.artworkId(), "不能改变实物所属作品");
            boolean fixed =
                    old.widthMm() == d.widthMm()
                            && old.heightMm() == d.heightMm()
                            && old.displayMethod().equals(d.displayMethod());
            if (role(ADMIN))
                guard(
                        fixed
                                && old.code().equals(d.code())
                                && old.conditionNote()
                                        .equals(Objects.toString(d.conditionNote(), ""))
                                && Boolean.FALSE.equals(d.enabled()),
                        "管理员仅可停用实物");
            if (!old.code().equals(d.code())) guard(data.usedPiece(id) == 0, "有借展历史的实物不能更改编号");
            if (!fixed || Boolean.FALSE.equals(d.enabled()))
                guard(data.activePiece(id) == 0, "有效借展期间不能变更实物规格或停用");
            version(1, data.updatePiece(id, d));
        }
        return db.getPiece(id);
    }

    public Piece condition(long id, StudioRequests.Condition d) {
        roles(PROVIDER);
        Piece p = exists(db.lockPiece(id));
        if (p.ownerId() != user()) throw cn.yiricezhan.common.BusinessException.missing();
        version(d.expectedVersion(), p.version());
        guard(p.currentLoanId() == null && db.approvedCount(id) == 0, "实物尚有借展或保管责任");
        guard(!p.conditionStatus().equals(d.targetCondition()), "物况没有改变");
        db.condition(id, d.targetCondition(), d.reason());
        rules.audit("EXHIBIT", id, p.conditionStatus(), d.targetCondition(), d.reason());
        return db.getPiece(id);
    }

    public Page<Venue> venues(Long id, String word, Boolean enabled, int page, int size) {
        roles(ADMIN, CURATOR, STAFF);
        long start = offset(page, size);
        return new Page<>(
                data.venueList(roleName(), user(), id, word, enabled, start, size),
                data.venueCount(roleName(), user(), id, word, enabled),
                page,
                size);
    }

    public Venue venue(long id) {
        return venues(id, null, null, 1, 1).records().stream()
                .findFirst()
                .orElseThrow(cn.yiricezhan.common.BusinessException::missing);
    }

    public Venue saveVenue(Long id, StudioRequests.Venue d) {
        roles(ADMIN);
        if (id == null) {
            data.createVenue(d);
            id = db.lastId();
        } else {
            Venue old = exists(db.lockVenue(id));
            version(d.expectedVersion(), old.version());
            if (Boolean.FALSE.equals(d.enabled())) guard(data.usedVenue(id) == 0, "有未结束展览的场地不能停用");
            guard(data.outlyingSlots(id, d.planWidthMm(), d.planHeightMm()) == 0, "平面尺寸会排除现有展位");
            version(1, data.updateVenue(id, d));
        }
        return db.getVenue(id);
    }

    public List<SlotAvailability> slots(long id, LocalDate from, LocalDate to, Long show) {
        venue(id);
        if (from == null && to == null) {
            from = rules.today();
            to = from;
        }
        dates(from, to);
        if (show != null) {
            Show e = show(show);
            guard(e.venueId() == id, "展览不在本场地");
        }
        var busy = new HashSet<>(data.unavailableSlots(id, from, to, show));
        return db.slots(id).stream()
                .map(s -> new SlotAvailability(s, !busy.contains(s.id())))
                .toList();
    }

    public Slot saveSlot(Long id, long venue, StudioRequests.Slot d) {
        roles(ADMIN);
        Venue v = exists(db.lockVenue(venue));
        valid(d.xMm() <= v.planWidthMm() && d.yMm() <= v.planHeightMm(), "展位坐标超出场地");
        if (id == null) {
            data.createSlot(d, venue);
            id = db.lastId();
        } else {
            Slot old = exists(db.lockSlot(id));
            version(d.expectedVersion(), old.version());
            guard(data.busySlot(id, rules.today()) == 0, "展位存在分配或占用");
            version(1, data.updateSlot(id, d));
        }
        return db.getSlot(id);
    }

    public Slot updateSlot(long id, StudioRequests.Slot d) {
        roles(ADMIN);
        return saveSlot(id, exists(db.getSlot(id)).venueId(), d);
    }

    public Show show(long id) {
        Show e = exists(db.getShow(id));
        if (!(role(ADMIN)
                || rules.crew(e)
                || role(PROVIDER) && (db.publicCall(id) > 0 || db.ownsLoan(id, user()) > 0)))
            throw cn.yiricezhan.common.BusinessException.missing();
        return e;
    }

    public ShowDetail showDetail(long id) {
        Show e = show(id);
        Long cover = data.publicCover(id);
        return new ShowDetail(e, role(PROVIDER) ? List.of() : db.members(id),
                role(PROVIDER) ? List.of() : data.namedMembers(id),
                cover == null ? null : "/api/public/media/" + cover, data.showVenue(id));
    }

    public Show saveShow(Long id, StudioRequests.Show d) {
        roles(CURATOR);
        dates(d.entryDate(), d.returnDueDate());
        valid(
                !d.openingDate().isBefore(d.entryDate())
                        && !d.closingDate().isBefore(d.openingDate())
                        && !d.returnDueDate().isBefore(d.closingDate()),
                "展览日期顺序不正确");
        if (id == null) {
            guard(exists(db.lockVenue(d.venueId())).enabled(), "场地已停用");
            data.createShow(d, user(), code("EX"));
            id = db.lastId();
            rules.audit("EXHIBITION", id, null, "DRAFT", "创建展览");
        } else {
            Show old = exists(db.lockShow(id));
            rules.needCurator(old);
            version(d.expectedVersion(), old.version());
            state(old.status(), "DRAFT", "COLLECTING");
            guard(exists(db.lockVenue(d.venueId())).enabled(), "场地已停用");
            if (!db.loans(id).isEmpty())
                guard(
                        old.venueId() == d.venueId()
                                && old.entryDate().equals(d.entryDate())
                                && old.openingDate().equals(d.openingDate())
                                && old.closingDate().equals(d.closingDate())
                                && old.returnDueDate().equals(d.returnDueDate()),
                        "已收到申请，场地与日期已锁定");
            version(1, data.updateShow(id, d));
        }
        if (d.coverAttachmentId() != null) {
            db.revokeCover(id);
            bound(
                    db.bind(
                            d.coverAttachmentId(),
                            user(),
                            "EXHIBITION_COVER",
                            null,
                            id,
                            null,
                            null,
                            null,
                            true));
        }
        return db.getShow(id);
    }

    public Show members(long id, StudioRequests.Members d) {
        Show e = exists(db.lockShow(id));
        rules.needCurator(e);
        version(d.expectedVersion(), e.version());
        Set<Long> next = new TreeSet<>(d.staffUserIds());
        valid(next.size() == d.staffUserIds().size(), "成员不可重复");
        for (long member : next) guard("STAFF".equals(db.lockStaff(member)), "成员须为启用的现场工作人员");
        for (long previous : db.members(id))
            if (!next.contains(previous))
                guard(db.crewResponsibility(id, previous) == 0, "成员仍有保管或异常处理责任");
        db.disableMembers(id);
        for (long member : next) db.addMember(id, member, user());
        db.reviseShow(id);
        return db.getShow(id);
    }
}
