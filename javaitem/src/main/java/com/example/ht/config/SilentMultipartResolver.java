package com.example.ht.config;


import org.springframework.web.multipart.support.StandardServletMultipartResolver;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class SilentMultipartResolver extends StandardServletMultipartResolver {

    @Override
    public void cleanupMultipart(org.springframework.web.multipart.MultipartHttpServletRequest request) {
        try {
            super.cleanupMultipart(request);
        } catch (UncheckedIOException e) {
            // 特别处理Windows系统上删除临时文件失败的问题
            handleTempFileCleanupError(e);
        } catch (Throwable t) {
            // 完全忽略其他清理错误，不记录警告
            // 这是Windows系统的正常行为，不需要处理
        }
    }
    
    /**
     * 处理临时文件清理错误，特别是Windows系统上删除临时文件失败的问题
     * 
     * @param e UncheckedIOException异常
     */
    private void handleTempFileCleanupError(UncheckedIOException e) {
        // 在Windows系统上，这是正常现象，不需要特殊处理
        // 临时文件会在系统重启时自动清理
    }
}