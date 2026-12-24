package com.example.ht.product.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class MoveTaskQueueOverviewVO {

    private Integer maxParallelTasks;

    private Integer batchSize;

    private Long batchSleepMs;

    private Integer queueSize;

    private Integer runningCount;

    private Long runningUserCount;

    private Integer waitingCount;

    private Long waitingUserCount;

    private List<MoveTaskItemVO> taskList;

    @Data
    @Builder
    public static class MoveTaskItemVO {

        private String taskId;

        private Long userId;

        private String userName;

        private LocalDate oprDate;

        private String oprType;

        private String taskUrl;

        private String taskStatus;

        private String albumId;

        private Integer taskTotal;

        private Integer moveProductCount;

        private Integer finishedCount;

        private LocalDateTime startTime;

        private LocalDateTime endTime;

        private LocalDateTime createTime;

        private LocalDateTime updateTime;

        private LocalDateTime latestProDate;

        private String queueStatus;

        private Integer queuePosition;

        private Long estimatedWaitSeconds;
    }
}
