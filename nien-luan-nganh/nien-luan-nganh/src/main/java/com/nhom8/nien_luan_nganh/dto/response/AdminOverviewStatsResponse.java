package com.nhom8.nien_luan_nganh.dto.response;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminOverviewStatsResponse {
    private String totalUsers;
    private String totalUsersTrend;
    private String todayMessages;
    private String todayMessagesTrend;
    private String activeUsers;
    private String activeUsersSub;
    private String apiUptime;
    private String apiUptimeSub;
}