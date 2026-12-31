package api.movements.application.keep;

import org.apache.commons.lang3.StringUtils;
import api.movements.shared.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.encrypt.AesGcmBytesEncryptor;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Component
public class KeepKeyCipher {

    private static final String SALT = "6b6565702d617069";

    private final BytesEncryptor encryptor;

    public KeepKeyCipher(@Value("${keep.key-secret:}") String secret) {
        this.encryptor = StringUtils.isBlank(secret) ? null : AesGcmBytesEncryptor.withPassword(secret, SALT).build();
    }

    public String encrypt(String key) {
        return Base64.getEncoder().encodeToString(required().encrypt(key.getBytes(StandardCharsets.UTF_8)));
    }

    public String decrypt(String encrypted) {
        return new String(required().decrypt(Base64.getDecoder().decode(encrypted)), StandardCharsets.UTF_8);
    }

    private BytesEncryptor required() {
        if (encryptor == null) {
            throw new BusinessException("La integración con Keep no está configurada: falta KEEP_KEY_SECRET");
        }
        return encryptor;
    }
}
