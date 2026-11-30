// =============================================================================
// Stage 2 · 09 · SCHEMA VALIDATION: the database refuses badly shaped documents
// The Spring app validates first (Stage 3). This is the last line of defence against
// bugs, scripts and manual edits in Compass.
// Run after a reset:  mongosh scripts/00-reset-data.js && mongosh scripts/09-schema-validation.js
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);

const STATUS = ["DRAFT", "PENDING", "ESCALATED", "APPROVED", "REJECTED", "CLOSED"];
const PRIORITY = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];
const CATEGORY = ["FINANCE", "IT", "HR", "PROCUREMENT", "GENERAL"];
const ref = { bsonType: "object", required: ["userId", "name"], properties: { userId: { bsonType: "objectId" }, name: { bsonType: "string" } } };
const dateOrNull = { bsonType: ["date", "null"] };

// -----------------------------------------------------------------------------
h("9.1 Attach a $jsonSchema validator to users");
db.runCommand({
  collMod: "users",
  validator: {
    $jsonSchema: {
      bsonType: "object",
      required: ["name", "email", "passwordHash", "role", "active", "activeRequestCount", "createdAt"],
      properties: {
        name: { bsonType: "string", minLength: 2, maxLength: 60 },
        email: { bsonType: "string", pattern: "^[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}$", description: "lowercase email" },
        passwordHash: { bsonType: "string", pattern: "^\\$2[aby]\\$", description: "BCrypt hash, never plain text" },
        role: { enum: ["USER", "REVIEWER", "ADMIN"] },
        active: { bsonType: "bool" },
        activeRequestCount: { bsonType: ["int", "long"], minimum: 0, description: "can never go negative" },
        createdAt: { bsonType: "date" },
      },
    },
  },
  validationLevel: "strict",  // check every insert and update
  validationAction: "error",  // reject (the alternative "warn" only logs)
});
print("  users validator attached");

// -----------------------------------------------------------------------------
h("9.2 Attach a validator to requests");
db.runCommand({
  collMod: "requests",
  validator: {
    $jsonSchema: {
      bsonType: "object",
      required: ["requestNo", "title", "description", "category", "priority", "status", "createdBy",
                 "archived", "deleted", "history", "createdAt", "updatedAt", "version"],
      properties: {
        requestNo: { bsonType: "string", pattern: "^REQ-[0-9]{4}-[0-9]{6}$" },
        title: { bsonType: "string", minLength: 5, maxLength: 120 },
        description: { bsonType: "string", minLength: 10, maxLength: 2000 },
        category: { enum: CATEGORY },
        priority: { enum: PRIORITY },
        status: { enum: STATUS },
        createdBy: ref,
        assignedReviewer: { oneOf: [ref, { bsonType: "null" }] },
        submittedAt: dateOrNull,
        escalatedAt: dateOrNull,
        closedAt: dateOrNull,
        archivedAt: dateOrNull,
        deletedAt: dateOrNull,
        sla: {
          bsonType: ["object", "null"],
          properties: { dueAt: { bsonType: "date" }, breached: { bsonType: "bool" }, breachedAt: dateOrNull },
        },
        archived: { bsonType: "bool" },
        deleted: { bsonType: "bool" },
        history: {
          bsonType: "array",
          maxItems: 6, // bounded by design (Stage 1, 03 §3)
          items: {
            bsonType: "object",
            required: ["action", "toStatus", "performedBy", "at"],
            properties: { action: { enum: ["CREATED", "SUBMITTED", "ESCALATED", "APPROVED", "REJECTED", "CLOSED", "ARCHIVED"] },
                          toStatus: { enum: STATUS }, at: { bsonType: "date" } },
          },
        },
        createdAt: { bsonType: "date" },
        updatedAt: { bsonType: "date" },
        version: { bsonType: ["int", "long"], minimum: 0 },
      },
    },
  },
  validationLevel: "strict",
  validationAction: "error",
});
print("  requests validator attached");

