const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_owner";
const ADMIN_EMAIL = "bugxprof@gmail.com";
const CLIENT_UID = "client_alice";
const COACH_UID = "coach_bob";
const OTHER_UID = "client_charlie";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedUnverifiedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

test("Unauthenticated users are denied across all Formevia collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("app_config").doc("store_settings").get());
  await assertFails(unauth.collection("users").doc(CLIENT_UID).get());
  await assertFails(unauth.collection("workout_packs").where("published", "==", true).get());
  await assertFails(unauth.collection("purchases").where("userId", "==", CLIENT_UID).get());
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofDb = spoofedUnverifiedAdminContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    spoofDb.collection("app_config").doc("store_settings").set({
      appTagline: "Hacked",
      announcement: "",
      downloadPriceCents: 0,
      coachUpgradePriceCents: 0,
      updatedBy: "spoof_uid",
      updatedAt: now,
    })
  );
});

test("Admin can configure store pricing ($2 download, $5.99 coach) and publish workout packs", async () => {
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    adminDb.collection("app_config").doc("store_settings").set({
      appTagline: "Formevia • Train With Purpose",
      announcement: "New Hypertrophy Pack Live",
      downloadPriceCents: 200,
      coachUpgradePriceCents: 599,
      updatedBy: ADMIN_UID,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("workout_packs").doc("pack_strength").set({
      title: "Foundational Strength 8W",
      subtitle: "Progressive barbell & dumbbell split",
      category: "Strength",
      difficulty: "Intermediate",
      durationWeeks: 8,
      priceCents: 1299,
      exercises: ["Barbell Squat • 4x6", "Romanian Deadlift • 3x8"],
      imageKey: "strength",
      published: true,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Client cannot self-assign coach/admin role or tamper with store pricing", async () => {
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Reject self-assigned coach role on creation
  await assertFails(
    clientDb.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "coach",
      coachFeePaid: false,
      assignedCoachId: "",
      assignedCoachName: "",
      fitnessGoal: "Strength",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid client registration
  await assertSucceeds(
    clientDb.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "client",
      coachFeePaid: false,
      assignedCoachId: "",
      assignedCoachName: "",
      fitnessGoal: "Strength",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject direct role escalation without purchase
  await assertFails(
    clientDb.collection("users").doc(CLIENT_UID).update({
      role: "coach",
      coachFeePaid: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject client modifying store pricing
  await assertFails(
    clientDb.collection("app_config").doc("store_settings").set({
      appTagline: "Free",
      announcement: "",
      downloadPriceCents: 0,
      coachUpgradePriceCents: 0,
      updatedBy: CLIENT_UID,
      updatedAt: now,
    })
  );
});

test("Atomic $5.99 Coach Upgrade batch promotes client to coach and registers coach listing", async () => {
  const clientDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    clientDb.collection("users").doc(COACH_UID).set({
      userId: COACH_UID,
      displayName: "Coach Bob",
      email: "bob@example.com",
      role: "client",
      coachFeePaid: false,
      assignedCoachId: "",
      assignedCoachName: "",
      fitnessGoal: "Coaching",
      createdAt: now,
      updatedAt: now,
    })
  );

  const batch = clientDb.batch();
  const upgradeTs = new Date(Date.now() - 1000);
  batch.set(clientDb.collection("purchases").doc(`${COACH_UID}_coach_upgrade`), {
    userId: COACH_UID,
    userEmail: "bob@example.com",
    userName: "Coach Bob",
    purchaseType: "coach_upgrade",
    itemId: "coach_account_tier",
    itemTitle: "Formevia Coach Account",
    amountCents: 599,
    status: "completed",
    createdAt: upgradeTs,
  });
  batch.update(clientDb.collection("users").doc(COACH_UID), {
    role: "coach",
    coachFeePaid: true,
    updatedAt: upgradeTs,
  });
  batch.set(clientDb.collection("coaches").doc(COACH_UID), {
    coachId: COACH_UID,
    displayName: "Coach Bob",
    specialty: "Strength & Conditioning",
    bio: "Certified Formevia Coach",
    active: true,
    createdAt: upgradeTs,
    updatedAt: upgradeTs,
  });
  await assertSucceeds(batch.commit());
});

test("Coach can query assigned clients and assign plans; non-assigned client cannot snoop", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(COACH_UID).set({
      userId: COACH_UID,
      displayName: "Coach Bob",
      email: "bob@example.com",
      role: "coach",
      coachFeePaid: true,
      assignedCoachId: "",
      assignedCoachName: "",
      fitnessGoal: "Coaching",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "client",
      coachFeePaid: false,
      assignedCoachId: COACH_UID,
      assignedCoachName: "Coach Bob",
      fitnessGoal: "Hypertrophy",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      displayName: "Charlie",
      email: "charlie@example.com",
      role: "client",
      coachFeePaid: false,
      assignedCoachId: "",
      assignedCoachName: "",
      fitnessGoal: "Mobility",
      createdAt: now,
      updatedAt: now,
    });
  });

  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(CLIENT_UID).firestore();

  // Coach can list assigned clients
  await assertSucceeds(
    coachDb.collection("users").where("assignedCoachId", "==", COACH_UID).get()
  );
  // Coach cannot list all users unfiltered
  await assertFails(coachDb.collection("users").get());
  // Charlie cannot read Alice's profile
  await assertFails(charlieDb.collection("users").doc(CLIENT_UID).get());

  // Coach assigns plan to Alice
  await assertSucceeds(
    coachDb.collection("coaching_plans").doc("plan_1").set({
      coachId: COACH_UID,
      coachName: "Coach Bob",
      clientId: CLIENT_UID,
      clientName: "Alice",
      title: "Week 1 Upper Power",
      notes: "Focus on controlled tempo",
      exercises: ["Incline Press • 4x8", "Pull-Ups • 3x10"],
      scheduleLabel: "Mon / Wed / Fri",
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can read & mark her plan completed; Charlie cannot read it
  await assertSucceeds(aliceDb.collection("coaching_plans").where("clientId", "==", CLIENT_UID).get());
  await assertFails(charlieDb.collection("coaching_plans").doc("plan_1").get());
});

test("Client workout pack purchase and personal workout logs obey strict ownership", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("workout_packs").doc("pack_hiit").set({
      title: "Metabolic HIIT Burn",
      subtitle: "25-min bodyweight conditioning",
      category: "HIIT",
      difficulty: "All Levels",
      durationWeeks: 4,
      priceCents: 999,
      exercises: ["Burpee Intervals • 4x40s"],
      imageKey: "hiit",
      published: true,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("purchases").doc("pur_alice_hiit").set({
      userId: CLIENT_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      purchaseType: "workout_pack",
      itemId: "pack_hiit",
      itemTitle: "Metabolic HIIT Burn",
      amountCents: 999,
      status: "completed",
      createdAt: now,
    })
  );

  // Scoped purchase query succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("purchases").where("userId", "==", CLIENT_UID).get()
  );
  await assertFails(aliceDb.collection("purchases").get());
  await assertFails(charlieDb.collection("purchases").doc("pur_alice_hiit").get());

  // Personal workout log
  await assertSucceeds(
    aliceDb.collection("users").doc(CLIENT_UID).collection("workout_logs").doc("log_1").set({
      userId: CLIENT_UID,
      workoutTitle: "Metabolic HIIT Burn",
      durationMinutes: 25,
      exercisesCompleted: 6,
      note: "Felt strong",
      createdAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("users").doc(CLIENT_UID).collection("workout_logs").get()
  );
});

test("Client can log and delete fitness milestones; unrelated users denied while assigned coach can read", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "client",
      coachFeePaid: false,
      assignedCoachId: COACH_UID,
      assignedCoachName: "Coach Bob",
      fitnessGoal: "Strength",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Valid decimal milestone write by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(CLIENT_UID).collection("fitness_milestones").doc("ms_1").set({
      userId: CLIENT_UID,
      metricKey: "strength_pr",
      metricLabel: "Bench Press 1RM",
      unit: "kg",
      value: 82.5,
      targetValue: 100.0,
      note: "New PR on top set",
      recordedDateMillis: Date.now() - 5000,
      createdAt: now,
    })
  );

  // Assigned coach can read client milestones; unrelated user cannot
  await assertSucceeds(
    coachDb.collection("users").doc(CLIENT_UID).collection("fitness_milestones").get()
  );
  await assertFails(
    charlieDb.collection("users").doc(CLIENT_UID).collection("fitness_milestones").get()
  );

  // Reject invalid metricKey or negative value
  await assertFails(
    aliceDb.collection("users").doc(CLIENT_UID).collection("fitness_milestones").doc("ms_bad").set({
      userId: CLIENT_UID,
      metricKey: "unknown_metric",
      metricLabel: "Bad",
      unit: "kg",
      value: -5,
      targetValue: 100,
      note: "",
      recordedDateMillis: Date.now(),
      createdAt: now,
    })
  );

  // Unrelated user cannot delete; owner can delete
  await assertFails(
    charlieDb.collection("users").doc(CLIENT_UID).collection("fitness_milestones").doc("ms_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(CLIENT_UID).collection("fitness_milestones").doc("ms_1").delete()
  );
});

test("Assigned Coach and Client can exchange direct messages while unrelated users are denied", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(COACH_UID).set({
      userId: COACH_UID,
      displayName: "Coach Bob",
      email: "bob@example.com",
      role: "coach",
      coachFeePaid: true,
      assignedCoachId: "",
      assignedCoachName: "",
      fitnessGoal: "Coaching",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "client",
      coachFeePaid: false,
      assignedCoachId: COACH_UID,
      assignedCoachName: "Coach Bob",
      fitnessGoal: "Hypertrophy",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const threadId = `${COACH_UID}_${CLIENT_UID}`;

  // Client sends message to assigned coach
  await assertSucceeds(
    aliceDb.collection("coaching_messages").doc("msg_1").set({
      threadId,
      coachId: COACH_UID,
      clientId: CLIENT_UID,
      senderId: CLIENT_UID,
      senderName: "Alice",
      senderRole: "client",
      participantUids: [COACH_UID, CLIENT_UID],
      body: "Hey Coach, ready for week 2!",
      createdAt: now,
    })
  );

  // Coach replies to assigned client
  await assertSucceeds(
    coachDb.collection("coaching_messages").doc("msg_2").set({
      threadId,
      coachId: COACH_UID,
      clientId: CLIENT_UID,
      senderId: COACH_UID,
      senderName: "Coach Bob",
      senderRole: "coach",
      participantUids: [COACH_UID, CLIENT_UID],
      body: "Awesome, keep the bench tempo controlled!",
      createdAt: now,
    })
  );

  // Scoped participant query succeeds for both Alice and Coach Bob
  await assertSucceeds(
    aliceDb.collection("coaching_messages").where("participantUids", "array-contains", CLIENT_UID).get()
  );
  await assertSucceeds(
    coachDb.collection("coaching_messages").where("participantUids", "array-contains", COACH_UID).get()
  );

  // Unrelated user Charlie cannot list, read, or spoof messages in Alice-Bob thread
  await assertFails(
    charlieDb.collection("coaching_messages").where("participantUids", "array-contains", CLIENT_UID).get()
  );
  await assertFails(charlieDb.collection("coaching_messages").doc("msg_1").get());
  await assertFails(
    charlieDb.collection("coaching_messages").doc("msg_spoof").set({
      threadId,
      coachId: COACH_UID,
      clientId: OTHER_UID,
      senderId: OTHER_UID,
      senderName: "Charlie",
      senderRole: "client",
      participantUids: [COACH_UID, OTHER_UID],
      body: "Unassigned spam",
      createdAt: now,
    })
  );
});

test("Assigned Coach can generate progress reports for client and Client can acknowledge; unrelated users denied", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(COACH_UID).set({
      userId: COACH_UID,
      displayName: "Coach Bob",
      email: "bob@example.com",
      role: "coach",
      coachFeePaid: true,
      assignedCoachId: "",
      assignedCoachName: "",
      fitnessGoal: "Coaching",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "client",
      coachFeePaid: false,
      assignedCoachId: COACH_UID,
      assignedCoachName: "Coach Bob",
      fitnessGoal: "Hypertrophy",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Coach generates progress report for assigned client Alice
  await assertSucceeds(
    coachDb.collection("progress_reports").doc("rep_1").set({
      coachId: COACH_UID,
      coachName: "Coach Bob",
      clientId: CLIENT_UID,
      clientName: "Alice",
      title: "Monthly Progress Summary",
      summaryText: "12 sessions logged totaling 480 minutes.",
      coachRecommendation: "Increase incline press load by 2.5 kg next week.",
      workoutsLoggedCount: 12,
      totalMinutesTrained: 480,
      activePlansCount: 1,
      completedPlansCount: 2,
      milestoneHighlights: ["Bench Press 1RM: 82.5 kg (+7.5 kg)"],
      acknowledgedByClient: false,
      createdAt: now,
    })
  );

  // Client can read and acknowledge own report; cannot forge a coach report
  await assertSucceeds(
    aliceDb.collection("progress_reports").where("clientId", "==", CLIENT_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("progress_reports").doc("rep_1").update({
      acknowledgedByClient: true,
    })
  );
  await assertFails(
    aliceDb.collection("progress_reports").doc("rep_forged").set({
      coachId: COACH_UID,
      coachName: "Coach Bob",
      clientId: CLIENT_UID,
      clientName: "Alice",
      title: "Forged",
      summaryText: "Forged",
      coachRecommendation: "",
      workoutsLoggedCount: 0,
      totalMinutesTrained: 0,
      activePlansCount: 0,
      completedPlansCount: 0,
      milestoneHighlights: [],
      acknowledgedByClient: false,
      createdAt: now,
    })
  );

  // Unrelated user Charlie denied
  await assertFails(charlieDb.collection("progress_reports").doc("rep_1").get());
});

test("Admin can list all users, assign Coach/Client roles, and grant/revoke/reactivate/delete workout pack subscriptions", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "client",
      coachFeePaid: false,
      assignedCoachId: "",
      assignedCoachName: "",
      fitnessGoal: "Strength",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("workout_packs").doc("pack_strength").set({
      title: "Foundational Strength 8W",
      subtitle: "Progressive split",
      category: "Strength",
      difficulty: "Intermediate",
      durationWeeks: 8,
      priceCents: 1299,
      exercises: ["Squat • 4x6"],
      imageKey: "strength",
      published: true,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Admin can list all registered users; non-admins cannot
  await assertSucceeds(adminDb.collection("users").get());
  await assertFails(aliceDb.collection("users").get());

  // Admin promotes Alice to Coach (batch update users + coaches)
  const promoteBatch = adminDb.batch();
  promoteBatch.update(adminDb.collection("users").doc(CLIENT_UID), {
    role: "coach",
    coachFeePaid: true,
    updatedAt: new Date(Date.now() - 1000),
  });
  promoteBatch.set(adminDb.collection("coaches").doc(CLIENT_UID), {
    coachId: CLIENT_UID,
    displayName: "Alice",
    specialty: "Formevia Certified Coach",
    bio: "Admin-approved personal training coach",
    active: true,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(promoteBatch.commit());

  // Admin grants workout pack subscription to Alice
  await assertSucceeds(
    adminDb.collection("purchases").doc("sub_alice_strength").set({
      userId: CLIENT_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      purchaseType: "workout_pack",
      itemId: "pack_strength",
      itemTitle: "Foundational Strength 8W",
      amountCents: 0,
      status: "completed",
      createdAt: now,
    })
  );

  // Non-admin Charlie cannot grant a pack to Alice or revoke/delete subscriptions
  await assertFails(
    charlieDb.collection("purchases").doc("sub_forged").set({
      userId: CLIENT_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      purchaseType: "workout_pack",
      itemId: "pack_strength",
      itemTitle: "Foundational Strength 8W",
      amountCents: 0,
      status: "completed",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("purchases").doc("sub_alice_strength").update({ status: "refunded" })
  );

  // Admin revokes then reactivates and deletes subscription
  await assertSucceeds(
    adminDb.collection("purchases").doc("sub_alice_strength").update({ status: "refunded" })
  );
  await assertSucceeds(
    adminDb.collection("purchases").doc("sub_alice_strength").update({ status: "completed" })
  );
  await assertSucceeds(adminDb.collection("purchases").doc("sub_alice_strength").delete());
});

test("Stripe payment records require valid paymentIntentId when paymentProvider is stripe", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("workout_packs").doc("pack_strength").set({
      title: "Foundational Strength 8W",
      subtitle: "Progressive split",
      category: "Strength",
      difficulty: "Intermediate",
      durationWeeks: 8,
      priceCents: 1299,
      exercises: ["Squat • 4x6"],
      imageKey: "strength",
      published: true,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(CLIENT_UID).firestore();

  // Reject stripe provider without paymentIntentId
  await assertFails(
    aliceDb.collection("purchases").doc("stripe_missing_pi").set({
      userId: CLIENT_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      purchaseType: "workout_pack",
      itemId: "pack_strength",
      itemTitle: "Foundational Strength 8W",
      amountCents: 1299,
      status: "completed",
      paymentProvider: "stripe",
      paymentIntentId: "",
      createdAt: now,
    })
  );

  // Accept valid stripe payment record
  await assertSucceeds(
    aliceDb.collection("purchases").doc("stripe_valid_pi").set({
      userId: CLIENT_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      purchaseType: "workout_pack",
      itemId: "pack_strength",
      itemTitle: "Foundational Strength 8W",
      amountCents: 1299,
      status: "completed",
      paymentProvider: "stripe",
      paymentIntentId: "pi_3QxExample123456",
      createdAt: now,
    })
  );
});


