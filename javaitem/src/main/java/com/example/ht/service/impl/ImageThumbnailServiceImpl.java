package com.example.ht.service.impl;

import com.example.ht.service.ImageThumbnailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class ImageThumbnailServiceImpl implements ImageThumbnailService {
    private static final int MIN_WIDTH = 80;
    private static final int MAX_WIDTH = 1200;
    private static final float JPEG_QUALITY = 0.78f;

    @Value("${file.upload.path:./uploads}")
    private String uploadPath;

    @Override
    public ResponseEntity<?> serve(String requestUri) {
        ThumbnailRequest request = parseRequest(requestUri);
        if (request == null) {
            return ResponseEntity.badRequest().build();
        }
        try {
            Path thumbnail = getOrCreate(request.relativePath, request.width);
            if (thumbnail == null || !Files.isRegularFile(thumbnail)) {
                return ResponseEntity.notFound().build();
            }
            Resource resource = new FileSystemResource(thumbnail);
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic())
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_JPEG_VALUE)
                    .contentLength(Files.size(thumbnail))
                    .body(resource);
        } catch (IOException e) {
            log.warn("生成图片缩略图失败: {}", requestUri, e);
            return ResponseEntity.notFound().build();
        }
    }

    @Override
    public void preGenerate(String storedPathOrUrl, int width) {
        String relativePath = extractRelativeImagePath(storedPathOrUrl);
        if (relativePath == null) {
            return;
        }
        try {
            getOrCreate(relativePath, clampWidth(width));
        } catch (IOException e) {
            // 预生成失败不影响装修保存，访问时仍可按需生成或回退原图。
            log.warn("预生成店铺背景缩略图失败: {}", storedPathOrUrl, e);
        }
    }

    @Override
    public String buildThumbnailUrl(String originalUrl, int width) {
        if (originalUrl == null || originalUrl.trim().isEmpty()) {
            return null;
        }
        String url = originalUrl.trim();
        String marker = "/api/files/images/";
        int index = url.indexOf(marker);
        if (index >= 0) {
            return url.substring(0, index)
                    + "/api/files/thumb/" + clampWidth(width) + "/images/"
                    + url.substring(index + marker.length());
        }
        return url;
    }

    private Path getOrCreate(String relativePath, int width) throws IOException {
        Path imagesRoot = Paths.get(uploadPath, "images").toAbsolutePath().normalize();
        Path originalFile = imagesRoot.resolve(relativePath).normalize();
        if (!originalFile.startsWith(imagesRoot) || !Files.isRegularFile(originalFile)) {
            return null;
        }

        Path thumbnailRoot = Paths.get(uploadPath, ".thumb", String.valueOf(width), "images")
                .toAbsolutePath().normalize();
        Path thumbnailFile = thumbnailRoot.resolve(relativePath + ".jpg").normalize();
        if (!thumbnailFile.startsWith(thumbnailRoot)) {
            return null;
        }
        if (!isThumbnailFresh(originalFile, thumbnailFile)) {
            generateThumbnail(originalFile, thumbnailFile, width);
        }
        return thumbnailFile;
    }

    private ThumbnailRequest parseRequest(String requestUri) {
        if (requestUri == null) {
            return null;
        }
        final String marker = "/files/thumb/";
        int markerIndex = requestUri.indexOf(marker);
        if (markerIndex < 0) {
            return null;
        }
        String remaining = requestUri.substring(markerIndex + marker.length());
        int widthEnd = remaining.indexOf('/');
        if (widthEnd <= 0) {
            return null;
        }
        int width;
        try {
            width = clampWidth(Integer.parseInt(remaining.substring(0, widthEnd)));
        } catch (NumberFormatException e) {
            return null;
        }
        String imagePath = remaining.substring(widthEnd + 1);
        if (!imagePath.startsWith("images/")) {
            return null;
        }
        String relativePath = imagePath.substring("images/".length());
        if (!isSafeRelativePath(relativePath)) {
            return null;
        }
        return new ThumbnailRequest(width, relativePath);
    }

    private String extractRelativeImagePath(String value) {
        if (value == null) {
            return null;
        }
        String path = value.trim().replace('\\', '/');
        if (path.isEmpty()) {
            return null;
        }
        String[] markers = {"/api/files/images/", "/files/images/", "/uploads/images/"};
        for (String marker : markers) {
            int index = path.indexOf(marker);
            if (index >= 0) {
                String relative = path.substring(index + marker.length());
                return isSafeRelativePath(relative) ? relative : null;
            }
        }
        while (path.startsWith("/")) {
            path = path.substring(1);
        }
        if (path.startsWith("uploads/images/")) {
            path = path.substring("uploads/images/".length());
        } else if (path.startsWith("images/")) {
            path = path.substring("images/".length());
        } else {
            return null;
        }
        return isSafeRelativePath(path) ? path : null;
    }

    private boolean isSafeRelativePath(String path) {
        return path != null && !path.isEmpty() && !path.contains("..") && path.indexOf('\\') < 0;
    }

    private int clampWidth(int width) {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, width));
    }

    private boolean isThumbnailFresh(Path originalFile, Path thumbnailFile) throws IOException {
        return Files.isRegularFile(thumbnailFile)
                && Files.getLastModifiedTime(thumbnailFile)
                .compareTo(Files.getLastModifiedTime(originalFile)) >= 0;
    }

    private void generateThumbnail(Path originalFile, Path thumbnailFile, int maxWidth) throws IOException {
        Path parent = thumbnailFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        synchronized (thumbnailFile.toString().intern()) {
            if (isThumbnailFresh(originalFile, thumbnailFile)) {
                return;
            }
            BufferedImage source;
            try (InputStream inputStream = Files.newInputStream(originalFile)) {
                source = ImageIO.read(inputStream);
            }
            if (source == null || source.getWidth() <= 0 || source.getHeight() <= 0) {
                throw new IOException("不支持的图片格式");
            }
            int targetWidth = Math.min(maxWidth, source.getWidth());
            int targetHeight = Math.max(1,
                    Math.round(source.getHeight() * (targetWidth / (float) source.getWidth())));
            BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = target.createGraphics();
            try {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, targetWidth, targetHeight);
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
            } finally {
                graphics.dispose();
            }
            Path temporaryFile = Files.createTempFile(parent, "thumb-", ".jpg");
            try {
                writeJpeg(target, temporaryFile);
                try {
                    Files.move(temporaryFile, thumbnailFile,
                            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException atomicMoveError) {
                    Files.move(temporaryFile, thumbnailFile, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporaryFile);
            }
        }
    }

    private void writeJpeg(BufferedImage image, Path file) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("JPEG 编码器不可用");
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(file.toFile())) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            if (parameters.canWriteCompressed()) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionQuality(JPEG_QUALITY);
            }
            writer.write(null, new IIOImage(image, null, null), parameters);
        } finally {
            writer.dispose();
        }
    }

    private static final class ThumbnailRequest {
        private final int width;
        private final String relativePath;

        private ThumbnailRequest(int width, String relativePath) {
            this.width = width;
            this.relativePath = relativePath;
        }
    }
}
