package com.example.ht.newdata.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MoveTaskQueueConfigVO {

    private Integer maxParallelTasks;

    private Integer batchSize;

    private Long batchSleepMs;
}
