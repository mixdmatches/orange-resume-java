package com.orange.resume.ai.memory;

import dev.langchain4j.data.message.ChatMessage;

/**
 * 单轮对话的历史快照，绑定在线程上。
 * LangChain4j 在一次调用中会多次回读 ChatMemoryStore，
 * 通过线程本地快照把同一轮对话收敛为一次数据库查询。
 */
public final class ChatHistorySnapshot {

    private static final InheritableThreadLocal<ChatHistorySnapshot> CURRENT = new InheritableThreadLocal<>();

    private volatile java.util.List<ChatMessage> messages;

    private ChatHistorySnapshot() {
    }

    /** 为当前线程开启一轮对话的快照 */
    public static ChatHistorySnapshot open() {
        ChatHistorySnapshot snapshot = new ChatHistorySnapshot();
        CURRENT.set(snapshot);
        return snapshot;
    }

    /** 结束当前线程的快照，释放引用 */
    public static void close() {
        CURRENT.remove();
    }

    /** 获取当前线程的快照，无快照时返回 null */
    public static ChatHistorySnapshot current() {
        return CURRENT.get();
    }

    /** 获取已缓存的快照，尚未加载时返回 null */
    public java.util.List<ChatMessage> messages() {
        return messages;
    }

    /** 缓存历史快照 */
    public void cache(java.util.List<ChatMessage> messages) {
        this.messages = messages;
    }
}