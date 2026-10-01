package com.dev.backend.exception;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.exception.customize.CommonException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /** Loi validation tu @Valid: tra ve map ten truong -> thong bao. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));
        return ResponseEntity.badRequest().body(body(400, "Dữ liệu không hợp lệ", errors));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(body(400, ex.getMessage(), null));
    }

    @ExceptionHandler({BadCredentialsException.class, DisabledException.class, LockedException.class})
    public ResponseEntity<Map<String, Object>> handleAuth(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(body(401, ex.getMessage(), null));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalState(IllegalStateException ex) {
        // BUG-P0-02: không trả thông điệp nội bộ (vd lỗi giải mã) cho client
        log.error("IllegalStateException", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(body(500, "Lỗi hệ thống, vui lòng thử lại sau", null));
    }

    private Map<String, Object> body(int status, String message, Object details) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("timestamp", LocalDateTime.now().toString());
        map.put("status", status);
        map.put("message", message);
        if (details != null) {
            map.put("errors", details);
        }
        return map;
    }

    @ExceptionHandler(CommonException.class)
    public ResponseEntity<BaseResponse<Object>> handleCommon(CommonException ex) {
        HttpStatus status = ex.getHttpStatus() != null ? ex.getHttpStatus() : HttpStatus.BAD_REQUEST;
        BaseResponse<Object> body = BaseResponse.builder()
                .code(status.value())
                .msg(ex.getMessage())
                .data(ex.getData())
                .build();
        return ResponseEntity.status(status).body(body);
    }

    /** @PreAuthorize từ chối -> 403 (trước đây rơi vào handler Exception và trả 500). */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<BaseResponse<Object>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(BaseResponse.error(403, "Bạn không có quyền thực hiện thao tác này"));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<BaseResponse<Object>> handleAuthentication(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(BaseResponse.error(401, "Bạn chưa đăng nhập hoặc phiên đã hết hạn"));
    }

    /** EF02-A: file upload vượt giới hạn multipart. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<BaseResponse<Object>> handleMaxUpload(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(BaseResponse.error(413, "File quá lớn, tối đa 5MB"));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<BaseResponse<Object>> handleNotReadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(BaseResponse.error(400, "Dữ liệu gửi lên không đúng định dạng"));
    }

    /** Sai kiểu tham số path/query (vd page=abc) -> 400 thay vì 500. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<BaseResponse<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest()
                .body(BaseResponse.error(400, "Tham số '" + ex.getName() + "' không hợp lệ"));
    }

    /** Lỗi không lường trước -> 500, không lộ stack trace cho client. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseResponse<Object>> handleOther(Exception ex) {
        // BUG-P0-01 / M2: lỗi chuẩn của Spring MVC (404 NoResourceFound, 405, 415, 400 thiếu tham số...)
        // tự mang HTTP status -> giữ nguyên status thay vì biến thành 500.
        if (ex instanceof ErrorResponse er) {
            int status = er.getStatusCode().value();
            String msg = switch (status) {
                case 404 -> "Không tìm thấy tài nguyên";
                case 405 -> "Phương thức không được hỗ trợ";
                case 415 -> "Định dạng dữ liệu không được hỗ trợ";
                case 406 -> "Không hỗ trợ định dạng phản hồi yêu cầu";
                default -> status < 500 ? "Yêu cầu không hợp lệ" : "Lỗi hệ thống, vui lòng thử lại sau";
            };
            if (status >= 500) log.error("Lỗi hệ thống", ex);
            return ResponseEntity.status(status).body(BaseResponse.error(status, msg));
        }
        log.error("Lỗi không lường trước", ex);
        BaseResponse<Object> body = BaseResponse.builder()
                .code(500)
                .msg("Lỗi hệ thống, vui lòng thử lại sau")
                .build();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
