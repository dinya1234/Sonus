package gng.project.controller;

import gng.project.dto.dashboard.DashboardResponse;
import gng.project.dto.employment.EmploymentResponse;
import gng.project.dto.guide.GuideResponse;
import gng.project.security.CurrentUserService;
import gng.project.service.DashboardService;
import gng.project.service.EmploymentService;
import gng.project.service.GuideService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/me/employments")
public class EmploymentController {

    private final EmploymentService employmentService;
    private final DashboardService dashboardService;
    private final GuideService guideService;
    private final CurrentUserService currentUserService;

    public EmploymentController(
            EmploymentService employmentService,
            DashboardService dashboardService,
            GuideService guideService,
            CurrentUserService currentUserService
    ) {
        this.employmentService = employmentService;
        this.dashboardService = dashboardService;
        this.guideService = guideService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<EmploymentResponse> listMine() {
        return employmentService.listMine(currentUserService.requireUserId());
    }

    @GetMapping("/{employmentId}/dashboard")
    public DashboardResponse dashboard(@PathVariable UUID employmentId) {
        return dashboardService.dashboard(
                currentUserService.requireUserId(),
                employmentId
        );
    }

    @GetMapping("/{employmentId}/guide")
    public GuideResponse guide(@PathVariable UUID employmentId) {
        return guideService.guideForEmployment(
                currentUserService.requireUserId(),
                employmentId
        );
    }
}
