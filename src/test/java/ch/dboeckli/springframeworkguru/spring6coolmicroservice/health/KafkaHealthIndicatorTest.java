package ch.dboeckli.springframeworkguru.spring6coolmicroservice.health;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.DescribeClusterResult;
import org.apache.kafka.clients.admin.GroupListing;
import org.apache.kafka.clients.admin.ListGroupsOptions;
import org.apache.kafka.clients.admin.ListGroupsResult;
import org.apache.kafka.clients.admin.ListTopicsResult;
import org.apache.kafka.clients.admin.TopicListing;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.Node;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class KafkaHealthIndicatorTest {

    private static final String BOOTSTRAP_SERVERS = "localhost:29092";

    @Test
    void reportsUpOnConsecutiveChecks() {
        AdminClient adminClient = mockAdminClient();
        try (MockedStatic<AdminClient> adminClientStatic = mockStatic(AdminClient.class)) {
            adminClientStatic.when(() -> AdminClient.create(ArgumentMatchers.<Map<String, Object>>any()))
                .thenReturn(adminClient);

            KafkaHealthIndicator indicator = newIndicator(successfulTemplate());

            try {
                assertThat(indicator.health().getStatus()).isEqualTo(Status.UP);
                assertThat(indicator.health().getStatus()).isEqualTo(Status.UP);
                adminClientStatic.verify(() -> AdminClient.create(ArgumentMatchers.<Map<String, Object>>any()));
            }
            finally {
                indicator.shutdown();
            }
        }
    }

    @Test
    void reportsDownWhenKafkaClientThrows() {
        AdminClient adminClient = mock(AdminClient.class);
        try (MockedStatic<AdminClient> adminClientStatic = mockStatic(AdminClient.class)) {
            adminClientStatic.when(() -> AdminClient.create(ArgumentMatchers.<Map<String, Object>>any()))
                .thenReturn(adminClient);

            KafkaTemplate<String, Object> template = mockTemplate();
            when(template.send(anyString(), any())).thenThrow(new IllegalStateException("kafka down"));

            Health health = newIndicator(template).health();

            assertThat(health.getStatus()).isEqualTo(Status.DOWN);
            assertThat(health.getDetails()).containsEntry("kafkaBootstrapServers", BOOTSTRAP_SERVERS);
            assertThat(Thread.currentThread().isInterrupted()).isFalse();
        }
    }

    @Test
    void reinterruptsThreadWhenCheckIsInterrupted() {
        AdminClient adminClient = mock(AdminClient.class);
        try (MockedStatic<AdminClient> adminClientStatic = mockStatic(AdminClient.class)) {
            adminClientStatic.when(() -> AdminClient.create(ArgumentMatchers.<Map<String, Object>>any()))
                .thenReturn(adminClient);

            KafkaTemplate<String, Object> template = mockTemplate();
            when(template.send(anyString(), any())).thenReturn(interruptedFuture());

            try {
                Health health = newIndicator(template).health();

                assertThat(health.getStatus()).isEqualTo(Status.DOWN);
                assertThat(Thread.currentThread().isInterrupted()).isTrue();
            }
            finally {
                Thread.interrupted();
            }
        }
    }

    private KafkaHealthIndicator newIndicator(KafkaTemplate<String, Object> template) {
        return new KafkaHealthIndicator(template, new KafkaAdmin(Map.of("bootstrap.servers", BOOTSTRAP_SERVERS)),
                BOOTSTRAP_SERVERS);
    }

    private static KafkaTemplate<String, Object> successfulTemplate() {
        KafkaTemplate<String, Object> template = mockTemplate();
        SendResult<String, Object> sendResult = mock(SendResult.class);
        when(sendResult.getRecordMetadata())
            .thenReturn(new RecordMetadata(new TopicPartition("health-check", 0), 0L, 0, 0L, 0, 0));
        when(template.send(anyString(), any())).thenReturn(CompletableFuture.completedFuture(sendResult));
        return template;
    }

    private static CompletableFuture<SendResult<String, Object>> interruptedFuture() {
        return new CompletableFuture<>() {
            @Override
            public SendResult<String, Object> get(long timeout, TimeUnit unit) throws InterruptedException {
                throw new InterruptedException("simulated interrupt");
            }
        };
    }

    private static AdminClient mockAdminClient() {
        AdminClient adminClient = mock(AdminClient.class);

        ListGroupsResult groupsResult = mock(ListGroupsResult.class);
        when(groupsResult.all()).thenReturn(KafkaFuture.<Collection<GroupListing>>completedFuture(List.of()));
        when(adminClient.listGroups(any(ListGroupsOptions.class))).thenReturn(groupsResult);

        DescribeClusterResult cluster = mock(DescribeClusterResult.class);
        when(cluster.clusterId()).thenReturn(KafkaFuture.completedFuture("test-cluster"));
        when(cluster.nodes()).thenReturn(KafkaFuture.<Collection<Node>>completedFuture(List.of()));
        when(adminClient.describeCluster(any())).thenReturn(cluster);

        ListTopicsResult topicsResult = mock(ListTopicsResult.class);
        when(topicsResult.listings()).thenReturn(KafkaFuture.<Collection<TopicListing>>completedFuture(List.of()));
        when(adminClient.listTopics()).thenReturn(topicsResult);

        return adminClient;
    }

    @SuppressWarnings("unchecked")
    private static KafkaTemplate<String, Object> mockTemplate() {
        return mock(KafkaTemplate.class);
    }

}
