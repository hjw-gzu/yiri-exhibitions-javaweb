package cn.yiricezhan.common;

import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<Result<Void>> business(BusinessException e) {
        return response(e.status(), e.code(), e.getMessage());
    }

    @ExceptionHandler({
        MethodArgumentNotValidException.class,
        ConstraintViolationException.class,
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        org.springframework.web.bind.MissingRequestHeaderException.class,
        org.springframework.web.multipart.support.MissingServletRequestPartException.class,
        org.springframework.web.multipart.MaxUploadSizeExceededException.class,
        MissingServletRequestParameterException.class
    })
    ResponseEntity<Result<java.util.Map<String, String>>> validation(Exception e) {
        var fields = new java.util.TreeMap<String, String>();
        if (e instanceof MethodArgumentNotValidException invalid) {
            invalid.getBindingResult().getFieldErrors().forEach(f ->
                fields.putIfAbsent(f.getField(), f.getDefaultMessage() == null ? "格式不正确" : f.getDefaultMessage()));
        } else if (e instanceof ConstraintViolationException invalid) {
            invalid.getConstraintViolations().forEach(v -> fields.putIfAbsent(
                v.getPropertyPath().toString().replaceFirst("^.*\\.", ""), v.getMessage()));
        } else if (e instanceof MethodArgumentTypeMismatchException invalid) {
            fields.put(invalid.getName(), "格式或取值不正确");
        } else if (e instanceof MissingServletRequestParameterException invalid) {
            fields.put(invalid.getParameterName(), "不能为空");
        }
        String message = fields.isEmpty() ? "请求格式不正确，请检查字段、文件大小与内容" :
                fields.entrySet().stream().map(f -> f.getKey() + "：" + f.getValue())
                    .collect(java.util.stream.Collectors.joining("；"));
        return ResponseEntity.badRequest().body(Result.error("VALIDATION_ERROR", message, fields));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Result<Void>> duplicate(DuplicateKeyException e) {
        return response(409, "DUPLICATE_SUBMISSION", "唯一字段已存在，请勿重复提交");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<Result<Void>> missing(NoResourceFoundException e) {
        return response(404, "NOT_FOUND", "资源不存在");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Result<Void>> method(HttpRequestMethodNotSupportedException e) {
        return response(405, "METHOD_NOT_ALLOWED", "该地址不支持此请求方法");
    }

    @ExceptionHandler(org.springframework.dao.PessimisticLockingFailureException.class)
    ResponseEntity<Result<Void>> concurrentWrite(Exception failure) {
        return response(409, "RESOURCE_CONFLICT", "资源正在更新，请刷新状态后重试");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Result<Void>> database(DataAccessException e) {
        log.error("Database operation failed: traceId={}{}", org.slf4j.MDC.get("traceId"), SafeDiagnostics.describe(e));
        return response(500, "SYSTEM_ERROR", "服务暂不可用，请稍后重试");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Result<Void>> system(Exception e) {
        log.error("Unhandled application error: traceId={}{}", org.slf4j.MDC.get("traceId"), SafeDiagnostics.describe(e));
        return response(500, "SYSTEM_ERROR", "服务暂不可用，请稍后重试");
    }

    private ResponseEntity<Result<Void>> response(int status, String code, String message) {
        return ResponseEntity.status(status).body(Result.error(code, message, null));
    }
}
