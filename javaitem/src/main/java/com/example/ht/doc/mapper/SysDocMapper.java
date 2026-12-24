package com.example.ht.doc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.doc.entity.SysDoc;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface SysDocMapper extends BaseMapper<SysDoc> {

    /**
     * 批量插入文档（多值INSERT，比 saveBatch 逐条插入快数倍）
     * 不回填 id，需在调用后通过 oss_key 查询获取 id
     */
    int insertBatchSomeColumn(@Param("list") List<SysDoc> list);

    /**
     * 物理删除文档记录（绕过 @TableLogic 软删除）
     */
    @Delete("<script>" +
            "DELETE FROM sys_doc WHERE id IN " +
            "<foreach item='id' collection='docIds' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    int physicalDeleteByIds(@Param("docIds") List<Long> docIds);

    /**
     * 查询已软删除的文档记录（绕过 @TableLogic，直接查 deleted=1 的记录）
     * 用于永久删除时获取文件存储路径
     */
    @Select("<script>" +
            "SELECT id, owner_user_id, storage_type, local_key, cos_key, oss_key, size_bytes " +
            "FROM sys_doc WHERE id IN " +
            "<foreach item='id' collection='docIds' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    List<SysDoc> selectByIdsIgnoreDeleted(@Param("docIds") List<Long> docIds);

    /**
     * 批量查询文档的媒体统计信息（仅 id/mime_type/size_bytes）。
     *
     * <p>条件与 {@code StorageMapper.sumUserStorageBytes} 保持一致
     * （{@code deleted = 0 AND status = 1 AND source_type = 3}），保证云空间口径不变。</p>
     */
    @Select("<script>" +
            "SELECT id, mime_type, size_bytes FROM sys_doc " +
            "WHERE deleted = 0 AND status = 1 AND source_type = 3 AND id IN " +
            "<foreach item='id' collection='docIds' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    List<SysDoc> selectMediaStatsByIds(@Param("docIds") List<Long> docIds);

    /**
     * 恢复已软删除的文档记录（绕过 @TableLogic，将 deleted=1 改为 deleted=0）
     * 用于回收站恢复功能
     */
    @Update("<script>" +
            "UPDATE sys_doc SET deleted = 0, update_time = NOW() WHERE id IN " +
            "<foreach item='id' collection='docIds' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            " AND owner_user_id = #{userId}" +
            "</script>")
    int restoreDeletedByIds(@Param("docIds") List<Long> docIds, @Param("userId") Long userId);
}
