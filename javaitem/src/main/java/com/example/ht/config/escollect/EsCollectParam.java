package com.example.ht.config.escollect;

import lombok.Data;

/**
 * ES 采集配置项定义（供管理端按元数据渲染表单）。
 *
 * <p>新增/调整配置项只需在 {@link EsCollectConfigKeys#PARAMS} 里增删一行，管理端页面无需改动。
 */
@Data
public class EsCollectParam {

    /** system_config.config_key */
    private String key;

    /** 展示名称 */
    private String name;

    /** 控件类型：string / password / number / bool */
    private String type;

    /** 说明文字 */
    private String description;

    /** 内置默认值（DB 未配置时使用） */
    private String defaultValue;

    /** number 类型的最小值 */
    private Integer min;

    /** number 类型的最大值 */
    private Integer max;

    /** 分组：connection=ES 连接 / canal=Canal 采集 / switch=开关 */
    private String group;

    /** true=修改后需重启 Java 才生效，false=保存后立即生效 */
    private boolean restartRequired;

    /** 表单排序 */
    private Integer sort;

    public EsCollectParam() {
    }

    public EsCollectParam(String key, String name, String type, String description,
                          String defaultValue, Integer min, Integer max,
                          String group, boolean restartRequired, Integer sort) {
        this.key = key;
        this.name = name;
        this.type = type;
        this.description = description;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
        this.group = group;
        this.restartRequired = restartRequired;
        this.sort = sort;
    }
}
