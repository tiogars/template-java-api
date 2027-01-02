package fr.tiogars.domaintemplate.settings.mcp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class McpAccessService {

    private static final Pattern TOKEN_FORMAT = Pattern.compile("mcp_[A-Za-z0-9_-]{43}");
    private final McpAccessRepository repository;
    private final SecureRandom random = new SecureRandom();

    McpAccessService(McpAccessRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public boolean isActive() {
        return repository.existsById(McpAccessEntity.SETTINGS_ID);
    }

    @Transactional
    public String rotate() {
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String token = "mcp_" + Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        repository.save(new McpAccessEntity(HexFormat.of().formatHex(digest(token))));
        return token;
    }

    @Transactional
    public void revoke() {
        repository.deleteById(McpAccessEntity.SETTINGS_ID);
    }

    @Transactional(readOnly = true)
    public boolean accepts(String token) {
        if (token == null || !TOKEN_FORMAT.matcher(token).matches()) {
            return false;
        }
        return repository.findById(McpAccessEntity.SETTINGS_ID)
                .map(access -> MessageDigest.isEqual(HexFormat.of().parseHex(access.tokenHash()), digest(token)))
                .orElse(false);
    }

    private static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
