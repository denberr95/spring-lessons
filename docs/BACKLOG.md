# Backlog

Problemi aperti emersi dall'analisi del repository del 20/12/2026 e dalle correzioni successive, ciascuno con la correzione proposta e il modo per verificarla. I numeri di riga si riferiscono al codice al momento dell'analisi. Quando un punto è risolto, va tolto da questo file e va aggiornata la documentazione collegata.

Ogni punto ha un codice formato da una lettera, che indica la sezione, e da un numero progressivo dentro la sezione. Le lettere sono le iniziali inglesi delle sezioni:

| Lettera | Significato | Sezione |
| --- | --- | --- |
| H | *High* | Alta priorità |
| M | *Medium* | Media priorità |
| L | *Low* | Bassa priorità |
| B | *Build* | Build |

I codici non cambiano quando un punto viene risolto e tolto, quindi nella numerazione possono esserci dei buchi.

- [Riepilogo](#riepilogo)
- [Alta priorità](#alta-priorità)
- [Media priorità](#media-priorità)
- [Bassa priorità](#bassa-priorità)
- [Build](#build)
- [Ordine consigliato](#ordine-consigliato)

---

## Riepilogo

| ID | Problema | Impatto | Lavoro |
| --- | --- | --- | --- |
| [M1](#m1-laudit-si-fida-dellheader-x-forwarded-for) | L'audit si fida dell'header `X-Forwarded-For` | IP falsificabili; un header lungo blocca tutte le scritture sui libri | Piccolo |
| [M2](#m2-il-mapper-dei-libri-copia-lid-dal-body) | Il mapper dei libri copia l'id dal body | HTTP 500 con id non valido o modificato | Piccolo |
| [M3](#m3-cancellazione-degli-item-non-sicura) | Cancellazione degli item non sicura | HTTP 500, validazione sbagliata, item di altri ordini cancellabili | Medio |
| [M4](#m4-messaggi-kafka-inviati-prima-del-commit) | Messaggi Kafka inviati prima del commit | Item persi senza retry | Grande |
| [M5](#m5-lupload-csv-non-controlla-i-duplicati) | L'upload CSV non controlla i duplicati | HTTP 500 invece di un errore per riga | Medio |
| [L13](#l13-un-handler-generico-delle-eccezioni-trasformerebbe-i-403-in-500) | Un handler generico delle eccezioni trasformerebbe i 403 in 500 | Rifiuti di autorizzazione restituiti come errori interni | Piccolo |

---

## Alta priorità

Nessun punto aperto.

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

---

## Bassa priorità

### L13. Un handler generico delle eccezioni trasformerebbe i 403 in 500

**Dove:** [CommonRestControllerAdvice.java:51](../src/main/java/com/personal/springlessons/controller/CommonRestControllerAdvice.java#L51), [SecurityConfig.java:25](../src/main/java/com/personal/springlessons/config/SecurityConfig.java#L25)

**Problema.** Quando un `@PreAuthorize` rifiuta una richiesta, il controller solleva una `AccessDeniedException`. Oggi nessun `@ExceptionHandler` la intercetta, quindi arriva a Spring Security, che risponde 403 tramite `CustomAccessDeniedHandler`. Se in `CommonRestControllerAdvice` si aggiunge un `@ExceptionHandler(Exception.class)` generico, quell'handler intercetta anche la `AccessDeniedException` e risponde 500. I test che si aspettano 403 ([BooksRestControllerTest.java:147](../src/test/java/com/personal/springlessons/controller/books/BooksRestControllerTest.java#L147), [ItemsRestControllerTest.java:165](../src/test/java/com/personal/springlessons/controller/items/ItemsRestControllerTest.java#L165)) se ne accorgerebbero, ma solo dopo la modifica.

**Soluzione.** Prima o insieme all'handler generico, aggiungere in `CommonRestControllerAdvice` un handler specifico che rilancia l'eccezione, così la risposta resta quella di `CustomAccessDeniedHandler`:

```java
@ExceptionHandler(AccessDeniedException.class)
public void handleAccessDeniedException(AccessDeniedException e) {
  throw e;
}
```

Spring sceglie l'handler più specifico, e quando un handler rilancia la stessa eccezione la lascia proseguire fino ai filtri di Spring Security. Lo stesso vale per `AuthenticationException`, che deve arrivare a `CustomAuthenticationEntryPoint`.

**Verifica.** Con un handler generico aggiunto, i test che si aspettano 403 passano ancora e il corpo della risposta non cambia.

---

## Build

Nessun punto aperto.

---

## Ordine consigliato

1. M2, M3 e M1: correzioni piccole che eliminano degli HTTP 500.
2. M5.
3. M4: la modifica più invasiva.
4. I punti L rimasti.

Ogni correzione va accompagnata dal test indicato nella sua verifica.
