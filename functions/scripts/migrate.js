// © 2026 sstjepa. Sva prava zadržana.
// One-time move from users/{username} to users/{uid}. See docs/BACKEND.md.
//   node scripts/migrate.js            shows what would change
//   node scripts/migrate.js --apply    writes a backup file, then changes the database
const fs = require("node:fs");
const { usernameKey } = require("../rules");

const COLLECTIONS = ["users", "pois", "user_locations"];

/** Which account owns each old profile: by display name first, then by the part of the email before "@". */
function matchOwners(accounts, legacyNames) {
  const owners = new Map();
  const newestFirst = [...accounts].sort(
    (a, b) => new Date(b.metadata.creationTime) - new Date(a.metadata.creationTime),
  );
  const names = [(a) => a.displayName, (a) => a.email?.split("@")[0]];
  const matched = new Set();
  for (const nameOf of names) {
    for (const account of newestFirst) {
      const name = nameOf(account);
      if (matched.has(account.uid) || !legacyNames.has(name) || owners.has(name)) continue;
      owners.set(name, account.uid);
      matched.add(account.uid);
    }
  }
  return owners;
}

async function migrate({ db, auth, apply = false, backupFile, log = console.log }) {
  const accounts = [];
  for (let page; !page || page.pageToken; ) {
    page = await auth.listUsers(1000, page?.pageToken);
    accounts.push(...page.users);
  }
  const uids = new Set(accounts.map((a) => a.uid));
  const [users, pois, locations] = await Promise.all(COLLECTIONS.map((c) => db.collection(c).get()));

  const legacy = users.docs.filter((d) => !uids.has(d.id));
  const owners = matchOwners(accounts, new Set(legacy.map((d) => d.id)));
  const migrated = users.docs.filter((d) => uids.has(d.id));
  const migratedUids = new Set(migrated.map((d) => d.id));
  // Includes profiles moved by an earlier, interrupted run
  const uidByName = new Map(migrated.map((d) => [d.get("username"), d.id]));
  const takenKeys = new Set((await db.collection("usernames").get()).docs.map((d) => d.id));
  const steps = [];

  for (const doc of legacy.sort((a, b) => (b.get("points") ?? 0) - (a.get("points") ?? 0))) {
    const uid = owners.get(doc.id);
    const key = usernameKey(doc.id.trim());
    const old = doc.data();
    if (!uid || migratedUids.has(uid) || takenKeys.has(key)) {
      const reason = !uid ? "no account" : "account or username already taken";
      log(`PARK   users/${doc.id} -> legacy_users/${doc.id} (${reason})`);
      steps.push((batch) => {
        batch.set(db.doc(`legacy_users/${doc.id}`), old);
        batch.delete(doc.ref);
      });
      continue;
    }
    takenKeys.add(key);
    uidByName.set(doc.id.trim(), uid);
    log(`MOVE   users/${doc.id} -> users/${uid} (${old.points ?? 0} points)`);
    const sameName = accounts.filter((a) => a.displayName === doc.id);
    if (sameName.length > 1) log(`CHECK  ${sameName.length} accounts are named "${doc.id}", the newest one gets the profile`);
    steps.push((batch) => {
      batch.set(db.doc(`usernames/${key}`), { uid });
      batch.set(db.doc(`users/${uid}`), {
        username: doc.id.trim(),
        points: old.points ?? 0,
        poisAdded: old.poisAdded ?? 0,
        quizzesCompleted: old.quizzesCompleted ?? 0,
        photoUrl: old.photoUrl ?? "",
      });
      batch.set(db.doc(`users/${uid}/private/profile`), {
        firstName: old.firstName ?? "",
        lastName: old.lastName ?? "",
        phoneNumber: old.phoneNumber ?? "",
      });
      batch.delete(doc.ref);
    });
  }

  for (const doc of pois.docs.filter((d) => d.get("quizAnswer") !== undefined)) {
    const { quizAnswer, ...poi } = doc.data();
    const answeredBy = poi.answeredBy ?? [];
    const answeredUids = answeredBy.map((name) => uidByName.get(name.trim())).filter(Boolean);
    log(`PLACE  pois/${doc.id} "${poi.title}": answer hidden, ${answeredUids.length}/${answeredBy.length} players matched`);
    steps.push((batch) => {
      batch.set(doc.ref, {
        ...poi,
        scoreValue: poi.scoreValue ?? 10,
        authorUid: uidByName.get(poi.author?.trim()) ?? "",
        answeredBy: answeredUids,
      });
      batch.set(doc.ref.collection("private").doc("quiz"), { answer: quizAnswer });
    });
  }

  if (steps.length) {
    log(`CLEAR  ${locations.size} old user locations`);
    locations.docs.forEach((doc) => steps.push((batch) => batch.delete(doc.ref)));
  }

  if (!steps.length) return log("Nothing to do.");
  if (!apply) return log("\nDry run, nothing was changed. Add --apply to write.");

  const backup = Object.fromEntries(
    [users, pois, locations].map((s, i) => [COLLECTIONS[i], Object.fromEntries(s.docs.map((d) => [d.id, d.data()]))]),
  );
  fs.writeFileSync(backupFile, JSON.stringify(backup, null, 2), { mode: 0o600, flag: "wx" });
  log(`Backup written to ${backupFile}`);
  // Every step is one atomic batch, so an interrupted run can simply be started again.
  for (const step of steps) {
    const batch = db.batch();
    step(batch);
    await batch.commit();
  }
  log("Done.");
}

module.exports = { migrate };

if (require.main === module) {
  const { initializeApp } = require("firebase-admin/app");
  const { getAuth } = require("firebase-admin/auth");
  const { getFirestore } = require("firebase-admin/firestore");
  initializeApp({ projectId: "city-slagalica" });
  migrate({
    db: getFirestore(),
    auth: getAuth(),
    apply: process.argv.includes("--apply"),
    backupFile: `migration-backup-${Date.now()}.json`,
  }).catch((error) => {
    console.error(error);
    process.exitCode = 1;
  });
}
