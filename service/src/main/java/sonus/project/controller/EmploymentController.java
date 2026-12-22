package sonus.project.controller;

import sonus.project.dto.dashboard.DashboardResponse;
import sonus.project.dto.employment.EmploymentResponse;
import sonus.project.dto.guide.GuideResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.DashboardService;
import sonus.project.service.EmploymentService;
import sonus.project.service.GuideService;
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
