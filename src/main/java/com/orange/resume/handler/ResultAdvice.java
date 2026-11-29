package com.orange.resume.handler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * 成功响应自动包裹为 { code, message, data }
 * 只作用于本项目 controller 包，避免污染 Swagger 等框架接口
 */
@RestControllerAdvice(basePackages = "com.orange.resume.controller")
@RequiredArgsConstructor
public class ResultAdvice implements ResponseBodyAdvice<Object> {

    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        // SseEmitter 等流式返回值不包裹，避免破坏 data: 帧格式
        return !ResponseBodyEmitter.class.isAssignableFrom(returnType.getParameterType());
    }

    @Override
    public Object beforeBodyWrite(Object body,
                                  MethodParameter returnType,
                                  MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request,
                                  ServerHttpResponse response) {
        // 已经是统一结构或全局异常处理器返回的结果，直接放行
        if (body instanceof Result<?>) {
            return body;
        }
        // String 返回值会走 StringHttpMessageConverter，需要手动序列化
        if (body instanceof String str) {
            try {
                return objectMapper.writeValueAsString(Result.success(str));
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("响应序列化失败", e);
            }
        }
        return Result.success(body);
    }
}
