package com.example.ht.shop.service;

import com.example.ht.config.LocalFileConfig;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
@RequiredArgsConstructor
public class DomainDeployFileService {

    private static final int MAX_FILE_BYTES = 10 * 1024 * 1024;

    private final SysDocService sysDocService;
    private final LocalFileConfig localFileConfig;

    public FileContent read(Long docId) {
        SysDoc doc = sysDocService.getById(docId);
        if (doc == null) {
            throw new IllegalArgumentException("文件不存在");
        }
        try {
            byte[] bytes;
            if (Integer.valueOf(1).equals(doc.getStorageType())) {
                Path root = Paths.get(localFileConfig.getUploadPath()).toAbsolutePath().normalize();
                Path file = root.resolve(String.valueOf(doc.getLocalKey())).normalize();
                if (!file.startsWith(root)) {
                    throw new IllegalArgumentException("文件路径非法");
                }
                bytes = Files.readAllBytes(file);
            } else {
                String url = sysDocService.resolveAccessUrl(doc);
                if (!StringUtils.hasText(url) || !url.startsWith("http")) {
                    throw new IllegalArgumentException("文件存储地址不可读取");
                }
                bytes = readRemote(url);
            }
            if (bytes.length > MAX_FILE_BYTES) {
                throw new IllegalArgumentException("证书文件不能超过10MB");
            }
            return new FileContent(bytes, doc.getOriginalName(), doc.getMimeType());
        } catch (Exception e) {
            throw new IllegalArgumentException("读取文件失败: " + e.getMessage(), e);
        }
    }

    private byte[] readRemote(String address) throws Exception {
        try (InputStream input = new URL(address).openStream();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int len;
            while ((len = input.read(buffer)) != -1) {
                total += len;
                if (total > MAX_FILE_BYTES) {
                    throw new IllegalArgumentException("证书文件不能超过10MB");
                }
                output.write(buffer, 0, len);
            }
            return output.toByteArray();
        }
    }

    public static class FileContent {
        private final byte[] bytes;
        private final String fileName;
        private final String contentType;

        public FileContent(byte[] bytes, String fileName, String contentType) {
            this.bytes = bytes;
            this.fileName = fileName;
            this.contentType = contentType;
        }

        public byte[] getBytes() {
            return bytes;
        }

        public String getFileName() {
            return fileName;
        }

        public String getContentType() {
            return contentType;
        }
    }
}
