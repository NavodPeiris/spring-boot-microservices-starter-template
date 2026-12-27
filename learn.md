# Learn Spring Boot with this repo

This guide is for someone new to Java, Gradle and Spring. It explains the code in this repo, then walks you through building a real feature in `vets-service`. Kubernetes is left out.

**How to use it:** read parts 1 to 4 with the linked files open next to it. Then do part 5 by typing the code yourself, because that is where it starts to stick. Use parts 6 to 9 when you need them.

1. [The big picture](#1-the-big-picture)
2. [Just enough Java](#2-just-enough-java)
3. [Just enough Gradle](#3-just-enough-gradle)
4. [Spring's core ideas](#4-springs-core-ideas): beans, injection, configuration
5. [Build a feature](#5-build-a-feature): database, service, REST API, test
6. [Security](#6-security)
7. [Reading the auth code](#7-reading-the-auth-code)
8. [Annotation reference](#8-annotation-reference)
9. [When something breaks](#9-when-something-breaks)
10. [What to learn next](#10-what-to-learn-next)

---

## 1. The big picture

Four tools do different jobs:

| Tool | Job |
|---|---|
| **Java** | The language the code is written in |
| **Gradle** | Downloads libraries, compiles, runs tests and packages the app |
| **Spring** | A framework that creates your objects and connects them to each other |
| **Spring Boot** | Spring plus sensible defaults, so an app starts with very little setup |

Each folder in `services/` is a separate program with its own `main` method. This is all the Java code of `vets-service` ([file](services/vets-service/src/main/java/com/petcare/vets/VetsServiceApplication.java)):

```java
@SpringBootApplication
public class VetsServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(VetsServiceApplication.class, args);
  }
}
```

That single `run` call starts a web server, connects to Postgres, applies database migrations, sets up security and exposes health checks. None of that is in the class, so where does it come from? From libraries that Spring Boot finds and configures by itself. Part 4 explains how.

**Keep this sentence in mind:** in Spring you mostly write small classes and *describe* them with annotations, and Spring decides when to create them and call them.

---

## 2. Just enough Java

You do not need all of Java to read this repo. These are the parts it uses.

### Files, packages and imports

A **package** is a folder of classes. `package com.petcare.vets;` matches the folder `com/petcare/vets`. To use a class from another package you `import` it. The IDE does this for you: in IntelliJ, press Alt+Enter on a red name.

### Classes, objects and constructors

A **class** is a blueprint, and an **object** is a thing built from it with `new`. The **constructor** has the same name as the class and runs when the object is created:

```java
class Greeter {

  private final String name;   // a field: data each object holds

  Greeter(String name) {       // the constructor
    this.name = name;          // this.name is the field, name is the parameter
  }

  String greet() {             // a method that returns a String
    return "Hello " + name;
  }
}

new Greeter("Ada").greet();    // "Hello Ada"
```

### Words in front of names

| Word | Meaning |
|---|---|
| `public` | Usable from anywhere |
| `private` | Usable only inside this class |
| *(nothing)* | Usable only inside the same package. Common here, because it keeps details hidden |
| `final` | Set once and never changed |
| `static` | Belongs to the class itself, so you call it without creating an object: `VetResponse.from(vet)` |
| `void` | The method returns nothing |
| `var` | The compiler works out the type: `var name = "Ada"` is a `String` |

### Interfaces

An **interface** lists methods without saying how they work. A class then *implements* it:

```java
interface PasswordEncoder {
  String encode(CharSequence rawPassword);
}
```

Code that asks for a `PasswordEncoder` does not care which implementation it gets. Spring depends on this idea: it lets a library supply one version and you replace it with another.

### Records

A **record** is a short way to write a class that only holds data. This one line gives you a constructor, a method to read each value, `equals` and `toString`:

```java
public record BootstrapAdmin(String username, String password) {}

admin.username();   // note: username(), not getUsername()
```

Records cannot be changed after they are created. Example: [AuthProperties](services/auth-service/src/main/java/com/petcare/auth/AuthProperties.java).

### Generics

The `<...>` says what a type works with. `List<String>` is a list of strings, and `JpaRepository<Vet, UUID>` stores `Vet` objects that are identified by a `UUID`. The compiler then stops you from putting the wrong thing in.

### Lambdas

A **lambda** is a small function you pass to something else: parameters, an arrow, then the body.

```java
requests -> requests.anyRequest().authenticated()
```

Read it as: "given `requests`, do this with it". `VetResponse::from` is a **method reference**, short for `vet -> VetResponse.from(vet)`.

You will see lambdas everywhere in the security code. They are how you hand Spring a piece of configuration to run.

### Method chains and builders

Many libraries return an object from each call so that you can keep going:

```java
User.withUsername("ada")
    .password("...")
    .roles("USER")
    .build();
```

This is the **builder** pattern: set options one at a time, and `build()` creates the final object.

### Optional

`Optional<Vet>` means "a vet, or nothing". It forces you to handle the missing case instead of crashing on `null`:

```java
vets.findById(id)                              // Optional<Vet>
    .map(VetResponse::from)                    // convert it, if present
    .orElseThrow(VetNotFoundException::new);   // otherwise fail
```

### Streams

A **stream** processes a collection step by step. This simplified code from [AuthorizationServerConfig](services/auth-service/src/main/java/com/petcare/auth/AuthorizationServerConfig.java) turns `["ROLE_ADMIN", "OTHER"]` into `["ADMIN"]`:

```java
authorities.stream()
    .filter(a -> a.startsWith("ROLE_"))   // keep only matching items
    .map(a -> a.substring(5))             // change each item
    .toList();                            // collect the result
```

### Exceptions

An **exception** stops the normal flow. `throw` starts one, `try`/`catch` handles one, and `throws` after a method name warns that it may happen.

```java
try (var pem = location.getInputStream()) {   // closed automatically at the end
  ...
}
```

This form is **try-with-resources**. It closes files and connections even when something fails.

### Annotations

An **annotation** starts with `@` and attaches a label to a class, method or parameter. This is the key point many beginners miss: **an annotation does nothing by itself.** Something has to look for it. Spring reads `@Bean`, JUnit reads `@Test`, and Hibernate reads `@Entity`. When you meet a new one, ask "who reads this, and when?"

---

## 3. Just enough Gradle

Gradle turns source code into a running program. You start it through `gradlew`, a script that downloads the right Gradle version, so there is nothing to install apart from Java.

```bash
./gradlew :services:vets-service:bootRun    # run one service
./gradlew check                             # formatting and all tests (needs Docker)
./gradlew spotlessApply                     # format the code
```

On Windows PowerShell, write `.\gradlew`. A word like `check` is a **task**, and `:services:vets-service` is a **module**, one part of the project with its own build file.

### A build file

This is [the one for vets-service](services/vets-service/build.gradle.kts), slightly shortened:

```kotlin
plugins {
    id("petcare.postgres-conventions")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation(libs.springdoc.webmvc.ui)
}
```

- **`plugins`** adds abilities. This one is our own, from [`build-logic/`](build-logic/src/main/kotlin). It holds the setup every service needs, so it is written once.
- **`dependencies`** lists the libraries. Each is written as `group:name`, and Gradle downloads it.
- **`implementation`** means "needed to compile and to run". `testImplementation` is for tests only, and `runtimeOnly` is needed only while running, like the Postgres driver.
- **`libs.springdoc...`** points to [libs.versions.toml](gradle/libs.versions.toml), the single file with version numbers.
- **Why most lines have no version:** Spring publishes a list of versions that work together, called a **BOM**. We import it, and it fills them in.

A **starter** is a bundle. `spring-boot-starter-data-jpa` brings in Spring Data, Hibernate and everything they need. Adding a starter is usually how you add a feature.

The files ending in `.kts` are written in Kotlin, a different language from Java. You need very little of it.

### Where files go

| Folder | Contents |
|---|---|
| `src/main/java` | Your code |
| `src/main/resources` | Files that are not code: `application.yml`, SQL migrations |
| `src/test/java` | Fast tests |
| `src/integrationTest/java` | Tests that need a real database |

---

## 4. Spring's core ideas

If you understand this part, most Spring code becomes readable.

### The problem Spring solves

Objects need other objects. Without a framework, you connect them by hand:

```java
var dataSource = new HikariDataSource(...);
var repository = new VetRepositoryImpl(dataSource);
var service = new VetService(repository);
var controller = new VetController(service);
```

With hundreds of classes this becomes a large, fragile piece of code. Spring does it for you.

### Beans and the container

A **bean** is an object that Spring creates and manages. That is the whole definition. It is an ordinary object, and what makes it a bean is who created it.

The **container** (its type is `ApplicationContext`) is where Spring keeps all the beans. When the app starts, Spring:

1. finds out which beans are wanted,
2. works out which ones need which others,
3. creates them in the right order and hands each one what it needs.

### Dependency injection

Handing an object what it needs is **dependency injection**. You ask for things in the constructor, and Spring supplies them:

```java
@Service
class VetService {

  private final VetRepository vets;

  VetService(VetRepository vets) {   // Spring passes in the VetRepository bean
    this.vets = vets;
  }
}
```

You never write `new VetService(...)` in the app. In a test you can, and you can pass in a fake repository. That is a large part of why people like this style.

### Two ways to create a bean

**1. Put an annotation on your own class.** Spring searches your packages for these and creates one object of each. This search is called **component scanning**.

| Annotation | Use it for |
|---|---|
| `@Component` | Any class Spring should manage |
| `@Service` | Business logic |
| `@Repository` | Database access. Spring Data interfaces do not need it |
| `@RestController` | HTTP endpoints |
| `@Configuration` | A class that contains `@Bean` methods |

`@Service` is a `@Component` with a name that tells the reader more.

**2. Write a `@Bean` method.** Use this when the class belongs to a library, so you cannot put an annotation on it, or when creating it takes some work. From [UserConfig](services/auth-service/src/main/java/com/petcare/auth/UserConfig.java):

```java
@Configuration(proxyBeanMethods = false)
class UserConfig {

  @Bean
  UserDetailsManager userDetailsManager(DataSource dataSource) {
    return new JdbcUserDetailsManager(dataSource);
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }
}
```

How to read the first method:

- Spring calls it once, at startup.
- The **returned object** becomes a bean.
- The **parameter** is injected. We never created a `DataSource` ourselves; Spring Boot made one from the database settings.
- The bean's name is the method name, `userDetailsManager`.

`proxyBeanMethods = false` tells Spring that these methods do not call each other, so it can skip some extra work. When one bean needs another, ask for it as a parameter, as above.

**Rule of thumb:** your own class gets `@Service` or `@Component`; someone else's class gets a `@Bean` method.

### There is one of each

By default Spring creates **one** object per bean and shares it with everyone who asks. Many requests use it at the same time, so never keep data about a single request in a field:

```java
@Service
class BadService {
  private String currentUser;   // wrong: every request shares this field
}
```

Pass such values as method parameters. Fields should hold only other beans and fixed settings.

### What `@SpringBootApplication` does

It combines three annotations:

| Part | Effect |
|---|---|
| `@SpringBootConfiguration` | Marks this as the main configuration class |
| `@ComponentScan` | Searches **this package and those below it** for your beans |
| `@EnableAutoConfiguration` | Turns on Spring Boot's automatic setup |

The scan explains a classic beginner problem. A class in `com.petcare.vets.vet` is found by `vets-service`, but one in `com.petcare.other` is not.

### Auto-configuration

This is the "magic", and it is less mysterious than it looks. Spring Boot's libraries contain many ordinary configuration classes with **conditions** on them: *if this class is available and that setting exists, create this bean*.

Our own library does the same. From [ResourceServerSecurityAutoConfiguration](libs/service-security/src/main/java/com/petcare/security/ResourceServerSecurityAutoConfiguration.java):

```java
@AutoConfiguration(before = OAuth2ResourceServerAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({OAuth2ResourceServerAutoConfiguration.class, JwtAuthenticationConverter.class})
@ConditionalOnProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri")
@EnableMethodSecurity
public class ResourceServerSecurityAutoConfiguration {
```

In words: *if this is a web app, the OAuth library is present, and a key address is configured, then secure the API.* So `vets-service` is protected just by having this library and that setting.

`@ConditionalOnMissingBean` on a method means *only if nobody has made one already*. That is why you can replace nearly any default: define your own bean, and the automatic one steps aside.

Spring finds these classes through a [plain text file](libs/service-security/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports) that lists them, because component scanning does not look inside libraries.

### Settings: `application.yml`

Settings live in `src/main/resources/application.yml`, outside the code. Indentation shows nesting, so this sets `server.port`:

```yaml
server:
  port: ${SERVER_PORT:8081}
```

`${SERVER_PORT:8081}` means: use the environment variable `SERVER_PORT`, or 8081 if it is not set. Without a default, as in `${DB_PASSWORD}`, a missing value stops the app from starting.

**Profiles** are named groups of settings. With the profile `local` active, `application-local.yml` is loaded on top of `application.yml`. `bootRun` turns on `local` for you.

**To read settings in code**, use a record:

```java
@ConfigurationProperties("petcare.auth")
public record AuthProperties(
    Resource signingKeyLocation, boolean allowEphemeralSigningKey, BootstrapAdmin bootstrapAdmin) {
```

This takes everything under `petcare.auth`. The setting `allow-ephemeral-signing-key` fills `allowEphemeralSigningKey`, converted to a `boolean`. The record becomes a bean, so any class can ask for it. Something has to switch this on: `auth-service` has `@ConfigurationPropertiesScan` on its main class, and the security library uses `@EnableConfigurationProperties(...)`.

For a single value you may also see `@Value("${some.setting}")`. Prefer the record when there are several.

### Running code at startup

`ApplicationRunner` is an interface with one method, and Spring calls it once the app is ready. `auth-service` uses it to create the first admin user. The `@Bean` method returns a lambda, which *is* the runner:

```java
@Bean
ApplicationRunner bootstrapAdmin(UserDetailsManager users, ...) {
  return args -> {
    // runs once, after startup
  };
}
```

---

## 5. Build a feature

Now you will add vets to `vets-service`: create one, get one, list them. The path of a request will be:

```text
HTTP request
   │
   ▼
Security filters ──► 401 if there is no valid token
   │
   ▼
VetController        reads the request, checks the input      (HTTP)
   │  CreateVetRequest
   ▼
VetService           makes decisions                          (logic)
   │  Vet
   ▼
VetRepository        saves and loads                          (database)
   │
   ▼
PostgreSQL
```

Each layer only talks to the next one. Create the Java files in a new package, `com.petcare.vets.vet`, under `services/vets-service/src/main/java`. Import statements are left out below; your IDE adds them.

> Some names exist in several libraries. Choose `jakarta.persistence` for `Entity`, `Id` and `Table`, `org.springframework.data.domain` for `Page` and `Pageable`, and `org.springframework.transaction.annotation` for `Transactional`.

### Step 1: the table

Create `services/vets-service/src/main/resources/db/migration/V1__vets.sql` (two underscores):

```sql
CREATE TABLE vets (
    id         uuid         NOT NULL PRIMARY KEY,
    first_name varchar(100) NOT NULL,
    last_name  varchar(100) NOT NULL,
    specialty  varchar(100)
);
```

**Flyway** runs this file once, when the service starts, and remembers that it did. Never edit it after it has run on a shared database; add a `V2__...sql` instead.

### Step 2: the entity

An **entity** is a class that matches a table. One object is one row. `Vet.java`:

```java
@Entity
@Table(name = "vets")
class Vet {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private String firstName;
  private String lastName;
  private String specialty;

  protected Vet() {}

  Vet(String firstName, String lastName, String specialty) {
    this.firstName = firstName;
    this.lastName = lastName;
    this.specialty = specialty;
  }

  UUID getId() {
    return id;
  }

  String getFirstName() {
    return firstName;
  }

  String getLastName() {
    return lastName;
  }

  String getSpecialty() {
    return specialty;
  }
}
```

- **`@Entity`** tells Hibernate, the library that turns objects into SQL, to manage this class.
- **`@Table`** names the table.
- **`@Id`** marks the primary key, and **`@GeneratedValue`** creates its value for you.
- `firstName` matches the column `first_name` automatically.
- **The empty constructor** is for Hibernate, which creates an empty object and then fills it in when it loads a row.

Three names that get mixed up: **JPA** is the standard that defines these annotations, **Hibernate** is the library that does the work, and **Spring Data JPA** saves you from writing the repository.

### Step 3: the repository

`VetRepository.java`:

```java
interface VetRepository extends JpaRepository<Vet, UUID> {}
```

That is complete. Spring Data writes the class behind it at startup, with `save`, `findById`, `findAll`, `deleteById` and more. It can even build queries from method names. Adding `List<Vet> findByLastName(String lastName);` would work without any SQL.

### Step 4: the DTOs

A **DTO** (data transfer object) describes what goes into or out of the API. Keeping it separate from the entity means that changing the table does not break clients, and private fields do not leak out.

`CreateVetRequest.java`, coming in:

```java
record CreateVetRequest(
    @NotBlank @Size(max = 100) String firstName,
    @NotBlank @Size(max = 100) String lastName,
    @Size(max = 100) String specialty) {}
```

`VetResponse.java`, going out:

```java
record VetResponse(UUID id, String firstName, String lastName, String specialty) {

  static VetResponse from(Vet vet) {
    return new VetResponse(
        vet.getId(), vet.getFirstName(), vet.getLastName(), vet.getSpecialty());
  }
}
```

`@NotBlank` and `@Size` are validation rules. They are checked only where something asks for it, which happens in step 7.

### Step 5: an error

`VetNotFoundException.java`:

```java
class VetNotFoundException extends ResponseStatusException {

  VetNotFoundException() {
    super(HttpStatus.NOT_FOUND, "Vet not found");
  }
}
```

`extends` means it *is a* `ResponseStatusException` with some values filled in. Spring turns it into a 404 response, so you do not write any code for that. `super(...)` calls the constructor of the class it extends.

### Step 6: the service

`VetService.java`:

```java
@Service
class VetService {

  private final VetRepository vets;

  VetService(VetRepository vets) {
    this.vets = vets;
  }

  @Transactional(readOnly = true)
  public Page<VetResponse> list(Pageable pageable) {
    return vets.findAll(pageable).map(VetResponse::from);
  }

  @Transactional(readOnly = true)
  public VetResponse get(UUID id) {
    return vets.findById(id).map(VetResponse::from).orElseThrow(VetNotFoundException::new);
  }

  @Transactional
  public VetResponse create(CreateVetRequest request) {
    var vet = new Vet(request.firstName(), request.lastName(), request.specialty());
    return VetResponse.from(vets.save(vet));
  }
}
```

**`@Transactional`** makes everything in the method succeed or fail together. If an exception such as `VetNotFoundException` escapes, the database changes are undone. `readOnly = true` tells the database layer that nothing will be written.

It is worth knowing how this works, because it explains a common surprise. Spring does not put your object directly into the controller. It wraps it in a **proxy**, an object that looks the same but starts a transaction, calls your method, and then commits. If one method in `VetService` calls another method of the *same* class, that call does not go through the proxy, and the second method's `@Transactional` is ignored.

`Page` and `Pageable` handle paging, so a list never returns a million rows.

### Step 7: the controller

`VetController.java`:

```java
@RestController
@RequestMapping("/api/vets")
class VetController {

  private final VetService vetService;

  VetController(VetService vetService) {
    this.vetService = vetService;
  }

  @GetMapping
  PagedModel<VetResponse> list(Pageable pageable) {
    return new PagedModel<>(vetService.list(pageable));
  }

  @GetMapping("/{id}")
  VetResponse get(@PathVariable UUID id) {
    return vetService.get(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @PreAuthorize("hasRole('ADMIN')")
  VetResponse create(@Valid @RequestBody CreateVetRequest request) {
    return vetService.create(request);
  }
}
```

| Code | Meaning |
|---|---|
| `@RestController` | Handles web requests; returned objects are written as JSON |
| `@RequestMapping("/api/vets")` | The start of every address in this class |
| `@GetMapping`, `@PostMapping` | Which HTTP method, and the rest of the address |
| `@PathVariable` | Take the value from the address: `/api/vets/`**`123`** |
| `@RequestBody` | Read the JSON body into this object |
| `@Valid` | Check the rules on the DTO first; answer 400 if they fail |
| `@ResponseStatus` | The status code when it succeeds, here 201 |
| `@PreAuthorize` | Only for users with this role; answer 403 otherwise |
| `Pageable` | Filled from `?page=0&size=20&sort=lastName` |

The controller contains no logic. It translates between HTTP and Java, and the service does the rest.

### Step 8: a test

Create `VetApiTest.java` in `services/vets-service/src/integrationTest/java/com/petcare/vets/`:

```java
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class VetApiTest {

  private static final String ADA =
      """
      {"firstName": "Ada", "lastName": "Perera", "specialty": "surgery"}
      """;

  @Autowired private MockMvc mvc;

  @Test
  void adminCanCreateAVet() throws Exception {
    mvc.perform(createVet(ADA).with(admin()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.lastName").value("Perera"));
  }

  @Test
  void otherUsersCannot() throws Exception {
    mvc.perform(createVet(ADA).with(jwt())).andExpect(status().isForbidden());
  }

  @Test
  void firstNameIsRequired() throws Exception {
    mvc.perform(createVet("{\"lastName\": \"Perera\"}").with(admin()))
        .andExpect(status().isBadRequest());
  }

  private static MockHttpServletRequestBuilder createVet(String json) {
    return post("/api/vets").contentType(MediaType.APPLICATION_JSON).content(json);
  }

  private static RequestPostProcessor admin() {
    return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
  }
}
```

- **`@SpringBootTest`** starts the whole application for the test.
- **`@AutoConfigureMockMvc`** provides `MockMvc`, which sends requests without a real network.
- **`@Import(PostgresTestConfiguration.class)`** adds [a bean](libs/test-support/src/main/java/com/petcare/test/PostgresTestConfiguration.java) that starts Postgres in Docker. `@ServiceConnection` on that bean points the app at it.
- **`@Autowired`** injects a bean into a field. Use it in tests; in normal code, use the constructor.
- **`jwt()`** pretends that a user with a token is logged in.
- **`"""`** starts a text block, a string over several lines.

The helper methods come from static imports. If the IDE does not find them, add these:

```java
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
```

### Step 9: run it

```bash
./gradlew spotlessApply :services:vets-service:check
```

You now have a complete REST API. To see it running, start Postgres and `vets-service` as the README describes, and open <http://localhost:8081/swagger-ui.html>.

### Exercises

Try these in order. Each one uses something you have just seen.

1. Add an address that deletes a vet, for admins only. *Hint: `@DeleteMapping("/{id}")`.*
2. Add a `phone` field. *Hint: you need a `V2__...sql` file, the entity, both DTOs and the service.*
3. Find vets by last name with `/api/vets/search?lastName=Perera`. *Hint: `@RequestParam`, and a method name in the repository.*
4. Refuse two vets with the same first and last name, with status 409. *Hint: `existsBy...` in the repository, and a new exception. Which layer should decide?*
5. Remove `@Service` from `VetService` and start the app. Read the error, then put it back.

---

## 6. Security

### Two questions

- **Authentication:** who are you? If this fails, the answer is **401**.
- **Authorization:** are you allowed to do this? If this fails, the answer is **403**.

### Tokens

A user logs in at `auth-service` and receives a **JWT**, a signed piece of text that says who they are:

```json
{
  "sub": "admin",
  "aud": "petcare-api",
  "iss": "http://localhost:8084",
  "roles": ["USER", "ADMIN"],
  "exp": 1798300000
}
```

The app sends it with every request as `Authorization: Bearer <token>`. `auth-service` signs tokens with a **private key** that only it has. Other services check the signature with the matching **public key**. So they can trust a token without asking `auth-service` each time, and nobody can change a token without breaking its signature.

Two standard ways to get one are configured here:

| Flow | Used by |
|---|---|
| **Authorization code with PKCE** | A person logging in through a browser |
| **Client credentials** | A service calling another service, with no person involved |

### The filter chain

Before a request reaches your controller, it passes through a list of filters. Each can stop it. You describe the list with a `SecurityFilterChain` bean:

```java
return http.authorizeHttpRequests(requests ->
        requests
            .requestMatchers("/swagger-ui/**").permitAll()   // open to all
            .anyRequest().authenticated())                   // everything else needs a login
    .oauth2ResourceServer(oauth2 -> oauth2.jwt(...))         // accept JWTs
    .csrf(AbstractHttpConfigurer::disable)
    .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
    .build();
```

- **Order matters.** The first rule that matches wins, so `anyRequest()` comes last.
- **`STATELESS`** means the server does not remember logins. Each request must bring its token.
- **CSRF** protection guards against other websites misusing a browser's cookies. These APIs use a header instead of cookies, so it is not needed. `auth-service` and `admin-service` have login pages that use cookies, so there it stays on.

An app can have several chains. `@Order` decides which is asked first, and `securityMatcher` limits a chain to certain addresses. That is how `/actuator/**` can have its own login.

### Who is calling?

Ask for the token as a parameter:

```java
@GetMapping("/me")
String me(@AuthenticationPrincipal Jwt jwt) {
  return jwt.getSubject();
}
```

Use this to return only what belongs to the caller. A valid token proves who someone is, not that they may see every record. Forgetting that check is one of the most common security mistakes in APIs.

### Passwords

Passwords are never stored as they are. `PasswordEncoder` turns one into a **hash**, which cannot be turned back, and at login the hashes are compared.

---

## 7. Reading the auth code

`auth-service` is the most advanced code here. You do not need to write anything like it yet, but you know enough to follow it. Read the files in this order:

**1. [AuthProperties](services/auth-service/src/main/java/com/petcare/auth/AuthProperties.java)** holds the settings, as a record.

**2. [UserConfig](services/auth-service/src/main/java/com/petcare/auth/UserConfig.java)** has three beans: where users are stored, how passwords are hashed, and the startup code that creates the first admin. It catches `DuplicateKeyException` because two copies of the service might start together and both try to create that user.

**3. [SigningKeyConfig](services/auth-service/src/main/java/com/petcare/auth/SigningKeyConfig.java)** provides the key that signs tokens. It loads one from a file. If there is none and the settings allow it, it generates a temporary one, and otherwise it refuses to start. `(RSAPublicKey)` in front of a value is a **cast**: it tells the compiler the exact type. The cryptography calls are standard recipes that nobody writes from memory.

**4. [AuthorizationServerConfig](services/auth-service/src/main/java/com/petcare/auth/AuthorizationServerConfig.java)** has:
- two filter chains, `@Order(1)` for the OAuth addresses and `@Order(2)` for the login page
- two beans that store issued tokens in the database
- `accessTokenCustomizer`, which returns a lambda that Spring calls for every new token, to add the audience and the user's roles

**5. [application.yml](services/auth-service/src/main/resources/application.yml)** declares who may ask for tokens, under `client:`.

The [SQL files](services/auth-service/src/main/resources/db/migration) create the tables. All but the first are supplied by the libraries.

**Now look at what is missing.** No code handles `/login` or `/oauth2/token`. The library brings those, and this code only supplies the parts that differ: users, keys, storage and extra token content. Most Spring code works like this. You fill in the gaps of something that already exists.

---

## 8. Annotation reference

### Already in this repo

| Annotation | What it does |
|---|---|
| `@SpringBootApplication` | Marks the main class; turns on scanning and automatic setup |
| `@Configuration` | This class contains `@Bean` methods |
| `@Bean` | The object this method returns is managed by Spring |
| `@Order` | Position when there are several beans of a kind; lower goes first |
| `@ConfigurationProperties` | Fill this class from settings |
| `@ConfigurationPropertiesScan` | Find those classes automatically |
| `@EnableConfigurationProperties` | Register one of those classes by name |
| `@DefaultValue` | The value to use when a setting is missing |
| `@EnableMethodSecurity` | Makes `@PreAuthorize` work |
| `@EnableAdminServer` | Turns the app into a Spring Boot Admin server |
| `@AutoConfiguration` | Setup that a library offers to the apps using it |
| `@ConditionalOnClass` | Only if this class is available |
| `@ConditionalOnProperty` | Only if this setting exists |
| `@ConditionalOnMissingBean` | Only if there is no such bean yet |
| `@ConditionalOnWebApplication` | Only in a web app |

### Used when you write features

| Annotation | What it does |
|---|---|
| `@Component`, `@Service`, `@Repository` | Create a bean from this class |
| `@RestController`, `@RequestMapping` | Handle HTTP requests |
| `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` | One HTTP method and address |
| `@PathVariable`, `@RequestParam`, `@RequestBody` | Read from the address, the `?query`, or the JSON body |
| `@ResponseStatus` | Status code to answer with |
| `@Valid`, `@NotBlank`, `@NotNull`, `@Size`, `@Email` | Check input |
| `@PreAuthorize` | Who may call this method |
| `@AuthenticationPrincipal` | The logged-in user |
| `@Transactional` | All database changes succeed or none do |
| `@Entity`, `@Table`, `@Id`, `@GeneratedValue`, `@Column` | Map a class to a table |
| `@Value` | Inject one setting |
| `@RestControllerAdvice`, `@ExceptionHandler` | Handle errors for all controllers in one place |

### In tests

| Annotation | What it does |
|---|---|
| `@Test` | This method is a test (JUnit) |
| `@SpringBootTest` | Start the whole app |
| `@AutoConfigureMockMvc` | Provide `MockMvc` for sending requests |
| `@Import` | Add an extra configuration class |
| `@TestConfiguration` | A configuration class for tests only |
| `@ServiceConnection` | Connect the app to this test container |
| `@Autowired` | Inject a bean into this field |
| `@WebMvcTest` | Start only the web layer, which is faster |
| `@MockitoBean` | Replace a bean with a fake one |

---

## 9. When something breaks

Spring errors are long. **Start from the bottom:** the last `Caused by:` is usually the real reason.

| You see | It usually means |
|---|---|
| `required a bean of type 'X' that could not be found` | An annotation is missing, or the class is outside the scanned package |
| `Could not resolve placeholder 'DB_URL'` | A setting is missing. Did you start with the `local` profile? |
| `Schema validation: missing table` or `missing column` | The entity and the database differ. Add a migration |
| `Migration checksum mismatch` | Someone edited a migration that had already run |
| `Connection to localhost:5432 refused` | Postgres is not running: `docker compose up -d` |
| `Port 8081 was already in use` | The service is already running somewhere |
| 401 | No token, or an invalid or expired one |
| 403 | The token is fine, but the role is missing |
| `spotlessJavaCheck` failed | Run `./gradlew spotlessApply` |

Useful ways to look inside:

- **Ctrl+click** any class or annotation in IntelliJ to read its source.
- **Set a breakpoint** and start the service in debug mode, with the environment variable `SPRING_PROFILES_ACTIVE=local`.
- **See what was configured automatically, and why:** `./gradlew :services:vets-service:bootRun --args="--debug"`

---

## 10. What to learn next

In this order:

1. **Finish the exercises in part 5.** Writing code teaches more than reading it.
2. **Java collections, streams and exceptions**, on [dev.java/learn](https://dev.java/learn/).
3. **Relations between entities** (`@ManyToOne`, `@OneToMany`), and why loading them can cause too many queries, known as the "N+1 problem".
4. **Testing with Mockito**, to test a service without a database.
5. **Error handling** with `@RestControllerAdvice`.
6. **Transactions** in more depth.

Good sources: the [Spring guides](https://spring.io/guides), which are short and practical, and the [Spring Boot reference](https://docs.spring.io/spring-boot/reference/), for looking things up.

### Check yourself

You have the essentials when you can answer these without looking:

1. What makes an object a bean?
2. When do you write a `@Bean` method instead of using `@Service`?
3. How does `VetController` get its `VetService`?
4. Why is it dangerous to keep request data in a field of a service?
5. Where does the `DataSource` in `UserConfig` come from?
6. Why does the API return `VetResponse` and not `Vet`?
7. What is the difference between 401 and 403?

<details>
<summary>Answers</summary>

1. Spring created it and manages it.
2. When the class comes from a library, or creating it takes extra steps.
3. Spring passes it to the constructor.
4. All requests share the one object, so users could see each other's data.
5. Spring Boot's auto-configuration creates it from the `spring.datasource` settings.
6. So that the table and the API can change separately, and nothing leaks by accident.
7. 401: we do not know who you are. 403: we know, but you may not do this.

</details>
