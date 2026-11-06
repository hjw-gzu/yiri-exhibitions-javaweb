package cn.yiricezhan.common;

public class BusinessException extends RuntimeException {
    private final int status;
    private final String code;

    public BusinessException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    public static BusinessException missing() {
        return new BusinessException(404, "NOT_FOUND", "资源不存在或不可访问");
    }

    public static BusinessException guard(String message) {
        return new BusinessException(409, "BUSINESS_GUARD_FAILED", message);
    }
}
