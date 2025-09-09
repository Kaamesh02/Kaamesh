package com.marketplace;
public class MarketPlaceService {
	import java.util.*;
	import java.util.stream.Collectors;

	/* =========================
	   Domain & Utility Types
	   ========================= */
	enum Category {
	    APPAREL, ELECTRONICS, HOME, GROCERY, OTHER
	}

	/* =========================
	   Product (Base Class)
	   - Encapsulates stock & pricing
	   - finalPrice() is overridden by subclasses
	   ========================= */
	abstract class Product {
	    private final String sku;
	    private String title;
	    private double basePrice;
	    private Category category;
	    private int stock;

	    // Additional fields for behavior/control
	    private boolean published = false;
	    private double discountPercent = 0.0; // additional promo discount
	    protected double gstRate = 0.0;       // default; subclasses can set/use

	    public Product(String sku, String title, double basePrice, Category category, int stock) {
	        this.sku = Objects.requireNonNull(sku);
	        this.title = Objects.requireNonNull(title);
	        this.basePrice = basePrice;
	        this.category = Objects.requireNonNull(category);
	        this.stock = Math.max(0, stock);
	    }

	    // --- Encapsulation: controlled updates ---
	    public synchronized void updatePrice(double newPrice) {
	        if (newPrice <= 0) throw new IllegalArgumentException("Price must be positive");
	        this.basePrice = newPrice;
	    }
	    public synchronized void applyDiscountPercent(double percent) {
	        if (percent < 0 || percent > 90) throw new IllegalArgumentException("Discount must be 0-90%");
	        this.discountPercent = percent;
	    }
	    public synchronized void adjustStock(int delta) {
	        int next = this.stock + delta;
	        if (next < 0) throw new IllegalStateException("Insufficient stock");
	        this.stock = next;
	    }
	    public synchronized void setPublished(boolean published) { this.published = published; }

	    // --- Polymorphic pricing (overridden in subclasses) ---
	    public abstract double finalPrice();

	    // --- Convenience ---
	    public double priceAfterDiscount() {
	        return basePrice * (1.0 - discountPercent / 100.0);
	    }

	    // --- Getters/Setters (some restricted) ---
	    public String getSku() { return sku; }
	    public String getTitle() { return title; }
	    public void setTitle(String title) { this.title = Objects.requireNonNull(title); }
	    public double getBasePrice() { return basePrice; }
	    public Category getCategory() { return category; }
	    public void setCategory(Category category) { this.category = Objects.requireNonNull(category); }
	    public int getStock() { return stock; }
	    public boolean isPublished() { return published; }
	    public double getDiscountPercent() { return discountPercent; }

	    // --- Common actions ---
	    public String publish() {
	        if (stock <= 0) return "Cannot publish: Out of stock";
	        setPublished(true);
	        return "Published SKU " + sku + " (" + title + ")";
	    }
	    public String summaryLine() {
	        return "%s | %s | Rs %.2f | %s | stock=%d | final=Rs %.2f".formatted(
	                sku, title, basePrice, category, stock, finalPrice());
	    }
	}

	/* =========================
	   ApparelProduct (Inheritance + Overriding)
	   Pricing rule: GST 5% on discounted price
	   ========================= */
	class ApparelProduct extends Product {
	    private String size;       // e.g., S, M, L
	    private String fabric;     // e.g., Cotton
	    private String color;
	    private boolean seasonal;

	    public ApparelProduct(String sku, String title, double basePrice, int stock,
	                          String size, String fabric, String color, boolean seasonal) {
	        super(sku, title, basePrice, Category.APPAREL, stock);
	        this.size = size;
	        this.fabric = fabric;
	        this.color = color;
	        this.seasonal = seasonal;
	        this.gstRate = 0.05; // 5%
	    }

	    @Override
	    public double finalPrice() {
	        double p = priceAfterDiscount();
	        // Example: extra 2% off seasonal apparel
	        if (seasonal) p *= 0.98;
	        return p * (1.0 + gstRate);
	    }

	    // Getters/Setters
	    public String getSize() { return size; }
	    public void setSize(String size) { this.size = size; }
	    public String getFabric() { return fabric; }
	    public void setFabric(String fabric) { this.fabric = fabric; }
	    public String getColor() { return color; }
	    public void setColor(String color) { this.color = color; }
	    public boolean isSeasonal() { return seasonal; }
	    public void setSeasonal(boolean seasonal) { this.seasonal = seasonal; }
	}

	/* =========================
	   ElectronicProduct (Inheritance + Overriding)
	   Pricing rule: GST 18% + optional warranty fee (2% of discounted price)
	   ========================= */
	class ElectronicProduct extends Product {
	    private int warrantyMonths;
	    private boolean extendedWarranty; // adds fee
	    private String brand;
	    private String model;

