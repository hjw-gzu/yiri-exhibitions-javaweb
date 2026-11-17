package cn.yiricezhan.common;

import java.sql.SQLException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Retain causal types, SQLState and frames; exception messages may contain SQL/bound secrets. */
public final class SafeDiagnostics {
    private SafeDiagnostics() {}
    public static String describe(Throwable failure) {
        StringBuilder out = new StringBuilder();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        int causes = 0;
        for (Throwable t = failure; t != null && causes++ < 8 && seen.add(t); t = t.getCause()) {
            out.append("\n").append(t.getClass().getName());
            if (t instanceof SQLException sql) {
                String state = sql.getSQLState();
                out.append(" SQLState=").append(state != null && state.matches("[A-Z0-9]{5}") ? state : "unknown")
                    .append(" vendorCode=").append(sql.getErrorCode());
            }
            int count = 0;
            for (StackTraceElement frame : t.getStackTrace()) {
                if (++count > 40) break;
                out.append("\n  at ").append(frame);
            }
        }
        return out.toString();
    }
}
