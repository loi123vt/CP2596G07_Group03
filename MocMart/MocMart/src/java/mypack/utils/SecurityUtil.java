package mypack.utils;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.Part;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.UUID;

public final class SecurityUtil {

    private SecurityUtil() {}

    /**
     * UTF-8 keeps passwords compatible with the SHA-256 hashes seeded in SQL Server.
     */
    public static String sha256Hex(String plainText) {
        if (plainText == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(plainText.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 error", e);
        }
    }

    public static String maskCardNumber(String card) {
        if (card == null || card.isBlank()) return "";
        String digits = card.replaceAll("\\s+", "");
        if (digits.length() < 4) return "****";
        return "**** **** **** " + digits.substring(digits.length() - 4);
    }

    public static String formatVnd(BigDecimal amount) {
        if (amount == null) return "0 ₫";
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.forLanguageTag("vi-VN"));
        symbols.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0", symbols);
        return df.format(amount) + " ₫";
    }

    public static String resolveImageUrl(String contextPath, String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) return "";
        String path = imageUrl.trim();
        if (path.startsWith("http://") || path.startsWith("https://")) return path;
        if (!path.startsWith("/")) {
            path = path.startsWith("images/") ? "/resources/" + path : "/" + path;
        }
        return (contextPath == null ? "" : contextPath) + path;
    }

    public static String buildVietQrUrl(String orderCode, BigDecimal amount) {
        long vnd = amount != null ? amount.longValue() : 0L;
        String addInfo = URLEncoder.encode("MOCMART " + orderCode, StandardCharsets.UTF_8);
        String accName = URLEncoder.encode("SIEU THI MOCMART", StandardCharsets.UTF_8);
        return "https://img.vietqr.io/image/VCB-1029384756-compact2.png?amount=" + vnd
                + "&addInfo=" + addInfo + "&accountName=" + accName;
    }

    public static String saveUploadedImage(Part part, ServletContext ctx, String subfolder) throws Exception {
        if (part == null || part.getSize() <= 0) return null;
        if (!"products".equals(subfolder) && !"banners".equals(subfolder) && !"news".equals(subfolder)) {
            throw new Exception("Invalid image upload location.");
        }
        String submitted = part.getSubmittedFileName();
        String ext = ".jpg";
        if (submitted != null && submitted.contains(".")) {
            ext = submitted.substring(submitted.lastIndexOf('.')).toLowerCase();
        }
        if (!ext.matches("\\.(jpg|jpeg|png|webp|gif)")) {
            throw new Exception("Only JPG, PNG, WEBP, or GIF image files are supported.");
        }
        String fileName = UUID.randomUUID().toString().replace("-", "") + ext;
        Path uploadDir = Path.of(System.getProperty("user.home"), "MocMartUploads", subfolder);
        Files.createDirectories(uploadDir);
        Path target = uploadDir.resolve(fileName);
        try (InputStream in = part.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return "/product-images/" + subfolder + "/" + fileName;
    }
}
