package com.example.ht.inbox.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author Truman
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class InboxItemSystemDTO extends InboxItemDTO {
    private String image;
}
