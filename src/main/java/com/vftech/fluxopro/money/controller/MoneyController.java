package com.vftech.fluxopro.money.controller;

import com.vftech.fluxopro.common.security.CurrentUser;
import com.vftech.fluxopro.money.dto.MoneyAtRiskResponse;
import com.vftech.fluxopro.money.service.MoneyAtRiskService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/money")
public class MoneyController {

    private final MoneyAtRiskService service;
    private final CurrentUser currentUser;

    public MoneyController(MoneyAtRiskService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/at-risk")
    public MoneyAtRiskResponse atRisk() {
        return service.build(currentUser.get());
    }
}
