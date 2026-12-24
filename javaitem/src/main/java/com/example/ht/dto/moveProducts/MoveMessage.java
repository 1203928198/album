package com.example.ht.dto.moveProducts;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MoveMessage {
    /** 前端 ws 路由目标，固定为 /move/progress */
    private String destination = "/move/progress";
    /**
     * 消息类型: start / progress / success / error
     */
    private String type;
    private String message;
    private int current;
    private int total;
    private Object data;

    public MoveMessage(String type, String message, int current, int total, Object data) {
        this.type = type;
        this.message = message;
        this.current = current;
        this.total = total;
        this.data = data;
    }
}

