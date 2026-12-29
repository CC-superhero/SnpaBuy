package com.snapbuy.common;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(org.springframework.dao.DuplicateKeyException.class)
    public ResponseEntity<ApiResponse<Void>> duplicate() {
        return ResponseEntity.status(409).body(new ApiResponse<>(409, "相同编号的记录已存在", null));
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> malformed() {
        return ResponseEntity.badRequest().body(new ApiResponse<>(400, "请求数据格式不正确", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception ex, jakarta.servlet.http.HttpServletRequest request) {
        if (ex instanceof org.springframework.web.ErrorResponse error) {
            int status = error.getStatusCode().value();
            return ResponseEntity.status(status).body(new ApiResponse<>(status, "请求路径或格式不正确", null));
        }
        request.setAttribute("snapbuy.error", ex);
        return ResponseEntity.internalServerError().body(new ApiResponse<>(500, "请求处理异常，请联系管理员", null));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleBusiness(BusinessException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiResponse<>(ex.getStatus().value(), ex.getMessage(), Map.of()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class})
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidation(Exception ex) {
        return ResponseEntity.badRequest().body(new ApiResponse<>(400, "提交内容不完整或格式不正确", Map.of()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleLargeImage(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(413).body(new ApiResponse<>(413, "图片不能超过 10 MB", Map.of()));
    }
}
