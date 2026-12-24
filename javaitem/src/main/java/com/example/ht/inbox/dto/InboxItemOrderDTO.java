package com.example.ht.inbox.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author Truman
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class InboxItemOrderDTO extends InboxItemDTO {
    /**
     * 商品图片
     */
    private String productImage;
}
