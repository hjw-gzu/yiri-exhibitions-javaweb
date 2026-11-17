package cn.yiricezhan.validation;

import cn.yiricezhan.common.BusinessException;
import java.util.Arrays;

public final class QueryValues {
    private QueryValues() {}
    public static void check(String value, String field, String... allowed) {
        if (value != null && !Arrays.asList(allowed).contains(value))
            throw new BusinessException(400, "VALIDATION_ERROR", field + " 必须为：" + String.join("、", allowed));
    }
}
