// © 2026 sstjepa. Sva prava zadržana.
// Runs against the local Firebase emulators: npm test
const { test, before, after } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const { initializeApp: initAdmin } = require("firebase-admin/app");
const { getAuth: adminAuth } = require("firebase-admin/auth");
const { getFirestore: adminFirestore } = require("firebase-admin/firestore");
const { getStorage: adminStorage } = require("firebase-admin/storage");
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { initializeApp, deleteApp } = require("firebase/app");
const { getAuth, connectAuthEmulator, createUserWithEmailAndPassword } = require("firebase/auth");
const { getFunctions, connectFunctionsEmulator, httpsCallable } = require("firebase/functions");
const { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs } = require("firebase/firestore");
const { ref, uploadBytes, listAll, getBytes } = require("firebase/storage");

const projectId = process.env.GCLOUD_PROJECT;
const admin = initAdmin({ projectId });
const db = adminFirestore(admin);
const bucket = JSON.parse(process.env.FIREBASE_CONFIG ?? "{}").storageBucket ?? `${projectId}.appspot.com`;
const root = `${__dirname}/../..`;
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

/** A JPEG like the one from a phone: 4:3, with the position and the "rotate me" flag inside. */
async function phonePhoto(width = 1600, height = 1200, format = "jpeg") {
  const { default: sharp } = await import("sharp");
  const noise = { type: "gaussian", mean: 128, sigma: 40 };
  return sharp({ create: { width, height, channels: 3, noise } })
    .withExif({ IFD0: { Copyright: "SECRET-PLACE" }, IFD3: { GPSLatitudeRef: "N", GPSLatitude: "44/1 48/1 0/1" } })
    .withMetadata({ orientation: 6 }).toFormat(format).toBuffer();
}
const storedPhotos = async () => (await adminStorage(admin).bucket(bucket).getFiles())[0].map((f) => f.name);
/** Downloads the photo like a phone would, without a login. */
async function download(url) {
  const response = await fetch(url);
  assert.equal(response.status, 200);
  assert.equal(response.headers.get("content-type"), "image/jpeg");
  return Buffer.from(await response.arrayBuffer());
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
  const { id } = await author.call("addPoi", place);
  assert.equal((await user(author.uid)).points, 5);
  const saved = (await db.doc(`pois/${id}`).get()).data();
  assert.equal(saved.author, author.username);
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
});

test("the server compresses a place photo into two files named after the place", async () => {
  const { default: sharp } = await import("sharp");
  const p = await playerWithProfile();
  const sent = Buffer.concat([await phonePhoto(), Buffer.from("<script>alert(1)</script>")]);
  const { id } = await p.call("addPoi", { ...place, photo: sent.toString("base64"), imageUrl: "https://evil.rs/spy.svg" });
  const saved = (await db.doc(`pois/${id}`).get()).data();
  assert.deepEqual((await storedPhotos()).filter((name) => name.includes(id)), [`poi_photos/${id}.jpg`, `poi_photos/${id}_small.jpg`]);
  assert.ok(saved.imageUrl.includes(encodeURIComponent(`poi_photos/${id}.jpg`)), "an address sent by the phone must not be used");

  const [large, small, preview] = [await download(saved.imageUrl), await download(saved.thumbUrl), Buffer.from(saved.imagePreview, "base64")];
  for (const [photo, size] of [[large, [1200, 1600]], [small, [360, 480]], [preview, [18, 24]]]) {
    const { format, width, height, exif, orientation } = await sharp(photo).metadata();
    assert.deepEqual([format, width, height, exif, orientation], ["jpeg", ...size, undefined, undefined]);
    assert.ok(!photo.includes("script") && !photo.includes("SECRET-PLACE"), "nothing from the sent file may survive");
  }
  assert.ok(small.length < large.length / 5 && saved.imagePreview.length < 2000);
});

