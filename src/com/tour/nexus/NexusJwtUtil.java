package com.tour.nexus;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tour.dao.Companys;
import com.tour.dao.Users;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class NexusJwtUtil {
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final long DEFAULT_TTL_SECONDS = 12L * 60L * 60L;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${enormity.nexus.jwt.secret:}")
    private String configuredSecret;

    @Value("${HOST_UUID:}")
    private String hostUuid;

    public long getTtlSeconds() {
        return DEFAULT_TTL_SECONDS;
    }

    public String createToken(Users user, Companys company) {
        long now = System.currentTimeMillis() / 1000L;
        long exp = now + DEFAULT_TTL_SECONDS;
        Map<String, Object> header = new LinkedHashMap<String, Object>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        payload.put("sub", user.getUsername());
        payload.put("userId", user.getUserid());
        payload.put("userName", user.getUsername());
        payload.put("companyId", company.getCompanyid());
        payload.put("companyCode", company.getCompanycode());
        payload.put("iat", now);
        payload.put("exp", exp);

        String encodedHeader = base64Url(toJson(header));
        String encodedPayload = base64Url(toJson(payload));
        String signingInput = encodedHeader + "." + encodedPayload;
        return signingInput + "." + base64Url(sign(signingInput));
    }

    public NexusPrincipal validate(String token) {
        if (!StringUtils.hasText(token)) {
            throw new IllegalArgumentException("Missing JWT token");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Malformed JWT token");
        }
        String signingInput = parts[0] + "." + parts[1];
        byte[] expected = sign(signingInput);
        byte[] actual = base64UrlDecode(parts[2]);
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new IllegalArgumentException("Invalid JWT signature");
        }

        Map<String, Object> payload = fromJson(new String(base64UrlDecode(parts[1]), StandardCharsets.UTF_8));
        long exp = getLong(payload.get("exp"), "exp");
        long now = System.currentTimeMillis() / 1000L;
        if (exp < now) {
            throw new IllegalArgumentException("JWT token expired");
        }

        Integer userId = Integer.valueOf((int)getLong(payload.get("userId"), "userId"));
        Integer companyId = Integer.valueOf((int)getLong(payload.get("companyId"), "companyId"));
        String userName = String.valueOf(payload.get("userName"));
        String companyCode = String.valueOf(payload.get("companyCode"));
        return new NexusPrincipal(userId, userName, companyId, companyCode, exp);
    }

    public NexusPrincipal validateToken(String token) {
        return this.validate(token);
    }

    public NexusPrincipal verifyToken(String token) {
        return this.validate(token);
    }

    private String toJson(Map<String, Object> value) {
        try {
            return this.objectMapper.writeValueAsString(value);
        }
        catch (Exception ex) {
            throw new IllegalStateException("Unable to serialize JWT", ex);
        }
    }

    private Map<String, Object> fromJson(String value) {
        try {
            return this.objectMapper.readValue(value, new TypeReference<Map<String, Object>>() {});
        }
        catch (Exception ex) {
            throw new IllegalArgumentException("Unable to parse JWT payload", ex);
        }
    }

    private byte[] sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(getSecret().getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        }
        catch (Exception ex) {
            throw new IllegalStateException("Unable to sign JWT", ex);
        }
    }

    private String getSecret() {
        if (StringUtils.hasText(this.configuredSecret)) {
            return this.configuredSecret;
        }
        String envSecret = System.getenv("ENORMITY_NEXUS_JWT_SECRET");
        if (StringUtils.hasText(envSecret)) {
            return envSecret;
        }
        if (StringUtils.hasText(this.hostUuid)) {
            return this.hostUuid;
        }
        String envHostUuid = System.getenv("HOST_UUID");
        if (StringUtils.hasText(envHostUuid)) {
            return envHostUuid;
        }
        throw new IllegalStateException("Nexus JWT secret is not configured. Set enormity.nexus.jwt.secret or HOST_UUID.");
    }

    private static String base64Url(String value) {
        return base64Url(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String base64Url(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static byte[] base64UrlDecode(String value) {
        return Base64.getUrlDecoder().decode(value);
    }

    private static long getLong(Object value, String name) {
        if (value instanceof Number) {
            return ((Number)value).longValue();
        }
        if (value != null) {
            return Long.parseLong(String.valueOf(value));
        }
        throw new IllegalArgumentException("Missing JWT claim: " + name);
    }
}
