const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const NORMAL_UID = "normal_user_1";
const CINEMA_UID = "cinema_user_2";
const OTHER_UID = "other_user_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated user: denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(NORMAL_UID).get());
  await assertFails(unauthDb.collection("catalog").where("visibility", "==", "PUBLIC").get());
  await assertFails(
    unauthDb.collection("users").doc(NORMAL_UID).set({
      userId: NORMAL_UID,
      displayName: "Hacker",
      accountRole: "CINEMA",
      subscriptionPlan: "VIP",
      subscriptionStatus: "ACTIVE",
      favoriteGenres: [],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserAccount: owner create/update succeeds; cross-user read/write and ghost fields fail", async () => {
  const normalDb = testEnv.authenticatedContext(NORMAL_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    normalDb.collection("users").doc(NORMAL_UID).set({
      userId: NORMAL_UID,
      displayName: "Amina Ouédraogo",
      email: "amina@faso.cinema",
      accountRole: "NORMAL",
      subscriptionPlan: "FREE",
      subscriptionStatus: "ACTIVE",
      paymentMethod: "NONE",
      favoriteGenres: ["Drame", "Action"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial subscription upgrade
  await assertSucceeds(
    normalDb.collection("users").doc(NORMAL_UID).update({
      subscriptionPlan: "VIP",
      paymentMethod: "ORANGE_MONEY",
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field
  await assertFails(
    normalDb.collection("users").doc(NORMAL_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    normalDb.collection("users").doc(NORMAL_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject cross-user PII read/write
  await assertFails(otherDb.collection("users").doc(NORMAL_UID).get());
  await assertFails(
    otherDb.collection("users").doc(NORMAL_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Sub-profiles, WatchHistory, and Watchlist: strictly scoped to owner", async () => {
  const normalDb = testEnv.authenticatedContext(NORMAL_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    normalDb.collection("users").doc(NORMAL_UID).collection("profiles").doc("prof_kids").set({
      userId: NORMAL_UID,
      name: "Jeunesse",
      kidsProfile: true,
      avatarColorHex: "#F5B841",
      pinCode: "1234",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    normalDb.collection("users").doc(NORMAL_UID).collection("watchHistory").doc("media_1").set({
      userId: NORMAL_UID,
      mediaId: "media_1",
      title: "Sankara: L'Héritage",
      section: "FILMS",
      category: "Drame",
      genres: ["Drame", "Historique"],
      progressSeconds: 120,
      durationSeconds: 5400,
      liked: true,
      episodeNumber: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    normalDb.collection("users").doc(NORMAL_UID).collection("watchlist").doc("media_1").set({
      userId: NORMAL_UID,
      mediaId: "media_1",
      title: "Sankara: L'Héritage",
      section: "FILMS",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(otherDb.collection("users").doc(NORMAL_UID).collection("profiles").get());
  await assertFails(otherDb.collection("users").doc(NORMAL_UID).collection("watchHistory").get());
  await assertFails(otherDb.collection("users").doc(NORMAL_UID).collection("watchlist").get());
});

test("Catalog RBAC: CINEMA account publishes, NORMAL account cannot publish; filtered query succeeds, unfiltered fails", async () => {
  const ts = pastDate(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(NORMAL_UID).set({
      userId: NORMAL_UID,
      displayName: "Spectateur Normal",
      accountRole: "NORMAL",
      subscriptionPlan: "ESSENTIAL",
      subscriptionStatus: "ACTIVE",
      favoriteGenres: ["Action"],
      createdAt: ts,
      updatedAt: ts,
    });
    await adminDb.collection("users").doc(CINEMA_UID).set({
      userId: CINEMA_UID,
      displayName: "Studio Ouaga",
      cinemaName: "Cinéma Burkina",
      accountRole: "CINEMA",
      subscriptionPlan: "VIP",
      subscriptionStatus: "ACTIVE",
      favoriteGenres: ["Drame"],
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const normalDb = testEnv.authenticatedContext(NORMAL_UID).firestore();
  const cinemaDb = testEnv.authenticatedContext(CINEMA_UID).firestore();

  const validFilmPayload = (creatorId) => ({
    creatorId,
    creatorName: "Cinéma Burkina",
    visibility: "PUBLIC",
    title: "Les Étoiles du Sahel",
    synopsis: "Une épopée cinématographique tournée au cœur du Burkina Faso.",
    section: "FILMS",
    category: "Drame",
    genres: ["Drame", "Action"],
    releaseYear: 2026,
    durationMinutes: 112,
    maturityRating: "+12",
    posterUrl: "https://example.com/poster.jpg",
    backdropUrl: "https://example.com/backdrop.jpg",
    videoUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
    requiredPlan: "FREE",
    rating: 8.9,
    viewsCount: 0,
    downloadsCount: 0,
    featured: true,
    episodes: [],
    createdAt: ts,
    updatedAt: ts,
  });

  // NORMAL account CANNOT publish to catalog
  await assertFails(normalDb.collection("catalog").doc("film_bad").set(validFilmPayload(NORMAL_UID)));

  // CINEMA account CAN publish to catalog
  await assertSucceeds(cinemaDb.collection("catalog").doc("film_1").set(validFilmPayload(CINEMA_UID)));

  // Filtered query matching rule succeeds
  await assertSucceeds(normalDb.collection("catalog").where("visibility", "==", "PUBLIC").get());

  // Unfiltered query rejected
  await assertFails(normalDb.collection("catalog").get());

  // Normal viewer can increment viewsCount by 1
  await assertSucceeds(
    normalDb.collection("catalog").doc("film_1").update({
      viewsCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Normal viewer CANNOT edit title or delete catalog item
  await assertFails(
    normalDb.collection("catalog").doc("film_1").update({
      title: "Hacked Title",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(normalDb.collection("catalog").doc("film_1").delete());

  // Creator CINEMA account CAN update own film metadata + collectionTag
  await assertSucceeds(
    cinemaDb.collection("catalog").doc("film_1").update({
      title: "Les Étoiles du Sahel (Director Cut)",
      collectionTag: "Pépites du Faso",
      updatedAt: pastDate(500),
    })
  );
});

test("WatchParty rooms and live chat: host creates/syncs, guest joins, non-members denied", async () => {
  const hostDb = testEnv.authenticatedContext(NORMAL_UID).firestore();
  const guestDb = testEnv.authenticatedContext(CINEMA_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = pastDate(10000);

  const roomRefHost = hostDb.collection("watchParties").doc("room_faso_1");
  await assertSucceeds(
    roomRefHost.set({
      roomCode: "FASO-7721",
      hostUid: NORMAL_UID,
      hostName: "Amina",
      mediaId: "film_les_larmes_acier",
      mediaTitle: "Les Larmes d'Acier",
      posterUrl: "https://example.com/poster.jpg",
      episodeNumber: 1,
      playing: true,
      positionMs: 12000,
      active: true,
      memberUids: [NORMAL_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Guest can find active room by roomCode
  await assertSucceeds(
    guestDb
      .collection("watchParties")
      .where("roomCode", "==", "FASO-7721")
      .where("active", "==", true)
      .get()
  );

  // Guest can join by adding their UID to memberUids
  await assertSucceeds(
    guestDb.collection("watchParties").doc("room_faso_1").update({
      memberUids: [NORMAL_UID, CINEMA_UID],
      updatedAt: pastDate(4000),
    })
  );

  // Guest CANNOT hijack playback controls
  await assertFails(
    guestDb.collection("watchParties").doc("room_faso_1").update({
      playing: false,
      positionMs: 99000,
      updatedAt: pastDate(3000),
    })
  );

  // Host CAN sync playback position & state
  await assertSucceeds(
    roomRefHost.update({
      playing: false,
      positionMs: 45000,
      updatedAt: pastDate(2000),
    })
  );

  // Host and joined guest can send & list chat messages
  await assertSucceeds(
    guestDb
      .collection("watchParties")
      .doc("room_faso_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        roomId: "room_faso_1",
        senderUid: CINEMA_UID,
        senderName: "Studio Ouaga",
        text: "Super scène !",
        memberUids: [NORMAL_UID, CINEMA_UID],
        createdAt: pastDate(1500),
      })
  );

  await assertSucceeds(
    hostDb
      .collection("watchParties")
      .doc("room_faso_1")
      .collection("messages")
      .where("memberUids", "array-contains", NORMAL_UID)
      .get()
  );

  // Outsider CANNOT read or send messages in a room they haven't joined
  await assertFails(
    outsiderDb
      .collection("watchParties")
      .doc("room_faso_1")
      .collection("messages")
      .where("memberUids", "array-contains", OTHER_UID)
      .get()
  );
  await assertFails(
    outsiderDb
      .collection("watchParties")
      .doc("room_faso_1")
      .collection("messages")
      .doc("msg_bad")
      .set({
        roomId: "room_faso_1",
        senderUid: OTHER_UID,
        senderName: "Intrus",
        text: "Spam",
        memberUids: [OTHER_UID],
        createdAt: pastDate(1000),
      })
  );
});

