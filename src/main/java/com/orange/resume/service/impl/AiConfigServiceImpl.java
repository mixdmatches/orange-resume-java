package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.config.AiProperties;
import com.orange.resume.mapper.AiPreferenceMapper;
import com.orange.resume.mapper.AiProviderMapper;
import com.orange.resume.pojo.dto.CreateAiConfigDTO;
import com.orange.resume.pojo.dto.SelModelAndPromptDTO;
import com.orange.resume.pojo.entity.AiPreference;
import com.orange.resume.pojo.entity.AiProvider;
import com.orange.resume.pojo.vo.AiCredentialsVO;
import com.orange.resume.pojo.vo.MaskedProviderVO;
import com.orange.resume.pojo.vo.SelModelAndPromptVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.AiConfigService;
import com.orange.resume.utils.AesUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * AI 配置业务实现，AES-256-GCM 加解密与 Node 版本兼容
 */
@Service
@RequiredArgsConstructor
public class AiConfigServiceImpl implements AiConfigService {

    private static final String MASK = "****";

    private final AiProviderMapper providerMapper;
    private final AiPreferenceMapper preferenceMapper;
    private final AiProperties aiProperties;

    @Override
    public String addOrUpdateAiConfig(CreateAiConfigDTO dto) {
        Integer userId = LoginUser.current().userId();
        if (dto.apiKeyEnc() == null || dto.apiKeyEnc().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "API Key 不能为空");
        }
        if (dto.apiKeyEnc().contains("****")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "API Key 不能包含 ****");
        }
        String providerId = dto.providerId() == null || dto.providerId().isBlank()
                ? UUID.randomUUID().toString().substring(0, 8) : dto.providerId();

        AiProvider exist = providerMapper.selectOne(Wrappers.<AiProvider>lambdaQuery()
                .eq(AiProvider::getUserId, userId)
                .eq(AiProvider::getProviderId, providerId)
                .last("LIMIT 1"));
        if (exist == null) {
            AiProvider created = new AiProvider();
            created.setUserId(userId);
            created.setProviderId(providerId);
            created.setProviderName(dto.providerName());
            created.setApiKeyCipher(AesUtil.encrypt(dto.apiKeyEnc(), aiProperties.encryptionKey()));
            created.setApiKeyLast4(last4(dto.apiKeyEnc()));
            created.setModelId(dto.modelId());
            created.setApiEndpoint(dto.apiEndpoint());
            providerMapper.insert(created);
        } else {
            exist.setProviderName(dto.providerName());
            exist.setApiKeyCipher(AesUtil.encrypt(dto.apiKeyEnc(), aiProperties.encryptionKey()));
            exist.setApiKeyLast4(last4(dto.apiKeyEnc()));
            exist.setModelId(dto.modelId());
            exist.setApiEndpoint(dto.apiEndpoint());
            providerMapper.updateById(exist);
        }
        return providerId;
    }

    @Override
    public List<MaskedProviderVO> getAiConfig() {
        Integer userId = LoginUser.current().userId();
        List<AiProvider> rows = providerMapper.selectList(Wrappers.<AiProvider>lambdaQuery()
                .eq(AiProvider::getUserId, userId)
                .orderByAsc(AiProvider::getProviderId));
        return rows.stream().map(row -> new MaskedProviderVO(
                row.getProviderId(),
                row.getProviderName(),
                decryptOrMask(row.getApiKeyCipher()),
                row.getModelId(),
                row.getApiEndpoint() == null ? "" : row.getApiEndpoint()
        )).toList();
    }

    @Override
    public AiCredentialsVO getCurrentAiConfig() {
        return resolveCredentials(null);
    }

    @Override
    public AiCredentialsVO resolveCredentials(String providerId) {
        Integer userId = LoginUser.current().userId();
        String finalProviderId = providerId;
        if (finalProviderId == null || finalProviderId.isBlank()) {
            AiPreference preference = preferenceMapper.selectById(userId);
            finalProviderId = preference == null ? null : preference.getSelectedProviderId();
        }
        if (finalProviderId == null || finalProviderId.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请先前往设置页，选择并保存要使用的 AI 服务商");
        }
        AiProvider provider = providerMapper.selectOne(Wrappers.<AiProvider>lambdaQuery()
                .eq(AiProvider::getUserId, userId)
                .eq(AiProvider::getProviderId, finalProviderId)
                .last("LIMIT 1"));
        return buildCredentials(provider);
    }

    @Override
    public String resolveSelectedProviderId() {
        Integer userId = LoginUser.current().userId();
        AiPreference preference = preferenceMapper.selectById(userId);
        return preference == null ? null : preference.getSelectedProviderId();
    }

    /** 校验服务商配置完整性并解密返回明文凭证 */
    private AiCredentialsVO buildCredentials(AiProvider provider) {
        if (provider == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "AI 服务商配置不存在，请重新保存");
        }
        if (provider.getApiKeyCipher() == null || provider.getApiKeyCipher().length == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该服务商未配置 API Key，请补全后再试");
        }
        if (provider.getApiEndpoint() == null || provider.getApiEndpoint().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该服务商未配置 API 端点，请补全后再试");
        }
        if (provider.getModelId() == null || provider.getModelId().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该服务商未配置模型 ID，请补全后再试");
        }
        try {
            return new AiCredentialsVO(
                    AesUtil.decrypt(provider.getApiKeyCipher(), aiProperties.encryptionKey()),
                    provider.getApiEndpoint(),
                    provider.getModelId());
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "API Key 解密失败，请重新保存该服务商的 API Key");
        }
    }

    @Override
    public void deleteAiConfig(String providerId) {
        Integer userId = LoginUser.current().userId();
        providerMapper.delete(Wrappers.<AiProvider>lambdaQuery()
                .eq(AiProvider::getUserId, userId)
                .eq(AiProvider::getProviderId, providerId));
    }

    @Override
    public SelModelAndPromptVO getSelModelAndPrompt() {
        Integer userId = LoginUser.current().userId();
        AiPreference preference = preferenceMapper.selectById(userId);
        return new SelModelAndPromptVO(
                preference == null ? "" : (preference.getSelectedProviderId() == null ? "" : preference.getSelectedProviderId()),
                preference == null ? "" : (preference.getPolishPrompt() == null ? "" : preference.getPolishPrompt())
        );
    }

    @Override
    public void updateSelModelAndPrompt(SelModelAndPromptDTO dto) {
        Integer userId = LoginUser.current().userId();
        AiPreference exist = preferenceMapper.selectById(userId);
        if (exist == null) {
            AiPreference created = new AiPreference();
            created.setUserId(userId);
            created.setSelectedProviderId(dto.selectedProviderId());
            created.setPolishPrompt(dto.polishPrompt());
            preferenceMapper.insert(created);
        } else {
            exist.setSelectedProviderId(dto.selectedProviderId());
            exist.setPolishPrompt(dto.polishPrompt());
            preferenceMapper.updateById(exist);
        }
    }

    /**
     * 解密 apiKey，失败返回 ****
     */
    private String decryptOrMask(byte[] cipher) {
        if (cipher == null) {
            return "";
        }
        try {
            return AesUtil.decrypt(cipher, aiProperties.encryptionKey());
        } catch (Exception e) {
            return MASK;
        }
    }

    /**
     * 取明文最后 4 位
     */
    private String last4(String text) {
        return text.length() <= 4 ? text : text.substring(text.length() - 4);
    }
}
