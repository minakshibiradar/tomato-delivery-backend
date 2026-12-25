package com.tomato.delivery.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.HexFormat;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@RestController
public class PaymentWebhookController {

    record Data(@JsonProperty("order_id") Long orderId, BigDecimal amount) {}
    record Event(String id, String type, Data data) {}

    private static final Pattern SIGNATURE = Pattern.compile("t=(\\d{1,12}),v1=([0-9a-f]{64})");

    private final OrderRepository orders;
    private final PaymentEventRepository events;
    private final ObjectMapper json;
    private final String secret;

    public PaymentWebhookController(OrderRepository orders, PaymentEventRepository events,
                                    ObjectMapper json, @Value("${payment.webhook.secret}") String secret) {
        this.orders = orders;
        this.events = events;
        this.json = json;
        this.secret = secret;
    }

    @PostMapping("/api/payments/webhook")
    @Transactional
    public void receive(@RequestHeader(value = "X-Signature", required = false) String header,
                        @RequestBody byte[] body) throws GeneralSecurityException {
        verify(header, body);

        Event event;
        try {
            event = json.readValue(body, Event.class);
        } catch (JacksonException e) {
            throw error(HttpStatus.BAD_REQUEST, "Invalid JSON");
        }
        if (event.id() == null) throw error(HttpStatus.BAD_REQUEST, "Event id missing");
        if (!"payment.succeeded".equals(event.type()) || events.existsById(event.id())) return;

        Data data = event.data();
        if (data == null || data.orderId() == null || data.amount() == null)
            throw error(HttpStatus.BAD_REQUEST, "Payment data missing");
        Order order = orders.findById(data.orderId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.total.compareTo(data.amount()) != 0)
            throw error(HttpStatus.BAD_REQUEST, "Amount does not match");

        order.paid = true;
        events.save(new PaymentEvent(event.id()));
    }

    // two copies of one event arriving at the same moment: the second is ignored
    @ExceptionHandler(DataIntegrityViolationException.class)
    public void duplicate() {}

    private void verify(String header, byte[] body) throws GeneralSecurityException {
        var match = SIGNATURE.matcher(header == null ? "" : header);
        if (!match.matches()) throw error(HttpStatus.UNAUTHORIZED, "Invalid signature");

        long time = Long.parseLong(match.group(1));
        if (Math.abs(Instant.now().getEpochSecond() - time) > 300)
            throw error(HttpStatus.UNAUTHORIZED, "Signature expired");

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        mac.update((match.group(1) + ".").getBytes(StandardCharsets.UTF_8));
        byte[] expected = mac.doFinal(body);

        if (!MessageDigest.isEqual(expected, HexFormat.of().parseHex(match.group(2))))
            throw error(HttpStatus.UNAUTHORIZED, "Invalid signature");
    }

    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
