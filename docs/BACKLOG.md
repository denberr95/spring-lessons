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
| [L13](#l13-un-handler-generico-delle-eccezioni-trasformerebbe-i-403-in-500) | Un handler generico delle eccezioni trasformerebbe i 403 in 500 | Rifiuti di autorizzazione restituiti come errori interni | Piccolo |

---

## Alta priorità

Nessun punto aperto.

---

## Media priorità

Nessun punto aperto.

---

## Bassa priorità

### L13. Un handler generico delle eccezioni trasformerebbe i 403 in 500

**Dove:** [CommonRestControllerAdvice.java:51](../src/main/java/com/personal/springlessons/controller/CommonRestControllerAdvice.java#L51), [SecurityConfig.java:25](../src/main/java/com/personal/springlessons/config/SecurityConfig.java#L25)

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

1. L13: correzione piccola.

Ogni correzione va accompagnata dal test indicato nella sua verifica.
