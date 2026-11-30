// =============================================================================
// Stage 2 · 00 · Reset the database to the sample data
// Run:  mongosh scripts/00-reset-data.js          (from the stage-02 folder)
//       mongosh "<your Atlas URI>" scripts/00-reset-data.js
// Safe to run any time: it drops and reloads only the approval_workflow database.
// =============================================================================
const fs = require("fs");
const path = require("path");

db = db.getSiblingDB("approval_workflow");

const scriptDir = typeof __dirname !== "undefined" ? __dirname : path.resolve("scripts");
const dataDir = path.resolve(scriptDir, "..", "data");
const collections = ["users", "requests", "audit_logs", "workflow_config", "counters"];

print(`Resetting database '${db.getName()}' from ${dataDir}`);
db.dropDatabase();

for (const name of collections) {
  const text = fs.readFileSync(path.join(dataDir, `${name}.json`), "utf8");
  // relaxed:false keeps $numberLong as Long and turns plain numbers into Int32/Double
  const docs = EJSON.parse(text, { relaxed: false });
  db.getCollection(name).insertMany(docs);
  print(`  ${name.padEnd(16)} ${db.getCollection(name).countDocuments()} documents`);
}

// Demo collections created by later scripts are removed by dropDatabase() above.
print("Done. Only the default _id indexes exist; script 07 creates the rest.");
