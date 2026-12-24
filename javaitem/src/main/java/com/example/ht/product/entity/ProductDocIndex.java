package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("sys_product_doc_index")
public class ProductDocIndex implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long productId;

    private Long docId;

    private Integer role;

    private Integer sortNum;

    private Integer productStatus;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
