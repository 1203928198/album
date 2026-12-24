package com.example.ht.wechat.official;

import com.example.ht.common.Result;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

// 限定公众号接口；不改变项目其他接口原有异常响应。
@RestControllerAdvice(assignableTypes={OfficialAccountMessageController.class,OfficialAccountCallbackController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class OfficialAccountExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Result<Void>> status(ResponseStatusException e){return ResponseEntity.status(e.getStatus()).body(Result.error(e.getStatus().value(),e.getReason()));}
    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Result<Void>> transport(RestClientException e){return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Result.error(502,"微信公众号接口请求失败"));}
}
