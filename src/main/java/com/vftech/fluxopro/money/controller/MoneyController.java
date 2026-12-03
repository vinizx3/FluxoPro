package com.vftech.fluxopro.money.controller;

import com.vftech.fluxopro.common.security.CurrentUser;
import com.vftech.fluxopro.money.dto.MoneyAtRiskResponse;
import com.vftech.fluxopro.money.dto.MoneyRecoveredResponse;
import com.vftech.fluxopro.money.service.MoneyAtRiskService;
import com.vftech.fluxopro.money.service.MoneyRecoveredService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/money")
public class MoneyController {

    private final MoneyAtRiskService atRiskService;
    private final MoneyRecoveredService recoveredService;
    private final CurrentUser currentUser;

    public MoneyController(MoneyAtRiskService atRiskService,
                           MoneyRecoveredService recoveredService,
                           CurrentUser currentUser) {
        this.atRiskService = atRiskService;
        this.recoveredService = recoveredService;
        this.currentUser = currentUser;
    }

    @GetMapping("/at-risk")
    public MoneyAtRiskResponse atRisk() {
        return atRiskService.build(currentUser.get());
    }

    @GetMapping("/recovered")
    public MoneyRecoveredResponse recovered(@RequestParam(defaultValue = "30") int days) {
        return recoveredService.build(currentUser.get(), days);
    }
}
