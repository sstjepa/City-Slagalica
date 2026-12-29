// © 2026 sstjepa. Sva prava zadržana.
// One-time copy of all photos to the bucket in Europe, with new addresses in places and profiles. See perf/README.md, task 10.
//   node functions/scripts/move-photos.js            shows what would change
//   node functions/scripts/move-photos.js --apply    copies and changes the addresses, the old files stay where they are
const { randomUUID } = require("node:crypto");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getStorage } = require("firebase-admin/storage");

const apply = process.argv.includes("--apply");
const { FROM = "city-slagalica.firebasestorage.app", TO = "city-slagalica-eu", GCLOUD_PROJECT = "city-slagalica" } = process.env;
initializeApp({ projectId: GCLOUD_PROJECT });
const [from, to] = [getStorage().bucket(FROM), getStorage().bucket(TO)];

/** The new address, or null if the photo is not in the old bucket. A second run finds the copy and uses it. */
async function move(address) {
  const [host, rest] = (address ?? "").split(`/v0/b/${FROM}/o/`);
  if (!rest) return null;
  const name = decodeURIComponent(rest.split("?")[0]);
  const copy = to.file(name);
  if (!apply) return name;
  if (!(await copy.exists())[0]) {
    const [photo] = await from.file(name).download();
    const metadata = { metadata: { firebaseStorageDownloadTokens: randomUUID() } };
    await copy.save(photo, { resumable: false, contentType: "image/jpeg", metadata, preconditionOpts: { ifGenerationMatch: 0 } });
  }
  const token = (await copy.getMetadata())[0].metadata.firebaseStorageDownloadTokens;
  return `${host}/v0/b/${TO}/o/${encodeURIComponent(name)}?alt=media&token=${token}`;
}

(async () => {
  console.log(`${apply ? "APPLY" : "DRY RUN"} on ${GCLOUD_PROJECT}: ${FROM} -> ${TO}`);
  for (const [collection, fields] of [["pois", ["imageUrl", "thumbUrl"]], ["users", ["photoUrl"]]]) {
    for (const doc of (await getFirestore().collection(collection).get()).docs) {
      const changes = {};
      for (const field of fields) {
        const address = await move(doc.get(field));
        if (address) changes[field] = address;
      }
      if (!Object.keys(changes).length) continue;
      console.log(`${collection}/${doc.id}: ${Object.keys(changes).join(", ")}`);
      // Fails instead of writing over a photo that was changed in the meantime. Run it again then
      if (apply) await doc.ref.update(changes, { lastUpdateTime: doc.updateTime });
    }
  }
})().catch((error) => { console.error(error); process.exitCode = 1; });
