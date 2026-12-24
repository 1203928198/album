package com.example.ht.common;

import lombok.Data;

/**
 * 通用响应结果类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class Result<T> {
    
    /**
     * 是否成功
     */
    private Boolean success;
    
    /**
     * 响应码
     */
    private Integer code;
    
    /**
     * 响应消息
     */
    private String message;
    
    /**
     * 响应数据
     */
    private T data;
    
    /**
     * 成功响应
     */
    public static <T> Result<T> success() {
        return success(null);
    }
    
    /**
     * 成功响应
     */
    public static <T> Result<T> success(T data) {
        return success(200, "操作成功", data);
    }
    
    /**
     * 成功响应
     */
    public static <T> Result<T> success(Integer code, String message, T data) {
        Result<T> result = new Result<>();
        result.setSuccess(true);
        result.setCode(code);
        result.setMessage(message);
        result.setData(data);
        return result;
    }
    
    /**
     * 失败响应
     */
    public static <T> Result<T> error() {
        return error(400, "操作失败");
    }
    
    /**
     * 失败响应
     */
    public static <T> Result<T> error(String message) {
        return error(400, message);
    }
    
    /**
     * 失败响应
     */
    public static <T> Result<T> error(Integer code, String message) {
        Result<T> result = new Result<>();
        result.setSuccess(false);
        result.setCode(code);
        result.setMessage(message);
        result.setData(null);
        return result;
    }
}
