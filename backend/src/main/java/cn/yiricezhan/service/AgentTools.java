package cn.yiricezhan.service;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.dto.AgentQuestion;
import cn.yiricezhan.security.*;
import cn.yiricezhan.vo.AgentReply.*;
import cn.yiricezhan.vo.Views.*;

import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Component;

import java.util.*;

/** 所有工具只读。公开查询复用图录授权，借展查询复用 CatalogService 的数据归属过滤。 */
@Component
public class AgentTools {
    private final CatalogService catalog;

    public AgentTools(CatalogService catalog) {
        this.catalog = catalog;
    }

    private static final Map<String, String> STATES =
            Map.ofEntries(
                    Map.entry("SUBMITTED", "待确认"),
                    Map.entry("APPROVED", "已批准"),
                    Map.entry("RECEIVED", "已接收"),
                    Map.entry("INSTALLED", "已布展"),
                    Map.entry("ON_DISPLAY", "展出中"),
                    Map.entry("RETURN_PENDING", "待归还"),
                    Map.entry("RETURNED", "已归还"),
                    Map.entry("EXCEPTION", "异常处理中"),
                    Map.entry("REJECTED", "已拒绝"),
                    Map.entry("CANCELLED", "已取消"),
                    Map.entry("COLLECTING", "筹备中"),
                    Map.entry("READY", "待开展"),
                    Map.entry("DISMANTLING", "撤展中"),
                    Map.entry("ENDED", "已结束"));
    static final List<String> LOAN_STATES =
            List.of(
                    "SUBMITTED",
                    "APPROVED",
                    "RECEIVED",
                    "INSTALLED",
                    "ON_DISPLAY",
                    "RETURN_PENDING",
                    "RETURNED",
                    "EXCEPTION",
                    "REJECTED",
                    "CANCELLED");
    static final Map<String, String> NOTES =
            Map.of(
                    "申请", "作品提供者先在工作台登记作品和实物，再选一场筹备中的展览提交借展申请。策展人审批后才占用档期。",
                    "布展", "策展人打开「展览协作」，选中展览后进入二维布展图。把已批准实物安排到合适的展位，保存方案。现场接收后，核对展位再登记安装。",
                    "开幕", "在展览协作页核对开幕准备，处理待审批、未接收、未安装和未结异常。由策展人标记就绪，再正式开展。",
                    "异常", "打开借展单，登记损伤和物况照片。现场人员填写处置结果，作品提供者复核。若退回，补充处置记录后再提交复核。",
                    "归还", "撤展后由现场人员登记撤下和归还交接。物主对照入场和归还照片，再在借展单确认收件。展览结束不等于实物已签收。",
                    "展签", "负责展览的策展人切换到「策展草稿」，选一件已批准、已分配展位且尚未安装的作品。核对草稿后，由你决定是否采用。",
                    "账号", "公开注册得到作品提供者账号。策展人、现场工作人员的角色由管理员分配。已登录时，只能查看当前角色有权访问的单据。",
                    "看展",
                            "可以按城市、作者、作品或展名查公开展览，在详情核对日期和空间。点「收进看展夹」保存感兴趣的作品，调整顺序后可导出路线。案例是课程演示，不能购票。");

    static String topic(String s) {
        if (s.matches(".*(损|异常|复核|破|退回).*")) return "异常";
        if (s.matches(".*(归还|签收|撤展|撤下|退还|逾期).*")) return "归还";
        if (s.matches(".*(展签|文案|草稿|写介绍).*")) return "展签";
        if (s.matches(".*(登录|登陆|角色|账号|权限|注册|密码).*")) return "账号";
        if (s.matches(".*(开幕|就绪|开展条件).*")) return "开幕";
        if (s.matches(".*(布展|展位|安装|接收|交接).*")) return "布展";
        if (s.matches(".*(申请|借展|审批|实物|上传|征集).*")) return "申请";
        return "看展";
    }

    record Observation(
            String tool, String label, String summary, List<Card> cards, boolean terminal) {}

    private static String state(String status) {
        return STATES.getOrDefault(status, status);
    }

    private static String str(JsonNode args, String k) {
        String x = args.path(k).asText("").strip();
        return x.substring(0, Math.min(64, x.length()));
    }

