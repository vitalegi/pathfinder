# Controllo accessi

Pathfinder decide cosa può fare un utente in base ai **gruppi Cognito** a cui appartiene. Il backend legge i gruppi dal
claim `cognito:groups` dell'access token (`quarkus.oidc.roles.role-claim-path`), li trasforma in permessi e risponde
`403` se manca il permesso richiesto. Il frontend legge gli stessi permessi da `GET /session` e nasconde i comandi non
permessi; il controllo che conta è sempre quello del backend.

## Gruppi

| Gruppo | Permessi |
|---|---|
| `PATHFINDER_ADMIN` | tutti (anche quelli aggiunti in futuro), quindi anche `EDIT_MEDIA`, `DELETE_MEDIA` e `MANAGE_SOCIAL` |
| `PATHFINDER_USER` | `VIEW_MEDIA`, `DOWNLOAD_MEDIA` |
| nessuno dei due | nessuno: non vede nessun media |

Un utente in più gruppi riceve l'unione dei permessi. I gruppi diversi da `PATHFINDER_ADMIN` si configurano in
`application.properties` con `pathfinder.rbac.<GRUPPO>=<PERMESSO>,<PERMESSO>` (`RbacConfig`); un gruppo non elencato non
dà permessi. La logica è in `pathfinder-be/.../auth/rbac/Authorization`.

## Permessi ed endpoint

| Permesso | Endpoint |
|---|---|
| `VIEW_MEDIA` | `POST /media/search`, `GET /media/pic-of-the-day`, `GET /media/random`, `GET /media/{mediaId}`, `POST /media/map`, `GET /tags` |
| `DOWNLOAD_MEDIA` | `POST /media/download/link` |
| `EDIT_MEDIA` | `PUT /media/{mediaId}/metadata`, `POST /media/tag`, `DELETE /media/tag` |
| `DELETE_MEDIA` | `POST /media/delete`, `POST /media/restore`, `POST /media/purge`, `GET /media/trash` |
| `MANAGE_SOCIAL` | `POST /media/interesting/add`, `POST /media/interesting/remove`, `GET/POST /social/posts`, `GET/PUT/DELETE /social/posts/{postId}`, `POST /social/posts/{postId}/media` |
| solo autenticazione | `GET /session` |

- `GET /media/download` non richiede il token: è autorizzato dal link firmato (TTL 120 s), che si ottiene solo con
  `DOWNLOAD_MEDIA`.
- I file dei media sono serviti dal media server con URL firmati, che arrivano solo nelle risposte protette da
  `VIEW_MEDIA`.
- `POST /internal/ingest` usa il token statico dell'ingestion, non i gruppi.

Codici di risposta: `401` senza un access token valido, `403` con un token valido ma senza il permesso.

## `GET /session`

Risponde con l'utente e i suoi permessi, nell'ordine dell'enum `Permission`:

```json
{ "sub": "…", "permissions": ["VIEW_MEDIA", "DOWNLOAD_MEDIA"] }
```

## Frontend

- `stores/session.ts` legge `/session` una volta per utente (`can(permesso)`); se la chiamata fallisce non permette
  nulla.
- Una guard del router, dopo quella dell'autenticazione, manda chi è autenticato ma non ha `VIEW_MEDIA` su `/no-access`
  (home, viewer e sezioni). La pagina mostra l'email, "Riprova" (nuovo token e rilettura dei permessi) ed "Esci".
- Senza `DOWNLOAD_MEDIA` spariscono "Scarica" nel viewer e nella barra della selezione.
- Senza `DELETE_MEDIA` spariscono "Elimina" (viewer e selezione) e la voce "Cestino" del menu; la rotta `/trash`
  (`meta.permission`) rimanda alla galleria.
- Senza `EDIT_MEDIA` non compare la matita del viewer che apre la modifica di data, posizione e tag.
- Senza `MANAGE_SOCIAL` spariscono la stella "Interessante" (viewer e selezione), il badge sulle miniature, il filtro
  "Social" (interessanti e post) e la voce "Social" del menu; le rotte `/social`, `/social/posts` e
  `/social/posts/:postId` rimandano alla galleria, e il pannello info del viewer non mostra lo storico dei post.
- `MediaSummaryDto.posts` (post in cui compare il media) arriva a tutti gli utenti, ma solo chi ha `MANAGE_SOCIAL` lo vede.

## Assegnare un gruppo

I gruppi vanno creati a mano in **entrambi** gli User Pool (dev e prod): console AWS → Cognito → User Pool → *Groups* →
*Create group* con il nome esatto (`PATHFINDER_ADMIN`, `PATHFINDER_USER`), poi *Add users to group*.

Il gruppo entra nell'access token solo quando ne viene emesso uno nuovo: dopo l'assegnazione l'utente deve fare di nuovo
il login, oppure premere "Riprova" nella pagina `/no-access` (che chiede un token nuovo).

## Chiavi pubbliche dal servizio auth

Il backend non contatta Cognito: le chiavi (JWKS) con cui valida i token arrivano dal servizio `auth` sulla rete interna
(`GET /internal/jwks/pathfinder`, URL completo in `QUARKUS_OIDC_JWKS_PATH`). `QUARKUS_OIDC_AUTH_SERVER_URL` resta l'URL del
pool, cioè l'issuer che il token deve avere, ma non viene chiamato (`discovery-enabled=false`). In sviluppo (`%dev`) si
usa il provider, senza `auth`.

- `auth` spento all'avvio del backend: le richieste con un token rispondono `500` finché non torna, poi riprendono da sole.
- `auth` spento dopo: i token continuano a essere validati con le chiavi già note.
- `QUARKUS_OIDC_JWKS_PATH` va impostata **prima** di installare una versione che la richiede.

`AuthKeysTest` lo prova con token firmati, e verifica che siano rifiutati quelli di un'altra app, di un altro issuer, di
tipo `id` o con una firma falsa.

## Test

- `AuthorizationTest`: calcolo dei permessi (admin, unione dei gruppi, gruppi sconosciuti, anonimo).
- `AccessControlTest`: `403` su ogni endpoint protetto senza gruppi o con un gruppo sconosciuto, e cosa può fare
  `PATHFINDER_USER` (con `@TestSecurity(roles = ...)` sui singoli metodi: sulle classi `@Nested` non viene applicata).
- `SessionResourceTest`: risposta di `GET /session`.
- `TrashAccessControlTest`: `403` sulle API del Cestino per `PATHFINDER_USER`, chiamate permesse per l'admin.
