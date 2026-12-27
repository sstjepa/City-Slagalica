const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { setGlobalOptions } = require("firebase-functions/v2");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { isCorrectAnswer, isValidUsername, usernameKey } = require("./rules");

initializeApp();
// maxInstances caps the bill if somebody floods the app with requests
setGlobalOptions({ region: "europe-west1", maxInstances: 5 });

const db = getFirestore();
const POINTS_FOR_PLACE = 5;
const POINTS_FOR_QUIZ = 10;

function requireUid(request) {
  if (!request.auth) throw new HttpsError("unauthenticated", "Prijavite se.");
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
  const uid = requireUid(request);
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

exports.addPoi = onCall(async (request) => {
  const uid = requireUid(request);
  const { data } = request;
  const now = Date.now();
  const poi = {
    title: text(data, "title", 100),
    description: text(data, "description", 5000),
    category: text(data, "category", 40),
    quizQuestion: text(data, "quizQuestion", 300),
    lat: coordinate(data, "lat", 90),
    lng: coordinate(data, "lng", 180),
    imageUrl: optionalText(data, "imageUrl", 1000),
    imagePreview: optionalText(data, "imagePreview", 4000), // tiny blurred version shown until the photo loads
    authorUid: uid,
    createdAt: now,
    lastInteractionAt: now,
    scoreValue: POINTS_FOR_QUIZ,
    answeredBy: [],
  };
  const answer = text(data, "quizAnswer", 100);

  const userRef = db.doc(`users/${uid}`);
  const poiRef = db.collection("pois").doc();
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
  return { id: poiRef.id };
});

/** Returns { result: "CORRECT" | "WRONG" | "ALREADY_ANSWERED" }. */
exports.answerQuiz = onCall(async (request) => {
  const uid = requireUid(request);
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
