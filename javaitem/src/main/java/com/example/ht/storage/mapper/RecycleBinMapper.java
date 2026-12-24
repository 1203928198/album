package com.example.ht.storage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.storage.entity.StorageRecycleBin;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RecycleBinMapper extends BaseMapper<StorageRecycleBin> {

    /**
     * 批量写入回收站（多值 INSERT，替代逐条 insert）
     */
    int insertBatch(@Param("list") List<StorageRecycleBin> list);
}
