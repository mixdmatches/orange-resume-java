package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/** PDF 文本转 JSON 请求 */
public record PdfToJsonRequest(
        @NotBlank(message = "PDF 文本不能为空") String pdfText
) {
}
