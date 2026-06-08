package com.example.shoppingcart;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ShoppingCartServiceTest {

    private ShoppingCartService.ProductRepository productRepository;
    private ShoppingCartService.CartRepository cartRepository;
    private ShoppingCartService shoppingCartService;

    @BeforeEach
    void setUp() {
        productRepository = mock(ShoppingCartService.ProductRepository.class);
        cartRepository = mock(ShoppingCartService.CartRepository.class);
        shoppingCartService = new ShoppingCartService(productRepository, cartRepository);
    }

    @Test
    @DisplayName("1. Happy Path - Thêm sản phẩm mới vào giỏ hàng thành công")
    void testAddProductToCartSuccess() {
        ShoppingCartService.Product product = new ShoppingCartService.Product("PROD_01", 10, 150000.0);
        ShoppingCartService.ShoppingCart cart = new ShoppingCartService.ShoppingCart("USER_01");

        when(productRepository.findById("PROD_01")).thenReturn(Optional.of(product));
        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(ShoppingCartService.ShoppingCart.class))).敵nReturn(cart);

        shoppingCartService.addProductToCart("USER_01", "PROD_01", 3);

        ArgumentCaptor<ShoppingCartService.ShoppingCart> cartCaptor = ArgumentCaptor.forClass(ShoppingCartService.ShoppingCart.class);
        verify(cartRepository, times(1)).save(cartCaptor.capture());

        ShoppingCartService.ShoppingCart savedCart = cartCaptor.getValue();
        assertThat(savedCart.getItems()).hasSize(1);
        assertThat(savedCart.getItems().get(0).getProductId()).isEqualTo("PROD_01");
        assertThat(savedCart.getItems().get(0).getQuantity()).isEqualTo(3);
        assertThat(savedCart.getItems().get(0).getPriceAtCurrentTime()).isEqualTo(150000.0);
    }

    @Test
    @DisplayName("2. Unhappy Path - Thêm sản phẩm với số lượng không hợp lệ (<= 0)")
    void testAddProductWithInvalidQuantity() {
        assertThatThrownBy(() -> shoppingCartService.addProductToCart("USER_01", "PROD_01", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Quantity must be positive");

        verify(cartRepository, never()).save(any());
    }

    @Test
    @DisplayName("3. Unhappy Path - Thêm sản phẩm vượt quá số lượng tồn kho hiện tại")
    void testAddProductExceedingStock() {
        ShoppingCartService.Product product = new ShoppingCartService.Product("PROD_01", 2, 150000.0);
        when(productRepository.findById("PROD_01")).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> shoppingCartService.addProductToCart("USER_01", "PROD_01", 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Not enough stock available");

        verify(cartRepository, never()).save(any());
    }

    @Test
    @DisplayName("4. Happy Path - Cập nhật số lượng sản phẩm hợp lệ và kiểm tra cập nhật giá mới")
    void testUpdateProductQuantitySuccess() {
        ShoppingCartService.Product product = new ShoppingCartService.Product("PROD_01", 10, 180000.0);
        ShoppingCartService.ShoppingCart cart = new ShoppingCartService.ShoppingCart("USER_01");
        cart.getItems().add(new ShoppingCartService.CartItem("PROD_01", 2, 150000.0));

        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(cart));
        when(productRepository.findById("PROD_01")).thenReturn(Optional.of(product));
        when(cartRepository.save(any(ShoppingCartService.ShoppingCart.class))).thenReturn(cart);

        shoppingCartService.updateProductQuantity("USER_01", "PROD_01", 5);

        ArgumentCaptor<ShoppingCartService.ShoppingCart> cartCaptor = ArgumentCaptor.forClass(ShoppingCartService.ShoppingCart.class);
        verify(cartRepository, times(1)).save(cartCaptor.capture());

        ShoppingCartService.ShoppingCart savedCart = cartCaptor.getValue();
        assertThat(savedCart.getItems().get(0).getQuantity()).isEqualTo(5);
        assertThat(savedCart.getItems().get(0).getPriceAtCurrentTime()).isEqualTo(180000.0);
    }

    @Test
    @DisplayName("5. Kịch bản phức tạp - Người dùng khác mua làm giảm kho khiến cập nhật thất bại")
    void testUpdateQuantityFailedDueToRaceCondition() {
        ShoppingCartService.Product productUpdatedByUserB = new ShoppingCartService.Product("PROD_X", 4, 100000.0);
        ShoppingCartService.ShoppingCart cartUserA = new ShoppingCartService.ShoppingCart("USER_A");
        cartUserA.getItems().add(new ShoppingCartService.CartItem("PROD_X", 5, 100000.0));

        when(cartRepository.findByUserId("USER_A")).thenReturn(Optional.of(cartUserA));
        when(productRepository.findById("PROD_X")).thenReturn(Optional.of(productUpdatedByUserB));

        assertThatThrownBy(() -> shoppingCartService.updateProductQuantity("USER_A", "PROD_X", 7))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Not enough stock available");

        verify(cartRepository, never()).save(any());
    }

    @Test
    @DisplayName("6. Đặc biệt - Tự động tạo giỏ hàng mới cho người dùng nếu chưa tồn tại giỏ")
    void testAddProductToNonExistingCartCreatesNewCart() {
        ShoppingCartService.Product product = new ShoppingCartService.Product("PROD_01", 10, 150000.0);
        
        when(productRepository.findById("PROD_01")).thenReturn(Optional.of(product));
        when(cartRepository.findByUserId("USER_NEW")).thenReturn(Optional.empty());
        when(cartRepository.save(any(ShoppingCartService.ShoppingCart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        shoppingCartService.addProductToCart("USER_NEW", "PROD_01", 2);

        verify(cartRepository, times(2)).save(any(ShoppingCartService.ShoppingCart.class));
    }

    @Test
    @DisplayName("7. Happy Path - Xóa thành công một sản phẩm khỏi giỏ hàng")
    void testRemoveProductFromCartSuccess() {
        ShoppingCartService.ShoppingCart cart = new ShoppingCartService.ShoppingCart("USER_01");
        cart.getItems().add(new ShoppingCartService.CartItem("PROD_01", 2, 150000.0));

        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(ShoppingCartService.ShoppingCart.class))).thenReturn(cart);

        shoppingCartService.removeProductFromCart("USER_01", "PROD_01");

        ArgumentCaptor<ShoppingCartService.ShoppingCart> cartCaptor = ArgumentCaptor.forClass(ShoppingCartService.ShoppingCart.class);
        verify(cartRepository, times(1)).save(cartCaptor.capture());

        assertThat(cartCaptor.getValue().getItems()).isEmpty();
    }

    @Test
    @DisplayName("8. Đặc biệt - Xóa sản phẩm khỏi giỏ hàng khi sản phẩm đó đã bị xóa hoàn toàn khỏi hệ thống")
    void testRemoveProductThatIsDeletedFromSystem() {
        ShoppingCartService.ShoppingCart cart = new ShoppingCartService.ShoppingCart("USER_01");
        cart.getItems().add(new ShoppingCartService.CartItem("DELETED_PROD", 1, 50000.0));

        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(ShoppingCartService.ShoppingCart.class))).thenReturn(cart);

        shoppingCartService.removeProductFromCart("USER_01", "DELETED_PROD");

        ArgumentCaptor<ShoppingCartService.ShoppingCart> cartCaptor = ArgumentCaptor.forClass(ShoppingCartService.ShoppingCart.class);
        verify(cartRepository, times(1)).save(cartCaptor.capture());
        assertThat(cartCaptor.getValue().getItems()).isEmpty();
    }

    @Test
    @DisplayName("9. Unhappy Path - Cập nhật số lượng của sản phẩm đã bị xóa hoàn toàn khỏi hệ thống")
    void testUpdateQuantityForDeletedProductThrowsException() {
        ShoppingCartService.ShoppingCart cart = new ShoppingCartService.ShoppingCart("USER_01");
        cart.getItems().add(new ShoppingCartService.CartItem("DELETED_PROD", 1, 50000.0));

        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(cart));
        when(productRepository.findById("DELETED_PROD")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> shoppingCartService.updateProductQuantity("USER_01", "DELETED_PROD", 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Product not found");

        verify(cartRepository, never()).save(any());
    }
}