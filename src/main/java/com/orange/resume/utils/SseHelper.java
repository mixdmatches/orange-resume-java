package com.orange.resume.utils;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/**
 * SSE 推送工具：封装 SseEmitter 的创建、帧推送与生命周期回调。
 * send(object) 由 Spring 自动序列化为 {@code data: <json>\n\n}，与前端解析对齐。
 */
@Component
public class SseHelper {

    private final TaskExecutor aiStreamExecutor;

    public SseHelper(@Qualifier("aiStreamExecutor") TaskExecutor aiStreamExecutor) {
        this.aiStreamExecutor = aiStreamExecutor;
    }

    /** 创建 SseEmitter，timeout=0 表示不超时（由前端包间超时控制断开） */
    public SseEmitter create() {
        return new SseEmitter(0L);
    }

    /** 推送一帧（Spring 自动输出 data: <json>\n\n）；客户端断开时静默忽略 */
    public void send(SseEmitter emitter, Object data) {
        try {
            emitter.send(data);
        } catch (IOException ignored) {
        }
    }

    /** 注册完成/超时/异常回调（任一触发即执行，用于落库收尾） */
    public void onFinalize(SseEmitter emitter, Runnable callback) {
        emitter.onCompletion(callback::run);
        emitter.onTimeout(callback::run);
        emitter.onError(ex -> callback.run());
    }

    /** 在 AI 流式专用线程池异步执行任务 */
    public void execute(Runnable task) {
        aiStreamExecutor.execute(task);
    }

    /** 正常完成 SSE 连接 */
    public void complete(SseEmitter emitter) {
        emitter.complete();
    }

    /** 推送错误帧并完成（忽略发送异常，保持 HTTP 200，前端按 error 帧处理） */
    public void sendErrorAndComplete(SseEmitter emitter, Object errorFrame) {
        try {
            emitter.send(errorFrame);
        } catch (Exception ignored) {
        }
        emitter.complete();
    }
}
