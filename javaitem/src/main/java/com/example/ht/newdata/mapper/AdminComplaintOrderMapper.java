package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminComplaintOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdminComplaintOrderMapper extends BaseMapper<AdminComplaintOrder> {
    @Select("select * from admin_complaint_order where order_no = #{orderNo} and deleted = 0")
    AdminComplaintOrder findByOrderNo(String orderNo);
    
    @Select("select * from admin_complaint_order where complaint_order_no = #{complaintOrderNo} and deleted = 0")
    AdminComplaintOrder findByComplaintOrderNo(String complaintOrderNo);
    
    @Select("select * from admin_complaint_order where handle_status = #{handleStatus} and deleted = 0 order by create_time desc")
    List<AdminComplaintOrder> findByHandleStatus(String handleStatus);
}