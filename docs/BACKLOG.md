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
| [M9](#m9-gli-upload-multipart-senza-un-token-valido-rispondono-500) | Gli upload multipart senza un token valido rispondono 500 | HTTP 500, o connessione chiusa, invece di 401 | Piccolo |
| [L13](#l13-un-handler-generico-delle-eccezioni-trasformerebbe-i-403-in-500) | Un handler generico delle eccezioni trasformerebbe i 403 in 500 | Rifiuti di autorizzazione restituiti come errori interni | Piccolo |
| [L15](#l15-lo-skill-dei-commit-propone-uno-scope-che-lhook-rifiuta) | Lo skill dei commit propone uno scope che l'hook rifiuta | Commit con scope `event` rifiutati dall'hook | Piccolo |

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

### M9. Gli upload multipart senza un token valido rispondono 500

**Dove:** [CustomAuthenticationEntryPoint.java:18](../src/main/java/com/personal/springlessons/component/access/CustomAuthenticationEntryPoint.java#L18), [CustomAccessDeniedHandler.java:19](../src/main/java/com/personal/springlessons/component/access/CustomAccessDeniedHandler.java#L19)

**Problema.** `POST /books/upload` con un token scaduto o non valido risponde 500 con una pagina HTML di Jetty; senza token il server chiude la connessione senza rispondere. Le richieste JSON con lo stesso token rispondono 401. Riprodotto il 23/12/2026 con dei test temporanei.

- `CustomAuthenticationEntryPoint` risponde con `response.sendError(401, ...)`, che fa partire un dispatch `ERROR` verso `/spring-app/error`.
- In quel dispatch il `DispatcherServlet` prova a leggere di nuovo il corpo multipart, che non è più disponibile, e fallisce con `MultipartException: Failed to parse multipart servlet request` (`EOFException: unexpected EOF in PREAMBLE`).
- `CustomAccessDeniedHandler` usa anche lui `sendError`. Oggi il 403 dell'upload funziona perché arriva da `@PreAuthorize`, dopo che il corpo è già stato letto; un rifiuto nei filtri avrebbe lo stesso problema.

**Soluzione.** Scrivere la risposta senza `sendError`, così non parte il dispatch `ERROR`:

```java
private final AuthenticationEntryPoint delegate = new BearerTokenAuthenticationEntryPoint();

@Override
public void commence(HttpServletRequest request, HttpServletResponse response,
    AuthenticationException authException) throws IOException, ServletException {
  this.delegate.commence(request, response, authException);
}
```

- `BearerTokenAuthenticationEntryPoint` di Spring Security imposta 401 e l'header `WWW-Authenticate` della RFC 6750, senza corpo.
- Il corpo JSON generato oggi da `/error` sparisce. I test REST controllano solo lo status; [CustomAuthenticationEntryPointTest.java](../src/test/java/com/personal/springlessons/component/access/CustomAuthenticationEntryPointTest.java) va adattato.
- In `CustomAccessDeniedHandler` usare allo stesso modo `BearerTokenAccessDeniedHandler`, oppure `response.setStatus(403)`.

**Verifica.** Un upload multipart senza token e uno con un token non valido rispondono 401; i test che si aspettano 401 e 403 passano ancora.

---

## Bassa priorità

### L13. Un handler generico delle eccezioni trasformerebbe i 403 in 500

**Dove:** [CommonRestControllerAdvice.java:51](../src/main/java/com/personal/springlessons/controller/CommonRestControllerAdvice.java#L51), [SecurityConfig.java:25](../src/main/java/com/personal/springlessons/config/SecurityConfig.java#L25)

**Problema.** Quando un `@PreAuthorize` rifiuta una richiesta, il controller solleva una `AccessDeniedException`. Oggi nessun `@ExceptionHandler` la intercetta, quindi arriva a Spring Security, che risponde 403 tramite `CustomAccessDeniedHandler`. Se in `CommonRestControllerAdvice` si aggiunge un `@ExceptionHandler(Exception.class)` generico, quell'handler intercetta anche la `AccessDeniedException` e risponde 500. I test che si aspettano 403 ([BooksRestControllerTest.java:155](../src/test/java/com/personal/springlessons/controller/books/BooksRestControllerTest.java#L155), [ItemsRestControllerTest.java:169](../src/test/java/com/personal/springlessons/controller/items/ItemsRestControllerTest.java#L169)) se ne accorgerebbero, ma solo dopo la modifica.

**Soluzione.** Prima o insieme all'handler generico, aggiungere in `CommonRestControllerAdvice` un handler specifico che rilancia l'eccezione, così la risposta resta quella di `CustomAccessDeniedHandler`:

```java
@ExceptionHandler(AccessDeniedException.class)
public void handleAccessDeniedException(AccessDeniedException e) {
  throw e;
}
```

Spring sceglie l'handler più specifico, e quando un handler rilancia la stessa eccezione la lascia proseguire fino ai filtri di Spring Security. Lo stesso vale per `AuthenticationException`, che deve arrivare a `CustomAuthenticationEntryPoint`.

**Verifica.** Con un handler generico aggiunto, i test che si aspettano 403 passano ancora e il corpo della risposta non cambia.

### L15. Lo skill dei commit propone uno scope che l'hook rifiuta

**Dove:** [SKILL.md:20](../.claude/skills/commit-conventional/SKILL.md#L20), [SKILL.md:41](../.claude/skills/commit-conventional/SKILL.md#L41), [.pre-commit-config.yaml:15](../.pre-commit-config.yaml#L15)

**Problema.** Lo skill `/commit-conventional` elenca `event` tra gli scope accettati dall'hook, per listener e publisher, ma `conventional-pre-commit` accetta solo `api`, `setup`, `docs`, `tests`, `deploy`, `script`, `report`, `database` e `code`. Un commit con scope `event` viene rifiutato con "Expected value for scope". Trovato il 23/12/2026 durante il commit di M4.

**Soluzione.** Allineare le due liste:

- aggiungere `event` a `--scopes` in `.pre-commit-config.yaml`, se lo scope serve;
- oppure toglierlo dallo skill e indicare `code` per listener e publisher.

**Verifica.** `pre-commit run conventional-pre-commit --hook-stage commit-msg --commit-msg-filename <file>`, con ogni scope elencato dallo skill, risponde `Passed`.

---

## Build

Nessun punto aperto.

---

## Ordine consigliato

1. M9 e M1: correzioni piccole; M9 elimina degli HTTP 500.
2. I punti L rimasti.

Ogni correzione va accompagnata dal test indicato nella sua verifica.
