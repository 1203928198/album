package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.AdminTaskRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AdminTaskRecordMapper extends BaseMapper<AdminTaskRecord> {
    @Update("UPDATE admin_task_record SET task_status = '1' WHERE task_status='0' and opr_type='1' ")
    Integer updateTaskStatus();
    @Update("UPDATE admin_task_record SET latest_pro_date = #{now} WHERE user_id=#{userId} and  opr_type='1' and task_url=#{resourceUrl} ")
    void updateDateByUserId(Long userId, String resourceUrl, LocalDateTime now);
}
