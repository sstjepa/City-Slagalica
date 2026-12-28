// © 2026 sstjepa. Sva prava zadržana.
// Runs against the local Firebase emulators: npm test
const { test, before, after } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { initializeApp: initAdmin } = require("firebase-admin/app");
const { getAuth: adminAuth } = require("firebase-admin/auth");
const { getFirestore: adminFirestore } = require("firebase-admin/firestore");
const { getStorage: adminStorage } = require("firebase-admin/storage");
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { initializeApp, deleteApp } = require("firebase/app");
const { getAuth, connectAuthEmulator, createUserWithEmailAndPassword } = require("firebase/auth");
const { getFunctions, connectFunctionsEmulator, httpsCallable } = require("firebase/functions");
const { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs } = require("firebase/firestore");
const { ref, uploadBytes } = require("firebase/storage");
const { migrate } = require("../scripts/migrate");

const projectId = process.env.GCLOUD_PROJECT;
const admin = initAdmin({ projectId });
const db = adminFirestore(admin);
const bucket = JSON.parse(process.env.FIREBASE_CONFIG ?? "{}").storageBucket ?? `${projectId}.appspot.com`;
const root = path.join(__dirname, "../..");
const apps = [];
let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId,
    firestore: { rules: fs.readFileSync(`${root}/firestore.rules`, "utf8") },
    storage: { rules: fs.readFileSync(`${root}/storage.rules`, "utf8") },
  });
});

after(async () => {
  await env.cleanup();
  await Promise.all(apps.map(deleteApp));
});

let counter = 0;
const unique = (prefix) => `${prefix}${Date.now().toString(36)}${counter++}`;
const profile = (username) => ({ username, firstName: "Ana", lastName: "Anić", phoneNumber: "061" });
const place = { title: "Fontana", description: "opis", category: "park", quizQuestion: "?", quizAnswer: "Knez", lat: 44.8, lng: 20.4 };

/** A signed-in player that can call the functions. */
async function player() {
  const app = initializeApp({ projectId, apiKey: "demo" }, unique("app"));
  apps.push(app);
  const auth = getAuth(app);
  connectAuthEmulator(auth, "http://127.0.0.1:9099", { disableWarnings: true });
  const functions = getFunctions(app, "europe-west1");
  connectFunctionsEmulator(functions, "127.0.0.1", 5001);
  const { user } = await createUserWithEmailAndPassword(auth, `${unique("u")}@x.rs`, "lozinka1");
  return { uid: user.uid, call: async (name, data) => (await httpsCallable(functions, name)(data)).data };
}

async function playerWithProfile() {
  const p = await player();
  p.username = unique("p");
  await p.call("createProfile", profile(p.username));
  return p;
}

const user = async (uid) => (await db.doc(`users/${uid}`).get()).data();
const rejects = (promise, code) => assert.rejects(promise, (e) => e.code === `functions/${code}`);

test("a username belongs to the first account, whatever the letter case", async () => {
  const [first, second] = [await player(), await player()];
  const name = unique("Pera");
  await first.call("createProfile", profile(name));
  await rejects(second.call("createProfile", profile(name.toUpperCase())), "already-exists");
  assert.equal(await user(second.uid), undefined);
  await second.call("createProfile", profile(unique("mika")));

  await first.call("createProfile", profile(unique("drugo")));
  assert.equal((await user(first.uid)).username, name, "repeating the call must not change the profile");
});

test("createProfile rejects bad names and anonymous calls", async () => {
  const p = await player();
  for (const bad of ["ab", "a/b", "__x__", "ime prezime", "a".repeat(21)]) {
    await rejects(p.call("createProfile", profile(bad)), "invalid-argument");
  }
  const app = initializeApp({ projectId, apiKey: "demo" }, unique("anon"));
  apps.push(app);
  const functions = getFunctions(app, "europe-west1");
  connectFunctionsEmulator(functions, "127.0.0.1", 5001);
  await rejects(httpsCallable(functions, "createProfile")(profile("pera")), "unauthenticated");
});

test("a profile needs only a username and a first name", async () => {
  const p = await player();
  const username = unique("g");
  await rejects(p.call("createProfile", { username, lastName: "Anić" }), "invalid-argument");
  await p.call("createProfile", { username, firstName: "Ana", lastName: "", phoneNumber: "" });
  const saved = (await db.doc(`users/${p.uid}/private/profile`).get()).data();
  assert.deepEqual(saved, { firstName: "Ana", lastName: "", phoneNumber: "" });
});

