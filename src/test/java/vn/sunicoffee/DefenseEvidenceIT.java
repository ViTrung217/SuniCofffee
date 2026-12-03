package vn.sunicoffee;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.sunicoffee.domain.*;
import vn.sunicoffee.repository.*;
import vn.sunicoffee.service.UserService;
import static org.assertj.core.api.Assertions.*;

/** Opt-in HTTP evidence on a new, dedicated MySQL schema. Never runs in normal unit tests. */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
    "app.chat.enabled=false", "app.seed-demo=false", "app.sepay.enabled=false",
    "app.password-reset.enabled=false", "app.security.login-attempts-per-minute=10000"})
@ActiveProfiles("test")
@EnabledIfSystemProperty(named="defense.evidence", matches="true")
class DefenseEvidenceIT {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserService users;
    @Autowired ProductRepository products;
    @Autowired CategoryRepository categories;
    @Autowired ObjectMapper json;
    final List<Map<String,Object>> samples=Collections.synchronizedList(new ArrayList<>());
    final List<Map<String,Object>> races=new ArrayList<>();
    Category category;
    static final String PASSWORD="Fixture-Only!2026";
    Path output;

    @Test void collectHttpRacesAndFiveFlows() throws Exception {
        output=Path.of(System.getProperty("defense.output"));
        assertThat(jdbc.queryForObject("SELECT DATABASE()",String.class)).startsWith("sunicoffee_defense_");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app_users",Integer.class)).isZero();
        category=new Category();category.setCode("DEFENSE");category.setName("Kiểm thử bảo vệ");category.setDescription("Synthetic only");category=categories.save(category);
        Map<String,Object> meta=new LinkedHashMap<>();
        meta.put("started_at",OffsetDateTime.now().toString());meta.put("base_url","http://127.0.0.1:"+port);
        meta.put("database",jdbc.queryForObject("SELECT DATABASE()",String.class));
        meta.put("mysql",jdbc.queryForObject("SELECT VERSION()",String.class));
        meta.put("isolation",jdbc.queryForObject("SELECT @@transaction_isolation",String.class));
        meta.put("java",System.getProperty("java.version"));meta.put("os",System.getProperty("os.name")+" "+System.getProperty("os.version")+" "+System.getProperty("os.arch"));
        meta.put("workers",5);meta.put("iterations_per_worker",20);meta.put("warmup_per_worker",2);
        meta.put("http_timeout_seconds",30);meta.put("login_limit_test_override",10000);meta.put("login_limit_application_default",20);
        meta.put("scope","Real local HTTP + Spring + MySQL; 5 closed-loop workers, no think time. HTML responses only, no browser assets/JS/TLS. Synthetic fixtures; no external API.");
        try {
            for(int round=1;round<=10;round++) race(round);
            Product p=product("PERF-001",500);
            // Realistic small-store catalogue size, all synthetic and intentionally similar search terms.
            for(int i=2;i<=50;i++) product("PERF-"+String.format("%03d",i),500);
            for(int worker=0;worker<5;worker++) users.create("Perf "+worker,"perf"+worker+"@example.test",PASSWORD,Role.CUSTOMER);
            try(var pool=Executors.newFixedThreadPool(5)) {
                var warm=new ArrayList<Future<?>>();
                for(int w=0;w<5;w++){final int worker=w;warm.add(pool.submit(()->journeys(worker,2,true,p)));}
                for(var f:warm)f.get(120,TimeUnit.SECONDS);
                var measured=new ArrayList<Future<?>>();
                for(int w=0;w<5;w++){final int worker=w;measured.add(pool.submit(()->journeys(worker,20,false,p)));}
                for(var f:measured)f.get(240,TimeUnit.SECONDS);
            }
            var balance=jdbc.queryForMap("SELECT stock FROM products WHERE id=?",p.getId());
            assertThat(((Number)balance.get("stock")).intValue()).isEqualTo(390);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_items WHERE product_id=?",Integer.class,p.getId())).isEqualTo(110);
            meta.put("performance_final_stock",390);meta.put("performance_orders_including_warmup",110);
            assertThat(samples.stream().filter(s->!Boolean.TRUE.equals(s.get("warmup"))).count()).isEqualTo(500);
            meta.put("passed",true);
        } finally {
            meta.put("finished_at",OffsetDateTime.now().toString());
            json.writerWithDefaultPrettyPrinter().writeValue(output.resolve("http-races.json").toFile(),races);
            json.writerWithDefaultPrettyPrinter().writeValue(output.resolve("latency-samples.json").toFile(),samples);
            json.writerWithDefaultPrettyPrinter().writeValue(output.resolve("http-metadata.json").toFile(),meta);
        }
    }

