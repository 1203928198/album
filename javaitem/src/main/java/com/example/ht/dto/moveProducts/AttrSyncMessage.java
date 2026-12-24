package com.example.ht.dto.moveProducts;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AttrSyncMessage implements Serializable {
    private static final long serialVersionUID = 1L;
    private String messageId;
    private Long userId;
    private String productOldId;
    private String resourceUrl;
    private String albumId;
    private String sourceProductJson;
}
