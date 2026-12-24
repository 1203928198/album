package com.example.ht.storage.mapper;

import com.example.ht.product.entity.Product;
import com.example.ht.storage.dto.CleanupImageDTO;
import com.example.ht.storage.dto.CleanupProductPageDTO;
import com.example.ht.storage.dto.DuplicateCandidateDTO;
import com.example.ht.storage.dto.RecycleBinProductInfoDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 存储空间Mapper
 */
@Mapper
public interface StorageMapper {

    /**
     * 云空间概览一次聚合（总量/图片/视频字节 + 数量），只扫一遍 sys_doc。
     *
     * @return Map 含 totalBytes / imageBytes / videoBytes / imageCount / videoCount
     */
    Map<String, Object> selectUserStorageAggregate(@Param("userId") Long userId);

    /**
     * 计算正在使用的图片空间（被上架商品关联）
     */
    Long sumInUseStorageBytes(@Param("userId") Long userId);

    /**
     * 统计某分类的数量和大小
     * @return Map包含 fileCount 和 sizeBytes
     */
    Map<String, Object> countCleanupCategory(@Param("userId") Long userId,
                                              @Param("categoryType") String categoryType,
                                              @Param("months") Integer months);

    /**
     * 查询N个月前的可清理图片
     */
    List<CleanupImageDTO> selectOldMonthsImages(@Param("userId") Long userId,
                                                 @Param("months") Integer months,
                                                 @Param("offset") int offset,
                                                 @Param("limit") int limit);

    /**
     * 统计N个月前的可清理图片
     */
    Map<String, Object> countOldMonthsImages(@Param("userId") Long userId,
                                              @Param("months") Integer months);

    /**
     * 查询含视频的可清理文件
     */
    List<CleanupImageDTO> selectVideoFiles(@Param("userId") Long userId,
                                            @Param("offset") int offset,
                                            @Param("limit") int limit);

    /**
     * 统计含视频的可清理文件
     */
    Map<String, Object> countVideoFiles(@Param("userId") Long userId);

    /**
     * 查询已下架商品的图片
     */
    List<CleanupImageDTO> selectDelistedProductImages(@Param("userId") Long userId,
                                                       @Param("offset") int offset,
                                                       @Param("limit") int limit);

    /**
     * 统计已下架商品的图片
     */
    Map<String, Object> countDelistedProductImages(@Param("userId") Long userId);

    /**
     * 按商品稳定分页只取主键，多取一行判断 hasMore，包含上架、下架和已删除商品。
     * 拆成「ID 分页 + 主键回表」是为了避免大 JSON 字段参与 filesort。
     *
     * <p>categoryType 只区分商品口径，不改变文档集合：</p>
     * <ul>
     *   <li>user_delisted（默认）：本人全部有文档的商品；</li>
     *   <li>transferred：本人转存来源商品（source_type IN (2,3,4)）；</li>
     *   <li>moved：本人搬家来源商品（source_type = 1）。</li>
     * </ul>
     */
    List<Long> selectCleanupProductIds(@Param("userId") Long userId,
                                       @Param("offset") long offset,
                                       @Param("limit") int limit,
                                       @Param("sortType") String sortType,
                                       @Param("categoryType") String categoryType);

    /** 按主键回表取本页商品完整字段，顺序由调用方按 ID 列表还原。 */
    List<Product> selectCleanupProductsByIds(@Param("userId") Long userId,
                                             @Param("productIds") List<Long> productIds);

    /** 本页商品的完整候选文档，不对文档分页，共享文档保留各商品关联。 */
    List<CleanupProductPageDTO.DocRow> selectCleanupDocsByProductIds(@Param("userId") Long userId,
                                                       @Param("productIds") List<Long> productIds);

    List<CleanupImageDTO> selectTransferredProductImages(@Param("userId") Long userId,
                                                         @Param("offset") int offset,
                                                         @Param("limit") int limit);

    Map<String, Object> countTransferredProductImages(@Param("userId") Long userId);

    List<CleanupImageDTO> selectMovedProductImages(@Param("userId") Long userId,
                                                   @Param("offset") int offset,
                                                   @Param("limit") int limit);

    Map<String, Object> countMovedProductImages(@Param("userId") Long userId);

    /**
     * 查询孤立图片（未关联任何商品）
     */
    List<CleanupImageDTO> selectOrphanImages(@Param("userId") Long userId,
                                              @Param("offset") int offset,
                                              @Param("limit") int limit);

    /**
     * 统计孤立图片
     */
    Map<String, Object> countOrphanImages(@Param("userId") Long userId);

    /**
     * 查询重复图片
     */
    List<CleanupImageDTO> selectDuplicateImages(@Param("userId") Long userId,
                                                 @Param("offset") int offset,
                                                 @Param("limit") int limit);

    /**
     * 统计重复图片
     */
    Map<String, Object> countDuplicateImages(@Param("userId") Long userId);

    /**
     * 统计感知相似的重复图片数量和大小
     */
    Map<String, Object> countPerceptualDuplicateImages(@Param("userId") Long userId,
                                                         @Param("threshold") int threshold);

    /**
     * 查询感知相似的重复图片列表（分页）
     */
    List<CleanupImageDTO> selectPerceptualDuplicateImages(@Param("userId") Long userId,
                                                            @Param("threshold") int threshold,
                                                            @Param("offset") int offset,
                                                            @Param("limit") int limit);

    /**
     * 查重候选行（只取 id/phash/sha256/size/create_time，不连表）。
     *
     * <p>供 Java 侧一次性分组使用，替代 SQL 里的 n² 相关子查询。</p>
     */
    List<DuplicateCandidateDTO> selectDuplicateCandidates(@Param("userId") Long userId);

    /**
     * 按 docId 批量取清理明细（含关联商品信息，用于分页展示）。
     */
    List<CleanupImageDTO> selectCleanupImageRowsByIds(@Param("userId") Long userId,
                                                      @Param("docIds") List<Long> docIds);

    /**
     * 查询图片是否被上架商品使用
     * @return 正在使用的图片ID列表
     */
    List<Long> selectInUseDocIds(@Param("userId") Long userId,
                                  @Param("docIds") List<Long> docIds);

    /**
     * 查询上游已下架的转存商品图片
     */
    List<CleanupImageDTO> selectUpstreamDelistedImages(@Param("userId") Long userId,
                                                        @Param("offset") int offset,
                                                        @Param("limit") int limit);

    /**
     * 统计上游已下架的转存商品图片
     */
    Map<String, Object> countUpstreamDelistedImages(@Param("userId") Long userId);

    /**
     * 查询近N个月无浏览的商品图片
     */
    List<CleanupImageDTO> selectNoViewImages(@Param("userId") Long userId,
                                              @Param("months") int months,
                                              @Param("offset") int offset,
                                              @Param("limit") int limit);

    /**
     * 统计近N个月无浏览的商品图片
     */
    Map<String, Object> countNoViewImages(@Param("userId") Long userId,
                                           @Param("months") int months);

    /**
     * 查询指定商品关联的图片ID列表（用于排除保护商品）
     */
    List<Long> selectDocIdsByProductIds(@Param("userId") Long userId,
                                         @Param("productIds") List<Long> productIds);

    /**
     * 根据docId列表查询关联的商品信息（用于回收站展示）
     */
    List<RecycleBinProductInfoDTO> selectProductInfoByDocIds(@Param("userId") Long userId,
                                                              @Param("docIds") List<Long> docIds);
}
