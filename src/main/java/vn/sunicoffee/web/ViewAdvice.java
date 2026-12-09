package vn.sunicoffee.web;

import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import vn.sunicoffee.repository.ProductRepository;

@ControllerAdvice
public class ViewAdvice {
    private final Environment environment;
    private final ProductRepository products;
    public ViewAdvice(Environment e, ProductRepository products) { environment=e; this.products=products; }
    @ModelAttribute("demoMode") public boolean demoMode() {
        return environment.matchesProfiles("demo") || products.existsByActiveTrueAndSkuIn(vn.sunicoffee.domain.Product.sampleCatalogSkus());
    }
    @ModelAttribute("adminWorkspace") public boolean adminWorkspace(org.springframework.security.core.Authentication auth) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
    @ModelAttribute("adminSection") public String adminSection(jakarta.servlet.http.HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.startsWith("/account")) return "account";
        if (path.startsWith("/admin/")) return path.substring(7).split("/", 2)[0];
        return "revenue";
    }
    @ModelAttribute("adminPageTitle") public String adminPageTitle(jakarta.servlet.http.HttpServletRequest request) {
        return switch (adminSection(request)) {
            case "products" -> "Sản phẩm";
            case "categories" -> "Danh mục";
            case "orders" -> "Đơn hàng";
            case "inventory" -> "Nhập / xuất kho";
            case "users" -> "Tài khoản";
            case "support" -> "Hộp thư khách hàng";
            case "account" -> "Hồ sơ quản trị";
            default -> "Phân tích";
        };
    }
}
