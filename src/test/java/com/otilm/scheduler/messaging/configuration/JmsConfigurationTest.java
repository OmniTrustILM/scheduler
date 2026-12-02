package com.otilm.scheduler.messaging.configuration;

import jakarta.jms.ConnectionFactory;
import org.apache.qpid.jms.JmsConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.messaginghub.pooled.jms.JmsPoolConnectionFactory;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.support.converter.MappingJackson2MessageConverter;
import org.springframework.jms.support.converter.MessageConverter;
import org.springframework.jms.support.converter.MessageType;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
class JmsConfigurationTest {

    private JmsConfiguration jmsConfiguration;

    @BeforeEach
    void setUp() {
        jmsConfiguration = new JmsConfiguration();
    }

    // --- connectionFactory: RabbitMQ ---

    @Test
    void connectionFactory_rabbitMq_setsUsernameAndPassword() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "myUser", "myPass", null, "exchange", null, null, null);

        ConnectionFactory factory = jmsConfiguration.connectionFactory(props);

        assertInstanceOf(JmsConnectionFactory.class, factory);
        JmsConnectionFactory jmsFactory = (JmsConnectionFactory) factory;
        assertEquals("myUser", jmsFactory.getUsername());
        assertEquals("myPass", jmsFactory.getPassword());
    }

    @Test
    void connectionFactory_rabbitMqWithVhost_addsVhostQueryParam() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", "myVhost", "exchange", null, null, null);

        ConnectionFactory factory = jmsConfiguration.connectionFactory(props);

        JmsConnectionFactory jmsFactory = (JmsConnectionFactory) factory;
        assertTrue(jmsFactory.getRemoteURI().contains("amqp.vhost=vhost%3AmyVhost")
                || jmsFactory.getRemoteURI().contains("amqp.vhost=vhost:myVhost"));
    }

    @Test
    void connectionFactory_rabbitMqWithoutVhost_noQueryParam() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "exchange", null, null, null);

        ConnectionFactory factory = jmsConfiguration.connectionFactory(props);

        JmsConnectionFactory jmsFactory = (JmsConnectionFactory) factory;
        assertFalse(jmsFactory.getRemoteURI().contains("amqp.vhost"));
    }

    @Test
    void connectionFactory_rabbitMq_connectsWithoutFailover() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "exchange", null, null, null);

        JmsConnectionFactory factory = (JmsConnectionFactory) jmsConfiguration.connectionFactory(props);

        assertEquals("amqp://localhost:5672", factory.getRemoteURI());
    }

    // --- connectionFactory: ServiceBus ---

    @Test
    void connectionFactory_serviceBus_connectsThroughBoundedFailover() {
        String shippedVirtualHost = "/";
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net:5671?amqp.idleTimeout=120000", null, null, "sasKeyName", "sasKey",
                shippedVirtualHost, "exchange", null, null, null);

        JmsConnectionFactory factory = (JmsConnectionFactory) jmsConfiguration.connectionFactory(props);

        // Qpid takes the jms.* options off the URL and applies them to the factory
        assertEquals(
                "failover:(amqps://sb.servicebus.windows.net:5671?amqp.idleTimeout=120000)?failover.maxReconnectAttempts=20&failover.startupMaxReconnectAttempts=1&failover.maxReconnectDelay=10000",
                factory.getRemoteURI());
        assertEquals(15000, factory.getSendTimeout());
        assertEquals(15000, factory.getRequestTimeout());
    }

    @Test
    void connectionFactory_serviceBusWithFailoverUrl_keepsItsExplicitBounds() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "failover:(amqps://sb.servicebus.windows.net)?failover.maxReconnectAttempts=-1&jms.sendTimeout=5000",
                null, null, "sasKeyName", "sasKey", null, "exchange", null, null, null);

        JmsConnectionFactory factory = (JmsConnectionFactory) jmsConfiguration.connectionFactory(props);

        assertEquals(
                "failover:(amqps://sb.servicebus.windows.net)?failover.maxReconnectAttempts=-1&failover.startupMaxReconnectAttempts=1&failover.maxReconnectDelay=10000",
                factory.getRemoteURI());
        assertEquals(5000, factory.getSendTimeout());
        assertEquals(15000, factory.getRequestTimeout());
    }

    @Test
    void connectionFactory_serviceBusWithSas_setsUsernameAndPassword() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net", null, null, "sasKeyName", "sasKey", null, "exchange", null, null,
                null);

        ConnectionFactory factory = jmsConfiguration.connectionFactory(props);

        JmsConnectionFactory jmsFactory = (JmsConnectionFactory) factory;
        assertEquals("sasKeyName", jmsFactory.getUsername());
        assertEquals("sasKey", jmsFactory.getPassword());
    }

    @Test
    void connectionFactory_serviceBusWithAad_setsJwtUsername() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net", null, null, null, null, null, "exchange", null,
                new MessagingProperties.AadAuth(null, "tenant", "client", "secret"), null);

        ConnectionFactory factory = jmsConfiguration.connectionFactory(props);

        JmsConnectionFactory jmsFactory = (JmsConnectionFactory) factory;
        assertEquals("$jwt", jmsFactory.getUsername());
    }

    @Test
    void connectionFactory_serviceBusWithManagedIdentityAndNoSas_setsJwtUsername() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net", null, null, null, null, null, "exchange", null,
                new MessagingProperties.AadAuth(MessagingProperties.CredentialType.MANAGED_IDENTITY, null, null, null),
                null);

        JmsConnectionFactory factory = (JmsConnectionFactory) jmsConfiguration.connectionFactory(props);

        assertEquals("$jwt", factory.getUsername());
    }

    @Test
    void connectionFactory_serviceBusClientSecretTypeWithoutSecret_failsNamingSecretVariable() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net", null, null, null, null, null, "exchange", null,
                new MessagingProperties.AadAuth(MessagingProperties.CredentialType.CLIENT_SECRET, "tenant", "client",
                        null),
                null);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> jmsConfiguration.connectionFactory(props));

        assertTrue(exception.getMessage().contains("BROKER_AZURE_CLIENT_SECRET"), exception.getMessage());
    }

    // --- producerConnectionFactory (pool) ---

    @Test
    void producerConnectionFactory_appliesPoolConfig() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "exchange", null, null,
                new MessagingProperties.Pool(3, 15000, 30000, 200, false));
        ConnectionFactory innerFactory = jmsConfiguration.connectionFactory(props);

        JmsPoolConnectionFactory pool = jmsConfiguration.producerConnectionFactory(innerFactory, props);

        try {
            assertEquals(3, pool.getMaxConnections());
            assertEquals(15000, pool.getConnectionIdleTimeout());
            assertEquals(30000, pool.getConnectionCheckInterval());
            assertEquals(200, pool.getMaxSessionsPerConnection());
            assertFalse(pool.isUseAnonymousProducers());
        } finally {
            pool.stop();
        }
    }

    @Test
    void producerConnectionFactory_nullPoolConfig_usesDefaults() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "exchange", null, null, null);
        ConnectionFactory innerFactory = jmsConfiguration.connectionFactory(props);

        JmsPoolConnectionFactory pool = jmsConfiguration.producerConnectionFactory(innerFactory, props);

        try {
            assertEquals(1, pool.getMaxConnections());
            assertEquals(30000, pool.getConnectionIdleTimeout());
            assertEquals(60000, pool.getConnectionCheckInterval());
            assertEquals(500, pool.getMaxSessionsPerConnection());
            assertTrue(pool.isUseAnonymousProducers());
        } finally {
            pool.stop();
        }
    }

    // --- messageConverter ---

    @Test
    void messageConverter_targetTypeIsText() {
        MessageConverter converter = jmsConfiguration.messageConverter();

        MappingJackson2MessageConverter jacksonConverter = assertInstanceOf(MappingJackson2MessageConverter.class,
                converter);
        assertEquals(MessageType.TEXT, ReflectionTestUtils.getField(jacksonConverter, "targetType"));
    }

    // --- jmsTemplate ---

    @Test
    void jmsTemplate_serviceBus_pubSubDomainTrue() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net", null, null, "user", "pass", null, "exchange", null, null, null);
        ConnectionFactory innerFactory = jmsConfiguration.connectionFactory(props);
        JmsPoolConnectionFactory pool = jmsConfiguration.producerConnectionFactory(innerFactory, props);
        MessageConverter converter = jmsConfiguration.messageConverter();

        try {
            JmsTemplate template = jmsConfiguration.jmsTemplate(pool, converter, props);
            assertTrue(template.isPubSubDomain());
        } finally {
            pool.stop();
        }
    }

    @Test
    void jmsTemplate_rabbitMq_pubSubDomainFalse() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "exchange", null, null, null);
        ConnectionFactory innerFactory = jmsConfiguration.connectionFactory(props);
        JmsPoolConnectionFactory pool = jmsConfiguration.producerConnectionFactory(innerFactory, props);
        MessageConverter converter = jmsConfiguration.messageConverter();

        try {
            JmsTemplate template = jmsConfiguration.jmsTemplate(pool, converter, props);
            assertFalse(template.isPubSubDomain());
        } finally {
            pool.stop();
        }
    }
}
