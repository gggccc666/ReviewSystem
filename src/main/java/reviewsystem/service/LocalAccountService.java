package reviewsystem.service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

public final class LocalAccountService {
    private final Path directory;

    public LocalAccountService(Path directory) {
        this.directory = directory;
    }

    public static String normalizeUsername(String input) {
        String username = input.strip().toLowerCase(Locale.ROOT);
        // 用户名也用于目录命名，只允许字符集中的字符，避免输入成为文件路径。
        if (!username.matches("[a-z0-9_-]{3,32}")) {
            throw new IllegalArgumentException("用户名须为 3～32 位字母、数字、下划线或连字符");
        }
        if (username.matches("con|prn|aux|nul|com[1-9]|lpt[1-9]")) {
            throw new IllegalArgumentException("该用户名是 Windows 保留名称");
        }
        return username;
    }

    public void register(String username, char[] password) throws IOException {
        username = normalizeUsername(username);
        String credentials = encodePassword(password);
        Files.createDirectories(directory);
        Files.writeString(directory.resolve(username + ".account"), credentials, StandardOpenOption.CREATE_NEW);
    }

    public boolean authenticate(String username, char[] password) throws IOException {
        username = normalizeUsername(username);
        if (password.length > 128) {
            return false;
        }
        try {
            return matchesPassword(password, Files.readString(directory.resolve(username + ".account")));
        } catch (NoSuchFileException e) {
            return false;
        }
    }

    public static String encodePassword(char[] password) {
        if (password.length < 8 || password.length > 128) {
            throw new IllegalArgumentException("密码须为 8～128 个字符");
        }
        // 盐是每个账户独有的随机值，密码相同的账户也会得到不同的摘要。
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        HexFormat hex = HexFormat.of();
        return hex.formatHex(salt) + ":" + hex.formatHex(derive(password, salt));
    }

    public static boolean matchesPassword(char[] password, String credentials) {
        String[] fields = credentials.split(":", -1);
        if (fields.length != 2 || !fields[0].matches("[a-f0-9]{32}")
                || !fields[1].matches("[a-f0-9]{64}")) {
            throw new IllegalStateException("账户凭据格式无效");
        }
        HexFormat hex = HexFormat.of();
        return MessageDigest.isEqual(hex.parseHex(fields[1]), derive(password, hex.parseHex(fields[0])));
    }

    private static byte[] derive(char[] password, byte[] salt) {
        var spec = new PBEKeySpec(password, salt, 600_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("无法计算密码摘要", e);
        } finally {
            spec.clearPassword();
        }
    }
}
