package com.oms.auth.config;

import com.oms.auth.entity.Role;
import com.oms.auth.entity.User;
import com.oms.auth.repository.RoleRepository;
import com.oms.auth.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seed(RoleRepository roles, UserRepository users, PasswordEncoder encoder) {
        return args -> {
            Role admin = roles.findByName("ROLE_ADMIN").orElseGet(() -> roles.save(
                    new Role("ROLE_ADMIN", Set.of("ORDER_READ", "ORDER_WRITE",
                            "INVENTORY_READ", "INVENTORY_WRITE", "REPORT_READ", "USER_MANAGE"))));
            roles.findByName("ROLE_OPS").orElseGet(() -> roles.save(
                    new Role("ROLE_OPS", Set.of("ORDER_READ", "ORDER_WRITE",
                            "INVENTORY_READ", "INVENTORY_WRITE", "REPORT_READ"))));
            roles.findByName("ROLE_VIEWER").orElseGet(() -> roles.save(
                    new Role("ROLE_VIEWER", Set.of("ORDER_READ", "INVENTORY_READ", "REPORT_READ"))));

            if (!users.existsByEmail("admin@oms.local")) {
                User u = new User();
                u.setEmail("admin@oms.local");
                u.setFullName("OMS Admin");
                u.setPasswordHash(encoder.encode("admin12345"));
                u.setRoles(Set.of(admin));
                users.save(u);
            }
        };
    }
}
