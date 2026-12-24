package com.example.ht.user.service;

public interface SysUserPrefService {
    String getViewMode(Long userId);
    void setViewMode(Long userId, String mode);
    String getCategorySheetStyle(Long userId);
    void setCategorySheetStyle(Long userId, String style);
    String getGoodDetailStyle(Long userId);
    void setGoodDetailStyle(Long userId, String style);
    String getPreviewStyle(Long userId);
    void setPreviewStyle(Long userId, String style);
}

