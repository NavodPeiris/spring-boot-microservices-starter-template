# Spring Boot Microservices Starter Template

A reusable starting point for Spring Boot microservices in one repository: built with Gradle, deployed to Kubernetes and backed by PostgreSQL.

Login, tokens and API security work out of the box. The business services are placeholders: they start, are secured, and have their build, database schema, tests, image and manifests in place, ready for your code. The names come from an example project, `petcare`, and [one command](#start-your-own-project) changes them.

| Stack                   | Version         |
| ----------------------- | --------------- |
| Java                    | 25 (LTS)        |
| Spring Boot / Spring AI | 4.2.1 / 2.1.1   |
| Gradle                  | 9.9.4 (wrapper) |
| PostgreSQL              | 18              |

- [What you get](#what-you-get)
- [Start your own project](#start-your-own-project)
- [Quick start](#quick-start)
- [Repository layout](#repository-layout)
- [Design decisions](#design-decisions)
- [Deploying to Kubernetes](#deploying-to-kubernetes)
- [Working with services](#working-with-services)
- [Before you go to production](#before-you-go-to-production)

## What you get

| Service          | Local port | Schema   | Status          | Purpose                                                                      |
| ---------------- | ---------- | -------- | --------------- | ---------------------------------------------------------------------------- |
| `auth-service`   | 8084       | `auth`   | **Implemented** | OAuth 2 / OpenID Connect server: users, login, tokens                        |
| `admin-service`  | 8090       | none     | **Ready**       | Spring Boot Admin UI for health, metrics and log levels                      |
| `vets-service`   | 8081       | `vets`   | Placeholder     | Example business service                                                     |
| `visits-service` | 8082       | `visits` | Placeholder     | Second example, so the repository shows more than one                        |
| `ai-service`     | 8083       | `ai`     | Placeholder     | As above, plus Spring AI configured for a chat model through OpenRouter      |

```mermaid
flowchart LR
    client([Browser]) --> gw[Gateway API]
    gw --> auth & vets & visits & ai
    auth & vets & visits & ai --> db[(PostgreSQL)]
```

Left out of the diagram: the services fetch the public keys of `auth-service` to verify tokens, and register with `admin-service` at startup.

## Start your own project

1. Copy the repository, without its Git history if it has one.
2. Rename it. This needs JDK 17 or newer, and changes the project name, the Java package, the Gradle plugins, the database and the Kubernetes names:

   ```bash
   java scripts/InitProject.java my-shop com.example.myshop
   ./gradlew spotlessApply check
   ```

3. Delete the `scripts` directory and this section.
4. Turn the placeholders into your own services, and remove the ones you do not need. See [Working with services](#working-with-services).
5. Set the redirect URI of your web app (`WEB_REDIRECT_URI`), and replace the `CHANGE-ME` values in `deploy/k8s` before going to production.
6. Commit. On Windows, run `git add --chmod=+x gradlew` first, or CI on Linux cannot execute it.

## Quick start

You need a JDK 17 or newer to start Gradle, which then downloads JDK 25 if it is missing, and Docker.

```bash
docker compose up -d                          # Postgres

./gradlew :services:auth-service:bootRun      # one terminal each
./gradlew :services:vets-service:bootRun
./gradlew :services:visits-service:bootRun
```

`bootRun` activates the `local` profile, which holds development credentials. To run a service from an IDE, set `SPRING_PROFILES_ACTIVE=local`.

- API docs: <http://localhost:8081/swagger-ui.html>, and the same path on 8082 and 8083
- Admin UI: start `admin-service`, then open <http://localhost:8090> (`admin` / `admin-local`)
- `ai-service` starts without a key; calling a model needs `OPENROUTER_API_KEY` in the environment

Get a service token and check that `vets-service` accepts it:

```bash
TOKEN=$(curl -s -u visits-service:visits-local http://localhost:8084/oauth2/token \
  -d grant_type=client_credentials -d scope=vets.read | jq -r .access_token)

curl -i http://localhost:8081/api/vets                                     # 401: no token
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8081/api/vets   # 404: accepted, no endpoint yet
```

| Command                    | What it does                                                      |
| -------------------------- | ----------------------------------------------------------------- |
| `./gradlew check`          | Formatting check, unit tests and integration tests (needs Docker) |
| `./gradlew test`           | Unit tests only, no Docker                                        |
| `./gradlew spotlessApply`  | Format the code                                                   |
| `./gradlew bootBuildImage` | Build all container images as `petcare/<service>:dev`             |

## Repository layout

```text
petcare/
├── build-logic/                 Gradle convention plugins: how every module is built
├── gradle/libs.versions.toml    Every version, in one file
├── libs/
│   ├── service-security/        Token validation and actuator protection, auto-configured
│   └── test-support/            Testcontainers setup
├── services/                    One directory per deployable
│   └── vets-service/
│       ├── build.gradle.kts     Only what is specific to this service
│       └── src/
│           ├── main/            Code, application.yml, db/migration
│           ├── test/            Fast tests
│           └── integrationTest/ Tests against real Postgres
├── deploy/k8s/
│   ├── base/                    What is the same in every environment
│   │   └── config/              Shared and per-environment Spring settings
│   ├── components/              Optional parts: dev Postgres, gateway, network policies
│   └── overlays/{dev,prod}/     What differs
├── scripts/InitProject.java     Renames the template; delete it afterwards
├── compose.yaml                 Local Postgres
└── .github/                     CI and dependency updates
```

## Design decisions

Each entry gives the choice, the reason and its cost.

### Repository and build

**One repository, independently deployable services.** A change that spans services, or the shared build, lands in one commit and is tested together. The cost is that boundaries need discipline, because nothing physical separates the code. Here, services never depend on each other's Gradle projects; they talk over HTTP only.
_References: [Trunk Based Development: Monorepos](https://trunkbaseddevelopment.com/monorepos/), [Google: Why Google Stores Billions of Lines of Code in a Single Repository](https://research.google/pubs/why-google-stores-billions-of-lines-of-code-in-a-single-repository/)_

**Convention plugins instead of `allprojects {}`.** Shared build logic is in `build-logic/` as four layered plugins, plus one for libraries:

| Plugin                         | Adds                                                       |
| ------------------------------ | ---------------------------------------------------------- |
| `petcare.java-conventions`     | Java toolchain, BOMs, formatting, test suites              |
| `petcare.library-conventions`  | The above, for `libs/`                                     |
| `petcare.service-conventions`  | Web, security, actuator, metrics, tracing, container image |
| `petcare.postgres-conventions` | The above, plus Flyway, the driver and Testcontainers      |

A module states what it is by applying one plugin. Cross-project configuration in a root build file hides where settings come from and couples the modules.
_References: [Gradle: Best Practices for Structuring Builds](https://docs.gradle.org/current/userguide/best_practices_structuring_builds.html), [Sharing Build Logic](https://docs.gradle.org/current/userguide/sharing_build_logic_between_subprojects.html)_

**Version catalog and BOMs.** Versions are written once in `libs.versions.toml`. The Spring BOMs pick mutually tested versions for everything else, so most dependencies have no version at all. All services therefore upgrade together, which is the point of a monorepo but makes a major Spring Boot upgrade one larger change.
_References: [Gradle: Version Catalogs](https://docs.gradle.org/current/userguide/version_catalogs.html), [Best Practices for Dependencies](https://docs.gradle.org/current/userguide/best_practices_dependencies.html)_

**Reproducible, cached builds.** The wrapper is pinned by checksum, the toolchain fixes the JDK, and build and configuration caching are on. Gradle reruns only what a change affects, so CI needs no hand-written path filters.
_References: [Gradle: Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html), [Toolchains](https://docs.gradle.org/current/userguide/toolchains.html), [Build Cache](https://docs.gradle.org/current/userguide/build_cache.html)_

**Few, small shared libraries.** `libs/` holds technical concerns only. Sharing DTOs or entities would make services deploy in lockstep, so each service declares its own view of the data it receives. `service-security` is a Spring Boot auto-configuration: a service gets secure defaults by having it on the classpath.
_References: [Microservice chassis pattern](https://microservices.io/patterns/microservice-chassis.html), [Spring Boot: Creating Your Own Auto-configuration](https://docs.spring.io/spring-boot/reference/features/developing-auto-configuration.html)_

**Package by feature.** Code is grouped by topic, for example `vets.vet` and `vets.schedule`, not `controller` / `service` / `repository`. Most classes can then be package-private. Within a feature, a controller handles HTTP only and calls a service class. The service holds the logic and is the only one to use the repository.
_Reference: [Spring Boot: Structuring Your Code](https://docs.spring.io/spring-boot/reference/using/structuring-your-code.html)_

### Data

**One shared database, with a schema per service.** All services use the same `petcare` database and login, so there is one thing to run, back up and connect to. Each service keeps its tables in its own schema (`auth`, `vets`, `visits`, `ai`), which Flyway creates on first start. The schemas also keep the migrations apart: every service has its own `V1`, `V2` and history table.

The cost is weaker isolation. The shared login can read every schema, so nothing but convention stops a service from querying another's tables. Avoid that: a service that reads another's tables breaks when they change. Load, outages and connection limits are shared too. If a service later needs its own database, move its schema and change its `DB_URL`; the code stays the same.
_References: [Shared Database](https://microservices.io/patterns/data/shared-database.html), [Database per Service](https://microservices.io/patterns/data/database-per-service.html) (describes the schema-per-service variant)_

**Flyway owns the schema.** Migrations run at startup under a lock, and Hibernate only validates (`ddl-auto: validate`). During a rolling update the old and new versions run side by side, so every migration must work with the previous release: add first, remove in a later release.
_References: [Flyway: Migrations](https://documentation.red-gate.com/fd/migrations-271585107.html), [Parallel Change](https://martinfowler.com/bliki/ParallelChange.html)_

### Configuration

**Three places, by kind of setting:**

| Setting                                                           | Where                                               |
| ----------------------------------------------------------------- | --------------------------------------------------- |
| Defaults belonging to one service                                 | Its `application.yml`                               |
| Shared or per-environment tuning (log levels, sampling, API docs) | `deploy/k8s/base/config/`, mounted from a ConfigMap |
| Addresses and credentials                                         | Environment variables, from ConfigMaps and Secrets  |

Environment variables win over the mounted files, which win over the packaged `application.yml`. Credentials have no defaults outside the `local` profile, so a missing one stops startup instead of falling back silently.
_References: [Twelve-Factor App: Config](https://12factor.net/config), [Spring Boot: Externalized Configuration](https://docs.spring.io/spring-boot/reference/features/external-config.html)_

**ConfigMaps, not a config service.** The files in `deploy/k8s/base/config/` become a ConfigMap mounted into every pod, and Spring Boot reads them as an additional config location. The active profile adds `application-dev.yml` or `application-prod.yml`. Changes are reviewed and rolled back in Git like code. Kustomize puts a content hash in the ConfigMap's name, so a change rolls the pods by itself. There is no extra service that everything else needs in order to start. The cost is that a change always means a restart.

Values that must change while services run, or that non-developers edit, such as opening hours, are application data. Give those a table and an API in the service that owns them, or a new service.

_References: [Kubernetes: ConfigMaps](https://kubernetes.io/docs/concepts/configuration/configmap/), [Kustomize: generating ConfigMaps](https://kubernetes.io/docs/tasks/manage-kubernetes-objects/kustomization/)_

### Portability

**Any conformant Kubernetes cluster.** Nothing uses a cloud provider's SDK or a Spring Cloud module. The platform supplies what they would:

| Need                                 | Provided by                         |
| ------------------------------------ | ----------------------------------- |
| Configuration and credentials        | ConfigMaps and Secrets              |
| Service discovery and load balancing | Kubernetes Services                 |
| Public routing                       | Gateway API, with any controller    |
| Database                             | Any PostgreSQL                      |
| Metrics and traces                   | Prometheus format and OpenTelemetry |
| Images                               | OCI images in any registry          |

What you choose per environment is the gateway class, the registry and the source of the Secrets. The included CI uses GitHub Actions and its registry, and `ai-service` calls an external model API.

### Security

**A dedicated OAuth 2 server, and services that verify tokens themselves.** `auth-service` uses Spring Security's authorization server. Browser apps use the authorization code flow with PKCE, and services use client credentials. Each API verifies the signature, issuer and audience (`petcare-api`) of every token locally, so `auth-service` is not called on each request. The trade-off is that an access token stays valid until it expires, so keep lifetimes short. Keycloak, Auth0 and similar products can replace `auth-service` if they issue the same `aud` and `roles` claims.
_References: [RFC 9700: OAuth 2.0 Security Best Current Practice](https://www.rfc-editor.org/rfc/rfc9700.html), [RFC 9068: JWT Profile for Access Tokens](https://www.rfc-editor.org/rfc/rfc9068.html), [Spring Security: Authorization Server](https://docs.spring.io/spring-security/reference/servlet/oauth2/authorization-server/index.html)_

**`auth-service` keeps no state in memory.** Login sessions and authorizations are in Postgres, and the signing key comes from a Secret, so any replica can handle any request.

**Closed by default, and checked per object.** Every endpoint needs a token unless opened explicitly. A valid token is not enough to see a record: when you add endpoints, scope each query to the caller (`jwt.getSubject()`) and return 404 for anything that is not theirs.
_Reference: [OWASP API1:2023 Broken Object Level Authorization](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/)_

**Actuator has its own account.** Health and Prometheus endpoints are open inside the cluster, and the rest need operations credentials that only `admin-service` uses. The public gateway routes none of them.
_Reference: [Spring Boot: Actuator Endpoints](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html)_

### Communication and resilience

**Kubernetes for discovery, not Eureka.** A Service name such as `http://vets-service` already gives DNS and load balancing, so a registry would be one more thing to run.
_Reference: [Kubernetes: DNS for Services and Pods](https://kubernetes.io/docs/concepts/services-networking/dns-pod-service/)_

**Timeouts and a circuit breaker on service calls.** No service calls another yet. When one does, bound every call with a timeout and a circuit breaker, so that a failing service gives a quick 503 instead of tying up its callers. [Calling another service](#call-another-service) shows how.
_References: [Circuit Breaker pattern](https://microservices.io/patterns/reliability/circuit-breaker.html), [Martin Fowler: CircuitBreaker](https://martinfowler.com/bliki/CircuitBreaker.html)_

**One error format.** APIs return `application/problem+json`.
_Reference: [RFC 9457: Problem Details for HTTP APIs](https://www.rfc-editor.org/rfc/rfc9457.html)_

### AI

**Spring AI in front of the model.** `ai-service` is set up to use `ChatClient`, and reaches models through [OpenRouter](https://openrouter.ai/docs/quickstart), which speaks the OpenAI protocol. The model is `deepseek/deepseek-v4.1-flash-1214`; changing `spring.ai.openai.chat.model` switches to any other model OpenRouter offers. Inject `ChatClient.Builder` to start. For conversation history, add `spring-ai-starter-model-session-jdbc`, which keeps it in Postgres and the service stateless. Test against a stub of the API, so that tests need no key and cost nothing.
_Reference: [Spring AI: OpenAI Chat](https://docs.spring.io/spring-ai/reference/api/chat/openai-chat.html)_

### Observability

Every service exposes Prometheus metrics and liveness and readiness probes, and can export OpenTelemetry traces. In the cluster, logs are JSON (ECS). `admin-service` adds a UI for looking at single instances and changing log levels. It complements Prometheus and Grafana rather than replacing them.
_Reference: [Spring Boot Admin](https://docs.spring-boot-admin.com/)_

### Testing

**Two suites.** `test` is fast and needs no Docker. `integrationTest` starts the whole service against the same Postgres major version as production. An in-memory database such as H2 behaves differently and would hide migration errors.
_References: [Gradle: JVM Test Suite](https://docs.gradle.org/current/userguide/jvm_test_suite_plugin.html), [Testcontainers: Testing a Spring Boot REST API](https://testcontainers.com/guides/testing-spring-boot-rest-api-using-testcontainers/)_

### Containers and Kubernetes

**Buildpacks, no Dockerfiles.** `bootBuildImage` produces layered images that run as a non-root user, and there are no per-service Dockerfiles to keep patched. The first build downloads a large builder image.
_References: [Spring Boot: Packaging OCI Images](https://docs.spring.io/spring-boot/gradle-plugin/packaging-oci-image.html), [Cloud Native Buildpacks](https://buildpacks.io/docs/for-app-developers/concepts/)_

**Kustomize with a base and overlays.** Manifests stay plain YAML and `kubectl` renders them. Settings shared by all Deployments are in one patch, `base/deployment-defaults.yaml`. Helm becomes the better choice if you need to distribute the application to others.
_Reference: [Kubernetes: Kustomize](https://kubernetes.io/docs/tasks/manage-kubernetes-objects/kustomization/)_

**Gateway API instead of Ingress NGINX or Spring Cloud Gateway.** The widely used Ingress NGINX controller stopped receiving updates in March 2026, and Kubernetes recommends Gateway API. Only listed paths are public. Path routing is all this system needs; add an application gateway if you later need to aggregate responses.
_References: [Kubernetes: Ingress NGINX Retirement](https://kubernetes.io/blog/2025/11/11/ingress-nginx-retirement/), [Gateway API](https://kubernetes.io/docs/concepts/services-networking/gateway/)_

**Hardened pods.** Both namespaces enforce the `restricted` Pod Security Standard: non-root, read-only root filesystem, no capabilities. In production, network policies deny any inbound traffic that is not listed.
_References: [Pod Security Standards](https://kubernetes.io/docs/concepts/security/pod-security-standards/), [Network Policies](https://kubernetes.io/docs/concepts/services-networking/network-policies/)_

**Updates without downtime.** Startup, liveness and readiness probes, graceful shutdown, a short `preStop` delay, at least two replicas and disruption budgets work together. `admin-service` is the exception: it runs one replica because it keeps its state in memory.
_References: [Kubernetes: Probes](https://kubernetes.io/docs/concepts/configuration/liveness-readiness-startup-probes/), [Disruption Budgets](https://kubernetes.io/docs/tasks/run-application/configure-pdb/)_

**Postgres outside the application manifests in production.** The dev overlay includes a throwaway instance. Production needs backups, failover and upgrades, so use a managed service or an operator.
_Reference: [CloudNativePG](https://cloudnative-pg.io/)_

## Deploying to Kubernetes

### Development

Includes Postgres and development credentials. Build the images, make them available to your cluster, and apply:

```bash
./gradlew bootBuildImage
kubectl apply -k deploy/k8s/overlays/dev
kubectl -n petcare-dev get pods --watch
kubectl -n petcare-dev port-forward svc/admin-service 8090:80
```

Pods may restart once or twice at first, until Postgres is ready.

### Production

1. Replace every `CHANGE-ME` and `petcare.example.com` in `deploy/k8s`.
2. Make sure the cluster has a Gateway API controller, metrics-server (for autoscaling) and a CNI that enforces network policies.
3. Label the namespaces of the gateway and Prometheus with `petcare.example.com/ingress=true`.
4. Create one PostgreSQL database and a login that owns it; the services create their schemas. Allow at least 150 connections: up to 24 pods with 5 each, plus headroom for rolling updates.
5. Create the Secrets below in the `petcare` namespace, ideally synced from a secret manager with [External Secrets](https://external-secrets.io/latest/). Base64 in a Secret is not encryption, so never commit them ([Kubernetes: Secrets](https://kubernetes.io/docs/concepts/configuration/secret/)).
6. Set the image tags with `kustomize edit set image`, then run `kubectl apply -k deploy/k8s/overlays/prod`.

| Secret                | Keys                                   |
| --------------------- | -------------------------------------- |
| `petcare-shared`      | `ACTUATOR_PASSWORD`, `ADMIN_PASSWORD`  |
| `petcare-db`          | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` |
| `visits-oauth-client` | `VISITS_CLIENT_SECRET`                 |
| `auth-bootstrap`      | `BOOTSTRAP_ADMIN_PASSWORD`             |
| `auth-signing-key`    | `private.pem` (see below)              |
| `ai-provider`         | `OPENROUTER_API_KEY`                   |
| `petcare-tls`         | TLS certificate for the gateway        |

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem
kubectl -n petcare create secret generic auth-signing-key --from-file=private.pem
```

CI runs all checks on every pull request. On `main` it also pushes images tagged with the commit SHA to GitHub Container Registry. It does not deploy; connect Argo CD, Flux or a deployment job to the overlays.

## Working with services

### Fill in a placeholder

Create one package per feature, for example `vets.vet`, and add:

1. A migration in `src/main/resources/db/migration`, such as `V1__vets.sql`. Never edit one that has run; add another.
2. The entity and a Spring Data repository.
3. A `@Service` class with the logic. It takes and returns DTOs, not entities.
4. A `@RestController` under `/api/vets` that handles HTTP only. Put role checks on its methods with `@PreAuthorize("hasRole('ADMIN')")`.

Tests that need Postgres go in `src/integrationTest`, all others in `src/test`.

### Rename or remove a service

Its name appears in `settings.gradle.kts`, its directories under `services/` and `deploy/k8s/base/`, `deploy/k8s/base/kustomization.yaml`, both overlays, the gateway routes and the network policies. Search the repository for the service name, and change or delete each match.

### Add a service

1. Create `services/<name>-service/build.gradle.kts` and apply `petcare.postgres-conventions`, or `petcare.service-conventions` if it stores no data.
2. Add it to `settings.gradle.kts`.
3. Copy `application.yml` and `application-local.yml` from `vets-service` and change the names and port.
4. Set its own schema name under `spring.datasource.hikari.schema` and `spring.flyway.schemas`. Flyway creates it.
5. Copy `deploy/k8s/base/vets-service`, and add the service to the base, both overlays, the routes and the network policies.

### Call another service

`auth-service` already has a client named `visits-service` with the scope `vets.read`. To let `visits-service` call `vets-service` with it:

1. Add the dependencies. Resilience4j is not in a BOM, so put its version in `libs.versions.toml`.

   ```kotlin
   implementation("org.springframework.boot:spring-boot-starter-restclient")
   implementation("org.springframework.boot:spring-boot-starter-security-oauth2-client")
   implementation("io.github.resilience4j:resilience4j-spring-boot4:2.4.0")
   ```

2. Register the client and set timeouts in `application.yml`:

   ```yaml
   spring:
     http:
       clients:
         connect-timeout: 1s
         read-timeout: 2s
     security:
       oauth2:
         client:
           registration:
             vets-service:
               provider: auth
               client-id: visits-service
               client-secret: ${VISITS_CLIENT_SECRET}
               authorization-grant-type: client_credentials
               scope: vets.read
           provider:
             auth:
               token-uri: ${AUTH_TOKEN_URI}
   ```

3. Call it through a circuit breaker:

   ```java
   @Component
   class VetsClient {

     private final RestClient http;
     private final CircuitBreaker circuitBreaker;

     VetsClient(
         RestClient.Builder builder,
         CircuitBreakerRegistry circuitBreakers,
         ClientRegistrationRepository registrations,
         OAuth2AuthorizedClientService clients) {
       var service =
           new AnonymousAuthenticationToken(
               "service", "visits-service", AuthorityUtils.createAuthorityList("ROLE_SERVICE"));
       var token =
           new OAuth2ClientHttpRequestInterceptor(
               new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients));
       token.setClientRegistrationIdResolver(request -> "vets-service");
       token.setPrincipalResolver(request -> service); // one token for the service, not one per user
       this.http = builder.baseUrl("http://vets-service").requestInterceptor(token).build();
       this.circuitBreaker = circuitBreakers.circuitBreaker("vets-service");
     }

     String list() {
       return circuitBreaker.executeSupplier(
           () -> http.get().uri("/api/vets").retrieve().body(String.class));
     }
   }
   ```

4. Set `AUTH_TOKEN_URI` (`http://auth-service/oauth2/token` in the cluster), add the `visits-oauth-client` Secret to the caller's Deployment, and allow the call in the network policies. Make the base URL a property, so that it can differ locally.

## Before you go to production

The template leaves these to you:

- **User management.** There is no sign-up, password change or reset, only the bootstrap admin created on first start.
- **Signing key rotation.** `auth-service` loads one key. Rotating without rejecting live tokens means publishing the old and new keys together for a while.
- **Token clean-up.** Rows in `oauth2_authorization` are never deleted. Schedule a job that removes expired ones.
- **Placeholder services.** `vets`, `visits` and `ai` have no endpoints. Remove those you do not use, or they run for nothing.
- **AI limits.** Add per-user rate limits and a spending cap before opening `ai-service` to the public.
- **Outbound traffic.** Network policies restrict inbound traffic only.
- **Pinned CI actions.** The workflow uses version tags; [pin them to commit SHAs](https://docs.github.com/en/actions/reference/security/secure-use) for stronger supply-chain protection.
