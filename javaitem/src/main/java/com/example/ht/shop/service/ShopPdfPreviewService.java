package com.example.ht.shop.service;

import com.example.ht.config.LocalFileConfig;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.mapper.SysDocMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.PreDestroy;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.imageio.ImageIO;

/**
 * 店铺PDF首页预览图生成服务
 *
 * 异步渲染PDF第1页为JPG，写到与原PDF相同的目录、相同文件名，仅后缀改为 .jpg。
 * 生成失败不影响主流程（与视频封面生成同样的容错策略）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopPdfPreviewService {

    /** 渲染DPI：150（A4约1240x1754px），清晰度与体积/耗时的平衡点；如仍不够清晰可提到200 */
    private static final float RENDER_DPI = 200f;

    private final SysDocMapper sysDocMapper;
    private final LocalFileConfig localFileConfig;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread t = new Thread(runnable, "shop-pdf-preview");
        t.setDaemon(true);
        return t;
    });

    /** 异步生成PDF首页预览图（原路径，后缀改为.jpg） */
    public void generatePreviewAsync(Long docId) {
        if (docId == null) {
            return;
        }
        executor.execute(() -> {
            try {
                generatePreview(docId);
            } catch (Exception e) {
                log.warn("生成店铺PDF首页预览图失败: docId={}", docId, e);
            }
        });
    }

    private void generatePreview(Long docId) throws Exception {
        SysDoc doc = sysDocMapper.selectById(docId);
        if (doc == null) {
            log.warn("生成PDF预览图时sys_doc不存在: docId={}", docId);
            return;
        }
        String localKey = normalizeKey(doc.getLocalKey());
        if (!StringUtils.hasText(localKey)) {
            log.info("PDF未存储在本地，跳过预览图生成: docId={}, storageType={}", docId, doc.getStorageType());
            return;
        }
        Path uploadBasePath = Paths.get(localFileConfig.getUploadPath()).toAbsolutePath().normalize();
        Path pdfPath = uploadBasePath.resolve(localKey).normalize();
        if (!pdfPath.startsWith(uploadBasePath) || !Files.exists(pdfPath)) {
            log.warn("PDF本地文件不存在，跳过预览图生成: docId={}, path={}", docId, pdfPath);
            return;
        }
        String fileName = pdfPath.getFileName().toString();
        if (!fileName.toLowerCase().endsWith(".pdf")) {
            log.warn("sys_doc文件非PDF，跳过预览图生成: docId={}, localKey={}", docId, localKey);
            return;
        }

        Path jpgPath = pdfPath.resolveSibling(fileName.substring(0, fileName.length() - 4) + ".jpg");
        long start = System.currentTimeMillis();
        try (PDDocument document = PDDocument.load(pdfPath.toFile())) {
            if (document.isEncrypted()) {
                log.warn("PDF已加密，无法生成预览图: docId={}", docId);
                return;
            }
            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage image = renderer.renderImageWithDPI(0, RENDER_DPI);
            ImageIO.write(toRgb(image), "jpg", jpgPath.toFile());
        }
        log.info("生成店铺PDF首页预览图完成: docId={}, path={}, 耗时={}ms",
                docId, jpgPath, System.currentTimeMillis() - start);
    }

    /** JPG不支持透明通道，统一铺白底转RGB */
    private BufferedImage toRgb(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_INT_RGB) {
            return source;
        }
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = rgb.createGraphics();
        try {
            g.drawImage(source, 0, 0, java.awt.Color.WHITE, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }

    private String normalizeKey(String key) {
        if (!StringUtils.hasText(key)) {
            return key;
        }
        String normalized = key.trim().replace("\\", "/");
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }
}
