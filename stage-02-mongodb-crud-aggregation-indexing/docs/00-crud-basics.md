# 00 · MongoDB CRUD Basics: Syntax and Operators

Start here, before the other docs. This page teaches the **syntax** of create, read, update and delete, one operator at a time, on a tiny `products` collection (8 items in a shop) that you can read at a glance. Once the syntax is clear, [01-crud-cheatsheet.md](01-crud-cheatsheet.md) applies the same operators to the real approval-workflow data.

Every query below is complete: paste it, run it, and compare with the **Result** shown.

---

## 1. How MongoDB stores data

| MongoDB | SQL | Example here |
|---|---|---|
| database | database | `mongo_basics` |
| collection | table | `products` |
| document | row | `{ _id: 1, name: "Laptop", price: 55000, ... }` |
| field | column | `price` |
| `_id` | primary key | `1`; MongoDB makes an `ObjectId` if you leave it out |

Three differences from SQL that matter from the first query:

1. **A document is JSON-like** and can hold **objects** (`rating: { avg: 4.5, count: 120 }`) and **arrays** (`tags: ["computer", "office"]`) inside it.
2. **Documents in one collection do not need the same fields.** Below, the Bookshelf has no `rating` and only the Headphones have a `discount`.
3. **A query is itself a document:** `{ price: 700 }` means "where price = 700".

## 2. Set up the practice data

Open **mongosh** (terminal) or the **`>_ MONGOSH`** panel at the bottom of **Compass**, then paste this whole block. Paste it again any time to start fresh.

```js
use mongo_basics
db.products.drop()
db.products.insertMany([
  { _id: 1, name: "Laptop",     category: "Electronics", price: 55000, stock: 10,   tags: ["computer", "office"],   rating: { avg: 4.5, count: 120 }, reviews: [{ user: "asha", stars: 5 }, { user: "ravi", stars: 4 }] },
  { _id: 2, name: "Mouse",      category: "Electronics", price: 700,   stock: 150,  tags: ["computer", "accessory"], rating: { avg: 4.2, count: 340 }, reviews: [{ user: "meena", stars: 2 }, { user: "asha", stars: 4 }] },
  { _id: 3, name: "Notebook",   category: "Stationery",  price: 60,    stock: 500,  tags: ["paper", "school"],       rating: { avg: 4.0, count: 80 } },
  { _id: 4, name: "Pen",        category: "Stationery",  price: 20,    stock: 1000, tags: ["school"],                rating: { avg: 3.8, count: 200 } },
  { _id: 5, name: "Desk Chair", category: "Furniture",   price: 8500,  stock: 0,    tags: ["office"],                rating: { avg: 4.6, count: 45 } },
  { _id: 6, name: "Bookshelf",  category: "Furniture",   price: 6200,  stock: 7,    tags: ["home"] },
  { _id: 7, name: "Headphones", category: "Electronics", price: 2500,  stock: 35,   tags: ["audio", "accessory"],    rating: { avg: 4.4, count: 210 }, discount: 10 },
  { _id: 8, name: "Stapler",    category: "Stationery",  price: 250,   stock: 0,    tags: ["office", "school"],      rating: { avg: 3.5, count: 15 } }
])
```

**Result:** `{ acknowledged: true, insertedIds: { '0': 1, '1': 2, ... '7': 8 } }`

**In Compass:** click the refresh icon next to the database list, open `mongo_basics` → `products`, and you see the 8 documents. The **Filter** box at the top of the Documents tab takes the same `{ ... }` filters used below.

> **Pasting tip.** In the shell, keep a chain like `.sort(...).limit(...)` on the **same line** as `find(...)`. A line that *starts* with `.` is run as a new command and fails.

---

## 3. Create

### `insertOne`: add one document
```js
db.products.insertOne({ name: "Water Bottle", category: "Home", price: 350, stock: 60, tags: ["home", "kitchen"] })
```
**Result:** `{ acknowledged: true, insertedId: ObjectId('...') }`. We gave no `_id`, so MongoDB created an `ObjectId`. It also contains the creation time: `ObjectId('...').getTimestamp()`.

