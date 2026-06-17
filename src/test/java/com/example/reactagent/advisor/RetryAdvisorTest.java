package com.example.reactagent.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RetryAdvisor 的单元测试。
 */
class RetryAdvisorTest {

    private final RetryAdvisor advisor = new RetryAdvisor();

    @Test
    void shouldHaveOrder() {
        assertThat(advisor.getOrder()).isLessThan(Ordered.LOWEST_PRECEDENCE);
    }

    @Test
    void shouldHaveName() {
        assertThat(advisor.getName()).isEqualTo("RetryAdvisor");
    }
}
