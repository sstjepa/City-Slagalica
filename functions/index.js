// © 2026 sstjepa. Sva prava zadržana.
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getStorage } = require("firebase-admin/storage");
const { setGlobalOptions } = require("firebase-functions/v2");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { isCorrectAnswer, isValidUsername, usernameKey } = require("./rules");

// The default bucket is in the US, and photos from there take two to three times as long to reach the players
initializeApp({ ...JSON.parse(process.env.FIREBASE_CONFIG), storageBucket: "city-slagalica-eu" });
// maxInstances caps the bill if somebody floods the app with requests
setGlobalOptions({ region: "europe-west1", maxInstances: 5 });

const db = getFirestore();
const POINTS_FOR_PLACE = 5;
const POINTS_FOR_QUIZ = 10;
const WITH_PHOTOS = { memory: "512MiB", concurrency: 10 };
const DELETED_AUTHOR = "Obrisan igrač"; // nobody can take this name, usernames have no spaces

async function requireUid(request) {
  if (!request.auth) throw new HttpsError("unauthenticated", "Prijavite se.");
  // While the player is still typing, the app sends an empty request to wake the function up. It is refused later on,
  // but it connects to the database first, so the real request doesn't have to wait for that
  if (!Object.keys(request.data ?? {}).length) await db.doc(`users/${request.auth.uid}`).get();
  return request.auth.uid;
}

function text(data, field, max) {
  const value = data?.[field];
  if (typeof value !== "string" || !value.trim() || value.trim().length > max) {
    throw new HttpsError("invalid-argument", `Neispravno polje: ${field}`);
  }
  return value.trim();
}

function optionalText(data, field, max) {
  return data?.[field] ? text(data, field, max) : "";
}

function coordinate(data, field, limit) {
  const value = data?.[field];
  if (typeof value !== "number" || !Number.isFinite(value) || Math.abs(value) > limit) {
    throw new HttpsError("invalid-argument", `Neispravno polje: ${field}`);
  }
  return value;
}

/** Reserves the username and creates the profile. Calling it again for the same account changes nothing. */
exports.createProfile = onCall(async (request) => {
  const uid = await requireUid(request);
  const username = text(request.data, "username", 20);
  if (!isValidUsername(username)) throw new HttpsError("invalid-argument", "Neispravno korisničko ime");
  const details = {
    firstName: text(request.data, "firstName", 50),
    lastName: optionalText(request.data, "lastName", 50), // a Google account may have only one name
    phoneNumber: optionalText(request.data, "phoneNumber", 30),
  };

  const userRef = db.doc(`users/${uid}`);
  const usernameRef = db.doc(`usernames/${usernameKey(username)}`);
  await db.runTransaction(async (tx) => {
    const [user, taken] = await tx.getAll(userRef, usernameRef);
    if (user.exists) return;
    if (taken.exists) throw new HttpsError("already-exists", "Korisničko ime je zauzeto");
    tx.create(usernameRef, { uid });
    tx.create(userRef, { username, points: 0, poisAdded: 0, quizzesCompleted: 0, photoUrl: "" });
    tx.create(userRef.collection("private").doc("profile"), details);
  });
});

exports.addPoi = onCall(WITH_PHOTOS, async (request) => {
  // Not at the top, or every function would load it. The empty request that wakes this one up loads it too
  const photos = require("./photo");
  const uid = await requireUid(request);
  const { data } = request;
  const now = Date.now();
  const poi = {
    title: text(data, "title", 100),
    description: text(data, "description", 5000),
    category: text(data, "category", 40),
    quizQuestion: text(data, "quizQuestion", 300),
    lat: coordinate(data, "lat", 90),
    lng: coordinate(data, "lng", 180),
    imageUrl: "",
    thumbUrl: "", // the same photo in 480 px, for lists
    imagePreview: "", // tiny blurred version shown until the photo loads
    authorUid: uid,
    createdAt: now,
    lastInteractionAt: now,
    scoreValue: POINTS_FOR_QUIZ,
    answeredBy: [],
  };
  const answer = text(data, "quizAnswer", 100);

  const userRef = db.doc(`users/${uid}`);
  const poiRef = db.collection("pois").doc();
  if (data.photo) Object.assign(poi, await photos.savePlacePhoto(poiRef.id, data.photo));
  try {
    await db.runTransaction(async (tx) => {
      const user = await tx.get(userRef);
      if (!user.exists) throw new HttpsError("failed-precondition", "Profil ne postoji");
      tx.create(poiRef, { ...poi, author: user.get("username") });
      tx.create(poiRef.collection("private").doc("quiz"), { answer });
      tx.update(userRef, {
        points: FieldValue.increment(POINTS_FOR_PLACE),
        poisAdded: FieldValue.increment(1),
      });
    });
  } catch (error) {
    if (data.photo) await photos.deletePlacePhoto(poiRef.id);
    throw error;
  }
  return { id: poiRef.id };
});