### `insertMany`: add several documents
```js
db.products.insertMany([
  { _id: 10, name: "Eraser", category: "Stationery", price: 10, stock: 300, tags: ["school"] },
  { _id: 11, name: "Ruler",  category: "Stationery", price: 30, stock: 120, tags: ["school"] }
])
```
**Result:** `{ acknowledged: true, insertedIds: { '0': 10, '1': 11 } }`

### The `_id` must be unique
```js
db.products.insertOne({ _id: 1, name: "Another Laptop" })
```
**Result:** `MongoServerError: E11000 duplicate key error ... dup key: { _id: 1 }`. Nothing was inserted.

**Reset the data now** (paste the block from section 2 again) so the results below match.

---

## 4. Read

The shape of every read:

```text
db.<collection>.find( <filter>, <projection> ).sort( ... ).skip( ... ).limit( ... )
```

| Part | Meaning | SQL |
|---|---|---|
| filter | which documents | `WHERE` |
| projection | which fields | `SELECT col1, col2` |
| `sort` / `skip` / `limit` | order and paging | `ORDER BY` / `OFFSET` / `LIMIT` |

### 4.1 All documents, one document
```js
db.products.find()
db.products.findOne({ _id: 3 })
```
**Result:** `find()` returns all 8 documents. `findOne` returns one document (not a list): the Notebook. If nothing matches, `findOne` returns `null`.

### 4.2 Equality
```js
db.products.find({ category: "Furniture" }, { name: 1 })
```
**Result:** `{ _id: 5, name: 'Desk Chair' }`, `{ _id: 6, name: 'Bookshelf' }`. (The `{ name: 1 }` is a projection, explained in 4.10. It keeps the results short.)

Several fields in one filter means **AND**:
```js
db.products.find({ category: "Stationery", stock: 0 }, { name: 1 })
```
**Result:** `{ _id: 8, name: 'Stapler' }`

### 4.3 Comparison operators

An operator goes **inside** the field's value: `{ field: { $operator: value } }`.

| Operator | Meaning | SQL |
|---|---|---|
| `$eq` | equal (same as writing the value directly) | `=` |
| `$ne` | not equal | `<>` |
| `$gt` / `$gte` | greater than / or equal | `>` / `>=` |
| `$lt` / `$lte` | less than / or equal | `<` / `<=` |
| `$in` | equal to any value in the list | `IN (...)` |
| `$nin` | not equal to any value in the list | `NOT IN (...)` |

```js
db.products.find({ price: { $gt: 5000 } }, { name: 1, price: 1 })
```
**Result:** Laptop (55000), Desk Chair (8500), Bookshelf (6200).

```js
db.products.find({ price: { $lte: 60 } }, { name: 1, price: 1 })
```
**Result:** Notebook (60), Pen (20).

**A range** is two operators on the same field:
```js
db.products.find({ price: { $gte: 500, $lt: 3000 } }, { name: 1, price: 1 })
```
**Result:** Mouse (700), Headphones (2500). SQL: `WHERE price >= 500 AND price < 3000`.

```js
db.products.find({ category: { $ne: "Electronics" } }, { name: 1 })
```
**Result:** Notebook, Pen, Desk Chair, Bookshelf, Stapler (5 documents).

```js
db.products.find({ category: { $in: ["Furniture", "Stationery"] } }, { name: 1 })
```
**Result:** Notebook, Pen, Desk Chair, Bookshelf, Stapler.

```js
db.products.find({ _id: { $nin: [1, 2, 3, 4, 5] } }, { name: 1 })
```
**Result:** Bookshelf, Headphones, Stapler.

### 4.4 Logical operators

| Operator | Meaning | SQL |
|---|---|---|
| (several fields) or `$and` | all conditions true | `AND` |
| `$or` | at least one true | `OR` |
| `$nor` | none true | `NOT (... OR ...)` |
| `$not` | negates **one operator** on a field | `NOT` |

```js
db.products.find({ $or: [{ stock: 0 }, { price: { $gt: 10000 } }] }, { name: 1, price: 1, stock: 1 })
```
**Result:** Laptop (expensive), Desk Chair and Stapler (out of stock). Meaning: "out of stock **or** more than 10,000".

