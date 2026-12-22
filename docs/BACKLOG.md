# Backlog

Problemi aperti emersi dall'analisi del repository del 20/12/2026, ciascuno con la correzione proposta e il modo per verificarla. I numeri di riga si riferiscono al codice al momento dell'analisi. Quando un punto è risolto, va tolto da questo file e va aggiornata la documentazione collegata.

Ogni punto ha un codice formato da una lettera, che indica la sezione, e da un numero progressivo dentro la sezione. Le lettere sono le iniziali inglesi delle sezioni:

| Lettera | Significato | Sezione |
| --- | --- | --- |
| D | *Dependencies* | Aggiornamento a Spring Boot 4.2.1 |
| H | *High* | Alta priorità |
| M | *Medium* | Media priorità |
| L | *Low* | Bassa priorità |
| B | *Build* | Build |

I codici non cambiano quando un punto viene risolto e tolto, quindi nella numerazione possono esserci dei buchi.

- [Riepilogo](#riepilogo)
- [Aggiornamento a Spring Boot 4.2.1](#aggiornamento-a-spring-boot-421)
- [Alta priorità](#alta-priorità)
- [Media priorità](#media-priorità)
- [Bassa priorità](#bassa-priorità)
- [Build](#build)
- [Ordine consigliato](#ordine-consigliato)

---

## Riepilogo

| ID | Problema | Impatto | Lavoro |
| --- | --- | --- | --- |
| [D1](#d1-eseguire-i-test) | Eseguire i test sulle nuove versioni | Aggiornamento delle dipendenze non verificato | Piccolo |
| [D2](#d2-controllare-le-pagine-scalar-e-swagger-ui) | Controllare le pagine Scalar e Swagger UI | La UI di Scalar passa da 0.8.0 a 0.12.3 | Piccolo |
| [D3](#d3-commit-dellaggiornamento) | Commit dell'aggiornamento | `pom.xml` modificato ma non committato | Piccolo |
| [H2](#h2-endpoint-soap-senza-autenticazione) | Endpoint SOAP senza autenticazione | Chiunque può leggere lo storico di audit | Piccolo |
| [H3](#h3-bearer-token-scritti-nei-log) | Bearer token scritti nei log | Credenziali nei file di log e in Loki | Piccolo |
| [M1](#m1-laudit-si-fida-dellheader-x-forwarded-for) | L'audit si fida dell'header `X-Forwarded-For` | IP falsificabili; un header lungo blocca tutte le scritture sui libri | Piccolo |
| [M2](#m2-il-mapper-dei-libri-copia-lid-dal-body) | Il mapper dei libri copia l'id dal body | HTTP 500 con id non valido o modificato | Piccolo |
| [M3](#m3-cancellazione-degli-item-non-sicura) | Cancellazione degli item non sicura | HTTP 500, validazione sbagliata, item di altri ordini cancellabili | Medio |
| [M4](#m4-messaggi-kafka-inviati-prima-del-commit) | Messaggi Kafka inviati prima del commit | Item persi senza retry | Grande |
| [M5](#m5-lupload-csv-non-controlla-i-duplicati) | L'upload CSV non controlla i duplicati | HTTP 500 invece di un errore per riga | Medio |
| [M6](#m6-barcode-usato-nel-nome-di-un-file) | Barcode usato nel nome di un file | File scritti fuori dalla cartella dei CSV | Piccolo |
| [L1](#l1-lavvio-dipende-da-wiremock-e-mailpit) | L'avvio dipende da Wiremock e Mailpit | L'app non parte; email in log e span | Piccolo |
| [L2](#l2-jacoco-senza-soglie-di-copertura) | JaCoCo senza soglie di copertura | CLAUDE.md promette un controllo che non esiste | Piccolo |
| [L3](#l3-serializer-kafka-json-deprecati) | Serializer Kafka JSON deprecati | Rimozione in una futura versione di spring-kafka | Piccolo |
| [L4](#l4-utente-grafana-nella-migrazione-v2) | Utente Grafana nella migrazione V2 | Password vuota, PostgreSQL in modalità `trust` | Medio |
| [L6](#l6-stack-trace-nelle-risposte-di-errore) | Stack trace nelle risposte di errore | Dettagli interni esposti | Piccolo |
| [L8](#l8-modalità-native-inutilizzabile) | Modalità `native` inutilizzabile | Codice morto nell'entrypoint | Piccolo |
| [L10](#l10-chiavi-di-firma-di-keycloak-nel-repository) | Chiavi di firma di Keycloak nel repository | Chi ha il repository può firmare token validi | Piccolo |
| [B1](#b1-versioni-minime-di-maven-e-java-non-verificate) | Versioni minime di Maven e Java non verificate | Errori poco chiari con strumenti vecchi | Piccolo |
| [B2](#b2-repository-superflui-in-settingsxml) | Repository superflui in `settings.xml` | Build più lente, scansioni delle versioni rumorose | Piccolo |

---

## Aggiornamento a Spring Boot 4.2.1

Il [pom.xml](../pom.xml) è già aggiornato:

- `spring-boot-starter-parent` da 4.2.0 a 4.2.1 (patch release di Spring Framework, Security, Data, Kafka, WS, Hibernate, Jetty, Micrometer, driver PostgreSQL, Logback e Jackson);
- `org.springdoc.version` da 3.2.1 a 3.3.0;
- `jaxb2-maven-plugin.version` da 4.3.0 a 4.3.1.

`mvn clean test-compile` e `mvn spotless:check` passano, e le classi JAXB rigenerate con il nuovo plugin sono identiche alle precedenti, a parte la data di generazione.

### D1. Eseguire i test

**Problema.** I test non sono stati eseguiti sulle nuove versioni, perché richiedono l'infrastruttura locale.

**Soluzione.** Avviare l'infrastruttura, caricare le variabili d'ambiente e lanciare la build con i test:

```bash
podman compose --project spring-lessons --env-file ./collections/.env --file ./collections/compose-env.yaml up --force-recreate --remove-orphans --detach
set -a && . collections/.env && set +a
mvn verify --file pom.xml --settings settings.xml
```

Per ogni test che fallisce, verificare se fallisce anche con Spring Boot 4.2.0, per distinguere le regressioni dai fallimenti che c'erano già.

### D2. Controllare le pagine Scalar e Swagger UI

**Problema.** SpringDoc 3.3.0 porta la UI di Scalar da 0.8.0 a 0.12.3 e Swagger UI da 5.35.1 a 5.36.0.

**Soluzione.** Avviare l'applicazione con `mvn spring-boot:run --file pom.xml --settings settings.xml -Dspring-boot.run.profiles=default,linux`, poi verificare che le pagine rispondano:

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8888/spring-app/scalar
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8888/spring-app/swagger-ui/index.html
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8888/spring-app/v3/api-docs
```

Poi aprire le due pagine nel browser e provare una chiamata autorizzata con il flusso client credentials.

### D3. Commit dell'aggiornamento

**Soluzione.** Quando D1 e D2 sono superati, fare il commit del `pom.xml` con la skill `/commit-conventional`, usando il tipo `build(setup)` come nel precedente aggiornamento di Spring Boot (commit `5545ba7`).

---

## Alta priorità

### H2. Endpoint SOAP senza autenticazione

**Dove:** [SecurityConfig.java:20](../src/main/java/com/personal/springlessons/config/SecurityConfig.java#L20), [PlatformHistoryEndpoint.java:31](../src/main/java/com/personal/springlessons/endpoint/PlatformHistoryEndpoint.java#L31)

**Problema.** La catena di sicurezza non ha regole `authorizeHttpRequests`: l'applicazione è protetta solo dai `@PreAuthorize` dei controller REST. L'endpoint SOAP non ne ha, e `PlatformHistoryEndpointTest` lo chiama senza token e passa. Chiunque può leggere lo storico di audit di un libro: indirizzo IP, client id e utente di ogni modifica.

**Soluzione.** Aggiungere una regola sugli URL nella catena di sicurezza, che copre anche gli endpoint SOAP futuri:

```java
import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.pathPattern;

http.authorizeHttpRequests(auth -> auth
    .requestMatchers(pathPattern(HttpMethod.GET, "/ws-soap/*.wsdl")).permitAll()
    .requestMatchers(pathPattern("/ws-soap/**")).hasAuthority("SCOPE_books:get")
    .anyRequest().permitAll())
```

- Va usato il metodo statico `pathPattern(...)`. Spring Boot 4.2 configura il builder dei matcher con `spring.mvc.servlet.path` (`/spring-app`) come base, quindi `requestMatchers("/ws-soap/**")` corrisponderebbe a `/spring-app/ws-soap/**` e mai al servlet SOAP, che è montato su `/ws-soap/*`.
- `anyRequest().permitAll()` lascia invariato tutto il resto: endpoint REST protetti dai `@PreAuthorize`, Swagger, Scalar e actuator. La stessa catena vale anche sulla porta di management 8889.
- Si può riusare lo scope `books:get`, che dà già accesso agli stessi dati tramite `GET /books`, oppure aggiungere uno scope dedicato `books:history` all'export del realm Keycloak.
- L'actuator `env` maschera già i valori per default, ma `beans` e `mappings` rivelano la struttura interna. Nel profilo runtime, ridurre `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` ([compose-app.yaml:47](../collections/compose-app.yaml#L47)) a `health,info,prometheus,sbom`.

**Verifica.** Far inviare un token a `PlatformHistoryEndpointTest`, con un `WebServiceMessageCallback` che aggiunge l'header `Authorization` tramite `TransportContextHolder` e `HeadersAwareSenderWebServiceConnection.addRequestHeader`. Aggiungere due test: senza token risponde 401, con `client-id-test-no-permission` risponde 403.

### H3. Bearer token scritti nei log

**Dove:** [FailureAuthenticationEvent.java:20](../src/main/java/com/personal/springlessons/component/event/FailureAuthenticationEvent.java#L20), [HttpServerLoggingFilter.java:92](../src/main/java/com/personal/springlessons/component/filter/HttpServerLoggingFilter.java#L92), [HttpClientInterceptor.java:38](../src/main/java/com/personal/springlessons/component/interceptor/HttpClientInterceptor.java#L38), [logback-spring.xml:7](../src/main/resources/logback-spring.xml#L7), [compose-app.yaml:140](../collections/compose-app.yaml#L140)

**Problema.** `FailureAuthenticationEvent` logga la richiesta di autenticazione. In Spring Security 7.2 il suo `toString()` include il principal, che per un `BearerTokenAuthenticationToken` è il token in chiaro. Il messaggio è a livello `TRACE`, che è il livello di default del package dell'applicazione sia in `logback-spring.xml` sia in compose, e l'appender OpenTelemetry lo invia a Loki. Inoltre `HttpServerLoggingFilter` logga tutti gli header della richiesta, compreso `Authorization`; il filtro è attivo in compose e nei test.

**Soluzione.**

1. Loggare solo il tipo della richiesta. Non sostituirlo con `getName()`: per questo tipo di token il nome è il token stesso.

   ```java
   Authentication request = failures.getException().getAuthenticationRequest();
   log.debug("Failure authentication request type: '{}'",
       request != null ? request.getClass().getSimpleName() : "n/a");
   ```

2. Mascherare gli header sensibili in `HttpServerLoggingFilter.getHeadersAsString` (riga 158) e in `HttpClientInterceptor`, con un helper condiviso in `Methods`:

   ```java
   private static final Set<String> SENSITIVE_HEADERS =
       Set.of("authorization", "proxy-authorization", "cookie", "set-cookie");
   // ...
   String headerValue = SENSITIVE_HEADERS.contains(headerName.toLowerCase(Locale.ROOT))
       ? "******" : Objects.toString(headerValueResolver.apply(headerName), "");
   ```

3. Portare il livello di default a `INFO` in `logback-spring.xml` e in `compose-app.yaml`.

**Verifica.** Un test del filtro con `OutputCaptureExtension` invia `Authorization: Bearer abc.def` e verifica che `abc.def` non compaia nell'output.

---

## Media priorità

### M1. L'audit si fida dell'header X-Forwarded-For

**Dove:** [CustomRevisionEntityListener.java:64](../src/main/java/com/personal/springlessons/model/entity/revision/CustomRevisionEntityListener.java#L64), [V6__create_revinfo.sql:8](../src/main/resources/db/migration/V6__create_revinfo.sql#L8)

**Problema.** L'IP registrato nell'audit è il primo valore di `X-Forwarded-For`, quindi qualsiasi client può falsificarlo. La colonna è `VARCHAR(45)`: un header più lungo, per esempio una catena di tre o quattro proxy, fa fallire l'inserimento della revisione e tutte le scritture sui libri rispondono 500.

**Soluzione.** Fidarsi degli header inoltrati è una scelta di deploy, non del codice:

- usare solo `request.getRemoteAddr()`;
- dietro un reverse proxy, impostare `server.forward-headers-strategy=native` solo nel profilo runtime, e configurare il proxy perché sovrascriva l'header invece di accodarvi valori;
- validare il valore prima di salvarlo:

```java
private static final Pattern IP_LITERAL = Pattern.compile("^[0-9A-Fa-f:.]{2,45}$");

private String resolveIpAddress(HttpServletRequest request) {
  String ip = request.getRemoteAddr();
  String result = ip != null && IP_LITERAL.matcher(ip).matches()
      ? ip : Constants.S_UNKNOWN_IP_ADDRESS;
  log.debug("Resolved IP address: '{}'", result);
  return result;
}
```

**Verifica.** `POST /books` con un `X-Forwarded-For` di 100 caratteri risponde 201, e lo storico SOAP mostra `127.0.0.1`.

### M2. Il mapper dei libri copia l'id dal body

**Dove:** [IBooksMapper.java:17](../src/main/java/com/personal/springlessons/component/mapper/IBooksMapper.java#L17), [IBooksMapper.java:24](../src/main/java/com/personal/springlessons/component/mapper/IBooksMapper.java#L24)

**Problema.** I metodi generati `mapEntity` e `update` copiano l'`id` del body della richiesta sull'entità. Un body con `"id":"abc"` solleva una `IllegalArgumentException` e risponde 500; una `PUT` con un id nel body diverso da quello del path fa rifiutare a Hibernate la modifica dell'identificativo, di nuovo con 500.

**Soluzione.** Ignorare l'id in ingresso:

```java
@Mapping(target = "id", ignore = true)
BooksEntity mapEntity(BookDTO source, Channel channel);

@Mapping(target = "id", ignore = true)
@Mapping(source = "channel", target = "channel")
BooksEntity update(BookDTO source, Channel channel, @MappingTarget BooksEntity target);
```

- Compila con la configurazione attuale, che ignora già le proprietà sorgente non mappate.
- Le risposte continuano a contenere l'id, e anche l'upload CSV non potrà più impostare gli id.
- Aggiungere `@Schema(accessMode = Schema.AccessMode.READ_ONLY)` su `BookDTO.id` per documentarlo.
- Rifiutare una `PUT` con un id diverso (400) è un'alternativa, ma ignorarlo è più semplice e comune.

**Verifica.** `POST` con `"id":"abc"` risponde 201 con un id generato; `PUT` con un id diverso nel body risponde 200 e l'id non cambia.

### M3. Cancellazione degli item non sicura

**Dove:** [ItemsService.java:78](../src/main/java/com/personal/springlessons/service/items/ItemsService.java#L78), [ItemsService.java:153](../src/main/java/com/personal/springlessons/service/items/ItemsService.java#L153), [IItemsRestController.java:73](../src/main/java/com/personal/springlessons/controller/items/IItemsRestController.java#L73), [ItemsKafkaListener.java:109](../src/main/java/com/personal/springlessons/component/kafka/ItemsKafkaListener.java#L109)

**Problema.**

- Senza l'`id` dell'ordine, `notifyKafkaItems` solleva una `NullPointerException`, perché Micrometer rifiuta i valori null negli span, e il client riceve 500.
- La validazione richiede `name`, `price` e `barcode`, che in cancellazione non servono, e non richiede gli id.
- Un item senza `id` viene scartato senza errori, e il client riceve comunque 204.
- Il listener ignora l'id dell'ordine: basta conoscere l'id di un item per cancellarlo da qualsiasi ordine.

**Soluzione.** Aggiungere un gruppo di validazione per la cancellazione, così le regole dell'upload non cambiano:

- creare il marker `public interface OnDelete {}`;
- su `ItemDTO.id` e `OrderItemsDTO.id`: `@NotBlank` e `@Pattern` con una regex UUID, entrambi con `groups = OnDelete.class`;
- su `OrderItemsDTO.items`: `@NotEmpty` e `@Size` con `groups = {Default.class, OnDelete.class}`;
- in `IItemsRestController.delete`: sostituire `@Valid` con `@Validated(OnDelete.class)`; l'upload mantiene `@Valid`;
- nel listener: cercare l'item con `findByIdAndOrderItemsEntityId(idItem, idOrder)` invece di `findById`.

Volendo, si può rispondere 202 invece di 204, perché la cancellazione è asincrona; meglio farlo in una nuova versione dell'API, per non rompere i client esistenti.

**Verifica.** Senza id dell'ordine risponde 400; un item senza id risponde 400; un item di un altro ordine non viene cancellato.

### M4. Messaggi Kafka inviati prima del commit

**Dove:** [ItemsService.java:52](../src/main/java/com/personal/springlessons/service/items/ItemsService.java#L52), [ItemsService.java:163](../src/main/java/com/personal/springlessons/service/items/ItemsService.java#L163), [ItemsKafkaListener.java:46](../src/main/java/com/personal/springlessons/component/kafka/ItemsKafkaListener.java#L46)

**Problema.** L'upload salva l'ordine e invia un messaggio per ogni item nella stessa transazione, e l'invio è asincrono. Se il consumer elabora un messaggio prima del commit, l'inserimento dell'item viola la foreign key. Il listener ha `attempts = 1` e nessuna dead-letter topic, quindi il messaggio va perso mentre il client ha già ricevuto 200. Se la transazione va in rollback dopo gli invii, i messaggi si riferiscono a un ordine che non esiste. È una deduzione dal codice, non è stato riprodotto.

**Soluzione.** Inviare i messaggi dopo il commit:

```java
// ItemsService.upload, al posto di notifyKafkaItems nel ciclo
List<KafkaMessageItemDTO> messages = order.getItems().stream()
    .map(i -> this.buildKafkaMessage(i, ItemStatus.UPLOAD, saved.getId().toString()))
    .toList();
this.applicationEventPublisher.publishEvent(new ItemsMessagesEvent(messages));
```

```java
@Component
public class ItemsKafkaPublisher {
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void publish(ItemsMessagesEvent event) {
    event.messages().forEach(m -> this.notifyKafkaItems(m, Constants.TOPIC_ITEMS));
  }
}
```

Il listener gira nello stesso thread, quindi il contesto di tracing resta. Rimane un caso scoperto: se l'applicazione cade tra il commit e gli invii, l'ordine resta senza item. Solo una outbox transazionale lo chiude.

Lato consumer, aggiungere i retry e una dead-letter topic:

```java
@RetryableTopic(attempts = "3", backOff = @BackOff(delay = 1000, multiplier = 2),
    dltStrategy = DltStrategy.FAIL_ON_ERROR, exclude = DuplicatedBarcodeException.class,
    retryTopicSuffix = "-upload-retry", dltTopicSuffix = "-upload-dlt")
```

- Aggiungere un metodo `@DltHandler` che logga il messaggio fallito.
- Usare suffissi distinti per i due listener, perché entrambi leggono `topic-items` e con i default condividerebbero le topic di retry e di dead-letter.
- `@BackOff` è `org.springframework.kafka.annotation.BackOff`, l'annotazione che `@RetryableTopic` usa in spring-kafka 4.

**Verifica.** Con uno spy su `KafkaTemplate` e un'eccezione forzata dopo il salvataggio dell'ordine, nessun messaggio viene inviato.

### M5. L'upload CSV non controlla i duplicati

**Dove:** [BooksService.java:254](../src/main/java/com/personal/springlessons/service/books/BooksService.java#L254), [BooksService.java:333](../src/main/java/com/personal/springlessons/service/books/BooksService.java#L333), [BooksService.java:337](../src/main/java/com/personal/springlessons/service/books/BooksService.java#L337)

**Problema.** La creazione di un singolo libro controlla i duplicati su nome, data di pubblicazione e numero di pagine (409), ma l'upload CSV no. La violazione del vincolo unique finisce nel `catch (Exception e)` generico e risponde 500.

**Soluzione.**

- In `validateCsvContent`, dopo la validazione di ogni riga, controllare i duplicati dentro il file (un `Set` con chiave nome, data e pagine) e nel database (un nuovo `existsByNameAndPublicationDateAndNumberOfPages` in `IBooksRepository`). Aggiungerli a `invalidCsvDTO` con il numero di riga, così il client riceve la risposta di validazione CSV già esistente.
- In `upload`, trasformare `DataIntegrityViolationException` in 409, per le richieste concorrenti.
- Restringere il `catch (Exception e)` alle eccezioni di I/O e di OpenCSV.

**Verifica.** Un CSV con due righe identiche, e uno con un libro già presente, rispondono con un errore di validazione e non salvano nulla.

### M6. Barcode usato nel nome di un file

**Dove:** [ItemDTO.java:33](../src/main/java/com/personal/springlessons/model/dto/ItemDTO.java#L33), [DuplicatedBarcodeEvent.java:38](../src/main/java/com/personal/springlessons/component/event/DuplicatedBarcodeEvent.java#L38), [Methods.java:179](../src/main/java/com/personal/springlessons/util/Methods.java#L179)

**Problema.** Il barcode non ha vincoli di formato ed entra nel nome del file CSV degli item scartati: un valore come `../../x` scrive fuori dalla cartella dei CSV. Il timestamp nel nome ha la precisione del secondo, quindi due scarti dello stesso ordine e barcode nello stesso secondo fanno fallire `Files.createFile`.

**Soluzione.**

- Aggiungere `@Pattern(regexp = "^[A-Za-z0-9_-]{1,50}$")` su `ItemDTO.barcode`. Tutti i barcode usati nei test lo rispettano.
- In `createFilePath`, normalizzare il percorso e verificare che resti nella cartella:

  ```java
  Path base = Paths.get(folder).toAbsolutePath().normalize();
  Path filePath = base.resolve(fileName).normalize();
  if (!filePath.startsWith(base)) {
    throw new IllegalArgumentException("Invalid file name: " + fileName);
  }
  ```

- Aggiungere un breve suffisso casuale al nome del file di scarto. Non cambiare `S_DATE_TIME_FORMAT_1`: serve anche per il nome del file CSV scaricato ([BooksService.java:200](../src/main/java/com/personal/springlessons/service/books/BooksService.java#L200)).

**Verifica.** Un upload con barcode `../../x` risponde 400; uno unit test di `createFile` con `..` nel nome solleva un'eccezione.

---

## Bassa priorità

### L1. L'avvio dipende da Wiremock e Mailpit

**Dove:** [AccountsRunner.java:38](../src/main/java/com/personal/springlessons/component/runner/AccountsRunner.java#L38), [application.properties:108](../src/main/resources/application.properties#L108), [EmailService.java:31](../src/main/java/com/personal/springlessons/service/email/EmailService.java#L31), [EmailService.java:36](../src/main/java/com/personal/springlessons/service/email/EmailService.java#L36)

**Problema.** Il runner chiama Wiremock e invia le email durante l'avvio, e `spring.mail.test-connection=true` controlla il server di posta all'avvio: se uno dei due servizi non risponde, l'applicazione non parte. L'account intero, email compresa, finisce nei log e l'email viene aggiunta allo span.

**Soluzione.**

- Eseguire il runner su `ApplicationReadyEvent` con `@Async`, dentro un try/catch che logga un warning.
- Impostare `spring.mail.test-connection=false`; l'health indicator della posta continua a segnalare lo stato del server.
- Loggare un identificativo non personale invece dell'account intero, e togliere l'email dallo span.

**Verifica.** Con Wiremock fermo, l'applicazione parte e logga un warning.

### L2. JaCoCo senza soglie di copertura

**Dove:** [pom.xml:295](../pom.xml#L295), [pom.xml:301](../pom.xml#L301), [CLAUDE.md:94](../.claude/CLAUDE.md#L94)

**Problema.** Il plugin ha solo i goal `prepare-agent` e `report`, mentre CLAUDE.md dice che la build fallisce se le soglie di copertura non sono rispettate. L'esclusione `component/config/**` punta a un package che non esiste; quello reale è `config/`.

**Soluzione.** Misurare la copertura attuale con `mvn verify` (report in `target/site/jacoco/index.html`), poi aggiungere un'execution `check` con una soglia poco sotto il valore misurato:

```xml
<execution>
    <id>default-check</id>
    <goals>
        <goal>check</goal>
    </goals>
    <configuration>
        <rules>
            <rule>
                <element>BUNDLE</element>
                <limits>
                    <limit>
                        <counter>LINE</counter>
                        <value>COVEREDRATIO</value>
                        <minimum>0.80</minimum>
                    </limit>
                </limits>
            </rule>
        </rules>
    </configuration>
</execution>
```

Correggere l'esclusione in `com/personal/springlessons/config/**`, oppure toglierla se le classi di configurazione vanno coperte. Se non si vuole una soglia, correggere invece CLAUDE.md.

### L3. Serializer Kafka JSON deprecati

**Dove:** [application.properties:97](../src/main/resources/application.properties#L97), [application.properties:99](../src/main/resources/application.properties#L99), [application.properties dei test:97](../src/test/resources/application.properties#L97), [application.properties dei test:99](../src/test/resources/application.properties#L99), [compose-app.yaml:100](../collections/compose-app.yaml#L100), [compose-app.yaml:102](../collections/compose-app.yaml#L102)

**Problema.** `JsonSerializer` e `JsonDeserializer` sono deprecati in spring-kafka 4.2.

**Soluzione.** Sostituirli con `JacksonJsonSerializer` e `JacksonJsonDeserializer` dello stesso package, in tutti i file elencati. Poi rilanciare i test Kafka per verificare gli header di tipo e i package fidati.

### L4. Utente Grafana nella migrazione V2

**Dove:** [V2__create_user_grafana.sql](../src/main/resources/db/migration/V2__create_user_grafana.sql), [compose-env.yaml:11](../collections/compose-env.yaml#L11), [postgresql.yaml:8](../collections/grafana/provisioning/datasources/postgresql.yaml#L8)

**Problema.** La migrazione crea il ruolo `grafanareader` con una password vuota, che funziona solo perché PostgreSQL gira in modalità `trust`. Inoltre contiene il nome del database `spring` scritto a mano e richiede che l'utente dell'applicazione abbia il privilegio `CREATEROLE`.

**Soluzione.** Non modificare V2: Flyway rifiuterebbe tutti i database dove è già stata eseguita, perché il checksum cambia. Aggiungere invece una nuova migrazione:

```sql
ALTER ROLE grafanareader WITH PASSWORD '${grafana_reader_password}';
```

- Valorizzare `spring.flyway.placeholders.grafana_reader_password` da una variabile d'ambiente nel profilo runtime, con un valore locale per lo sviluppo.
- Impostare la stessa password nel datasource di Grafana.
- Togliere `POSTGRES_HOST_AUTH_METHOD=trust`, dopo aver verificato che tutti i client inviino la propria password.

### L6. Stack trace nelle risposte di errore

**Dove:** [application.properties:11](../src/main/resources/application.properties#L11), [application.properties:15](../src/main/resources/application.properties#L15), [compose-app.yaml:25](../collections/compose-app.yaml#L25), [compose-app.yaml:29](../collections/compose-app.yaml#L29)

**Problema.** Le risposte di errore includono la classe dell'eccezione e lo stack trace, anche nel profilo runtime.

**Soluzione.**

- In compose, impostare `SPRING_WEB_ERROR_INCLUDE_EXCEPTION=false` e `SPRING_WEB_ERROR_INCLUDE_STACKTRACE=never`.
- In locale, usare `on_param` invece di `always`.
- Se in futuro si aggiunge un `@ExceptionHandler(Exception.class)` generico in `CommonRestControllerAdvice`, aggiungere anche un handler specifico per `AccessDeniedException` che risponde 403; altrimenti l'handler generico intercetta i rifiuti dei `@PreAuthorize` e risponde 500.

### L8. Modalità native inutilizzabile

**Dove:** [entrypoint.sh:84](../entrypoint.sh#L84), [entrypoint.sh:222](../entrypoint.sh#L222), [entrypoint.sh:235](../entrypoint.sh#L235)

**Problema.** La modalità `native` esegue `/app/app`, che nessuna build produce.

**Soluzione.** Togliere dall'entrypoint il ramo `native`, `run_native`, `build_native_cmd` e `NATIVE_OPTS`. Reintrodurli insieme a una vera build GraalVM (`native-maven-plugin` e uno stage di build nel Containerfile); con Hibernate, Envers e Kafka servono reflection hint e non è banale.

### L10. Chiavi di firma di Keycloak nel repository

**Dove:** [master-realm.json:1946](../collections/keycloak/export/master-realm.json#L1946), [compose-keycloak-export.yaml](../collections/compose-keycloak-export.yaml)

**Problema.** L'export del realm master contiene i quattro provider di chiavi di Keycloak con il materiale segreto in chiaro: le chiavi private RSA di firma (`rsa-generated`) e di cifratura (`rsa-enc-generated`), e i segreti HMAC (`hmac-generated-hs512`) e AES (`aes-generated`). Il file è versionato, quindi chiunque abbia il repository può firmare token che un Keycloak con questo export, e ogni applicazione che si fida di lui, considerano validi. Finché l'export resta in locale il rischio è basso; diventa serio se viene importato in un altro ambiente. Ogni nuovo export fatto con `compose-keycloak-export.yaml` rimette le chiavi nel file.

**Soluzione.**

- Togliere dall'export la sezione `org.keycloak.keys.KeyProvider` (dentro `components`): all'import Keycloak genera chiavi nuove quando l'export non ne contiene. L'applicazione non ne risente, perché scarica le chiavi pubbliche dal JWKS di Keycloak (`jwk-set-uri`), e i test chiedono i token a Keycloak a ogni esecuzione.
- Ripulire anche gli export futuri, con un passo dopo l'export che rimuove la sezione, per esempio `jq 'del(.components["org.keycloak.keys.KeyProvider"])'`.
- Le chiavi restano nella storia git. Finché l'export è usato solo in locale non serve riscriverla; se fosse stato importato in un altro ambiente, lì vanno ruotate le chiavi (Realm settings → Keys: aggiungere un nuovo provider e disattivare quelli vecchi).

Lo stesso file contiene anche i secret dei 10 client confidenziali. Sono credenziali pensate per l'ambiente locale, e i test le usano da `test.properties`, quindi possono restare; non vanno però riusate in nessun altro ambiente.

**Verifica.** Dopo l'import, `http://localhost:8080/realms/master/protocol/openid-connect/certs` espone chiavi diverse da quelle di prima (il `kid` cambia), e i test passano.

---

## Build

### B1. Versioni minime di Maven e Java non verificate

**Dove:** [pom.xml](../pom.xml)

**Problema.** `mvn versions:display-plugin-updates` segnala che il progetto non dichiara una versione minima di Maven, mentre i suoi plugin richiedono Maven 3.9.0.

**Soluzione.** Aggiungere il plugin enforcer; il parent ne gestisce già la versione (3.6.3):

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-enforcer-plugin</artifactId>
    <executions>
        <execution>
            <id>enforce-versions</id>
            <goals>
                <goal>enforce</goal>
            </goals>
            <configuration>
                <rules>
                    <requireMavenVersion>
                        <version>[3.9.0,)</version>
                    </requireMavenVersion>
                    <requireJavaVersion>
                        <version>[25,)</version>
                    </requireJavaVersion>
                </rules>
            </configuration>
        </execution>
    </executions>
</plugin>
```

La regola su Java dà un errore chiaro a chi compila con un JDK più vecchio, invece di errori di compilazione poco leggibili. Dopo l'inserimento lanciare `mvn spotless:apply`, perché Spotless riordina il `pom.xml`.

### B2. Repository superflui in settings.xml

**Dove:** [settings.xml:9-90](../settings.xml#L9-L90)

**Problema.** Il profilo `local`, attivo per default, aggiunge tre repository, sia come repository sia come plugin repository:

- `spring-snapshots`, con le snapshot abilitate;
- `spring-milestones`;
- `red-hat-enterprise`, aggiunto nel commit `ef25c3b` senza una motivazione.

Con Spring Boot 4.2.1, che è una versione GA, tutte le dipendenze sono su Maven Central. Il repository Red Hat fa proporre alle scansioni delle versioni le ricompilazioni `.redhat-*` e produce avvisi di checksum sui metadata di Jetty, e ogni risoluzione interroga tre repository in più.

**Soluzione.** Togliere i tre repository e plugin repository, ma tenere il file, perché tutti i comandi di CLAUDE.md usano `--settings settings.xml`. Rimettere i repository Spring solo per provare una milestone.

**Verifica.** Fare una build con un repository locale temporaneo e vuoto: se tutto si scarica da Maven Central, i repository non servivano.

```bash
mvn clean test-compile --file pom.xml --settings settings.xml -Dmaven.repo.local="$(mktemp -d /tmp/m2.XXXXXX)"
```

---

## Ordine consigliato

1. D1, D2 e D3: verificare l'aggiornamento delle dipendenze e fare il commit.
2. H2 e H3: pochi minuti ciascuno.
3. M2, M3 e M1: correzioni piccole che eliminano degli HTTP 500.
4. M6 e M5.
5. M4: la modifica più invasiva.
6. I punti L rimasti, B1 e B2.

Ogni correzione va accompagnata dal test indicato nella sua verifica.
