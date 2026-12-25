# Spring 6 Microservice with Kafka Integration

[![Maven Build](https://github.com/dboeckli/spring-6-cool-micro-service/actions/workflows/maven-build.yml/badge.svg)](https://github.com/dboeckli/spring-6-cool-micro-service/actions/workflows/maven-build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_spring-6-cool-micro-service&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=dboeckli_spring-6-cool-micro-service)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_spring-6-cool-micro-service&metric=coverage)](https://sonarcloud.io/summary/new_code?id=dboeckli_spring-6-cool-micro-service)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_spring-6-cool-micro-service&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_spring-6-cool-micro-service)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_spring-6-cool-micro-service&metric=reliability_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_spring-6-cool-micro-service)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_spring-6-cool-micro-service&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_spring-6-cool-micro-service)

## Abstract

This project implements a modern microservice architecture using Spring 6 and Apache Kafka, deployed on Kubernetes using Helm. The solution features a comprehensive deployment pipeline with robust monitoring, logging, and testing capabilities. Key components include:

- A Spring 6 microservice with Kafka message broker integration
- Containerized deployment using Kubernetes and Helm
- Structured JSON logging with Logstash encoding
- Automated dependency management through Renovate
- Health monitoring via Spring Actuator endpoints
- Comprehensive test suite for Kafka connectivity and service health
- Time zone aware configuration with container-level customization
- Infrastructure as Code (IaC) approach with Helm charts

The project emphasizes DevOps best practices, including automated testing, health monitoring, and infrastructure automation. It's designed for high availability and maintainability in cloud-native environments, with particular attention to operational concerns such as logging, monitoring, and dependency management.

## Architecture Overview

This service is one participant of the drink-preparation saga. An external order service routes
drink requests to one of three drink microservices based on the beer style. Each drink microservice
publishes a `drink.prepared` event once the drink is ready, which the order service consumes.

```mermaid
graph LR
    Order(["Order Service\n(external)"])
    Kafka[("Kafka\n:9092 / :29092")]

    subgraph Cool ["spring-6-cool-micro-service"]
        CoolListener["DrinkRequestListener\n(group CoolListener)\n:8082"]
    end

    Cold["spring-6-cold-micro-service\n(group ColdListener)"]
    IceCold["spring-6-icecold-micro-service\n(group IceColdListener)"]

    Order -->|"drink.request.cold\n(GOSE, WHEAT)"| Kafka
    Order -->|"drink.request.cool\n(STOUT, PORTER, ALE, IPA, PALE_ALE)"| Kafka
    Order -->|"drink.request.icecold\n(LAGER, SAISON)"| Kafka
    Kafka -->|"drink.request.cold"| Cold
    Kafka -->|"drink.request.cool"| CoolListener
    Kafka -->|"drink.request.icecold"| IceCold
    Cold -->|"drink.prepared"| Kafka
    CoolListener -->|"drink.prepared"| Kafka
    IceCold -->|"drink.prepared"| Kafka
    Kafka -->|"drink.prepared"| Order

    style Cool fill:#e3f2fd,stroke:#1565c0,stroke-width:2px
```

### Message Flow

|          Topic          |                    Produced by                    |                 Consumed by (group)                  |
|-------------------------|---------------------------------------------------|------------------------------------------------------|
| `drink.request.cold`    | order service (GOSE, WHEAT)                       | `spring-6-cold-micro-service` (`ColdListener`)       |
| `drink.request.cool`    | order service (STOUT, PORTER, ALE, IPA, PALE_ALE) | **this service** (`CoolListener`)                    |
| `drink.request.icecold` | order service (LAGER, SAISON)                     | `spring-6-icecold-micro-service` (`IceColdListener`) |
| `drink.prepared`        | all drink microservices                           | order service                                        |

### Deployment with Helm

Be aware that we are using a different namespace here (not default).

To run maven filtering for destination target/helm.

```bash
mvn clean install -DskipTests 
```

Go to the directory where the tgz file has been created after 'mvn install'

```powershell
cd target/helm/repo
```

unpack

```powershell
$file = Get-ChildItem -Filter spring-6-cool-micro-service-chart-*.tgz | Select-Object -First 1
tar -xvf $file.Name
```

install

```powershell
$APPLICATION_NAME = Get-ChildItem -Directory | Where-Object { $_.LastWriteTime -ge $file.LastWriteTime } | Select-Object -ExpandProperty Name
helm upgrade --install $APPLICATION_NAME ./$APPLICATION_NAME --namespace spring-6-cool-micro-service --create-namespace --wait --timeout 8m --debug --render-subchart-notes
```

show logs

```powershell
kubectl get pods -n spring-6-cool-micro-service
```

replace $POD with pods from the command above

```powershell
kubectl logs $POD -n spring-6-cool-micro-service --all-containers
```

test

```powershell
helm test $APPLICATION_NAME --namespace spring-6-cool-micro-service --logs
```

uninstall

```powershell
helm uninstall $APPLICATION_NAME --namespace spring-6-cool-micro-service
```

delete all

```powershell
kubectl delete all --all -n spring-6-cool-micro-service
```

create busybox sidecar

```powershell
kubectl run busybox-test --rm -it --image=busybox:1.36 --namespace=spring-6-cool-micro-service --command -- sh
```

and analyze kafka connections

```powershell
nslookup spring-6-cool-micro-service-kafka.spring-6-cool-micro-service.svc.cluster.local

nc -zv spring-6-cool-micro-service-kafka.spring-6-cool-micro-service.svc.cluster.local 29092
echo "Exit code for port 29092: $?"
```

create kafka sidecar

```powershell
kubectl run kafka-test --rm -it --image=bitnamilegacy/kafka:3.9.0 --namespace=spring-6-cool-micro-service --command -- sh
```

run kafka commands

```powershell
cd /opt/bitnami/kafka/bin
./kafka-topics.sh --bootstrap-server spring-6-cool-micro-service-kafka.spring-6-cool-micro-service.svc.cluster.local:29092 --list
```

You can use the actuator rest call to verify via port 30082

## Tests (Testcontainers)

- Unit tests (`*Test`): `./mvnw test`. `DrinkRequestListenerTest` uses `@EmbeddedKafka` (profile `test`) and
  needs no Docker container.
- Integration tests (`*IT`, profile `it`): `./mvnw verify` / `./mvnw clean verify`. They start Kafka from
  `compose.yaml` via Testcontainers `ComposeContainer` (`ComposeTestSupport`) — isolated Compose project
  per test class, dynamic host ports (`KAFKA_HOST_PORT`, `KAFKA_HOST_PORT_29092`, `KAFKA_HOST_PORT_9093`)
  and dynamic Kafka bootstrap/advertised listener. Docker with Compose must be running.
- Containers are stopped cleanly per class (`compose down -v`); tests do not use
  `spring.docker.compose.*` (`skip.in-tests: true` in the main configs). Helm sets
  `SPRING_DOCKER_COMPOSE_ENABLED=false`.

## Sandbox (local dev environment)

The sandbox is provisioned by the opencode-sandbox-kit and runs as a Docker container. It mounts this
repo, starts the agent, and connects the IntelliJ MCP server. The app runs on port `8082`; `compose.yaml`
provides Kafka.

Allow the kit source (GitHub without cloning):

```powershell
sbx settings set kit.allowedSources --% "[\"docker.io/\",\"github.com/dboeckli/\",\"codeberg.org/dboeckli/\"]"
```

Start a new sandbox:

```powershell
sbx run docker.io/domboeckli/sbx-opencode:latest `
    --skills=off `
    --static-mcp idea,k8s,docker `
    . `
    "C:\development\maven-repo:ro"
```

### Start the app

Kafka can be started manually (otherwise it starts with the app):

```shell
docker compose up
```

Then run the `Spring6CoolMicroServiceApplication` run configuration in IntelliJ
(`.run/Spring6CoolMicroServiceApplication.run.xml`) or start via `./mvnw spring-boot:run`.

### Sandbox build quirk

The sandbox mounts the repo via filesystem passthrough, which blocks symlinks — Spotless's `npm install`
(prettier) would fail with `EPERM` unless npm skips bin links. The kit sets `npm_config_bin_links=false`
globally, so no manual export is needed.

## Credits

Many thanks to **John Thompson** ([@springframeworkguru](https://github.com/springframeworkguru), [springframework.guru](https://springframework.guru))
for his excellent Spring Framework / Spring Boot courses on Udemy.
