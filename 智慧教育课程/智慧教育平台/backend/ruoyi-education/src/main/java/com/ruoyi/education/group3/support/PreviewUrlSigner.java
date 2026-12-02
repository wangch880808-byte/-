package com.ruoyi.education.group3.support;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 课堂投影页签名工具：HMAC-SHA256 + 短有效期，签名原文由单一方法生成，签发与校验口径一致。
 */
@Component
public class PreviewUrlSigner
{
    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secret;
    private final long ttlSeconds;

    public PreviewUrlSigner(
            @Value("${education.preview.sign-secret:}") String configuredSecret,
            @Value("${ruoyi.token.secret:}") String tokenSecret,
            @Value("${education.preview.ttl-seconds:120}") long ttlSeconds)
    {
        String value = configuredSecret == null || configuredSecret.isBlank() ? tokenSecret : configuredSecret;
        if (value == null || value.isBlank())
        {
            throw new IllegalStateException("缺少预览签名密钥：请配置 education.preview.sign-secret");
        }
        this.secret = value.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = Math.max(30, ttlSeconds);
    }

    /** 下一个过期时间（epoch 秒）。 */
    public long nextExpiration()
    {
        return Instant.now().getEpochSecond() + ttlSeconds;
    }

    /** 生成签名，十六进制小写。 */
    public String sign(long releaseId, long resourceVersionId, long bindingId, long sessionId, int pageNo, long exp)
    {
        String canonical = canonical(releaseId, resourceVersionId, bindingId, sessionId, pageNo, exp);
        try
        {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        }
        catch (NoSuchAlgorithmException | InvalidKeyException error)
        {
            throw new IllegalStateException("预览签名初始化失败", error);
        }
    }

    /** 校验签名与有效期，签名比较使用常量时间。 */
    public boolean verify(
            long releaseId, long resourceVersionId, long bindingId, long sessionId, int pageNo, long exp, String sig)
    {
        if (sig == null || sig.isBlank() || exp <= Instant.now().getEpochSecond())
        {
            return false;
        }
        String expected = sign(releaseId, resourceVersionId, bindingId, sessionId, pageNo, exp);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                sig.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    private String canonical(long releaseId, long resourceVersionId, long bindingId, long sessionId, int pageNo, long exp)
    {
        return releaseId + "|" + resourceVersionId + "|" + bindingId + "|" + sessionId + "|" + pageNo + "|" + exp;
    }
}
