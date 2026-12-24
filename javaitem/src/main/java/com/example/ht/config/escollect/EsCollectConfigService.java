package com.example.ht.config.escollect;

import java.util.Map;

/**
 * ES 采集配置读写与健康查询（数据存于 system_config 分组 17）。
 *
 * <p><b>设计约束</b>：本模块只负责"配置的读取与保存"，不修改任何既有业务类。
 * <ul>
 *   <li>连接类参数写入 DB 后需重启生效（由 Spring/starter 启动期绑定）；</li>
 *   <li>开关类参数保存时同步更新 {@code ElasticsearchConfig} 运行时字段，立即生效；</li>
 *   <li>尚未落库的键会优先展示 DB 值，缺失时回退内置默认值。</li>
 * </ul>
 */
public interface EsCollectConfigService {

    /**
     * 返回配置快照，供管理端渲染表单。
     *
     * @return {@code {group, params:[{key,name,type,...,value,source}]}}，
     *         其中 source = db | default；password 类型的值返回掩码。
     */
    Map<String, Object> getSnapshot();

    /**
     * 批量保存配置。
     *
     * <p>password 类型传入空值或掩码时表示不修改，保持原值。
     * 保存成功后回写 {@code ElasticsearchConfig} 的开关字段使其立即生效。
     *
     * @param values key -> value，仅包含本次提交的键
     * @return 保存后的最新快照
     */
    Map<String, Object> update(Map<String, String> values);

    /**
     * 连通性测试：探测 ES 集群与 Canal 服务端口。
     *
     * @return {@code {es:{...}, canal:{...}}}
     */
    Map<String, Object> testConnection();

    /**
     * 只读健康信息：ES 集群状态 + Canal 采集指标 + 当前生效的开关。
     *
     * @return {@code {es:{...}, canal:{...}, switches:{...}, updatedAt}}
     */
    Map<String, Object> getHealth();
}