```js
db.products.find({ $and: [{ category: "Electronics" }, { price: { $lt: 1000 } }] }, { name: 1 })
db.products.find({ category: "Electronics", price: { $lt: 1000 } }, { name: 1 })
```
**Result:** both return the Mouse. They mean the same thing; the second form is shorter. You **need** `$and` only when you repeat the same operator, e.g. two `$or` lists in one filter.

```js
db.products.find({ $nor: [{ category: "Electronics" }, { stock: 0 }] }, { name: 1 })
```
**Result:** Notebook, Pen, Bookshelf. Neither Electronics nor out of stock.

```js
db.products.find({ price: { $not: { $gt: 1000 } } }, { name: 1, price: 1 })
```
**Result:** Mouse, Notebook, Pen, Stapler. "Price is **not** greater than 1000." `$not` wraps another operator; `{ $not: 1000 }` alone is an error.

### 4.5 Nested fields (dot notation)
To reach inside an embedded object, join the names with a dot and **put the path in quotes**:
```js
db.products.find({ "rating.avg": { $gte: 4.5 } }, { name: 1, "rating.avg": 1 })
```
**Result:** Laptop (4.5), Desk Chair (4.6).

### 4.6 Missing fields: `$exists` and `null`
```js
db.products.find({ rating: { $exists: false } }, { name: 1 })
```
**Result:** Bookshelf, the only product without a `rating` field.

```js
db.products.find({ discount: { $exists: true } }, { name: 1, discount: 1 })
```
**Result:** Headphones (discount 10).

```js
db.products.countDocuments({ discount: null })
```
**Result:** `7`. `{ field: null }` matches documents where the field is **null or missing**. Here it is missing in 7 of the 8.

### 4.7 Checking the type: `$type`
```js
db.products.find({ price: { $type: "number" } }).count()
db.products.find({ tags: { $type: "array" } }).count()
```
**Result:** `8` and `8`. Useful for finding bad data, such as a price stored as the text `"700"`.

### 4.8 Arrays

When a field is an array, a plain equality means **"the array contains this value"**:
```js
db.products.find({ tags: "office" }, { name: 1, tags: 1 })
```
**Result:** Laptop, Desk Chair, Stapler.

| Operator | Meaning |
|---|---|
| `$all` | contains **all** of these values (any order) |
| `$size` | has exactly this many elements |
| `$elemMatch` | **one** element meets **all** these conditions |
| `"array.field"` | some element has this field value |

```js
db.products.find({ tags: { $all: ["office", "school"] } }, { name: 1 })
```
**Result:** Stapler, the only one tagged with both.

```js
db.products.find({ tags: { $in: ["audio", "home"] } }, { name: 1 })
```
**Result:** Bookshelf, Headphones. (`$in` on an array: contains **any** of these.)

```js
db.products.find({ tags: { $size: 1 } }, { name: 1, tags: 1 })
```
**Result:** Pen, Desk Chair, Bookshelf (one tag each).

**Arrays of objects.** `reviews` is a list of `{ user, stars }`:
```js
db.products.find({ "reviews.user": "meena" }, { name: 1 })
```
**Result:** Mouse. Some review was written by meena.

Now the important difference. "A review by **asha** with **5 stars**". There are two ways to write it, and they do **not** mean the same thing:

```js
db.products.find({ "reviews.user": "asha", "reviews.stars": 5 }, { name: 1 })
db.products.find({ reviews: { $elemMatch: { user: "asha", stars: 5 } } }, { name: 1 })
```
**Result:** both return only the Laptop, because no other product has a 5-star review yet. Give the Mouse a 5-star review by **ravi** and run both again:

```js
db.products.updateOne({ _id: 2 }, { $push: { reviews: { user: "ravi", stars: 5 } } })
db.products.find({ "reviews.user": "asha", "reviews.stars": 5 }, { name: 1 })
db.products.find({ reviews: { $elemMatch: { user: "asha", stars: 5 } } }, { name: 1 })
```
**Result:** the first query now returns Laptop **and Mouse**. The Mouse has *a* review by asha (4 stars) and *a* 5-star review (by ravi): the two conditions are met by **different** elements. `$elemMatch` still returns only the Laptop, where **one** review is both by asha **and** 5 stars.

