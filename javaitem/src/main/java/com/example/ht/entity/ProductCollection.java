package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.Date;

@TableName("product_collection")
@Data
public class ProductCollection {

    private Long userId;
    @NotNull(message = "商品ID不能为空")
    private Long productId;
    private LocalDateTime createTime = LocalDateTime.now();

}
