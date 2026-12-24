package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminReply;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdminReplyMapper extends BaseMapper<AdminReply> {
    @Select("select * from admin_reply where is_top = 1 and deleted = 0 order by create_time desc")
    List<AdminReply> findTopReplies();
    
    @Select("select * from admin_reply where deleted = 0 order by create_time desc limit #{limit}")
    List<AdminReply> findLatestReplies(Integer limit);
}