**Rule:** when several conditions must hold for the **same** array element, use `$elemMatch`.

(Paste the section 2 block again to undo this change.)

### 4.9 Text patterns: `$regex`
```js
db.products.find({ name: { $regex: "^S" } }, { name: 1 })
```
**Result:** Stapler. `^S` = starts with a capital S.

```js
db.products.find({ name: { $regex: "book", $options: "i" } }, { name: 1 })
```
**Result:** Notebook, Bookshelf. `$options: "i"` = ignore case. Same as `{ name: /book/i }`. SQL: `WHERE LOWER(name) LIKE '%book%'`.

### 4.10 Projection: choose the fields

The second argument of `find`. `1` = include, `0` = exclude.
```js
db.products.find({ _id: 1 }, { name: 1, price: 1 })
```
**Result:** `{ _id: 1, name: 'Laptop', price: 55000 }`. `_id` comes along unless you exclude it:

```js
db.products.find({ _id: 1 }, { _id: 0, name: 1, price: 1 })
```
**Result:** `{ name: 'Laptop', price: 55000 }`

```js
db.products.find({ _id: 1 }, { reviews: 0, tags: 0 })
```
**Result:** every field **except** `reviews` and `tags`.
Do not mix include and exclude in one projection (`{ name: 1, tags: 0 }` is an error). `_id: 0` is the only exception.

### 4.11 Sort, limit, skip

```js
db.products.find({}, { _id: 0, name: 1, price: 1 }).sort({ price: -1 }).limit(3)
```
**Result:** Laptop 55000, Desk Chair 8500, Bookshelf 6200. `1` = ascending, `-1` = descending. "The 3 most expensive."

```js
db.products.find({}, { _id: 0, name: 1, category: 1, price: 1 }).sort({ category: 1, price: -1 })
```
**Result:** sorted by category A→Z, and inside each category by price high→low: Electronics (Laptop, Headphones, Mouse), Furniture (Desk Chair, Bookshelf), Stationery (Stapler, Notebook, Pen).

**Paging:** page 2, 3 per page, by name.
```js
db.products.find({}, { _id: 0, name: 1 }).sort({ name: 1 }).skip(3).limit(3)
```
**Result:** Laptop, Mouse, Notebook. (Page 1 is Bookshelf, Desk Chair, Headphones.) `skip = (page - 1) × size`.

### 4.12 Counting and distinct values
```js
db.products.countDocuments()
db.products.countDocuments({ stock: 0 })
db.products.distinct("category")
db.products.distinct("tags")
```
**Result:** `8`; `2`; `[ 'Electronics', 'Furniture', 'Stationery' ]`; `[ 'accessory', 'audio', 'computer', 'home', 'office', 'paper', 'school' ]`. `distinct` on an array field lists each element once.

---

## 5. Update

The shape:

```text
db.<collection>.updateOne( <filter>, <update> )      // the first matching document
db.<collection>.updateMany( <filter>, <update> )     // every matching document
```

The result tells you what happened:

| Field | Meaning |
|---|---|
| `matchedCount` | how many documents the filter found |
| `modifiedCount` | how many actually changed (setting a field to the value it already has is a match, but not a modification) |
| `upsertedCount` / `insertedId` | 1 and the new `_id` when an upsert inserted a document (mongosh prints it as `insertedId`) |

**Always use an update operator** (`$set`, `$inc`, ...). Without one, the whole document is replaced (see `replaceOne` below).

Reset the data (section 2) before this section.

### 5.1 Field operators

| Operator | Does | Example |
|---|---|---|
| `$set` | set a field (creates it if missing) | `{ $set: { price: 650 } }` |
| `$unset` | remove a field | `{ $unset: { discount: "" } }` |
| `$inc` | add a number (negative = subtract) | `{ $inc: { stock: -1 } }` |
| `$mul` | multiply a number | `{ $mul: { price: 1.1 } }` |
| `$rename` | rename a field | `{ $rename: { stock: "quantity" } }` |
| `$min` / `$max` | set only if the new value is lower / higher | `{ $min: { price: 500 } }` |
| `$currentDate` | set to the server's current date | `{ $currentDate: { updatedAt: true } }` |

