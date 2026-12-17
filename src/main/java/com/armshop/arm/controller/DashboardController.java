package com.armshop.arm.controller;

import com.armshop.arm.dto.AdminDashboardResponse;
import com.armshop.arm.dto.CustomerDashboardResponse;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.integration.currency.DisplayCurrencyResolver;
import com.armshop.arm.model.User;
import com.armshop.arm.security.CurrentUserService;
import com.armshop.arm.service.DashboardService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final CurrentUserService currentUserService;
    private final DisplayCurrencyResolver currencyResolver;

    public DashboardController(
            DashboardService dashboardService,
            CurrentUserService currentUserService,
            DisplayCurrencyResolver currencyResolver) {
        this.dashboardService = dashboardService;
        this.currentUserService = currentUserService;
        this.currencyResolver = currencyResolver;
    }

    @GetMapping("/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public AdminDashboardResponse adminDashboard(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "5") int lowStockThreshold,
            @RequestParam(defaultValue = "5") int top) {
        return dashboardService.adminSummary(days, lowStockThreshold, top);
    }

    @GetMapping("/me")
    public CustomerDashboardResponse myDashboard(
            @RequestParam(required = false) String currency) {
        User user = currentUserService.currentUser()
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return dashboardService.customerSummary(user.getId(), currencyResolver.resolve(currency));
    }
}
