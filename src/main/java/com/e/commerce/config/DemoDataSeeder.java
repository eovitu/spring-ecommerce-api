package com.e.commerce.config;

import com.e.commerce.entity.Category;
import com.e.commerce.entity.Product;
import com.e.commerce.entity.Stock;
import com.e.commerce.entity.User;
import com.e.commerce.enums.Role;
import com.e.commerce.repository.CategoryRepository;
import com.e.commerce.repository.ProductRepository;
import com.e.commerce.repository.StockRepository;
import com.e.commerce.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

/** Cria a conta pública e o catálogo da demonstração. Rodar de novo não duplica nada. */
@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private static final int INITIAL_STOCK = 100;

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${demo.user.email}")
    private String email;

    @Value("${demo.user.password}")
    private String password;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.findByEmail(email).isEmpty()) {
            User user = new User();
            user.setName("Visitante");
            user.setEmail(email);
            user.setPassword(passwordEncoder.encode(password));
            user.setRole(Role.USER);
            userRepository.save(user);
        }
        if (productRepository.count() > 0 || categoryRepository.count() > 0) {
            return;
        }
        Category peripherals = category("Periféricos");
        Category audio = category("Áudio");
        product("Teclado mecânico", "Layout ABNT2 com switches táteis", "349.90", peripherals);
        product("Mouse sem fio", "Sensor de 8000 DPI e bateria recarregável", "189.90", peripherals);
        product("Headset", "Microfone removível e conexão USB", "279.90", peripherals, audio);
        product("Caixa de som Bluetooth", "Resistente à água, 12 horas de bateria", "229.90", audio);
    }

    private Category category(String name) {
        Category category = new Category();
        category.setName(name);
        return categoryRepository.save(category);
    }

    private void product(String name, String description, String price, Category... categories) {
        Product product = new Product();
        product.setName(name);
        product.setDescription(description);
        product.setPrice(new BigDecimal(price));
        product.setCategories(Set.of(categories));
        stockRepository.save(Stock.criar(productRepository.save(product), INITIAL_STOCK));
    }
}