```js
db.products.updateOne({ _id: 2 }, { $set: { price: 650, color: "black" } })
db.products.findOne({ _id: 2 }, { _id: 0, price: 1, color: 1 })
```
**Result:** `matchedCount: 1, modifiedCount: 1`, then `{ price: 650, color: 'black' }`. `color` did not exist; `$set` created it.

```js
db.products.updateOne({ _id: 7 }, { $unset: { discount: "" } })
db.products.findOne({ _id: 7 }, { _id: 0, discount: 1 })
```
**Result:** `modifiedCount: 1`, then `{}`: the field is gone. (The `""` value is ignored; any value works.)

```js
db.products.updateOne({ _id: 4 }, { $inc: { stock: -100 } })
db.products.findOne({ _id: 4 }, { _id: 0, stock: 1 })
```
**Result:** `{ stock: 900 }`. Selling 100 pens. `$inc` is **atomic**: two people selling at the same moment cannot lose an update, unlike "read stock, subtract, write it back".

```js
db.products.updateOne({ _id: 3 }, { $mul: { price: 1.5 } })
db.products.findOne({ _id: 3 }, { _id: 0, price: 1 })
```
**Result:** `{ price: 90 }` (60 × 1.5).

```js
db.products.updateOne({ _id: 5 }, { $rename: { stock: "quantity" } })
db.products.findOne({ _id: 5 }, { _id: 0, stock: 1, quantity: 1 })
```
**Result:** `{ quantity: 0 }`. `stock` no longer exists on the Desk Chair.

```js
db.products.updateOne({ _id: 1 }, { $min: { price: 60000 } })
db.products.updateOne({ _id: 1 }, { $min: { price: 50000 } })
db.products.findOne({ _id: 1 }, { _id: 0, price: 1 })
```
**Result:** the first has `modifiedCount: 0` (60000 is not lower than 55000); the second has `modifiedCount: 1`; the price is `50000`. Handy for "lowest price seen".

```js
db.products.updateOne({ _id: 6 }, { $currentDate: { updatedAt: true } })
db.products.findOne({ _id: 6 }, { _id: 0, updatedAt: 1 })
```
**Result:** `{ updatedAt: ISODate('<now>') }`. The time comes from the **database server**, not from the client.

**Several operators in one update** (one atomic change):
```js
db.products.updateOne({ _id: 8 }, { $set: { stock: 40 }, $inc: { price: 10 }, $currentDate: { updatedAt: true } })
db.products.findOne({ _id: 8 }, { _id: 0, stock: 1, price: 1 })
```
**Result:** `{ price: 260, stock: 40 }`

### 5.2 Array operators

| Operator | Does | Example |
|---|---|---|
| `$push` | append (duplicates allowed) | `{ $push: { tags: "sale" } }` |
| `$push` + `$each` | append several | `{ $push: { tags: { $each: ["a", "b"] } } }` |
| `$addToSet` | append only if not already there | `{ $addToSet: { tags: "sale" } }` |
| `$pull` | remove every element that matches | `{ $pull: { tags: "sale" } }` |
| `$pop` | remove the last (`1`) or first (`-1`) element | `{ $pop: { tags: 1 } }` |

```js
db.products.updateOne({ _id: 4 }, { $push: { tags: "blue" } })
db.products.updateOne({ _id: 4 }, { $push: { tags: "blue" } })
db.products.findOne({ _id: 4 }, { _id: 0, tags: 1 })
```
**Result:** `{ tags: [ 'school', 'blue', 'blue' ] }`. `$push` added it twice.

```js
db.products.updateOne({ _id: 4 }, { $pull: { tags: "blue" } })
db.products.updateOne({ _id: 4 }, { $addToSet: { tags: "blue" } })
db.products.updateOne({ _id: 4 }, { $addToSet: { tags: "blue" } })
db.products.findOne({ _id: 4 }, { _id: 0, tags: 1 })
```
**Result:** `$pull` removed both copies; the first `$addToSet` added one (`modifiedCount: 1`), the second did nothing (`modifiedCount: 0`): `{ tags: [ 'school', 'blue' ] }`.

