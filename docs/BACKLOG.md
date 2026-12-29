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
| [L16](#l16-grafana-registra-due-errori-a-ogni-avvio-per-le-cartelle-di-provisioning-mancanti) | Grafana registra due errori a ogni avvio per le cartelle di provisioning mancanti | Rumore nei log che nasconde gli errori veri | Piccolo |
| [B8](#b8-devsh-hooks-run-riscrive-la-migrazione-v10-e-ne-cambia-il-checksum) | `./dev.sh hooks run` riscrive la migrazione V10 e ne cambia il checksum | L'applicazione non parte sui database che hanno già applicato V10 | Piccolo |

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

### L16. Grafana registra due errori a ogni avvio per le cartelle di provisioning mancanti

**Dove:** [compose-env.yaml:88](../collections/compose-env.yaml#L88), `collections/grafana/provisioning/`

**Problema.** Il container di Grafana monta `collections/grafana/provisioning/`, che contiene solo `dashboards/` e `datasources/`. A ogni avvio Grafana cerca anche `plugins/` e `alerting/`, non le trova e scrive due righe con `level=error` (`Failed to read plugin provisioning files from directory` e `can't read alerting provisioning files from directory`). Non cambia il funzionamento, ma chi cerca un errore vero nei log di Grafana deve prima riconoscere queste due righe e scartarle.

**Soluzione.** Creare le due cartelle vuote, `collections/grafana/provisioning/plugins/` e `collections/grafana/provisioning/alerting/`, ciascuna con un file `.gitkeep`, perché git non salva le cartelle vuote.

**Verifica.** Dopo `./dev.sh infra up`, `podman logs` del container di Grafana non contiene più righe con `level=error`.

---

## Build

### B8. `./dev.sh hooks run` riscrive la migrazione V10 e ne cambia il checksum

**Dove:** [.pre-commit-config.yaml:92](../.pre-commit-config.yaml#L92), [V10__remove_channel_postman.sql](../src/main/resources/db/migration/V10__remove_channel_postman.sql)

**Problema.** L'hook `sqlfluff-fix` riformatta i file SQL che non rispettano `.sqlfluff.toml`. V10 è stata committata senza passare dall'hook e sqlfluff la riscrive, spezzando ogni `UPDATE ... WHERE` su due righe. `./dev.sh hooks run` esegue `pre-commit run --all-files`, quindi a ogni esecuzione modifica V10 anche se nessuno l'ha toccata. Flyway salva il checksum di ogni migrazione applicata: con V10 riscritta, l'avvio dell'applicazione su un database che l'ha già applicata fallisce con `Migration checksum mismatch for migration version 10`. L'hook non modifica le altre migrazioni né i rollback.

**Soluzione.** Una migrazione applicata non va più modificata, quindi escludere V10 dall'hook in `.pre-commit-config.yaml`, con un commento che spiega il motivo:

```yaml
    - id: sqlfluff-fix
      # V10 is already applied: reformatting it would change its Flyway checksum.
      exclude: '^src/main/resources/db/migration/V10__remove_channel_postman\.sql$'
```

Le migrazioni nuove restano controllate e vengono corrette prima del primo commit, quando cambiarle non ha ancora effetti.

**Verifica.** Dopo `./dev.sh hooks run`, `git status` non mostra modifiche a V10 e l'applicazione parte su un database che ha già applicato V10.

---

## Ordine consigliato

1. L13: correzione piccola.
2. L16: due cartelle vuote.
3. B8: una riga in `.pre-commit-config.yaml`.

Ogni correzione va accompagnata dal test indicato nella sua verifica.
