package com.ielts.backend.service.conversation.lock;

import com.ielts.backend.service.conversation.ticket.InMemoryWsTicketStore;
import com.ielts.backend.service.conversation.ticket.RedisWsTicketStore;
import com.ielts.backend.service.conversation.ticket.WsTicketStore;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ConversationLockWiringTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    InMemoryVoiceSessionLockManager.class,
                    RedisVoiceSessionLockManager.class,
                    InMemoryWsTicketStore.class,
                    RedisWsTicketStore.class
            );

    @Test
    void defaultsToInMemoryBeansWhenModeUnsetOrMemory() {
        contextRunner.run(ctx -> {
            assertThat(ctx).hasSingleBean(VoiceSessionLockManager.class);
            assertThat(ctx.getBean(VoiceSessionLockManager.class)).isInstanceOf(InMemoryVoiceSessionLockManager.class);
            assertThat(ctx).hasSingleBean(WsTicketStore.class);
            assertThat(ctx.getBean(WsTicketStore.class)).isInstanceOf(InMemoryWsTicketStore.class);
        });

        contextRunner.withPropertyValues("app.conversation.lock.mode=memory").run(ctx -> {
            assertThat(ctx.getBean(VoiceSessionLockManager.class)).isInstanceOf(InMemoryVoiceSessionLockManager.class);
            assertThat(ctx.getBean(WsTicketStore.class)).isInstanceOf(InMemoryWsTicketStore.class);
        });
    }

    @Test
    void activatesRedisBeansWhenModeIsRedis() {
        contextRunner
                .withBean(StringRedisTemplate.class, () -> mock(StringRedisTemplate.class))
                .withPropertyValues("app.conversation.lock.mode=redis")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(VoiceSessionLockManager.class);
                    assertThat(ctx.getBean(VoiceSessionLockManager.class)).isInstanceOf(RedisVoiceSessionLockManager.class);
                    assertThat(ctx).hasSingleBean(WsTicketStore.class);
                    assertThat(ctx.getBean(WsTicketStore.class)).isInstanceOf(RedisWsTicketStore.class);
                });
    }
}