	    public ElectronicProduct(String sku, String title, double basePrice, int stock,
	                             int warrantyMonths, boolean extendedWarranty, String brand, String model) {
	        super(sku, title, basePrice, Category.ELECTRONICS, stock);
	        this.warrantyMonths = warrantyMonths;
	        this.extendedWarranty = extendedWarranty;
	        this.brand = brand;
	        this.model = model;
	        this.gstRate = 0.18; // 18%
	    }

	    @Override
	    public double finalPrice() {
	        double p = priceAfterDiscount();
	        if (extendedWarranty) {
	            p *= 1.02; // +2% for warranty
	        }
	        return p * (1.0 + gstRate);
	    }

	    // Getters/Setters
	    public int getWarrantyMonths() { return warrantyMonths; }
	    public void setWarrantyMonths(int warrantyMonths) { this.warrantyMonths = warrantyMonths; }
	    public boolean isExtendedWarranty() { return extendedWarranty; }
	    public void setExtendedWarranty(boolean extendedWarranty) { this.extendedWarranty = extendedWarranty; }
	    public String getBrand() { return brand; }
	    public void setBrand(String brand) { this.brand = brand; }
	    public String getModel() { return model; }
	    public void setModel(String model) { this.model = model; }
	}

	/* =========================
	   Seller
	   ========================= */
	class Seller {
	    private final String sellerId;
	    private String name;
	    private String email;
	    private double rating;

	    // Additional variables
	    private final Catalog catalog;
	    private boolean active = true;

	    // Static field (counts sellers)
	    private static int sellerCount = 0;

	    public Seller(String sellerId, String name, String email, double rating) {
	        this.sellerId = Objects.requireNonNull(sellerId);
	        this.name = Objects.requireNonNull(name);
	        this.email = Objects.requireNonNull(email);
	        this.rating = rating;
	        this.catalog = new Catalog(this);
	        sellerCount++;
	    }

	    // Methods
	    public void updateEmail(String newEmail) { this.email = Objects.requireNonNull(newEmail); }
	    public void updateRating(double newRating) { this.rating = Math.max(0.0, Math.min(5.0, newRating)); }
	    public void deactivate() { this.active = false; }
	    public void activate() { this.active = true; }
	    public Catalog getCatalog() { return catalog; }

	    // Getters
	    public String getSellerId() { return sellerId; }
	    public String getName() { return name; }
	    public String getEmail() { return email; }
	    public double getRating() { return rating; }
	    public boolean isActive() { return active; }
	    public static int getSellerCount() { return sellerCount; }

	    public String summary() {
	        return "%s | %s | %s | rating=%.1f | active=%s".formatted(sellerId, name, email, rating, active);
	    }
	}

	/* =========================
	   Catalog
	   - Holds products for a seller
	   - Category filters & bulk ops
	   ========================= */
	class Catalog {
	    private final String catalogId;
	    private final Seller owner;
	    private final List<Product> products = new ArrayList<>();
	    private final Set<Category> categoryFilters = new HashSet<>();
	    private boolean allowAllCategories = true;

	    // Additional state
	    private Date lastUpdated = new Date();

	    public Catalog(Seller owner) {
	        this.owner = Objects.requireNonNull(owner);
	        this.catalogId = "CAT-" + owner.getSellerId();
	    }

	    // --- Core operations ---
	    public void addProduct(Product p) {
	        if (!allowAllCategories && !categoryFilters.contains(p.getCategory())) {
	            throw new IllegalArgumentException("Category not allowed by catalog filter");
	        }
	        products.add(p);
	        touch();
	    }
	    public boolean removeProductBySku(String sku) {
	        boolean removed = products.removeIf(p -> p.getSku().equals(sku));
	        if (removed) touch();
	        return removed;
	    }
	    public List<Product> listByCategory(Category c) {
	        return products.stream().filter(p -> p.getCategory() == c).collect(Collectors.toList());
	    }
	    public List<Product> getAllProducts() {
	        return Collections.unmodifiableList(products);
	    }

	    // --- Filters ---
	    public void setAllowedCategories(Set<Category> allowed) {
	        allowAllCategories = false;
	        categoryFilters.clear();
	        categoryFilters.addAll(allowed);
	        touch();
	    }
	    public void allowAllCategories() {
	        allowAllCategories = true;
	        categoryFilters.clear();
	        touch();
	    }

	    // --- Bulk Ops ---
	    public void bulkUpdatePricePercent(double percentDelta) {
	        for (Product p : products) {
	            double np = p.getBasePrice() * (1.0 + percentDelta / 100.0);
	            p.updatePrice(Math.max(1.0, np));
	        }
	        touch();
	    }
	    public void bulkAdjustStockAll(int delta) {
	        for (Product p : products) {
	            try { p.adjustStock(delta); } catch (Exception ignored) { /* keep going */ }
	        }
	        touch();
	    }