```js
db.products.updateOne({ _id: 4 }, { $push: { tags: { $each: ["writing", "cheap"] } } })
db.products.updateOne({ _id: 4 }, { $pop: { tags: 1 } })
db.products.findOne({ _id: 4 }, { _id: 0, tags: 1 })
```
**Result:** `{ tags: [ 'school', 'blue', 'writing' ] }`. `$each` added two; `$pop: 1` removed the last one (`cheap`).

```js
db.products.updateOne({ _id: 2 }, { $push: { reviews: { user: "divya", stars: 5 } } })
db.products.updateOne({ _id: 2 }, { $pull: { reviews: { stars: { $lt: 3 } } } })
db.products.findOne({ _id: 2 }, { _id: 0, reviews: 1 })
```
**Result:** `{ reviews: [ { user: 'asha', stars: 4 }, { user: 'divya', stars: 5 } ] }`. `$pull` with a condition removed meena's 2-star review.

### 5.3 `updateMany`
```js
db.products.updateMany({ category: "Stationery" }, { $inc: { price: 5 } })
db.products.find({ category: "Stationery" }, { _id: 0, name: 1, price: 1 })
```
**Result:** `matchedCount: 3, modifiedCount: 3`. Every Stationery price went up by 5. After the steps above: Notebook 95, Pen 25, Stapler 265.

```js
db.products.updateMany({ stock: 0 }, { $set: { status: "OUT_OF_STOCK" } })
```
**Result:** `matchedCount: 0` at this point. In 5.1 the Stapler got `stock: 40` and the Desk Chair's `stock` was renamed to `quantity`, so no product has `stock: 0` any more. An update that finds nothing is **not an error**: always check `matchedCount`. On fresh data, the same update matches 2 (Desk Chair, Stapler).

### 5.4 Upsert: update, or insert if missing
```js
db.products.updateOne(
  { name: "Lamp" },
  { $set: { price: 900, stock: 15 }, $setOnInsert: { category: "Home", createdAt: new Date() } },
  { upsert: true }
)
```
**Result:** first run `insertedId: ObjectId('...'), matchedCount: 0, upsertedCount: 1`: there was no Lamp, so it was created from the filter + `$set` + `$setOnInsert`. Run it again: `matchedCount: 1, modifiedCount: 0, upsertedCount: 0`. The values are already the same, and `$setOnInsert` is skipped, so `createdAt` keeps its first value.

### 5.5 `replaceOne`: replaces the whole document
```js
db.products.replaceOne({ _id: 6 }, { name: "Bookshelf", price: 5900 })
db.products.findOne({ _id: 6 })
```
**Result:** `{ _id: 6, name: 'Bookshelf', price: 5900 }`. `category`, `stock` and `tags` are **gone**. That is why updates use `$set`: it changes only the fields you name.

### 5.6 `findOneAndUpdate`: update and get the document back
```js
db.products.findOneAndUpdate({ _id: 7 }, { $inc: { stock: -1 } }, { returnDocument: "after", projection: { _id: 0, name: 1, stock: 1 } })
```
**Result:** `{ name: 'Headphones', stock: 34 }`, the document **after** the change, in the same atomic step. Use `returnDocument: "before"` to get the old value.

---

## 6. Delete

Reset the data (section 2) first.

```text
db.<collection>.deleteOne( <filter> )    // the first match
db.<collection>.deleteMany( <filter> )   // every match
```

```js
db.products.deleteOne({ _id: 8 })
```
**Result:** `{ acknowledged: true, deletedCount: 1 }`. Run it again: `deletedCount: 0`, no error.

```js
db.products.deleteMany({ category: "Stationery" })
db.products.countDocuments()
```
**Result:** `deletedCount: 2` (Notebook and Pen; the Stapler is already gone), then `5`.

```js
db.products.findOneAndDelete({ category: "Furniture" }, { sort: { price: 1 } })
```
**Result:** returns the deleted document: the cheaper Furniture item, the Bookshelf.

```js
db.products.deleteMany({})
db.products.countDocuments()
db.products.drop()
```
**Result:** `deleteMany({})` removes every document but keeps the (empty) collection and its indexes; `drop()` removes the collection itself. **`deleteMany({})` with an empty filter deletes everything**, so double-check filters before you run a delete.

