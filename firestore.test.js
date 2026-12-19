const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_author_1";
const BOB_UID = "bob_author_2";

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

const pastTime = () => new Date(Date.now() - 5000);

test("Unauthenticated users cannot read or write any Inkwell data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("novels").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("novels").doc("nov1").set({
      userId: ALICE_UID,
      title: "Hacked",
      genre: "Fantasy",
      logline: "Nope",
      synopsis: "Nope",
      targetWordCount: 50000,
      writingStyle: "Balanced",
      povStyle: "Third Limited",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Owner can create and partially update profile; cross-user access denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Vance",
      email: "alice@example.com",
      preferredModelId: "gemini-helium",
      themePreset: "OBSIDIAN_AMBER",
      darkModeEnabled: true,
      assistantPersona: "BALANCED_COAUTHOR",
      dailyWordGoal: 1000,
      wordsWrittenToday: 250,
      lastWritingDate: "2026-12-19",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      dailyWordGoal: 1500,
      themePreset: "WARM_PARCHMENT",
      darkModeEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      dailyWordGoal: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      dailyWordGoal: 2000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Novel, Chapter, Character, Relationship, Bible, Timeline, Chat, and Dictionary parity", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime();
  const novelRef = alice.collection("users").doc(ALICE_UID).collection("novels").doc("novel_1");

  // Novel create + reject `@DocumentId` 'id' key
  await assertSucceeds(
    novelRef.set({
      userId: ALICE_UID,
      title: "The Clockwork Harbor",
      genre: "Speculative Mystery",
      logline: "A cartographer maps a vanishing sea.",
      synopsis: "In a city powered by tide clocks, a storm reveals hidden streets.",
      targetWordCount: 80000,
      writingStyle: "Atmospheric Literary",
      povStyle: "Third Person Limited",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("novels").doc("novel_bad").set({
      id: "novel_bad",
      userId: ALICE_UID,
      title: "Invalid",
      genre: "Fantasy",
      logline: "",
      synopsis: "",
      targetWordCount: 50000,
      writingStyle: "Balanced",
      povStyle: "First Person",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Subcollection list works for owner, denied for Bob
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("novels").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("novels").get());

  // Chapter
  const chRef = novelRef.collection("chapters").doc("ch_1");
  await assertSucceeds(
    chRef.set({
      title: "Chapter 1: Low Tide",
      actNumber: 1,
      orderIndex: 0,
      summary: "Mara hears the brass bells ring backward.",
      povCharacterName: "Mara",
      status: "DRAFTING",
      content: "The harbor smelled of copper and rain.",
      wordCount: 7,
      targetWords: 2500,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    chRef.update({
      content: "The harbor smelled of copper, salt, and coming rain.",
      wordCount: 9,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Immutable createdAt cannot change
  await assertFails(
    chRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Character
  const charRef = novelRef.collection("characters").doc("char_1");
  await assertSucceeds(
    charRef.set({
      name: "Mara Solis",
      role: "Protagonist",
      tagline: "Reluctant mapmaker with an imperfect memory",
      appearance: "Dark curls, ink-stained knuckles",
      personalityTraits: "Observant, stubborn, loyal",
      motivations: "Find her missing brother",
      flaws: "Refuses help until it is too late",
      backstory: "Apprenticed at the Tide Observatory.",
      voiceNotes: "Dry humor, nautical idioms",
      arcSummary: "Learns to trust allies over maps",
      accentHex: "#E6A954",
      posX: 120.5,
      posY: 80.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Relationship
  await assertSucceeds(
    novelRef.collection("relationships").doc("rel_1").set({
      sourceCharacterId: "char_1",
      targetCharacterId: "char_2",
      label: "Wary Allies",
      relationType: "ALLY",
      strength: 3,
      notes: "Bound by a shared secret ledger.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bible Entry
  await assertSucceeds(
    novelRef.collection("bibleEntries").doc("bib_1").set({
      category: "LOCATION",
      title: "Tide Observatory",
      summary: "Glass dome overlooking the shifting bay.",
      details: "Built above the sunken lighthouse.",
      tags: ["landmark", "act-1"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Timeline Event
  await assertSucceeds(
    novelRef.collection("timelineEvents").doc("evt_1").set({
      title: "The Backward Bell",
      storyDateLabel: "Day 1, Dusk",
      actNumber: 1,
      orderIndex: 0,
      description: "Harbor bells toll backward for the first time in 40 years.",
      chapterId: "ch_1",
      characterNames: ["Mara Solis"],
      status: "DRAFTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Chat Message
  await assertSucceeds(
    novelRef.collection("chatMessages").doc("msg_1").set({
      senderRole: "USER",
      persona: "BALANCED_COAUTHOR",
      modelId: "gemini-helium",
      text: "How should Mara discover the hidden pier?",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Chat messages are immutable (no update allowed)
  await assertFails(
    novelRef.collection("chatMessages").doc("msg_1").update({
      text: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Dictionary History
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("dictionaryHistory").doc("term_1").set({
      word: "crepuscular",
      partOfSpeech: "adjective",
      definition: "Of, resembling, or relating to twilight.",
      synonyms: ["dim", "dusk", "shadowy"],
      antonyms: ["bright", "noonday"],
      usageExample: "A crepuscular fog drifted between the iron cranes.",
      literaryTip: "Pairs strongly with coastal or gothic atmospheres.",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