/** Replaces the profile photo. */
exports.updatePhoto = onCall(WITH_PHOTOS, async (request) => {
  const photos = require("./photo");
  const uid = await requireUid(request);
  const userRef = db.doc(`users/${uid}`);
  if (!(await userRef.get()).exists) throw new HttpsError("failed-precondition", "Profil ne postoji");
  await userRef.update({ photoUrl: await photos.saveProfilePhoto(uid, request.data?.photo) });
});

/** Returns { result: "CORRECT" | "WRONG" | "ALREADY_ANSWERED" }. The author knows the answer, so only the others can play. */
exports.answerQuiz = onCall(async (request) => {
  const uid = await requireUid(request);
  const poiId = text(request.data, "poiId", 100);
  if (poiId.includes("/")) throw new HttpsError("invalid-argument", "Neispravno polje: poiId");
  const answer = text(request.data, "answer", 100);

  const poiRef = db.doc(`pois/${poiId}`);
  const quizRef = poiRef.collection("private").doc("quiz");
  const userRef = db.doc(`users/${uid}`);
  const result = await db.runTransaction(async (tx) => {
    const [poi, quiz, user] = await tx.getAll(poiRef, quizRef, userRef);
    if (!poi.exists || !quiz.exists) throw new HttpsError("not-found", "Lokacija ne postoji");
    if (!user.exists) throw new HttpsError("failed-precondition", "Profil ne postoji");
    if (poi.get("authorUid") === uid) throw new HttpsError("permission-denied", "Ovo je vaše mesto");
    if (poi.get("answeredBy").includes(uid)) return "ALREADY_ANSWERED";
    if (!isCorrectAnswer(quiz.get("answer"), answer)) return "WRONG";
    tx.update(poiRef, { answeredBy: FieldValue.arrayUnion(uid), lastInteractionAt: Date.now() });
    tx.update(userRef, {
      points: FieldValue.increment(poi.get("scoreValue")),
      quizzesCompleted: FieldValue.increment(1),
    });
    return "CORRECT";
  });
  return { result };
});

/**
 * Deletes everything about the player. The places stay for the others, without the author's name.
 * Every step can be repeated and the login goes last, so a player whose request was interrupted can try again.
 */
exports.deleteAccount = onCall({ timeoutSeconds: 300 }, async (request) => {
  const uid = await requireUid(request);
  // The app sends empty requests to wake functions up, and those must never delete anything
  if (request.data?.confirm !== true) throw new HttpsError("invalid-argument", "Brisanje nije potvrđeno");

  const userRef = db.doc(`users/${uid}`);
  const pois = db.collection("pois");
  const [user, added, answered, usernames] = await Promise.all([
    userRef.get(),
    pois.where("authorUid", "==", uid).get(),
    pois.where("answeredBy", "array-contains", uid).get(),
    db.collection("usernames").where("uid", "==", uid).get(),
  ]);

  const photos = getStorage().bucket();
  await photos.deleteFiles({ prefix: `user_photos/${uid}/` });
  if (user.exists) { // accounts from the first version kept the photo under the username
    await photos.file(`user_photos/${user.get("username")}.jpg`).delete({ ignoreNotFound: true });
  }

  const writes = [
    ...added.docs.map(({ ref }) => (batch) => batch.update(ref, { author: DELETED_AUTHOR, authorUid: "" })),
    ...answered.docs.map(({ ref }) => (batch) => batch.update(ref, { answeredBy: FieldValue.arrayRemove(uid) })),
    ...[db.doc(`user_locations/${uid}`), userRef.collection("private").doc("profile"), userRef, ...usernames.docs.map((d) => d.ref)]
      .map((ref) => (batch) => batch.delete(ref)),
  ];
  for (let i = 0; i < writes.length; i += 500) { // the most a batch can hold
    const batch = db.batch();
    writes.slice(i, i + 500).forEach((write) => write(batch));
    await batch.commit();
  }
  await getAuth().deleteUser(uid);
});
