package com.example.ht.exception;

import com.example.ht.common.ErrorCode;
import com.example.ht.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.validation.BindException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import javax.validation.ConstraintViolationException;
import javax.validation.ValidationException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBiz(BusinessException ex) {
        log.warn("业务异常: {}", ex.getMessage(), ex);
        return Result.error(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(ServiceException.class)
    public Result<Void> handleSvc(ServiceException ex) {
        log.error("服务异常: {}", ex.getMessage(), ex);
        return Result.error(ex.getCode(), ex.getMessage());
    }


    /**
     * 唯一索引冲突（管理端道具ID重复填写会走到这里）。
     *
     * <p>若交给下面的 {@link #handleRuntimeException}，前端只会看到一大段
     * "Duplicate entry 'xxx' for key 'mp_product_id'" 的 SQL 细节；
     * 这里翻译成中文提示，甲方能直接看懂要改哪里。</p>
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException ex) {
        log.warn("唯一约束冲突: {}", ex.getMessage());
        return Result.error(ErrorCode.ERROR.code(), DbErrorMessages.describe(ex));
    }

    /**
     * 其它数据完整性异常（如字段超长 1406 Data too long）。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<Void> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("数据完整性异常: {}", ex.getMessage());
        return Result.error(ErrorCode.ERROR.code(), DbErrorMessages.describe(ex));
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception ex) {
        log.error("未处理异常: {}", ex.getMessage(), ex);
        String detail = ex.getMessage();
        if (detail == null || detail.trim().isEmpty()) {
            detail = ex.getClass().getSimpleName();
        }
        // 避免前端只看到笼统的「服务器错误」，保留可排查线索
        return Result.error(ErrorCode.ERROR.code(), "服务器错误: " + detail);
    }

    @ExceptionHandler(RuntimeException.class)
    public Result<String> handleRuntimeException(RuntimeException e) {
        log.error("运行时异常: {}", e.getMessage(), e);
        String detail = e.getMessage();
        if (detail == null || detail.trim().isEmpty()) {
            detail = e.getClass().getSimpleName();
        }
        return Result.error(ErrorCode.ERROR.code(), detail);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<String> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        BindingResult bindingResult = e.getBindingResult();
        StringBuilder errorMsg = new StringBuilder();

        // 遍历所有的错误信息
        for (FieldError fieldError : bindingResult.getFieldErrors()) {
            errorMsg
//                    .append(fieldError.getField())
//                    .append(":")
                    .append(fieldError.getDefaultMessage())
                    .append(";");
        }

        // 返回统一的错误结果
        return Result.error("参数校验失败：" + errorMsg);
    }
}

