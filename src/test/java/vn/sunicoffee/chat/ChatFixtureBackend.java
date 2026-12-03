package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import vn.sunicoffee.domain.*;
import vn.sunicoffee.repository.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Synthetic repositories reused by current provider-independent tests. */
class ChatFixtureBackend {
    static final String OWNER = "eval-a@example.test";
    static final Path BASE = Path.of("evaluation/chatbot/v2");
    static record Backend(ChatDataService data, UserRepository users, OrderRepository orders, ProductRepository products,
                          List<Map<String, Object>> trace, String principal) {
        List<String> methods() {
            var methods = new ArrayList<String>();
            for (var repo : List.of(users, orders, products)) {
                for (var call : mockingDetails(repo).getInvocations()) methods.add(call.getMethod().getName());
            }
            return methods;
        }
    }

    static Backend backend(JsonNode fixture, String scenario) {
        var state = fixture.path("scenarios").path(scenario);
        String principal = state.path("authenticated").asBoolean() && state.path("session_valid").asBoolean() ? OWNER : null;
        var users = mock(UserRepository.class);
        var orders = mock(OrderRepository.class);
        var products = mock(ProductRepository.class);
        var user = new AppUser(); user.setEmail(OWNER); user.setEnabled(true); user.setRole(Role.CUSTOMER);
        when(users.findByEmail(OWNER)).thenReturn(Optional.of(user));
        var trace = new ArrayList<Map<String, Object>>();
        var catalog = new ArrayList<Product>();
        for (var row : fixture.path("products")) {
            var p = new Product(); ReflectionTestUtils.setField(p, "id", row.path("id").asLong());
            p.setSku(row.path("sku").asText()); p.setName(row.path("name").asText());
            p.setDescription(row.path("description").asText()); p.setPrice(row.path("price_vnd").decimalValue());
            p.setStock(row.path("stock").asInt()); p.setActive(row.path("active").asBoolean());
            p.setSalesUnit(row.path("sales_unit").asText());
            var category = new Category(); category.setName(row.path("category").asText()); p.setCategory(category);
            catalog.add(p);
        }
        when(products.search(anyString(), nullable(Long.class), eq(false), any())).thenAnswer(call -> {
            var visible = catalog.stream().filter(Product::isActive).toList();
            trace.add(Map.of("tool", "products.search", "active_only", true, "returned_skus", visible.stream().map(Product::getSku).toList()));
            return new PageImpl<>(visible);
        });
        when(products.findBySku(anyString())).thenAnswer(call -> {
            String sku = call.getArgument(0);
            var found = catalog.stream().filter(p -> p.getSku().equals(sku)).findFirst();
            trace.add(Map.of("tool", "products.findBySku", "sku", sku, "found", found.isPresent(), "active", found.map(Product::isActive).orElse(false)));
            return found;
        });
        when(orders.findForChat(anyLong(), anyString())).thenAnswer(call -> {
            long id = call.getArgument(0); String identity = call.getArgument(1);
            var event = new LinkedHashMap<String, Object>(); event.put("tool", "orders.findForChat");
            event.put("id", "SUNI-" + id); event.put("principal", OWNER.equals(identity) ? "EVAL-A" : "UNEXPECTED");
            trace.add(event);
            if (state.path("order_service").asText().equals("unavailable")) {
                event.put("result", "UNAVAILABLE"); throw new DataAccessResourceFailureException("synthetic fixture outage");
            }
            for (var row : fixture.path("orders")) {
                if (row.path("id").asText().equals("SUNI-" + id) && OWNER.equals(identity) && row.path("owner").asText().equals("EVAL-A")) {
                    event.put("result", "FOUND"); return Optional.of(order(row));
                }
            }
            event.put("result", "NOT_FOUND"); return Optional.empty();
        });
        return new Backend(new ChatDataService(orders, users, products, new MockEnvironment()), users, orders, products, trace, principal);
    }

    private static CustomerOrder order(JsonNode node) {
        var order = new CustomerOrder(); ReflectionTestUtils.setField(order, "id", Long.parseLong(node.path("id").asText().substring(5)));
        order.setStatus(OrderStatus.valueOf(node.path("status").asText())); order.setTotal(node.path("total_vnd").decimalValue());
        order.setShippingFee(node.path("shipping_fee_vnd").decimalValue());
        order.setCarrier(node.path("carrier").isNull() ? "" : node.path("carrier").asText(""));
        order.setTrackingCode(node.path("tracking_code").isNull() ? "" : node.path("tracking_code").asText(""));
        order.setPaymentMethod(PaymentMethod.valueOf(node.path("payment_method").asText()));
        order.setPaymentStatus(PaymentStatus.valueOf(node.path("payment_status").asText()));
        order.setReceivedAmount(node.path("received_amount_vnd").decimalValue());
        order.setPaymentSandbox(node.path("payment_sandbox").asBoolean());
        if (!node.path("cod_settled_at").isNull()) order.setCodSettledAt(LocalDateTime.parse(node.path("cod_settled_at").asText()));
        for (var row : node.path("items")) {
            var item = new OrderItem(); item.setProductName(row.path("name").asText()); item.setSku(row.path("sku").asText());
            item.setQuantity(row.path("quantity").asInt()); item.setUnitPrice(row.path("unit_price_vnd").decimalValue());
            order.getItems().add(item);
        }
        return order;
    }

}
