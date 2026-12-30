package com.orderflow.pix.config;

import com.orderflow.pix.repository.PixChargeRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Readiness;

@Readiness
@ApplicationScoped
public class PixReadinessCheck implements HealthCheck {

    private final PixChargeRepository pixChargeRepository;

    public PixReadinessCheck(PixChargeRepository pixChargeRepository) {
        this.pixChargeRepository = pixChargeRepository;
    }

    @Override
    public HealthCheckResponse call() {
        long chargeCount = pixChargeRepository.count();
        return HealthCheckResponse.named("pix-charge-store")
                .up()
                .withData("chargesCount", chargeCount)
                .build();
    }
}
