package com.primeshop;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
@EntityScan(basePackages = "com.primeshop")
public class Application {

    public static void main(String[] args) {
        String activeProfile = System.getProperty("spring.profiles.active", "");
        for (String arg : args) {
            if (arg.startsWith("--spring.profiles.active=")) {
                activeProfile = arg.substring("--spring.profiles.active=".length());
            }
        }

        final String[] activeProfileHolder = {activeProfile};

        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        dotenv.entries().forEach(entry -> {
            String key = entry.getKey();
            String value = entry.getValue();
            if (!"spring.profiles.active".equalsIgnoreCase(key)
                    || activeProfileHolder[0].isBlank()) {
                if (!"test".equalsIgnoreCase(activeProfileHolder[0])
                        || !key.toLowerCase().startsWith("spring.datasource")) {
                    System.setProperty(key, value);
                }
            }

            // Ánh xạ key dạng UPPER_UNDERSCORE sang dot.notation cho Spring System Property
            if ("SPRING_PROFILES_ACTIVE".equalsIgnoreCase(key)) {
                if (activeProfileHolder[0].isBlank()) {
                    activeProfileHolder[0] = value;
                }
                System.setProperty("spring.profiles.active", activeProfileHolder[0]);
            }
            if (!"test".equalsIgnoreCase(activeProfileHolder[0])) {
                if ("DB_URL".equalsIgnoreCase(key)) {
                    System.setProperty("spring.datasource.url", value);
                    System.setProperty("DB_URL", value);
                }
                if ("DB_USERNAME".equalsIgnoreCase(key)) {
                    System.setProperty("spring.datasource.username", value);
                    System.setProperty("DB_USERNAME", value);
                }
                if ("DB_PASSWORD".equalsIgnoreCase(key)) {
                    System.setProperty("spring.datasource.password", value);
                    System.setProperty("DB_PASSWORD", value);
                }
                if ("spring.datasource.url".equalsIgnoreCase(key)) {
                    System.setProperty("DB_URL", value);
                }
                if ("spring.datasource.username".equalsIgnoreCase(key)) {
                    System.setProperty("DB_USERNAME", value);
                }
                if ("spring.datasource.password".equalsIgnoreCase(key)) {
                    System.setProperty("DB_PASSWORD", value);
                }
            }
        });

        activeProfile = activeProfileHolder[0];
        for (String arg : args) {
            if (arg.startsWith("--spring.profiles.active=")) {
                activeProfile = arg.substring("--spring.profiles.active=".length());
                System.setProperty("spring.profiles.active", activeProfile);
            }
        }
        if ("test".equalsIgnoreCase(activeProfile)) {
            System.setProperty("spring.datasource.url",
                    "jdbc:h2:mem:primeshop_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
            System.setProperty("spring.datasource.driver-class-name", "org.h2.Driver");
            System.setProperty("spring.datasource.username", "sa");
            System.setProperty("spring.datasource.password", "");
            System.setProperty("spring.jpa.database-platform", "org.hibernate.dialect.H2Dialect");
        }
        String jwtSecret = System.getProperty("JWT_SECRET");

        if (jwtSecret == null || jwtSecret.isBlank()) {
            if ("prod".equalsIgnoreCase(activeProfile)) {
                throw new IllegalStateException(
                        "JWT_SECRET is required when profile 'prod' is active. Add JWT_SECRET to the environment or .env file.");
            }
            jwtSecret = "local-development-only-secret-change-before-production";
            System.setProperty("JWT_SECRET", jwtSecret);
        }
        System.setProperty("jwt.secret", jwtSecret);

        System.setProperty("jwt.expiration",
                System.getProperty("JWT_EXPIRATION", "86400000"));
        System.setProperty("frontend.url",
                System.getProperty("FRONTEND_URL", "http://localhost:5173"));
        System.setProperty("vnpay.tmn-code",
                System.getProperty("VNPAY_TMN_CODE", "TEST_TMN_CODE"));
        System.setProperty("vnpay.secret-key",
                System.getProperty("VNPAY_SECRET_KEY", "test-vnpay-secret-not-for-production"));
        System.setProperty("vnpay.pay-url",
                System.getProperty("VNPAY_PAY_URL", "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html"));
        System.setProperty("vnpay.return-url",
                System.getProperty("VNPAY_RETURN_URL", "http://localhost:5173/payment-result"));
        System.setProperty("paypal.client-id",
                System.getProperty("PAYPAL_CLIENT_ID", "test-paypal-client-id"));
        System.setProperty("paypal.client-secret",
                System.getProperty("PAYPAL_CLIENT_SECRET", "test-paypal-client-secret"));
        System.setProperty("paypal.base-url",
                System.getProperty("PAYPAL_BASE_URL", "https://api-m.sandbox.paypal.com"));
        System.setProperty("paypal.mode",
                System.getProperty("PAYPAL_MODE", "sandbox"));
        System.setProperty("momo.partnerCode",
                System.getProperty("MOMO_PARTNER_CODE", "TEST"));
        System.setProperty("momo.accessKey",
                System.getProperty("MOMO_ACCESS_KEY", "test-momo-access-key"));
        System.setProperty("momo.secretKey",
                System.getProperty("MOMO_SECRET_KEY", "test-momo-secret-key"));
        System.setProperty("momo.endpoint",
                System.getProperty("MOMO_ENDPOINT", "https://test-payment.momo.vn/v2/gateway/api/create"));
        System.setProperty("momo.returnUrl",
                System.getProperty("MOMO_RETURN_URL", "http://localhost:8080/api/payment/momo/return"));
        System.setProperty("momo.notifyUrl",
                System.getProperty("MOMO_NOTIFY_URL", "http://localhost:8080/api/momo/notify"));

        SpringApplication.run(Application.class, args);
    }
}