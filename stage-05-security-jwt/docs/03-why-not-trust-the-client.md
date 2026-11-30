# 03 · Why Not Trust the Client (5-minute classroom demo)

The General Instructions say: *"Don't trust client-side time or client-sent role values."* This demo shows why, and why a signed token is different.

## Part 1: the tempting shortcut
Many first attempts at "roles" look like this:

```java
// ❌ DO NOT DO THIS
@DeleteMapping("/api/users/{id}")
public ApiResponse<?> delete(@PathVariable String id,
                             @RequestHeader("X-User-Id") String userId,
                             @RequestHeader("X-User-Role") String role) {
    if (!role.equals("ADMIN")) throw new ForbiddenException(...);
    ...
}
```

The React app sends `X-User-Role: USER` for Asha, the "Delete" button is hidden, and everything *looks* secure. But the client can send anything:

```bash
curl -X DELETE http://localhost:8080/api/users/6744b0a1f1a2b3c4d5e6f005 -H "X-User-Id: 6744b0a1f1a2b3c4d5e6f004" -H "X-User-Role: ADMIN"
```

Asha has just deleted Karthik's account while pretending to be an ADMIN. (Stages 3 and 4 were worse: there was no check at all, and anyone could call `DELETE /api/users/{id}`.) Hiding buttons in the UI does not stop `curl` or Postman. The same goes for `"role": "ADMIN"` in a register body, an `"id"` or `"createdAt"` in a create body, or any date chosen by the client.

**Rule:** the server decides who you are (from something only the server can produce) and what time it is (its own clock).

## Part 2: why a JWT is different
A JWT also comes from the client. The difference is the **signature**.

1. Log in as Asha (`api-tests.http` 2.1) and copy `data.accessToken`.
2. Paste it into https://jwt.io. The payload shows `"role": "USER"`. **Anyone can read it.**
3. Change `USER` to `ADMIN` in the payload. jwt.io re-encodes it, but the signature no longer matches, because only the server knows `JWT_SECRET`.
4. Send the edited token: `GET /api/users` with `Authorization: Bearer <edited>` → **401 Invalid token.**
5. Sign a token yourself with a guessed secret: also 401. `AuthApiTest.tokenSignedWithAnotherSecretCannotClaimAdmin` proves it.

**And even a valid token is not trusted blindly:** the filter ignores the `role` claim and loads the role from MongoDB. `AuthApiTest.roleComesFromTheDatabaseNotFromTheToken` promotes Divya to ADMIN after she logs in: her old token, which still says `USER`, can list users at once. A demotion works the same way in the other direction.

## Part 3: what the token must never contain
The payload is readable by anyone who holds the token, so never put in it:
- passwords or hashes
- personal data beyond what the UI shows (no phone numbers, addresses, salaries)
- anything you would not print on screen

## Discussion questions
1. The UI hides the Approve button from USERs. Is BR-02 enforced? *(No. Only the server check enforces it.)*
2. Where in this project does the server decide each of these: user id, role, `createdBy`, `createdAt`, `submittedAt`, status? *(JWT subject and filter; MongoDB; service; auditing; service + Clock; service)*
3. What would an attacker gain by stealing `JWT_SECRET`? *(They could sign tokens for any user id. That is why it lives in `.env`, is never committed, and can be rotated, which logs everyone out.)*
