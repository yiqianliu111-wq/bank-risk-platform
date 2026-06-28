package com.example.bankrisk.security;

import com.example.bankrisk.config.AppProperties;
import com.example.bankrisk.exception.ApiException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class JwtService {
    private final ObjectMapper objectMapper;
    private final byte[] secret;

    public JwtService(ObjectMapper objectMapper, AppProperties appProperties) {
        this.objectMapper = objectMapper;
        this.secret = appProperties.getJwtSecret().getBytes(StandardCharsets.UTF_8);
    }

    public String issue(UserPrincipal user) {
        try {
            Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", user.username());
            payload.put("uid", user.id());
            payload.put("name", user.displayName());
            payload.put("role", user.roleCode());
            payload.put("exp", Instant.now().plusSeconds(8 * 60 * 60).getEpochSecond());
            String headerPart = b64(objectMapper.writeValueAsBytes(header));
            String payloadPart = b64(objectMapper.writeValueAsBytes(payload));
            String signingInput = headerPart + "." + payloadPart;
            return signingInput + "." + b64(hmac(signingInput));
        } catch (Exception ex) {
            throw new ApiException(500, "登录令牌生成失败");
        }
    }

    public UserPrincipal verify(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw new ApiException(401, "登录令牌格式不正确");
            }
            String signingInput = parts[0] + "." + parts[1];
            String expected = b64(hmac(signingInput));
            if (!constantTimeEquals(expected, parts[2])) {
                throw new ApiException(401, "登录令牌签名校验失败");
            }
            Map<String, Object> payload = objectMapper.readValue(Base64.getUrlDecoder().decode(parts[1]), new TypeReference<>() {
            });
            long exp = ((Number) payload.get("exp")).longValue();
            if (Instant.now().getEpochSecond() > exp) {
                throw new ApiException(401, "登录令牌已过期");
            }
            return new UserPrincipal(
                    ((Number) payload.get("uid")).longValue(),
                    String.valueOf(payload.get("sub")),
                    String.valueOf(payload.get("name")),
                    String.valueOf(payload.get("role"))
            );
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(401, "登录令牌无效");
        }
    }

    private byte[] hmac(String input) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
    }

    private String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private boolean constantTimeEquals(String left, String right) {
        if (left.length() != right.length()) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < left.length(); i++) {
            result |= left.charAt(i) ^ right.charAt(i);
        }
        return result == 0;
    }
}