    static Long id(JsonNode args, String k, Long otherwise) {
        if (!args.hasNonNull(k) || str(args, k).isEmpty()) return otherwise;
        String s = str(args, k);
        return s.matches("[1-9][0-9]{0,17}") ? Long.valueOf(s) : null;
    }

    private static Card link(String kind, String title, String detail) {
        return new Card(kind, null, title, detail, null, null, null, null);
    }

    private static Card show(PublicExhibition e) {
        return new Card(
                "show",
                e.id(),
                e.title(),
                e.city()
                        + " · "
                        + e.venueName()
                        + " · "
                        + state(e.status())
                        + " · "
                        + e.artworkCount()
                        + " 件作品",
                e.coverUrl(),
                e.id(),
                e.openingDate().toString(),
                e.closingDate().toString());
    }

    private Observation search(String word) {
        List<Card> cards = catalog.searchPublic(word).stream().map(AgentTools::show).toList();
        return new Observation(
                "find_shows",
                "公开展览检索",
                cards.isEmpty()
                        ? "没有找到匹配的公开展览。可以换一个城市、作者或作品名试试。"
                        : "找到 "
                                + cards.size()
                                + " 场"
                                + (word.isEmpty() ? "" : "与「" + word + "」相关的")
                                + "公开展览。点展名可以继续看作品和展期。",
                cards,
                false);
    }

    private Observation art(Long showId, String keyword, boolean tour, int minutes) {
        if (showId == null)
            return new Observation(
                    "show_works",
                    "选择展览",
                    "请先选择一场展览。",
                    catalog.searchPublic(keyword).stream().map(AgentTools::show).toList(),
                    false);
        PublicExhibition e = catalog.publicDetail(showId);
        var works =
                e.artworks().stream()
                        .filter(
                                w ->
                                        keyword.isBlank()
                                                || (w.title() + " " + w.authorName())
                                                        .contains(keyword))
                        .limit(10)
                        .toList();
        if (works.isEmpty() && !e.artworks().isEmpty() && !keyword.isBlank())
            return new Observation(
                    "show_works",
                    "作品图录",
                    "本展公开作品中未匹配到「" + keyword + "」。可以查看整场展览。",
                    List.of(show(e)),
                    false);
        if (works.isEmpty())
            return new Observation("show_works", "作品图录", "这场展览暂时没有公开作品。", List.of(show(e)), false);
        int n = tour ? Math.min(works.size(), Math.max(1, minutes / 5)) : works.size();
        List<Card> cards = new ArrayList<>();
        for (int index = 0; index < n; index++) {
            var w = works.get(index);
            String detail =
                    w.authorName()
                            + " · "
                            + (tour
                                    ? ("第 "
                                            + (index + 1)
                                            + " 站 · 约 "
                                            + (minutes / n + (index < minutes % n ? 1 : 0))
                                            + " 分钟")
                                    : w.widthMm() + " × " + w.heightMm() + " mm");
            if (!tour && !keyword.isBlank() && w.sourceCredit() != null)
                detail += " · " + w.sourceCredit();
            cards.add(new Card("art", w.id(), w.title(), detail, w.promoUrl(), e.id(), null, null));
        }
        String note =
                tour
                        ? "给你排了一条 " + minutes + " 分钟的图录路线，共 " + n + " 站。可以把喜欢的作品收进看展夹，自己调整顺序。"
                        : "这里有 " + n + " 件公开作品，点作品可继续追问。";
        return new Observation(
                tour ? "visit_route" : "show_works",
                tour ? "编排图录路线" : "查阅作品图录",
                "《" + e.title() + "》" + note,
                cards,
                false);
    }

