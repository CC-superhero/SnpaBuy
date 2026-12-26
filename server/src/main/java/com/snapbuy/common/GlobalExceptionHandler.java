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
