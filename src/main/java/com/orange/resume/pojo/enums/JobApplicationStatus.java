package com.orange.resume.pojo.enums;

import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import lombok.Getter;

import java.util.List;

/**
 * 投递状态：stageOrder 表示流程先后顺序（-1 表示流程外的终态）
 */
@Getter
public enum JobApplicationStatus {

    APPLIED("applied", "已投", 0),
    WRITTEN_TEST("written_test", "笔试", 1),
    FIRST_INTERVIEW("first_interview", "一面", 2),
    SECOND_INTERVIEW("second_interview", "二面", 3),
    THIRD_INTERVIEW("third_interview", "三面", 4),
    HR_INTERVIEW("hr_interview", "HR 面", 5),
    OFFER("offer", "Offer", 6),
    REJECTED("rejected", "已拒", -1),
    NO_RESPONSE("no_response", "无回应", -1);

    private final String code;
    private final String label;
    private final int stageOrder;

    JobApplicationStatus(String code, String label, int stageOrder) {
        this.code = code;
        this.label = label;
        this.stageOrder = stageOrder;
    }

    /**
     * 是否为终态（Offer / 已拒 / 无回应），终态不再提示跟进
     */
    public boolean isTerminal() {
        return this == OFFER || this == REJECTED || this == NO_RESPONSE;
    }

    /**
     * 是否为面试轮次（一面 ~ HR 面）
     */
    public boolean isInterviewStage() {
        return this == FIRST_INTERVIEW || this == SECOND_INTERVIEW
                || this == THIRD_INTERVIEW || this == HR_INTERVIEW;
    }

    /**
     * 是否已进入面试及之后环节，用于转化率统计
     */
    public boolean isAtOrAfterInterview() {
        return isInterviewStage() || this == OFFER;
    }

    /**
     * 按状态码解析，非法状态抛业务异常
     */
    public static JobApplicationStatus of(String code) {
        JobApplicationStatus status = fromCodeOrNull(code);
        if (status == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法的投递状态：" + code);
        }
        return status;
    }

    /**
     * 按状态码解析，非法或空返回 null
     */
    public static JobApplicationStatus fromCodeOrNull(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        for (JobApplicationStatus status : values()) {
            if (status.code.equalsIgnoreCase(code.trim())) {
                return status;
            }
        }
        return null;
    }

    /**
     * 取状态中文文案，未知状态原样返回
     */
    public static String labelOf(String code) {
        JobApplicationStatus status = fromCodeOrNull(code);
        return status == null ? code : status.label;
    }

    /**
     * 看板列顺序：流程列在前，终态列在后
     */
    public static List<JobApplicationStatus> boardOrder() {
        return List.of(APPLIED, WRITTEN_TEST, FIRST_INTERVIEW, SECOND_INTERVIEW,
                THIRD_INTERVIEW, HR_INTERVIEW, OFFER, REJECTED, NO_RESPONSE);
    }
}