package com.monitoring.dashboard;

import com.monitoring.common.WidgetType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "dashboard_widgets")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DashboardWidget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dashboard_id", nullable = false)
    private Dashboard dashboard;

    @Column(nullable = false, length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "widget_type", nullable = false, length = 20)
    private WidgetType widgetType;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "metric_ids", columnDefinition = "bigint[]", nullable = false)
    private List<Long> metricIds;

    @Column(name = "position_x", nullable = false)
    private int positionX = 0;

    @Column(name = "position_y", nullable = false)
    private int positionY = 0;

    @Column(nullable = false)
    private int width = 6;

    @Column(nullable = false)
    private int height = 4;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> settings;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
