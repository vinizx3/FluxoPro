package com.vftech.fluxopro.notification.service;

import com.vftech.fluxopro.company.dto.CompanyThreshold;
import com.vftech.fluxopro.company.repository.CompanyRepository;
import com.vftech.fluxopro.notification.service.DailyDigestMailer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DailyDigestJob {

    private static final Logger log = LoggerFactory.getLogger(DailyDigestJob.class);

    private final CompanyRepository companies;
    private final DailyDigestMailer digest;

    public DailyDigestJob(CompanyRepository companies, DailyDigestMailer digest) {
        this.companies = companies;
        this.digest = digest;
    }

    @Scheduled(cron = "${app.digest.cron:0 0 8 * * *}", zone = "America/Sao_Paulo")
    public void run() {
        int total = 0;
        for (CompanyThreshold company : companies.findAllProjectedBy()) {
            try {
                total += digest.sendForCompany(company.id());
            } catch (RuntimeException e) {
                log.error("Daily digest failed for company {}", company.id(), e);
            }
        }
        log.info("Daily digest job finished: {} e-mails sent", total);
    }
}