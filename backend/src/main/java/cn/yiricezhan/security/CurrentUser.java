package cn.yiricezhan.security;

import cn.yiricezhan.common.BusinessException;

public final class CurrentUser {
    private static final ThreadLocal<Actor> CURRENT = new ThreadLocal<>();

    private CurrentUser() {}

    public static void set(Actor actor) {
        CURRENT.set(actor);
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static Actor require() {
        Actor actor = CURRENT.get();
        if (actor == null) throw new BusinessException(401, "AUTH_REQUIRED", "请先登录");
        return actor;
    }
}
