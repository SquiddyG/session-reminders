package com.squiddyg.sessionreminders;

import com.google.gson.Gson;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class SessionTrackerTest
{
	@Test
	public void completedChecklistStepNamesSurviveRestartAndUndoRemovesThem()
	{
		Storage storage = new Storage();
		SessionTracker tracker = new SessionTracker(storage);
		tracker.sample("A", stats(0, 1), Set.of());
		tracker.tickStep("A", "quest-1", "Complete Desert Treasure", true);
		tracker.tickStep("A", "quest-2", "Complete Recipe for Disaster", true);
		tracker.tickStep("A", "quest-2", "Complete Recipe for Disaster", false);
		tracker.finish();
		SessionTracker restarted = new SessionTracker(storage);
		restarted.sample("A", stats(0, 1), Set.of("quest-1"));
		String recap = restarted.previous("A", Integer.MAX_VALUE);
		assertTrue(recap.contains("✓ Complete Desert Treasure"));
		assertFalse(recap.contains("Recipe for Disaster"));
		assertTrue(recap.contains("1 checklist step completed"));
	}

	@Test
	public void detectsActualQuestCompletionsWithoutAnyChecklist()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		tracker.sample("A", stats(0, 1), Set.of());
		tracker.sampleQuests("A", Map.of("Cook's Assistant", false, "Dragon Slayer I", true));
		tracker.sampleQuests("A", Map.of("Cook's Assistant", true, "Dragon Slayer I", true));
		tracker.sampleQuests("A", Map.of("Cook's Assistant", true, "Dragon Slayer I", true));
		tracker.finish();
		String recap = tracker.previous("A", 3);
		assertTrue(recap.contains("Quest log completions (automatic): 1\n✓ Cook's Assistant"));
		assertFalse(recap.contains("✓ Dragon Slayer I"));
		assertTrue(recap.contains("0 checklist steps completed (manual)"));
	}

	@Test
	public void preExistingQuestsAndNewlyObservedFinishedQuestsAreNotCounted()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		tracker.sample("A", stats(0, 1), Set.of());
		tracker.sampleQuests("A", Map.of("Old quest", true));
		tracker.sampleQuests("A", Map.of("Old quest", false));
		tracker.sampleQuests("A", Map.of("Old quest", true, "New API entry", true));
		tracker.finish();
		assertTrue(tracker.previous("A", 3).contains("Quest log completions (automatic): 0"));
	}

	@Test
	public void questNamesPersistAndOfflineCompletionsAreExcludedAfterRestart()
	{
		Storage storage = new Storage();
		SessionTracker first = new SessionTracker(storage);
		first.sample("A", stats(0, 1), Set.of());
		first.sampleQuests("A", Map.of("Cook's Assistant", false, "Dragon Slayer I", false));
		first.sampleQuests("A", Map.of("Cook's Assistant", true, "Dragon Slayer I", false));
		SessionTracker restarted = new SessionTracker(storage);
		restarted.sample("A", stats(0, 1), Set.of());
		restarted.sampleQuests("A", Map.of("Cook's Assistant", true, "Dragon Slayer I", true));
		assertTrue(restarted.previous("A", 3).contains("✓ Cook's Assistant"));
		restarted.finish();
		assertTrue(restarted.previous("A", 3).contains("Quest log completions (automatic): 0"));
	}

	@Test
	public void manualQuestNotesAreSeparateAndAccountChecksApplyToQuestScans()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		tracker.sample("A", stats(0, 1), Set.of());
		tracker.sampleQuests("A", Map.of("Cook's Assistant", false));
		tracker.tickStep("A", "note", "Complete Cook's Assistant", true);
		tracker.sampleQuests("B", Map.of("Cook's Assistant", true));
		tracker.finish();
		String recap = tracker.previous("A", 3);
		assertTrue(recap.contains("Quest log completions (automatic): 0"));
		assertTrue(recap.contains("1 checklist step completed (manual)\n✓ Complete Cook's Assistant"));
	}

	@Test
	public void failedQuestReadsDoNotInventTransitionsAndOldRecapsAreExplicit()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		tracker.sample("A", stats(0, 1), Set.of());
		tracker.sampleQuests("A", null);
		tracker.sampleQuests("A", Map.of());
		tracker.finish();
		assertTrue(tracker.previous("A", 3).contains("Automatic quest tracking was unavailable"));
	}

	@Test
	public void oldRecapsRetainCountsWithoutGuessingMissingQuestNames()
	{
		Storage storage = new Storage();
		storage.disk.put("A", "{\"previous\":{\"skills\":{},\"initiallyDone\":[],\"completed\":[\"old-id\"]}}");
		SessionTracker tracker = new SessionTracker(storage);
		tracker.sample("A", stats(0, 1), Set.of());
		String recap = tracker.previous("A", 3);
		assertTrue(recap.contains("1 checklist step completed"));
		assertTrue(recap.contains("not recorded"));
		assertFalse(recap.contains("old-id"));
	}

	@Test
	public void overlayLimitsCompletedStepDetailsWhileTabKeepsFullNames()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		tracker.sample("A", stats(0, 1), Set.of());
		for (int i = 0; i < 4; i++)
		{
			tracker.tickStep("A", "id-" + i, "Complete quest " + i + "x".repeat(100), true);
		}
		tracker.finish();
		String overlay = tracker.previous("A", 3);
		assertTrue(overlay.contains("More completed steps in the Recap tab."));
		assertFalse(overlay.contains("Complete quest 3"));
		assertFalse(overlay.contains("x".repeat(100)));
		assertTrue(tracker.previous("A", Integer.MAX_VALUE).contains("Complete quest 3" + "x".repeat(100)));
	}

	private static final class Storage implements SessionTracker.Storage
	{
		final Map<String, String> disk = new HashMap<>();
		final Gson gson = new Gson();
		int writes;
		public SessionTracker.History load(String profile)
		{
			return gson.fromJson(disk.get(profile), SessionTracker.History.class);
		}
		public void save(String profile, SessionTracker.History history)
		{
			disk.put(profile, gson.toJson(history));
			writes++;
		}
	}

	private Map<String, SessionTracker.SkillSnapshot> stats(int xp, int level)
	{
		return Map.of("Thieving", new SessionTracker.SkillSnapshot(xp, level));
	}

	@Test
	public void reportsXpRealLevelsAndManualProgressOnNextSession()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		assertTrue(tracker.sample("A", stats(1000, 10), Set.of()));
		assertNull(tracker.previous("A", 3));
		tracker.sample("A", stats(5200, 12), Set.of());
		tracker.tickStep("A", "step-one", "step-one", true);
		tracker.finish();
		assertTrue(tracker.sample("A", stats(5200, 12), Set.of("step-one")));
		String recap = tracker.previous("A", 3);
		assertTrue(recap.contains("4,200 XP gained"));
		assertTrue(recap.contains("2 levels gained"));
		assertTrue(recap.contains("10 → 12"));
		assertTrue(recap.contains("1 checklist step completed"));
	}

	@Test
	public void checklistTogglingDoesNotInflateTheRecap()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		tracker.sample("A", stats(0, 1), Set.of("already-done"));
		tracker.tickStep("A", "already-done", "already-done", false);
		tracker.tickStep("A", "already-done", "already-done", true);
		tracker.tickStep("A", "new-step", "new-step", true);
		tracker.tickStep("A", "new-step", "new-step", true);
		tracker.tickStep("A", "undone-step", "undone-step", true);
		tracker.tickStep("A", "undone-step", "undone-step", false);
		tracker.tickStep("B", "wrong-account", "wrong-account", true);
		tracker.finish();
		assertTrue(tracker.previous("A", 3).contains("1 checklist step completed"));
	}

	@Test
	public void repeatedSamplingAndWorldHopGapsDoNotSplitTheSession()
	{
		Storage storage = new Storage();
		SessionTracker tracker = new SessionTracker(storage);
		tracker.sample("A", stats(100, 1), Set.of());
		assertFalse(tracker.sample("A", stats(100, 1), Set.of()));
		assertEquals(1, storage.writes);
		// During a world hop the plugin does not sample or call finish.
		tracker.sample("A", stats(150, 1), Set.of());
		tracker.sample("A", stats(200, 2), Set.of());
		assertNull(tracker.previous("A", 3));
		tracker.finish();
		tracker.finish();
		assertTrue(tracker.previous("A", 3).contains("100 XP gained"));
	}

	@Test
	public void crashRecoveryUsesLastCheckpointAndExcludesOfflineXp()
	{
		Storage storage = new Storage();
		SessionTracker first = new SessionTracker(storage);
		first.sample("A", stats(100, 1), Set.of());
		first.sample("A", stats(200, 2), Set.of());
		first.tickStep("A", "step", "step", true);
		// No finish: simulate the process disappearing.
		SessionTracker restarted = new SessionTracker(storage);
		restarted.sample("A", stats(900, 5), Set.of("step"));
		assertTrue(restarted.previous("A", 3).contains("100 XP gained"));
		assertTrue(restarted.previous("A", 3).contains("1 checklist step completed"));
		restarted.sample("A", stats(950, 5), Set.of("step"));
		restarted.finish();
		assertTrue(restarted.previous("A", 3).contains("50 XP gained"));
	}

	@Test
	public void switchingAccountsFinalizesEachAccountSeparately()
	{
		Storage storage = new Storage();
		SessionTracker tracker = new SessionTracker(storage);
		tracker.sample("A", stats(100, 1), Set.of());
		tracker.sample("A", stats(300, 2), Set.of());
		tracker.sample("B", stats(10000, 20), Set.of());
		assertNull(tracker.previous("A", 3));
		assertNull(tracker.previous("B", 3));
		tracker.sample("B", stats(10010, 20), Set.of());
		tracker.sample("A", stats(300, 2), Set.of());
		assertTrue(tracker.previous("A", 3).contains("200 XP gained"));
		tracker.sample("B", stats(10010, 20), Set.of());
		assertTrue(tracker.previous("B", 3).contains("10 XP gained"));
	}

	@Test
	public void emptySkillDataDoesNotStartOrConsumeASession()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		assertFalse(tracker.sample("A", Map.of(), Set.of()));
		assertFalse(tracker.isTracking("A"));
		assertTrue(tracker.sample("A", stats(100, 1), Set.of()));
		assertTrue(tracker.isTracking("A"));
	}

	@Test
	public void closingStopsFurtherSamplesAndChecklistEvents()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		tracker.sample("A", stats(100, 1), Set.of());
		tracker.sample("A", stats(150, 1), Set.of());
		tracker.close();
		assertFalse(tracker.sample("A", stats(200, 2), Set.of()));
		tracker.tickStep("A", "late-event", "late-event", true);
		assertTrue(tracker.previous("A", 3).contains("50 XP gained"));
		assertTrue(tracker.previous("A", 3).contains("0 checklist steps completed"));
	}

	@Test
	public void summaryLimitsDetailsButTotalsUseLongArithmetic()
	{
		SessionTracker tracker = new SessionTracker(new Storage());
		Map<String, SessionTracker.SkillSnapshot> start = new LinkedHashMap<>();
		Map<String, SessionTracker.SkillSnapshot> end = new LinkedHashMap<>();
		for (int i = 0; i < 24; i++)
		{
			start.put("Skill " + i, new SessionTracker.SkillSnapshot(0, 1));
			end.put("Skill " + i, new SessionTracker.SkillSnapshot(200_000_000, 99));
		}
		tracker.sample("A", start, Set.of());
		tracker.sample("A", end, Set.of());
		tracker.finish();
		String shortRecap = tracker.previous("A", 3);
		assertTrue(shortRecap.contains("4,800,000,000 XP gained"));
		assertTrue(shortRecap.contains("More skills in the Recap tab."));
		assertFalse(shortRecap.contains("Skill 3:"));
		assertTrue(tracker.previous("A", Integer.MAX_VALUE).contains("Skill 23:"));
	}

	@Test
	public void damagedSavedRecapDoesNotBreakNewTracking()
	{
		Storage storage = new Storage();
		storage.disk.put("A", "{\"current\":{\"skills\":null},\"previous\":{\"skills\":{\"Bad\":null}}}");
		SessionTracker tracker = new SessionTracker(storage);
		assertTrue(tracker.sample("A", stats(10, 1), Set.of()));
		assertNull(tracker.previous("A", 3));
	}
}
