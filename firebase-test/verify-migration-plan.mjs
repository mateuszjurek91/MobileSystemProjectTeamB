import assert from "node:assert/strict";

const day = "2026-01-01";

/**
 * Compute migration destinations from an administrator-provided inventory.
 * Documents remain in their original locations until verified separately.
 */
function planMigration(accounts, backups) {
  const byId = new Map();
  const emails = new Set();
  for (const { id, email } of accounts) {
    const normalizedEmail = email.trim().toLowerCase();
    assert.match(id, /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i);
    assert.ok(!byId.has(id) && !emails.has(normalizedEmail), "Duplicate account or email");
    emails.add(normalizedEmail);
    byId.set(id, { uid: id, email: normalizedEmail, days: new Map(), conflicts: new Set() });
  }
  for (const { profileId, days } of backups) {
    const account = byId.get(profileId);
    assert.ok(account, "Backup has no matching account");
    for (const [date, entry] of Object.entries(days)) {
      const current = account.days.get(date);
      if (current && (current.ml !== entry.ml || current.goal !== entry.goal)) {
        account.conflicts.add(date);
      }
      account.days.set(date, entry);
    }
  }
  return [...byId.values()].map(({ uid, email, days, conflicts }) => ({
    uid,
    email,
    destination: "hydration/" + uid + "/profiles/" + uid,
    history: conflicts.size ? null : Object.fromEntries(days),
    conflictingDates: [...conflicts].sort(),
  }));
}

const id = "66e1775f-124f-4dcf-aa27-c8186a4e91e1";
const accounts = [{ id, email: "Fixture@EXAMPLE.INVALID" }];
const first = { [day]: { ml: 0, goal: 2000 } };
const second = { "2026-01-02": { ml: 250, goal: 2000 } };
const [plan] = planMigration(accounts, [{ profileId: id, days: first }, { profileId: id, days: second }]);
assert.equal(plan.uid, id);
assert.equal(plan.email, "fixture@example.invalid");
assert.equal(plan.destination, "hydration/" + id + "/profiles/" + id);
assert.deepEqual(plan.history, { ...first, ...second });
const [conflict] = planMigration(accounts, [
  { profileId: id, days: first },
  { profileId: id, days: { [day]: { ml: 500, goal: 2000 } } },
]);
assert.equal(conflict.history, null);
assert.deepEqual(conflict.conflictingDates, [day]);
assert.throws(() => planMigration(accounts, [{ profileId: "unknown", days: first }]), /matching account/);
assert.throws(() => planMigration([...accounts, ...accounts], []), /Duplicate/);
console.log("Synthetic migration rehearsal passed.");
