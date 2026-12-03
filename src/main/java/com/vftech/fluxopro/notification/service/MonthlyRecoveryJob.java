package com.vftech.fluxopro.notification.service;

import com.vftech.fluxopro.company.dto.CompanyThreshold;
import com.vftech.fluxopro.company.repository.CompanyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MonthlyRecoveryJob {

    private static final Logger log = LoggerFactory.getLogger(MonthlyRecoveryJob.class);

    private final CompanyRepository companies;
    private final MonthlyRecoveryMailer mailer;

    public MonthlyRecoveryJob(CompanyRepository companies, MonthlyRecoveryMailer mailer) {
        this.companies = companies;
        this.mailer = mailer;
    }

    @Scheduled(cron = "${app.monthly-recovery.cron:0 0 8 1 * *}", zone = "America/Sao_Paulo")
    public void run() {
        int total = 0;
        for (CompanyThreshold company : companies.findAllProjectedBy()) {
            try {
                total += mailer.sendForCompany(company.id());
            } catch (RuntimeException e) {
                log.error("Monthly recovery e-mail failed for company {}", company.id(), e);
            }
        }
        log.info("Monthly recovery job finished: {} e-mails sent", total);
    }
}
