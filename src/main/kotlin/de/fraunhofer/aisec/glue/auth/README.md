# Authentication

Authentication is a two-part process, depending on the required level of assurance:
1. Self-issued JWT token via DID in the `Authorization` header.
2. DCQL challenge via OpenID4VP, requiring the client to present verifiable credentials

The former can be used to authenticate a caller toward an assigner or assignee of a policy.
The latter can ensure additional assurance, by requiring the requester to present credentials before accessing a resource.

## Self-Issued Tokens

The client self-signs a JWT and sends it as `Authorization: Bearer <jwt>`.

- `iss` is the client's DID (`did:key` or `did:web`)
- the system resolves the DID to a key (may involve a web-lookup) and verifies the token

On success the call carries a `DIDPrincipal` under the `did-auth` Ktor authentication provider.

## DCQL Challenges

A route protects an operation by calling:

```kotlin
val credentials = call.challenge(ContractChallengeRay(contractId), query)
```

The `ChallengeRay` identifies the protected entity. Together with the client DID and the query,
it keys the verification session, so repeated requests reuse the same session, and the presented credentials
can be assigned to a pending request.
Pass `holder = <DID>` to additionally require every presented credential to be bound to that DID (`cnf.kid` or its subject).

`challenge` returns the presented credentials only once the session is verified.
In every other case it throws a `VerificationChallengeException`,
which is automatically handled by the `StatusPages` plugin to return an RFC 9457 `ProblemDetail` response.

## Technical details

- **Protocol:** OpenID for Verifiable Presentations (OpenID4VP) 1.0, with DCQL as the query
  language (no Presentation Exchange). Cross-device flow.
- **Backend:** walt.id Community Stack "v2" services — `verifier-api2` (sessions are created via
  `POST /verification-session/create`) and `wallet-api2` (client-side presentation). The
  integration stack in `auth-integration-test/` runs these with unpinned `latest` tags.
- **Credential formats:** DCQL models support `dc+sd-jwt`, `jwt_vc_json`, `ldp_vc`,
  `mso_mdoc` and `ac_vp`; we only properly support `dc+sd-jwt` at the moment.

## Limitations

The holder of the credential is not verified against the requesting DID. That means a request that is authenticated
as `did:key:abc` can present a credential that is held by a wallet under `did:web:xyz`, and the system will accept it.
It is therefore necessary, that the DCQL query additionally checks the identiy, e.g. by requiring a `legal_name` claim.

## Future Work

TODO: summarize existing issues and future ideas

## Diagram

Verifier paths are relative to `/verification-session`. The wallet reaches the verifier through the
`/auth/oid4vp` proxy routes only if `WaltConfig.verifierUrlPrefix` points at this server; otherwise
(as in `auth-integration-test/`) it calls the verifier directly.

```
      Client                   Wallet                            Server                       Verifier
(ChallengeHandler)          (wallet-api2)                    (this package)                (verifier-api2)
         |                        |                                 |                             |
=== 1. DID token authentication   |                                 |                             |
         |                        |                                 |                             |
         | GET /protected         |                                 |                             |
         | Authorization: Bearer <JWT iss=did>                      |                             |
         |--------------------------------------------------------->|                             |
         |                        |                                 |                             |
         |                        |                                 | resolve iss DID to key      |
         |                        |                                 | (did:web: HTTPS fetch)      |
         |                        |                                 | verify sig, exp/nbf/aud     |
         |                        |                                 | -> DIDPrincipal             |
         |                        |                                 |                             |
=== 2. DCQL challenge             |                                 |                             |
         |                        |                                 |                             |
         |                        |                                 | challenge(ray, query)       |
         |                        |                                 | session cache miss          |
         |                        |                                 |                             |
         |                        |                                 | POST /create                |
         |                        |                                 | { dcql_query, url_config }  |
         |                        |                                 |---------------------------->|
         |                        |                                 |                             |
         |                        |                                 | { sessionId }               |
         |                        |                                 |<----------------------------|
         |                        |                                 |                             |
         |                        |                                 | GET /{id}/info              |
         |                        |                                 |---------------------------->|
         |                        |                                 |                             |
         |                        |                                 | status ACTIVE,              |
         |                        |                                 | authorizationRequestUrl     |
         |                        |                                 |<----------------------------|
         |                        |                                 |                             |
         | 403 RequiredPresentation                                 |                             |
         | { authorizationRequestUrl }                              |                             |
         |<---------------------------------------------------------|                             |
         |                        |                                 |                             |
=== 3. Presentation (OpenID4VP)   |                                 |                             |
         |                        |                                 |                             |
         | POST /wallet/{id}/     |                                 |                             |
         |   credentials/present  |                                 |                             |
         | { requestUrl, keyId,   |                                 |                             |
         |   did }                |                                 |                             |
         |----------------------->|                                 |                             |
         |                        |                                 |                             |
         |                        | GET /auth/oid4vp/session/{id}   |                             |
         |                        |     /request                    |                             |
         |                        |-------------------------------->|                             |
         |                        |                                 |                             |
         |                        |                                 | proxy: GET /{id}/request    |
         |                        |                                 |---------------------------->|
         |                        |                                 |                             |
         |                        |                                 | authorization request       |
         |                        |                                 | { dcql_query, nonce,        |
         |                        |                                 |   response_uri, state }     |
         |                        |                                 |<----------------------------|
         |                        |                                 |                             |
         |                        | authorization request           |                             |
         |                        |<--------------------------------|                             |
         |                        |                                 |                             |
         |                        | match DCQL query, build         |                             |
         |                        | vp_token (SD-JWT + KB-JWT)      |                             |
         |                        |                                 |                             |
         |                        | POST /auth/oid4vp/session/{id}  |                             |
         |                        |     /response                   |                             |
         |                        | { vp_token, state }             |                             |
         |                        |-------------------------------->|                             |
         |                        |                                 |                             |
         |                        |                                 | proxy: POST /{id}/response  |
         |                        |                                 |---------------------------->|
         |                        |                                 |                             |
         |                        |                                 |           verify vp_token,  |
         |                        |                                 |               run policies  |
         |                        |                                 |              -> SUCCESSFUL  |
         |                        |                                 |                             |
         |                        |                                 | 200                         |
         |                        |                                 |<----------------------------|
         |                        |                                 |                             |
         |                        | 200                             |                             |
         |                        |<--------------------------------|                             |
         |                        |                                 |                             |
         | 200                    |                                 |                             |
         |<-----------------------|                                 |                             |
         |                        |                                 |                             |
=== 4. Retry                      |                                 |                             |
         |                        |                                 |                             |
         | GET /protected         |                                 |                             |
         | Authorization: Bearer <JWT iss=did>                      |                             |
         |--------------------------------------------------------->|                             |
         |                        |                                 |                             |
         |                        |                                 | verify JWT (as in 1.)       |
         |                        |                                 | session cache hit           |
         |                        |                                 |                             |
         |                        |                                 | GET /{id}/info              |
         |                        |                                 |---------------------------->|
         |                        |                                 |                             |
         |                        |                                 | status SUCCESSFUL,          |
         |                        |                                 | presented_credentials       |
         |                        |                                 |<----------------------------|
         |                        |                                 |                             |
         |                        |                                 | challenge() returns         |
         |                        |                                 | PresentedCredentials        |
         |                        |                                 |                             |
         | 200 OK                 |                                 |                             |
         |<---------------------------------------------------------|                             |
         |                        |                                 |                             |
```
