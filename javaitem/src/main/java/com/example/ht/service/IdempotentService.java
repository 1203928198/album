package com.example.ht.service;

/**
 * 幂等性处理服务
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface IdempotentService {

    /**
     * 检查幂等性键是否已存在
     * 
     * @param idempotentKey 幂等性键
     * @return 是否已存在
     */
    boolean exists(String idempotentKey);

    /**
     * 保存幂等性键和结果
     * 
     * @param idempotentKey 幂等性键
     * @param result 执行结果
     * @param expireSeconds 过期时间（秒）
     */
    void save(String idempotentKey, Object result, long expireSeconds);

    /**
     * 获取幂等性键对应的结果
     * 
     * @param idempotentKey 幂等性键
     * @param resultClass 结果类型
     * @return 执行结果
     */
    <T> T get(String idempotentKey, Class<T> resultClass);

    /**
     * 删除幂等性键
     * 
     * @param idempotentKey 幂等性键
     */
    void remove(String idempotentKey);

    /**
     * 生成幂等性键
     * 
     * @param prefix 前缀
     * @param params 参数
     * @return 幂等性键
     */
    String generateKey(String prefix, Object... params);
}