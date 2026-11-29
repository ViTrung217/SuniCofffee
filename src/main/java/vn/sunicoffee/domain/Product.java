package vn.sunicoffee.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name="products")
public class Product {
    @Column(nullable=false)
    private boolean hasImage = false;
    public boolean isHasImage() { return hasImage; }
    public void setHasImage(boolean hasImage) { this.hasImage=hasImage; }

    @Version
    @Column(nullable=false)
    private Long version;
    public Long getVersion() { return version; }
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, unique=true, length=50)
    private String sku;
    @Column(nullable=false, length=160)
    private String name;
    @Column(nullable=false, length=2000)
    private String description;
    @Column(nullable=false, precision=15, scale=0)
    private BigDecimal price;
    @Column(nullable=false)
    private int stock;
    @Column(nullable=false, length=30)
    private String salesUnit;
    @Column(nullable=false)
    private boolean active;
    @ManyToOne(optional=false) @JoinColumn(name="category_id")
    private Category category;

    private static final java.util.Set<String> ORIGINAL_IMAGE_SKUS = java.util.Set.of(
        "CF-001", "CF-002", "CF-003",
        "MC-001", "MC-002", "MC-003",
        "BR-001", "BR-002", "BR-003",
        "OD-001", "OD-002", "OD-003");

    private static final java.util.Set<String> CATALOG_IMAGE_SKUS = java.util.Set.of(
        "CF-004", "CF-005", "CF-006", "CF-007", "CF-008", "CF-009", "CF-010", "MC-004", "MC-005", "MC-006", "BR-004", "BR-005", "BR-006", "BR-007", "BR-008", "BR-009", "BR-010", "BR-011", "BR-012", "OD-004", "OD-005", "OD-006", "OD-007", "OD-008",
        "CF-011", "CF-012", "CF-013", "CF-014", "MC-007", "MC-008", "BR-013", "BR-014", "BR-015", "BR-016", "BR-017", "OD-009", "OD-010", "OD-011");

    public static java.util.Set<String> sampleCatalogSkus() {
        var skus = new java.util.HashSet<>(ORIGINAL_IMAGE_SKUS);
        skus.addAll(CATALOG_IMAGE_SKUS);
        return java.util.Set.copyOf(skus);
    }
    public boolean isSampleCatalogItem() {
        return sku != null && (ORIGINAL_IMAGE_SKUS.contains(sku) || CATALOG_IMAGE_SKUS.contains(sku));
    }
    public String getImageUrl() {
        if (hasImage) return "/product-images/" + id;
        if (sku != null && CATALOG_IMAGE_SKUS.contains(sku)) return "/images/products/" + sku.toLowerCase(java.util.Locale.ROOT) + ".jpg";
        if (sku != null && ORIGINAL_IMAGE_SKUS.contains(sku)) {
            return "/images/products/" + sku.toLowerCase(java.util.Locale.ROOT) + ".png";
        }
        if (sku != null && sku.matches("(CF|MC|BR|OD)-[0-9]{3}")) {
            return "/images/products/sample-" + sku.substring(0,2).toLowerCase(java.util.Locale.ROOT) + ".svg";
        }
        return "/images/product-placeholder.svg";
    }
    public Long getId() { return id; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }
    public String getSalesUnit() { return salesUnit; }
    public void setSalesUnit(String salesUnit) { this.salesUnit = salesUnit; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
}
