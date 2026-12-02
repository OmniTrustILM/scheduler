package com.otilm.scheduler.messaging.configuration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "spring.messaging")
@Validated
public record MessagingProperties(@NotNull MessagingProperties.BrokerType brokerType, String brokerUrl, String host,
        @Min(1) @Max(65535) Integer port, String username, String password, String virtualHost,
        @NotBlank String exchange, RoutingKey routingKey, @Valid AadAuth aadAuth, Pool pool) {

    /**
     * Validates authentication and connection configuration based on broker type.
     */
    public MessagingProperties {
        if (brokerType == null) {
            throw new IllegalArgumentException("BROKER_TYPE must be configured (RABBITMQ or SERVICEBUS)");
        }
        boolean hasUserAndPassword = StringUtils.isNotBlank(username) && StringUtils.isNotBlank(password);
        boolean hasAadAuth = aadAuth != null && aadAuth.isEnabled();
        boolean hasBrokerUrl = StringUtils.isNotBlank(brokerUrl);
        boolean hasHostAndPort = StringUtils.isNotBlank(host) && port != null;

        switch (brokerType) {
            case RABBITMQ -> {
                if (!hasBrokerUrl && !hasHostAndPort) {
                    throw new IllegalArgumentException(
                            "RabbitMQ requires either BROKER_URL or BROKER_HOST and BROKER_PORT to be configured");
                }
                if (!hasUserAndPassword) {
                    throw new IllegalArgumentException(
                            "RabbitMQ requires BROKER_USERNAME and BROKER_PASSWORD to be configured");
                }
            }
            case SERVICEBUS -> {
                if (!hasBrokerUrl) {
                    throw new IllegalArgumentException("ServiceBus requires BROKER_URL to be configured");
                }
                if (!hasUserAndPassword && !hasAadAuth) {
                    throw new IllegalArgumentException(
                            "ServiceBus requires either BROKER_USERNAME/BROKER_PASSWORD (SAS) "
                                    + "or BROKER_AZURE_TENANT_ID/BROKER_AZURE_CLIENT_ID/BROKER_AZURE_CLIENT_SECRET "
                                    + "or BROKER_AZURE_CREDENTIAL_TYPE (AAD) to be configured");
                }
            }
        }
    }

    /**
     * Returns the effective broker URL for connection. Uses brokerUrl if provided, otherwise constructs from host and
     * port (for RabbitMQ legacy support).
     */
    public String getEffectiveBrokerUrl() {
        if (StringUtils.isNotBlank(brokerUrl)) {
            return brokerUrl;
        }
        // Construct URL from host and port (RabbitMQ legacy support)
        return "amqp://" + host + ":" + port;
    }

    public String producerDestination() {
        if (brokerType == BrokerType.SERVICEBUS) {
            return exchange();
        }

        String schedulerRoutingKey = (routingKey != null) ? StringUtils.trimToEmpty(routingKey.scheduler()) : "";
        return "/exchanges/" + exchange() + "/" + schedulerRoutingKey;
    }

    public record RoutingKey(String scheduler) {
    }

    /**
     * AAD (Entra ID) authentication for ServiceBus. When enabled, the connection authenticates with an OAuth2 token
     * instead of a SAS user and password.
     *
     * @param credentialType the credential tokens are requested with; unset, it is {@code CLIENT_SECRET} when tenant,
     * client and secret are all configured, and AAD authentication is off otherwise
     */
    public record AadAuth(CredentialType credentialType, String tenantId, String clientId, String clientSecret) {
        public AadAuth {
            if (credentialType == null && StringUtils.isNotBlank(tenantId) && StringUtils.isNotBlank(clientId)
                    && StringUtils.isNotBlank(clientSecret)) {
                credentialType = CredentialType.CLIENT_SECRET;
            }
        }

        public boolean isEnabled() {
            return credentialType != null;
        }
    }

    /**
     * Connection pool configuration for JmsPoolConnectionFactory. Used for both ServiceBus and RabbitMQ producer
     * connection factories.
     */
    public record Pool(Integer maxConnections, Integer connectionIdleTimeout, Integer connectionCheckInterval,
            Integer maxSessionsPerConnection, Boolean useAnonymousProducers) {
        public Pool {
            if (maxConnections == null || maxConnections <= 0) {
                maxConnections = 1;
            }
            if (connectionIdleTimeout == null) {
                connectionIdleTimeout = 30000;
            }
            if (connectionCheckInterval == null) {
                connectionCheckInterval = 60000;
            }
            if (maxSessionsPerConnection == null || maxSessionsPerConnection <= 0) {
                maxSessionsPerConnection = 500;
            }
            if (useAnonymousProducers == null) {
                useAnonymousProducers = true;
            }
        }
    }

    public enum CredentialType {
        CLIENT_SECRET,
        WORKLOAD_IDENTITY,
        MANAGED_IDENTITY
    }

    public enum BrokerType {
        RABBITMQ,
        SERVICEBUS
    }
}