In real applications, records are often **not** deleted: a `deleted: true` flag (soft delete) or `active: false` keeps the history. The approval workflow does this (see [01-crud-cheatsheet.md](01-crud-cheatsheet.md), D1).

---

## 7. Operator reference

| Group | Operators |
|---|---|
| Comparison | `$eq` `$ne` `$gt` `$gte` `$lt` `$lte` `$in` `$nin` |
| Logical | `$and` `$or` `$nor` `$not` |
| Element | `$exists` `$type` |
| Array (query) | `$all` `$size` `$elemMatch` |
| Text | `$regex` (+ `$options: "i"`) |
| Update: fields | `$set` `$unset` `$inc` `$mul` `$rename` `$min` `$max` `$currentDate` `$setOnInsert` |
| Update: arrays | `$push` (+ `$each`) `$addToSet` `$pull` `$pop` |

| Method | Use |
|---|---|
| `insertOne` / `insertMany` | create |
| `find` / `findOne` / `countDocuments` / `distinct` | read |
| `updateOne` / `updateMany` / `replaceOne` / `findOneAndUpdate` | update (`{ upsert: true }` to insert when missing) |
| `deleteOne` / `deleteMany` / `findOneAndDelete` / `drop` | delete |

---

## 8. Try it yourself

Each question starts from **fresh data**: paste the section 2 block before each one. Answers are below each question; try before you open them.

**Q1.** Names and prices of Electronics cheaper than 3000, cheapest first.
<details><summary>Answer</summary>

```js
db.products.find({ category: "Electronics", price: { $lt: 3000 } }, { _id: 0, name: 1, price: 1 }).sort({ price: 1 })
```
Mouse 700, Headphones 2500.
</details>

**Q2.** Products tagged `school` that are in stock (stock more than 0).
<details><summary>Answer</summary>

```js
db.products.find({ tags: "school", stock: { $gt: 0 } }, { _id: 0, name: 1 })
```
Notebook, Pen.
</details>

**Q3.** How many products have a rating average of at least 4?
<details><summary>Answer</summary>

```js
db.products.countDocuments({ "rating.avg": { $gte: 4 } })
```
`5` (Laptop, Mouse, Notebook, Desk Chair, Headphones). The Bookshelf has no rating, so it does not match.
</details>

**Q4.** Products that have **no** `rating` **or** are out of stock.
<details><summary>Answer</summary>

```js
db.products.find({ $or: [{ rating: { $exists: false } }, { stock: 0 }] }, { _id: 0, name: 1 })
```
Desk Chair, Bookshelf, Stapler.
</details>

**Q5.** Restock the Stapler: add 25 to its stock and add the tag `restocked` (only once, however many times you run it).
<details><summary>Answer</summary>

```js
db.products.updateOne({ name: "Stapler" }, { $inc: { stock: 25 }, $addToSet: { tags: "restocked" } })
```
Running it twice adds stock twice (25 + 25) but the tag only once. Ask: which part is safe to repeat?
</details>

**Q6.** A 10 % price cut on every Furniture item, and record when it happened.
<details><summary>Answer</summary>

```js
db.products.updateMany({ category: "Furniture" }, { $mul: { price: 0.9 }, $currentDate: { updatedAt: true } })
```
`matchedCount: 2`. Desk Chair 7650, Bookshelf 5580.
</details>

**Q7.** Remove the `accessory` tag from every product that has it.
<details><summary>Answer</summary>

```js
db.products.updateMany({ tags: "accessory" }, { $pull: { tags: "accessory" } })
```
`modifiedCount: 2` (Mouse, Headphones).
</details>

**Q8.** Delete every product that is out of stock **and** costs less than 1000.
<details><summary>Answer</summary>

```js
db.products.deleteMany({ stock: 0, price: { $lt: 1000 } })
```
`deletedCount: 1` (Stapler). The Desk Chair is out of stock but costs 8500.
</details>

**Practise more:** [exercise/basic-practice.md](../exercise/basic-practice.md) has 32 short exercises with answers on this same data, for CRUD, aggregation, indexes and transactions.

**Next:** the same operators on the approval-workflow data, with SQL equivalents and the "guarded update" pattern: [01-crud-cheatsheet.md](01-crud-cheatsheet.md).
