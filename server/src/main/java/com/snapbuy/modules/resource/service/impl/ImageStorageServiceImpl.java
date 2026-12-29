package com.snapbuy.modules.resource.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.core.security.SensitiveDataCipher;
import com.snapbuy.modules.resource.service.ImageStorageService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageStorageServiceImpl implements ImageStorageService {
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private final Path directory;
    private final SensitiveDataCipher cipher;
    private final Map<Path, Object> previewLocks = new ConcurrentHashMap<>();

    public ImageStorageServiceImpl(@Value("${snapbuy.upload-dir:./uploads}") String uploadDir, SensitiveDataCipher cipher) {
        directory = Path.of(uploadDir).toAbsolutePath().normalize();
        this.cipher = cipher;
    }

    @Override
    public Views.UploadedImageView save(MultipartFile file) {
        return new Views.UploadedImageView("/api/images/" + store(file, directory));
    }

    private String store(MultipartFile file, Path folder) {
        if (file == null || file.isEmpty()) throw new BusinessException("请选择图片文件");
        if (file.getSize() > MAX_BYTES) throw new BusinessException("图片不能超过 10 MB", HttpStatus.PAYLOAD_TOO_LARGE);
        ImageType type;
        try (InputStream input = file.getInputStream()) {
            type = detect(input.readNBytes(32));
        } catch (IOException ex) {
            throw new BusinessException("无法读取图片文件");
        }
        if (type == null) throw new BusinessException("仅支持 JPG、PNG、GIF、WebP、BMP 和 AVIF 图片");

        Path target = folder.resolve(UUID.randomUUID() + "." + type.extension);
        try {
            Files.createDirectories(folder);
            if (folder.equals(directory)) {
                try (InputStream input = file.getInputStream()) { Files.copy(input, target); }
            } else {
                Files.write(target, cipher.encryptBytes(file.getBytes()));
            }
            if (folder.equals(directory)) optimizedPreview(target);
        } catch (IOException ex) {
            try { Files.deleteIfExists(target); } catch (IOException ignored) { }
            throw new BusinessException("图片保存失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return target.getFileName().toString();
    }

    @Override
    public ImageFile get(String filename) {
        ImageFile original = get(filename, directory);
        Path preview = optimizedPreview(original.path());
        if (preview == null) return original;
        try {
            return new ImageFile(preview, "image/jpeg", Files.size(preview));
        } catch (IOException ex) {
            throw new BusinessException("图片读取失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public ImageFile getOriginal(String filename) {
        return get(filename, directory);
    }

    private Path optimizedPreview(Path source) {
        Path cache = directory.resolve(".optimized-images");
        Path target = cache.resolve(source.getFileName().toString() + ".jpg");
        if (Files.isRegularFile(target)) return target;
        Object lock = previewLocks.computeIfAbsent(target, ignored -> new Object());
        try {
            synchronized (lock) {
                if (Files.isRegularFile(target)) return target;
                try (ImageInputStream input = ImageIO.createImageInputStream(source.toFile())) {
                    if (input == null) return null;
                    var readers = ImageIO.getImageReaders(input);
                    if (!readers.hasNext()) return null;
                    ImageReader reader = readers.next();
                    try {
                        reader.setInput(input, true, true);
                        int width = reader.getWidth(0);
                        int height = reader.getHeight(0);
                        if (Files.size(source) < 350_000 && Math.max(width, height) <= 1600) return null;
                        int sample = Math.max(1, (int) Math.ceil(Math.max(width, height) / 1600.0));
                        var parameters = reader.getDefaultReadParam();
                        parameters.setSourceSubsampling(sample, sample, 0, 0);
                        BufferedImage decoded = reader.read(0, parameters);
                        if (decoded == null) return null;
                        double scale = Math.min(1.0, Math.min(1600.0 / decoded.getWidth(), 1600.0 / decoded.getHeight()));
                        int outWidth = Math.max(1, (int) Math.round(decoded.getWidth() * scale));
                        int outHeight = Math.max(1, (int) Math.round(decoded.getHeight() * scale));
                        BufferedImage output = new BufferedImage(outWidth, outHeight, BufferedImage.TYPE_INT_RGB);
                        Graphics2D graphics = output.createGraphics();
                        try {
                            graphics.setColor(Color.WHITE);
                            graphics.fillRect(0, 0, outWidth, outHeight);
                            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                            graphics.drawImage(decoded, 0, 0, outWidth, outHeight, null);
                        } finally {
                            graphics.dispose();
                            decoded.flush();
                        }
                        Files.createDirectories(cache);
                        Path temporary = Files.createTempFile(cache, "preview-", ".tmp");
                        try {
                            try (ImageOutputStream outputStream = ImageIO.createImageOutputStream(temporary.toFile())) {
                                var writers = ImageIO.getImageWritersByFormatName("jpeg");
                                if (!writers.hasNext()) return null;
                                var writer = writers.next();
                                try {
                                    writer.setOutput(outputStream);
                                    ImageWriteParam write = writer.getDefaultWriteParam();
                                    write.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                                    write.setCompressionQuality(0.82f);
                                    writer.write(null, new javax.imageio.IIOImage(output, null, null), write);
                                } finally {
                                    writer.dispose();
                                }
                            }
                            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                            return target;
                        } finally {
                            Files.deleteIfExists(temporary);
                            output.flush();
                        }
                    } finally {
                        reader.dispose();
                    }
                }
            }
        } catch (IOException | RuntimeException ex) {
            LoggerFactory.getLogger(ImageStorageService.class).warn("商品图片缩略图生成失败，继续使用原图：{}", source.getFileName(), ex);
            return null;
        } finally {
            previewLocks.remove(target, lock);
        }
    }

    private ImageFile get(String filename, Path folder) {
        if (!filename.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.(jpg|png|gif|webp|bmp|avif)"))
            throw new BusinessException("图片不存在", HttpStatus.NOT_FOUND);
        Path path = folder.resolve(filename);
        if (!Files.isRegularFile(path)) throw new BusinessException("图片不存在", HttpStatus.NOT_FOUND);
        try {
            ImageType type = ImageType.valueOf(filename.substring(filename.lastIndexOf('.') + 1).toUpperCase());
            return new ImageFile(path, type.contentType, Files.size(path));
        } catch (IOException ex) {
            throw new BusinessException("图片读取失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public void updateProfile(UserAccount user, Map<String, MultipartFile> files, String avatar, String wechat, String alipay) {
        user.setAvatarUrl(replace(user, user.getAvatarUrl(), avatar, files.get("avatarUrl")));
        user.setWechatCode(replace(user, user.getWechatCode(), wechat, files.get("wechatCode")));
        user.setAlipayCode(replace(user, user.getAlipayCode(), alipay, files.get("alipayCode")));
    }

    private String replace(UserAccount user, String old, String value, MultipartFile file) {
        if (file == null && java.util.Objects.equals(old, value)) return old;
        String prefix = "/api/user/profile/images/" + user.getId() + "/";
        Path folder = directory.resolve("profiles").resolve(user.getId().toString());
        if (file != null) {
            String filename = store(file, folder);
            removeAfter(folder.resolve(filename), TransactionSynchronization.STATUS_ROLLED_BACK);
            value = prefix + filename;
        } else if (value != null && value.startsWith("/api/user/profile/images/")) {
            throw new BusinessException("请重新选择个人图片");
        }
        if (old != null && old.startsWith(prefix)) {
            String filename = old.substring(prefix.length());
            if (filename.matches("[0-9a-f-]{36}\\.(jpg|png|gif|webp|bmp|avif)"))
                removeAfter(folder.resolve(filename), TransactionSynchronization.STATUS_COMMITTED);
        }
        return value;
    }

    private void removeAfter(Path file, int expectedStatus) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status != expectedStatus) return;
                try { Files.deleteIfExists(file); }
                catch (IOException ex) { LoggerFactory.getLogger(ImageStorageService.class).warn("个人图片清理失败", ex); }
            }
        });
    }

    @Override
    public ProfileImage profileImage(UserAccount owner, String filename) {
        String url = "/api/user/profile/images/" + owner.getId() + "/" + filename;
        if (!url.equals(owner.getAvatarUrl()) && !url.equals(owner.getWechatCode()) && !url.equals(owner.getAlipayCode()))
            throw new BusinessException("图片不存在", HttpStatus.NOT_FOUND);
        ImageFile file = get(filename, directory.resolve("profiles").resolve(owner.getId().toString()));
        try {
            return new ProfileImage(cipher.decryptBytes(Files.readAllBytes(file.path())), file.contentType());
        } catch (IOException | IllegalStateException ex) {
            throw new BusinessException("图片读取失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private ImageType detect(byte[] data) {
        if (startsWith(data, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF})) return ImageType.JPG;
        if (startsWith(data, new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A})) return ImageType.PNG;
        if (ascii(data, 0, "GIF87a") || ascii(data, 0, "GIF89a")) return ImageType.GIF;
        if (ascii(data, 0, "RIFF") && ascii(data, 8, "WEBP")) return ImageType.WEBP;
        if (ascii(data, 0, "BM")) return ImageType.BMP;
        if (ascii(data, 4, "ftyp") && (ascii(data, 8, "avif") || ascii(data, 8, "avis"))) return ImageType.AVIF;
        return null;
    }

    private boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) if (data[i] != prefix[i]) return false;
        return true;
    }

    private boolean ascii(byte[] data, int offset, String value) {
        byte[] expected = value.getBytes(StandardCharsets.US_ASCII);
        if (data.length < offset + expected.length) return false;
        for (int i = 0; i < expected.length; i++) if (data[offset + i] != expected[i]) return false;
        return true;
    }

    private enum ImageType {
        JPG("jpg", "image/jpeg"), PNG("png", "image/png"), GIF("gif", "image/gif"),
        WEBP("webp", "image/webp"), BMP("bmp", "image/bmp"), AVIF("avif", "image/avif");
        private final String extension;
        private final String contentType;
        ImageType(String extension, String contentType) { this.extension = extension; this.contentType = contentType; }
    }
}
