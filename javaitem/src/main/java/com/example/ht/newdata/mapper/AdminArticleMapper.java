package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminArticle;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdminArticleMapper extends BaseMapper<AdminArticle> {

    /**
     * 按状态查询文章列表。
     * audience 为可选过滤条件（1=买家公告，2=卖家公告）；不传（null）时不过滤，保持与历史行为一致。
     */
    @Select("<script>"
            + "select * from admin_article where status = #{status}"
            + "<if test='audience != null'> and audience = #{audience}</if>"
            + " order by update_time desc"
            + "</script>")
    List<AdminArticle> findByStatus(@Param("status") Integer status, @Param("audience") Integer audience);

    /**
     * 按置顶状态查询文章列表。
     * audience 为可选过滤条件（1=买家公告，2=卖家公告）；不传（null）时不过滤，保持与历史行为一致。
     */
    @Select("<script>"
            + "select * from admin_article where is_top = #{isTop}"
            + "<if test='audience != null'> and audience = #{audience}</if>"
            + " order by update_time desc"
            + "</script>")
    List<AdminArticle> findByIsTop(@Param("isTop") Integer isTop, @Param("audience") Integer audience);

    @Select("select * from admin_article where title like concat('%',#{title},'%') order by update_time desc")
    List<AdminArticle> findByTitleLike(String title);
}