    Product product(String sku,int stock) {
        Product p=new Product();p.setSku(sku);p.setName("Cà phê kiểm thử "+sku);p.setDescription("Dữ liệu tổng hợp để đo, không bán thật");
        p.setPrice(new BigDecimal("95000"));p.setStock(stock);p.setSalesUnit("túi");p.setActive(true);p.setCategory(category);
        return products.save(p);
    }
    void journeys(int worker,int iterations,boolean warmup,Product p) {
        try {
            for(int i=0;i<iterations;i++) {
                try(var s=new Session()) {
                    measure("login",worker,i,warmup,s,()->s.login("perf"+worker+"@example.test"));
                    measure("search",worker,i,warmup,s,()->{var r=s.get("/products?q=PERF");assertThat(r.statusCode()).isEqualTo(200);assertThat(r.body()).contains("PERF-001");});
                    measure("product_detail",worker,i,warmup,s,()->{var r=s.get("/products/"+p.getId());assertThat(r.statusCode()).isEqualTo(200);assertThat(r.body()).contains(p.getName());s.csrf=field(r.body(),"_csrf");});
                    measure("add_to_cart",worker,i,warmup,s,()->s.add(p));
                    assertThat(jdbc.queryForObject("SELECT SUM(c.quantity) FROM cart_items c JOIN app_users u ON u.id=c.user_id WHERE u.email=? AND c.product_id=?",Integer.class,"perf"+worker+"@example.test",p.getId())).isEqualTo(1);
                    measure("checkout_cod",worker,i,warmup,s,()->{var form=s.checkoutForm();var r=s.post("/checkout",form);assertThat(r.statusCode()).isEqualTo(302);String location=r.headers().firstValue("location").orElseThrow();assertThat(location).matches("(?:http://127\\.0\\.0\\.1:[0-9]+)?/orders/[0-9]+");var detail=s.get(location);assertThat(detail.statusCode()).isEqualTo(200);assertThat(detail.body()).contains(p.getName());});
                }
            }
        }catch(Exception e){throw new RuntimeException(e);}
    }
    @FunctionalInterface interface Action {void run() throws Exception;}
    void measure(String flow,int worker,int iteration,boolean warmup,Session s,Action task) throws Exception {
        s.steps.clear();long start=System.nanoTime();boolean ok=false;
        try {task.run();ok=true;} finally {
            var row=new LinkedHashMap<String,Object>();row.put("flow",flow);row.put("worker",worker);row.put("iteration",iteration);row.put("warmup",warmup);
            row.put("elapsed_ms",(System.nanoTime()-start)/1_000_000.0);row.put("success",ok);row.put("http_steps",List.copyOf(s.steps));samples.add(row);
        }
    }
    void race(int round) throws Exception {
        Product p=product("LAST-"+round,1);
        String a="race"+round+"a@example.test",b="race"+round+"b@example.test";
        users.create("Race A",a,PASSWORD,Role.CUSTOMER);users.create("Race B",b,PASSWORD,Role.CUSTOMER);
        try(var sa=new Session();var sb=new Session();var pool=Executors.newFixedThreadPool(2)) {
            sa.login(a);sb.login(b);sa.add(p);sb.add(p);
            var fa=sa.checkoutForm();var fb=sb.checkoutForm();
            assertThat(jdbc.queryForObject("SELECT stock FROM products WHERE id=?",Integer.class,p.getId())).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cart_items WHERE product_id=?",Integer.class,p.getId())).isEqualTo(2);
            var barrier=new CyclicBarrier(2);long origin=System.nanoTime();
            var first=pool.submit(()->raceAttempt(sa,fa,barrier,origin,"A"));
            var second=pool.submit(()->raceAttempt(sb,fb,barrier,origin,"B"));
            var ra=first.get(40,TimeUnit.SECONDS);var rb=second.get(40,TimeUnit.SECONDS);
            var record=new LinkedHashMap<String,Object>();record.put("round",round);record.put("product_id",p.getId());record.put("initial_stock",1);record.put("initial_carts",2);record.put("attempts",List.of(ra,rb));
            var stock=jdbc.queryForObject("SELECT stock FROM products WHERE id=?",Integer.class,p.getId());
            var orderRows=jdbc.queryForList("SELECT o.id,o.user_id,o.status,i.quantity,i.unit_price,o.total FROM customer_orders o JOIN order_items i ON i.order_id=o.id WHERE i.product_id=?",p.getId());
            var remaining=jdbc.queryForList("SELECT user_id,quantity FROM cart_items WHERE product_id=?",p.getId());
            var movements=jdbc.queryForList("SELECT type,quantity_delta,balance_after,order_id FROM stock_movements WHERE product_id=?",p.getId());
            record.put("final_stock",stock);record.put("orders",orderRows);record.put("remaining_carts",remaining);record.put("stock_movements",movements);races.add(record);
            assertThat(List.of(ra,rb).stream().filter(r->Boolean.TRUE.equals(r.get("order_created"))).count()).isEqualTo(1);
            assertThat(stock).isZero();assertThat(orderRows).hasSize(1);assertThat(remaining).hasSize(1);assertThat(movements).hasSize(1);
            var winner=Boolean.TRUE.equals(ra.get("order_created"))?a:b;var loser=winner.equals(a)?b:a;
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cart_items c JOIN app_users u ON u.id=c.user_id WHERE u.email=? AND product_id=?",Integer.class,winner,p.getId())).isZero();
            assertThat(jdbc.queryForObject("SELECT quantity FROM cart_items c JOIN app_users u ON u.id=c.user_id WHERE u.email=? AND product_id=?",Integer.class,loser,p.getId())).isEqualTo(1);
            assertThat(((Number)movements.getFirst().get("quantity_delta")).intValue()).isEqualTo(-1);
            assertThat(((Number)movements.getFirst().get("balance_after")).intValue()).isZero();
            record.put("passed",true);
        }
    }
    Map<String,Object> raceAttempt(Session s,Map<String,String> form,CyclicBarrier barrier,long origin,String label) throws Exception {
        barrier.await(10,TimeUnit.SECONDS);long start=System.nanoTime();var r=s.post("/checkout",form);long end=System.nanoTime();
        boolean created=r.statusCode()==302 && r.headers().firstValue("location").orElse("").matches("(?:http://127\\.0\\.0\\.1:[0-9]+)?/orders/[0-9]+");
        boolean rejected=r.statusCode()==200 && r.body().contains("không còn đủ hàng");
        assertThat(created||rejected).isTrue();
        return Map.of("customer",label,"start_offset_ms",(start-origin)/1_000_000.0,"end_offset_ms",(end-origin)/1_000_000.0,"http_status",r.statusCode(),"order_created",created,"stock_error",rejected,"location",r.headers().firstValue("location").orElse(""));
    }
    static String field(String html,String name) {
        var inputs=Pattern.compile("<input\\b[^>]*>").matcher(html);
        while(inputs.find()) {String input=inputs.group();if(input.contains("name=\""+name+"\"")){var value=Pattern.compile("value=\"([^\"]*)\"").matcher(input);if(value.find())return value.group(1);}}
        throw new IllegalStateException("Missing form field: "+name);
    }
    class Session implements AutoCloseable {
        final HttpClient client=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
        final List<Map<String,Object>> steps=new ArrayList<>();String csrf;
        HttpResponse<String> get(String path)throws Exception {return request("GET",path,null);}
        HttpResponse<String> post(String path,Map<String,String> form)throws Exception {return request("POST",path,form);}
        HttpResponse<String> request(String method,String path,Map<String,String> form)throws Exception {
            URI uri=URI.create(path.startsWith("http")?path:"http://127.0.0.1:"+port+path);
            assertThat(uri.getHost()).isEqualTo("127.0.0.1");assertThat(uri.getPort()).isEqualTo(port);
            var builder=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30));
            if(form==null)builder.GET();else {var pairs=new ArrayList<String>();form.forEach((k,v)->pairs.add(URLEncoder.encode(k,StandardCharsets.UTF_8)+"="+URLEncoder.encode(v,StandardCharsets.UTF_8)));builder.header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(String.join("&",pairs)));}
            long start=System.nanoTime();var r=client.send(builder.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            steps.add(Map.of("method",method,"path",uri.getPath(),"status",r.statusCode(),"elapsed_ms",(System.nanoTime()-start)/1_000_000.0));return r;
        }
        void login(String email)throws Exception {
            var page=get("/login");assertThat(page.statusCode()).isEqualTo(200);csrf=field(page.body(),"_csrf");
            var response=post("/login",Map.of("email",email,"password",PASSWORD,"_csrf",csrf));assertThat(response.statusCode()).isEqualTo(302);
            assertThat(response.headers().firstValue("location").orElseThrow()).doesNotContain("error");
            var authenticated=get("/cart");assertThat(authenticated.statusCode()).isEqualTo(200);csrf=field(authenticated.body(),"_csrf");
        }
        void add(Product p)throws Exception {
            var response=post("/cart/add",Map.of("productId",p.getId().toString(),"quantity","1","_csrf",csrf));assertThat(response.statusCode()).isEqualTo(302);
            var page=get("/cart");assertThat(page.statusCode()).isEqualTo(200);assertThat(page.body()).contains(p.getName());csrf=field(page.body(),"_csrf");
        }
        Map<String,String> checkoutForm()throws Exception {
            var page=get("/checkout");assertThat(page.statusCode()).isEqualTo(200);
            return Map.of("_csrf",field(page.body(),"_csrf"),"checkoutToken",field(page.body(),"checkoutToken"),"recipientName","Khách kiểm thử","phone","0900000000","address","Địa chỉ tổng hợp kiểm thử Hà Nội","note","Defense test only","paymentMethod","COD");
        }
        public void close(){client.close();}
    }
}