	    // --- Utility ---
	    public String getCatalogId() { return catalogId; }
	    public Seller getOwner() { return owner; }
	    public Date getLastUpdated() { return lastUpdated; }
	    private void touch() { lastUpdated = new Date(); }

	    public void printCategoryWisePriceList() {
	        Map<Category, List<Product>> grouped = products.stream()
	                .collect(Collectors.groupingBy(Product::getCategory, TreeMap::new, Collectors.toList()));
	        System.out.println("=== Category-wise Price List (Catalog " + catalogId + ") ===");
	        for (var entry : grouped.entrySet()) {
	            System.out.println("[" + entry.getKey() + "]");
	            entry.getValue().forEach(p -> System.out.println("  " + p.summaryLine()));
	        }
	    }
	}

	/* =========================
	   MarketplaceService
	   - Onboarding, listing, pricing, search (overloaded)
	   ========================= */
	class MarketplaceService {
	    private final String name;
	    private final Map<String, Seller> sellers = new HashMap<>();
	    private final Map<String, Product> listings = new HashMap<>();

	    // Pricing configuration (static + instance)
	    public static final double DEFAULT_GST_APPAREL = 0.05;
	    public static final double DEFAULT_GST_ELECTRONICS = 0.18;
	    private boolean allowPublishWithZeroStock = false;

	    public MarketplaceService(String name) {
	        this.name = Objects.requireNonNull(name);
	    }

	    // --- Onboarding ---
	    public Seller onboardSeller(String sellerId, String name, String email, double rating) {
	        if (sellers.containsKey(sellerId)) throw new IllegalArgumentException("Seller exists: " + sellerId);
	        Seller s = new Seller(sellerId, name, email, rating);
	        sellers.put(sellerId, s);
	        return s;
	    }

	    // --- Listing/Publishing ---
	    public String publishProduct(String sellerId, String sku) {
	        Seller s = requireSeller(sellerId);
	        Product p = s.getCatalog().getAllProducts().stream()
	                .filter(prod -> prod.getSku().equals(sku))
	                .findFirst().orElseThrow(() -> new NoSuchElementException("SKU not in seller catalog"));
	        if (!allowPublishWithZeroStock && p.getStock() <= 0) {
	            return "Cannot publish " + sku + ": zero stock";
	        }
	        String msg = p.publish();
	        if (p.isPublished()) listings.put(p.getSku(), p);
	        return msg;
	    }
	    public void unpublishSku(String sku) {
	        Product p = listings.remove(sku);
	        if (p != null) p.setPublished(false);
	    }

	    // --- Pricing & Stock controls (encapsulated through service) ---
	    public void updateSkuPrice(String sku, double newPrice) {
	        Product p = findSkuOrThrow(sku);
	        p.updatePrice(newPrice);
	    }
	    public void adjustSkuStock(String sku, int delta) {
	        Product p = findSkuOrThrow(sku);
	        p.adjustStock(delta);
	    }
	    public void applySkuDiscount(String sku, double percent) {
	        Product p = findSkuOrThrow(sku);
	        p.applyDiscountPercent(percent);
	    }

	    // --- Search (Method Overloading) ---
	    public List<Product> search(String titleContains) {
	        String needle = titleContains.toLowerCase();
	        return listings.values().stream()
	                .filter(Product::isPublished)
	                .filter(p -> p.getTitle().toLowerCase().contains(needle))
	                .sorted(Comparator.comparing(Product::getTitle))
	                .collect(Collectors.toList());
	    }
	    public List<Product> search(Category category) {
	        return listings.values().stream()
	                .filter(Product::isPublished)
	                .filter(p -> p.getCategory() == category)
	                .sorted(Comparator.comparing(Product::getTitle))
	                .collect(Collectors.toList());
	    }
	    public List<Product> search(double minPrice, double maxPrice) {
	        return listings.values().stream()
	                .filter(Product::isPublished)
	                .filter(p -> {
	                    double fp = p.finalPrice();
	                    return fp >= minPrice && fp <= maxPrice;
	                })
	                .sorted(Comparator.comparing(Product::finalPrice))
	                .collect(Collectors.toList());
	    }

	    // --- Polymorphism demo: compute cart total from List<Product> ---
	    public double computeCartTotal(List<Product> cart) {
	        return cart.stream().mapToDouble(Product::finalPrice).sum();
	    }

