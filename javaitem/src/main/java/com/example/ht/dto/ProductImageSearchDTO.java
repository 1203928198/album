package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
/**
 * 以图搜图请求DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "以图搜图请求")
public class ProductImageSearchDTO {

    @Schema(description = "上传的图片文件", required = true)
    @NotNull(message = "图片文件不能为空")
    private MultipartFile image;

    /**
     * 关键词（2026-10 新增）。
     *
     * <p>背景：甲方要求「点搜索框里的相机图标做图搜时，把搜索框输入的内容一起带到图搜请求里」。
     * 此前图搜只按图片相似度召回，搜索框里已经输入的关键词完全被丢弃。</p>
     *
     * <p>匹配口径与文字搜索（{@link ProductSearchQueryDTO#getKeyword()}）保持一致：
     * 商品名称 name / 搜索码 barcode / 货号 productCode 三个字段的模糊匹配，
     * 正好对应前端搜索框 placeholder「标题/搜索码/货号」的承诺。</p>
     *
     * <p>与图片结果的关系是「且」：先用图片相似度召回，再要求商品同时命中关键词
     * （不是"没有相似结果时才用关键词兜底"）。为空/null 时不做关键词收窄，保持旧行为。</p>
     */
    @Schema(description = "关键词（标题/搜索码/货号模糊匹配，与图片结果同时满足）", example = "AJ1")
    @Size(max = 100, message = "搜索关键词不能超过100个字符")
    private String keyword;

    /**
     * 关键词未命中时是否允许"回退为纯图搜"（2026-10-29 新增）。
     *
     * <p><b>背景</b>：原行为是——关键词把图片召回的商品全滤空时，服务端自动丢掉关键词、
     * 返回<b>全部相似商品</b>，并置 {@code keywordIgnored=true}，让前端提示
     * "关键词未匹配到商品，已展示全部相似商品"。甲方反馈这不符合预期：用户改了关键词
     * 却没匹配到，就应该看到<b>空列表</b>，而不是被塞回一堆与该关键词无关的相似商品。</p>
     *
     * <p><b>取值</b>：</p>
     * <ul>
     *   <li>{@code null} / {@code true}（默认）—— 保持旧行为：关键词全滤空时回退纯图搜；</li>
     *   <li>{@code false} —— 严格按关键词：过滤后为空就返回空结果，
     *       且不再置 {@code keywordIgnored}，前端走正常空态。</li>
     * </ul>
     *
     * <p>只影响"关键词把结果全滤空"这一条分支；来源/时间/分类等其它筛选口径不变。</p>
     */
    @Schema(description = "关键词未命中时是否回退为纯图搜（false=严格按关键词，宁可空结果）", example = "false")
    private Boolean keywordFallback;

    @Schema(description = "分类筛选", example = "电子产品")
    private String category;

    @Schema(description = "最低价格", example = "10.00")
    private String minPrice;

    @Schema(description = "最高价格", example = "999.99")
    private String maxPrice;

    @Schema(description = "页码", example = "1")
    @Min(value = 1, message = "页码必须大于0")
    private Integer page = 1;

    @Schema(description = "每页大小", example = "20")
    @Min(value = 1, message = "每页大小必须大于0")
    private Integer size = 20;

    @Schema(description = "是否只显示有库存商品", example = "true")
    private Boolean onlyInStock = false;

    @Schema(description = "相似度阈值", example = "0.7")
    private Double similarityThreshold = 0.7;


    @Schema(description = "用户id")
    private Long currentUserId;

    @Schema(description = "搜索范围：dynamic-本人和关注店铺，self-仅本人，shop-指定店铺")
    private String searchScope;

    @Schema(description = "指定店铺用户ID，searchScope=shop时必填")
    private Long targetUserId;

    @Schema(description = "截图候选区域标识；为空时检索全部候选区域")
    private String candidateId;

    @Schema(description = "查询图模式：full-整图快速检索，auto-自动识别截图候选区域")
    private String queryVariant;

    // ==================== 排序与筛选（与商品列表/文本搜索同一套参数口径） ====================
    // 甲方反馈（图六）：图搜结果的「综合/上新/价格」与时间/分类/来源筛选此前完全无效
    // （前端只对已返回的候选做本地重排，请求里根本没带这些参数）。这里与列表接口
    // ProductController 保持同名同义，便于复用同一套筛选/排序语义。

    @Schema(description = "排序：comprehensive-综合(相似度优先) / new-上新(创建时间倒序) / price-价格",
            example = "comprehensive")
    private String sortType;

    @Schema(description = "价格排序是否升序（sortType=price 时生效）")
    private Boolean priceAscending;

    @Schema(description = "筛选开始时间（yyyy-MM-dd，含当天）")
    private String startTime;

    @Schema(description = "筛选结束时间（yyyy-MM-dd，含当天）")
    private String endTime;

    @Schema(description = "来源筛选（多值逗号串，JSON_OVERLAPS 匹配 source_list）")
    private String sourceList;

    @Schema(description = "分类筛选（多值逗号串，JSON_OVERLAPS 匹配 category_list）")
    private String categoryList;

}
