package com.queueless.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Queue statistics for one day.
 * averageWaitMinutes    = created -> called, over tokens that were called
 * averageServiceMinutes = called -> completed, over completed tokens
 * Both are null when there is nothing to average yet.
 */
public record StatsResponse(LocalDate date, long totalTokens, long waiting, long called, long completed,
                            long cancelled, long noShow, Double averageWaitMinutes, Double averageServiceMinutes,
                            List<ServiceStats> services) {

    public record ServiceStats(Long serviceId, String serviceName, long totalTokens, long waiting, long called,
                               long completed, long cancelled, long noShow) {
    }
}
