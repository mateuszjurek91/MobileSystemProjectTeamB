import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";

const project = "demo-focushydrate";
const authBase = "http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1";
const documents = "http://127.0.0.1:8080/v1/projects/" + project +
  "/databases/(default)/documents";

async function request(url, expected, { method = "GET", token, body } = {}) {
  const headers = { "Content-Type": "application/json" };
  if (token) headers.Authorization = "Bearer " + token;
  const response = await fetch(url, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    signal: AbortSignal.timeout(10000),
  });
  const result = await response.json();
  assert.equal(response.status, expected, method + " " + url + ": " + result.error?.message);
  return result;
}

function account(anonymous = false) {
  const body = anonymous
    ? { returnSecureToken: true }
    : { email: randomUUID() + "@example.invalid", password: "Test123456!", returnSecureToken: true };
  return request(authBase + "/accounts:signUp?key=demo-key", 200, { method: "POST", body });
}

function document(path, expected, actor, method = "GET", fields) {
  return request(documents + "/" + path, expected, {
    method,
    token: actor?.idToken,
    body: fields ? { fields } : undefined,
  });
}

const string = (stringValue) => ({ stringValue });
const map = (fields) => ({ mapValue: { fields } });
const [alice, bob, anonymous] = await Promise.all([account(), account(), account(true)]);
const history = "hydration/" + alice.localId + "/profiles/" + alice.localId;
await document(history, 200, alice, "PATCH", { days: map({}) });
await document(history, 200, alice);
await document(history, 403, bob);
await document(history, 403, anonymous);
await document(history, 403, undefined);
await document(history, 403, bob, "PATCH", { days: map({}) });
await document("accounts", 403, alice);

const spotId = randomUUID();
const spot = "water_spots/" + spotId;
await document(spot, 200, alice, "PATCH", { id: string(spotId), ownerId: string(alice.localId) });
await document(spot, 200, bob);
await document(spot, 403, bob, "DELETE");

const feedback = "spot_feedback/" + spotId + "_" + bob.localId;
await document(feedback, 200, bob, "PATCH", {
  spotId: string(spotId), authorId: string(bob.localId), note: string("Test"),
});
await document(feedback + "?updateMask.fieldPaths=votes", 200, alice, "PATCH", {
  votes: map({ [alice.localId]: string("LIKE") }),
});
await document(feedback + "?updateMask.fieldPaths=votes", 403, bob, "PATCH", {
  votes: map({ [alice.localId]: string("DISLIKE") }),
});
await document(feedback, 200, alice, "DELETE");
await document(spot, 200, alice, "DELETE");
console.log("Firebase emulator rules checks passed.");
