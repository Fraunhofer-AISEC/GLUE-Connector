# Authentication

Authentication is a two-part process, depending on the required level of assurance:
1. Self-issued JWT token via DID in the `Authorization` header.
2. DCQL challenge via OpenID4VP, requiring the client to present verifiable credentials

The former can be used to authenticate a caller toward an assigner or assignee of a policy.
The latter can ensure additional assurance, by requiring the requester to present credentials before accessing a resource.

## Self-Issued Tokens

The client self-signs a JWT and sends it as `Authorization: Bearer <jwt>`.

- `iss` is the client's DID (`did:key`, `did:jwk` or `did:web`); keys must be Ed25519 (`EdDSA`) or P-256 (`ES256`), the JWS `alg` must match the key
  (`did:key` and Multikey `publicKeyMultibase` in `did:web` documents carry either; `did:jwk` embeds the public JWK, and a key marked `"use": "enc"` is not accepted for authentication)
- the JWT header carries `typ: JWT`; tokens with another or no `typ` are rejected
- `aud` must contain the connector's `IdentityConfig.audience`, which must not be blank (installing authentication fails otherwise)
- the system resolves the DID to a key (may involve a web-lookup) and verifies the token
- `did:web` DIDs are only resolved from `JWTConfig.didWebHosts`, whose entries are `host` or `host:port`;
  an entry without a port allows only port 443, so `did:web:example.com%3A8443` needs the entry `example.com:8443`

On success the call carries a `DIDPrincipal` under the `did-auth` Ktor authentication provider.

## DCQL Challenges

A route protects an operation by calling:

```kotlin
val credentials = call.challenge(ContractChallengeRay(contractId), query, issuers)
```

The `ChallengeRay` identifies the protected entity. Together with the client DID and the query,
it keys the verification session, so repeated requests reuse the same session, and the presented credentials
can be assigned to a pending request.
`issuers` names who may have issued the presented credentials: either a set of issuer DIDs (`IssuerTrust.DIDs`)
or the certificates their signing certificate must chain to (`IssuerTrust.X509`).
It is mandatory, because the verifier otherwise accepts a credential from any issuer, including one the client issued to itself.
Pass `holder = <DID>` to additionally require every presented credential to be bound to that DID.
A credential with `cnf.jwk` is bound if that key's JWK thumbprint matches a key under `authentication` in the DID's document
(`did:key`, `did:jwk` or an allowed `did:web`); otherwise `cnf.kid` or the subject must be that DID.

`challenge` returns the presented credentials only once the session is verified.
In every other case it throws a `VerificationChallengeException`,
which is automatically handled by the `StatusPages` plugin to return an RFC 9457 `ProblemDetail` response.

## Technical details

- **Protocol:** OpenID for Verifiable Presentations (OpenID4VP) 1.0, with DCQL as the query
  language (no Presentation Exchange). Cross-device flow.
- **Backend:** walt.id Community Stack "v2" services — `verifier-api2` (sessions are created via
  `POST /verification-session/create`) and `wallet-api2` (client-side presentation). The
  integration stack in `auth-integration-test/` runs the versions pinned in its `.env.example`;
  `gmake` there starts it, runs `AuthIntegrationTest` against it and removes it again.
- **Credential formats:** DCQL models support `dc+sd-jwt`, `jwt_vc_json`, `ldp_vc`,
  `mso_mdoc` and `ac_vp`; we only properly support `dc+sd-jwt` at the moment.

- **Proxy:** the `/auth/oid4vp` routes forward only `Accept` to the verifier (so the client's `Authorization` and cookies
  never reach it) and only `Cache-Control` back, besides the content type and body.

## Limitations

The holder of the credential is not verified against the requesting DID. That means a request that is authenticated
as `did:key:abc` can present a credential that is held by a wallet under `did:web:xyz`, and the system will accept it.
It is therefore necessary, that the DCQL query additionally checks the identiy, e.g. by requiring a `legal_name` claim.

A verified session does not expire. Once a client has presented its credentials for a ray, query and issuers,
it stays authorized until this server or the verifier restarts, or the session is evicted from the cache.
Credentials that expire or are revoked after the presentation go unnoticed until then.

## Future Work

TODO: summarize existing issues and future ideas

## Diagram

Verifier paths are relative to `/verification-session`. The wallet reaches the verifier through the
`/auth/oid4vp` proxy routes only if `WaltConfig.verifierUrlPrefix` points at this server; otherwise
it calls the verifier directly. Clients then have to name the verifier in
`ChallengeHandlerConfig.verifierHosts`, as they only follow challenges to the challenging server itself by default.

```mermaid
sequenceDiagram
    participant C as Client
    participant W as Wallet
    participant S as Server
    participant V as Verifier

    rect rgba(128, 128, 128, 0.12)
    Note over C,V: 1. DID token authentication
    C->>S: GET /protected<br/>Authorization: Bearer JWT (iss=did)
    Note over S: resolve DID to key and validate
    end

    rect rgba(128, 128, 128, 0.12)
    Note over C,V: 2. DCQL challenge
    Note over S: challenge(ray, query, issuers)<br/>(session cache miss)
    S->>V: POST /create<br/>{ dcql_query, policies, url_config }
    V-->>S: { sessionId }
    S->>V: GET /{id}/info
    V-->>S: status ACTIVE, authorizationRequestUrl
    S-->>C: 403 RequiredPresentation<br/>{ authorizationRequestUrl }
    end

    rect rgba(128, 128, 128, 0.12)
    Note over C,V: 3. Presentation (OpenID4VP)
    C->>W: POST /wallet/{id}/credentials/present<br/>{ requestUrl, keyId, did }
    W->>S: GET /auth/oid4vp/session/{id}/request
    S->>V: proxy: GET /{id}/request
    V-->>S: authorization request<br/>{ dcql_query, nonce, response_uri, state }
    S-->>W: authorization request
    Note over W: match DCQL query, build<br/>vp_token (SD-JWT + KB-JWT)
    W->>S: POST /auth/oid4vp/session/{id}/response<br/>{ vp_token, state }
    S->>V: proxy: POST /{id}/response
    Note over V: verify vp_token, run policies<br/>-> SUCCESSFUL
    V-->>S: 200
    S-->>W: 200
    W-->>C: 200
    end

    rect rgba(128, 128, 128, 0.12)
    Note over C,V: 4. Retry
    C->>S: GET /protected<br/>Authorization: Bearer JWT (iss=did)
    Note over S: verify JWT (as in 1.)<br/>(session cache hit)
    S->>V: GET /{id}/info
    V-->>S: status SUCCESSFUL, presented_credentials
    Note over S: challenge() returns with PresentedCredentials
    S-->>C: 200 OK
    end
```
