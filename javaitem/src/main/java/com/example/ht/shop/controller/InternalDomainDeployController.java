package com.example.ht.shop.controller;

import com.example.ht.common.Result;
import com.example.ht.shop.dto.DomainDeployTaskDTO;
import com.example.ht.shop.service.DomainDeployFileService;
import com.example.ht.shop.service.ShopDomainDeployTaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequestMapping("/internal/domain-deploy")
@RequiredArgsConstructor
public class InternalDomainDeployController {

    private final ShopDomainDeployTaskService taskService;
    private final DomainDeployFileService fileService;

    @Value("${domain-deployer.token:}")
    private String deployerToken;

    @PostMapping("/tasks/claim")
    public Result<DomainDeployTaskDTO> claim(@RequestHeader("X-Deploy-Token") String token,
                                             @RequestBody(required = false) Map<String, Object> body) {
        requireToken(token);
        String workerId = body == null || body.get("workerId") == null
                ? null : String.valueOf(body.get("workerId"));
        return Result.success(taskService.claimNext(workerId));
    }

    @PostMapping("/tasks/{taskId}/complete")
    public Result<Void> complete(@RequestHeader("X-Deploy-Token") String token,
                                 @PathVariable Long taskId,
                                 @RequestBody Map<String, Object> body) {
        requireToken(token);
        boolean success = Boolean.TRUE.equals(body.get("success"));
        String configVersion = body.get("configVersion") == null ? null : String.valueOf(body.get("configVersion"));
        String errorMessage = body.get("errorMessage") == null ? null : String.valueOf(body.get("errorMessage"));
        taskService.complete(taskId, success, configVersion, errorMessage);
        return Result.success();
    }

    @GetMapping("/files/{docId}")
    public ResponseEntity<byte[]> file(@RequestHeader("X-Deploy-Token") String token,
                                       @PathVariable Long docId) {
        requireToken(token);
        DomainDeployFileService.FileContent content = fileService.read(docId);
        String fileName = StringUtils.hasText(content.getFileName()) ? content.getFileName() : "certificate.pem";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + sanitizeFileName(fileName) + "\"")
                .body(content.getBytes());
    }

    private void requireToken(String supplied) {
        if (!StringUtils.hasText(deployerToken)) {
            throw new IllegalStateException("domain-deployer.token未配置");
        }
        boolean matched = supplied != null && MessageDigest.isEqual(
                deployerToken.getBytes(StandardCharsets.UTF_8),
                supplied.getBytes(StandardCharsets.UTF_8));
        if (!matched) {
            throw new IllegalArgumentException("部署器令牌无效");
        }
    }

    private String sanitizeFileName(String value) {
        return value.replaceAll("[\\r\\n\"\\\\/]", "_");
    }
}
