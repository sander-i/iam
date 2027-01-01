// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

//package io.gitee.sandero.iam.infrastructure.config;
//
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.security.config.Customizer;
//import org.springframework.security.config.annotation.web.builders.HttpSecurity;
//import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
//import org.springframework.security.config.annotation.web.configurers.FormLoginConfigurer;
//import org.springframework.security.core.userdetails.User;
//import org.springframework.security.core.userdetails.UserDetailsService;
//import org.springframework.security.provisioning.InMemoryUserDetailsManager;
//import org.springframework.security.web.SecurityFilterChain;
//
//import static org.springframework.security.config.Customizer.withDefaults;
//
///**
// * <p>
// * description
// * </p>
// *
// * @author sander 2024/07/08
// */
////@Component
////@RequiredArgsConstructor
//@Configuration
//@EnableWebSecurity
//public class WebSecurityConfig {
//
//    @Bean
//    public UserDetailsService userDetailsService() {
//        User.UserBuilder users = User.withDefaultPasswordEncoder();
//        InMemoryUserDetailsManager manager = new InMemoryUserDetailsManager();
//        manager.createUser(users.username("user").password("password").roles("USER").build());
//        manager.createUser(users.username("admin").password("password").roles("USER", "ADMIN").build());
//        return manager;
//    }
//
//    @Bean
//    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
//        // 确保对我们的应用程序的任何请求都需要用户进行认证
//        http.authorizeRequests(authorize -> authorize
//                        .requestMatchers("/user/*")
//                        .not().authenticated()
//                        .requestMatchers("/menu/*")
//                        .authenticated()
//                )
//                // 让用户通过基于表单的登录进行认证 配置登录地址
////                .formLogin(httpSecurityFormLoginConfigurer -> httpSecurityFormLoginConfigurer.loginPage("/iam/login"))
//                .formLogin(withDefaults())
//                // 让用户用HTTP基本认证（HTTP Basic authentication）进行认证
//                .httpBasic(withDefaults());
//        return http.build();
//    }
//
////    @Bean
////    @Order(1)
////    public SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
////        http
////                .securityMatcher("/user/**")
////                .authorizeHttpRequests(authorize -> authorize
////                        .anyRequest().hasRole("ADMIN")
////                )
////                .httpBasic(withDefaults());
////        return http.build();
////    }
//
////    @Bean
////    public SecurityFilterChain formLoginFilterChain(HttpSecurity http) throws Exception {
////        http
////                .authorizeHttpRequests(authorize -> authorize
////                        .anyRequest().authenticated()
////                )
////                .formLogin(withDefaults());
////        return http.build();
////    }
//
//}
