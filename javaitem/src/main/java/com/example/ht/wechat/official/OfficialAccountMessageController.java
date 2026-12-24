package com.example.ht.wechat.official;

import com.example.ht.common.Result;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import javax.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/official-account")
public class OfficialAccountMessageController {
    private final OfficialAccountProperties properties;
    private final OfficialAccountService service;

    @PostMapping("/template-message")
    public Result<JsonNode> send(@RequestHeader(value="X-Internal-Token",required=false) String token,@Valid @RequestBody OfficialTemplateMessage message) {
        if(!StringUtils.hasText(properties.getInternalToken()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"公众号内部调用令牌未配置");
        if(token==null || !MessageDigest.isEqual(properties.getInternalToken().getBytes(StandardCharsets.UTF_8),token.getBytes(StandardCharsets.UTF_8)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"公众号内部调用令牌无效");
        return Result.success(service.send(message));
    }
}
