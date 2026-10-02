package com.rentbuild.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.SummaryResponse;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.service.SummaryService;

@RestController
public class SummaryController {

    private final SummaryService summaryService;

    public SummaryController(SummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping("/api/summary")
    public SummaryResponse summary(@AuthenticationPrincipal CurrentUser user) {
        return summaryService.summary(user);
    }
}
