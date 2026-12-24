package com.example.ht.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.user.entity.UserSettings;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface UserSettingsMapper extends BaseMapper<UserSettings> {
    List<UserSettings> selectByUserIdAndType(@Param("userId") Long userId, @Param("settingType") String settingType);

    UserSettings selectByKey(@Param("userId") Long userId, @Param("settingType") String settingType,
                             @Param("settingKey") String settingKey);

    int upsert(UserSettings settings);
}