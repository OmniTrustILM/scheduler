# ILM Scheduler

> This repository is part of the commercial open-source project ILM. You can find more information about the project at the [ILM](https://github.com/OmniTrustILM/ilm) repository, including the contribution guide.

## Database requirements

`Scheduler` requires the PostgreSQL database to store the data.

## Docker container

`Scheduler` is provided as a Docker container. Use the `hub.omnitrustregistry.com/ilm/scheduler:tagname` to pull the required image from the repository. It can be configured using the following environment variables:

| Variable                       | Description                                                        | Required                                              | Default value |
|--------------------------------|--------------------------------------------------------------------|-------------------------------------------------------|---------------|
| `JDBC_URL`                     | JDBC URL for database access                                       | ![](https://img.shields.io/badge/-YES-success.svg)    | `N/A`         |
| `JDBC_USERNAME`                | Username to access the database                                    | ![](https://img.shields.io/badge/-YES-success.svg)    | `N/A`         |
| `JDBC_PASSWORD`                | Password to access the database                                    | ![](https://img.shields.io/badge/-YES-success.svg)    | `N/A`         |
| `DB_SCHEMA`                    | Database schema to use                                             | ![](https://img.shields.io/badge/-NO-red.svg)         | `scheduler`   |
| `CONNECTION_POOL_MAX_POOL_SIZE`| Maximum size of the database connection pool                       | ![](https://img.shields.io/badge/-NO-red.svg)         | `20`          |
| `CONNECTION_POOL_MIN_IDLE`     | Minimum idle connections kept in the pool                          | ![](https://img.shields.io/badge/-NO-red.svg)         | `5`           |
| `CONNECTION_POOL_CONNECTION_TIMEOUT` | Time to wait for a connection from the pool (ms)             | ![](https://img.shields.io/badge/-NO-red.svg)         | `30000`       |
| `CONNECTION_POOL_IDLE_TIMEOUT` | How long an idle connection is kept before removal (ms)            | ![](https://img.shields.io/badge/-NO-red.svg)         | `600000`      |
| `CONNECTION_POOL_MAX_LIFETIME` | Maximum lifetime of a pooled connection (ms)                       | ![](https://img.shields.io/badge/-NO-red.svg)         | `1800000`     |
| `QUARTZ_THREAD_COUNT`          | Quartz worker threads available to run jobs concurrently           | ![](https://img.shields.io/badge/-NO-red.svg)         | `10`          |
| `PORT`                         | Port where the service is exposed                                  | ![](https://img.shields.io/badge/-NO-red.svg)         | `8080`        |
| `JAVA_OPTS`                    | Customize Java system properties for running application           | ![](https://img.shields.io/badge/-NO-red.svg)         | `N/A`         |
| `BROKER_TYPE`                  | Message broker type (`RABBITMQ` or `SERVICEBUS`)                   | ![](https://img.shields.io/badge/-NO-red.svg)         | `RABBITMQ`    |
| `BROKER_URL`                   | URL of Message broker including protocol and port (required for `SERVICEBUS`; optional for `RABBITMQ` when using `BROKER_HOST`/`BROKER_PORT`) | ![](https://img.shields.io/badge/-CONDITIONAL-yellow.svg) | `N/A`         |
| `BROKER_HOST`                  | Hostname of the RabbitMQ broker (used instead of `BROKER_URL`)     | ![](https://img.shields.io/badge/-CONDITIONAL-yellow.svg) | `N/A`         |
| `BROKER_PORT`                  | Port of the RabbitMQ broker (used with `BROKER_HOST`)              | ![](https://img.shields.io/badge/-NO-red.svg)         | `5672`        |
| `BROKER_USERNAME`              | Username/SAS key name for broker authentication                    | ![](https://img.shields.io/badge/-CONDITIONAL-yellow.svg) | `N/A`         |
| `BROKER_PASSWORD`              | Password/SAS key for broker authentication                         | ![](https://img.shields.io/badge/-CONDITIONAL-yellow.svg) | `N/A`         |
| `BROKER_AZURE_CREDENTIAL_TYPE` | Azure AD credential for AAD authentication: `client-secret`, `workload-identity` or `managed-identity` (required for workload or managed identity) | ![](https://img.shields.io/badge/-CONDITIONAL-yellow.svg) | `N/A`         |
| `BROKER_AZURE_TENANT_ID`       | Azure AD tenant ID (required with a client secret; overrides `AZURE_TENANT_ID` with workload identity) | ![](https://img.shields.io/badge/-CONDITIONAL-yellow.svg) | `N/A`         |
| `BROKER_AZURE_CLIENT_ID`       | Azure AD client ID (required with a client secret; overrides `AZURE_CLIENT_ID` with workload identity; user-assigned managed identity) | ![](https://img.shields.io/badge/-CONDITIONAL-yellow.svg) | `N/A`         |
| `BROKER_AZURE_CLIENT_SECRET`   | Azure AD client secret value (required with the `client-secret` credential type) | ![](https://img.shields.io/badge/-CONDITIONAL-yellow.svg) | `N/A`         |
| `BROKER_VIRTUAL_HOST`          | RabbitMQ vhost (for RabbitMQ use `/` as default)                   | ![](https://img.shields.io/badge/-NO-red.svg)         | `/`           |
| `BROKER_POOL_MAX_CONNECTIONS`  | Connection pool max connections                                    | ![](https://img.shields.io/badge/-NO-red.svg)         | `1`           |
| `BROKER_POOL_CONNECTION_IDLE_TIMEOUT`   | Connection pool idle timeout (ms)                         | ![](https://img.shields.io/badge/-NO-red.svg)         | `30000`       |
| `BROKER_POOL_CONNECTION_CHECK_INTERVAL` | Connection pool check interval (ms)                       | ![](https://img.shields.io/badge/-NO-red.svg)         | `60000`       |
| `BROKER_POOL_MAX_SESSIONS`              | Max sessions per pooled connection                        | ![](https://img.shields.io/badge/-NO-red.svg)         | `500`         |
| `BROKER_POOL_USE_ANONYMOUS_PRODUCERS`   | Whether the connection pool uses anonymous producers      | ![](https://img.shields.io/badge/-NO-red.svg)         | `true`        |
| `BROKER_EXCHANGE`              | Message broker exchange name                                       | ![](https://img.shields.io/badge/-NO-red.svg)         | `ilm`         |
| `BROKER_ROUTING_KEY_SCHEDULER` | Routing key for scheduler                                          | ![](https://img.shields.io/badge/-NO-red.svg)         | `scheduler`   |

### Message Broker Authentication

The scheduler supports two message brokers with different authentication methods:

**RabbitMQ:**
- Requires `BROKER_USERNAME` and `BROKER_PASSWORD`

**Azure Service Bus:**
- **SAS Authentication:** Use `BROKER_USERNAME` (SAS key name) and `BROKER_PASSWORD` (SAS key)
- **AAD Authentication with a client secret:** Use `BROKER_AZURE_TENANT_ID`, `BROKER_AZURE_CLIENT_ID`, and `BROKER_AZURE_CLIENT_SECRET`
- **AAD Authentication with AKS workload identity:** Set `BROKER_AZURE_CREDENTIAL_TYPE=workload-identity`; the AKS workload identity webhook injects `AZURE_TENANT_ID`, `AZURE_CLIENT_ID` and `AZURE_FEDERATED_TOKEN_FILE`
- **AAD Authentication with a managed identity:** Set `BROKER_AZURE_CREDENTIAL_TYPE=managed-identity`

Without `BROKER_AZURE_CREDENTIAL_TYPE`, the scheduler uses the client secret when `BROKER_AZURE_TENANT_ID`, `BROKER_AZURE_CLIENT_ID` and `BROKER_AZURE_CLIENT_SECRET` are all set, and SAS otherwise. With `workload-identity`, the scheduler reads the tenant ID, client ID and federated token file that the AKS workload identity webhook injects into the pod; `BROKER_AZURE_TENANT_ID` and `BROKER_AZURE_CLIENT_ID` override the injected IDs. With `managed-identity`, the scheduler uses the managed identity its Azure host picks by default (the system-assigned identity, or a single user-assigned one), or the user-assigned identity whose client ID `BROKER_AZURE_CLIENT_ID` sets; in a pod the AKS workload identity webhook injects into, azure-identity uses the pod's federated identity instead, so select `workload-identity` there. The scheduler does not start when the selected credential type misses an input, such as a federated token file it cannot read.

> **Note:** For Azure Service Bus, you can configure either SAS credentials or AAD credentials. If both SAS and AAD credentials are provided, AAD authentication takes precedence and the SAS credentials are ignored. When using a client secret, ensure you use the secret **value**, not the secret ID.

### Message delivery

The scheduler connects to Azure Service Bus through Qpid failover, so a connection that Service Bus closes when its token expires reconnects with a new token. With AAD authentication, a new connection requests another token once the cached one is past half of its lifetime. With `managed-identity`, azure-identity keeps one token cache for all credentials, so that request can return the current token until azure-identity renews it: after half its lifetime when that exceeds two hours, and otherwise shortly before expiry. Unless `BROKER_URL` sets them, the scheduler adds the Qpid options `failover.maxReconnectAttempts`, `failover.startupMaxReconnectAttempts`, `failover.maxReconnectDelay`, `jms.sendTimeout` and `jms.requestTimeout`. They allow 20 reconnect attempts at most 10 seconds apart, one attempt for a connection that has never connected, and 15 seconds for a send waiting for a reconnect, which Qpid checks every few seconds. When connection attempts are slow, recovery and a waiting send take longer than these values. RabbitMQ connections do not use failover.

With either broker, a job message that fails to send is sent again up to two more times, after 1 and then 2 seconds. When the last attempt fails, the scheduler logs the job name and that fire of the job does not reach Core. A message can reach Core twice when the connection fails while it is being sent, because the broker may already have received it when the scheduler or Qpid failover sends it again.

## Helm chart

The Helm chart `scheduler-service` is in [`deploy/charts/scheduler-service`](deploy/charts/scheduler-service) and is published to `oci://hub.omnitrustregistry.com/ilm-helm/scheduler-service`. Its [README](deploy/charts/scheduler-service/README.md) describes the installation and the parameters.

A push to `main` publishes the chart when it changed and its version ends in `-develop`. A pull request that changes the chart must have such a version, unless it is a release, see [Helm chart versioning](https://github.com/OmniTrustILM/.github/blob/main/CONTRIBUTING.md#helm-chart-versioning).

## Release

The image and the chart are released together, by one tag:

1. Create a branch whose name starts with `release`, such as `release/1.4.0`. The chart test accepts a release version only from such a branch.
2. Set the new version in `pom.xml` (`version`), in `deploy/charts/scheduler-service/Chart.yaml` (`version` and `appVersion`), in `deploy/charts/scheduler-service/values.yaml` (`image.tag`) and in the `image.tag` row of the chart's README.
3. If the chart depends on a `-develop` version of `messaging-rabbitmq`, release that chart first. Then set its released version in `Chart.yaml` and run `helm dependency update deploy/charts/scheduler-service` to update `Chart.lock`. The chart test refuses a release version that depends on a development version.
4. Merge the pull request and create the release with the tag `1.4.0` on the merge commit. The tag publishes the image and the chart.

To release a change of the chart alone, remove only the `-develop` suffix from the chart's `version`, for example `1.4.0-1-develop` becomes `1.4.0-1`, in a pull request from a `release*` branch. Step 3 applies here too. Then tag the merge commit with that version. The tag also builds the image `1.4.0-1` from the same commit and moves the image tag `latest` to it, including application changes that are not released yet.
