package com.example.ht.ocr.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ocr_record")
public class OcrRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    private Long userId;

    private String productType;

    private String ocrType;

    private String ocrStatus;

    private String sourceImageUrl;

    private String sourceText;

    private String ocrResultJson;

    private String ocrErrorMsg;

    private Integer hitContact;

    private Integer hitPrice;

    private LocalDateTime recognizeTime;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}