    private Observation loan(Long loanId, String word, String status) {
        CurrentUser.require();
        if (!status.isEmpty() && !LOAN_STATES.contains(status))
            throw new BusinessException(400, "VALIDATION_ERROR", "请选择有效的借展状态");
        var rows =
                loanId == null
                        ? catalog.loans(
                                        1,
                                        6,
                                        word,
                                        status.isBlank() ? null : status,
                                        null,
                                        null,
                                        null,
                                        null)
                                .records()
                        : List.of(catalog.loan(loanId));
        var cards =
                rows.stream()
                        .map(
                                l ->
                                        new Card(
                                                "loan",
                                                l.id(),
                                                l.artworkTitle(),
                                                "单号 "
                                                        + l.orderNo()
                                                        + " · "
                                                        + state(l.status())
                                                        + " · 归还期限 "
                                                        + l.returnDueDate(),
                                                null,
                                                null,
                                                null,
                                                null))
                        .toList();
        String answer =
                rows.isEmpty()
                        ? "在你可见的借展单中没有匹配记录。"
                        : rows.size() > 1
                                ? "以下是你有权查看的借展单，最多列出 6 条。选一笔可以继续查下一步。"
                                : "这笔借展单当前为「"
                                        + state(rows.getFirst().status())
                                        + "」。"
                                        + step(rows.getFirst().status());
        return new Observation("my_loans", "本人可见借展", answer, cards, true);
    }

    static String step(String status) {
        return switch (status) {
            case "SUBMITTED" -> "等待策展人审批。";
            case "APPROVED" -> "策展人安排展位，现场人员核对物况后登记接收。";
            case "RECEIVED" -> "现场人员核对展位并登记安装。";
            case "INSTALLED" -> "策展人核对开幕准备。";
            case "ON_DISPLAY" -> "展出期间记录交接，物况有变化时登记异常。";
            case "EXCEPTION" -> NOTES.get("异常");
            case "RETURN_PENDING" -> NOTES.get("归还");
            case "RETURNED" -> "物主已签收，可打开单据复查两次交接。";
            default -> "打开单据查看处理记录。";
        };
    }

    private Observation stats() {
        CurrentUser.require();
        Operations s = catalog.operations(null, null, null);
        return new Observation(
                "my_overview",
                "本人可见统计",
                "在你可见的 "
                        + s.total()
                        + " 笔借展中，已接收 "
                        + s.received()
                        + " 笔，已归还 "
                        + s.returned()
                        + " 笔，逾期 "
                        + s.overdue()
                        + " 笔，未结异常 "
                        + s.openIncidents()
                        + " 项。",
                List.of(link("desk", "复查借展记录", "按状态、日期和作品筛选")),
                true);
    }

    private static Observation denied() {
        return new Observation(
                "login",
                "登录后查询",
                "借展记录只对相关人员开放。登录后可以查看自己有权访问的单据。",
                List.of(link("login", "登录后查进度", "使用本人账号")),
                true);
    }

    Observation run(String name, JsonNode args, AgentQuestion question, Actor actor) {
        if (("my_loans".equals(name) || "my_overview".equals(name)) && actor == null)
            return denied();
        String word = str(args, "keyword");
        try {
            return switch (name) {
                case "find_shows" -> search(word);
                case "show_works", "visit_route" ->
                        art(
                                id(args, "showId", question.exhibitionId()),
                                word,
                                "visit_route".equals(name),
                                Math.clamp(args.path("minutes").asInt(15), 5, 90));
                case "my_loans" ->
                        loan(
                                id(
                                        args,
                                        "loanId",
                                        word.isEmpty() && str(args, "status").isEmpty()
                                                ? question.loanId()
                                                : null),
                                word,
                                str(args, "status"));
                case "my_overview" -> stats();
                case "help" -> {
                    String topic =
                            topic(
                                    str(args, "topic").isBlank()
                                            ? question.question()
                                            : str(args, "topic"));
                    String kind =
                            topic.equals("展签") && actor != null && actor.role() == Role.CURATOR
                                    ? "draft"
                                    : "guide";
                    yield new Observation(
                            name,
                            "策展指南 · " + topic,
                            NOTES.get(topic),
                            List.of(link(kind, kind.equals("draft") ? "打开策展草稿" : "查看策展指南", topic)),
                            false);
                }
                default -> throw new BusinessException(400, "UNKNOWN_TOOL", "无法执行该操作");
            };
        } catch (BusinessException e) {
            if (e.status() != 404) throw e;
            return new Observation(
                    name, "核对可见范围", "未找到可查看的记录。请核对编号，或在当前账号的可见列表中选择。", List.of(), true);
        }
    }
}
