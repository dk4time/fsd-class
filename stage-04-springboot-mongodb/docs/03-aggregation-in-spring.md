# 03 · Aggregation in Spring

`GET /api/users/stats` answers "how many users per role, and how many of them are active?" It is a Stage 2 pipeline written in Java.

## The pipeline in mongosh first
Paste into mongosh or the Compass shell (`use approval_workflow_stage4`), or into Compass → `users` → **Aggregations** → **`</>` Text**:

```js
db.users.aggregate([
  { $group: {
      _id: "$role",
      total:  { $sum: 1 },
      active: { $sum: { $cond: ["$active", 1, 0] } } } },
  { $project: { _id: 0, role: "$_id", total: 1, active: 1 } },
  { $sort: { role: 1 } }
])
```

**Expect** (fresh sample data):
```
{ total: 1, active: 1, role: 'ADMIN' }
{ total: 2, active: 2, role: 'REVIEWER' }
{ total: 4, active: 3, role: 'USER' }
```

## The same pipeline in Java
```java
TypedAggregation<User> aggregation = newAggregation(User.class,
        group("role").count().as("total")
                .sum(ConditionalOperators.when(where("active").is(true)).then(1).otherwise(0)).as("active"),
        project("total", "active").and("_id").as("role").andExclude("_id"),
        sort(Sort.by("role")));
return mongo.aggregate(aggregation, RoleCount.class).getMappedResults();
```

| mongosh | Java |
|---|---|
| `$group: { _id: "$role", total: { $sum: 1 } }` | `group("role").count().as("total")` |
| `active: { $sum: { $cond: ["$active", 1, 0] } }` | `.sum(ConditionalOperators.when(where("active").is(true)).then(1).otherwise(0)).as("active")` |
| `$project: { _id: 0, role: "$_id", total: 1, active: 1 }` | `project("total", "active").and("_id").as("role").andExclude("_id")` |
| `$sort: { role: 1 }` | `sort(Sort.by("role"))` |

Each result document is mapped onto the record `RoleCount(Role role, long total, long active)`: the field names in the last stage must match the record's component names.

The response:
```json
{ "success": true, "status": 200, "message": "User statistics",
  "data": [ { "role": "ADMIN", "total": 1, "active": 1 },
            { "role": "REVIEWER", "total": 2, "active": 2 },
            { "role": "USER", "total": 4, "active": 3 } ] }
```

## Why the database and not Java?
You could `findAll()` and count in a loop. With 7 users nobody would notice; with 100,000 the API would load every document over the network to return three numbers. The pipeline sends back only the three rows.

## Typed vs untyped
`newAggregation(User.class, ...)` is a **typed** aggregation: Spring knows the class, so it checks the field names and converts values (for example a String id into an ObjectId in a `$match`). Use the typed form whenever the pipeline starts from one of your `@Document` classes.

## When the Java gets long
For a big pipeline, some teams write the stages as `Document`s (`new Document("$group", ...)`), which reads almost like mongosh. The fluent API used here is checked by the compiler, which is why this project prefers it.
