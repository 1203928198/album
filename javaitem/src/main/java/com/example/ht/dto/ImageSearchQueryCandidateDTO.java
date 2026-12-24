package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "以图搜图候选图")
public class ImageSearchQueryCandidateDTO {

    @Schema(description = "候选图标识")
    private String id;

    @Schema(description = "候选图显示名称")
    private String label;

    @Schema(description = "候选图预览地址")
    private String imageUrl;
}
