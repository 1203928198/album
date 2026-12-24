package com.example.ht.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品审核违规文案模板配置
 * 
 * @author ht
 * @since 2024-01-01
 */
@Component
@ConfigurationProperties(prefix = "audit.violation")
public class ViolationTemplateConfig {

    /**
     * 违规类型模板
     */
    private Map<String, ViolationTemplate> templates = new HashMap<>();

    public Map<String, ViolationTemplate> getTemplates() {
        return templates;
    }

    public void setTemplates(Map<String, ViolationTemplate> templates) {
        this.templates = templates;
    }

    /**
     * 根据违规类型获取模板
     */
    public ViolationTemplate getTemplate(String violationType) {
        return templates.get(violationType);
    }

    /**
     * 违规模板定义
     */
    public static class ViolationTemplate {
        private String title;
        private String description;
        private List<String> reasons;
        private String suggestion;

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public List<String> getReasons() {
            return reasons;
        }

        public void setReasons(List<String> reasons) {
            this.reasons = reasons;
        }

        public String getSuggestion() {
            return suggestion;
        }

        public void setSuggestion(String suggestion) {
            this.suggestion = suggestion;
        }
    }
}