test("adding a place and answering its quiz gives points exactly once", async () => {
  const [author, guest] = [await playerWithProfile(), await playerWithProfile()];
  const { id } = await author.call("addPoi", { ...place, imagePreview: "/9j/" });
  assert.equal((await user(author.uid)).points, 5);
  const saved = (await db.doc(`pois/${id}`).get()).data();
  assert.equal(saved.author, author.username);
  assert.equal(saved.imagePreview, "/9j/");
  assert.equal(saved.quizAnswer, undefined);

  const answer = (text) => guest.call("answerQuiz", { poiId: id, answer: text });
  assert.deepEqual(await answer("Miloš"), { result: "WRONG" });
  const twice = await Promise.all([answer(" knez "), answer("KNEZ")]);
  assert.deepEqual(twice.map((r) => r.result).sort(), ["ALREADY_ANSWERED", "CORRECT"]);
  const after = await user(guest.uid);
  assert.equal(after.points, 10);
  assert.equal(after.quizzesCompleted, 1);
  await rejects(guest.call("answerQuiz", { poiId: "nema", answer: "x" }), "not-found");
});

test("the author gets no points for the question about their own place", async () => {
  const author = await playerWithProfile();
  const { id } = await author.call("addPoi", place);
  for (const answer of [place.quizAnswer, "Miloš"]) {
    await rejects(author.call("answerQuiz", { poiId: id, answer }), "permission-denied");
  }
  const { points, quizzesCompleted } = await user(author.uid);
  assert.deepEqual([points, quizzesCompleted], [5, 0]);
  assert.deepEqual((await db.doc(`pois/${id}`).get()).get("answeredBy"), []);
});

test("addPoi rejects missing text and impossible coordinates", async () => {
  const p = await playerWithProfile();
  await rejects(p.call("addPoi", { ...place, title: " " }), "invalid-argument");
  await rejects(p.call("addPoi", { ...place, lat: 91 }), "invalid-argument");
  await rejects(p.call("addPoi", { ...place, lng: "20" }), "invalid-argument");
  await rejects(p.call("addPoi", { ...place, imagePreview: "a".repeat(4001) }), "invalid-argument");
});

test("deleting an account removes everything about the player but keeps the places", async () => {
  const [leaving, staying, third] = [await playerWithProfile(), await playerWithProfile(), await playerWithProfile()];
  const own = await leaving.call("addPoi", place);
  const foreign = await staying.call("addPoi", place);
  await staying.call("answerQuiz", { poiId: own.id, answer: "Knez" });
  for (const p of [leaving, third]) await p.call("answerQuiz", { poiId: foreign.id, answer: "Knez" });
  for (const p of [leaving, staying]) {
    await db.doc(`user_locations/${p.uid}`).set({ latitude: 1 });
  }
  const photos = [`user_photos/${leaving.uid}/profile.jpg`, `user_photos/${leaving.username}.jpg`, `user_photos/${staying.uid}/profile.jpg`,
    `poi_photos/${leaving.uid}/1.jpg`].map((name) => adminStorage(admin).bucket(bucket).file(name));
  for (const photo of photos) await photo.save("x");

  await rejects(leaving.call("deleteAccount", {}), "invalid-argument"); // the request that only wakes the function up
  assert.equal((await user(leaving.uid)).username, leaving.username);

  await leaving.call("deleteAccount", { confirm: true });
  const left = [`users/${leaving.uid}`, `users/${leaving.uid}/private/profile`, `usernames/${leaving.username}`, `user_locations/${leaving.uid}`];
  for (const path of left) assert.equal((await db.doc(path).get()).exists, false, path);
  await assert.rejects(adminAuth(admin).getUser(leaving.uid), { code: "auth/user-not-found" });
  assert.deepEqual(await Promise.all(photos.map(async (photo) => (await photo.exists())[0])), [false, false, true, true]);

  const [ownPlace, foreignPlace] = (await db.getAll(db.doc(`pois/${own.id}`), db.doc(`pois/${foreign.id}`))).map((d) => d.data());
  assert.equal(ownPlace.author, "Obrisan igrač");
  assert.equal(ownPlace.authorUid, "");
  assert.equal(ownPlace.title, place.title);
  assert.deepEqual([ownPlace.answeredBy, foreignPlace.answeredBy], [[staying.uid], [third.uid]]);
  assert.equal(foreignPlace.author, staying.username);
  assert.equal((await user(staying.uid)).points, 15);
  assert.ok((await db.doc(`user_locations/${staying.uid}`).get()).exists);
  await adminAuth(admin).getUser(staying.uid);

  const next = await player(); // the username is free again
  await next.call("createProfile", profile(leaving.username));
  assert.equal((await user(next.uid)).points, 0);
});

