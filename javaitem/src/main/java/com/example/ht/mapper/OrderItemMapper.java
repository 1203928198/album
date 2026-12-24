package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.OrderItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OrderItemMapper extends BaseMapper<OrderItem> {
    @Select("select * from order_item where order_no = #{orderNo}")
    List<OrderItem> selectByOrderNo(String orderNo);

    /**
     * 批量查询多个订单号的订单项（手写SQL绕过逻辑删除）
     */
    @Select({"<script>",
            "SELECT * FROM order_item WHERE order_no IN",
            "<foreach collection='orderNos' item='no' open='(' separator=',' close=')'>",
            "#{no}",
            "</foreach>",
            "</script>"})
    List<OrderItem> selectByOrderNos(@Param("orderNos") List<String> orderNos);
}