test("only a real JPEG is accepted, whatever it claims to be", async () => {
  const { default: sharp } = await import("sharp");
  const p = await playerWithProfile();
  const svg = '<svg xmlns="http://www.w3.org/2000/svg" width="9" height="9"><script>alert(1)</script></svg>';
  const jpeg = await phonePhoto(400, 300);
  const bad = {
    svg, "svg with an xml header": `<?xml version="1.0"?>${svg}`, html: "<html><script>alert(1)</script></html>", pdf: "%PDF-1.7", text: "x",
    png: await phonePhoto(40, 30, "png"), webp: await phonePhoto(40, 30, "webp"), gif: await phonePhoto(40, 30, "gif"), tiff: await phonePhoto(40, 30, "tiff"),
    "svg that starts like a jpeg": Buffer.concat([Buffer.from([0xff, 0xd8, 0xff]), Buffer.from(svg)]),
    "half of a jpeg": jpeg.subarray(0, jpeg.length / 2),
    "more than 3 MB": Buffer.concat([jpeg, Buffer.alloc(3 * 1024 * 1024)]),
    "too many pixels in a small file": await sharp({ create: { width: 9000, height: 9000, channels: 3, background: "red" } }).jpeg().toBuffer(),
  };
  const before = await storedPhotos();
  for (const [name, file] of Object.entries(bad)) {
    const photo = Buffer.from(file).toString("base64");
    await assert.rejects(p.call("addPoi", { ...place, photo }), { code: "functions/invalid-argument" }, name);
    await assert.rejects(p.call("updatePhoto", { photo }), { code: "functions/invalid-argument" }, name);
  }
  for (const photo of [undefined, 5, ["a"], { a: 1 }]) await rejects(p.call("updatePhoto", { photo }), "invalid-argument");
  assert.deepEqual(await storedPhotos(), before);
  assert.deepEqual([(await user(p.uid)).points, (await user(p.uid)).photoUrl], [0, ""]);
});

test("the profile photo is one small file that the next one replaces", async () => {
  const { default: sharp } = await import("sharp");
  const p = await playerWithProfile();
  const urls = [];
  for (const size of [[1600, 1200], [100, 80]]) {
    await p.call("updatePhoto", { photo: (await phonePhoto(...size)).toString("base64") });
    urls.push((await user(p.uid)).photoUrl);
  }
  assert.notEqual(urls[0], urls[1], "the phone keeps photos by address");
  assert.deepEqual((await storedPhotos()).filter((name) => name.includes(p.uid)), [`user_photos/${p.uid}/profile.jpg`]);
  const { width, height } = await sharp(await download(urls[1])).metadata();
  assert.deepEqual([width, height], [80, 100], "a small photo is not enlarged");
});

test("an account without a profile leaves no photos behind", async () => {
  const p = await player();
  const before = await storedPhotos();
  const photo = (await phonePhoto(400, 300)).toString("base64");
  await rejects(p.call("addPoi", { ...place, photo }), "failed-precondition");
  await rejects(p.call("updatePhoto", { photo }), "failed-precondition");
  assert.deepEqual(await storedPhotos(), before);
});

test("the empty request that wakes a function up is refused and writes nothing", async () => {
  const p = await playerWithProfile();
  const before = [await user(p.uid), await storedPhotos(), (await db.collection("pois").count().get()).data().count];
  for (const name of ["createProfile", "addPoi", "updatePhoto", "answerQuiz", "deleteAccount"]) await rejects(p.call(name, {}), "invalid-argument");
  assert.deepEqual([await user(p.uid), await storedPhotos(), (await db.collection("pois").count().get()).data().count], before);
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
  for (const db of [me, other]) await assertFails(updateDoc(doc(db, `users/${p.uid}`), { photoUrl: "https://x" }));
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

test("rules: nobody can upload, list or read photos past the functions", async () => {
  await adminStorage(admin).bucket(bucket).file("user_photos/ja/profile.jpg").save("x");
  for (const storage of [env.authenticatedContext("ja").storage(), env.unauthenticatedContext().storage()]) {
    for (const folder of ["user_photos/ja", "poi_photos/ja", "poi_photos", "drugo"]) {
      await assertFails(uploadBytes(ref(storage, `${folder}/a.jpg`), new Uint8Array(1000), { contentType: "image/jpeg" }));
    }
    await assertFails(getBytes(ref(storage, "user_photos/ja/profile.jpg")));
    await assertFails(listAll(ref(storage, "user_photos")));
  }
});
