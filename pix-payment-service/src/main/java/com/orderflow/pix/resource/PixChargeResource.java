package com.orderflow.pix.resource;

import com.orderflow.pix.config.CorrelationIdFilter;
import com.orderflow.pix.dto.CreatePixChargeRequest;
import com.orderflow.pix.dto.PixChargeResponse;
import com.orderflow.pix.service.PixChargeService;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.MDC;

import java.net.URI;

@Path("/api/v1/pix/charges")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Pix Charges", description = "Create and query BACEN BR Code Pix charges with idempotency support")
public class PixChargeResource {

    private final PixChargeService pixChargeService;

    public PixChargeResource(PixChargeService pixChargeService) {
        this.pixChargeService = pixChargeService;
    }

    @POST
    @Operation(summary = "Create a Pix charge idempotently using the Idempotency-Key header")
    public Response createCharge(
            @HeaderParam("Idempotency-Key") String idempotencyKey,
            @Valid CreatePixChargeRequest request) {
        Object corrObj = MDC.get(CorrelationIdFilter.MDC_KEY);
        String correlationId = corrObj != null ? corrObj.toString() : null;

        PixChargeService.ChargeCreationResult result =
                pixChargeService.createCharge(idempotencyKey, request, correlationId);
        PixChargeResponse body = result.response();

        if (result.created()) {
            return Response.created(URI.create("/api/v1/pix/charges/" + body.txid()))
                    .entity(body)
                    .build();
        }
        return Response.ok(body).build();
    }

    @GET
    @Path("/{txid}")
    @Operation(summary = "Retrieve Pix charge details by txid")
    public PixChargeResponse findByTxid(@PathParam("txid") String txid) {
        return pixChargeService.findByTxid(txid);
    }

    @GET
    @Path("/order/{orderId}")
    @Operation(summary = "Retrieve latest Pix charge associated with an order ID")
    public PixChargeResponse findByOrderId(@PathParam("orderId") Long orderId) {
        return pixChargeService.findByOrderId(orderId);
    }
}
