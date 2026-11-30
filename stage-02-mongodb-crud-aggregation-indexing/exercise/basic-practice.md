# Stage 2 · Basic Practice: CRUD, Aggregation, Indexes, Transactions

Short exercises on a small shop database, one topic at a time. Do these **before** [practice.md](practice.md), which uses the bigger approval-workflow data.

- Syntax help: [docs/00-crud-basics.md](../docs/00-crud-basics.md) (CRUD), [02](../docs/02-aggregation-guide.md) (aggregation), [03](../docs/03-indexing-and-explain.md) (indexes), [04](../docs/04-transactions-optional.md) (transactions). Each part below also starts with a short syntax reminder.
- Run the answers in **mongosh** or the **`>_ MONGOSH`** panel in Compass.
- Try each question first, then open **Answer** to check. Every answer was run on this data, and its result is shown.
- Keep a chain like `.sort(...).limit(...)` on the **same line** as `find(...)` when you paste.

---

## Setup (run before each part)

The same 8 products as docs/00, plus 7 orders. Paste the whole block; paste it again whenever you want fresh data.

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
db.orders.drop()
db.orders.insertMany([
  { _id: 101, productId: 2, customer: "asha",  qty: 2,  status: "DELIVERED", orderedAt: ISODate("2026-11-02T10:00:00Z") },
  { _id: 102, productId: 4, customer: "ravi",  qty: 10, status: "DELIVERED", orderedAt: ISODate("2026-11-05T09:30:00Z") },
  { _id: 103, productId: 1, customer: "asha",  qty: 1,  status: "SHIPPED",   orderedAt: ISODate("2026-11-20T14:00:00Z") },
  { _id: 104, productId: 7, customer: "meena", qty: 1,  status: "DELIVERED", orderedAt: ISODate("2026-11-21T11:15:00Z") },
  { _id: 105, productId: 3, customer: "ravi",  qty: 5,  status: "CANCELLED", orderedAt: ISODate("2026-11-25T16:45:00Z") },
  { _id: 106, productId: 2, customer: "meena", qty: 1,  status: "PLACED",    orderedAt: ISODate("2026-11-28T08:00:00Z") },
  { _id: 107, productId: 4, customer: "asha",  qty: 20, status: "PLACED",    orderedAt: ISODate("2026-12-01T12:00:00Z") }
])
```

**Result:** 8 products and 7 orders. `productId` in an order is the `_id` of a product.

| `_id` | Product | Category | Price | Stock | Tags |
|---|---|---|---|---|---|
| 1 | Laptop | Electronics | 55000 | 10 | computer, office |
| 2 | Mouse | Electronics | 700 | 150 | computer, accessory |
| 3 | Notebook | Stationery | 60 | 500 | paper, school |
| 4 | Pen | Stationery | 20 | 1000 | school |
| 5 | Desk Chair | Furniture | 8500 | 0 | office |
| 6 | Bookshelf | Furniture | 6200 | 7 | home |
| 7 | Headphones | Electronics | 2500 | 35 | audio, accessory |
| 8 | Stapler | Stationery | 250 | 0 | office, school |

---

## Part A · CRUD

**Syntax reminder**

```text
insertOne(doc)              insertMany([doc, doc])
find(filter, projection).sort({ f: 1 }).skip(n).limit(n)        countDocuments(filter)
updateOne(filter, { $set: {...}, $inc: {...}, $push: {...} })   updateMany(...)   { upsert: true }
deleteOne(filter)           deleteMany(filter)
operators: $eq $ne $gt $gte $lt $lte $in $nin · $and $or $not · $exists · $all $size $elemMatch · $regex
```

Run the setup, then do A1–A12 **in order** (some answers build on the one before).

**A1.** Add a product: Marker, Stationery, price 45, stock 200, tags `school` and `office`, with `_id: 9`. Then read it back.
<details><summary>Answer</summary>

```js
db.products.insertOne({ _id: 9, name: "Marker", category: "Stationery", price: 45, stock: 200, tags: ["school", "office"] })
db.products.findOne({ _id: 9 })
```
**Result:** `{ acknowledged: true, insertedId: 9 }`, then the Marker document.
</details>

**A2.** Add two orders in one call: `_id` 108, Bookshelf (product 6), customer `divya`, qty 1, status `PLACED`; and `_id` 109, Marker (product 9), customer `divya`, qty 3, status `PLACED`. Both with the current date in `orderedAt`.
<details><summary>Answer</summary>

```js
db.orders.insertMany([
  { _id: 108, productId: 6, customer: "divya", qty: 1, status: "PLACED", orderedAt: new Date() },
  { _id: 109, productId: 9, customer: "divya", qty: 3, status: "PLACED", orderedAt: new Date() }
])
```
**Result:** `{ acknowledged: true, insertedIds: { '0': 108, '1': 109 } }`
</details>

**A3.** Products that are in stock but running low (stock from 1 to 50): name and stock only, without `_id`, lowest stock first.
<details><summary>Answer</summary>

```js
db.products.find({ stock: { $gte: 1, $lte: 50 } }, { _id: 0, name: 1, stock: 1 }).sort({ stock: 1 })
```
**Result:** Bookshelf 7, Laptop 10, Headphones 35. (`$gte: 1` leaves out the two products with stock 0.)
</details>

**A4.** Electronics **or** Furniture products that cost less than 7000. Names only.
<details><summary>Answer</summary>

```js
db.products.find({ category: { $in: ["Electronics", "Furniture"] }, price: { $lt: 7000 } }, { _id: 0, name: 1 })
```
**Result:** Mouse, Bookshelf, Headphones. (Laptop and Desk Chair cost 7000 or more.)
</details>

**A5.** Products tagged `school` but **not** tagged `paper`.
<details><summary>Answer</summary>

```js
db.products.find({ tags: { $all: ["school"], $nin: ["paper"] } }, { _id: 0, name: 1 })
```
**Result:** Pen, Stapler, Marker. (The Notebook is tagged `paper`.)
You cannot write `{ tags: "school", tags: { $ne: "paper" } }`: a JavaScript object keeps only the **last** `tags` key. Put both operators on one field, or use `$and`.
</details>

**A6.** Page 2 of all products sorted by price, cheapest first, 3 per page. Name and price only.
<details><summary>Answer</summary>

```js
db.products.find({}, { _id: 0, name: 1, price: 1 }).sort({ price: 1 }).skip(3).limit(3)
```
**Result:** Stapler 250, Mouse 700, Headphones 2500.
(Page 1 is Pen, Marker, Notebook: the Marker from A1 is now in the list.)
</details>

**A7.** The Mouse goes on sale: set its price to 650 and add the tag `sale`, making sure `sale` is never added twice. Run your update twice and check.
<details><summary>Answer</summary>

```js
db.products.updateOne({ name: "Mouse" }, { $set: { price: 650 }, $addToSet: { tags: "sale" } })
db.products.updateOne({ name: "Mouse" }, { $set: { price: 650 }, $addToSet: { tags: "sale" } })
db.products.findOne({ name: "Mouse" }, { _id: 0, price: 1, tags: 1 })
```
**Result:** first `modifiedCount: 1`, second `modifiedCount: 0` (nothing new to change), then `{ price: 650, tags: [ 'computer', 'accessory', 'sale' ] }`: `sale` only once. With `$push` it would be there twice.
</details>

**A8.** Mark every out-of-stock product with `status: "OUT_OF_STOCK"`. How many changed?
<details><summary>Answer</summary>

```js
db.products.updateMany({ stock: 0 }, { $set: { status: "OUT_OF_STOCK" } })
```
**Result:** `matchedCount: 2, modifiedCount: 2` (Desk Chair, Stapler).
</details>

**A9.** 20 Desk Chairs arrived: add 20 to its stock, remove its `status` field, and record the server time in `restockedAt`, all in one update.
<details><summary>Answer</summary>

```js
db.products.updateOne({ name: "Desk Chair" }, { $inc: { stock: 20 }, $unset: { status: "" }, $currentDate: { restockedAt: true } })
db.products.findOne({ name: "Desk Chair" }, { _id: 0, stock: 1, status: 1, restockedAt: 1 })
```
**Result:** `{ stock: 20, restockedAt: ISODate('<now>') }`. No `status` any more.
</details>

**A10.** Remove every review with fewer than 3 stars, from all products.
<details><summary>Answer</summary>

```js
db.products.updateMany({}, { $pull: { reviews: { stars: { $lt: 3 } } } })
db.products.findOne({ name: "Mouse" }, { _id: 0, reviews: 1 })
```
**Result:** `matchedCount: 9, modifiedCount: 1`: all 9 products were checked, only the Mouse changed (meena's 2-star review removed). The Mouse now has `{ reviews: [ { user: 'asha', stars: 4 } ] }`.
</details>

**A11.** Add a Globe (Home, price 1200, stock 5) **only if** there is no product called Globe yet. Run it twice: there must still be one Globe.
<details><summary>Answer</summary>

```js
db.products.updateOne({ name: "Globe" }, { $setOnInsert: { category: "Home", price: 1200, stock: 5 } }, { upsert: true })
db.products.updateOne({ name: "Globe" }, { $setOnInsert: { category: "Home", price: 1200, stock: 5 } }, { upsert: true })
db.products.countDocuments({ name: "Globe" })
```
**Result:** first `upsertedCount: 1`, second `matchedCount: 1, upsertedCount: 0`, count `1`. The second run matched the Globe and `$setOnInsert` did nothing.
</details>

**A12.** Delete every cancelled order. How many orders are left?
<details><summary>Answer</summary>

```js
db.orders.deleteMany({ status: "CANCELLED" })
db.orders.countDocuments()
```
**Result:** `deletedCount: 1` (order 105), then `8` (7 + 2 from A2 − 1).
</details>

---

## Part B · Aggregation

**Syntax reminder**

```text
db.coll.aggregate([ stage, stage, ... ])        each stage hands its output to the next
{ $match: filter }                              WHERE
{ $group: { _id: "$field", n: { $sum: 1 }, total: { $sum: "$x" }, avg: { $avg: "$x" }, low: { $min: "$x" }, high: { $max: "$x" } } }
{ $project: { _id: 0, name: 1, newField: { $multiply: ["$a", "$b"] } } }
{ $sort: { n: -1 } }   { $limit: 3 }   { $count: "name" }   { $unwind: "$arrayField" }
{ $lookup: { from: "other", localField: "a", foreignField: "b", as: "joined" } }
```

Run the setup first. These exercises change no data.

**B1.** How many products are there in each category?
<details><summary>Answer</summary>

```js
db.products.aggregate([
  { $group: { _id: "$category", products: { $sum: 1 } } },
  { $sort: { products: -1, _id: 1 } }
])
```
**Result:** Electronics 3, Stationery 3, Furniture 2.
SQL: `SELECT category, COUNT(*) FROM products GROUP BY category`.
</details>

**B2.** For each category: the cheapest price, the most expensive price, and the average price rounded to whole rupees.
<details><summary>Answer</summary>

```js
db.products.aggregate([
  { $group: { _id: "$category", cheapest: { $min: "$price" }, dearest: { $max: "$price" }, avg: { $avg: "$price" } } },
  { $project: { _id: 0, category: "$_id", cheapest: 1, dearest: 1, avgPrice: { $round: ["$avg", 0] } } },
  { $sort: { category: 1 } }
])
```
**Result:** 
```text
{ category: 'Electronics', cheapest: 700,  dearest: 55000, avgPrice: 19400 }
{ category: 'Furniture',   cheapest: 6200, dearest: 8500,  avgPrice: 7350 }
{ category: 'Stationery',  cheapest: 20,   dearest: 250,   avgPrice: 110 }
```
</details>

**B3.** The value of the stock in each category (price × stock, added up), highest first.
<details><summary>Answer</summary>

```js
db.products.aggregate([
  { $group: { _id: "$category", stockValue: { $sum: { $multiply: ["$price", "$stock"] } } } },
  { $sort: { stockValue: -1 } }
])
```
**Result:** Electronics 742500, Stationery 50000, Furniture 43400. (Out-of-stock products add 0.)
</details>

**B4.** Total quantity ordered by each customer, **ignoring cancelled orders**, biggest buyer first.
<details><summary>Answer</summary>

```js
db.orders.aggregate([
  { $match: { status: { $ne: "CANCELLED" } } },
  { $group: { _id: "$customer", totalQty: { $sum: "$qty" }, orders: { $sum: 1 } } },
  { $sort: { totalQty: -1 } }
])
```
**Result:** asha 23 (3 orders), ravi 10 (1), meena 2 (2). Ravi's cancelled order (qty 5) is not counted.
`$match` comes **first**, so cancelled orders never reach `$group` (and an index on `status` could be used).
</details>

**B5.** The 3 most used tags, with how many products use each.
<details><summary>Answer</summary>

```js
db.products.aggregate([
  { $unwind: "$tags" },
  { $group: { _id: "$tags", products: { $sum: 1 } } },
  { $sort: { products: -1, _id: 1 } },
  { $limit: 3 }
])
```
**Result:** office 3, school 3, accessory 2. (`_id: 1` in `$sort` decides the tie between accessory and computer, both 2.)
`$unwind` turns one product with 2 tags into 2 documents, one per tag. Try the pipeline with only the first stage to see it.
</details>

**B6.** Every order that is not cancelled, with the **product name** and the **line total** (qty × price).
<details><summary>Answer</summary>

```js
db.orders.aggregate([
  { $match: { status: { $ne: "CANCELLED" } } },
  { $lookup: { from: "products", localField: "productId", foreignField: "_id", as: "product" } },
  { $unwind: "$product" },
  { $project: { _id: 1, customer: 1, product: "$product.name", qty: 1, lineTotal: { $multiply: ["$qty", "$product.price"] } } },
  { $sort: { _id: 1 } }
])
```
**Result:** 
```text
{ _id: 101, customer: 'asha',  qty: 2,  product: 'Mouse',      lineTotal: 1400 }
{ _id: 102, customer: 'ravi',  qty: 10, product: 'Pen',        lineTotal: 200 }
{ _id: 103, customer: 'asha',  qty: 1,  product: 'Laptop',     lineTotal: 55000 }
{ _id: 104, customer: 'meena', qty: 1,  product: 'Headphones', lineTotal: 2500 }
{ _id: 106, customer: 'meena', qty: 1,  product: 'Mouse',      lineTotal: 700 }
{ _id: 107, customer: 'asha',  qty: 20, product: 'Pen',        lineTotal: 400 }
```
`$lookup` always returns an **array** (`product: [ {...} ]`); `$unwind` turns it into a single object so `$product.price` works.
</details>

**B7.** Revenue per product from non-cancelled orders: the top 2.
<details><summary>Answer</summary>

```js
db.orders.aggregate([
  { $match: { status: { $ne: "CANCELLED" } } },
  { $lookup: { from: "products", localField: "productId", foreignField: "_id", as: "product" } },
  { $unwind: "$product" },
  { $group: { _id: "$product.name", revenue: { $sum: { $multiply: ["$qty", "$product.price"] } } } },
  { $sort: { revenue: -1 } },
  { $limit: 2 }
])
```
**Result:** Laptop 55000, Headphones 2500. (Mouse 2100 and Pen 600 come next.)
</details>

**B8.** Number of orders per month (`2026-11`, `2026-12`, ...), oldest month first.
<details><summary>Answer</summary>

```js
db.orders.aggregate([
  { $group: { _id: { $dateToString: { date: "$orderedAt", format: "%Y-%m" } }, orders: { $sum: 1 } } },
  { $sort: { _id: 1 } }
])
```
**Result:** `2026-11` → 6, `2026-12` → 1.
</details>

**B9.** How many orders are still waiting (`PLACED`)? Use `$count`.
<details><summary>Answer</summary>

```js
db.orders.aggregate([{ $match: { status: "PLACED" } }, { $count: "waiting" }])
```
**Result:** `{ waiting: 2 }` (orders 106 and 107).
Same number as `db.orders.countDocuments({ status: "PLACED" })`; `$count` is the pipeline way, useful at the end of a longer pipeline.
</details>

---

## Part C · Indexes

**Syntax reminder**

```text
db.coll.createIndex({ field: 1 })                     single field (1 = ascending, -1 = descending)
db.coll.createIndex({ a: 1, b: -1 })                  compound: order matters (Equality, Sort, Range)
db.coll.createIndex({ f: 1 }, { unique: true })       no two documents with the same value
db.coll.createIndex({ at: 1 }, { expireAfterSeconds: 60 })   TTL: delete documents automatically
db.coll.createIndex({ name: "text" })                 keyword search with $text
db.coll.getIndexes()     db.coll.dropIndex("name_1")
db.coll.find(...).explain("executionStats")           how MongoDB ran the query
```

Run the setup first (it drops the collections, so it also removes any indexes you made). Then paste this helper once; it prints the important parts of `explain()` on one line:

```js
const planOf = (e) => { const out = []; const walk = (n) => { if (!n || typeof n !== "object") return; if (n.stage) out.push(n.indexName ? n.stage + "(" + n.indexName + ")" : n.stage); [n.queryPlan, n.inputStage].forEach(walk); (n.inputStages || []).forEach(walk); }; walk(e.queryPlanner.winningPlan); const s = e.executionStats; return { plan: out.join(" <- "), returned: s.nReturned, keysExamined: s.totalKeysExamined, docsExamined: s.totalDocsExamined }; };
```

How to read it: `COLLSCAN` = read every document (no index used). `IXSCAN` = used an index. `SORT` = sorted in memory. Good queries have `docsExamined` close to `returned`.

Do C1–C7 **in order**.

**C1.** Find the Electronics products and look at the plan **before** any index exists.
<details><summary>Answer</summary>

```js
planOf(db.products.find({ category: "Electronics" }).explain("executionStats"))
```
**Result:** `{ plan: 'COLLSCAN', returned: 3, keysExamined: 0, docsExamined: 8 }`
All 8 documents were read to return 3.
</details>

**C2.** Create an index on `category` and run the same query again.
<details><summary>Answer</summary>

```js
db.products.createIndex({ category: 1 })
planOf(db.products.find({ category: "Electronics" }).explain("executionStats"))
```
**Result:** `category_1` (the index name MongoDB chose), then `{ plan: 'FETCH <- IXSCAN(category_1)', returned: 3, keysExamined: 3, docsExamined: 3 }`
Only the 3 matching documents were read.
</details>

**C3.** Make sure no two products can have the same name. Prove it by inserting a second "Pen".
<details><summary>Answer</summary>

```js
db.products.createIndex({ name: 1 }, { unique: true })
db.products.insertOne({ name: "Pen", category: "Stationery", price: 15 })
```
**Result:** `name_1`, then `MongoServerError: E11000 duplicate key error ... index: name_1 dup key: { name: "Pen" }`. The database refuses it, whatever the application code does.
</details>

**C4.** The shop's category page shows one category, most expensive first. Create the right compound index, and show that the plan has **no `SORT`** stage.
<details><summary>Answer</summary>

```js
planOf(db.products.find({ category: "Electronics" }).sort({ price: -1 }).explain("executionStats"))
db.products.createIndex({ category: 1, price: -1 })
planOf(db.products.find({ category: "Electronics" }).sort({ price: -1 }).explain("executionStats"))
```
**Result:** before: `{ plan: 'SORT <- FETCH <- IXSCAN(category_1)', ... }`: the index from C2 finds the rows, but they still have to be sorted in memory. After the compound index: `{ plan: 'FETCH <- IXSCAN(category_1_price_-1)', returned: 3, keysExamined: 3, docsExamined: 3 }`: no `SORT`.
Equality field (`category`) first, then the sort field (`price`), in the same direction as the sort. The index is already in the right order, so no sorting is needed.
</details>

**C5.** List the indexes. Then drop `category_1`: does the Furniture query still use an index? Why?
<details><summary>Answer</summary>

```js
db.products.getIndexes().map(i => i.name)
db.products.dropIndex("category_1")
planOf(db.products.find({ category: "Furniture" }).explain("executionStats"))
```
**Result:** `[ '_id_', 'category_1', 'name_1', 'category_1_price_-1' ]`, then `{ nIndexesWas: 4, ok: 1 }`, then `{ plan: 'FETCH <- IXSCAN(category_1_price_-1)', returned: 2, ... }`
Yes: the **prefix rule**. An index on `{ category, price }` also serves queries on `category` alone (its first field). So `category_1` was not needed any more: every index slows down writes, so drop the ones you do not need.
</details>

**C6.** Shopping carts should delete themselves 60 seconds after creation. Create the collection's TTL index and test it.
<details><summary>Answer</summary>

```js
db.carts.drop()
db.carts.createIndex({ createdAt: 1 }, { expireAfterSeconds: 60 })
db.carts.insertOne({ customer: "asha", items: [2, 4], createdAt: new Date() })
db.carts.countDocuments()
```
**Result:** `createdAt_1`, the insert, then `1`. Wait about 2 minutes (the database checks once a minute) and run `db.carts.countDocuments()` again: `0`.
</details>

**C7.** A search box: find products whose name contains the word "desk" or "book", ignoring case.
<details><summary>Answer</summary>

```js
db.products.createIndex({ name: "text" })
db.products.find({ $text: { $search: "desk book" } }, { _id: 0, name: 1 })
```
**Result:** Desk Chair only.
A text index matches **whole words** (any case): "desk" finds "Desk Chair", "book" finds nothing for "Notebook" or "Bookshelf". For "contains these letters", use `$regex` (see docs/00, 4.9), which cannot use an index well.
</details>

---

## Part D · Transactions

**Syntax reminder**

```text
const session = db.getMongo().startSession()
session.withTransaction(() => {
  const coll = session.getDatabase("mongo_basics").coll    // use the SESSION's collections inside
  ... writes ...
  if (problem) throw new Error("WHY")                       // throwing undoes every write in the block
})
session.endSession()
```

A transaction needs a **replica set** (MongoDB Atlas always has one). Check with `rs.status().ok`: it must print `1`. If you get an error, see [docs/04](../docs/04-transactions-optional.md) to start a one-node replica set.

Run the setup first. Then paste this function once. It places an order: it lowers the stock **and** inserts the order, both or neither.

```js
function placeOrder(orderId, productId, customer, qty) {
  const session = db.getMongo().startSession();
  try {
    session.withTransaction(() => {
      const products = session.getDatabase("mongo_basics").products;
      const orders = session.getDatabase("mongo_basics").orders;

      // write 1: insert the order
      orders.insertOne({ _id: orderId, productId, customer, qty, status: "PLACED", orderedAt: new Date() });

      // write 2: take the stock, only if there is enough (a guarded update)
      const r = products.updateOne({ _id: productId, stock: { $gte: qty } }, { $inc: { stock: -qty } });
      if (r.modifiedCount === 0) throw new Error("NOT_ENOUGH_STOCK");
    });
    return "ORDER PLACED";
  } catch (e) {
    return "ORDER REJECTED: " + e.message;
  } finally {
    session.endSession();
  }
}
```

**D1.** meena orders 2 Headphones (product 7). Place the order and check both collections.
<details><summary>Answer</summary>

```js
placeOrder(110, 7, "meena", 2)
db.products.findOne({ _id: 7 }, { _id: 0, name: 1, stock: 1 })
db.orders.findOne({ _id: 110 }, { _id: 0, customer: 1, qty: 1, status: 1 })
```
**Result:** `ORDER PLACED`, then `{ name: 'Headphones', stock: 33 }` (35 − 2), then `{ customer: 'meena', qty: 2, status: 'PLACED' }`.
</details>

**D2.** ravi orders 100 Headphones. There are not enough. What happens to the order that `placeOrder` inserted **before** it checked the stock?
<details><summary>Answer</summary>

```js
placeOrder(111, 7, "ravi", 100)
db.orders.findOne({ _id: 111 })
db.products.findOne({ _id: 7 }, { _id: 0, stock: 1 })
```
**Result:** `ORDER REJECTED: NOT_ENOUGH_STOCK`, then `null` (order 111 does not exist), then `{ stock: 33 }` (unchanged).
The order **was** inserted (write 1), but the `throw` after write 2 rolled the whole transaction back, so it is gone. Without a transaction, order 111 would stay in the database with no stock behind it.
</details>

**D3.** Undo by hand: start a transaction, mark order 101 as `RETURNED` and add 2 Mice back to stock, look at the data **inside** and **outside** the transaction, then abort. Is anything changed?
<details><summary>Answer</summary>

```js
const s = db.getMongo().startSession()
s.startTransaction()
s.getDatabase("mongo_basics").orders.updateOne({ _id: 101 }, { $set: { status: "RETURNED" } })
s.getDatabase("mongo_basics").products.updateOne({ _id: 2 }, { $inc: { stock: 2 } })
s.getDatabase("mongo_basics").orders.findOne({ _id: 101 }).status
db.orders.findOne({ _id: 101 }).status
s.abortTransaction()
s.endSession()
db.orders.findOne({ _id: 101 }).status
db.products.findOne({ _id: 2 }).stock
```
**Result:** inside: `RETURNED`; outside, before the abort: `DELIVERED`; after the abort: `DELIVERED` and Mouse stock `150`. Nothing changed.
Inside the transaction you see your own changes; outside, nobody sees them until a commit. `abortTransaction()` throws them away. (`commitTransaction()` would have made both changes visible together.)
</details>

**D4.** (Discussion) Could `placeOrder` work **without** a transaction? Change the order of the two writes and say what you would do if the second write failed.
<details><summary>Answer</summary>

Yes, with care: **take the stock first** with the guarded `updateOne` (if it matches nothing, stop: nothing was written), **then** insert the order. If the insert fails, give the stock back with `$inc: { stock: +qty }`: a *compensating* update. That is exactly how the approval workflow's SUBMIT works without a transaction (docs/04 and script 05). A transaction is simpler to reason about, but needs a replica set.
</details>
