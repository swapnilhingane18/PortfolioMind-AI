package com.swapnil.portfolioai.controller;

import com.swapnil.portfolioai.dto.ChatRequest;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

/** Bound JSON before deserializing it, including chunked requests with no Content-Length. */
@RestControllerAdvice
final class RequestBodyLimits extends RequestBodyAdviceAdapter {
    @Override
    public boolean supports(MethodParameter parameter, Type targetType,
            Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public HttpInputMessage beforeBodyRead(HttpInputMessage input, MethodParameter parameter,
            Type targetType, Class<? extends HttpMessageConverter<?>> converterType) throws IOException {
        int limit = targetType == ChatRequest.class ? 16 * 1024 : 128 * 1024;
        if (input.getHeaders().getContentLength() > limit) {
            throw new MaxUploadSizeExceededException(limit);
        }
        byte[] bytes = input.getBody().readNBytes(limit + 1);
        if (bytes.length > limit) {
            throw new MaxUploadSizeExceededException(limit);
        }
        return new HttpInputMessage() {
            @Override public HttpHeaders getHeaders() { return input.getHeaders(); }
            @Override public InputStream getBody() { return new ByteArrayInputStream(bytes); }
        };
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage input, MethodParameter parameter,
            Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        // PostgreSQL text cannot store NUL. Reject malformed Unicode before making a paid request.
        if (body instanceof ChatRequest chat && chat.message() != null &&
                (chat.message().indexOf(0) >= 0 || !StandardCharsets.UTF_8.newEncoder().canEncode(chat.message()))) {
            throw new HttpMessageNotReadableException("Invalid message text", input);
        }
        return body;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<?> oversized() {
        return ResponseEntity.status(413).body(Map.of("error", "Request exceeds the size limit."));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MultipartException.class})
    ResponseEntity<?> malformed() {
        return ResponseEntity.badRequest().body(Map.of("error", "Malformed request body."));
    }
}