// -----------------------------------------------------------------------------
h("9.3 Try to break the rules");
function attempt(label, fn) {
  try {
    fn();
    print(`  ACCEPTED  ${label}`);
  } catch (e) {
    // errInfo.details explains which rule failed (MongoDB 5.0+).
    // (Plain checks instead of ?.[0]: mongosh mishandles optional chaining on array indexes.)
    const rules = (e.errInfo && e.errInfo.details && e.errInfo.details.schemaRulesNotSatisfied) || [];
    const rule = rules.length ? rules[0] : {};
    let prop = "";
    if (rule.propertiesNotSatisfied && rule.propertiesNotSatisfied.length) prop = rule.propertiesNotSatisfied[0].propertyName;
    else if (rule.missingProperties) prop = rule.missingProperties.join(",") + " (missing)";
    print(`  REJECTED  ${label}  (code ${e.code}${prop ? ", field: " + prop : ""})`);
  }
}
const asha = db.users.findOne({ email: "asha@approvalflow.test" });
const goodRequest = () => ({
  requestNo: "REQ-2026-000099", title: "Valid request title", description: "A description that is long enough.",
  category: "IT", priority: "LOW", status: "DRAFT", createdBy: { userId: asha._id, name: asha.name },
  assignedReviewer: null, sla: null, archived: false, deleted: false,
  history: [{ action: "CREATED", fromStatus: null, toStatus: "DRAFT", performedBy: { userId: asha._id, name: asha.name, role: "USER" }, remarks: null, at: new Date() }],
  createdAt: new Date(), updatedAt: new Date(), version: 0,
});

attempt("valid request", () => db.requests.insertOne(goodRequest()));
attempt("status in lowercase 'pending'", () => db.requests.insertOne({ ...goodRequest(), requestNo: "REQ-2026-000100", status: "pending" }));
attempt("createdAt as a string", () => db.requests.insertOne({ ...goodRequest(), requestNo: "REQ-2026-000101", createdAt: "29/11/2026" }));
const { createdBy: _omit, ...noOwner } = goodRequest();
attempt("missing createdBy", () => db.requests.insertOne({ ...noOwner, requestNo: "REQ-2026-000102" }));
attempt("title too short", () => db.requests.insertOne({ ...goodRequest(), requestNo: "REQ-2026-000103", title: "Hi" }));
attempt("plain-text password", () => db.users.insertOne({ name: "Test", email: "t@approvalflow.test", passwordHash: "secret", role: "USER", active: true, activeRequestCount: 0, createdAt: new Date() }));
attempt("uppercase email", () => db.users.insertOne({ name: "Test", email: "T@ApprovalFlow.test", passwordHash: asha.passwordHash, role: "USER", active: true, activeRequestCount: 0, createdAt: new Date() }));
attempt("activeRequestCount below zero", () => db.users.updateOne({ email: "suresh@approvalflow.test" }, { $inc: { activeRequestCount: -1 } }));
attempt("7th history entry (REQ-2026-000001 has 5, push 2 more)", () => {
  const extra = { action: "CLOSED", toStatus: "CLOSED", performedBy: {}, at: new Date() };
  db.requests.updateOne({ requestNo: "REQ-2026-000001" }, { $push: { history: { $each: [extra, extra] } } });
});

// -----------------------------------------------------------------------------
h("9.4 See the validator later");
print("  db.getCollectionInfos({ name: 'requests' })[0].options.validator");
// What a validator CANNOT do:
//   - compare with other documents (no "only one PENDING per user")  -> unique/partial index
//   - know the old value on update (no "status may only go forward") -> guarded update filter
//   - tell inserts from updates (cannot make audit_logs insert-only) -> database user privileges
// Each rule needs the right tool. Stage 1, 03 §6 lists which one.

print("\nDone with the Stage 2 scripts. Now try exercises/practice.md");
