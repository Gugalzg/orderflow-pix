package com.orderflow.pix.repository;

import com.orderflow.pix.domain.entity.PixCharge;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;

@ApplicationScoped
public class PixChargeRepository implements PanacheRepositoryBase<PixCharge, Long> {

    public Optional<PixCharge> findByTxid(String txid) {
        return find("txid", txid).firstResultOptional();
    }

    public Optional<PixCharge> findByIdempotencyKey(String idempotencyKey) {
        return find("idempotencyKey", idempotencyKey).firstResultOptional();
    }

    public Optional<PixCharge> findLatestByOrderId(Long orderId) {
        return find("orderId = ?1 order by createdAt desc", orderId).firstResultOptional();
    }
}
