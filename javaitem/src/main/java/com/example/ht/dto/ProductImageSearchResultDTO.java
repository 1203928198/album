package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "以图搜图分页结果")
public class ProductImageSearchResultDTO {

    private List<ProductSearchResultDTO> items;
    private Long nextCursor;
    private Long total;
    private Integer page;
    private Integer size;
    private List<ImageSearchQueryCandidateDTO> candidates;

    /**
     * 关键词是否被忽略（软过滤兜底标记，2026-10 新增）。
     *
     * <p>背景：甲方要求图搜带上搜索框关键词，且关键词与图片结果是"且"的关系。
     * 但实测数据里商品标题多为空、文案集中在 description，用户输入的关键词经常与库中文案
     * 对不上（例如输入「全套飞机盒装」而库中是「全套飞机盒包装」），严格过滤会把本来能靠
     * 图片召回的同款商品全部滤空，用户看到的就是"搜不到任何结果"。</p>
     *
     * <p>因此服务端增加软过滤兜底：带关键词过滤后若一条都不剩，就自动退回"纯图搜"结果，
     * 并把本字段置为 true，让前端可以提示"关键词未匹配到，已展示全部相似商品"，
     * 而不是让用户面对一片空白且不知道原因。</p>
     *
     * <p>false / null 表示关键词正常参与了过滤（或本次请求根本没带关键词）。</p>
     */
    @Schema(description = "关键词未匹配到任何商品、已回退为纯图搜结果时为 true")
    private Boolean keywordIgnored;
}
