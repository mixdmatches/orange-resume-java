package com.orange.resume.controller;

import com.orange.resume.common.result.Result;
import com.orange.resume.pojo.dto.CreateAiConfigDTO;
import com.orange.resume.pojo.dto.SelModelAndPromptDTO;
import com.orange.resume.pojo.vo.AiCredentialsVO;
import com.orange.resume.pojo.vo.MaskedProviderVO;
import com.orange.resume.pojo.vo.SelModelAndPromptVO;
import com.orange.resume.service.AiConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * AI 配置接口，路径与 Node 版本保持一致（挂在 /user 下）
 */
@Tag(name = "AI 配置")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class AiConfigController {

    private final AiConfigService aiConfigService;

    @Operation(summary = "新增或更新 AI 服务商配置")
    @PostMapping("/ai-config")
    public Result<Map<String, String>> addOrUpdate(@Valid @RequestBody CreateAiConfigDTO dto) {
        return Result.success(Map.of("providerId", aiConfigService.addOrUpdateAiConfig(dto)));
    }

    @Operation(summary = "获取全部 AI 服务商配置（apiKey 已解密）")
    @GetMapping("/ai-config")
    public Result<List<MaskedProviderVO>> list() {
        return Result.success(aiConfigService.getAiConfig());
    }

    @Operation(summary = "获取当前生效的 AI 调用凭证")
    @GetMapping("/current-ai-config")
    public Result<AiCredentialsVO> current() {
        return Result.success(aiConfigService.getCurrentAiConfig());
    }

    @Operation(summary = "删除 AI 服务商配置")
    @DeleteMapping("/ai-config/{providerId}")
    public Result<Map<String, Boolean>> delete(@PathVariable("providerId") String providerId) {
        aiConfigService.deleteAiConfig(providerId);
        return Result.success(Map.of("success", true));
    }

    @Operation(summary = "获取选中服务商与润色提示词")
    @GetMapping("/ai-config/sel-model-and-prompt")
    public Result<SelModelAndPromptVO> getSelModelAndPrompt() {
        return Result.success(aiConfigService.getSelModelAndPrompt());
    }

    @Operation(summary = "更新选中服务商与润色提示词")
    @PutMapping("/ai-config/sel-model-and-prompt")
    public Result<Map<String, Boolean>> updateSelModelAndPrompt(@RequestBody SelModelAndPromptDTO dto) {
        aiConfigService.updateSelModelAndPrompt(dto);
        return Result.success(Map.of("success", true));
    }
}
