package cn.yiricezhan.common;

public record Result<T>(String code, String message, T data) {
    public static <T> Result<T> ok(T data) {
        return new Result<>("OK", "操作成功", data);
    }

    public static <T> Result<T> error(String code, String message, T data) {
        return new Result<>(code, message, data);
    }
}