	    // --- Helpers ---
	    private Seller requireSeller(String sellerId) {
	        Seller s = sellers.get(sellerId);
	        if (s == null) throw new NoSuchElementException("Unknown seller: " + sellerId);
	        return s;
	    }
	    private Product findSkuOrThrow(String sku) {
	        Product p = listings.get(sku);
	        if (p == null) throw new NoSuchElementException("Unknown/Unpublished SKU: " + sku);
	        return p;
	    }

	    // --- Info ---
	    public void printAllListings() {
	        System.out.println("=== Listings on " + name + " ===");
	        listings.values().stream()
	                .filter(Product::isPublished)
	                .sorted(Comparator.comparing(Product::getTitle))
	                .forEach(p -> System.out.println(p.summaryLine()));
	    }
	}

	/* =========================
	   Main Application
	   ========================= */
	public class MarketPlaceService {
	    public static void main(String[] args) {
	        MarketplaceService svc = new MarketplaceService("NeoMart");

	        // 1) Onboard sellers
	        Seller s1 = svc.onboardSeller("S1001", "Arya Fashions", "arya@shop.com", 4.6);
	        Seller s2 = svc.onboardSeller("S1002", "TechBuddy", "support@techbuddy.in", 4.8);

	        // 2) Create catalogs with optional category filters
	        // Example: Arya only sells apparel
	        s1.getCatalog().setAllowedCategories(Set.of(Category.APPAREL));

	        // 3) Add products
	        Product tshirt = new ApparelProduct(
	                "SKU-TEE-01", "Graphic Tee", 499.0, 25, "M", "Cotton", "Black", true);
	        Product jeans = new ApparelProduct(
	                "SKU-JNS-11", "Slim Fit Jeans", 1299.0, 10, "32", "Denim", "Blue", false);

	        s1.getCatalog().addProduct(tshirt);
	        s1.getCatalog().addProduct(jeans);

	        Product phone = new ElectronicProduct(
	                "SKU-PHN-55", "Smartphone ZX", 19999.0, 15, 12, true, "Zeta", "ZX-5");
	        Product earbuds = new ElectronicProduct(
	                "SKU-EB-07", "Wireless Earbuds Pro", 3499.0, 40, 6, false, "Soundly", "S-Pro");

	        s2.getCatalog().addProduct(phone);
	        s2.getCatalog().addProduct(earbuds);

	        // 4) Publish listings
	        System.out.println(svc.publishProduct(s1.getSellerId(), "SKU-TEE-01"));
	        System.out.println(svc.publishProduct(s1.getSellerId(), "SKU-JNS-11"));
	        System.out.println(svc.publishProduct(s2.getSellerId(), "SKU-PHN-55"));
	        System.out.println(svc.publishProduct(s2.getSellerId(), "SKU-EB-07"));
	        System.out.println();

	        // 5) Update stock/price (encapsulation via service)
	        svc.adjustSkuStock("SKU-JNS-11", -2);      // 2 jeans sold offline
	        svc.updateSkuPrice("SKU-PHN-55", 18999.0); // price drop
	        svc.applySkuDiscount("SKU-TEE-01", 10.0);  // promo

	        // 6) See all listings
	        svc.printAllListings();
	        System.out.println();

	        // 7) Searches (method overloading)
	        System.out.println("--- Search: title contains 'pro' ---");
	        svc.search("pro").forEach(p -> System.out.println("  " + p.summaryLine()));

	        System.out.println("\n--- Search: Category ELECTRONICS ---");
	        svc.search(Category.ELECTRONICS).forEach(p -> System.out.println("  " + p.summaryLine()));

	        System.out.println("\n--- Search: Price range Rs 1,000 to Rs 5,000 (final price) ---");
	        svc.search(1000, 5000).forEach(p -> System.out.println("  " + p.summaryLine()));

	        // 8) Category-wise price lists (per catalog)
	        System.out.println();
	        s1.getCatalog().printCategoryWisePriceList();
	        s2.getCatalog().printCategoryWisePriceList();

	        // 9) Bulk operations example
	        System.out.println("\n>>> Bulk: Arya increases prices by 5% and adds +3 stock to all");
	        s1.getCatalog().bulkUpdatePricePercent(5.0);
	        s1.getCatalog().bulkAdjustStockAll(3);
	        s1.getCatalog().printCategoryWisePriceList();

	        // 10) Polymorphism: cart total from List<Product>
	        System.out.println("\n--- Cart Total (polymorphism over Product.finalPrice) ---");
	        List<Product> cart = new ArrayList<>();
	        cart.add(tshirt);  // Apparel
	        cart.add(phone);   // Electronics
	        cart.add(earbuds); // Electronics
	        double total = svc.computeCartTotal(cart);
	        System.out.printf("Cart total (Rs): %.2f%n", total);
	    }
	}

