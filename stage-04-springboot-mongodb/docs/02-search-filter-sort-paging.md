# 02 · Search, Filter, Sort, Paging

## The parameters of `GET /api/users`
| Parameter | Example | Meaning | Invalid → |
|---|---|---|---|
| `role` | `REVIEWER` | only this role | 400, field `role` |
| `active` | `true` | only active (or inactive) users | 400 `MALFORMED_REQUEST` (`active=maybe`) |
| `q` | `ra` | name **or** email contains this text, ignoring case | — |
| `page` | `0` | page number, **starts at 0** | — |
| `size` | `10` | rows per page; default 10, at most 100 | — |
| `sort` | `createdAt,desc` | `name`, `email`, `role` or `createdAt`, then `asc`/`desc`; repeat for more keys | 400, field `sort` |

All of them are optional and combine with AND: `?role=USER&active=true&q=ra&page=0&size=5&sort=name,asc`.

## How the pieces fit
```mermaid
flowchart LR
    U[URL parameters] --> C[UserController<br/>role, active, q → UserFilter<br/>page, size, sort → Pageable]
    C --> S[UserService<br/>sort allow-list + _id tie-breaker]
    S --> R[UserSearchRepositoryImpl<br/>Criteria + Query.with(pageable)]
    R --> M[(MongoDB)]
    R -->|Page&lt;User&gt;| S --> C -->|PageResponse| U
```

## From URL to mongosh
`GET /api/users?role=USER&active=true&q=ra&page=0&size=5&sort=createdAt,desc` becomes:

```js
db.users.find({
  role: "USER",
  active: true,
  $or: [{ name: /ra/i }, { email: /ra/i }]
}).sort({ createdAt: -1, _id: 1 }).skip(0).limit(5)

db.users.countDocuments({ role: "USER", active: true, $or: [{ name: /ra/i }, { email: /ra/i }] })   // totalElements
```

And the Java that builds it (`UserSearchRepositoryImpl.search`):

```java
Query query = new Query();
if (f.role() != null)   query.addCriteria(where("role").is(f.role()));
if (f.active() != null) query.addCriteria(where("active").is(f.active()));
if (f.q() != null && !f.q().isBlank()) {
    String text = Pattern.quote(f.q().trim());
    query.addCriteria(new Criteria().orOperator(where("name").regex(text, "i"), where("email").regex(text, "i")));
}
List<User> content = mongo.find(Query.of(query).with(pageable), User.class);   // sort + skip + limit
return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(query, User.class));
```

**Each condition is added only when its parameter is present.** One method serves every combination. (Compare Stage 2: the same idea in mongosh.)

**`Pattern.quote`:** the user's text is matched literally. Without it, `?q=.*` would match everyone, and a long, clever pattern could make MongoDB work very hard.

**The `/i` regex cannot use an index well** (Stage 2, doc 03): it scans every key. Fine for a few thousand users; for big collections use a text index or an anchored, lower-cased prefix.

## Sorting
`UserService.withSafeSort` does two things:

1. **Allow-list.** Only `name`, `email`, `role`, `createdAt` are accepted. `?sort=passwordHash` → 400 `VALIDATION_FAILED`, field `sort`. In Stage 5 users get a `passwordHash`; sorting by it would leak information about the hashes, so a client must never choose an arbitrary field.
2. **Tie-breaker.** `_id` is always added last. Without it, users with the same sort value (two USERs when sorting by role) can come back in a different order on each query, and a user can appear on page 1 *and* page 2, or on neither.

The default is `sort=name,asc` (`@PageableDefault` on the controller).

## The paged response
`data` is a `PageResponse`, our own stable shape (Stage 1 contract):

```json
{
  "content": [ { "id": "...", "name": "Asha Nair", ... }, ... ],
  "page": 0, "size": 10, "totalElements": 7, "totalPages": 1,
  "first": true, "last": true, "sort": "name,asc"
}
```

Why not return Spring's `Page` directly? Its JSON has many internal fields, and Spring warns that the shape is not stable. The frontend (Stage 10) builds its pagination control from `page`, `totalPages`, `first` and `last`.

## Things to try
| Call | Result |
|---|---|
| `?size=3` | 3 users, `totalPages: 3` |
| `?size=3&page=2` | the 7th user only, `last: true` |
| `?size=3&page=9` | `content: []`, still 200 (a page past the end is empty, not an error) |
| `?size=500` | at most 100 rows (`max-page-size` in `application.yml`) |
| `?sort=role,asc&sort=name,asc` | ADMIN first, then REVIEWERs by name, then USERs by name |
| `?q=REVIEWER` | Meena and Ravi (their emails contain "reviewer") |
