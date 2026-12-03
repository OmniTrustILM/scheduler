package com.otilm.scheduler.messaging.configuration;

import com.otilm.scheduler.messaging.configuration.MessagingProperties.AadAuth;
import com.otilm.scheduler.messaging.configuration.MessagingProperties.CredentialType;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessagingPropertiesTest {

    // --- RabbitMQ validation ---

    @Test
    void rabbitMq_validWithBrokerUrl() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "exchange", null, null, null);
        assertNotNull(props);
    }

    @Test
    void rabbitMq_validWithHostAndPort() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ, null, "localhost",
                5672, "user", "pass", null, "exchange", null, null, null);
        assertNotNull(props);
    }

    @Test
    void rabbitMq_invalidWithoutBrokerUrlOrHostPort() {
        assertThrows(IllegalArgumentException.class,
                () -> new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ, null, null, null, "user", "pass",
                        null, "exchange", null, null, null));
    }

    @Test
    void rabbitMq_invalidWithoutUsernamePassword() {
        assertThrows(IllegalArgumentException.class,
                () -> new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ, "amqp://localhost:5672", null,
                        null, null, null, null, "exchange", null, null, null));
    }

    // --- ServiceBus validation ---

    @Test
    void serviceBus_validWithSasAuth() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net", null, null, "sasKeyName", "sasKey", null, "exchange", null, null,
                null);
        assertNotNull(props);
    }

    @Test
    void serviceBus_validWithAadAuth() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net", null, null, null, null, null, "exchange", null,
                new AadAuth(null, "tenant", "client", "secret"), null);
        assertNotNull(props);
    }

    @Test
    void serviceBus_invalidWithoutBrokerUrl() {
        assertThrows(IllegalArgumentException.class,
                () -> new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS, null, null, null, "user",
                        "pass", null, "exchange", null, null, null));
    }

    @Test
    void serviceBus_invalidWithoutAnyAuth() {
        assertThrows(IllegalArgumentException.class,
                () -> new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                        "amqps://sb.servicebus.windows.net", null, null, null, null, null, "exchange", null, null,
                        null));
    }

    @Test
    void serviceBus_invalidWithoutAnyAuth_messageNamesCredentialType() {
        AadAuth noAuthentication = new AadAuth(null, null, null, null);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                        "amqps://sb.servicebus.windows.net", null, null, null, null, null, "exchange", null,
                        noAuthentication, null));

        assertTrue(exception.getMessage().contains("BROKER_AZURE_CREDENTIAL_TYPE"), exception.getMessage());
    }

    // --- getEffectiveBrokerUrl ---

    @Test
    void getEffectiveBrokerUrl_returnsBrokerUrlWhenSet() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://myhost:9999", null, null, "user", "pass", null, "exchange", null, null, null);
        assertEquals("amqp://myhost:9999", props.getEffectiveBrokerUrl());
    }

    @Test
    void getEffectiveBrokerUrl_constructsFromHostAndPort() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ, null, "myhost",
                5672, "user", "pass", null, "exchange", null, null, null);
        assertEquals("amqp://myhost:5672", props.getEffectiveBrokerUrl());
    }

    // --- producerDestination ---

    @Test
    void producerDestination_serviceBus_returnsExchange() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.SERVICEBUS,
                "amqps://sb.servicebus.windows.net", null, null, "user", "pass", null, "myExchange", null, null, null);
        assertEquals("myExchange", props.producerDestination());
    }

    @Test
    void producerDestination_rabbitMq_returnsExchangePath() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "myExchange",
                new MessagingProperties.RoutingKey("myKey"), null, null);
        assertEquals("/exchanges/myExchange/myKey", props.producerDestination());
    }

    @Test
    void producerDestination_rabbitMq_nullRoutingKey_returnsExchangePathWithEmptyKey() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "myExchange", null, null, null);
        assertEquals("/exchanges/myExchange/", props.producerDestination());
    }

    @Test
    void producerDestination_rabbitMq_nullSchedulerKey_returnsExchangePathWithEmptyKey() {
        MessagingProperties props = new MessagingProperties(MessagingProperties.BrokerType.RABBITMQ,
                "amqp://localhost:5672", null, null, "user", "pass", null, "myExchange",
                new MessagingProperties.RoutingKey(null), null, null);
        assertEquals("/exchanges/myExchange/", props.producerDestination());
    }

    // --- AadAuth.isEnabled ---

    @Test
    void aadAuth_isEnabled_allFieldsPresent() {
        AadAuth auth = new AadAuth(null, "tenant", "client", "secret");
        assertTrue(auth.isEnabled());
    }

    @Test
    void aadAuth_isEnabled_missingTenantId() {
        AadAuth auth = new AadAuth(null, null, "client", "secret");
        assertFalse(auth.isEnabled());
    }

    @Test
    void aadAuth_isEnabled_missingClientId() {
        AadAuth auth = new AadAuth(null, "tenant", null, "secret");
        assertFalse(auth.isEnabled());
    }

    @Test
    void aadAuth_isEnabled_missingClientSecret() {
        AadAuth auth = new AadAuth(null, "tenant", "client", null);
        assertFalse(auth.isEnabled());
    }

    @Test
    void aadAuth_isEnabled_blankField() {
        AadAuth auth = new AadAuth(null, "tenant", "", "secret");
        assertFalse(auth.isEnabled());
    }

    @ParameterizedTest
    @EnumSource(value = CredentialType.class, names = {"WORKLOAD_IDENTITY", "MANAGED_IDENTITY"})
    void aadAuth_isEnabled_secretlessTypeWithoutTenantClientOrSecret(CredentialType secretlessType) {
        AadAuth auth = new AadAuth(secretlessType, null, null, null);
        assertTrue(auth.isEnabled());
    }

    // --- AadAuth binding ---

    @Test
    void aadAuth_binding_defaultsToClientSecretWhenTypeIsUnset() {
        AadAuth auth = bindAadAuth(
                Map.of("credential-type", "", "tenant-id", "tenant", "client-id", "client", "client-secret", "secret"));

        assertEquals(CredentialType.CLIENT_SECRET, auth.credentialType());
        assertTrue(auth.isEnabled());
    }

    @Test
    void aadAuth_binding_staysDisabledWithoutSecretWhenTypeIsUnset() {
        AadAuth auth = bindAadAuth(Map.of("credential-type", "", "tenant-id", "tenant", "client-id", "client"));

        assertFalse(auth.isEnabled());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "client-secret, CLIENT_SECRET",
            "workload-identity, WORKLOAD_IDENTITY",
            "managed-identity, MANAGED_IDENTITY"})
    void aadAuth_binding_kebabCaseCredentialType(String configuredValue, CredentialType expectedType) {
        AadAuth auth = bindAadAuth(Map.of("credential-type", configuredValue));

        assertEquals(expectedType, auth.credentialType());
    }

    @Test
    void aadAuth_binding_selectedTypeWinsOverLeftoverClientSecret() {
        AadAuth auth = bindAadAuth(Map
                .of("credential-type", "workload-identity", "tenant-id", "tenant", "client-id", "client",
                        "client-secret", "secret"));

        assertEquals(CredentialType.WORKLOAD_IDENTITY, auth.credentialType());
    }

    // --- Pool defaults ---

    @Test
    void pool_nullValuesGetDefaults() {
        MessagingProperties.Pool pool = new MessagingProperties.Pool(null, null, null, null, null);
        assertEquals(1, pool.maxConnections());
        assertEquals(30000, pool.connectionIdleTimeout());
        assertEquals(60000, pool.connectionCheckInterval());
        assertEquals(500, pool.maxSessionsPerConnection());
        assertTrue(pool.useAnonymousProducers());
    }

    @Test
    void pool_zeroMaxConnectionsGetsDefault() {
        MessagingProperties.Pool pool = new MessagingProperties.Pool(0, null, null, 0, null);
        assertEquals(1, pool.maxConnections());
        assertEquals(500, pool.maxSessionsPerConnection());
    }

    @Test
    void pool_explicitValuesPreserved() {
        MessagingProperties.Pool pool = new MessagingProperties.Pool(5, 10000, 20000, 100, false);
        assertEquals(5, pool.maxConnections());
        assertEquals(10000, pool.connectionIdleTimeout());
        assertEquals(20000, pool.connectionCheckInterval());
        assertEquals(100, pool.maxSessionsPerConnection());
        assertFalse(pool.useAnonymousProducers());
    }

    private static AadAuth bindAadAuth(Map<String, String> aadAuthProperties) {
        MapConfigurationPropertySource source = new MapConfigurationPropertySource();
        aadAuthProperties.forEach((name, value) -> source.put("spring.messaging.aad-auth." + name, value));
        return new Binder(source).bind("spring.messaging.aad-auth", AadAuth.class).get();
    }
}
