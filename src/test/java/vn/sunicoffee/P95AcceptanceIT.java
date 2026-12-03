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
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.sunicoffee.domain.*;
import vn.sunicoffee.repository.*;
import vn.sunicoffee.service.UserService;
import static org.assertj.core.api.Assertions.*;

/** One fixed run; default production login limiter remains enabled at 20/minute/IP. */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
    "app.chat.enabled=false", "app.seed-demo=false", "app.sepay.enabled=false", "app.password-reset.enabled=false"})
@ActiveProfiles("test")
@EnabledIfSystemProperty(named="p95.acceptance", matches="true")
class P95AcceptanceIT {
    @LocalServerPort int port;
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserService users;
    @Autowired ProductRepository products;
    @Autowired CategoryRepository categories;
    @Autowired ObjectMapper json;
    static final String PASSWORD="P95-Fixture!2026";
    final List<Map<String,Object>> rows=Collections.synchronizedList(new ArrayList<>());
    final Session[] sessions=new Session[5];
    final LoginPacer pacer=new LoginPacer();
    Path output;
    Product product;

    @Test void oneCommittedRunWithProductionLoginLimit() throws Exception {
        output=Path.of(System.getProperty("p95.output"));
        assertThat(environment.getProperty("app.security.login-attempts-per-minute",Integer.class,20)).isEqualTo(20);
        assertThat(jdbc.queryForObject("SELECT DATABASE()",String.class)).startsWith("sunicoffee_p95_");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app_users",Integer.class)).isZero();
        var metadata=new LinkedHashMap<String,Object>();
        metadata.put("started_at",OffsetDateTime.now().toString());
        metadata.put("java",System.getProperty("java.version"));
        metadata.put("os",System.getProperty("os.name")+" "+System.getProperty("os.version")+" "+System.getProperty("os.arch"));
        metadata.put("mysql",jdbc.queryForObject("SELECT VERSION()",String.class));
        metadata.put("database",jdbc.queryForObject("SELECT DATABASE()",String.class));
        metadata.put("isolation",jdbc.queryForObject("SELECT @@transaction_isolation",String.class));
        metadata.put("login_limit_per_minute_per_ip",20);
        metadata.put("login_limiter_override",false);
        metadata.put("login_start_spacing_ms",3250);
        metadata.put("http_timeout_seconds",30);
        metadata.put("workers",5);
        metadata.put("measured_per_flow",100);
        metadata.put("warmup_per_flow",10);
        metadata.put("scope","Real localhost HTTP, one application process and isolated MySQL. Login phase paced across one source IP; four shopping flows run as concurrent closed-loop journeys after authentication. No assets, JavaScript rendering, TLS or external APIs.");
        try {
            Category c=new Category();c.setCode("P95");c.setName("P95 catalogue");c.setDescription("Synthetic fixtures");c=categories.save(c);
            for(int i=1;i<=50;i++) {
                Product p=new Product();p.setSku("P95-"+String.format("%03d",i));p.setName("Cà phê kiểm thử "+p.getSku());
                p.setDescription("Synthetic P95 data");p.setPrice(new BigDecimal("95000"));p.setStock(500);
                p.setSalesUnit("túi");p.setActive(true);p.setCategory(c);p=products.save(p);if(i==1)product=p;
            }
            for(int i=0;i<5;i++)users.create("P95 customer "+i,"p95-"+i+"@example.test",PASSWORD,Role.CUSTOMER);
            parallel(w->logins(w,2,true));
            parallel(w->logins(w,20,false));
            parallel(w->shopping(w,2,true));
            parallel(w->shopping(w,20,false));
            metadata.put("completed",true);
            metadata.put("final_stock",jdbc.queryForObject("SELECT stock FROM products WHERE id=?",Integer.class,product.getId()));
            metadata.put("order_count",jdbc.queryForObject("SELECT COUNT(*) FROM customer_orders",Integer.class));
            metadata.put("sold_quantity",jdbc.queryForObject("SELECT COALESCE(SUM(quantity),0) FROM order_items WHERE product_id=?",Integer.class,product.getId()));
            metadata.put("sale_delta",jdbc.queryForObject("SELECT COALESCE(SUM(quantity_delta),0) FROM stock_movements WHERE product_id=? AND type='SALE'",Integer.class,product.getId()));
            metadata.put("remaining_cart_lines",jdbc.queryForObject("SELECT COUNT(*) FROM cart_items",Integer.class));
            assertThat(rows).hasSize(550);
        } finally {
            metadata.put("finished_at",OffsetDateTime.now().toString());
            json.writerWithDefaultPrettyPrinter().writeValue(output.resolve("samples.json").toFile(),rows);
            json.writerWithDefaultPrettyPrinter().writeValue(output.resolve("environment.json").toFile(),metadata);
            for(Session s:sessions)if(s!=null)s.close();
        }
    }
    @FunctionalInterface interface Worker {void run(int worker)throws Exception;}
    void parallel(Worker task)throws Exception {
        try(var pool=Executors.newFixedThreadPool(5)) {
            var start=new CyclicBarrier(5);var futures=new ArrayList<Future<?>>();
            for(int i=0;i<5;i++){final int worker=i;futures.add(pool.submit(()->{start.await(10,TimeUnit.SECONDS);task.run(worker);return null;}));}
            for(var f:futures)f.get(12,TimeUnit.MINUTES);
        }
    }
    void logins(int worker,int count,boolean warmup)throws Exception {
        for(int i=0;i<count;i++) {
            var s=new Session();double wait=pacer.await();
            boolean ok=measure("login",worker,i,warmup,wait,s,()->s.login("p95-"+worker+"@example.test"));
            if(ok){if(sessions[worker]!=null)sessions[worker].close();sessions[worker]=s;}else s.close();
        }
    }
    void shopping(int worker,int count,boolean warmup)throws Exception {
        if(sessions[worker]==null)sessions[worker]=new Session();
        Session s=sessions[worker];
        for(int i=0;i<count;i++) {
            measure("search",worker,i,warmup,0,s,()->{var r=s.get("/products?q=P95");assertThat(r.statusCode()).isEqualTo(200);assertThat(r.body()).contains("P95-001");});
            measure("product_detail",worker,i,warmup,0,s,()->{var r=s.get("/products/"+product.getId());assertThat(r.statusCode()).isEqualTo(200);assertThat(r.body()).contains(product.getName());s.csrf=field(r.body(),"_csrf");});
            measure("add_to_cart",worker,i,warmup,0,s,()->{
                var r=s.post("/cart/add",Map.of("productId",product.getId().toString(),"quantity","1","_csrf",s.csrf));assertThat(r.statusCode()).isEqualTo(302);
                var page=s.get("/cart");assertThat(page.statusCode()).isEqualTo(200);assertThat(page.body()).contains(product.getName(),"Đã thêm sản phẩm vào giỏ.");s.csrf=field(page.body(),"_csrf");
            });
            measure("checkout_cod",worker,i,warmup,0,s,()->{
                var page=s.get("/checkout");assertThat(page.statusCode()).isEqualTo(200);
                var form=Map.of("_csrf",field(page.body(),"_csrf"),"checkoutToken",field(page.body(),"checkoutToken"),"recipientName","Khách P95","phone","0900000000","address","Địa chỉ tổng hợp kiểm thử Hà Nội","note","P95 acceptance fixture","paymentMethod","COD");
                var r=s.post("/checkout",form);assertThat(r.statusCode()).isEqualTo(302);
                String location=r.headers().firstValue("location").orElseThrow();assertThat(location).matches("(?:http://127\\.0\\.0\\.1:[0-9]+)?/orders/[0-9]+");
                var detail=s.get(location);assertThat(detail.statusCode()).isEqualTo(200);assertThat(detail.body()).contains(product.getName());
            });
        }
    }
    @FunctionalInterface interface Action {void run()throws Exception;}
    boolean measure(String flow,int worker,int iteration,boolean warmup,double wait,Session s,Action action)throws Exception {
        s.steps.clear();var row=new LinkedHashMap<String,Object>();
        row.put("flow",flow);row.put("worker",worker);row.put("iteration",iteration);row.put("warmup",warmup);
        row.put("scheduled_wait_ms",wait);row.put("started_at",OffsetDateTime.now().toString());
        long start=System.nanoTime();boolean ok=false;
        try {action.run();ok=true;}catch(Exception|AssertionError e){row.put("failure_type",e.getClass().getSimpleName());}
        row.put("elapsed_ms",(System.nanoTime()-start)/1_000_000.0);row.put("success",ok);row.put("http_steps",List.copyOf(s.steps));rows.add(row);
        synchronized(this){Files.writeString(output.resolve("samples.jsonl"),json.writeValueAsString(row)+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        return ok;
    }
    static class LoginPacer {
        long next;
        double await()throws InterruptedException {
            long began=System.nanoTime(),slot;
            synchronized(this){slot=Math.max(began,next);next=slot+TimeUnit.MILLISECONDS.toNanos(3250);}
            long remaining;
            while((remaining=slot-System.nanoTime())>0)TimeUnit.NANOSECONDS.sleep(remaining);
            return (System.nanoTime()-began)/1_000_000.0;
        }
    }
    static String field(String html,String name) {
        var inputs=Pattern.compile("<input\\b[^>]*>").matcher(html);
        while(inputs.find()) {String input=inputs.group();if(input.contains("name=\""+name+"\"")){var value=Pattern.compile("value=\"([^\"]*)\"").matcher(input);if(value.find())return value.group(1);}}
        throw new IllegalStateException("Missing expected form field");
    }
    class Session implements AutoCloseable {
        final HttpClient client=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
        final List<Map<String,Object>> steps=new ArrayList<>();String csrf="";
        HttpResponse<String> get(String path)throws Exception{return request(path,null);}
        HttpResponse<String> post(String path,Map<String,String> form)throws Exception{return request(path,form);}
        HttpResponse<String> request(String path,Map<String,String> form)throws Exception {
            URI uri=URI.create(path.startsWith("http")?path:"http://127.0.0.1:"+port+path);
            assertThat(uri.getHost()).isEqualTo("127.0.0.1");assertThat(uri.getPort()).isEqualTo(port);
            var request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30));
            if(form==null)request.GET();else {
                var pairs=new ArrayList<String>();form.forEach((k,v)->pairs.add(URLEncoder.encode(k,StandardCharsets.UTF_8)+"="+URLEncoder.encode(v,StandardCharsets.UTF_8)));
                request.header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(String.join("&",pairs)));
            }
            long start=System.nanoTime();var step=new LinkedHashMap<String,Object>();step.put("method",form==null?"GET":"POST");step.put("path",uri.getPath());
            try {var r=client.send(request.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));step.put("status",r.statusCode());return r;}
            catch(Exception e){step.put("failure_type",e.getClass().getSimpleName());throw e;}
            finally {step.put("elapsed_ms",(System.nanoTime()-start)/1_000_000.0);steps.add(step);}
        }
        void login(String email)throws Exception {
            var page=get("/login");assertThat(page.statusCode()).isEqualTo(200);csrf=field(page.body(),"_csrf");
            var r=post("/login",Map.of("email",email,"password",PASSWORD,"_csrf",csrf));assertThat(r.statusCode()).isEqualTo(302);
            assertThat(r.headers().firstValue("location").orElseThrow()).doesNotContain("error");
            var authenticated=get("/cart");assertThat(authenticated.statusCode()).isEqualTo(200);csrf=field(authenticated.body(),"_csrf");
        }
        public void close(){client.close();}
    }
}
