// © 2026 sstjepa. Sva prava zadržana.
const { randomUUID } = require("node:crypto");
const { getStorage } = require("firebase-admin/storage");
const { HttpsError } = require("firebase-functions/v2/https");
const sharp = require("sharp");

// sharp can also open SVG, PDF, GIF and more. The app sends only JPEG, so everything else is switched off.
sharp.block({ operation: ["VipsForeignLoad"] });
sharp.unblock({ operation: ["VipsForeignLoadJpegBuffer"] });
sharp.cache(false); // every photo comes only once

const MAX_BYTES = 3 * 1024 * 1024;
const MAX_PIXELS = 4096 * 4096; // a small file can claim to be a huge photo and take all the memory

// mozjpeg makes files 15% smaller for 8 times the work, so only the copies that lists download get it
const LARGE = { side: 1600, quality: 80 };
const SMALL = { side: 480, quality: 75, mozjpeg: true };
const AVATAR = { side: 256, quality: 75, mozjpeg: true };
const PREVIEW = { side: 24, quality: 60 };

/**
 * Opens the photo and draws it again in every size. The sent file itself is never saved, so nothing hidden in it
 * gets through: no scripts, no other file glued to the end, not even the place where the photo was taken.
 */
async function compress(base64, sizes) {
  const isPhoto = typeof base64 === "string" && base64.length <= Math.ceil(MAX_BYTES / 3) * 4;
  if (!isPhoto) throw new HttpsError("invalid-argument", "Fotografija nije ispravna. Izaberite drugu.");
  const photo = Buffer.from(base64, "base64");
  try {
    return await Promise.all(sizes.map(({ side, ...jpeg }) => sharp(photo, { limitInputPixels: MAX_PIXELS })
      .autoOrient()
      .resize(side, side, { fit: "inside", withoutEnlargement: true })
      .jpeg(jpeg)
      .toBuffer()));
  } catch (error) {
    console.warn("Photo rejected:", error.message);
    throw new HttpsError("invalid-argument", "Fotografija nije ispravna. Izaberite drugu.");
  }
}

/** Returns the address of the saved photo. The token in it is new every time, so phones don't show an old copy. */
async function save(name, jpeg) {
  const bucket = getStorage().bucket();
  const token = randomUUID();
  await bucket.file(name).save(jpeg, {
    resumable: false,
    contentType: "image/jpeg",
    metadata: { metadata: { firebaseStorageDownloadTokens: token } },
  });
  const emulator = process.env.FIREBASE_STORAGE_EMULATOR_HOST;
  const host = emulator ? `http://${emulator}` : "https://firebasestorage.googleapis.com";
  return `${host}/v0/b/${bucket.name}/o/${encodeURIComponent(name)}?alt=media&token=${token}`;
}

const placePhotos = (poiId) => [`poi_photos/${poiId}.jpg`, `poi_photos/${poiId}_small.jpg`];

exports.savePlacePhoto = async (poiId, base64) => {
  const [large, small, preview] = await compress(base64, [LARGE, SMALL, PREVIEW]);
  const [largeName, smallName] = placePhotos(poiId);
  const [imageUrl, thumbUrl] = await Promise.all([save(largeName, large), save(smallName, small)]);
  return { imageUrl, thumbUrl, imagePreview: preview.toString("base64") };
};

exports.deletePlacePhoto = (poiId) =>
  Promise.all(placePhotos(poiId).map((name) => getStorage().bucket().file(name).delete({ ignoreNotFound: true })));

exports.saveProfilePhoto = async (uid, base64) => {
  const [avatar] = await compress(base64, [AVATAR]);
  return save(`user_photos/${uid}/profile.jpg`, avatar);
};
