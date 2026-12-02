package com.monitoring.dashboard;

import com.monitoring.dashboard.dto.*;
import com.monitoring.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboards")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public Page<DashboardResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        return dashboardService.list(PageRequest.of(page, size), principal);
    }

    @GetMapping("/{id}")
    public DashboardDetailResponse get(@PathVariable Long id,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        return dashboardService.get(id, principal);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DashboardResponse create(@Valid @RequestBody CreateDashboardRequest req,
                                    @AuthenticationPrincipal UserPrincipal principal,
                                    HttpServletRequest http) {
        return dashboardService.create(req, principal, clientIp(http));
    }

    @PutMapping("/{id}")
    public DashboardResponse update(@PathVariable Long id,
                                    @RequestBody UpdateDashboardRequest req,
                                    @AuthenticationPrincipal UserPrincipal principal,
                                    HttpServletRequest http) {
        return dashboardService.update(id, req, principal, clientIp(http));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id,
                       @AuthenticationPrincipal UserPrincipal principal,
                       HttpServletRequest http) {
        dashboardService.delete(id, principal, clientIp(http));
    }

    @PostMapping("/{id}/widgets")
    @ResponseStatus(HttpStatus.CREATED)
    public WidgetResponse addWidget(@PathVariable Long id,
                                    @Valid @RequestBody CreateWidgetRequest req,
                                    @AuthenticationPrincipal UserPrincipal principal) {
        return dashboardService.addWidget(id, req, principal);
    }

    @PutMapping("/{id}/widgets/{widgetId}")
    public WidgetResponse updateWidget(@PathVariable Long id,
                                       @PathVariable Long widgetId,
                                       @RequestBody UpdateWidgetRequest req,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        return dashboardService.updateWidget(id, widgetId, req, principal);
    }

    @DeleteMapping("/{id}/widgets/{widgetId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWidget(@PathVariable Long id,
                             @PathVariable Long widgetId,
                             @AuthenticationPrincipal UserPrincipal principal) {
        dashboardService.deleteWidget(id, widgetId, principal);
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : request.getRemoteAddr();
    }
}
