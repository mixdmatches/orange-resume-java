package com.orange.resume.service;

import com.orange.resume.pojo.dto.CreateAiConfigDTO;
import com.orange.resume.pojo.dto.SelModelAndPromptDTO;
import com.orange.resume.pojo.vo.AiCredentialsVO;
import com.orange.resume.pojo.vo.MaskedProviderVO;
import com.orange.resume.pojo.vo.SelModelAndPromptVO;

import java.util.List;

/**
 * AI 配置业务接口
 */
public interface AiConfigService {

    /** 新增或更新服务商配置，返回 providerId */
    String addOrUpdateAiConfig(Integer userId, CreateAiConfigDTO dto);

    /** 获取全部服务商配置（apiKey 已解密） */
    List<MaskedProviderVO> getAiConfig(Integer userId);

    /** 获取当前生效的 AI 调用凭证 */
    AiCredentialsVO getCurrentAiConfig(Integer userId);

    /** 解析生效凭证：指定 providerId 优先，否则用用户默认选中的服务商 */
    AiCredentialsVO resolveCredentials(Integer userId, String providerId);

    /** 解析用户当前选中的服务商 ID（未配置返回 null） */
    String resolveSelectedProviderId(Integer userId);

    /** 删除服务商配置 */
    void deleteAiConfig(Integer userId, String providerId);

    /** 获取选中服务商与润色提示词 */
    SelModelAndPromptVO getSelModelAndPrompt(Integer userId);

    /** 更新选中服务商与润色提示词 */
    void updateSelModelAndPrompt(Integer userId, SelModelAndPromptDTO dto);
}