test("rules: strangers see nothing, players cannot touch points, answers or other profiles", async () => {
  const p = await playerWithProfile();
  const { id } = await p.call("addPoi", place);
  const anonymous = env.unauthenticatedContext().firestore();
  for (const c of ["users", "pois", "user_locations", "usernames"]) await assertFails(getDocs(collection(anonymous, c)));

  const me = env.authenticatedContext(p.uid).firestore();
  const other = env.authenticatedContext("neko").firestore();
  await assertSucceeds(getDocs(collection(other, "users")));
  await assertSucceeds(getDocs(collection(other, "pois")));
  await assertFails(getDoc(doc(me, `pois/${id}/private/quiz`)));
  await assertFails(getDoc(doc(other, `users/${p.uid}/private/profile`)));
  await assertSucceeds(getDoc(doc(me, `users/${p.uid}/private/profile`)));

  await assertFails(updateDoc(doc(me, `users/${p.uid}`), { points: 9999 }));
  await assertFails(updateDoc(doc(me, `users/${p.uid}`), { username: "drugi" }));
  await assertSucceeds(updateDoc(doc(me, `users/${p.uid}`), { photoUrl: "https://x" }));
  await assertFails(updateDoc(doc(other, `users/${p.uid}`), { photoUrl: "https://x" }));
  await assertFails(setDoc(doc(other, "users/neko"), { username: "neko", points: 1 }));
  await assertFails(updateDoc(doc(me, `pois/${id}`), { answeredBy: [] }));
  await assertFails(deleteDoc(doc(me, `pois/${id}`)));

  const details = { firstName: "A", lastName: "B", phoneNumber: "1" };
  await assertSucceeds(setDoc(doc(me, `users/${p.uid}/private/profile`), details));
  await assertFails(setDoc(doc(me, `users/${p.uid}/private/profile`), { ...details, firstName: "" }));
  await assertSucceeds(setDoc(doc(me, `users/${p.uid}/private/profile`), { ...details, lastName: "", phoneNumber: "" }));
  await assertFails(setDoc(doc(other, `users/${p.uid}/private/profile`), details));
});

test("rules: players write only their own location", async () => {
  const me = env.authenticatedContext("ja").firestore();
  const location = { userId: "ja", username: "ja", latitude: 44.8, longitude: 20.4, timestamp: 1, accuracy: 5 };
  await assertSucceeds(setDoc(doc(me, "user_locations/ja"), location));
  await assertFails(setDoc(doc(me, "user_locations/ti"), { ...location, userId: "ti" }));
  await assertFails(setDoc(doc(me, "user_locations/ja"), { ...location, latitude: "x" }));
  await assertSucceeds(deleteDoc(doc(me, "user_locations/ja")));
});

test("rules: photos only into the player's own folder, small JPEGs only", async () => {
  const jpeg = { contentType: "image/jpeg" };
  const storage = env.authenticatedContext("ja").storage();
  const small = new Uint8Array(1000);
  await assertSucceeds(uploadBytes(ref(storage, "user_photos/ja/a.jpg"), small, jpeg));
  await assertSucceeds(uploadBytes(ref(storage, "poi_photos/ja/a.jpg"), small, jpeg));
  await assertFails(uploadBytes(ref(storage, "user_photos/ti/a.jpg"), small, jpeg));
  await assertFails(uploadBytes(ref(storage, "drugo/ja/a.jpg"), small, jpeg));
  await assertFails(uploadBytes(ref(storage, "user_photos/ja/a.html"), small, { contentType: "text/html" }));
  await assertFails(uploadBytes(ref(storage, "user_photos/ja/b.jpg"), new Uint8Array(3 * 1024 * 1024 + 1), jpeg));
  await assertFails(uploadBytes(ref(env.unauthenticatedContext().storage(), "user_photos/ja/a.jpg"), small, jpeg));
});

