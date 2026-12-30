package com.isles.channel.audit;

import com.isles.channel.mapper.ChannelAuditLogMapper;
import com.isles.common.json.JsonSupport;
import com.isles.user.mapper.UserMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuditLogServiceTest {

    @Test
    void countsFailedWritesWithoutBlockingBusinessOperations() {
        ChannelAuditLogMapper mapper = mock(ChannelAuditLogMapper.class);
        when(mapper.insert(any(ChannelAuditLog.class))).thenReturn(1, 0).thenThrow(new IllegalStateException());
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        try {
            AuditLogService service = new AuditLogService(mapper, mock(UserMapper.class), mock(JsonSupport.class), registry);
            for (int i = 0; i < 3; i++) {
                service.record("channel", "actor", "member.join", "MEMBER", "actor");
            }
            assertThat(registry.get("isles.channel.audit.write.failures").counter().count()).isEqualTo(2);
        } finally {
            registry.close();
        }
    }
}
