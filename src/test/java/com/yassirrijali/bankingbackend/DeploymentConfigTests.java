package com.yassirrijali.bankingbackend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Outside the "local" profile nothing may start with a known key or password. */
class DeploymentConfigTests {
    private static final String STRONG = "x".repeat(64);

    @Test
    void refusesToStartWithoutSecrets() {
        assertThatThrownBy(() -> start()).rootCause().hasMessageContaining("APP_");
    }

    @Test
    void refusesAShortSigningKey() {
        assertThatThrownBy(() -> start("--APP_JWT_SECRET=short", "--APP_USER_PASSWORD=u", "--APP_ADMIN_PASSWORD=a"))
                .rootCause().hasMessageContaining("APP_JWT_SECRET must be at least 64");
    }

    @Test
    void startsWithSecretsAndKeepsTheDatabaseConsoleAndDemoDataOff() {
        try (ConfigurableApplicationContext app = start("--APP_JWT_SECRET=" + STRONG, "--APP_USER_PASSWORD=u", "--APP_ADMIN_PASSWORD=a")) {
            assertThat(app.containsBean("h2Console")).isFalse();
            assertThat(app.getBeansOfType(DemoData.class)).isEmpty();
        }
    }

    private static ConfigurableApplicationContext start(String... args) {
        String[] all = new String[args.length + 2];
        System.arraycopy(args, 0, all, 0, args.length);
        all[args.length] = "--server.port=0";
        all[args.length + 1] = "--spring.datasource.url=jdbc:h2:mem:deployment";
        return new SpringApplicationBuilder(BankingbackendApplication.class).run(all);
    }
}