test("migration keeps points and hides private data", async () => {
  await env.clearFirestore();
  const auth = adminAuth(admin);
  const pera = await auth.createUser({ email: `${unique("x")}@x.rs`, displayName: "pera" });
  await auth.createUser({ email: `${unique("x")}@x.rs`, displayName: "duplo" });
  await new Promise((resolve) => setTimeout(resolve, 1100)); // creation time is in whole seconds
  const newest = await auth.createUser({ email: `${unique("x")}@x.rs`, displayName: "duplo" });
  await db.doc("users/duplo").set({ username: "duplo", points: 1 });
  const test_ = await auth.createUser({ email: "test@x.rs" }); // no display name, matched by email
  const old = { firstName: "Pera", lastName: "Perić", phoneNumber: "060", photoUrl: "https://slika" };
  await db.doc("users/pera").set({ ...old, username: "pera", points: 70, poisAdded: 3, quizzesCompleted: 4 });
  await db.doc("users/test").set({ username: "test", points: 0 });
  await db.doc("users/duh").set({ ...old, username: "duh", points: 5 }); // its account no longer exists
  await db.doc("pois/a").set({ title: "Muzej", author: "pera", quizAnswer: "4", scoreValue: 10, answeredBy: ["test", "duh"], lat: 1.5 });
  await db.doc(`user_locations/${pera.uid}`).set({ latitude: 1 });

  const backupFile = path.join(os.tmpdir(), `${unique("backup")}.json`);
  const output = [];
  const run = (apply) => migrate({ db, auth, apply, backupFile, log: (line) => output.push(line) });
  await run(false);
  assert.ok((await db.doc("users/pera").get()).exists, "dry run must not change anything");
  assert.ok(output.some((line) => line.startsWith('CHECK  2 accounts are named "duplo"')));
  await run(true);

  assert.equal((await user(newest.uid)).username, "duplo");
  assert.deepEqual(await user(pera.uid), { username: "pera", points: 70, poisAdded: 3, quizzesCompleted: 4, photoUrl: "https://slika" });
  assert.deepEqual((await db.doc(`users/${pera.uid}/private/profile`).get()).data(), { firstName: "Pera", lastName: "Perić", phoneNumber: "060" });
  assert.equal((await user(test_.uid)).username, "test");
  assert.equal((await db.doc("usernames/pera").get()).get("uid"), pera.uid);
  assert.deepEqual((await db.collection("users").get()).docs.map((d) => d.id).sort(), [pera.uid, test_.uid, newest.uid].sort());
  assert.equal((await db.doc("legacy_users/duh").get()).get("points"), 5);
  const poi = (await db.doc("pois/a").get()).data();
  assert.deepEqual(poi, { title: "Muzej", author: "pera", authorUid: pera.uid, scoreValue: 10, answeredBy: [test_.uid], lat: 1.5 });
  assert.equal((await db.doc("pois/a/private/quiz").get()).get("answer"), "4");
  assert.equal((await db.collection("user_locations").get()).size, 0);
  assert.equal(JSON.parse(fs.readFileSync(backupFile)).users.pera.points, 70);

  const log = [];
  await migrate({ db, auth, apply: true, backupFile, log: (line) => log.push(line) });
  assert.deepEqual(log, ["Nothing to do."], "a second run must be harmless");
  fs.unlinkSync(backupFile);
});

test("an interrupted migration can be started again without losing who did what", async () => {
  await env.clearFirestore();
  const { uid } = await adminAuth(admin).createUser({ email: `${unique("x")}@x.rs`, displayName: "zika" });
  await db.doc("users/zika").set({ username: "zika", points: 15 });
  await db.doc("pois/a").set({ title: "Muzej", author: "zika", quizAnswer: "4", answeredBy: ["zika"] });

  const backupFile = path.join(os.tmpdir(), `${unique("backup")}.json`);
  let batches = 0;
  const failing = {
    collection: (name) => db.collection(name),
    doc: (name) => db.doc(name),
    batch: () => {
      if (batches++ === 1) throw new Error("connection lost");
      return db.batch();
    },
  };
  const options = { auth: adminAuth(admin), apply: true, log: () => {} };
  await assert.rejects(migrate({ ...options, db: failing, backupFile }), /connection lost/);
  assert.equal((await user(uid)).points, 15, "the first step was saved");
  await migrate({ ...options, db, backupFile: `${backupFile}.2` });

  const poi = (await db.doc("pois/a").get()).data();
  assert.equal(poi.authorUid, uid);
  assert.deepEqual(poi.answeredBy, [uid]);
  assert.equal((await user(uid)).points, 15);
  [backupFile, `${backupFile}.2`].forEach((file) => fs.unlinkSync(file));
});
