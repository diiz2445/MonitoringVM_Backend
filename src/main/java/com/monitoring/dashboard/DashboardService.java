package com.monitoring.dashboard;

import com.monitoring.audit.AuditService;
import com.monitoring.common.ApiException;
import com.monitoring.common.Role;
import com.monitoring.dashboard.dto.*;
import com.monitoring.role.PermissionChecker;
import com.monitoring.security.UserPrincipal;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final DashboardRepository dashboardRepository;
    private final DashboardWidgetRepository widgetRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final PermissionChecker permissionChecker;

    public Page<DashboardResponse> list(Pageable pageable, UserPrincipal principal) {
        permissionChecker.requireRead(principal, "DASHBOARDS");
        return dashboardRepository.findAll(pageable).map(DashboardResponse::from);
    }

    public DashboardDetailResponse get(Long id, UserPrincipal principal) {
        permissionChecker.requireRead(principal, "DASHBOARDS");
        Dashboard d = find(id);
        // force load widgets
        d.getWidgets().size();
        return DashboardDetailResponse.from(d);
    }

    @Transactional
    public DashboardResponse create(CreateDashboardRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireCreate(principal, "DASHBOARDS");
        User owner = userRepository.findById(principal.getId()).orElseThrow();
        Dashboard d = Dashboard.builder()
                .name(req.getName())
                .description(req.getDescription())
                .system(false)
                .owner(owner)
                .build();
        d = dashboardRepository.save(d);
        auditService.log(principal.getId(), "DASHBOARD_CREATE", "DASHBOARD", d.getId(), null, ip);
        return DashboardResponse.from(d);
    }

    @Transactional
    public DashboardResponse update(Long id, UpdateDashboardRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireUpdate(principal, "DASHBOARDS");
        Dashboard d = find(id);
        checkOwner(d, principal);
        if (req.getName() != null) d.setName(req.getName());
        if (req.getDescription() != null) d.setDescription(req.getDescription());
        d = dashboardRepository.save(d);
        auditService.log(principal.getId(), "DASHBOARD_UPDATE", "DASHBOARD", d.getId(), null, ip);
        return DashboardResponse.from(d);
    }

    @Transactional
    public void delete(Long id, UserPrincipal principal, String ip) {
        permissionChecker.requireDelete(principal, "DASHBOARDS");
        Dashboard d = find(id);
        if (d.isSystem()) {
            throw new ApiException("Cannot delete system dashboard", HttpStatus.CONFLICT);
        }
        checkOwner(d, principal);
        dashboardRepository.delete(d);
        auditService.log(principal.getId(), "DASHBOARD_DELETE", "DASHBOARD", id, null, ip);
    }

    @Transactional
    public WidgetResponse addWidget(Long dashboardId, CreateWidgetRequest req, UserPrincipal principal) {
        permissionChecker.requireUpdate(principal, "DASHBOARDS");
        Dashboard d = find(dashboardId);
        checkOwner(d, principal);
        DashboardWidget w = DashboardWidget.builder()
                .dashboard(d)
                .title(req.getTitle())
                .widgetType(req.getWidgetType())
                .metricIds(req.getMetricIds())
                .positionX(req.getPositionX() != null ? req.getPositionX() : 0)
                .positionY(req.getPositionY() != null ? req.getPositionY() : 0)
                .width(req.getWidth() != null ? req.getWidth() : 6)
                .height(req.getHeight() != null ? req.getHeight() : 4)
                .settings(req.getSettings())
                .build();
        w = widgetRepository.save(w);
        return WidgetResponse.from(w);
    }

    @Transactional
    public WidgetResponse updateWidget(Long dashboardId, Long widgetId, UpdateWidgetRequest req, UserPrincipal principal) {
        permissionChecker.requireUpdate(principal, "DASHBOARDS");
        Dashboard d = find(dashboardId);
        checkOwner(d, principal);
        DashboardWidget w = widgetRepository.findById(widgetId)
                .orElseThrow(() -> new ApiException("Widget not found", HttpStatus.NOT_FOUND));
        if (!w.getDashboard().getId().equals(dashboardId)) {
            throw new ApiException("Widget does not belong to this dashboard", HttpStatus.BAD_REQUEST);
        }
        if (req.getTitle() != null) w.setTitle(req.getTitle());
        if (req.getWidgetType() != null) w.setWidgetType(req.getWidgetType());
        if (req.getMetricIds() != null) w.setMetricIds(req.getMetricIds());
        if (req.getPositionX() != null) w.setPositionX(req.getPositionX());
        if (req.getPositionY() != null) w.setPositionY(req.getPositionY());
        if (req.getWidth() != null) w.setWidth(req.getWidth());
        if (req.getHeight() != null) w.setHeight(req.getHeight());
        if (req.getSettings() != null) w.setSettings(req.getSettings());
        w = widgetRepository.save(w);
        return WidgetResponse.from(w);
    }

    @Transactional
    public void deleteWidget(Long dashboardId, Long widgetId, UserPrincipal principal) {
        permissionChecker.requireDelete(principal, "DASHBOARDS");
        Dashboard d = find(dashboardId);
        checkOwner(d, principal);
        DashboardWidget w = widgetRepository.findById(widgetId)
                .orElseThrow(() -> new ApiException("Widget not found", HttpStatus.NOT_FOUND));
        if (!w.getDashboard().getId().equals(dashboardId)) {
            throw new ApiException("Widget does not belong to this dashboard", HttpStatus.BAD_REQUEST);
        }
        widgetRepository.delete(w);
    }

    private Dashboard find(Long id) {
        return dashboardRepository.findById(id)
                .orElseThrow(() -> new ApiException("Dashboard not found", HttpStatus.NOT_FOUND));
    }

    private void checkOwner(Dashboard d, UserPrincipal principal) {
        if (principal.getRole() == Role.ADMIN) return;
        if (d.getOwner() == null || !d.getOwner().getId().equals(principal.getId())) {
            throw new ApiException("Access denied to this dashboard", HttpStatus.FORBIDDEN);
        }
    }
}
