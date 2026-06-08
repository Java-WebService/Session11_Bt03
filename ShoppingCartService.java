package com.example.shoppingcart;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ShoppingCartService {

    private final ProductRepository productRepository;
    private final CartRepository cartRepository;

    public ShoppingCartService(ProductRepository productRepository, CartRepository cartRepository) {
        this.productRepository = productRepository;
        this.cartRepository = cartRepository;
    }

    public ShoppingCart addProductToCart(String userId, String productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        if (product.getStockQuantity() < quantity) {
            throw new IllegalArgumentException("Not enough stock available");
        }

        ShoppingCart cart = cartRepository.findByUserId(userId)
                .orElseGet(() -> {
                    ShoppingCart newCart = new ShoppingCart(userId);
                    return cartRepository.save(newCart);
                });

        Optional<CartItem> existingItem = cart.getItems().stream()
                .filter(item -> item.getProductId().equals(productId))
                .findFirst();

        if (existingItem.isPresent()) {
            int newQuantity = existingItem.get().getQuantity() + quantity;
            if (product.getStockQuantity() < newQuantity) {
                throw new IllegalArgumentException("Not enough stock available for total quantity");
            }
            existingItem.get().setQuantity(newQuantity);
            existingItem.get().setPriceAtCurrentTime(product.getPrice());
        } else {
            cart.getItems().add(new CartItem(productId, quantity, product.getPrice()));
        }

        return cartRepository.save(cart);
    }

    public ShoppingCart updateProductQuantity(String userId, String productId, int newQuantity) {
        if (newQuantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }

        ShoppingCart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Cart not found"));

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        if (product.getStockQuantity() < newQuantity) {
            throw new IllegalArgumentException("Not enough stock available");
        }

        CartItem item = cart.getItems().stream()
                .filter(i -> i.getProductId().equals(productId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Product not in cart"));

        item.setQuantity(newQuantity);
        item.setPriceAtCurrentTime(product.getPrice());

        return cartRepository.save(cart);
    }

    public ShoppingCart removeProductFromCart(String userId, String productId) {
        ShoppingCart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Cart not found"));

        boolean removed = cart.getItems().removeIf(item -> item.getProductId().equals(productId));
        if (!removed) {
            throw new IllegalArgumentException("Product not in cart");
        }

        return cartRepository.save(cart);
    }

    // Các class Domain Entity & Interface Repositories
    public static class Product {
        private String id;
        private int stockQuantity;
        private double price;

        public Product(String id, int stockQuantity, double price) {
            this.id = id;
            this.stockQuantity = stockQuantity;
            this.price = price;
        }
        public String getId() { return id; }
        public int getStockQuantity() { return stockQuantity; }
        public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }
        public double getPrice() { return price; }
        public void setPrice(double price) { this.price = price; }
    }

    public static class CartItem {
        private String productId;
        private int quantity;
        private double priceAtCurrentTime;

        public CartItem(String productId, int quantity, double priceAtCurrentTime) {
            this.productId = productId;
            this.quantity = quantity;
            this.priceAtCurrentTime = priceAtCurrentTime;
        }
        public String getProductId() { return productId; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
        public double getPriceAtCurrentTime() { return priceAtCurrentTime; }
        public void setPriceAtCurrentTime(double price) { this.priceAtCurrentTime = price; }
    }

    public static class ShoppingCart {
        private String userId;
        private List<CartItem> items = new ArrayList<>();

        public ShoppingCart(String userId) { this.userId = userId; }
        public String getUserId() { return userId; }
        public List<CartItem> getItems() { return items; }
    }

    public interface ProductRepository {
        Optional<Product> findById(String id);
    }

    public interface CartRepository {
        Optional<ShoppingCart> findByUserId(String userId);
        ShoppingCart save(ShoppingCart cart);
    }
}