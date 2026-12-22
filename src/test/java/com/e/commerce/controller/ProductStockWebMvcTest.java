package com.e.commerce.controller;

import com.e.commerce.config.SecurityConfig;
import com.e.commerce.entity.Product;
import com.e.commerce.entity.Stock;
import com.e.commerce.enums.Role;
import com.e.commerce.repository.CategoryRepository;
import com.e.commerce.repository.ProductRepository;
import com.e.commerce.repository.StockRepository;
import com.e.commerce.repository.UserRepository;
import com.e.commerce.security.AuthenticatedUser;
import com.e.commerce.service.JwtService;
import com.e.commerce.service.ProductService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({SecurityConfig.class, ProductService.class})
class ProductStockWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductRepository productRepository;

    @MockitoBean
    private CategoryRepository categoryRepository;

    @MockitoBean
    private StockRepository stockRepository;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void adminReplenishesStock() throws Exception {
        UUID productId = UUID.randomUUID();
        Stock stock = Stock.criar(new Product(), 5);
        stock.reservar(2);
        when(stockRepository.findByProductIdForUpdate(productId)).thenReturn(Optional.of(stock));

        mockMvc.perform(post("/api/v1/products/{id}/stock", productId)
                        .with(authentication(userAuthentication(Role.ADMIN)))
                        .contentType("application/json")
                        .content("{\"quantity\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(15))
                .andExpect(jsonPath("$.reservedQuantity").value(2))
                .andExpect(jsonPath("$.availableQuantity").value(13));
    }

    @Test
    void anonymousCannotReplenishStock() throws Exception {
        mockMvc.perform(post("/api/v1/products/{id}/stock", UUID.randomUUID())
                        .contentType("application/json")
                        .content("{\"quantity\":10}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(stockRepository);
    }

    @Test
    void invalidTokenCannotReplenishStock() throws Exception {
        mockMvc.perform(post("/api/v1/products/{id}/stock", UUID.randomUUID())
                        .header("Authorization", "Bearer invalid")
                        .contentType("application/json")
                        .content("{\"quantity\":10}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(stockRepository);
    }

    @Test
    void customerCannotReplenishStock() throws Exception {
        mockMvc.perform(post("/api/v1/products/{id}/stock", UUID.randomUUID())
                        .with(authentication(userAuthentication(Role.USER)))
                        .contentType("application/json")
                        .content("{\"quantity\":10}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(stockRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", "{\"quantity\":null}", "{\"quantity\":0}", "{\"quantity\":-1}",
            "{\"quantity\":\"abc\"}", "{\"quantity\":2147483648}", "{\"quantity\":1.9}"
    })
    void invalidQuantityIsBadRequest(String body) throws Exception {
        mockMvc.perform(post("/api/v1/products/{id}/stock", UUID.randomUUID())
                        .with(authentication(userAuthentication(Role.ADMIN)))
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(stockRepository);
    }

    @Test
    void quantityThatOverflowsStockIsBadRequest() throws Exception {
        UUID productId = UUID.randomUUID();
        Stock stock = Stock.criar(new Product(), 1);
        when(stockRepository.findByProductIdForUpdate(productId)).thenReturn(Optional.of(stock));

        mockMvc.perform(post("/api/v1/products/{id}/stock", productId)
                        .with(authentication(userAuthentication(Role.ADMIN)))
                        .contentType("application/json")
                        .content("{\"quantity\":2147483647}"))
                .andExpect(status().isBadRequest());

        assertEquals(1, stock.getTotalQuantity());
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        UUID productId = UUID.randomUUID();
        when(stockRepository.findByProductIdForUpdate(productId)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/v1/products/{id}/stock", productId)
                        .with(authentication(userAuthentication(Role.ADMIN)))
                        .contentType("application/json")
                        .content("{\"quantity\":10}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void catalogPageSizeIsCappedAtOneHundred() throws Exception {
        when(productRepository.findAll(any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<Product>(List.of(), invocation.getArgument(0), 0));

        mockMvc.perform(get("/api/v1/products?size=1000"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findAll(pageable.capture());
        assertEquals(100, pageable.getValue().getPageSize());
    }

    private UsernamePasswordAuthenticationToken userAuthentication(Role role) {
        AuthenticatedUser principal = new AuthenticatedUser(UUID.randomUUID(), "user@example.com", role);
        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))
        );
    }
}
