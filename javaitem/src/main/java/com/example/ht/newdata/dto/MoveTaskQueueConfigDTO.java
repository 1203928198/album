package com.example.ht.newdata.dto;

import lombok.Data;

@Data
public class MoveTaskQueueConfigDTO {

    private Integer maxParallelTasks;

    private Integer batchSize;

    private Long batchSleepMs;
}
