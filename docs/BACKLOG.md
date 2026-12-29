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
| [M10](#m10-il-download-csv-non-si-può-ricaricare-con-lupload) | Il download CSV non si può ricaricare con l'upload | Export e import dei libri incompatibili, anche tramite MCP | Piccolo |
| [M11](#m11-il-filtro-di-log-http-scrive-i-token-nei-log) | Il filtro di log HTTP scrive i token nei log | Token di accesso validi leggibili nei log e in Loki | Piccolo |
| [L13](#l13-un-handler-generico-delle-eccezioni-trasformerebbe-i-403-in-500) | Un handler generico delle eccezioni trasformerebbe i 403 in 500 | Rifiuti di autorizzazione restituiti come errori interni | Piccolo |

---

## Alta priorità

Nessun punto aperto.

---

## Media priorità

### M10. Il download CSV non si può ricaricare con l'upload

**Dove:** [BooksService.java:203](../src/main/java/com/personal/springlessons/service/books/BooksService.java#L203), [BooksService.java:270](../src/main/java/com/personal/springlessons/service/books/BooksService.java#L270), [application.properties:141](../src/main/resources/application.properties#L141), [compose-app.yaml:128](../collections/compose-app.yaml#L128)

**Problema.** Emerso provando la risorsa MCP `books://csv` con il tool `import_books_csv`. `download()` passa a `StatefulBeanToCsvBuilder` un `CSVWriter` creato con le impostazioni di default: con un `ICSVWriter` opencsv ignora `withSeparator` e `withQuotechar`, quindi il file usa `,` e non `app-config.csv-metadata.column-separator` (`;`). In più, in locale `apply-all-quotes=false` scrive i valori senza virgolette, mentre l'upload legge con `strict-quote=true`, che ignora i caratteri fuori dalle virgolette (`'`). Un file scaricato da `GET /books/download` (o letto da `books://csv`) quindi non si può ricaricare: `POST /books/upload` legge ogni riga come vuota, non importa nulla e risponde comunque con successo. Nel container `APP_CONFIG_CSV_METADATA_APPLY_ALL_QUOTES=true`, quindi le due configurazioni si comportano già in modo diverso.

**Soluzione.**

1. Creare il writer con `new CSVWriterBuilder(writer).withSeparator(...).withQuoteChar(...)`, oppure passare a `StatefulBeanToCsvBuilder` l'`OutputStreamWriter`, così valgono le impostazioni configurate.
2. Portare `app-config.csv-metadata.apply-all-quotes` a `true` anche in `application.properties` e nelle proprietà dei test, come nel container: con `strict-quote=true` ogni valore deve stare tra virgolette.
3. Facoltativo: far rispondere `POST /books/upload` con 400 quando il file non contiene nessun libro, come fa già il tool `import_books_csv`.

**Verifica.** Un test che scarica i libri, li cancella e ricarica il file scaricato: i libri tornano tutti. Il contenuto del download inizia con `'GENRE';'NAME';'NUMBER_OF_PAGES';'PUBLICATION_DATE'`.

### M11. Il filtro di log HTTP scrive i token nei log

**Dove:** [HttpServerLoggingFilter.java:92](../src/main/java/com/personal/springlessons/component/filter/HttpServerLoggingFilter.java#L92), [HttpServerLoggingFilter.java:158](../src/main/java/com/personal/springlessons/component/filter/HttpServerLoggingFilter.java#L158), [compose-app.yaml:139](../collections/compose-app.yaml#L139)

**Problema.** Emerso leggendo il log della build. `HttpServerLoggingFilter` scrive tutti gli header della richiesta con il loro valore, compreso `Authorization`: il token JWT finisce intero nel log. Nel container il filtro è attivo (`APP_CONFIG_LOGGING_FILTER_ENABLE_HTTP_SERVER=true`), quindi i token delle chiamate REST e MCP arrivano anche in Loki, dove chi legge i log può riusarli finché non scadono (5 minuti). Lo stesso vale per `Cookie` e `Proxy-Authorization`, e per `Set-Cookie` tra gli header della risposta. In locale il filtro è spento, nei test è acceso.

**Soluzione.** In `getHeadersAsString` sostituire il valore degli header sensibili (`Authorization`, `Proxy-Authorization`, `Cookie`, `Set-Cookie`) con un segnaposto, per esempio `Bearer ***` per i token, con il confronto dei nomi senza distinzione tra maiuscole e minuscole.

**Verifica.** Un test di `HttpServerLoggingFilterTest` con una richiesta che ha `Authorization: Bearer <token>`: il log contiene l'header ma non il token.

---

## Bassa priorità

### L13. Un handler generico delle eccezioni trasformerebbe i 403 in 500

**Dove:** [CommonRestControllerAdvice.java:51](../src/main/java/com/personal/springlessons/controller/CommonRestControllerAdvice.java#L51), [SecurityConfig.java:140](../src/main/java/com/personal/springlessons/config/SecurityConfig.java#L140)

**Problema.** Quando un `@PreAuthorize` rifiuta una richiesta, il controller solleva una `AccessDeniedException`. Oggi nessun `@ExceptionHandler` la intercetta, quindi arriva a Spring Security, che risponde 403 tramite `CustomAccessDeniedHandler`. Se in `CommonRestControllerAdvice` si aggiunge un `@ExceptionHandler(Exception.class)` generico, quell'handler intercetta anche la `AccessDeniedException` e risponde 500. I test che si aspettano 403 ([BooksRestControllerTest.java:161](../src/test/java/com/personal/springlessons/controller/books/BooksRestControllerTest.java#L161), [ItemsRestControllerTest.java:169](../src/test/java/com/personal/springlessons/controller/items/ItemsRestControllerTest.java#L169)) se ne accorgerebbero, ma solo dopo la modifica.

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

1. M11: correzione piccola, toglie i token dai log.
2. M10: correzione piccola, rende compatibili export e import dei libri.
3. L13: correzione piccola.

Ogni correzione va accompagnata dal test indicato nella sua verifica.
