package cn.yiricezhan.vo;

import java.util.List;

public record AgentReply(
        String mode, String model, String answer, List<Step> steps, List<Card> cards) {
    public record Step(String tool, String label, int count) {}

    /** 路由由客户端按 kind 和资料编号构造，模型无法指定跳转目标。 */
    public record Card(
            String kind,
            String id,
            String title,
            String detail,
            String image,
            String showId,
            String fromDate,
            String toDate) {}
}
